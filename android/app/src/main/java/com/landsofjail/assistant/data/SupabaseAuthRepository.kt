package com.landsofjail.assistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.util.concurrent.TimeUnit
import java.net.URLEncoder
import java.util.UUID

private fun rethrowCancellationOrFatalSupabaseFailure(error: Throwable) {
    if (error is kotlinx.coroutines.CancellationException ||
        error is VirtualMachineError ||
        error is ThreadDeath ||
        error is LinkageError
    ) throw error
}

/** Normalize only explicit, supported alliance ranks; missing or malformed values stay unknown. */
internal fun normalizeRequestedAllianceRank(value: String?): String? =
    value?.trim()?.uppercase()?.takeIf { it in setOf("R1", "R2", "R3", "R4", "R5") }

/** A lost HTTP response is safe to acknowledge only when the remote row is the exact payload we sent. */
internal fun isCloudProfilePayloadAlreadyApplied(
    remoteProfileName: String?,
    remoteState: kotlinx.serialization.json.JsonElement?,
    expectedProfileName: String,
    expectedState: kotlinx.serialization.json.JsonElement
): Boolean =
    remoteProfileName == expectedProfileName.trim() && remoteState == expectedState

/** Rejects a cloud archive result if the signed-in account changed during transfer. */
internal fun isCloudArchiveSessionCurrent(expectedUserId: String, currentUserId: String?): Boolean =
    expectedUserId.isNotBlank() && currentUserId == expectedUserId

internal fun supabaseExpiryRemainingMillis(expiryEpochSeconds: Long, nowMillis: Long): Long? =
    runCatching { Math.subtractExact(Math.multiplyExact(expiryEpochSeconds, 1000L), nowMillis) }
        .getOrNull()

/** Read the signed JWT expiry without trusting or accepting a malformed token. */
internal fun supabaseAccessTokenRemainingMillis(
    accessToken: String,
    nowMillis: Long
): Long? = runCatching {
    val payload = accessToken.split('.').getOrNull(1)
        ?: error("JWT payload absent.")
    val decoded = Base64.decode(
        payload,
        Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
    )
    val claims = Json.parseToJsonElement(String(decoded, Charsets.UTF_8)).jsonObject
    val expirySeconds = claims["exp"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
        ?: error("JWT expiry absent.")
    supabaseExpiryRemainingMillis(expirySeconds, nowMillis)
        ?: error("JWT expiry is outside the supported time range.")
}.getOrNull()

internal fun isSupabaseAccessTokenValid(
    accessToken: String,
    nowMillis: Long,
    safetyMarginMillis: Long = 30_000L
): Boolean = supabaseAccessTokenRemainingMillis(accessToken, nowMillis)
    ?.let { it > safetyMarginMillis } == true

/** A persisted Supabase session must be bound to a UUID user identity. */
internal fun isValidSupabaseUserId(userId: String): Boolean =
    Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
        .matches(userId)

/** Refresh may omit the nested user object, but it must never switch account identity. */
internal fun isSupabaseRefreshIdentityCurrent(
    expectedUserId: String,
    returnedUserId: String?
): Boolean =
    isValidSupabaseUserId(expectedUserId) &&
        (returnedUserId.isNullOrBlank() || returnedUserId == expectedUserId)

/** Accepts only a fresh, empty restore ZIP staged directly in the app-private cache. */
internal fun isSafeCloudArchiveDestination(destination: File, cacheDirectory: File): Boolean =
    runCatching {
        val cache = cacheDirectory.canonicalFile
        val target = destination.canonicalFile
        target.parentFile == cache &&
            target.isFile &&
            target.length() == 0L &&
            target.name.startsWith("loj-cloud-restore-") &&
            target.name.endsWith(".zip")
    }.getOrDefault(false)

/** Advance Storage pagination by raw server rows, not by rows surviving client-side filtering. */
internal fun nextCloudArchivePageOffset(
    currentOffset: Int,
    rawPageSize: Int,
    pageLimit: Int = 100
): Int? {
    require(currentOffset >= 0 && rawPageSize >= 0 && pageLimit > 0)
    require(rawPageSize <= pageLimit) { "La page reçue dépasse la limite demandée." }
    return if (rawPageSize < pageLimit) null else Math.addExact(currentOffset, rawPageSize)
}

/** Parse and bound Storage's archive size metadata; never turn malformed metadata into zero. */
internal fun parseCloudProfileArchiveSize(raw: String?): Long {
    // 160 MiB is 167772160 (nine decimal digits). Bound the untrusted metadata
    // before regex scanning or numeric conversion so oversized values are rejected
    // in constant time with respect to their length.
    require(!raw.isNullOrBlank() && raw.length <= MAX_CLOUD_ARCHIVE_SIZE_DIGITS &&
        raw.matches(Regex("^[0-9]+$"))) {
        "Métadonnée de taille d'archive cloud absente ou invalide."
    }
    val size = raw.toLongOrNull()
        ?: error("Métadonnée de taille d'archive cloud hors limites.")
    require(size in 1L..MAX_CLOUD_ARCHIVE_SIZE_BYTES) {
        "Taille d'archive cloud hors limites."
    }
    return size
}

private const val MAX_CLOUD_ARCHIVE_SIZE_DIGITS = 9
private const val MAX_CLOUD_ARCHIVE_SIZE_BYTES = 160L * 1024L * 1024L

/** Confirms that the exact immutable archive uploaded is present in the refreshed listing. */
internal fun isCloudArchiveHistoryVerified(
    uploaded: SupabaseAuthRepository.CloudProfileArchiveInfo,
    listed: List<SupabaseAuthRepository.CloudProfileArchiveInfo>
): Boolean = listed.any {
    it.path == uploaded.path &&
        it.sha256 == uploaded.sha256 &&
        it.sizeBytes == uploaded.sizeBytes
}

/**
 * Supabase email/password authentication.
 * The publishable key is intentionally public; never put a service_role key in the Android app.
 */
class SupabaseAuthRepository(context: Context) {
    private class MissingIdeaColumnsException : RuntimeException()
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("loj_secure_auth_v1", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    // TUS upload URLs are strictly validated against our Storage host. Disable
    // automatic redirects as well: a 307/308 must never replay a private ZIP body
    // to a different host, even if a future proxy or edge response is misconfigured.
    private val tusClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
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

    data class AllianceJoinRequest(
        val id: String,
        val playerName: String,
        val requestedRank: String?,
        val createdAt: String
    )

    data class AllianceMembership(
        val allianceId: String,
        val rank: String?
    )

    data class MyAllianceJoinRequest(
        val id: String,
        val allianceId: String,
        val playerName: String,
        val requestedRank: String?,
        val status: String,
        val createdAt: String
    )

    data class AllianceMessage(
        val id: String,
        val authorUserId: String,
        val authorName: String,
        val title: String,
        val body: String,
        val category: String,
        val isPinned: Boolean,
        val createdAt: String
    )

    data class AllianceMemberNotification(
        val id: String,
        val title: String,
        val body: String,
        val category: String,
        val authorName: String,
        val createdAt: String,
        val readAt: String?
    )

    data class AllianceProfileConfirmation(
        val verifierUserId: String,
        val verifierName: String,
        val verifiedAt: String
    )

    data class AllianceProfileVerification(
        val memberUserId: String,
        val profileUpdatedAt: String?,
        val confirmationCount: Int,
        val verified: Boolean,
        val confirmations: List<AllianceProfileConfirmation>
    )

    data class AllianceProfileVerificationResult(
        val confirmationCount: Int,
        val verified: Boolean,
        val alreadyConfirmed: Boolean
    )

    data class ImprovementReply(
        val id: String,
        val requestId: String,
        val authorId: String,
        val text: String,
        val language: String,
        val createdAt: String
    )

    data class ImprovementRequest(
        val id: String,
        val userId: String,
        val title: String,
        val description: String,
        val category: String,
        val status: String,
        val developerReply: String,
        val aiSummary: String,
        val aiCategory: String,
        val aiQuestions: List<String>,
        val createdAt: String,
        val authorName: String = "Joueur",
        val attachmentPath: String = "",
        val sourceLanguage: String = "fr",
        val developerReplyLanguage: String = "fr",
        val replyHistory: List<ImprovementReply> = emptyList()
    )

    private fun localizeServerError(message: String): String {
        val normalized = message.lowercase()
        return when {
            "invalid login credentials" in normalized -> "Adresse e-mail ou mot de passe incorrect."
            "email not confirmed" in normalized || "email_not_confirmed" in normalized ->
                "Ton adresse e-mail n'est pas encore confirmée. Consulte le message de confirmation reçu."
            "user already registered" in normalized || "already been registered" in normalized ->
                "Un compte existe déjà avec cette adresse e-mail. Essaie de te connecter."
            "signup is disabled" in normalized -> "Les nouvelles inscriptions sont temporairement désactivées."
            "email rate limit exceeded" in normalized || "too many requests" in normalized ->
                "Trop de tentatives. Attends quelques minutes avant de réessayer."
            "invalid email" in normalized -> "L'adresse e-mail n'est pas valide."
            "jwt expired" in normalized || "token is expired" in normalized ->
                "Ta session a expiré. Reconnecte-toi puis réessaie."
            "permission denied" in normalized || "row-level security" in normalized ->
                "Cette action n'est pas autorisée pour ton compte."
            "duplicate key" in normalized || "already exists" in normalized ->
                "Cette information existe déjà."
            "not found" in normalized -> "L'élément demandé est introuvable."
            else -> message
        }
    }
    suspend fun signUp(email: String, password: String): Result<AuthOutcome> =
        authenticate("/auth/v1/signup", email, password, "Inscription envoyée. Vérifie ta boîte mail si la confirmation est activée.")

    suspend fun signIn(email: String, password: String): Result<AuthOutcome> =
        authenticate("/auth/v1/token?grant_type=password", email, password, "Connexion réussie.")

    suspend fun resendSignupConfirmation(email: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedEmail = email.trim()
            require(normalizedEmail.contains("@") && normalizedEmail.length <= 254) { "Adresse e-mail invalide." }
            val payload = buildJsonObject {
                put("type", "signup")
                put("email", normalizedEmail)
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
                    val obj = runCatching { json.parseToJsonElement(body).jsonObject }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).getOrNull()
                    val serverMessage = obj?.get("msg")?.jsonPrimitive?.contentOrNull
                        ?: obj?.get("message")?.jsonPrimitive?.contentOrNull
                        ?: "Impossible de renvoyer le mail (HTTP ${response.code})."
                    error(localizeServerError(serverMessage))
                }
                "Demande envoyée. Vérifie aussi les courriers indésirables et attends quelques minutes."
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    private suspend fun authenticate(
        path: String,
        email: String,
        password: String,
        successMessage: String,
        emailRedirectTo: String? = null
    ): Result<AuthOutcome> = withContext(Dispatchers.IO) {
        sessionRefreshMutex.withLock {
            runCatching {
                val normalizedEmail = email.trim()
                require(normalizedEmail.contains("@") && normalizedEmail.length <= 254) { "Adresse e-mail invalide." }
                require(password.length >= 8) { "Le mot de passe doit contenir au moins 8 caractères." }
                val payload = buildJsonObject {
                    put("email", normalizedEmail)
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
                    val parsed = runCatching { json.parseToJsonElement(body).jsonObject }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).getOrNull()
                    if (!response.isSuccessful) {
                        val obj = parsed
                        val message = obj?.get("msg")?.jsonPrimitive?.contentOrNull
                            ?: obj?.get("message")?.jsonPrimitive?.contentOrNull
                            ?: obj?.get("error_description")?.jsonPrimitive?.contentOrNull
                            ?: "Erreur d'authentification (HTTP ${response.code})."
                        error(localizeServerError(message))
                    }
                    val obj = parsed ?: error("Réponse d'authentification illisible.")
                    val session = obj["access_token"]?.jsonPrimitive?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                        ?.let { access ->
                        val refresh = obj["refresh_token"]?.jsonPrimitive?.contentOrNull
                            ?.takeIf { it.isNotBlank() }
                        if (refresh == null) null else Session(
                            access_token = access,
                            refresh_token = refresh,
                            token_type = obj["token_type"]?.jsonPrimitive?.contentOrNull ?: "bearer",
                            expires_in = obj["expires_in"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 3600L,
                            email = obj["user"]?.jsonObject?.get("email")?.jsonPrimitive?.contentOrNull ?: normalizedEmail,
                            user_id = obj["user"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull.orEmpty()
                        )
                    }
                    session?.let { authenticated ->
                        require(isValidSupabaseUserId(authenticated.user_id)) {
                            "La réponse d'authentification ne contient pas un identifiant de compte valide."
                        }
                        saveSession(authenticated)
                        // Queue an account-scoped cloud sync after successful signup/sign-in.
                        // WorkManager stores only the UUID, never authentication tokens.
                        CloudProfileAutoSyncWorker.enqueue(appContext, authenticated.user_id)
                    }
                    AuthOutcome(
                        session = session,
                        message = if (session == null) {
                            if (path.endsWith("/signup")) {
                                "Compte créé. Une confirmation par e-mail est peut-être nécessaire avant la connexion."
                            } else {
                                "La connexion n'a pas fourni de session valide. Réessaie."
                            }
                        } else successMessage
                    )
                }
            }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
        }
    }

    suspend fun refreshSession(): Result<Session> = withContext(Dispatchers.IO) {
        sessionRefreshMutex.withLock {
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
                    val parsed = runCatching { json.parseToJsonElement(body).jsonObject }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).getOrNull()
                    if (!response.isSuccessful) {
                        if (response.code == 400 || response.code == 401) {
                            clearSessionIfCurrent(current)
                        }
                        error(
                            parsed?.get("msg")?.jsonPrimitive?.contentOrNull
                                ?: parsed?.get("message")?.jsonPrimitive?.contentOrNull
                                ?: "Impossible d'actualiser la session (HTTP ${response.code})."
                        )
                    }
                    val obj = parsed ?: error("Réponse de renouvellement illisible.")
                    val access = obj["access_token"]?.jsonPrimitive?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                        ?: run {
                            clearSessionIfCurrent(current)
                            error("Jeton d'accès absent ou vide de la réponse.")
                        }
                    val refresh = obj["refresh_token"]?.jsonPrimitive?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                        ?: run {
                            clearSessionIfCurrent(current)
                            error("Jeton de renouvellement absent ou vide de la réponse.")
                        }
                    val returnedUserId = obj["user"]?.jsonObject
                        ?.get("id")?.jsonPrimitive?.contentOrNull
                    require(isSupabaseRefreshIdentityCurrent(current.user_id, returnedUserId)) {
                        "Le compte Supabase retourné pendant le renouvellement ne correspond pas à la session active."
                    }
                    val updated = Session(
                        access_token = access,
                        refresh_token = refresh,
                        token_type = obj["token_type"]?.jsonPrimitive?.contentOrNull ?: "bearer",
                        expires_in = obj["expires_in"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 3600L,
                        email = obj["user"]?.jsonObject?.get("email")?.jsonPrimitive?.contentOrNull ?: current.email,
                        user_id = obj["user"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull ?: current.user_id
                    )
                    // Do not overwrite a session changed by sign-out or a new sign-in
                    // while the network request was in flight.
                    val latest = readSession()
                    if (latest?.refresh_token != current.refresh_token ||
                        latest.access_token != current.access_token
                    ) {
                        error("La session a changé pendant son actualisation. Réessaie.")
                    }
                    saveSession(updated)
                    updated
                }
            }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
        }
    }



    /** Loads current-revision verification counts for every alliance member. */
    suspend fun fetchAllianceProfileVerifications(
        allianceId: String
    ): Result<List<AllianceProfileVerification>> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedAllianceId = allianceId.trim()
            require(isUuid(normalizedAllianceId)) { "Identifiant d'alliance invalide." }
            val result = callAllianceRpcJson("fetch_alliance_profile_verifications", buildJsonObject {
                put("p_alliance_id", normalizedAllianceId)
            }).getOrThrow()
            result.jsonArray.map { element ->
                val item = element.jsonObject
                val memberId = item["member_user_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                require(isUuid(memberId)) { "Le serveur a retourné un membre invalide." }
                val confirmations = item["confirmations"]?.jsonArray.orEmpty().map { confirmation ->
                    val value = confirmation.jsonObject
                    val verifierId = value["verifier_user_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val verifierName = value["verifier_name"]?.jsonPrimitive?.contentOrNull
                        ?.trim()?.takeIf { it.isNotEmpty() }?.take(40) ?: "Membre"
                    val verifiedAt = value["verified_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    require(isUuid(verifierId) && verifierId != memberId) {
                        "Le serveur a retourné un vérificateur invalide."
                    }
                    require(verifiedAt.isNotBlank() && verifiedAt.length <= 64) { "Date de vérification invalide." }
                    AllianceProfileConfirmation(verifierId, verifierName, verifiedAt)
                }
                val count = item["verification_count"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                    ?: error("Nombre de confirmations invalide.")
                val verified = item["verified"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull()
                    ?: error("Statut de vérification invalide.")
                require(count in 0..5 && count == confirmations.size) {
                    "Le nombre de confirmations retourné est incohérent."
                }
                require(confirmations.map { it.verifierUserId }.distinct().size == confirmations.size) {
                    "Le serveur a retourné des confirmations en double."
                }
                require(verified == (count >= 2)) { "Le statut de vérification est incohérent." }
                AllianceProfileVerification(
                    memberUserId = memberId,
                    profileUpdatedAt = item["profile_updated_at"]?.jsonPrimitive?.contentOrNull,
                    confirmationCount = count,
                    verified = verified,
                    confirmations = confirmations
                )
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    /** Adds one distinct member's confirmation for the latest synchronized profile revision. */
    suspend fun verifyAllianceMemberProfile(
        allianceId: String,
        memberUserId: String
    ): Result<AllianceProfileVerificationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedAllianceId = allianceId.trim()
            val normalizedMemberId = memberUserId.trim()
            require(isUuid(normalizedAllianceId)) { "Identifiant d'alliance invalide." }
            require(isUuid(normalizedMemberId)) { "Identifiant de membre invalide." }
            val result = callAllianceRpcJson("verify_alliance_member_profile", buildJsonObject {
                put("p_alliance_id", normalizedAllianceId)
                put("p_member_user_id", normalizedMemberId)
            }).getOrThrow().jsonObject
            val count = result["count"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                ?: error("Nombre de confirmations invalide.")
            val verified = result["verified"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull()
                ?: error("Statut de vérification invalide.")
            val alreadyConfirmed = result["already_confirmed"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull()
                ?: error("Résultat de confirmation invalide.")
            require(count in 0..5 && verified == (count >= 2)) {
                "Le résultat de vérification retourné est incohérent."
            }
            AllianceProfileVerificationResult(count, verified, alreadyConfirmed)
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    /** Creates the alliance and assigns its creator as R5 atomically on the server. */
    suspend fun createAlliance(serverNumber: String, allianceName: String): Result<String> = runCatching {
        val normalizedServer = serverNumber.trim()
        val normalizedTag = allianceName.trim()
        require(normalizedServer.matches(Regex("^[0-9]{1,6}$"))) {
            "Le numéro de serveur doit contenir 1 à 6 chiffres."
        }
        require(normalizedTag.length in 1..12) {
            "Le tag d'alliance doit contenir de 1 à 12 caractères."
        }
        callAllianceRpc("create_alliance_as_r5", buildJsonObject {
            put("p_server_number", normalizedServer)
            put("p_alliance_tag", normalizedTag)
        }).getOrThrow()
    }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)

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
                    val gameRank = obj["game_rank"]?.jsonPrimitive?.contentOrNull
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
                    val rank = rawRank?.trim()?.uppercase()?.let { value -> AllianceRank.entries.firstOrNull { it.name == value } }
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
                                    }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).getOrDefault("")
                                }.orEmpty()
                                if (skills.isBlank()) name else "$name: $skills"
                            }.take(6000)
                        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).getOrDefault("")
                    }.orEmpty()
                    val robotSummary = profile?.get("robot_data")?.let { element ->
                        runCatching {
                            element.jsonObject["summary"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).getOrDefault("")
                    }.orEmpty()
                    AlliancePlayerProfile(
                        id = userId,
                        playerName = profile?.get("player_name")?.jsonPrimitive?.contentOrNull
                            ?.takeIf { it.isNotBlank() } ?: "Membre ${userId.take(8)}",
                        rank = rank,
                        powerText = profile?.get("power_text")?.jsonPrimitive?.contentOrNull.orEmpty(),
                        heroSkillSummary = heroSummary,
                        robotSummary = robotSummary,
                        updatedAtIso = profile?.get("updated_at")?.jsonPrimitive?.contentOrNull.orEmpty()
                    )
                }
            }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
        }

    suspend fun createAllianceInvite(allianceId: String, maxUses: Int = 1): Result<String> = runCatching {
        val normalizedAllianceId = allianceId.trim()
        require(isUuid(normalizedAllianceId)) { "Identifiant d'alliance invalide." }
        require(maxUses in 1..105) { "Le nombre d'utilisations doit être compris entre 1 et 105." }
        callAllianceRpc("create_alliance_invite", buildJsonObject {
            put("p_alliance_id", normalizedAllianceId)
            put("p_max_uses", maxUses)
        }).getOrThrow()
    }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)

    suspend fun acceptAllianceInvite(token: String): Result<String> = runCatching {
        val normalizedToken = token.trim()
        require(normalizedToken.isNotEmpty()) { "Le code d'invitation est obligatoire." }
        callAllianceRpc("accept_alliance_invite", buildJsonObject {
            put("p_token", normalizedToken)
        }).getOrThrow()
    }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)

    /** Recover all server-confirmed alliance memberships for the signed-in user. */
    suspend fun fetchMyAllianceMemberships(): Result<List<AllianceMembership>> = withContext(Dispatchers.IO) {
        runCatching {
            val active = refreshSession().getOrThrow()
            require(isUuid(active.user_id)) { "Compte Supabase invalide." }
            val request = Request.Builder()
                .url("$BASE_URL/rest/v1/alliance_members?select=alliance_id,game_rank&user_id=eq.${active.user_id}&order=created_at.asc")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .get().build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error(extractApiError(body, response.code))
                json.parseToJsonElement(body).jsonArray.mapNotNull { row ->
                    val obj = row.jsonObject
                    val allianceId = obj["alliance_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (!isUuid(allianceId)) null else AllianceMembership(
                        allianceId = allianceId,
                        rank = obj["game_rank"]?.jsonPrimitive?.contentOrNull
                            ?.trim()?.uppercase()?.takeIf { it in setOf("R1", "R2", "R3", "R4", "R5") }
                    )
                }
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    /** Reads only the signed-in user's own join requests, including their review status. */
    suspend fun fetchMyAllianceJoinRequests(): Result<List<MyAllianceJoinRequest>> = withContext(Dispatchers.IO) {
        runCatching {
            val active = refreshSession().getOrThrow()
            require(isUuid(active.user_id)) { "Compte Supabase invalide." }
            val request = Request.Builder()
                .url("$BASE_URL/rest/v1/alliance_join_requests?select=id,alliance_id,player_name,requested_rank,status,created_at&user_id=eq.${active.user_id}&order=created_at.desc&limit=20")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .get().build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error(extractApiError(body, response.code))
                json.parseToJsonElement(body).jsonArray.mapNotNull { row ->
                    val obj = row.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val allianceId = obj["alliance_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (!isUuid(id) || !isUuid(allianceId)) null else MyAllianceJoinRequest(
                        id = id,
                        allianceId = allianceId,
                        playerName = obj["player_name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        requestedRank = normalizeRequestedAllianceRank(obj["requested_rank"]?.jsonPrimitive?.contentOrNull),
                        status = obj["status"]?.jsonPrimitive?.contentOrNull
                            ?.lowercase()?.takeIf { it in setOf("pending", "approved", "rejected") } ?: "pending",
                        createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    )
                }
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    /** Cancels only the signed-in user's still-pending request; approval/rejection races are serialized by the server row lock. */
    suspend fun cancelMyAllianceJoinRequest(requestId: String): Result<Boolean> = runCatching {
        val normalizedId = requestId.trim()
        require(isUuid(normalizedId)) { "Identifiant de demande invalide." }
        callAllianceRpc("cancel_my_alliance_join_request", buildJsonObject {
            put("p_request_id", normalizedId)
        }).getOrThrow().toBooleanStrictOrNull()
            ?: error("Le serveur n'a pas confirmé l'annulation.")
    }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)

    /** A player can request membership, but cannot assign their own effective alliance rank. */
    suspend fun submitAllianceJoinRequest(
        serverNumber: String,
        allianceTag: String,
        playerName: String,
        requestedRank: String
    ): Result<String> = runCatching {
        val normalizedServer = serverNumber.trim()
        val normalizedTag = allianceTag.trim()
        val normalizedPlayerName = playerName.trim()
        val normalizedRank = requestedRank.trim().uppercase()
        require(normalizedServer.matches(Regex("^[0-9]{1,6}$"))) {
            "Le numéro de serveur doit contenir 1 à 6 chiffres."
        }
        require(normalizedTag.length in 1..12) {
            "Le tag d'alliance doit contenir de 1 à 12 caractères."
        }
        require(normalizedPlayerName.length in 1..40) {
            "Le nom du joueur doit contenir de 1 à 40 caractères."
        }
        require(normalizedRank in setOf("R1", "R2", "R3", "R4", "R5")) {
            "Rang demandé invalide."
        }
        callAllianceRpc("submit_alliance_join_request", buildJsonObject {
            put("p_server_number", normalizedServer)
            put("p_alliance_tag", normalizedTag)
            put("p_player_name", normalizedPlayerName)
            put("p_requested_rank", normalizedRank)
        }).getOrThrow()
    }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)

    suspend fun fetchPendingAllianceJoinRequests(allianceId: String): Result<List<AllianceJoinRequest>> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(allianceId.matches(Regex("[0-9a-fA-F-]{36}"))) { "Identifiant d'alliance invalide." }
                val active = refreshSession().getOrThrow()
                val request = Request.Builder()
                    .url("$BASE_URL/rest/v1/alliance_join_requests?select=id,player_name,requested_rank,created_at&alliance_id=eq.$allianceId&status=eq.pending&order=created_at.asc")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${active.access_token}")
                    .get().build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error(extractApiError(body, response.code))
                    // The request may finish after sign-out or an account switch.
                    // Do not hand its rows to a caller that may now be operating
                    // under a different local account.
                    require(isCloudArchiveSessionCurrent(active.user_id, readSession()?.user_id)) {
                        "Le compte Supabase a changé pendant la lecture des profils. Recharge la liste."
                    }
                    json.parseToJsonElement(body).jsonArray.map { row ->
                        val obj = row.jsonObject
                        AllianceJoinRequest(
                            id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            playerName = obj["player_name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            requestedRank = normalizeRequestedAllianceRank(obj["requested_rank"]?.jsonPrimitive?.contentOrNull),
                            createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        )
                    }
                }
            }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
        }

    suspend fun reviewAllianceJoinRequest(
        requestId: String,
        approve: Boolean,
        approvedRank: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedRequestId = requestId.trim()
            require(normalizedRequestId.matches(
                Regex("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
            )) { "Identifiant de demande invalide." }
            val normalizedRank = approvedRank.trim().uppercase()
            if (approve) {
                require(normalizedRank in setOf("R1", "R2", "R3", "R4", "R5")) {
                    "Rang attribué invalide."
                }
            }
            callAllianceRpc("review_alliance_join_request", buildJsonObject {
                put("p_request_id", normalizedRequestId)
                put("p_approve", approve)
                put("p_approved_rank", normalizedRank)
            }).getOrThrow()
            Unit
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    suspend fun fetchMyAllianceRank(allianceId: String): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            require(allianceId.matches(Regex("[0-9a-fA-F-]{36}"))) { "Identifiant d'alliance invalide." }
            val active = refreshSession().getOrThrow()
            val request = Request.Builder()
                .url("$BASE_URL/rest/v1/alliance_members?select=game_rank&alliance_id=eq.$allianceId&user_id=eq.${active.user_id}&limit=1")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .get().build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error(extractApiError(body, response.code))
                json.parseToJsonElement(body).jsonArray.firstOrNull()
                    ?.jsonObject?.get("game_rank")?.jsonPrimitive?.contentOrNull
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    suspend fun fetchAllianceMessages(allianceId: String): Result<List<AllianceMessage>> = withContext(Dispatchers.IO) {
        runCatching {
            require(isUuid(allianceId)) { "Identifiant d'alliance invalide." }
            val active = refreshSession().getOrThrow()
            val request = Request.Builder()
                .url("$BASE_URL/rest/v1/alliance_messages?select=id,author_user_id,author_name,title,body,category,is_pinned,created_at&alliance_id=eq.$allianceId&order=is_pinned.desc,created_at.desc&limit=100")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .get().build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error(extractApiError(body, response.code))
                json.parseToJsonElement(body).jsonArray.map { row ->
                    val obj = row.jsonObject
                    AllianceMessage(
                        id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        authorUserId = obj["author_user_id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        authorName = obj["author_name"]?.jsonPrimitive?.contentOrNull ?: "Membre",
                        title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        body = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        category = obj["category"]?.jsonPrimitive?.contentOrNull ?: "general",
                        isPinned = obj["is_pinned"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false,
                        createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    )
                }
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    suspend fun fetchAllianceMemberNotifications(allianceId: String): Result<List<AllianceMemberNotification>> = withContext(Dispatchers.IO) {
        runCatching {
            require(isUuid(allianceId)) { "Identifiant d'alliance invalide." }
            val active = refreshSession().getOrThrow()
            val request = Request.Builder()
                .url("$BASE_URL/rest/v1/alliance_member_notifications?select=id,title,body,category,author_name,created_at,read_at&alliance_id=eq.$allianceId&order=created_at.desc&limit=100")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .get().build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error(extractApiError(body, response.code))
                json.parseToJsonElement(body).jsonArray.map { row ->
                    val obj = row.jsonObject
                    AllianceMemberNotification(
                        id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        body = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        category = obj["category"]?.jsonPrimitive?.contentOrNull ?: "general",
                        authorName = obj["author_name"]?.jsonPrimitive?.contentOrNull ?: "Membre",
                        createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        readAt = obj["read_at"]?.jsonPrimitive?.contentOrNull
                    )
                }
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    suspend fun markAllianceNotificationRead(notificationId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(isUuid(notificationId)) { "Identifiant de notification invalide." }
            val active = refreshSession().getOrThrow()
            val payload = buildJsonObject { put("read_at", Instant.now().toString()) }
            val request = Request.Builder()
                .url("$BASE_URL/rest/v1/alliance_member_notifications?id=eq.$notificationId")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .header("Content-Type", "application/json")
                .header("Prefer", "return=minimal")
                .patch(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error(extractApiError(body, response.code))
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    /** Register this installation's FCM token under the currently authenticated user. */
    suspend fun registerFcmToken(token: String, deviceId: String): Result<Unit> = withContext(Dispatchers.IO) {
        fcmTokenMutex.withLock {
            runCatching {
                require(token.length in 20..4096) { "Jeton FCM invalide." }
                require(isUuid(deviceId)) { "Identifiant d'installation invalide." }
                val active = refreshSession().getOrThrow()
                require(isUuid(active.user_id)) { "Compte Supabase invalide." }
                val payload = buildJsonObject {
                    put("user_id", active.user_id)
                    put("device_id", deviceId)
                    put("fcm_token", token)
                    put("updated_at", Instant.now().toString())
                }
                val request = Request.Builder()
                    .url("$BASE_URL/rest/v1/alliance_push_tokens?on_conflict=user_id,device_id")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${active.access_token}")
                    .header("Content-Type", "application/json")
                    .header("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error(extractApiError(body, response.code))
                }
            }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
        }
    }

    /** Dispatch a durable, already-authorized broadcast through the secured Edge Function. */
    suspend fun sendAlliancePush(messageId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(isUuid(messageId)) { "Identifiant d'annonce invalide." }
            val active = refreshSession().getOrThrow()
            val payload = buildJsonObject { put("message_id", messageId) }
            val request = Request.Builder()
                .url("$BASE_URL/functions/v1/send-alliance-push")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error(extractApiError(body, response.code))
                val delivery = runCatching { org.json.JSONObject(body) }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).getOrNull()
                    ?: error("Réponse de livraison push invalide.")
                val sent = delivery.optInt("sent", 0)
                val failed = delivery.optInt("failed", 0)
                check(sent > 0 && failed == 0) {
                    "Aucune livraison push confirmée (appareils non inscrits ou erreurs FCM)."
                }
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    suspend fun postAllianceAnnouncement(
        allianceId: String,
        title: String,
        body: String,
        category: String,
        pinned: Boolean,
        sendToAll: Boolean = false
    ): Result<String> = runCatching {
        val normalizedAllianceId = allianceId.trim()
        require(isUuid(normalizedAllianceId)) { "Identifiant d'alliance invalide." }
        val normalizedTitle = title.trim()
        val normalizedBody = body.trim()
        val normalizedCategory = category.trim().lowercase()
        require(normalizedTitle.isNotEmpty() && normalizedTitle.length <= 120) {
            "Le titre doit contenir entre 1 et 120 caractères."
        }
        require(normalizedBody.isNotEmpty() && normalizedBody.length <= 2000) {
            "Le message doit contenir entre 1 et 2000 caractères."
        }
        require(normalizedCategory in setOf("general", "event", "war", "rules", "recruitment")) {
            "Catégorie de message invalide."
        }
        callAllianceRpc("post_alliance_announcement", buildJsonObject {
            put("p_alliance_id", normalizedAllianceId)
            put("p_title", normalizedTitle)
            put("p_body", normalizedBody)
            put("p_category", normalizedCategory)
            put("p_is_pinned", pinned)
            put("p_send_to_all", sendToAll)
        }).getOrThrow()
    }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)

    suspend fun setAllianceMessagePinned(messageId: String, pinned: Boolean): Result<Unit> = runCatching {
        val normalizedMessageId = messageId.trim()
        require(isUuid(normalizedMessageId)) { "Identifiant de message invalide." }
        callAllianceRpc("set_alliance_message_pinned", buildJsonObject {
            put("p_message_id", normalizedMessageId)
            put("p_is_pinned", pinned)
        }).getOrThrow()
        Unit
    }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)

    suspend fun deleteAllianceMessage(messageId: String): Result<Unit> = runCatching {
        val normalizedMessageId = messageId.trim()
        require(isUuid(normalizedMessageId)) { "Identifiant de message invalide." }
        callAllianceRpc("delete_alliance_message", buildJsonObject {
            put("p_message_id", normalizedMessageId)
        }).getOrThrow()
        Unit
    }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)

    suspend fun transferAllianceR5(allianceId: String, newR5UserId: String): Result<Unit> = runCatching {
        val normalizedAllianceId = allianceId.trim()
        val normalizedUserId = newR5UserId.trim()
        require(isUuid(normalizedAllianceId)) { "Identifiant d'alliance invalide." }
        require(isUuid(normalizedUserId)) { "Identifiant du nouveau R5 invalide." }
        callAllianceRpc("transfer_alliance_r5", buildJsonObject {
            put("p_alliance_id", normalizedAllianceId)
            put("p_new_r5_user_id", normalizedUserId)
        }).getOrThrow()
        Unit
    }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)

    suspend fun setAllianceMemberRank(
        allianceId: String,
        targetUserId: String,
        newRank: String
    ): Result<Unit> = runCatching {
        val normalizedAllianceId = allianceId.trim()
        val normalizedUserId = targetUserId.trim()
        val normalizedRank = newRank.trim().uppercase()
        require(isUuid(normalizedAllianceId)) { "Identifiant d'alliance invalide." }
        require(isUuid(normalizedUserId)) { "Identifiant du membre invalide." }
        require(normalizedRank in setOf("R1", "R2", "R3", "R4", "R5")) { "Rang attribué invalide." }
        callAllianceRpc("set_alliance_member_rank", buildJsonObject {
            put("p_alliance_id", normalizedAllianceId)
            put("p_target_user_id", normalizedUserId)
            put("p_new_rank", normalizedRank)
        }).getOrThrow()
        Unit
    }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)

    suspend fun isAppDeveloper(): Result<Boolean> = callAllianceRpc("is_app_developer", buildJsonObject {}).map { it == "true" }

    suspend fun submitAppImprovement(
        title: String,
        description: String,
        category: String,
        aiSummary: String,
        aiCategory: String,
        aiQuestions: List<String>,
        sourceLanguage: String = "fr"
    ): Result<String> = callAllianceRpc("submit_app_improvement", buildJsonObject {
        put("p_title", title.trim())
        put("p_description", description.trim())
        put("p_category", category)
        put("p_ai_summary", aiSummary.take(1200))
        put("p_ai_category", aiCategory)
        put("p_source_language", sourceLanguage)
        put("p_ai_questions", kotlinx.serialization.json.JsonArray(aiQuestions.take(5).map { kotlinx.serialization.json.JsonPrimitive(it.take(240)) })
        )
    })

    suspend fun fetchAppImprovementRequests(includeAuthorNames: Boolean = false): Result<List<ImprovementRequest>> = withContext(Dispatchers.IO) {
        runCatching {
            val active = refreshSession().getOrThrow()
            fun loadRequests(includeIdeaMetadata: Boolean): List<ImprovementRequest> {
                val fields = "id,user_id,title,description,category,status,developer_reply,ai_summary,ai_category,ai_questions,created_at" +
                    if (includeIdeaMetadata) ",attachment_path,source_language,developer_reply_language" else ""
                val request = Request.Builder()
                    .url("$BASE_URL/rest/v1/app_improvement_requests?select=$fields&order=created_at.desc&limit=100")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${active.access_token}")
                    .get().build()
                return client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        if (includeIdeaMetadata &&
                            (body.contains("attachment_path", ignoreCase = true) ||
                                body.contains("source_language", ignoreCase = true) ||
                                body.contains("developer_reply_language", ignoreCase = true) ||
                                body.contains("PGRST204", ignoreCase = true) ||
                                body.contains("42703", ignoreCase = true))
                        ) throw MissingIdeaColumnsException()
                        error(extractApiError(body, response.code))
                    }
                    json.parseToJsonElement(body).jsonArray.map { row ->
                        val obj = row.jsonObject
                        ImprovementRequest(
                            id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            userId = obj["user_id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            category = obj["category"]?.jsonPrimitive?.contentOrNull ?: "other",
                            status = obj["status"]?.jsonPrimitive?.contentOrNull ?: "pending",
                            developerReply = obj["developer_reply"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            aiSummary = obj["ai_summary"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            aiCategory = obj["ai_category"]?.jsonPrimitive?.contentOrNull ?: "other",
                            aiQuestions = obj["ai_questions"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty(),
                            createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            attachmentPath = if (includeIdeaMetadata) obj["attachment_path"]?.jsonPrimitive?.contentOrNull.orEmpty() else "",
                            sourceLanguage = if (includeIdeaMetadata) obj["source_language"]?.jsonPrimitive?.contentOrNull ?: "fr" else "fr",
                            developerReplyLanguage = if (includeIdeaMetadata) obj["developer_reply_language"]?.jsonPrimitive?.contentOrNull ?: "fr" else "fr"
                        )
                    }
                }
            }
            val requests = try {
                loadRequests(includeIdeaMetadata = true)
            } catch (_: MissingIdeaColumnsException) {
                // Compatibility fallback for older deployments that have not yet
                // received the idea metadata columns; the original text still loads safely.
                loadRequests(includeIdeaMetadata = false)
            }
            if (requests.isEmpty()) return@runCatching requests

            // History is read through RLS: only the proposal author and the developer can see it.
            // If the history migration is not installed yet, preserve compatibility with the latest-reply fields.
            val requestIds = requests.map { it.id }.filter { isUuid(it) }.distinct().take(100)
            val withReplyHistory = if (requestIds.isEmpty()) requests else runCatching {
                val filter = URLEncoder.encode("in.(" + requestIds.joinToString(",") + ")", "UTF-8")
                val historyRequest = Request.Builder()
                    .url("$BASE_URL/rest/v1/app_improvement_replies?select=id,request_id,author_id,reply_text,reply_language,created_at&request_id=$filter&order=created_at.asc,id.asc")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${active.access_token}")
                    .get().build()
                client.newCall(historyRequest).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error(extractApiError(body, response.code))
                    json.parseToJsonElement(body).jsonArray.map { row ->
                        val obj = row.jsonObject
                        ImprovementReply(
                            id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            requestId = obj["request_id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            authorId = obj["author_id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            text = obj["reply_text"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            language = obj["reply_language"]?.jsonPrimitive?.contentOrNull ?: "fr",
                            createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        )
                    }
                }
            }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).getOrNull()?.groupBy { it.requestId }?.let { grouped ->
                requests.map { request -> request.copy(replyHistory = grouped[request.id].orEmpty()) }
            } ?: requests

            if (!includeAuthorNames || withReplyHistory.isEmpty()) return@runCatching withReplyHistory
            val ids = withReplyHistory.map { it.userId }.filter { isUuid(it) }.distinct().take(100)
            if (ids.isEmpty()) return@runCatching withReplyHistory
            val namesResult = callAllianceRpcJson("fetch_app_improvement_author_names", buildJsonObject {
                put("p_user_ids", kotlinx.serialization.json.JsonArray(ids.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            })
            val names = namesResult.getOrNull()?.jsonArray?.associate { row ->
                val item = row.jsonObject
                val id = item["user_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val name = item["player_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                id to name.takeIf { it.isNotBlank() }?.take(80).orEmpty()
            }
            withReplyHistory.map { request -> request.copy(authorName = names?.get(request.userId).orEmpty().ifBlank { "Joueur" }) }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    /**
     * Uploads one private image for an already-created suggestion. The server verifies
     * ownership and the request ID before associating the object with the row.
     */
    suspend fun uploadAppImprovementAttachment(
        requestId: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(isUuid(requestId)) { "Identifiant de proposition invalide." }
            require(mimeType in setOf("image/jpeg", "image/png", "image/webp")) { "Format d'image non pris en charge." }
            require(bytes.isNotEmpty() && bytes.size <= 5 * 1024 * 1024) { "La photo doit peser au maximum 5 Mo." }
            val active = refreshSession().getOrThrow()
            require(active.user_id.isNotBlank()) { "Reconnecte-toi pour joindre une photo." }
            val extension = when (mimeType) {
                "image/jpeg" -> "jpg"
                "image/png" -> "png"
                else -> "webp"
            }
            // Stable path makes retries idempotent: a previous upload that succeeded
            // before a network/association failure can be safely associated on retry.
            val objectPath = "${active.user_id}/${requestId}/attachment.$extension"
            val encodedPath = objectPath.split("/").joinToString("/") {
                URLEncoder.encode(it, "UTF-8").replace("+", "%20")
            }
            val upload = Request.Builder()
                .url("$BASE_URL/storage/v1/object/app-improvement-attachments/$encodedPath")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .header("Content-Type", mimeType)
                .header("x-upsert", "false")
                .post(bytes.toRequestBody(mimeType.toMediaType()))
                .build()
            client.newCall(upload).execute().use { response ->
                val body = response.body?.string().orEmpty()
                // HTTP 409 means this exact per-request object already exists, which is
                // expected when retrying after upload succeeded but association failed.
                if (!response.isSuccessful && response.code != 409) {
                    error(extractApiError(body, response.code))
                }
            }
            val associate = Request.Builder()
                .url("$BASE_URL/rest/v1/rpc/set_app_improvement_attachment")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .header("Content-Type", "application/json")
                .post(buildJsonObject {
                    put("p_request_id", requestId)
                    put("p_attachment_path", objectPath)
                }.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(associate).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error(extractApiError(body, response.code))
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    /** Returns a short-lived URL; the Storage bucket remains private. */
    suspend fun createAppImprovementAttachmentUrl(objectPath: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(objectPath.matches(Regex("[0-9a-fA-F-]{36}/[0-9a-fA-F-]{36}/attachment\\.(jpg|png|webp)"))) {
                    "Chemin de photo invalide."
                }
                val active = refreshSession().getOrThrow()
                val encodedPath = objectPath.split("/").joinToString("/") {
                    URLEncoder.encode(it, "UTF-8").replace("+", "%20")
                }
                val request = Request.Builder()
                    .url("$BASE_URL/storage/v1/object/sign/app-improvement-attachments/$encodedPath")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${active.access_token}")
                    .header("Content-Type", "application/json")
                    .post("""{"expiresIn":300}""".toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error(extractApiError(body, response.code))
                    val signed = json.parseToJsonElement(body).jsonObject["signedURL"]?.jsonPrimitive?.contentOrNull
                        ?: error("Le serveur n'a pas fourni de lien temporaire.")
                    if (signed.startsWith("http://") || signed.startsWith("https://")) signed
                    else "$BASE_URL$signed"
                }
            }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
        }

    suspend fun reviewAppImprovement(
        requestId: String,
        status: String,
        reply: String,
        replyLanguage: String = "fr"
    ): Result<Unit> =
        callAllianceRpc("review_app_improvement", buildJsonObject {
            put("p_request_id", requestId)
            put("p_status", status)
            put("p_developer_reply", reply.take(3000))
            put("p_reply_language", replyLanguage)
        }).map { Unit }

    suspend fun deleteAppImprovement(requestId: String): Result<Unit> =
        callAllianceRpc("delete_app_improvement", buildJsonObject {
            put("p_request_id", requestId)
        }).map { Unit }

    private suspend fun callAllianceRpc(functionName: String, payload: kotlinx.serialization.json.JsonObject): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(functionName in setOf("is_app_developer", "submit_app_improvement", "review_app_improvement", "delete_app_improvement", "create_alliance_as_r5", "transfer_alliance_r5", "create_alliance_invite", "accept_alliance_invite", "submit_alliance_join_request", "review_alliance_join_request", "post_alliance_message", "post_alliance_announcement", "set_alliance_message_pinned", "delete_alliance_message", "set_alliance_member_rank", "cancel_my_alliance_join_request")) {
                    "Action d'alliance non autorisée."
                }
                require(payload.toString().length <= 4096) { "Données d'action d'alliance trop longues." }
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
                    runCatching { json.parseToJsonElement(body).jsonPrimitive.contentOrNull }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
                        .getOrNull()?.takeIf { it.isNotBlank() }
                        ?: error("Le serveur n'a pas retourné le résultat attendu.")
                }
            }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
        }

    private suspend fun callAllianceRpcJson(
        functionName: String,
        payload: kotlinx.serialization.json.JsonObject
    ): Result<kotlinx.serialization.json.JsonElement> = withContext(Dispatchers.IO) {
        runCatching {
            require(functionName in setOf("fetch_alliance_profile_verifications", "verify_alliance_member_profile", "fetch_app_improvement_author_names")) {
                "Action de vérification non autorisée."
            }
            require(payload.toString().length <= 4096) { "Données de vérification trop longues." }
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
                json.parseToJsonElement(body)
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    private fun isUuid(value: String): Boolean =
        value.matches(Regex("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"))

    private fun extractApiError(body: String, code: Int): String {
        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).getOrNull()
        val serverMessage = obj?.get("message")?.jsonPrimitive?.contentOrNull
            ?: obj?.get("msg")?.jsonPrimitive?.contentOrNull
            ?: obj?.get("details")?.jsonPrimitive?.contentOrNull
            ?: "Erreur serveur (HTTP $code)."
        return localizeServerError(serverMessage)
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
                    val parsed = runCatching { json.parseToJsonElement(body).jsonObject }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).getOrNull()
                    val message = parsed?.get("message")?.jsonPrimitive?.contentOrNull
                        ?: parsed?.get("details")?.jsonPrimitive?.contentOrNull
                        ?: parsed?.get("hint")?.jsonPrimitive?.contentOrNull
                        ?: "Synchronisation refusée (HTTP ${response.code})."
                    error(message)
                }
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }


    /** A cloud save belongs to one game profile, not to the whole login account. */
    data class GameAccountProfileCloud(
        val profileId: String,
        val profileName: String,
        val stateJson: String,
        val updatedAt: String,
        val ownerUserId: String
    )

    /**
     * Reads only the signed-in user's game profiles. The legacy player_profiles row
     * is deliberately not touched by these methods.
     */
    suspend fun fetchGameAccountProfiles(expectedUserId: String): Result<List<GameAccountProfileCloud>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val active = refreshSession().getOrThrow()
                require(active.user_id.isNotBlank()) { "Identifiant du compte absent." }
                CloudProfileBatchIdentity(expectedUserId).requireSameAccount(active.user_id)
                val request = Request.Builder()
                    .url("$BASE_URL/rest/v1/game_account_profiles?select=profile_id,profile_name,state,updated_at&user_id=eq.${active.user_id}&order=updated_at.desc")
                    .header("apikey", PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer ${active.access_token}")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error(extractApiError(body, response.code))
                    json.parseToJsonElement(body).jsonArray.map { row ->
                        val obj = row.jsonObject
                        GameAccountProfileCloud(
                            profileId = obj["profile_id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            profileName = obj["profile_name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            stateJson = obj["state"]?.toString() ?: "{}",
                            updatedAt = obj["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            // RLS scopes this response to the authenticated user whose ID
                            // was captured for this request; retain it for safe restore attribution.
                            ownerUserId = active.user_id
                        )
                    }
                }
            }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
        }

    /**
     * Produces a short-lived-in-practice proof only when a fresh authenticated listing
     * confirms that this exact account has no game profiles. The caller must still
     * request explicit user confirmation and re-check the snapshot before claiming.
     */
    suspend fun verifyCloudAccountEmpty(expectedUserId: String): Result<CloudAccountEmptyProof> =
        withContext(Dispatchers.IO) {
            runCatching {
                val profiles = fetchGameAccountProfiles(expectedUserId).getOrThrow()
                val currentUserId = currentSession()?.user_id
                require(currentUserId == expectedUserId) {
                    "Le compte a changé pendant la vérification du cloud."
                }
                require(profiles.isEmpty()) {
                    "Ce compte possède déjà des profils cloud. Utilise la procédure d'adoption."
                }
                CloudAccountEmptyProof.verified(expectedUserId)
            }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
        }

    /**
     * Saves one stable profile ID. Callers must first persist a local backup;
     * no remote profile is deleted and no legacy player_profiles row is changed.
     */
    suspend fun syncGameAccountProfile(
        profileId: String,
        profileName: String,
        stateJson: String,
        expectedUserId: String,
        expectedRemoteUpdatedAt: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(profileId.matches(Regex("[A-Za-z0-9_-]{8,80}"))) { "Identifiant de profil invalide." }
            require(profileName.trim().length in 1..32) { "Le nom du profil doit contenir de 1 à 32 caractères." }
            require(stateJson.toByteArray(Charsets.UTF_8).size <= 750_000) { "Sauvegarde trop volumineuse pour une synchronisation fiable." }
            require(expectedRemoteUpdatedAt == null ||
                expectedRemoteUpdatedAt.isNotBlank() && expectedRemoteUpdatedAt.length <= 80
            ) { "Révision cloud attendue invalide." }
            val state = json.parseToJsonElement(stateJson)
            require(state is kotlinx.serialization.json.JsonObject) { "Format de sauvegarde invalide." }
            val active = refreshSession().getOrThrow()
            require(active.user_id.isNotBlank()) { "Identifiant du compte absent. Reconnecte-toi." }
            CloudProfileBatchIdentity(expectedUserId).requireSameAccount(active.user_id)

            fun queryValue(value: String): String =
                URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

            val rowUrl = "$BASE_URL/rest/v1/game_account_profiles?select=updated_at,profile_name,state" +
                "&user_id=eq.${queryValue(active.user_id)}&profile_id=eq.${queryValue(profileId)}"
            val lookup = Request.Builder()
                .url(rowUrl)
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .get()
                .build()
            val existingRow = client.newCall(lookup).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error("HTTP ${response.code}: ${extractApiError(body, response.code)}")
                val rows = json.parseToJsonElement(body).jsonArray
                require(rows.size <= 1) { "Plusieurs sauvegardes cloud portent le même identifiant. Synchronisation bloquée." }
                rows.singleOrNull()?.jsonObject
            }
            val existingUpdatedAt = existingRow?.get("updated_at")?.jsonPrimitive?.contentOrNull
                ?: if (existingRow == null) null else error("Date de sauvegarde cloud absente ou invalide.")

            // If the previous request committed but its response was lost, acknowledge
            // the exact same content instead of turning a harmless retry into a conflict.
            // JsonElement equality compares JSON structure, not whitespace or key order.
            val remoteState = existingRow?.get("state")
            val acknowledgedRevision = existingUpdatedAt?.takeIf { it.isNotBlank() }
            if (existingRow != null && acknowledgedRevision != null &&
                isCloudProfilePayloadAlreadyApplied(
                    remoteProfileName = existingRow["profile_name"]?.jsonPrimitive?.contentOrNull,
                    remoteState = remoteState,
                    expectedProfileName = profileName,
                    expectedState = state
                )
            ) {
                require(currentSession()?.user_id == active.user_id) {
                    "Le compte a changé pendant la synchronisation. Reconnecte-toi avant de continuer."
                }
                return@runCatching acknowledgedRevision
            }

            // A compare-and-swap against the last locally acknowledged revision prevents
            // this device from silently replacing a newer edit made by another device.
            requireMatchingCloudRevision(expectedRemoteUpdatedAt, existingUpdatedAt)

            val payload = buildJsonObject {
                put("user_id", active.user_id)
                put("profile_id", profileId)
                put("profile_name", profileName.trim())
                put("state", state)
                put("updated_at", Instant.now().toString())
            }
            val request = if (existingUpdatedAt == null) {
                // A concurrent first upload wins; never turn a create into an overwrite.
                Request.Builder()
                    .url("$BASE_URL/rest/v1/game_account_profiles?on_conflict=user_id,profile_id")
                    .header("Prefer", "resolution=ignore-duplicates,return=representation")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
            } else {
                // Compare-and-swap: update only the exact revision we just read.
                Request.Builder()
                    .url("$BASE_URL/rest/v1/game_account_profiles?user_id=eq.${queryValue(active.user_id)}" +
                        "&profile_id=eq.${queryValue(profileId)}&updated_at=eq.${queryValue(existingUpdatedAt)}")
                    .header("Prefer", "return=representation")
                    .patch(payload.toString().toRequestBody("application/json".toMediaType()))
            }
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .header("Content-Type", "application/json")
                .build()

            val committedRevision = client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error("HTTP ${response.code}: ${extractApiError(body, response.code)}")
                val changedRows = json.parseToJsonElement(body).jsonArray
                require(changedRows.size == 1) {
                    "Conflit de sauvegarde : ce profil a été modifié sur un autre appareil. Recharge la version cloud avant de réessayer."
                }
                changedRows.single().jsonObject["updated_at"]?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() && it.length <= 80 }
                    ?: error("La nouvelle révision cloud est absente ou invalide.")
            }
            require(currentSession()?.user_id == active.user_id) {
                "Le compte a changé pendant la synchronisation. Reconnecte-toi avant de continuer."
            }
            committedRevision
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    /** Metadata for one immutable, account-owned ZIP archive in private Storage. */
    data class CloudProfileArchiveInfo(
        val path: String,
        val createdAt: String,
        val sizeBytes: Long,
        val sha256: String
    )

    private data class PendingArchiveUpload(
        val userId: String,
        val objectPath: String,
        val sha256: String,
        val filePath: String,
        val sizeBytes: Long,
        val uploadUrl: String,
        val offset: Long
    )

    private class TusUploadExpiredException :
        IOException("L'URL de reprise TUS a expiré ou n'existe plus.")

    /** Uploads a complete ZIP archive; failed transfers retain encrypted resume state. */
    suspend fun uploadPlayerProfileArchive(file: File): Result<CloudProfileArchiveInfo> =
        withContext(Dispatchers.IO) {
            archiveUploadMutex.withLock {
            runCatching {
                require(file.isFile && file.length() in 1L..(160L * 1024L * 1024L)) {
                    "Fichier ZIP absent, vide ou supérieur à 160 Mio."
                }
                val active = refreshSession().getOrThrow()
                require(isUuid(active.user_id)) { "Identifiant du compte invalide." }
                require(readPendingArchiveUpload() == null) {
                    "Un transfert ZIP précédent est en attente. Reprends-le avant de créer une nouvelle sauvegarde."
                }
                require(file.canonicalPath.startsWith(appContext.noBackupFilesDir.canonicalPath + File.separator)) {
                    "Le ZIP à envoyer doit être conservé dans le stockage privé durable de l'application."
                }
                val digest = sha256File(file)
                val objectPath = "${active.user_id}/${UUID.randomUUID()}-$digest.zip"
                var pending = PendingArchiveUpload(
                    userId = active.user_id,
                    objectPath = objectPath,
                    sha256 = digest,
                    filePath = file.canonicalPath,
                    sizeBytes = file.length(),
                    uploadUrl = "",
                    offset = 0L
                )
                savePendingArchiveUpload(pending)
                pending = uploadArchiveTus(active, file, pending)
                val verified = findVerifiedCloudArchive(active, pending)
                    ?: error("Le transfert TUS est terminé, mais l'archive exacte n'apparaît pas encore dans l'historique cloud. Le ZIP local et la reprise sont conservés.")
                finalizePendingArchiveUpload(active.user_id)
                verified
            }.onFailure { failure ->
                if (failure is kotlinx.coroutines.CancellationException ||
                    failure is VirtualMachineError ||
                    failure is ThreadDeath ||
                    failure is LinkageError
                ) throw failure
            }
            }
        }

    /** Resumes an interrupted TUS upload after process death; null means none is pending. */
    suspend fun resumePendingPlayerProfileArchiveUpload(): Result<CloudProfileArchiveInfo?> =
        withContext(Dispatchers.IO) {
            archiveUploadMutex.withLock {
            runCatching {
                val pending = readPendingArchiveUpload() ?: return@runCatching null
                val active = refreshSession().getOrThrow()
                require(active.user_id == pending.userId) {
                    "Une sauvegarde ZIP appartient à un autre compte. Reconnecte-toi au compte d'origine pour reprendre son envoi."
                }
                val file = File(pending.filePath)
                require(file.canonicalPath.startsWith(appContext.noBackupFilesDir.canonicalPath + File.separator)) {
                    "Le chemin de reprise du ZIP n'est pas privé à l'application."
                }
                if (!file.isFile || file.length() != pending.sizeBytes ||
                    sha256File(file) != pending.sha256
                ) {
                    error("Le fichier ZIP conservé pour la reprise est absent ou a changé. La sauvegarde locale d'origine reste intacte.")
                }

                // The process may have died after the server finalized the object but
                // before local state was cleared. Detect that completed upload first.
                val alreadyStored = findVerifiedCloudArchive(active, pending)
                if (alreadyStored != null) {
                    finalizePendingArchiveUpload(active.user_id, file)
                    return@runCatching alreadyStored
                }

                val completed = uploadArchiveTus(active, file, pending)
                val verified = findVerifiedCloudArchive(active, completed)
                    ?: error("Le transfert TUS est terminé, mais l'archive exacte n'apparaît pas encore dans l'historique cloud. Le ZIP local et la reprise sont conservés.")
                finalizePendingArchiveUpload(active.user_id, file)
                verified
            }.onFailure { failure ->
                if (failure is kotlinx.coroutines.CancellationException ||
                    failure is VirtualMachineError ||
                    failure is ThreadDeath ||
                    failure is LinkageError
                ) throw failure
            }
            }
        }

    /**
     * A TUS offset reaching the file length is not enough to discard the local recovery
     * source. Confirm the exact immutable object, digest and size in Storage history first.
     */
    private suspend fun findVerifiedCloudArchive(
        active: Session,
        pending: PendingArchiveUpload
    ): CloudProfileArchiveInfo? {
        check(isCloudArchiveSessionCurrent(active.user_id, readSession()?.user_id)) {
            "Le compte connecté a changé avant la vérification de l'archive cloud."
        }
        val listed = fetchPlayerProfileArchives().getOrThrow()
        check(isCloudArchiveSessionCurrent(active.user_id, readSession()?.user_id)) {
            "Le compte connecté a changé pendant la vérification de l'archive cloud."
        }
        val expected = CloudProfileArchiveInfo(
            path = pending.objectPath,
            createdAt = "",
            sizeBytes = pending.sizeBytes,
            sha256 = pending.sha256
        )
        return listed.firstOrNull { candidate ->
            isCloudArchiveHistoryVerified(expected, listOf(candidate))
        }
    }

    /**
     * Clear the durable resume checkpoint only while sign-in/sign-out is excluded.
     * Otherwise an account switch between history verification and cleanup could
     * erase the previous account's pending transfer state.
     */
    private suspend fun finalizePendingArchiveUpload(
        expectedUserId: String,
        completedFile: File? = null
    ) {
        sessionRefreshMutex.withLock {
            check(isCloudArchiveSessionCurrent(expectedUserId, readSession()?.user_id)) {
                "Le compte connecté a changé avant la clôture du transfert ZIP. La reprise est conservée."
            }
            savePendingArchiveUpload(null)
            completedFile?.delete()
        }
    }

    private fun savePendingArchiveUpload(pending: PendingArchiveUpload?) {
        if (pending == null) {
            check(prefs.edit()
                .remove("archive_upload_iv_v1")
                .remove("archive_upload_payload_v1")
                .commit()) { "Impossible d'effacer l'état du transfert ZIP." }
            return
        }
        val payload = buildJsonObject {
            put("user_id", pending.userId)
            put("object_path", pending.objectPath)
            put("sha256", pending.sha256)
            put("file_path", pending.filePath)
            put("size_bytes", pending.sizeBytes)
            put("upload_url", pending.uploadUrl)
            put("offset", pending.offset)
        }.toString().toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(payload)
        check(prefs.edit()
            .putString("archive_upload_iv_v1", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("archive_upload_payload_v1", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .commit()) { "Impossible de sauvegarder l'état de reprise du transfert ZIP." }
    }

    private fun readPendingArchiveUpload(): PendingArchiveUpload? {
        val iv = prefs.getString("archive_upload_iv_v1", null)
        val payload = prefs.getString("archive_upload_payload_v1", null)
        if (iv == null && payload == null) return null
        require(!iv.isNullOrBlank() && !payload.isNullOrBlank()) {
            "État de reprise du transfert ZIP incomplet ; aucune donnée locale n'a été supprimée."
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKey(),
            GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP))
        )
        val decoded = json.parseToJsonElement(
            String(cipher.doFinal(Base64.decode(payload, Base64.NO_WRAP)), Charsets.UTF_8)
        ).jsonObject
        val pending = PendingArchiveUpload(
            userId = decoded["user_id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            objectPath = decoded["object_path"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            sha256 = decoded["sha256"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            filePath = decoded["file_path"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            sizeBytes = decoded["size_bytes"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: -1L,
            uploadUrl = decoded["upload_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            offset = decoded["offset"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: -1L
        )
        require(isUuid(pending.userId) && pending.objectPath.startsWith("${pending.userId}/") &&
            pending.sha256.matches(Regex("[0-9a-f]{64}")) &&
            pending.sizeBytes in 1L..(160L * 1024L * 1024L) &&
            pending.offset in 0L..pending.sizeBytes
        ) { "État de reprise du transfert ZIP invalide ; il est conservé pour diagnostic." }
        if (pending.uploadUrl.isNotBlank()) validateTusUploadUrl(pending.uploadUrl)
        return pending
    }

    /**
     * Never forward the authenticated Supabase bearer token to a host supplied by a
     * redirect or an invalid persisted resume record. Supabase documents this exact
     * direct-storage host and resumable endpoint for TUS uploads.
     */
    private fun validateTusUploadUrl(rawUrl: String): String {
        val uri = runCatching { java.net.URI(rawUrl) }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).getOrNull()
            ?: error("URL de reprise TUS invalide.")
        require(
            uri.scheme.equals("https", ignoreCase = true) &&
                uri.host.equals("cegtwxvidiiqgyfqzdix.storage.supabase.co", ignoreCase = true) &&
                uri.port in setOf(-1, 443) &&
                uri.userInfo == null &&
                uri.query == null &&
                uri.fragment == null &&
                uri.rawPath.startsWith("/storage/v1/upload/resumable/") &&
                uri.rawPath.removePrefix("/storage/v1/upload/resumable/").isNotBlank() &&
                !uri.rawPath.contains("..")
        ) { "L'URL de reprise TUS ne correspond pas au serveur Storage attendu." }
        return uri.toASCIIString()
    }

    /** Lists only ZIP archives belonging to the currently authenticated user. */
    suspend fun fetchPlayerProfileArchives(): Result<List<CloudProfileArchiveInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val active = refreshSession().getOrThrow()
                require(isUuid(active.user_id)) { "Identifiant du compte invalide." }
                val archives = linkedMapOf<String, CloudProfileArchiveInfo>()
                var offset = 0
                while (true) {
                    // A sign-in/sign-out can complete while a paginated Storage request is
                    // in flight. Never continue listing (or return a partial list) under a
                    // different local account identity than the one that supplied the token.
                    check(isCloudArchiveSessionCurrent(active.user_id, readSession()?.user_id)) {
                        "Le compte connecté a changé pendant la lecture des sauvegardes cloud."
                    }
                    val payload = buildJsonObject {
                        put("prefix", "${active.user_id}/")
                        put("limit", 100)
                        put("offset", offset)
                        put("sortBy", buildJsonObject {
                            put("column", "created_at")
                            put("order", "desc")
                        })
                    }
                    val request = Request.Builder()
                        .url("$BASE_URL/storage/v1/object/list/player-profile-backups")
                        .header("apikey", PUBLISHABLE_KEY)
                        .header("Authorization", "Bearer ${active.access_token}")
                        .header("Content-Type", "application/json")
                        .post(payload.toString().toRequestBody("application/json".toMediaType()))
                        .build()
                    val (rawPageSize, page) = client.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        if (!response.isSuccessful) error(extractApiError(body, response.code))
                        check(isCloudArchiveSessionCurrent(active.user_id, readSession()?.user_id)) {
                            "Le compte connecté a changé pendant la lecture des sauvegardes cloud."
                        }
                        val rows = json.parseToJsonElement(body).jsonArray
                        val parsedArchives = rows.mapNotNull { item ->
                            val row = item.jsonObject
                            val name = row["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                            val match = Regex("^([0-9a-fA-F-]{36})-([0-9a-f]{64})\\.zip$").matchEntire(name)
                                ?: return@mapNotNull null
                            val sizeRaw = row["metadata"]?.jsonObject
                                ?.get("size")?.jsonPrimitive?.contentOrNull
                            val size = parseCloudProfileArchiveSize(sizeRaw)
                            CloudProfileArchiveInfo(
                                path = "${active.user_id}/$name",
                                createdAt = row["created_at"]?.jsonPrimitive?.contentOrNull
                                    ?: row["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                                sizeBytes = size,
                                sha256 = match.groupValues[2]
                            )
                        }
                        rows.size to parsedArchives
                    }
                    if (rawPageSize == 0) break
                    page.forEach { archive ->
                        require(archives.putIfAbsent(archive.path, archive) == null) {
                            "Le serveur a renvoyé une page de sauvegardes répétée ; pagination interrompue."
                        }
                    }
                    val nextOffset = nextCloudArchivePageOffset(offset, rawPageSize)
                        ?: break
                    offset = nextOffset
                    require(offset <= 100_000) {
                        "Trop de sauvegardes cloud pour une lecture sûre."
                    }
                }
                check(isCloudArchiveSessionCurrent(active.user_id, readSession()?.user_id)) {
                    "Le compte connecté a changé avant la restitution des sauvegardes cloud."
                }
                archives.values.toList()
            }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
        }

    /** Streams a private archive to disk and verifies its SHA-256 before returning it. */
    suspend fun downloadPlayerProfileArchive(
        archive: CloudProfileArchiveInfo,
        destination: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(isSafeCloudArchiveDestination(destination, appContext.cacheDir)) {
                "Le fichier temporaire de restauration doit être neuf et situé dans le cache privé de l'application."
            }
            val active = refreshSession().getOrThrow()
            require(isUuid(active.user_id)) { "Identifiant du compte invalide." }
            require(archive.path.startsWith("${active.user_id}/")) {
                "Cette sauvegarde n'appartient pas au compte connecté."
            }
            require(archive.sha256.matches(Regex("[0-9a-f]{64}"))) {
                "Empreinte de sauvegarde invalide."
            }
            require(archive.sizeBytes in 1L..MAX_CLOUD_PROFILE_ARCHIVE_BYTES) {
                "Taille annoncée de sauvegarde invalide."
            }
            val name = archive.path.removePrefix("${active.user_id}/")
            val nameMatch = Regex("^([0-9a-fA-F-]{36})-([0-9a-f]{64})\\.zip$").matchEntire(name)
                ?: error("Chemin de sauvegarde invalide.")
            require(nameMatch.groupValues[2] == archive.sha256) {
                "L'empreinte annoncée ne correspond pas au nom de la sauvegarde."
            }
            val encodedPath = archive.path.split('/').joinToString("/") {
                URLEncoder.encode(it, "UTF-8").replace("+", "%20")
            }
            val request = Request.Builder()
                .url("$BASE_URL/storage/v1/object/authenticated/player-profile-backups/$encodedPath")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer ${active.access_token}")
                .get()
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error(extractApiError(response.body?.string().orEmpty(), response.code))
                    }
                    val body = response.body ?: error("Archive cloud vide.")
                    val responseLength = body.contentLength()
                    require(responseLength == -1L || responseLength == archive.sizeBytes) {
                        "La taille HTTP ne correspond pas à la taille annoncée de la sauvegarde."
                    }
                    val digest = MessageDigest.getInstance("SHA-256")
                    var total = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(destination).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                require(total <= MAX_CLOUD_PROFILE_ARCHIVE_BYTES &&
                                    total <= archive.sizeBytes
                                ) {
                                    "La sauvegarde cloud dépasse la taille autorisée ou annoncée."
                                }
                                digest.update(buffer, 0, count)
                                output.write(buffer, 0, count)
                            }
                            output.fd.sync()
                        }
                    }
                    require(total == archive.sizeBytes) {
                        "La taille téléchargée ne correspond pas à la taille annoncée de la sauvegarde."
                    }
                    val actual = digest.digest().joinToString("") { byte -> "%02x".format(byte) }
                    require(actual == archive.sha256) {
                        "Empreinte SHA-256 incorrecte : la sauvegarde cloud est endommagée."
                    }
                    // Sign-out/account switch may complete while the HTTP body is streaming.
                    // Never hand the downloaded archive to the restore flow under a new account.
                    require(isCloudArchiveSessionCurrent(active.user_id, readSession()?.user_id)) {
                        "Le compte connecté a changé pendant le téléchargement. Recommence avec le bon compte."
                    }
                    destination
                }
            } catch (failure: Throwable) {
                destination.delete()
                throw failure
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
    }

    private fun uploadArchiveTus(
        active: Session,
        file: File,
        initial: PendingArchiveUpload
    ): PendingArchiveUpload {
        fun requireOriginalAccountSession() {
            check(isCloudArchiveSessionCurrent(active.user_id, readSession()?.user_id)) {
                "Le compte connecté a changé pendant le transfert ZIP. La reprise reste conservée pour le compte d'origine."
            }
        }

        var pending = initial
        var uploadUrl = pending.uploadUrl
        var offset = pending.offset
        requireOriginalAccountSession()
        if (uploadUrl.isNotBlank()) {
            requireOriginalAccountSession()
            offset = try {
                queryTusOffset(uploadUrl, active)
            } catch (expired: TusUploadExpiredException) {
                requireOriginalAccountSession()
                // Only a server-confirmed missing/expired TUS URL permits a fresh
                // immutable object. Network failures, auth errors and server outages
                // must retain the original URL and confirmed offset for a later retry.
                pending = pending.copy(
                    objectPath = "${active.user_id}/${UUID.randomUUID()}-${pending.sha256}.zip",
                    uploadUrl = "",
                    offset = 0L
                )
                savePendingArchiveUpload(pending)
                0L
            }
        }
        require(offset in 0L..pending.sizeBytes) { "Position de reprise TUS invalide." }
        pending = pending.copy(offset = offset)
        requireOriginalAccountSession()
        if (uploadUrl.isBlank() || pending.uploadUrl.isBlank()) {
            uploadUrl = createTusUploadUrl(active, pending)
            requireOriginalAccountSession()
            pending = pending.copy(uploadUrl = uploadUrl, offset = offset)
            savePendingArchiveUpload(pending)
        } else {
            savePendingArchiveUpload(pending)
        }

        val total = file.length()
        val chunkSize = 6L * 1024L * 1024L
        while (offset < total) {
            val length = minOf(chunkSize, total - offset)
            var attempts = 0
            var chunkComplete = false
            while (!chunkComplete && attempts < 3) {
                attempts += 1
                requireOriginalAccountSession()
                try {
                    val patch = Request.Builder()
                        .url(uploadUrl)
                        .header("apikey", PUBLISHABLE_KEY)
                        .header("Authorization", "Bearer ${active.access_token}")
                        .header("Tus-Resumable", "1.0.0")
                        .header("Upload-Offset", offset.toString())
                        .header("Content-Type", "application/offset+octet-stream")
                        .patch(FileSegmentRequestBody(file, offset, length))
                        .build()
                    tusClient.newCall(patch).execute().use { response ->
                        // A sign-out/account switch may happen while the PATCH is in flight.
                        // Do not advance the durable checkpoint under a different session.
                        requireOriginalAccountSession()
                        if (response.isSuccessful) {
                            val next = response.header("Upload-Offset")?.toLongOrNull()
                                ?: error("Le serveur n'a pas confirmé la position du transfert.")
                            require(next == offset + length) {
                                "Position TUS inattendue après l'envoi d'un bloc."
                            }
                            offset = next
                            pending = pending.copy(offset = offset)
                            savePendingArchiveUpload(pending)
                            chunkComplete = true
                        } else {
                            val errorBody = response.body?.string().orEmpty()
                            val serverOffset = queryTusOffset(uploadUrl, active)
                            requireOriginalAccountSession()
                            require(isTusOffsetReconciliable(offset, length, total, serverOffset)) {
                                "Le serveur a renvoyé une position TUS invalide."
                            }
                            if (serverOffset > offset) {
                                offset = serverOffset
                                pending = pending.copy(offset = offset)
                                savePendingArchiveUpload(pending)
                                chunkComplete = true
                            } else if (response.code !in setOf(408, 409, 425, 429, 500, 502, 503, 504) || attempts == 3) {
                                error(extractApiError(errorBody, response.code))
                            }
                        }
                    }
                } catch (failure: IOException) {
                    requireOriginalAccountSession()
                    val serverOffset = queryTusOffset(uploadUrl, active)
                    requireOriginalAccountSession()
                    require(isTusOffsetReconciliable(offset, length, total, serverOffset)) {
                        "Le serveur a renvoyé une position TUS invalide."
                    }
                    if (serverOffset > offset) {
                        offset = serverOffset
                        pending = pending.copy(offset = offset)
                        savePendingArchiveUpload(pending)
                        chunkComplete = true
                    } else if (attempts == 3) {
                        throw failure
                    }
                }
            }
            check(chunkComplete) { "Transfert TUS interrompu avant la fin du fichier." }
        }
        requireOriginalAccountSession()
        return pending
    }

    private fun createTusUploadUrl(
        active: Session,
        pending: PendingArchiveUpload
    ): String {
        val storageHost = "https://cegtwxvidiiqgyfqzdix.storage.supabase.co"
        fun metadata(value: String): String =
            Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val uploadMetadata = listOf(
            "bucketName" to "player-profile-backups",
            "objectName" to pending.objectPath,
            "contentType" to "application/zip",
            "cacheControl" to "3600"
        ).joinToString(",") { (key, value) -> "$key ${metadata(value)}" }
        val create = Request.Builder()
            .url("$storageHost/storage/v1/upload/resumable")
            .header("apikey", PUBLISHABLE_KEY)
            .header("Authorization", "Bearer ${active.access_token}")
            .header("Tus-Resumable", "1.0.0")
            .header("Upload-Length", pending.sizeBytes.toString())
            .header("Upload-Metadata", uploadMetadata)
            .header("x-upsert", "false")
            .post(ByteArray(0).toRequestBody(null))
            .build()
        return tusClient.newCall(create).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) error(extractApiError(body, response.code))
            val location = response.header("Location")
                ?: error("Le serveur n'a pas fourni l'URL de transfert TUS.")
            val resolved = response.request.url.resolve(location)?.toString()
                ?: error("URL de transfert TUS invalide.")
            validateTusUploadUrl(resolved)
        }
    }

    private fun queryTusOffset(uploadUrl: String, active: Session): Long {
        val request = Request.Builder()
            .url(uploadUrl)
            .header("apikey", PUBLISHABLE_KEY)
            .header("Authorization", "Bearer ${active.access_token}")
            .header("Tus-Resumable", "1.0.0")
            .head()
            .build()
        return tusClient.newCall(request).execute().use { response ->
            if (response.code == 404 || response.code == 410) {
                throw TusUploadExpiredException()
            }
            if (!response.isSuccessful) {
                error("Impossible de reprendre le transfert TUS (HTTP ${response.code}).")
            }
            response.header("Upload-Offset")?.toLongOrNull()
                ?: error("Le serveur n'a pas fourni la position du transfert TUS.")
        }
    }

    private fun sha256File(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    private class FileSegmentRequestBody(
        private val file: File,
        private val start: Long,
        private val length: Long
    ) : RequestBody() {
        override fun contentType() = "application/offset+octet-stream".toMediaType()
        override fun contentLength(): Long = length

        override fun writeTo(sink: BufferedSink) {
            FileInputStream(file).use { input ->
                var skipped = 0L
                while (skipped < start) {
                    val count = input.skip(start - skipped)
                    if (count <= 0L) {
                        if (input.read() == -1) error("Archive tronquée pendant le transfert.")
                        skipped += 1L
                    } else {
                        skipped += count
                    }
                }
                var remaining = length
                val buffer = ByteArray(64 * 1024)
                while (remaining > 0L) {
                    val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (count < 0) error("Archive tronquée pendant le transfert.")
                    sink.write(buffer, 0, count)
                    remaining -= count
                }
            }
        }
    }

    /**
     * Holds the same mutex used by sign-in, refresh and sign-out while a local
     * ownership transaction reads the active identity and commits its marker.
     * Keep the action short and never perform network I/O inside it.
     */
    suspend fun <T> withSessionLock(action: suspend () -> T): T {
        sessionRefreshMutex.lock()
        return try {
            action()
        } finally {
            sessionRefreshMutex.unlock()
        }
    }

    fun currentSession(): Session? = readSession()

    suspend fun signOut(): Result<Unit> = withContext(Dispatchers.IO) {
        fcmTokenMutex.withLock {
            sessionRefreshMutex.withLock {
                runCatching {
                val session = readSession()
                if (session != null) runCatching { unregisterFcmTokenForSession(session) }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
                try {
                    if (session != null) {
                        val request = Request.Builder()
                            .url("$BASE_URL/auth/v1/logout")
                            .header("apikey", PUBLISHABLE_KEY)
                            .header("Authorization", "Bearer ${session.access_token}")
                            .post("{}".toRequestBody("application/json".toMediaType()))
                            .build()
                        // Remote revocation is best-effort: a network outage must not trap
                        // the user in this account or prevent switching to another account.
                        client.newCall(request).execute().use { response ->
                            if (!response.isSuccessful && response.code != 401) {
                                android.util.Log.w(
                                    "SupabaseAuth",
                                    "Remote sign-out returned HTTP ${response.code}; clearing local session anyway."
                                )
                            }
                        }
                    }
                } catch (error: kotlinx.coroutines.CancellationException) {
                    throw error
                } catch (error: Exception) {
                    android.util.Log.w(
                        "SupabaseAuth",
                        "Remote sign-out unavailable; clearing local session anyway.",
                        error
                    )
                } finally {
                    // signOut runs on Dispatchers.IO: wait for the local deletion to
                    // reach disk so an immediate process kill cannot restore this account.
                    if (!prefs.edit()
                        .remove("iv")
                        .remove("payload")
                        .commit()
                    ) {
                        error("Impossible d'effacer durablement la session locale.")
                    }
                    // Pending proposal attachments are private to the account that created
                    // them. Remove the retry bytes and metadata as part of local sign-out.
                    val accountPrefs = appContext.getSharedPreferences(
                        "lands_of_jail_account_v1",
                        Context.MODE_PRIVATE
                    )
                    val pendingPhotoId = accountPrefs.getString("pending_idea_photo_request_id", null)
                    if (pendingPhotoId != null && pendingPhotoId.matches(Regex("[A-Za-z0-9_-]{1,80}"))) {
                        appContext.filesDir.resolve("pending_idea_photo_$pendingPhotoId.bin").delete()
                    }
                    if (!accountPrefs.edit()
                        .remove("pending_idea_photo_request_id")
                        .remove("pending_idea_photo_mime")
                        .remove("pending_idea_photo_owner_id")
                        .commit()
                    ) {
                        error("Impossible d'effacer les pièces jointes locales en attente.")
                    }
                }
                Unit
                }.onFailure(::rethrowCancellationOrFatalSupabaseFailure)
            }
        }
    }

    private fun unregisterFcmTokenForSession(session: Session) {
        val deviceId = appContext.getSharedPreferences("loj_fcm_installation", Context.MODE_PRIVATE)
            .getString("device_id", null)
            ?.takeIf { isUuid(it) } ?: return
        if (!isUuid(session.user_id)) return
        val request = Request.Builder()
            .url("$BASE_URL/rest/v1/alliance_push_tokens?user_id=eq.${session.user_id}&device_id=eq.$deviceId")
            .header("apikey", PUBLISHABLE_KEY)
            .header("Authorization", "Bearer ${session.access_token}")
            .delete()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful && response.code != 401) {
                android.util.Log.w("SupabaseAuth", "FCM token cleanup returned HTTP ${response.code}.")
            }
        }
    }

    private fun saveSession(session: Session) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(json.encodeToString(session).toByteArray(Charsets.UTF_8))
        val persisted = prefs.edit()
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("payload", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .commit()
        check(persisted) { "Impossible d'enregistrer durablement la session locale." }
    }

    private fun readSession(): Session? {
        val iv = prefs.getString("iv", null)
        val payload = prefs.getString("payload", null)
        if (iv == null && payload == null) return null
        if (iv.isNullOrBlank() || payload.isNullOrBlank()) {
            // Reads may run outside sessionRefreshMutex (for example currentSession()).
            // Never mutate persisted state from this synchronous read path.
            return null
        }

        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP))
            )
            json.decodeFromString<Session>(
                String(cipher.doFinal(Base64.decode(payload, Base64.NO_WRAP)), Charsets.UTF_8)
            ).also { session ->
                require(session.access_token.isNotBlank() && session.refresh_token.isNotBlank()) {
                    "Session locale incomplète."
                }
            }
        }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).getOrElse {
            // A corrupted payload or invalidated Keystore key is treated as no session.
            // Cleanup is intentionally deferred: this read path is synchronous and may
            // race with authenticate(), which persists a new session under the mutex.
            // The next successful authentication replaces these values atomically.
            null
        }
    }

    private fun clearSession() {
        // Signing out must revoke only authentication credentials. A partially uploaded
        // profile archive is independent durable work: keep its encrypted TUS resume
        // record so the original account can continue it after signing in again.
        check(prefs.edit()
            .remove("iv")
            .remove("payload")
            .commit()) { "Impossible d'effacer la session locale." }
    }

    private fun clearSessionIfCurrent(expected: Session) {
        val stored = readSession() ?: return
        if (stored.refresh_token == expected.refresh_token &&
            stored.access_token == expected.access_token
        ) {
            clearSession()
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existingKey = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existingKey != null) {
            val isUsable = runCatching {
                Cipher.getInstance("AES/GCM/NoPadding").apply {
                    init(Cipher.ENCRYPT_MODE, existingKey)
                }
            }.onFailure(::rethrowCancellationOrFatalSupabaseFailure).isSuccess
            if (isUsable) return existingKey

            // Android may retain an alias whose key was invalidated (for example
            // after a lock-screen/security change). Remove it before creating a
            // replacement, otherwise every subsequent sign-in would fail to save.
            keyStore.deleteEntry(KEY_ALIAS)
        }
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
        private val sessionRefreshMutex = Mutex()
        // Only one upload or resume may own the single encrypted pending-transfer slot.
        // This is process-wide because the repository can be instantiated by multiple screens.
        private val archiveUploadMutex = Mutex()
        // Serialize token registration with sign-out so an in-flight registration cannot
        // recreate a server-side device subscription after its deletion has completed.
        private val fcmTokenMutex = Mutex()
        private const val BASE_URL = "https://cegtwxvidiiqgyfqzdix.supabase.co"
        private const val PUBLISHABLE_KEY = "sb_publishable_bf7lfL-PK1g5Ct9eWfwrxQ_av8OC4hH"
        private const val KEY_ALIAS = "loj_supabase_auth_aes_key_v1"
        private const val MAX_CLOUD_PROFILE_ARCHIVE_BYTES = 160L * 1024L * 1024L
        // Public website used as the post-confirmation destination for account emails.
    }
}
