package com.landsofjail.assistant.data

import kotlinx.serialization.Serializable
import java.net.HttpURLConnection
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.concurrent.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

@Serializable
data class GiftCodeEntry(
    val code: String,
    val status: String,
    val source: String,
    val firstSeen: String = "",
    val lastChecked: String = "",
    val expiresAt: String = "",
    val reward: String = "",
    val note: String = "",
    val playerStatus: String = ""
)

@Serializable
data class GiftCodeSnapshot(
    val updatedAt: String = "",
    val sourceErrors: List<String> = emptyList(),
    val entries: List<GiftCodeEntry> = emptyList()
)

object GiftCodeRepository {
    /**
     * Isolates ordinary source failures while preserving coroutine cancellation and fatal JVM errors.
     * runCatching is deliberately avoided here because it catches Throwable, including VM failures.
     */
    internal fun <T> fetchSourceResult(sourceName: String, fetch: () -> T): Pair<String, Result<T>> {
        return try {
            sourceName to Result.success(fetch())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (fatal: VirtualMachineError) {
            throw fatal
        } catch (fatal: ThreadDeath) {
            throw fatal
        } catch (fatal: LinkageError) {
            throw fatal
        } catch (error: Exception) {
            sourceName to Result.failure(error)
        }
    }

    internal const val MAX_SOURCE_BYTES = 4 * 1024 * 1024

    /** Reads one community HTML source without allowing an unbounded response body. */
    internal fun readBoundedUtf8(input: InputStream, maxBytes: Int = MAX_SOURCE_BYTES): String {
        require(maxBytes > 0) { "Maximum source size must be positive." }
        val output = ByteArrayOutputStream(minOf(maxBytes, 8192))
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) {
                val single = input.read()
                if (single < 0) break
                if (total >= maxBytes) throw IOException("Gift-code source exceeds the configured size limit.")
                output.write(single)
                total++
            } else {
                if (count > maxBytes - total) {
                    throw IOException("Gift-code source exceeds the configured size limit.")
                }
                output.write(buffer, 0, count)
                total += count
            }
        }
        return String(output.toByteArray(), Charsets.UTF_8)
    }

    // Automatic source checks are limited to one attempt every six hours.
    const val AUTO_REFRESH_INTERVAL_MS = 6 * 60 * 60 * 1000L
    const val COMMUNITY_SOURCE_COUNT = 8

    internal fun hasSuccessfulSourceRefresh(snapshot: GiftCodeSnapshot): Boolean =
        snapshot.sourceErrors.size < COMMUNITY_SOURCE_COUNT

    internal fun shouldAutoRefresh(lastRefreshAtMs: Long, nowMs: Long): Boolean =
        lastRefreshAtMs <= 0L || nowMs < lastRefreshAtMs || nowMs - lastRefreshAtMs >= AUTO_REFRESH_INTERVAL_MS

    const val XLAB_URL = "https://lojxlab.com/promo-codes/"
    const val GUIDE_URL = "https://guideloj.com/fr/codes"
    const val GUIDE_HOME_URL = "https://guideloj.com/fr/home"
    const val ALLIANCE_PORTAL_URL = "https://loj.dookee.ru/en/codes/"
    const val LOJ_WIKI_URL = "https://lojwiki.com/codes/"
    const val NINE_TO_FIVE_GAMING_URL = "https://9to5gaming.com/lands-of-jail-codes/"

    private val allowedGiftCodeSourceHosts = setOf(
        "lojxlab.com", "www.lojxlab.com",
        "guideloj.com", "www.guideloj.com",
        "pocketgamer.com", "www.pocketgamer.com",
        "mrguider.org", "www.mrguider.org",
        "loj.dookee.ru",
        "lojwiki.com", "www.lojwiki.com",
        "9to5gaming.com", "www.9to5gaming.com"
    )

    internal fun isAllowedGiftCodeSourceUrl(url: URL): Boolean =
        url.protocol.equals("https", ignoreCase = true) &&
            url.userInfo == null &&
            (url.port == -1 || url.port == 443) &&
            url.host.lowercase(Locale.ROOT) in allowedGiftCodeSourceHosts

    internal fun resolveAllowedGiftCodeRedirect(current: URL, location: String): URL? {
        val next = try {
            URL(current, location)
        } catch (_: Exception) {
            return null
        }
        return next.takeIf(::isAllowedGiftCodeSourceUrl)
    }

    private val communityListedCodes = listOf(
        "VIP777", "LOJ3648", "LOJNOW", "LOJ1478",
        "loj777", "loj888", "loj5791", "loj3579"
    )
    private val expiredCodes = listOf(
        "ZYKtwu9hchxuSv" to "26/09/2026",
        "BACK2PLAY" to "29/07/2026",
        "HappyMay1st" to "03/05/2026",
        "AprilFool2026" to "03/04/2026",
        "LOJ1stAnniversary" to "23/03/2026",
        "2026HERDAY" to "11/03/2026",
        "LOJLOVE2026" to "18/02/2026",
        "XMASG2025" to "28/12/2025",
    )
    private val unverifiedCodes = listOf("RuStore777", "HeartofWar777", "R8K3L7T5", "C5F2R9A1")

    fun initialSnapshot(): GiftCodeSnapshot {
        val entries = buildList {
            communityListedCodes.forEach {
                val rewards = when (it.lowercase(Locale.ROOT)) {
                    "vip777" -> "3 000 diamants, 10 fragments de héros épiques, 30 pièces d’équipement (100 EXP), 50 coffres de ressources au choix II et 30 objets d’endurance (10)."
                    "loj3648" -> "3 000 diamants, 3 fragments de héros légendaires et 4 accélérateurs (1 h) de construction, d’entraînement et de recherche."
                    "lojnow" -> "3 000 diamants, 20 cartes de ravitaillement avancées, 10 objets d’EXP héros (10 000), 30 coffres de ressources au choix II et 5 accélérateurs universels (1 h)."
                    "loj1478" -> "3 000 diamants, 10 équipements de précision, 10 objets d’EXP héros (10 000), 5 accélérateurs de marche II et 30 coffres de ressources au choix II."
                    "loj777" -> "1 000 diamants, 2 fragments de héros légendaires, 2 accélérateurs (1 h) de construction, d’entraînement et de recherche."
                    "loj888" -> "1 000 diamants, 5 fragments de héros épiques, 5 pièces d’équipement (100 EXP), 10 coffres de ressources au choix II et 15 objets d’endurance (10)."
                    "loj5791" -> "1 000 diamants, 3 équipements de précision, 10 coffres de ressources au choix II et 5 accélérateurs universels (1 h)."
                    else -> "1 000 diamants, 5 cartes de ravitaillement avancées, 10 coffres de ressources au choix II et 3 accélérateurs universels (1 h)."
                }
                add(GiftCodeEntry(it, "COMMUNITY_LISTED", "LOJ XLab · annonce communautaire du canal #gift-codes",
                    "21/09/2026", "01/11/2026", reward = rewards,
                    note = "LOJ XLab rapporte une publication du 21/09/2026 et des tests communautaires le 13/10/2026 ; sa dernière vérification publiée date du 01/11/2026. Ce code n’est pas vérifié en direct par l’application : confirmer le résultat dans le jeu. Aucune expiration annoncée par cette source."))
            }
            expiredCodes.forEach { (code, expiry) ->
                add(GiftCodeEntry(code, "EXPIRED", "LOJ XLab · historique", expiresAt = expiry,
                    note = "Code classé expiré par la source communautaire."))
            }
            // Code publié le 26/11/2026 dans le canal officiel selon deux
            // catalogues communautaires ; échéance serveur sans fuseau confirmé.
            // Il reste à vérifier tant qu'une réponse du jeu n'a pas été rapportée.
            add(GiftCodeEntry(
                "4AWwVMpUETEgzM", "NEEDS_REVIEW", "Alliance Portal / MrGuider · 26/11/2026",
                firstSeen = "26/11/2026", expiresAt = "30/11/2026",
                note = "Code récent signalé comme publié dans le canal officiel. Échéance annoncée au 30/11/2026 à 23:59 heure serveur, fuseau UTC inconnu. Non testé par l'application ; vérifier le résultat dans le jeu."
            ))
            // Le code Thanksgiving est daté du 30/11/2025 par LOJ XLab.
            // Pocket Gamer affiche une échéance sans année dans sa liste 2026 ;
            // l'historique daté de la source spécialisée prévaut ici.
            add(GiftCodeEntry("N4HDYuJxkQKur5", "EXPIRED", "LOJ XLab · Thanksgiving 2025 / Pocket Gamer",
                firstSeen = "22/11/2026", expiresAt = "30/11/2025",
                note = "LOJ XLab date ce code Thanksgiving du 30/11/2025. Pocket Gamer affiche une échéance sans année dans sa liste de novembre 2026 ; date ambiguë écartée. Code classé expiré."))
            unverifiedCodes.forEach {
                add(GiftCodeEntry(it, "UNVERIFIED", "LOJ XLab · autres sites",
                    note = "Non publié dans la liste officielle ; disponibilité non confirmée."))
            }
            listOf(
                GiftCodeEntry("LOJCANDY49", "NEEDS_REVIEW", "Pocket Gamer / MrGuider",
                    firstSeen = "31/10/2025", expiresAt = "02/11/2025",
                    note = "Sources contradictoires : une liste récente le dit actif, une autre indique une ancienne expiration. À tester."),
                GiftCodeEntry("GuZQdq1KnWQJMx", "UNVERIFIED", "Pocket Gamer · 22/11/2026",
                    firstSeen = "22/11/2026", note = "Récompenses annoncées : 9 000 diamants, 7 éclats légendaires et accélérations. Non confirmé par l’équipe du jeu."),
                GiftCodeEntry("WELOJAIL111", "UNVERIFIED", "Pocket Gamer · 22/11/2026",
                    firstSeen = "22/11/2026", note = "Récompenses annoncées : cartes d’approvisionnement, diamants et pièces d’équipement. Non confirmé officiellement."),
                GiftCodeEntry("JAILGIFT2025", "UNVERIFIED", "Pocket Gamer · 22/11/2026",
                    firstSeen = "22/11/2026", note = "Code cité par un site tiers ; validité à vérifier."),
                GiftCodeEntry("VUBhpc4ec7cNwP", "EXPIRED", "MrGuider · 30/10/2026",
                    firstSeen = "30/10/2026", expiresAt = "02/11/2026",
                    note = "Expiration publiée au 2 novembre 2026, heure serveur non précisée."),
                GiftCodeEntry("KOF777", "UNVERIFIED", "MrGuider",
                    note = "Code listé par un site tiers, sans validation officielle."),
                GiftCodeEntry("KOF888", "UNVERIFIED", "MrGuider",
                    note = "Code listé par un site tiers, sans validation officielle."),
                GiftCodeEntry("KOF1234", "UNVERIFIED", "MrGuider",
                    note = "Code listé par un site tiers, sans validation officielle."),
                GiftCodeEntry(
                    "LOJplayonPC", "UNVERIFIED", "MrGuider · liste actualisée le 19/12/2026",
                    lastChecked = "19/12/2026",
                    note = "Signalé dans la liste des codes fonctionnels de MrGuider. Pas de confirmation officielle ni de test en jeu enregistré."
                ),
                GiftCodeEntry(
                    "LOJValentine214", "NEEDS_REVIEW", "MrGuider · liste actualisée le 19/12/2026",
                    lastChecked = "19/12/2026",
                    note = "Statut contradictoire : affiché parmi les codes fonctionnels et parmi les codes expirés sur la même page. À tester dans le jeu ; aucune expiration ne peut être retenue sans clarification."
                )
            ).forEach { add(it) }
        }
        // Apply only explicit published expiry dates even to the offline
        // starter catalog; a stale cached status must not outlive its date.
        return GiftCodeSnapshot(entries = applyPublishedExpiryDates(entries, LocalDate.now()).let(::sortByFirstSeenDate))
    }

    suspend fun refresh(previous: GiftCodeSnapshot): GiftCodeSnapshot {
        val now = Instant.now().toString()
        val errors = mutableListOf<String>()
        val found = linkedMapOf<String, GiftCodeEntry>()
        previous.entries.forEach { found[it.code] = it }

        val sources = listOf(
            "LOJ XLab" to XLAB_URL,
            "GuideLOJ FR · codes" to GUIDE_URL,
            "GuideLOJ FR · accueil" to GUIDE_HOME_URL,
            "Pocket Gamer" to "https://www.pocketgamer.com/lands-of-jail/codes/",
            "MrGuider" to "https://www.mrguider.org/codes/lands-of-jail-codes/",
            // Independent, frequently compared community catalogue; its entries
            // are still marked unverified until a player redeems them in-game.
            "Alliance Portal · gift codes" to ALLIANCE_PORTAL_URL,
            // These two secondary catalogs are corroboration only; codes found here remain unverified
            // unless independently confirmed by the game or a trusted in-game redemption report.
            "LOJ Wiki" to LOJ_WIKI_URL,
            "9to5Gaming" to NINE_TO_FIVE_GAMING_URL
        )
        val downloaded = coroutineScope {
            sources.map { (sourceName, url) ->
                async(Dispatchers.IO) { fetchSourceResult(sourceName) { fetch(url) } }
            }.awaitAll()
        }
        for ((sourceName, result) in downloaded) {
            val html = result.getOrNull()
            if (html == null) {
                errors += "$sourceName : ${result.exceptionOrNull()?.message ?: "source inaccessible"}"
                continue
            }
            val checkedDate = extractSourceCheckedDate(html)
            for ((code, nearby) in extractCandidatesFromHtml(html)) {
                val key = code
                val existing = found[key]
                val looksExpired = nearby.contains("ended codes") || nearby.contains("expired") ||
                    nearby.contains("expiry date has passed") || nearby.contains("published expiry date has passed") ||
                    nearby.contains("codes expir") || nearby.contains("codes termin")
                found[key] = mergeSourceCandidate(existing, code, sourceName, checkedDate, looksExpired)
                val publishedExpiry = parsePublishedExpiryDate(nearby)
                if (publishedExpiry.isNotBlank()) {
                    found[key] = found.getValue(key).copy(expiresAt = publishedExpiry)
                }
            }
        }

        val today = LocalDate.now()
        val merged = applyPublishedExpiryDates(found.values.toList(), today).let(::sortByFirstSeenDate)
        return if (errors.size == sources.size) {
            previous.copy(sourceErrors = errors, entries = applyPublishedExpiryDates(previous.entries, today))
        } else {
            GiftCodeSnapshot(updatedAt = now, sourceErrors = errors, entries = merged)
        }
    }

    /**
     * Merge a code found on another source. An explicit expired-section context
     * downgrades an existing listing to review, but never declares it expired
     * without a published expiry date.
     */
    internal fun mergeSourceCandidate(
        existing: GiftCodeEntry?,
        code: String,
        sourceName: String,
        checkedDate: String,
        looksExpired: Boolean
    ): GiftCodeEntry {
        if (existing == null) {
            return GiftCodeEntry(
                code = code,
                status = if (looksExpired) "NEEDS_REVIEW" else "UNVERIFIED",
                source = sourceName,
                lastChecked = checkedDate,
                note = if (looksExpired) "La page mentionne une expiration à proximité ; confirmation nécessaire."
                    else "Code repéré sur une source communautaire ; à tester dans le jeu."
            )
        }
        val mergedSource = (existing.source.split(" · ") + sourceName).distinct().joinToString(" · ")
        val shouldReview = looksExpired && existing.status != "EXPIRED" && existing.status != "NEEDS_REVIEW"
        val note = if (shouldReview &&
            !existing.note.contains("expiration à proximité", ignoreCase = true)) {
            listOf(existing.note, "Une autre source le place dans un contexte de codes expirés ; vérification nécessaire.")
                .filter { it.isNotBlank() }.joinToString(" ")
        } else existing.note
        return existing.copy(
            status = if (shouldReview) "NEEDS_REVIEW" else existing.status,
            source = mergedSource,
            lastChecked = newerDate(existing.lastChecked, checkedDate),
            note = note
        )
    }

    /** Records a player's local redemption result without changing source validity. */
    internal fun markAsUsed(snapshot: GiftCodeSnapshot, code: String, used: Boolean): GiftCodeSnapshot =
        snapshot.copy(entries = snapshot.entries.map { entry ->
            if (entry.code == code) {
                entry.copy(playerStatus = if (used) "ALREADY_USED" else "")
            } else entry
        })

    /** Applies only an explicit published expiry date; never infers expiry from silence. */
    internal fun applyPublishedExpiryDates(
        entries: List<GiftCodeEntry>,
        today: LocalDate
    ): List<GiftCodeEntry> = entries.map { entry ->
        val expiry = parseExpiryDate(entry.expiresAt)
        if (expiry != null && !expiry.isAfter(today) && entry.status != "EXPIRED") {
            entry.copy(
                status = "EXPIRED",
                note = listOf(entry.note, "Date d'expiration publiée dépassée ; statut actualisé automatiquement.")
                    .filter { it.isNotBlank() }.joinToString(" ")
            )
        } else entry
    }

    private fun parseExpiryDate(value: String): LocalDate? {
        if (value.isBlank()) return null
        val patterns = listOf(
            DateTimeFormatter.ofPattern("d/M/uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("d.M.uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("d-M-uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ISO_LOCAL_DATE.withResolverStyle(ResolverStyle.STRICT)
        )
        return patterns.firstNotNullOfOrNull { pattern ->
            runCatching { LocalDate.parse(value.trim(), pattern) }.getOrNull()
        }
    }

    /** Extracts only a date explicitly labelled as a source check/update date. */
    internal fun extractSourceCheckedDate(pageHtml: String): String =
        Regex("(?i)(?:last recorded verification|last checked|checked|updated|lists compared|derni[eè]re v[eé]rification|derni[eè]re mise [àa] jour|mis[e] [àa] jour)\\s*[:\\-]?\\s*(?:on\\s*)?([0-9]{1,2}[./-][0-9]{1,2}[./-]20[0-9]{2}|[0-9]{1,2}\\s+[A-Za-zÀ-ÿ]+\\s+20[0-9]{2}|[A-Za-zÀ-ÿ]+\\s+[0-9]{1,2},?\\s+20[0-9]{2})")
            .find(stripTags(pageHtml))?.groupValues?.getOrNull(1).orEmpty()

    internal fun parseSourceDate(value: String): LocalDate? {
        if (value.isBlank()) return null
        val patterns = listOf(
            DateTimeFormatter.ofPattern("d/M/uuuu", Locale.ROOT),
            DateTimeFormatter.ofPattern("d.M.uuuu", Locale.ROOT),
            DateTimeFormatter.ofPattern("d-M-uuuu", Locale.ROOT),
            DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.FRENCH),
            DateTimeFormatter.ofPattern("d MMM uuuu", Locale.FRENCH),
            DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("MMM d, uuuu")
                .toFormatter(Locale.ENGLISH),
            DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("MMMM d, uuuu")
                .toFormatter(Locale.ENGLISH)
        ).map { it.withResolverStyle(ResolverStyle.STRICT) }
        return patterns.firstNotNullOfOrNull { pattern ->
            runCatching { LocalDate.parse(value.trim(), pattern) }.getOrNull()
        }
    }

    /** Reads an explicit published expiry date from the code's nearby source context. */
    internal fun parsePublishedExpiryDate(context: String): String {
        val pattern = Regex(
            "(?i)(?:published\\s+expiry\\s+date|expires?|valid\\s+(?:till|until))\\s*[:\\-]?\\s*(" +
                "\\d{1,2}[./-]\\d{1,2}[./-]20\\d{2}|" +
                "\\d{1,2}\\s+[A-Za-zÀ-ÿ]+\\s+20\\d{2}|" +
                "[A-Za-zÀ-ÿ]+\\s+\\d{1,2},?\\s+20\\d{2})"
        )
        val raw = pattern.find(context)?.groupValues?.getOrNull(1) ?: return ""
        val parsed = parseSourceDate(raw) ?: return ""
        return parsed.format(DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT))
    }

    /**
     * Newest recorded first-seen date first. This is source chronology, not a guaranteed official release date;
     * so a recently announced code is visible at the top even while it awaits testing.
     * Entries without a recorded first-seen date stay below dated entries.
     */
    internal fun sortByFirstSeenDate(entries: List<GiftCodeEntry>): List<GiftCodeEntry> =
        entries.sortedWith(
            compareByDescending<GiftCodeEntry> {
                parseSourceDate(it.firstSeen)?.toEpochDay() ?: Long.MIN_VALUE
            }.thenBy {
                when (it.status) {
                    "COMMUNITY_LISTED" -> 0
                    "UNVERIFIED" -> 1
                    "NEEDS_REVIEW" -> 2
                    "EXPIRED" -> 3
                    else -> 4
                }
            }.thenBy { it.code.lowercase(Locale.ROOT) }
        )

    private fun newerDate(existing: String, candidate: String): String {
        val oldValue = parseSourceDate(existing)
        val newValue = parseSourceDate(candidate)
        return if (newValue != null && (oldValue == null || newValue.isAfter(oldValue))) candidate else existing
    }

    /**
     * Reads explicit code elements and conservative plain-list fallbacks.
     * Plain text is accepted only inside a list/paragraph/table cell that
     * explicitly discusses gift/promo codes; ordinary page text is ignored.
     */
    internal fun extractCandidatesFromHtml(html: String): List<Pair<String, String>> {
        val candidates = linkedMapOf<String, Pair<String, String>>()
        val codeElements = Regex("(?is)<code[^>]*>(.*?)</code>")
        codeElements.findAll(html).forEach { match ->
            val code = decodeHtml(stripTags(match.groupValues[1])).trim()
            if (code.matches(Regex("[A-Za-z0-9]{6,20}"))) {
                val start = (match.range.first - 220).coerceAtLeast(0)
                val end = (match.range.last + 420).coerceAtMost(html.length)
                val context = stripTags(html.substring(start, end)).lowercase(Locale.ROOT)
                candidates[code] = code to context
            }
        }

        val blocks = Regex("(?is)<(?:li|p|td)[^>]*>(.*?)</(?:li|p|td)>")
        val headings = Regex("(?is)<h[1-6][^>]*>(.*?)</h[1-6]>")
        val token = Regex("(?<![A-Za-z0-9])[A-Za-z0-9]{6,20}(?![A-Za-z0-9])")
        val codeContext = Regex("(?i)\\b(gift\\s*codes?|promo\\s*codes?|coupon\\s*codes?|(?:active|expired|working|new)\\s+codes?|codes?\\s*(?:cadeaux?|actifs?|expir[eé]s?|fonctionnels?|for\\s+lands|of\\s+lands)|lands?\\s+of\\s+jail\\s+codes?)\\b")
        val excluded = setOf("ACTIVE", "EXPIRED", "LATEST", "REWARDS", "GIFTCO", "COUPON")

        fun collectBlock(blockHtml: String, inheritedHeading: String = "") {
            val plain = decodeHtml(stripTags(blockHtml))
            val context = "$inheritedHeading $plain".trim().lowercase(Locale.ROOT)
            if (!codeContext.containsMatchIn(context)) return
            token.findAll(plain).forEach tokenLoop@ { foundToken ->
                val code = foundToken.value
                val normalized = code.uppercase(Locale.ROOT)
                // The fallback requires a digit or the game's LOJ prefix to avoid
                // treating ordinary uppercase words as redeemable codes.
                if (normalized in excluded || !(code.any(Char::isDigit) || normalized.startsWith("LOJ"))) return@tokenLoop
                val key = code
                if (!candidates.containsKey(key)) candidates[key] = code to context
            }
        }

        // Many guides put the heading ("Active gift codes") above a list whose
        // individual <li> elements contain only the code. Carry that heading only
        // until the next heading, so unrelated page sections are not harvested.
        val headingMatches = headings.findAll(html).toList()
        headingMatches.forEachIndexed { index, heading ->
            val headingText = decodeHtml(stripTags(heading.groupValues[1]))
            if (!codeContext.containsMatchIn(headingText)) return@forEachIndexed
            val sectionStart = heading.range.last + 1
            val sectionEnd = headingMatches.getOrNull(index + 1)?.range?.first ?: html.length
            val section = html.substring(sectionStart, sectionEnd)
            blocks.findAll(section).forEach { block -> collectBlock(block.groupValues[1], headingText) }
        }

        // Keep supporting pages that place the code-context phrase in each row.
        blocks.findAll(html).forEach { block -> collectBlock(block.groupValues[1]) }
        return candidates.values.toList()
    }

    private fun fetch(address: String): String {
        var currentUrl = URL(address)
        require(isAllowedGiftCodeSourceUrl(currentUrl)) { "Gift-code source URL is not allowed." }

        // Follow only a few HTTPS redirects to the explicitly configured source hosts.
        for (redirectCount in 0..3) {
            val connection = currentUrl.openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.requestMethod = "GET"
            connection.connectTimeout = 7_000
            connection.readTimeout = 7_000
            connection.setRequestProperty("User-Agent", "LandsOfJailAssistant/1.0 (gift-code checker)")
            connection.setRequestProperty("Accept", "text/html,application/xhtml+xml")
            try {
                val status = connection.responseCode
                if (status in 300..399) {
                    if (redirectCount == 3) error("Gift-code source exceeds the redirect limit.")
                    val location = connection.getHeaderField("Location")
                        ?: error("Gift-code source redirect has no location.")
                    currentUrl = resolveAllowedGiftCodeRedirect(currentUrl, location)
                        ?: error("Gift-code source redirect host is not allowed.")
                    continue
                }
                if (status !in 200..299) error("HTTP $status")
                return connection.inputStream.use { input -> readBoundedUtf8(input) }
            } finally {
                connection.disconnect()
            }
        }
        error("Gift-code source redirect limit exceeded.")
    }

    private fun stripTags(value: String): String =
        value.replace(Regex("(?is)<script.*?</script>|<style.*?</style>"), " ")
            .replace(Regex("(?s)<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")

    private fun decodeHtml(value: String): String = value
        .replace("&amp;", "&").replace("&quot;", "\"")
        .replace("&#039;", "'").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&nbsp;", " ")
}
