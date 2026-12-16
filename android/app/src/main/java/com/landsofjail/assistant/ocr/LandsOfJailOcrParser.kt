package com.landsofjail.assistant.ocr

import android.content.Context
import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.landsofjail.assistant.model.toNonNegativeWholeLongOrNull
import com.landsofjail.assistant.model.*
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean

data class LocalOcrExtraction(
    val rawText: String,
    val detectedCategory: String,
    val ocrSnippet: String,
    val power: PowerMetric?,
    val resources: List<ResourceRecord>,
    val heroes: List<HeroRecord>,
    val robots: List<RobotRecord>,
    val uncertainItems: List<UncertainItem>
)

internal fun normalizeOcrLanguageCode(languageCode: String): String =
    languageCode.trim().substringBefore('-').uppercase()

internal fun mergeOcrPasses(vararg passes: String): String {
    val seen = mutableSetOf<String>()
    return passes.asSequence()
        .flatMap { it.lineSequence() }
        .map(String::trim)
        .filter { line ->
            line.isNotEmpty() && seen.add(line.lowercase().replace(Regex("\\s+"), " "))
        }
        .joinToString("\n")
}


internal fun shouldRethrowFatalOcrError(error: Throwable): Boolean =
    error is VirtualMachineError || error is ThreadDeath || error is LinkageError

internal suspend fun runPrimaryOcrPassSafely(recognize: suspend () -> String): String = try {
    recognize()
} catch (cancelled: kotlinx.coroutines.CancellationException) {
    throw cancelled
} catch (_: Exception) {
    // An unavailable primary recognizer must not prevent the optional offline
    // Russian Tesseract pass from running.
    ""
}

object LandsOfJailOcrParser {

    private val KNOWN_HEROES = listOf(
        "Tyronn", "Phoenix", "Rin", "Rex", "Boogie", "Edwin", "Ada", "Otto",
        "Marcus", "Gerd", "Lee", "Jasser", "Patrick", "Mia", "Kate", "Darius",
        "Victor", "Molly", "Clara", "Hector", "Rico", "Vesper"
    )

    // Identités déjà présentes dans le classificateur local multi-écrans.
    // Les alias sont normalisés vers un seul enregistrement ; aucune identité
    // n'est créée à partir d'un nombre ou d'un libellé générique.
    private val KNOWN_ROBOTS = listOf(
        "Musashimaru", "Phantom Cat", "Ranger", "Infercore", "Hercules",
        "Halo", "Light Cone", "Atlax", "Yokozuna", "Bastion", "Pluto",
        "Dauntless", "Valiant", "Scorpio", "Chat Fantôme"
    )

    /**
     * Reconnaissance adaptée à la langue du jeu. Les moteurs ML Kit spécialisés
     * sont exécutés uniquement pour leur écriture; le russe utilise en plus
     * Tesseract hors-ligne. JA/KO sont acceptés même si ces langues ne sont pas
     * encore proposées dans le sélecteur de l'application.
     */
    suspend fun recognizeBitmap(
        context: Context,
        bitmap: Bitmap,
        languageCode: String
    ): String {
        val language = normalizeOcrLanguageCode(languageCode)
        val primaryText = runPrimaryOcrPassSafely { recognizeWithMlKit(bitmap, language) }

        // Run a second pass on a bounded grayscale/contrast image. The original
        // pass remains authoritative; a failed enhancement must not discard it.
        val enhancedText = if (maxOf(bitmap.width, bitmap.height) <= 2400) {
            try {
                val enhanced = OcrImagePreprocessor.enhanceForOcr(bitmap)
                try {
                    recognizeWithMlKit(enhanced, language)
                } finally {
                    if (!enhanced.isRecycled) enhanced.recycle()
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (shouldRethrowFatalOcrError(error)) throw error
                ""
            }
        } else {
            // Keep peak memory bounded on full-resolution QHD+ screenshots.
            ""
        }

        val mlKitText = mergeOcrPasses(primaryText, enhancedText)
        if (language != "RU") return mlKitText

        val russianText = try {
            RussianTesseractOcr.recognize(context.applicationContext, bitmap)
                .joinToString("\n") { it.text }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            // Cancellation must stop the whole OCR pipeline, not become an empty
            // Russian fallback result that lets parsing continue in the background.
            throw cancelled
        } catch (error: Throwable) {
            // Do not turn fatal VM/native-linkage failures (especially OOM) into
            // an apparently successful partial OCR result.
            if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) throw error
            // A missing/unavailable optional Tesseract model must not discard ML Kit.
            ""
        }
        return mergeOcrPasses(mlKitText, russianText)
    }

    @OptIn(InternalCoroutinesApi::class)
    private suspend fun recognizeWithMlKit(bitmap: Bitmap, languageCode: String): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = when (languageCode) {
                "ZH" -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
                "JA" -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
                "KO" -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
                else -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            }
            val closed = AtomicBoolean(false)

            fun closeRecognizer() {
                if (closed.compareAndSet(false, true)) recognizer.close()
            }

            cont.invokeOnCancellation { closeRecognizer() }
            try {
                recognizer.process(InputImage.fromBitmap(bitmap, 0))
                    .addOnSuccessListener { result ->
                        closeRecognizer()
                        cont.tryResume(result.text)?.let(cont::completeResume)
                    }
                    .addOnFailureListener { error ->
                        closeRecognizer()
                        cont.tryResumeWithException(error)?.let(cont::completeResume)
                    }
            } catch (error: Throwable) {
                closeRecognizer()
                if (shouldRethrowFatalOcrError(error)) throw error
                cont.tryResumeWithException(error)?.let(cont::completeResume)
            }
        }

    private fun containsKnownRobotIdentity(line: String): Boolean =
        KNOWN_ROBOTS.any { robotName ->
            Regex(
                """(?<![\p{L}\p{N}])${Regex.escape(robotName)}(?![\p{L}\p{N}])""",
                RegexOption.IGNORE_CASE
            ).containsMatchIn(line)
        }

    /**
     * Analyse OCR locale complète (puissance, QG/Prison, héros, ressources, type d'écran)
     * permettant un affichage immédiat dans l'appli même hors-ligne ou sans backend.
     */
    fun parseLocalOcrText(rawText: String): LocalOcrExtraction {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val uncertain = mutableListOf<UncertainItem>()
        val resources = mutableListOf<ResourceRecord>()
        val heroes = mutableListOf<HeroRecord>()
        val robots = mutableListOf<RobotRecord>()
        val seenHeroKeys = mutableSetOf<String>()
        val seenRobotKeys = mutableSetOf<String>()
        val seenResKeys = mutableSetOf<String>()
        var power: PowerMetric? = null
        var wardenLevel: String? = null

        val powerRegex = Regex("""(?:puissance|power|comb\.?\s*power|cp|мощь|战斗力|戰鬥力|战力|戰力|戦闘力|戦力|전투력)\s*[:\-]?\s*([0-9][0-9\s.,kmbKMB]+)""", RegexOption.IGNORE_CASE)
        val levelRegex = Regex("""(?:niv\.?|niveau|livello|seviye|lv\.?|level|等级|等級|レベル|레벨|ур\.?|уровень|stufe|nivel)\s*([0-9]+)""", RegexOption.IGNORE_CASE)
        val wardenRegex = Regex("""(?:warden\s*office|bureau\s*du\s*directeur|prison|qg|hq|офис\s+начальника)\s*(?:niv\.?|lv\.?|level|ур\.?)?\s*([0-9]+)""", RegexOption.IGNORE_CASE)

        val resourcePatterns = listOf(
            "Nourriture (Food)" to Regex("""(?:nourriture|food|vivres|comida|cibo|nahrung|еда|yiyecek)\s*[:\-]?\s*([0-9]{1,3}(?:[., ][0-9]{3})+\s*[kmbKMB]?|[0-9]+(?:[.,][0-9]+)?\s*[kmbKMB]?)""", RegexOption.IGNORE_CASE),
            "Bois (Wood)" to Regex("""(?:bois|wood|lumber|madera|legno|holz|дерево|odun)\s*[:\-]?\s*([0-9]{1,3}(?:[., ][0-9]{3})+\s*[kmbKMB]?|[0-9]+(?:[.,][0-9]+)?\s*[kmbKMB]?)""", RegexOption.IGNORE_CASE),
            "Acier (Steel)" to Regex("""(?:acier|steel|fer|iron|acero|acciaio|stahl|сталь|çelik)\s*[:\-]?\s*([0-9]{1,3}(?:[., ][0-9]{3})+\s*[kmbKMB]?|[0-9]+(?:[.,][0-9]+)?\s*[kmbKMB]?)""", RegexOption.IGNORE_CASE),
            "Essence (Gasoline)" to Regex("""(?:essence|gasoline|fuel|p[ée]trole|gasolina|benzina|benzin|бензин|benzin)\s*[:\-]?\s*([0-9]{1,3}(?:[., ][0-9]{3})+\s*[kmbKMB]?|[0-9]+(?:[.,][0-9]+)?\s*[kmbKMB]?)""", RegexOption.IGNORE_CASE),
            "Diamants (Gems)" to Regex("""(?:diamants?|diamonds?|gemmes?|gems?|diamantes?|diamanti|diamanten|алмазы|elmas)\s*[:\-]?\s*([0-9]{1,3}(?:[., ][0-9]{3})+\s*[kmbKMB]?|[0-9]+(?:[.,][0-9]+)?\s*[kmbKMB]?)""", RegexOption.IGNORE_CASE),
            "Cash / Or" to Regex("""(?:cash|gold|or|oro|золото|altın)\s*[:\-]?\s*([0-9]{1,3}(?:[., ][0-9]{3})+\s*[kmbKMB]?|[0-9]+(?:[.,][0-9]+)?\s*[kmbKMB]?)""", RegexOption.IGNORE_CASE)
        )

        for (line in lines) {
            val normalizedWardenLine = line.replace(
                Regex("""ур\.?\s*([0-9]+)\s*(офис\s+начальника)""", RegexOption.IGNORE_CASE),
                "\$2 ур. \$1"
            )
            wardenRegex.find(normalizedWardenLine)?.let { match ->
                if (wardenLevel == null) {
                    wardenLevel = "Niv. ${match.groupValues[1]}"
                }
            }

            // Une ligne identifiée comme fiche robot ne peut pas alimenter
            // la puissance du joueur : « Power » y désigne la statistique du robot.
            if (!containsKnownRobotIdentity(line)) {
                powerRegex.find(line)?.let { powerMatch ->
                    if (power == null) {
                        val valueText = powerMatch.groupValues[1].trim()
                        val numeric = parseCompactNumeric(valueText)
                        val isAmbiguous = valueText.contains("k", true) || valueText.contains("m", true) || numeric == null
                        power = PowerMetric(
                            puissanceTotaleTexte = valueText,
                            puissanceTotaleNumerique = numeric.toNonNegativeWholeLongOrNull(),
                            niveauPrisonOuQG = wardenLevel,
                            incertain = isAmbiguous,
                            raisonIncertitude = if (isAmbiguous) "Abréviation ou séparateur OCR à confirmer" else null
                        )
                    }
                }
            }

            // Ressources nommées
            for ((resLabel, regex) in resourcePatterns) {
                if (seenResKeys.contains(resLabel)) continue
                val match = regex.find(line)
                if (match != null) {
                    val qtyText = match.groupValues[1].trim()
                    seenResKeys.add(resLabel)
                    resources.add(
                        ResourceRecord(
                            nom = resLabel,
                            quantiteTexte = qtyText,
                            quantiteNumerique = parseCompactNumeric(qtyText),
                            incertain = qtyText.contains("k", true) || qtyText.contains("m", true),
                            raisonIncertitude = "Valeur OCR locale abrégée"
                        )
                    )
                }
            }

            // Héros connus du jeu détectés dans la ligne
            for (heroName in KNOWN_HEROES) {
                val heroPattern = Regex("""(?<![A-Za-zÀ-ÿ])${Regex.escape(heroName)}(?![A-Za-zÀ-ÿ])""", RegexOption.IGNORE_CASE)
                if (heroPattern.containsMatchIn(line) && !seenHeroKeys.contains(heroName.lowercase())) {
                    // Ne jamais attribuer le niveau de la ligne suivante : elle peut appartenir
                    // à un autre héros ou à un élément de l'interface.
                    val lvl = levelRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()
                    seenHeroKeys.add(heroName.lowercase())
                    heroes.add(
                        HeroRecord(
                            nom = heroName,
                            niveau = lvl,
                            niveauTexte = if (lvl != null) "Niv. $lvl" else "Niveau non lu",
                            incertain = lvl == null,
                            raisonIncertitude = if (lvl == null) "Héros repéré par OCR mais niveau non lu" else null
                        )
                    )
                }
            }

            // Ne pas créer de héros à partir d'un texte arbitraire avant « Niv. » :
            // les libellés d'interface et les erreurs OCR produisaient de faux héros.
            // Les héros non reconnus sont laissés à l'analyse visuelle serveur/catalogue.

            // Robot : détecter toutes les identités de la ligne avant d'associer
            // des statistiques. Si plusieurs robots apparaissent sur la même ligne OCR,
            // l'absence de géométrie empêche de savoir à quelle carte appartiennent
            // les libellés : on conserve les identités, mais on n'attribue aucune stat.
            val robotMatches = KNOWN_ROBOTS.sortedByDescending { it.length }.mapNotNull { robotName ->
                val pattern = Regex(
                    """(?<![\p{L}\p{N}])${Regex.escape(robotName)}(?![\p{L}\p{N}])""",
                    RegexOption.IGNORE_CASE
                )
                if (pattern.containsMatchIn(line)) robotName to canonicalRobotIdentity(robotName) else null
            }.filter { it.second.isNotBlank() }
            val distinctRobotIdentitiesOnLine = robotMatches.map { it.second }.distinct()
            for ((robotName, identity) in robotMatches) {
                if (seenRobotKeys.add(identity)) {
                    // Les stats sont fiables uniquement si une seule identité robot
                    // distincte figure sur cette ligne et si chaque valeur est libellée.
                    val canAttributeLineStats = distinctRobotIdentitiesOnLine.size == 1
                    val robotLevel = if (canAttributeLineStats) {
                        levelRegex.find(line)?.groupValues?.get(1)
                    } else null
                    val robotPower = if (canAttributeLineStats) Regex(
                        """(?:robot\s+)?(?:combat\s+power|robot\s+power|puissance|power|战斗力|戰鬥力|战力|戰力|戦闘力|戦力|전투력|мощь|kampfkraft|potenza|güç)\s*[:\-]?\s*([0-9][0-9\s.,kmbKMB]*)""",
                        RegexOption.IGNORE_CASE
                    ).find(line)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() } else null
                    val robotRarity = if (canAttributeLineStats) Regex(
                        """(?:rarity|rarete|rareté|rar\.?|stars?|étoiles?|稀有度|レアリティ|희귀도|редкость|seltenheit|rarità|nadirlik)\s*[:\-]?\s*([0-9]{1,2}|common|rare|epic|legendary|commun|épique|légendaire|普通|稀有|史诗|史詩|传说|傳說|コモン|レア|エピック|レジェンド|일반|희귀|영웅|전설|обычный|редкий|эпический|легендарный)""",
                        RegexOption.IGNORE_CASE
                    ).find(line)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() } else null
                    robots.add(
                        RobotRecord(
                            nom = if (identity == "phantom cat") "Phantom Cat" else robotName,
                            niveau = robotLevel,
                            puissance = robotPower,
                            rarete = robotRarity,
                            incertain = true,
                            raisonIncertitude = if (canAttributeLineStats) {
                                "Données OCR partielles ; niveau, puissance, rareté et compétences doivent être vérifiés"
                            } else {
                                "Plusieurs robots détectés sur la même ligne ; statistiques non attribuées sans géométrie"
                            }
                        )
                    )
                }
            }
        }

        // Un nombre compact isolé ne doit pas devenir la puissance du joueur
        // lorsqu'un compteur d'éliminations ou une ressource nommée est présent.
        // Sans géométrie OCR, ces lignes ne peuvent pas être distinguées de façon fiable.
        val hasEliminationCounter = lines.any { line ->
            Regex(
                """(?:eliminations?|eliminaciones|eliminazioni|eliminierungen|убийств\w*|擊殺|击杀|撃破数|처치)""",
                RegexOption.IGNORE_CASE
            ).containsMatchIn(line)
        }
        if (power == null && resources.isEmpty() && !hasEliminationCounter) {
            val topPowerLine = lines.take(6).firstOrNull { l ->
                !containsKnownRobotIdentity(l) &&
                    Regex("""\b\d{1,3}(?:[.,\s]\d{3}){2,}\b|\b\d+(?:[.,]\d+)?\s*[MB]\b""").containsMatchIn(l)
            }
            if (topPowerLine != null) {
                val valueText = Regex("""\d{1,3}(?:[.,\s]\d{3}){2,}|\d+(?:[.,]\d+)?\s*[MB]""")
                    .find(topPowerLine)?.value?.trim() ?: topPowerLine
                power = PowerMetric(
                    puissanceTotaleTexte = valueText,
                    puissanceTotaleNumerique = parseCompactNumeric(valueText).toNonNegativeWholeLongOrNull(),
                    niveauPrisonOuQG = wardenLevel,
                    incertain = true,
                    raisonIncertitude = "Nombre détecté en haut d'écran (probablement Puissance)"
                )
            }
        }

        if (power != null && power?.niveauPrisonOuQG == null && wardenLevel != null) {
            power = power?.copy(niveauPrisonOuQG = wardenLevel)
        }

        // Use the full multilingual screen classifier rather than the old
        // six-category fallback, so the category saved with a capture matches
        // the OCR dictionaries for robots, equipment, labs, alliance, events, etc.
        val detectedCategory = ScreenRecognitionEngine.analyze(rawText).category

        if (lines.isEmpty()) {
            uncertain.add(
                UncertainItem(
                    champ = "Texte OCR",
                    valeurObservee = "Aucun texte reconnu",
                    raison = "Capture sombre, sans texte lisible ou en chargement"
                )
            )
        }

        val reviewedRobots = robots.map { robot ->
            // Every locally parsed robot still requires review; no repeated identity
            // is allowed to bypass field-level confirmation.
            robot.copy(
                incertain = true,
                raisonIncertitude = robot.raisonIncertitude
                    ?: "Données OCR partielles ; champs et compétences à vérifier"
            )
        }

        val ocrSnippet = if (lines.isNotEmpty()) {
            lines.take(6).joinToString(" · ").take(240)
        } else {
            "Image capturée (aucun texte OCR lisible)"
        }

        return LocalOcrExtraction(
            rawText = rawText,
            detectedCategory = detectedCategory,
            ocrSnippet = ocrSnippet,
            power = power,
            resources = resources,
            heroes = heroes,
            robots = reviewedRobots,
            uncertainItems = uncertain
        )
    }

    internal fun parseCompactNumeric(text: String): Double? {
        val compact = text.trim()
            .lowercase()
            .replace(" ", "")
            .replace("\u00a0", "")
            .replace("\u202f", "")
        if (compact.isEmpty()) return null

        val multiplier = when (compact.last()) {
            'b' -> 1_000_000_000.0
            'm' -> 1_000_000.0
            'k' -> 1_000.0
            else -> 1.0
        }
        val number = if (multiplier == 1.0) compact else compact.dropLast(1)
        if (number.isEmpty()) return null

        val normalized = when {
            number.contains('.') && number.contains(',') -> {
                // The rightmost separator is decimal; the other is a thousands separator.
                if (number.lastIndexOf('.') > number.lastIndexOf(',')) {
                    number.replace(",", "")
                } else {
                    number.replace(".", "").replace(',', '.')
                }
            }
            number.count { it == ',' } > 1 || number.count { it == '.' } > 1 -> {
                // Repeated separators are grouping only when every group has 3 digits.
                if (!Regex("""[0-9]{1,3}(?:[,.][0-9]{3})+""").matches(number)) return null
                number.replace(",", "").replace(".", "")
            }
            number.contains(',') || number.contains('.') -> {
                val separator = if (number.contains(',')) ',' else '.'
                val fraction = number.substringAfter(separator)
                if (fraction.length == 3 && number.substringBefore(separator).length in 1..3) {
                    number.replace(separator.toString(), "")
                } else {
                    number.replace(',', '.')
                }
            }
            else -> number
        }
        if (!normalized.matches(Regex("""[0-9]+(?:\.[0-9]+)?"""))) return null
        return normalized.toDoubleOrNull()?.times(multiplier)
    }
}
