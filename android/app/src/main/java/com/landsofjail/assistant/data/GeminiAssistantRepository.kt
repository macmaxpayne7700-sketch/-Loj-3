package com.landsofjail.assistant.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.landsofjail.assistant.model.AdviceMode
import com.landsofjail.assistant.model.AdviceRecommendation
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.FieldProvenance
import com.landsofjail.assistant.model.GroundedWebSource
import com.landsofjail.assistant.model.HeroRecord
import com.landsofjail.assistant.model.HeroCatalogEntry
import com.landsofjail.assistant.model.HeroCatalogResponse
import com.landsofjail.assistant.model.HeroWikiDetails
import com.landsofjail.assistant.model.HeroDetailsResponse
import com.landsofjail.assistant.model.PlayerRole
import com.landsofjail.assistant.model.RobotRecord
import com.landsofjail.assistant.model.ScreenshotAnalysis
import com.landsofjail.assistant.model.TacticalAdviceResult
import com.landsofjail.assistant.model.constrainAdviceTargetsToOwnedRoster
import com.landsofjail.assistant.model.normalizeTacticalAdviceRequestContext
import com.landsofjail.assistant.model.trustedHeroesForTacticalAdvice
import com.landsofjail.assistant.model.trustedRobotsForTacticalAdvice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

// Must match the backend's 10 MiB decoded-image limit for /api/analyze-screenshot.
private const val MAX_SHARED_SCREENSHOT_BYTES = 10L * 1024L * 1024L
private const val GUIDE_CACHE_TTL_NANOS = 15L * 60L * 1_000_000_000L
private const val MAX_GUIDE_CACHE_ENTRIES = 12
private const val MAX_HERO_DETAILS_CACHE_ENTRIES = 64

/** The Internet-guide fallback is documentary, not a personalized tactical calculation. */
internal fun directGuideFallbackSynthesis(modeLabel: String, tacticalBase: String): String =
    "$modeLabel — $tacticalBase"

internal fun directGuideFallbackWarning(language: AppLanguage): String = when (language) {
    AppLanguage.FR -> "Mode guides de secours : les héros, leur rôle, la position d’événement et la capacité de marche ne sont pas comparés. Aucun classement personnalisé ni effectif/ratio adapté n’est calculé."
    AppLanguage.EN -> "Guide fallback: heroes, player role, event position and march capacity are not evaluated. No personalized ranking or event-specific troop ratio/count is calculated."
    AppLanguage.DE -> "Ersatzmodus mit Guides: Helden, Spielerrolle, Eventposition und Marschkapazität werden nicht ausgewertet. Es werden weder eine personalisierte Rangliste noch ein ereignisspezifisches Truppenverhältnis oder Truppenzahlen berechnet."
    AppLanguage.TR -> "Yedek kılavuz modu: Kahramanlar, oyuncu rolü, etkinlik konumu ve yürüyüş kapasitesi değerlendirilmez. Kişiselleştirilmiş sıralama veya etkinliğe özel birlik oranı/sayısı hesaplanmaz."
    AppLanguage.RU -> "Режим запасных руководств: герои, роль игрока, позиция в событии и вместимость марша не анализируются. Персональный рейтинг и состав/численность войск для конкретного события не рассчитываются."
    AppLanguage.ZH -> "攻略备用模式：不会评估英雄、玩家角色、活动位置或行军容量，也不会计算个性化排名或针对该活动的兵种比例/数量。"
    AppLanguage.IT -> "Modalità guide di riserva: eroi, ruolo del giocatore, posizione nell’evento e capacità di marcia non vengono valutati. Non vengono calcolati classifiche personalizzate né rapporti o quantità di truppe specifici per l’evento."
}

class GeminiAssistantRepository(
    private val backendBaseUrl: String
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val heroCatalogCache = mutableMapOf<AppLanguage, HeroCatalogCacheEntry>()
    private val heroCatalogInFlight = ConcurrentHashMap<AppLanguage, CompletableFuture<List<HeroCatalogEntry>>>()

    private data class HeroCatalogCacheEntry(
        val heroes: List<HeroCatalogEntry>,
        val expiresAtNanos: Long
    )

    suspend fun analyzeSharedScreenshot(
        context: Context,
        imageUri: Uri,
        playerRole: PlayerRole,
        note: String?
    ): Result<ScreenshotAnalysis> = withContext(Dispatchers.IO) {
        runCatching {
            val mimeType = context.contentResolver.getType(imageUri)
                ?: when (imageUri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()) {
                    "jpg", "jpeg" -> "image/jpeg"
                    "png" -> "image/png"
                    "webp" -> "image/webp"
                    "heic" -> "image/heic"
                    "heif" -> "image/heif"
                    "gif" -> "image/gif"
                    "bmp" -> "image/bmp"
                    "avif" -> "image/avif"
                    else -> "image/jpeg"
                }
            // Shared intents can bypass the capture queue. Keep their byte limit
            // aligned with the backend's 10 MiB decoded-image validation.
            val bytes = context.contentResolver.openInputStream(imageUri)?.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_SHARED_SCREENSHOT_BYTES) {
                        "Capture trop volumineuse (maximum 10 Mio)."
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            } ?: error("Impossible de lire la capture partagée.")
            require(bytes.isNotEmpty()) { "La capture partagée est vide." }
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            analyzeBase64Screenshot(base64, mimeType, imageUri.toString(), playerRole, note)
        }.onFailure { failure ->
            if (failure is CancellationException) throw failure
        }
    }

    private suspend fun executeCancellable(request: Request): Response =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, error: IOException) {
                    continuation.resumeWith(Result.failure(error))
                }

                override fun onResponse(call: Call, response: Response) {
                    if (continuation.isActive) {
                        continuation.resumeWith(Result.success(response))
                    } else {
                        response.close()
                    }
                }
            })
        }

    suspend fun analyzeBase64Screenshot(
        imageBase64: String,
        mimeType: String,
        imageLabel: String,
        playerRole: PlayerRole,
        note: String?
    ): ScreenshotAnalysis = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("imageBase64", imageBase64)
            put("mimeType", mimeType)
            put("playerRole", playerRole.labelFr)
            if (!note.isNullOrBlank()) put("note", note)
        }

        val request = Request.Builder()
            .url("$backendBaseUrl/api/analyze-screenshot")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        executeCancellable(request).use { response ->
            val body = response.body?.string() ?: error("Réponse vide du serveur.")
            if (!response.isSuccessful || !body.trimStart().startsWith("{")) {
                error("Analyse OCR locale utilisée.")
            }

            val wrapper = json.decodeFromString<AnalyzeWrapper>(body)
            fun hasKnownValue(value: String?): Boolean {
                val normalized = value?.trim()?.lowercase().orEmpty()
                return normalized.isNotBlank() && normalized !in setOf(
                    "unknown", "inconnu", "inconnu(e)", "n/a", "na", "unbekannt",
                    "desconocido", "sconosciuto", "bilinmiyor", "неизвестно"
                )
            }
            wrapper.analysis.copy(
                id = UUID.randomUUID().toString(),
                analyzedAtIso = wrapper.analyzedAt,
                imageUriString = imageLabel,
                heros = wrapper.analysis.heros.map { hero ->
                    hero.copy(
                        niveauProvenance = if (hero.niveau != null) FieldProvenance.SERVER_UNVERIFIED else FieldProvenance.UNKNOWN,
                        rareteProvenance = if (hasKnownValue(hero.rarete)) FieldProvenance.SERVER_UNVERIFIED else FieldProvenance.UNKNOWN,
                        etoilesProvenance = if (hasKnownValue(hero.etoiles)) FieldProvenance.SERVER_UNVERIFIED else FieldProvenance.UNKNOWN,
                        roleProvenance = if (hasKnownValue(hero.roleHero)) FieldProvenance.SERVER_UNVERIFIED else FieldProvenance.UNKNOWN,
                        puissanceProvenance = if (hasKnownValue(hero.puissanceHero)) FieldProvenance.SERVER_UNVERIFIED else FieldProvenance.UNKNOWN,
                        competences = hero.competences.map { skill ->
                            skill.copy(
                                niveauProvenance = if (hasKnownValue(skill.niveau)) FieldProvenance.SERVER_UNVERIFIED else FieldProvenance.UNKNOWN,
                                incertain = true,
                                raisonIncertitude = skill.raisonIncertitude ?: "Compétence proposée par le serveur ; confirmation requise"
                            )
                        },
                        incertain = true,
                        raisonIncertitude = hero.raisonIncertitude ?: "Données proposées par le serveur ; confirmation requise"
                    )
                },
                robots = wrapper.analysis.robots.map { robot ->
                    robot.copy(
                        niveauProvenance = if (hasKnownValue(robot.niveau)) FieldProvenance.SERVER_UNVERIFIED else FieldProvenance.UNKNOWN,
                        puissanceProvenance = if (hasKnownValue(robot.puissance)) FieldProvenance.SERVER_UNVERIFIED else FieldProvenance.UNKNOWN,
                        rareteProvenance = if (hasKnownValue(robot.rarete)) FieldProvenance.SERVER_UNVERIFIED else FieldProvenance.UNKNOWN,
                        competences = robot.competences.map { skill ->
                            skill.copy(
                                niveauProvenance = if (hasKnownValue(skill.niveau)) FieldProvenance.SERVER_UNVERIFIED else FieldProvenance.UNKNOWN,
                                incertain = true,
                                raisonIncertitude = skill.raisonIncertitude ?: "Compétence proposée par le serveur ; confirmation requise"
                            )
                        },
                        incertain = true,
                        raisonIncertitude = robot.raisonIncertitude ?: "Données proposées par le serveur ; confirmation requise"
                    )
                }
            )
        }
    }

    suspend fun fetchHeroCatalog(language: AppLanguage): Result<List<HeroCatalogEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.nanoTime()
            synchronized(heroCatalogCache) {
                heroCatalogCache[language]?.takeIf { now < it.expiresAtNanos }?.heroes
            } ?: loadSingleFlight(heroCatalogInFlight, language) {
                synchronized(heroCatalogCache) {
                    if (heroCatalogCache[language]?.let { System.nanoTime() >= it.expiresAtNanos } == true) {
                        heroCatalogCache.remove(language)
                    }
                }
                val apiLang = if (language == AppLanguage.ZH) "zh" else language.code
                val request = Request.Builder()
                    .url("$backendBaseUrl/api/heroes/catalog?lang=$apiLang")
                    .get()
                    .build()
                val fetched = client.newCall(request).execute().use { response ->
                    val body = response.body?.string() ?: error("Catalogue des héros vide.")
                    if (!response.isSuccessful) error("Catalogue héros indisponible (HTTP ${response.code}).")
                    json.decodeFromString<HeroCatalogResponse>(body).heroes.toList()
                }
                if (fetched.isNotEmpty()) {
                    synchronized(heroCatalogCache) {
                        heroCatalogCache[language] = HeroCatalogCacheEntry(
                            heroes = fetched,
                            expiresAtNanos = System.nanoTime() + GUIDE_CACHE_TTL_NANOS
                        )
                    }
                }
                fetched
            }
        }
    }

    suspend fun fetchHeroDetails(name: String, language: AppLanguage): Result<HeroWikiDetails?> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedName = name.trim()
            require(normalizedName.isNotEmpty()) { "Nom du héros manquant." }
            val apiLang = if (language == AppLanguage.ZH) "zh" else language.code
            val cacheKey = HeroDetailsCacheKey(normalizedName, apiLang)
            val cached = synchronized(heroDetailsCache) {
                heroDetailsCache[cacheKey]?.takeIf { System.nanoTime() < it.expiresAtNanos }?.details
                    ?: run {
                        heroDetailsCache.remove(cacheKey)
                        null
                    }
            }
            cached ?: loadSingleFlight(heroDetailsInFlight, cacheKey) {
                val payload = HeroEnrichRequest(names = listOf(normalizedName), language = apiLang)
                val request = Request.Builder()
                    .url("$backendBaseUrl/api/heroes/enrich")
                    .post(json.encodeToString(payload).toRequestBody("application/json".toMediaType()))
                    .build()
                val details = client.newCall(request).execute().use { response ->
                    val body = response.body?.string() ?: error("Fiche héros vide.")
                    if (!response.isSuccessful) error("Fiche héros indisponible (HTTP ${response.code}).")
                    json.decodeFromString<HeroDetailsResponse>(body).details.firstOrNull()
                }
                if (details != null) {
                    synchronized(heroDetailsCache) {
                        heroDetailsCache[cacheKey] = HeroDetailsCacheEntry(
                            details = details,
                            expiresAtNanos = System.nanoTime() + GUIDE_CACHE_TTL_NANOS
                        )
                        while (heroDetailsCache.size > MAX_HERO_DETAILS_CACHE_ENTRIES) {
                            val oldest = heroDetailsCache.keys.firstOrNull() ?: break
                            heroDetailsCache.remove(oldest)
                        }
                    }
                }
                details
            }
        }
    }

    suspend fun fetchTacticalAdvice(
        mode: AdviceMode,
        language: AppLanguage,
        playerRole: PlayerRole,
        heroes: List<HeroRecord>,
        robots: List<RobotRecord>,
        powerText: String?,
        eventPosition: String = "joiner",
        marchCapacity: Long? = null,
        gorillaName: String? = null
    ): Result<TacticalAdviceResult> = withContext(Dispatchers.IO) {
        runCatching {
            val apiLang = when (language) {
                AppLanguage.ZH -> "zh"
                else -> language.code
            }
            val backendAttempt = runCatching {
                val eventContext = normalizeTacticalAdviceRequestContext(
                    mode = mode,
                    eventPosition = eventPosition,
                    marchCapacity = marchCapacity,
                    gorillaName = gorillaName
                )
                val payload = AdviceRequestPayload(
                    mode = mode.apiId,
                    language = apiLang,
                    playerRole = playerRole.name.lowercase(),
                    playerRoleLabel = playerRole.labelFr,
                    heroes = trustedHeroesForTacticalAdvice(heroes),
                    robots = trustedRobotsForTacticalAdvice(robots),
                    powerText = powerText,
                    eventPosition = eventContext.eventPosition,
                    marchCapacity = eventContext.marchCapacity,
                    gorillaName = eventContext.gorillaName
                )
                val request = Request.Builder()
                    .url("$backendBaseUrl/api/advice")
                    .post(json.encodeToString(payload).toRequestBody("application/json".toMediaType()))
                    .build()

                executeCancellable(request).use { response ->
                    val body = response.body?.string() ?: ""
                    if (response.isSuccessful && body.trimStart().startsWith("{")) {
                        json.decodeFromString<AdviceWrapper>(body).advice
                    } else {
                        error("HTTP ${response.code}")
                    }
                }
            }

            val advice = backendAttempt.getOrElse { failure ->
                if (failure is CancellationException) throw failure
                fetchDirectInternetGuides(
                    mode = mode,
                    language = language,
                    playerRole = playerRole,
                    heroes = trustedHeroesForTacticalAdvice(heroes),
                    gorillaName = gorillaName
                )
            }
            constrainAdviceTargetsToOwnedRoster(advice, heroes, language, robots)
        }.onFailure { failure ->
            if (failure is CancellationException) throw failure
        }
    }

    private fun <K : Any, V> loadSingleFlight(
        inFlight: ConcurrentHashMap<K, CompletableFuture<V>>,
        key: K,
        loader: () -> V
    ): V {
        val pending = CompletableFuture<V>()
        val existing = inFlight.putIfAbsent(key, pending)
        if (existing != null) {
            return awaitSingleFlight(existing)
        }

        try {
            val value = loader()
            pending.complete(value)
            return value
        } catch (error: Throwable) {
            pending.completeExceptionally(error)
            throw error
        } finally {
            inFlight.remove(key, pending)
        }
    }

    private fun <V> awaitSingleFlight(future: CompletableFuture<V>): V {
        try {
            return future.get()
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            throw CancellationException("Attente du téléchargement partagé interrompue.").also {
                it.initCause(error)
            }
        } catch (error: ExecutionException) {
            throw (error.cause ?: error)
        }
    }

    private data class HeroDetailsCacheKey(val name: String, val language: String)

    private data class HeroDetailsCacheEntry(
        val details: HeroWikiDetails,
        val expiresAtNanos: Long
    )

    private val heroDetailsCache = java.util.LinkedHashMap<HeroDetailsCacheKey, HeroDetailsCacheEntry>(16, 0.75f, true)
    private val heroDetailsInFlight = ConcurrentHashMap<HeroDetailsCacheKey, CompletableFuture<HeroWikiDetails?>>()

    private data class DirectPost(
        val title: String,
        val excerpt: String,
        val url: String,
        val dateStr: String?,
        val imageUrl: String?
    )

    private data class GuideCacheKey(
        val mode: AdviceMode,
        val language: AppLanguage,
        val firstHeroName: String
    )

    private data class GuideCacheEntry(
        val posts: List<DirectPost>,
        val expiresAtNanos: Long
    )

    private val guideCache = java.util.LinkedHashMap<GuideCacheKey, GuideCacheEntry>(16, 0.75f, true)
    private val guidePostsInFlight = ConcurrentHashMap<GuideCacheKey, CompletableFuture<List<DirectPost>>>()

    private fun fetchDirectGuidePosts(
        mode: AdviceMode,
        language: AppLanguage,
        heroes: List<HeroRecord>
    ): List<DirectPost> {
        val collected = mutableListOf<DirectPost>()
        val seenLinks = mutableSetOf<String>()
        // 1. Sites natifs dans la langue choisie sur lojwiki.com (FR, TR, RU, ZH, DE, EN)
        for (slug in mode.wikiSlugs) {
            val wikiUrl = "https://lojwiki.com${language.wikiPrefix}$slug"
            runCatching {
                val req = Request.Builder()
                    .url(wikiUrl)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    val html = resp.body?.string().orEmpty()
                    if (resp.isSuccessful && html.isNotBlank()) {
                        val title = Regex("<title>([^<]+)</title>", RegexOption.IGNORE_CASE)
                            .find(html)?.groupValues?.get(1)
                            ?.replace(Regex("\\s*\\|\\s*Lands of Jail.*$", RegexOption.IGNORE_CASE), "")
                            ?.trim()
                            .orEmpty()
                        val desc = Regex(
                            """<meta\s+name=["']description["']\s+content=["']([^"']+)["']""",
                            RegexOption.IGNORE_CASE
                        ).find(html)?.groupValues?.get(1).orEmpty()
                        val imgs = Regex("""https://img\.lojwiki\.com/[^\s"'<>]+\.(?:webp|png|jpg|jpeg)""", RegexOption.IGNORE_CASE)
                            .findAll(html).map { it.value }.toList()
                        val photo = imgs.firstOrNull { it.contains("/banners/") } ?: imgs.firstOrNull()

                        if (title.isNotBlank() && seenLinks.add(wikiUrl)) {
                            collected.add(
                                DirectPost(
                                    title = cleanHtml(title),
                                    excerpt = cleanHtml(desc),
                                    url = wikiUrl,
                                    dateStr = null,
                                    imageUrl = photo
                                )
                            )
                        }
                    }
                }
            }
        }

        // 2. Guides détaillés + photos depuis lojxlab.com
        val encoded = URLEncoder.encode(mode.searchKeyword, "UTF-8")
        val lojxlabUrls = buildList {
            add("https://lojxlab.com/wp-json/wp/v2/posts?per_page=8&_embed=wp:featuredmedia&search=$encoded&_fields=date,modified,link,title,excerpt,content,_links,_embedded")
            if (heroes.isNotEmpty()) {
                val heroEnc = URLEncoder.encode(heroes.first().nom, "UTF-8")
                add("https://lojxlab.com/wp-json/wp/v2/posts?per_page=4&_embed=wp:featuredmedia&search=$heroEnc&_fields=date,modified,link,title,excerpt,content,_links,_embedded")
            }
        }

        for (u in lojxlabUrls) {
            runCatching {
                val req = Request.Builder()
                    .url(u)
                    .header("Accept", "application/json")
                    .header("User-Agent", "LandsOfJailAssistantAndroid/1.5")
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string() ?: ""
                    if (resp.isSuccessful && raw.trimStart().startsWith("[")) {
                        val arr = json.parseToJsonElement(raw).jsonArray
                        val parsed = arr.mapNotNull { el ->
                            val obj = el as? JsonObject ?: return@mapNotNull null
                            val link = obj["link"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            if (link.isBlank()) return@mapNotNull null
                            val rawDate = (obj["modified"]?.jsonPrimitive?.contentOrNull
                                ?: obj["date"]?.jsonPrimitive?.contentOrNull.orEmpty())
                                .take(10)
                                .ifBlank { null }
                            val rawTitle = cleanHtml(
                                obj["title"]?.jsonObject?.get("rendered")?.jsonPrimitive?.contentOrNull.orEmpty()
                            )
                            val rawExcerpt = cleanHtml(
                                obj["excerpt"]?.jsonObject?.get("rendered")?.jsonPrimitive?.contentOrNull.orEmpty()
                            )
                            val contentHtml =
                                obj["content"]?.jsonObject?.get("rendered")?.jsonPrimitive?.contentOrNull.orEmpty()
                            val photo = extractPostImageUrl(obj, contentHtml)

                            DirectPost(
                                title = translateSafely(rawTitle, language),
                                excerpt = translateSafely(rawExcerpt, language),
                                url = link,
                                dateStr = rawDate,
                                imageUrl = photo
                            )
                        }.sortedByDescending { p ->
                            when {
                                language == AppLanguage.DE && p.url.contains("/de/") -> 4
                                p.url.contains("/blog/") -> 2
                                else -> 1
                            }
                        }

                        for (p in parsed) {
                            if (seenLinks.add(p.url)) {
                                collected.add(p)
                            }
                        }
                    }
                }
            }
        }

        return collected.toList()
    }

    private fun localizedPlayerRoleLabel(role: PlayerRole, language: AppLanguage): String =
        when (role) {
            PlayerRole.LEADER_RALLIEMENT -> when (language) {
                AppLanguage.FR -> "Leader de ralliement"
                AppLanguage.EN -> "Rally leader"
                AppLanguage.DE -> "Sammelführer"
                AppLanguage.TR -> "Seferberlik lideri"
                AppLanguage.RU -> "Лидер сбора"
                AppLanguage.ZH -> "集结队长"
                AppLanguage.IT -> "Leader di raduno"
            }
            PlayerRole.ASSAUT_DPS -> when (language) {
                AppLanguage.FR -> "Assaut / DPS"
                AppLanguage.EN -> "Assault / DPS"
                AppLanguage.DE -> "Angriff / DPS"
                AppLanguage.TR -> "Taarruz / DPS"
                AppLanguage.RU -> "Штурм / урон"
                AppLanguage.ZH -> "突击 / 输出"
                AppLanguage.IT -> "Assalto / DPS"
            }
            PlayerRole.DEFENSEUR_GARNISON -> when (language) {
                AppLanguage.FR -> "Défenseur / Garnison"
                AppLanguage.EN -> "Defender / Garrison"
                AppLanguage.DE -> "Verteidiger / Garnison"
                AppLanguage.TR -> "Savunma / Garnizon"
                AppLanguage.RU -> "Защита / гарнизон"
                AppLanguage.ZH -> "防守 / 驻军"
                AppLanguage.IT -> "Difensore / Guarnigione"
            }
            PlayerRole.SOUTIEN_CONTROLE -> when (language) {
                AppLanguage.FR -> "Soutien / Contrôle"
                AppLanguage.EN -> "Support / Control"
                AppLanguage.DE -> "Unterstützung / Kontrolle"
                AppLanguage.TR -> "Destek / Kontrol"
                AppLanguage.RU -> "Поддержка / контроль"
                AppLanguage.ZH -> "支援 / 控制"
                AppLanguage.IT -> "Supporto / Controllo"
            }
            PlayerRole.POLYVALENT_F2P -> when (language) {
                AppLanguage.FR -> "Polyvalent / F2P"
                AppLanguage.EN -> "Versatile / F2P"
                AppLanguage.DE -> "Vielseitig / F2P"
                AppLanguage.TR -> "Çok yönlü / F2P"
                AppLanguage.RU -> "Универсал / F2P"
                AppLanguage.ZH -> "多面手 / F2P"
                AppLanguage.IT -> "Versatile / F2P"
            }
        }

    private fun fetchDirectInternetGuides(
        mode: AdviceMode,
        language: AppLanguage,
        playerRole: PlayerRole,
        heroes: List<HeroRecord>,
        gorillaName: String? = null
    ): TacticalAdviceResult {
        val cacheKey = GuideCacheKey(mode, language, heroes.firstOrNull()?.nom?.trim().orEmpty())
        val collected = synchronized(guideCache) {
            val cached = guideCache[cacheKey]
            if (cached != null && System.nanoTime() < cached.expiresAtNanos) cached.posts
            else {
                guideCache.remove(cacheKey)
                null
            }
        } ?: loadSingleFlight(guidePostsInFlight, cacheKey) {
            fetchDirectGuidePosts(mode, language, heroes).also { posts ->
                if (posts.isNotEmpty()) {
                    synchronized(guideCache) {
                        guideCache[cacheKey] = GuideCacheEntry(
                            posts = posts.toList(),
                            expiresAtNanos = System.nanoTime() + GUIDE_CACHE_TTL_NANOS
                        )
                        while (guideCache.size > MAX_GUIDE_CACHE_ENTRIES) {
                            val oldestKey = guideCache.keys.firstOrNull() ?: break
                            guideCache.remove(oldestKey)
                        }
                    }
                }
            }
        }

        if (collected.isEmpty()) {
            error("Aucun guide Internet accessible. Vérifiez votre connexion.")
        }

        val heroNames = heroes.map { it.nom }
        val modeLabel = mode.titleFor(language)
        val nowIso = Instant.now().toString()

        // Direct guide retrieval is not a hero-ranking engine. Never attach the
        // first three roster entries to unrelated articles as if they were selected.
        val fallbackHeroRankingWarning = directGuideFallbackWarning(language)
        val recommendations = collected.take(4).map { post ->
            AdviceRecommendation(
                titre = post.title.ifBlank { modeLabel },
                detail = post.excerpt.ifBlank { mode.briefFor(language) },
                herosCibles = emptyList(),
                incertain = true,
                raisonIncertitude = fallbackHeroRankingWarning,
                imageUrl = post.imageUrl
            )
        }

        val sources = collected.take(8).map { post ->
            GroundedWebSource(
                title = post.title.ifBlank { post.url },
                url = post.url,
                detectedDate = post.dateStr,
                imageUrl = post.imageUrl
            )
        }

        val tacticalBase = buildString {
            append(mode.briefFor(language))
            if (mode == AdviceMode.GORILLA_LEGION) {
                if (!gorillaName.isNullOrBlank()) {
                    append(" ")
                    append(when (language) {
                        AppLanguage.FR -> "Gorille sélectionné : $gorillaName. Vérifiez le bonus affiché en jeu ; les calendriers communautaires divergent."
                        AppLanguage.IT -> "Gorilla selezionato: $gorillaName. Verifica il bonus nel gioco: i calendari della community non concordano."
            AppLanguage.EN -> "Selected Gorilla: $gorillaName. Verify the in-game bonus; community schedules conflict."
                        AppLanguage.DE -> "Ausgewählter Gorilla: $gorillaName. Prüfe den Bonus im Spiel; Community-Zeitpläne widersprechen sich."
                        AppLanguage.TR -> "Seçilen Goril: $gorillaName. Topluluk takvimleri farklı olduğundan oyun içi bonusu doğrulayın."
                        AppLanguage.RU -> "Выбранная горилла: $gorillaName. Проверьте бонус в игре: расписания сообщества расходятся."
                        AppLanguage.ZH -> "已选择大猩猩：$gorillaName。社区日程存在差异，请以游戏内显示的加成为准。"
                    })
                } else {
                    append(" ")
                    append(when (language) {
                        AppLanguage.FR -> "Gorille non confirmé : ne déduisez pas le boss ou son bonus du seul jour de la semaine."
                        AppLanguage.IT -> "Gorilla non confermato: non dedurre il boss o il bonus dal solo giorno della settimana."
            AppLanguage.EN -> "Gorilla not confirmed: do not infer the boss or bonus from the weekday alone."
                        AppLanguage.DE -> "Gorilla nicht bestätigt: Leite Boss oder Bonus nicht allein aus dem Wochentag ab."
                        AppLanguage.TR -> "Goril doğrulanmadı: Boss veya bonusu yalnızca haftanın gününe göre tahmin etmeyin."
                        AppLanguage.RU -> "Горилла не подтверждена: не определяйте босса или бонус только по дню недели."
                        AppLanguage.ZH -> "尚未确认大猩猩：不要仅凭星期推断首领或加成。"
                    })
                }
            }
        }
        // The fallback does not evaluate playerRole, so do not imply role-specific advice.
        val synthText = directGuideFallbackSynthesis(modeLabel, tacticalBase)

        val compText = if (heroNames.isNotEmpty()) {
            when (language) {
                AppLanguage.FR -> "Héros du profil (non classés) : ${heroNames.joinToString(", ")}."
                AppLanguage.TR -> "Profildeki kahramanlar (sıralanmadı): ${heroNames.joinToString(", ")}."
                AppLanguage.RU -> "Герои профиля (без рейтинга): ${heroNames.joinToString(", ")}."
                AppLanguage.ZH -> "档案中的英雄（未排名）：${heroNames.joinToString(", ")}。"
                AppLanguage.DE -> "Helden im Profil (nicht bewertet): ${heroNames.joinToString(", ")}."
                AppLanguage.IT -> "Eroi nel profilo (non classificati): ${heroNames.joinToString(", ")}."
            AppLanguage.EN -> "Heroes in profile (not ranked): ${heroNames.joinToString(", ")}."
            }
        } else {
            noHeroesWarning(language)
        }

        return TacticalAdviceResult(
            mode = mode.apiId,
            language = language.code,
            generatedAt = nowIso,
            generatedAtIso = nowIso,
            synthese = synthText,
            compositionRecommandee = compText,
            recommandations = recommendations,
            informationsIncertaines = buildList {
                add(fallbackHeroRankingWarning)
                if (heroNames.isEmpty()) add(noHeroesWarning(language))
            },
            sources = sources,
            geminiWarning = null
        )
    }

    private fun extractPostImageUrl(postObj: JsonObject, contentHtml: String): String? {
        runCatching {
            val embedded = postObj["_embedded"] as? JsonObject
            val mediaArr = embedded?.get("wp:featuredmedia") as? JsonArray
            val firstMedia = mediaArr?.firstOrNull() as? JsonObject
            if (firstMedia != null) {
                val sizes = firstMedia["media_details"]
                    ?.let { it as? JsonObject }
                    ?.get("sizes")
                    ?.let { it as? JsonObject }

                val candidates = listOf("lojxlab-card", "medium_large", "large", "medium")
                for (key in candidates) {
                    val sizeUrl = (sizes?.get(key) as? JsonObject)
                        ?.get("source_url")
                        ?.let { it as? kotlinx.serialization.json.JsonPrimitive }
                        ?.contentOrNull
                    if (!sizeUrl.isNullOrBlank() && sizeUrl.startsWith("http")) return sizeUrl
                }

                val fallbackUrl = (firstMedia["source_url"] as? kotlinx.serialization.json.JsonPrimitive)
                    ?.contentOrNull
                if (!fallbackUrl.isNullOrBlank() && fallbackUrl.startsWith("http")) return fallbackUrl
            }
        }

        val imgMatch = Regex("""https?://[^\s"'<>]+\.(?:webp|png|jpg|jpeg)""", RegexOption.IGNORE_CASE)
            .find(contentHtml)
        return imgMatch?.value
    }

    private fun translateSafely(text: String, language: AppLanguage): String {
        if (text.isBlank() || language == AppLanguage.EN) return text
        return runCatching {
            val encoded = URLEncoder.encode(text.take(450), "UTF-8")
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=${language.code}&dt=t&q=$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: return text
                if (!resp.isSuccessful || !raw.trimStart().startsWith("[")) return text
                val outer = json.parseToJsonElement(raw).jsonArray
                val segments = outer.firstOrNull()?.jsonArray ?: return text
                val translated = buildString {
                    for (seg in segments) {
                        val part = (seg as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull
                        if (part != null) append(part)
                    }
                }.trim()
                translated.ifBlank { text }
            }
        }.getOrDefault(text)
    }

    private fun noHeroesWarning(lang: AppLanguage): String = when (lang) {
        AppLanguage.FR -> "Aucun héros scanné : appuyez sur « Analyser l’écran » sur votre page Héros."
        AppLanguage.TR -> "Henüz kahraman taranmadı: Kahramanlar ekranında « Ekranı Tara » butonuna basın."
        AppLanguage.RU -> "Герои ещё не отсканированы: нажмите « Сканировать » на экране героев."
        AppLanguage.ZH -> "暂未扫描英雄：请在英雄界面点击「扫描屏幕」。"
        AppLanguage.DE -> "Noch keine Helden gescannt: Tippe auf der Heldenseite auf « Scannen »."
        AppLanguage.IT -> "Nessun eroe ancora acquisito: tocca « Analizza schermata » nella sezione Eroi."
            AppLanguage.EN -> "No heroes scanned yet: tap « Scan screen » on your Heroes screen."
    }

    private fun cleanHtml(input: String): String =
        input
            .replace(Regex("<[^>]*>"), " ")
            .replace("&#8217;", "'")
            .replace("&#8211;", "–")
            .replace("&#038;", "&")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace(Regex("\\s+"), " ")
            .trim()

    @Serializable
    private data class AnalyzeWrapper(
        val analysis: ScreenshotAnalysis,
        val analyzedAt: String
    )

    @Serializable
    private data class AdviceWrapper(
        val advice: TacticalAdviceResult
    )

    @Serializable
    private data class HeroEnrichRequest(
        val names: List<String>,
        val language: String
    )

    @Serializable
    private data class AdviceRequestPayload(
        val mode: String,
        val language: String,
        val playerRole: String,
        val playerRoleLabel: String,
        val heroes: List<HeroRecord>,
        val robots: List<RobotRecord> = emptyList(),
        val powerText: String? = null,
        val eventPosition: String = "joiner",
        val marchCapacity: Long? = null,
        val gorillaName: String? = null
    )
}
