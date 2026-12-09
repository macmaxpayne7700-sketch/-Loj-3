package com.landsofjail.assistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import com.landsofjail.assistant.model.AlliancePlayerProfile
import com.landsofjail.assistant.model.AllianceRank
import com.landsofjail.assistant.model.HeroRecord
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.util.concurrent.TimeUnit

/**
 * Supabase email/password authentication.
 * The publishable key is intentionally public; never put a service_role key in the Android app.
 */
class SupabaseAuthRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("loj_secure_auth_v1", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    data class Session(
        val access_token: String,
        val refresh_token: String,
        val token_type: String = "bearer",
        val expires_in: Long = 3600,
        val email: String = "",
        val user_id: String = ""
    )

    data class AuthOutcome(
        val session: Session?,
        val message: String
    )

    suspend fun signUp(email: String, password: String): Result<AuthOutcome> =
        authenticate("/auth/v1/signup", email, password, "Inscription envoyée. Vérifie ta boîte mail si la confirmation est activée.")

    suspend fun signIn(email: String, password: String): Result<AuthOutcome> =
        authenticate("/auth/v1/token?grant_type=password", email, password, "Connexion réussie.")

    suspend fun resendSignupConfirmation(email: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(email.contains("@") && email.length <= 254) { "Adresse e-mail invalide." }
            val payload = buildJsonObject {
                put("type", "signup")
                put("email", email.trim())
            }.toString()
            val request = Request.Builder()
                .url("$BASE_URL/auth/v1/resend")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                    error(
                        obj?.get("msg")?.jsonPrimitive?.contentOrNull
                            ?: obj?.get("message")?.jsonPrimitive?.contentOrNull
                            ?: "Impossible de renvoyer le mail (HTTP ${response.code})."
                    )
                }
                "Demande envoyée. Vérifie aussi les courriers indésirables et attends quelques minutes."
            }
        }
    }

    private suspend fun authenticate(
        path: String,
        email: String,
        password: String,
        successMessage: String,
        emailRedirectTo: String? = null
    ): Result<AuthOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            require(email.contains("@") && email.length <= 254) { "Adresse e-mail invalide." }
            require(password.length >= 8) { "Le mot de passe doit contenir au moins 8 caractères." }
            val payload = buildJsonObject {
                put("email", email)
                put("password", password)
                emailRedirectTo?.let { redirect ->
                    put("options", buildJsonObject { put("emailRedirectTo", redirect) })
                }
            }.toString()
            val request = Request.Builder()
                .url("$BASE_URL$path")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                val parsed = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                if (!response.isSuccessful) {
                    val obj = parsed
                    val message = obj?.get("msg")?.jsonPrimitive?.contentOrNull
                        ?: obj?.get("message")?.jsonPrimitive?.contentOrNull
                        ?: obj?.get("error_description")?.jsonPrimitive?.contentOrNull
                        ?: "Erreur d'authentification (HTTP ${response.code})."
                    error(message)
                }
                val obj = parsed ?: error("Réponse d'authentification illisible.")
                val session = obj["access_token"]?.jsonPrimitive?.contentOrNull?.let { access ->
                    val refresh = obj["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (refresh.isBlank()) null else Session(
                        access_token = access,
                        refresh_token = refresh,
                        token_type = obj["token_type"]?.jsonPrimitive?.contentOrNull ?: "bearer",
                        expires_in = obj["expires_in"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 3600L,
                        email = obj["user"]?.jsonObject?.get("email")?.jsonPrimitive?.contentOrNull ?: email,
                        user_id = obj["user"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull.orEmpty()
                    )
                }
                session?.let(::saveSession)
                AuthOutcome(
                    session = session,
                    message = if (session == null && path.endsWith("/signup")) {
                        "Compte créé. Une confirmation par e-mail est peut-être nécessaire avant la connexion."
                    } else successMessage
                )
            }
        }
    }

    suspend fun refreshSession(): Result<Session> = withContext(Dispatchers.IO) {
        runCatching {
            val current = readSession() ?: error("Aucune session enregistrée.")
            val payload = """{"refresh_token":${Json.encodeToString(current.refresh_token)}}"""
            val request = Request.Builder()
                .url("$BASE_URL/auth/v1/token?grant_type=refresh_token")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                val parsed = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                if (!response.isSuccessful) {
                    if (response.code == 400 || response.code == 401) clearSession()
                    error(
                        parsed?.get("msg")?.jsonPrimitive?.contentOrNull
                            ?: parsed?.get("message")?.jsonPrimitive?.contentOrNull
                            ?: "Impossible d'actualiser la session (HTTP ${response.code})."
                    )
                }
                val obj = parsed ?: error("Réponse de renouvellement illisible.")
                val access = obj["access_token"]?.jsonPrimitive?.contentOrNull
                    ?: error("Jeton d'accès absent de la réponse.")
                val refresh = obj["refresh_token"]?.jsonPrimitive?.contentOrNull
                    ?: error("Jeton de renouvellement absent de la réponse.")
                Session(
                    access_token = access,
                    refresh_token = refresh,
                    token_type = obj["token_type"]?.jsonPrimitive?.contentOrNull ?: "bearer",
                    expires_in = obj["expires_in"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 3600L,
                    email = obj["user"]?.jsonObject?.get("email")?.jsonPrimitive?.contentOrNull ?: current.email,
                    user_id = obj["user"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull ?: current.user_id
                ).also(::saveSession)
            }
        }
    }



    /** Creates an alliance and its creator's R5 membership using the authenticated user id. */
    suspend fun createAlliance(serverNumber: String, allianceName: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(serverNumber.isNotBlank() && allianceName.isNotBlank()) {
                    "Renseigne le serveur et le nom de l'alliance."
                }
                val active = refreshSession().getOrThrow()
                require(active.user_id.isNotBlank()) { "Reconnecte-toi avant de créer une alliance." }
                val payload = buildJsonObject {
                    put("server_number", serverNumber.trim())
                    put("alliance_name", allianceName.trim())
                    put("created_by", active.user_id)
                }
                val createRequest = Request.Builder()
                    .url("$BASE_URL/rest/v1/alliances?select=id")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${active.access_token}")
                    .header("Content-Type", "application/json")
                    .header("Prefer", "return=representation")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                val allianceId = client.newCall(createRequest).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error(extractApiError(body, response.code))
                    val rows = json.parseToJsonElement(body).jsonArray
                    rows.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
                        ?: error("L'identifiant de l'alliance n'a pas été retourné.")
                }
                val memberPayload = buildJsonObject {
                    put("alliance_id", allianceId)
                    put("user_id", active.user_id)
                    put("game_rank", "R5")
                }
                val memberRequest = Request.Builder()
                    .url("$BASE_URL/rest/v1/alliance_members")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${active.access_token}")
                    .header("Content-Type", "application/json")
                    .header("Prefer", "return=minimal")
                    .post(memberPayload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(memberRequest).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error(extractApiError(body, response.code))
                }
                allianceId
            }
        }

    /**
     * Loads alliance membership first, then player profiles. Profile visibility is
     * intentionally enforced by Supabase RLS (R5: all, R4: R4/R3/R2/R1, others: self).
     */
    suspend fun fetchAllianceRoster(allianceId: String): Result<List<AlliancePlayerProfile>> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(allianceId.matches(Regex("[0-9a-fA-F-]{36}"))) {
                    "Identifiant d'alliance invalide."
                }
                val active = refreshSession().getOrThrow()
                val membersRequest = Request.Builder()
                    .url("$BASE_URL/rest/v1/alliance_members?select=user_id,game_rank,joined_at&alliance_id=eq.$allianceId&order=joined_at.asc")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${active.access_token}")
                    .get()
                    .build()
                val memberRows = client.newCall(membersRequest).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error(extractApiError(body, response.code))
                    json.parseToJsonElement(body).jsonArray
                }
                val memberships = memberRows.mapNotNull { row ->
                    val obj = row.jsonObject
                    val userId = obj["user_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val gameRank = obj["game_rank"]?.jsonPrimitive?.contentOrNull ?: "R1"
                    userId to gameRank
                }.distinctBy { it.first }
                if (memberships.isEmpty()) return@runCatching emptyList()

                val userIds = memberships.map { it.first }.filter {
                    it.matches(Regex("[0-9a-fA-F-]{36}"))
                }
                val profilesById = if (userIds.isEmpty()) {
                    emptyMap()
                } else {
                    val inFilter = userIds.joinToString(",")
                    val profilesRequest = Request.Builder()
                        .url("$BASE_URL/rest/v1/player_profiles?select=user_id,player_name,power_text,hero_data,robot_data,updated_at&user_id=in.($inFilter)")
                        .header("apikey", PUBLISHABLE_KEY)
                        .header("Authorization", "Bearer ${active.access_token}")
                        .get()
                        .build()
                    client.newCall(profilesRequest).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        if (!response.isSuccessful) error(extractApiError(body, response.code))
                        json.parseToJsonElement(body).jsonArray.associateBy { row ->
                            row.jsonObject["user_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        }
                    }
                }

                memberships.filterNot { it.first == active.user_id }.map { (userId, rawRank) ->
                    val profile = profilesById[userId]?.jsonObject
                    val rank = runCatching { AllianceRank.valueOf(rawRank) }.getOrDefault(AllianceRank.R1)
                    val heroSummary = profile?.get("hero_data")?.let { element ->
                        runCatching {
                            element.jsonArray.joinToString("\n") { heroElement ->
                                val hero = heroElement.jsonObject
                                val name = hero["nom"]?.jsonPrimitive?.contentOrNull.orEmpty()
                                val skills = hero["competences"]?.let { skillsElement ->
                                    runCatching {
                                        skillsElement.jsonArray.joinToString("; ") { skillElement ->
                                            val skill = skillElement.jsonObject
                                            listOf(
                                                skill["nom"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                                                skill["niveau"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                                                skill["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
                                            ).filter { it.isNotBlank() }.joinToString(" ")
                                        }
                                    }.getOrDefault("")
                                }.orEmpty()
                                if (skills.isBlank()) name else "$name: $skills"
                            }.take(6000)
                        }.getOrDefault("")
                    }.orEmpty()
                    val robotSummary = profile?.get("robot_data")?.let { element ->
                        runCatching {
                            element.jsonObject["summary"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        }.getOrDefault("")
                    }.orEmpty()
                    AlliancePlayerProfile(
                        id = userId,
                        playerName = profile?.get("player_name")?.jsonPrimitive?.contentOrNull
                            ?.takeIf { it.isNotBlank() } ?: "Profil non synchronisé",
                        rank = rank,
                        powerText = profile?.get("power_text")?.jsonPrimitive?.contentOrNull.orEmpty(),
                        heroSkillSummary = heroSummary,
                        robotSummary = robotSummary,
                        updatedAtIso = profile?.get("updated_at")?.jsonPrimitive?.contentOrNull.orEmpty()
                    )
                }
            }
        }

    suspend fun createAllianceInvite(allianceId: String, maxUses: Int = 1): Result<String> =
        callAllianceRpc("create_alliance_invite", buildJsonObject {
            put("p_alliance_id", allianceId)
            put("p_max_uses", maxUses.coerceIn(1, 105))
        })

    suspend fun acceptAllianceInvite(token: String): Result<String> =
        callAllianceRpc("accept_alliance_invite", buildJsonObject {
            put("p_token", token.trim())
        })

    private suspend fun callAllianceRpc(functionName: String, payload: kotlinx.serialization.json.JsonObject): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(functionName in setOf("create_alliance_invite", "accept_alliance_invite")) {
                    "Action d'alliance non autorisée."
                }
                require(payload.toString().length <= 4096) { "Données d'invitation trop longues." }
                val active = refreshSession().getOrThrow()
                val request = Request.Builder()
                    .url("$BASE_URL/rest/v1/rpc/$functionName")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${active.access_token}")
                    .header("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error(extractApiError(body, response.code))
                    runCatching { json.parseToJsonElement(body).jsonPrimitive.contentOrNull }
                        .getOrNull()?.takeIf { it.isNotBlank() }
                        ?: error("Le serveur n'a pas retourné le résultat attendu.")
                }
            }
        }

    private fun extractApiError(body: String, code: Int): String {
        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
        return obj?.get("message")?.jsonPrimitive?.contentOrNull
            ?: obj?.get("msg")?.jsonPrimitive?.contentOrNull
            ?: obj?.get("details")?.jsonPrimitive?.contentOrNull
            ?: "Erreur serveur (HTTP $code)."
    }

    /**
     * Uploads only the signed-in player's own profile. RLS remains the authority:
     * user_id must match auth.uid(); the locally selected game rank is never uploaded.
     */
    suspend fun syncPlayerProfile(
        profile: AlliancePlayerProfile,
        heroes: List<HeroRecord>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(profile.playerName.isNotBlank()) { "Renseigne ton pseudo avant la synchronisation." }
            val active = refreshSession().getOrThrow()
            require(active.user_id.isNotBlank()) { "Identifiant du compte absent. Reconnecte-toi." }
            val payload = buildJsonObject {
                put("user_id", active.user_id)
                put("player_name", profile.playerName.trim())
                put("power_text", profile.powerText.trim())
                put("hero_data", json.parseToJsonElement(Json.encodeToString(heroes)))
                put("robot_data", buildJsonObject { put("summary", profile.robotSummary.trim()) })
                put("troop_data", buildJsonObject { put("status", "not_provided") })
                put("updated_at", Instant.now().toString())
            }
            val request = Request.Builder()
                .url("$BASE_URL/rest/v1/player_profiles?on_conflict=user_id")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .header("Content-Type", "application/json")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val parsed = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                    val message = parsed?.get("message")?.jsonPrimitive?.contentOrNull
                        ?: parsed?.get("details")?.jsonPrimitive?.contentOrNull
                        ?: parsed?.get("hint")?.jsonPrimitive?.contentOrNull
                        ?: "Synchronisation refusée (HTTP ${response.code})."
                    error(message)
                }
            }
        }
    }

    /**
     * Stores a complete, versioned local account snapshot in the user's private
     * game_account_profiles row. RLS enforces user_id = auth.uid().
     */
    suspend fun syncGameAccountState(
        stateJson: String,
        profileId: String = "profile-main",
        profileName: String = "Compte principal",
        allowOverwrite: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(profileId.matches(Regex("[A-Za-z0-9_-]{1,64}"))) { "Identifiant de profil invalide." }
            require(profileName.trim().length in 1..32) { "Nom de profil invalide." }
            val state = json.parseToJsonElement(stateJson)
            require(state.jsonObject["format"]?.jsonPrimitive?.contentOrNull == "landsofjail-account-backup") {
                "Format de sauvegarde invalide."
            }
            require(state.jsonObject["version"]?.jsonPrimitive?.contentOrNull == "1") {
                "Version de sauvegarde non compatible."
            }
            val active = refreshSession().getOrThrow()
            require(active.user_id.isNotBlank()) { "Identifiant du compte absent. Reconnecte-toi." }

            // Read the current row once. Existing rows are updated with an optimistic
            // concurrency check on updated_at; a concurrent device change makes the
            // conditional PATCH affect zero rows instead of silently overwriting it.
            val previous = fetchGameAccountRecord(profileId, active).getOrThrow()
            require(previous == null || allowOverwrite) {
                "Une sauvegarde cloud existe déjà. Vérifie-la avant de confirmer son remplacement."
            }
            val previousState = previous?.state?.let { raw ->
                runCatching { json.parseToJsonElement(raw) }.getOrElse {
                    kotlinx.serialization.json.JsonPrimitive(raw)
                }
            }
            val previousStateObject = previousState as? kotlinx.serialization.json.JsonObject
            val stateToSave = buildJsonObject {
                state.jsonObject.forEach { (key, value) -> put(key, value) }
                if (previousState != null &&
                    previousStateObject?.get("format")?.jsonPrimitive?.contentOrNull != "landsofjail-account-backup"
                ) {
                    put("legacy_cloud_state", previousState)
                } else {
                    previousStateObject?.get("legacy_cloud_state")?.let {
                        put("legacy_cloud_state", it)
                    }
                }
            }
            val now = Instant.now().toString()
            val payload = buildJsonObject {
                if (previous == null) {
                    put("user_id", active.user_id)
                    put("profile_id", profileId)
                }
                put("profile_name", profileName.trim())
                put("state", stateToSave)
                put("updated_at", now)
            }
            val endpoint = "$BASE_URL/rest/v1/game_account_profiles"
            val request = if (previous == null) {
                Request.Builder()
                    .url("$endpoint?on_conflict=user_id,profile_id")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${active.access_token}")
                    .header("Content-Type", "application/json")
                    // Never turn a simultaneous first-save into an upsert overwrite.
                    .header("Prefer", "resolution=ignore-duplicates,return=representation")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
            } else {
                val filter = if (previous.updatedAt == null) {
                    "updated_at=is.null"
                } else {
                    "updated_at=eq.${java.net.URLEncoder.encode(previous.updatedAt, "UTF-8")}"
                }
                Request.Builder()
                    .url("$endpoint?profile_id=eq.$profileId&$filter")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${active.access_token}")
                    .header("Content-Type", "application/json")
                    .header("Prefer", "return=representation")
                    .patch(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
            }
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error(extractApiError(body, response.code))
                val changedRows = runCatching { json.parseToJsonElement(body).jsonArray }.getOrNull()
                require(changedRows?.isNotEmpty() == true) {
                    if (previous == null) {
                        "Une sauvegarde cloud vient d'être créée sur un autre appareil. Recharge-la avant de réessayer."
                    } else {
                        "La sauvegarde cloud a changé depuis sa lecture. Recharge la version distante avant de réessayer."
                    }
                }
            }
        }
    }

    /**
     * Reads only the signed-in user's selected game profile. The table's RLS policy
     * is the access boundary; no service-role credential is used by the app.
     */
    private data class CloudGameAccountRecord(
        val state: String,
        val updatedAt: String?,
        val profileName: String?
    )

    private suspend fun fetchGameAccountRecord(
        profileId: String,
        active: Session? = null
    ): Result<CloudGameAccountRecord?> = withContext(Dispatchers.IO) {
        runCatching {
            val session = active ?: refreshSession().getOrThrow()
            val request = Request.Builder()
                .url("$BASE_URL/rest/v1/game_account_profiles?select=state,updated_at,profile_name&profile_id=eq.$profileId&limit=1")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${session.access_token}")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error(extractApiError(body, response.code))
                val row = json.parseToJsonElement(body).jsonArray.firstOrNull()?.jsonObject
                    ?: return@use null
                val state = row["state"]?.toString()
                    ?: error("Le contenu de la sauvegarde cloud est absent.")
                CloudGameAccountRecord(
                    state = state,
                    updatedAt = row["updated_at"]?.jsonPrimitive?.contentOrNull,
                    profileName = row["profile_name"]?.jsonPrimitive?.contentOrNull
                )
            }
        }
    }

    suspend fun fetchGameAccountState(
        profileId: String = "profile-main"
    ): Result<String?> = fetchGameAccountRecord(profileId).map { it?.state }

    fun currentSession(): Session? = readSession()

    /** Efface le jeton local pour imposer une nouvelle connexion au prochain démarrage. */
    fun clearLocalSession() = clearSession()

    suspend fun signOut(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = readSession()
            if (session != null) {
                val request = Request.Builder()
                    .url("$BASE_URL/auth/v1/logout")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${session.access_token}")
                    .post("{}".toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful && response.code != 401) {
                        error("Déconnexion distante impossible (HTTP ${response.code}).")
                    }
                }
            }
            clearSession()
        }
    }

    private fun saveSession(session: Session) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(json.encodeToString(session).toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("payload", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .apply()
    }

    private fun readSession(): Session? = runCatching {
        val iv = prefs.getString("iv", null) ?: return null
        val payload = prefs.getString("payload", null) ?: return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKey(),
            GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP))
        )
        json.decodeFromString<Session>(
            String(cipher.doFinal(Base64.decode(payload, Base64.NO_WRAP)), Charsets.UTF_8)
        )
    }.getOrNull()

    private fun clearSession() {
        prefs.edit().clear().apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val BASE_URL = "https://cegtwxvidiiqgyfqzdix.supabase.co"
        private const val PUBLISHABLE_KEY = "sb_publishable_bf7lfL-PK1g5Ct9eWfwrxQ_av8OC4hH"
        private const val KEY_ALIAS = "loj_supabase_auth_aes_key_v1"
        // Public website used as the post-confirmation destination for account emails.
    }
}
