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
    val uncertainItems: List<UncertainItem>,
    val buildingLevels: List<BuildingLevelObservation> = emptyList()
)

internal fun normalizeOcrLanguageCode(languageCode: String): String =
    languageCode.trim().substringBefore('-').uppercase()

internal fun mergeOcrPasses(vararg passes: String): String {
    // Keep repeated lines within one OCR pass: identical values can occur in
    // different screen regions (for example, the top bar and the open Bag).
    // Across passes, retain the maximum occurrence count rather than summing
    // duplicates from ORIGINAL/ENHANCED/Tesseract.
    val maxOccurrencesFromPreviousPasses = mutableMapOf<String, Int>()
    val mergedLines = mutableListOf<String>()

    for (passText in passes) {
        val occurrencesInCurrentPass = mutableMapOf<String, Int>()
        for (rawLine in passText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val key = line.lowercase().replace(Regex("\\s+"), " ")
            val occurrenceIndex = occurrencesInCurrentPass[key] ?: 0
            occurrencesInCurrentPass[key] = occurrenceIndex + 1
            if (occurrenceIndex >= (maxOccurrencesFromPreviousPasses[key] ?: 0)) {
                mergedLines += line
            }
        }

        occurrencesInCurrentPass.forEach { (key, count) ->
            val previousMaximum = maxOccurrencesFromPreviousPasses[key] ?: 0
            if (count > previousMaximum) {
                maxOccurrencesFromPreviousPasses[key] = count
            }
        }
    }

    return mergedLines.joinToString("\n")
}

/** Merge geometry from OCR passes without collapsing repeated labels at distinct screen positions. */
internal fun mergeStructuredOcrBoxes(passes: List<StructuredOcrPass>): List<OcrTextBox> {
    val merged = mutableListOf<OcrTextBox>()
    for (pass in passes) {
        val previousPassBoxes = merged.toList()
        for (box in pass.boxes) {
            val key = box.text.trim().lowercase().replace(Regex("\\s+"), " ")
            val duplicateFromEarlierPass = previousPassBoxes.any { existing ->
                if (existing.granularity != box.granularity) return@any false
                val existingKey = existing.text.trim().lowercase().replace(Regex("\\s+"), " ")
                if (existingKey != key) return@any false
                val intersectionWidth = (minOf(existing.right, box.right) - maxOf(existing.left, box.left)).coerceAtLeast(0)
                val intersectionHeight = (minOf(existing.bottom, box.bottom) - maxOf(existing.top, box.top)).coerceAtLeast(0)
                val intersection = intersectionWidth.toLong() * intersectionHeight.toLong()
                val existingArea = (existing.right - existing.left).coerceAtLeast(0).toLong() *
                    (existing.bottom - existing.top).coerceAtLeast(0).toLong()
                val candidateArea = (box.right - box.left).coerceAtLeast(0).toLong() *
                    (box.bottom - box.top).coerceAtLeast(0).toLong()
                val smallerArea = minOf(existingArea, candidateArea)
                smallerArea > 0L && intersection.toDouble() / smallerArea.toDouble() >= 0.60
            }
            if (!duplicateFromEarlierPass) merged += box
        }
    }
    return merged
}

internal fun shouldRethrowFatalOcrError(error: Throwable): Boolean =
    error is VirtualMachineError || error is ThreadDeath || error is LinkageError

/** Owns the bitmap handed to one asynchronous ML Kit task. Cancellation closes
 * the recognizer but deliberately keeps the bitmap alive until the task settles. */
internal class OcrTaskBitmapResources(
    private val bitmap: Bitmap,
    private val close: () -> Unit
) {
    private val closed = AtomicBoolean(false)
    private val released = AtomicBoolean(false)

    fun cancel() = closeOnce()

    fun finish() {
        try {
            closeOnce()
        } finally {
            releaseOnce()
        }
    }

    fun abortBeforeStart() = finish()

    private fun closeOnce() {
        if (!closed.compareAndSet(false, true)) return
        try {
            close()
        } catch (error: Throwable) {
            if (shouldRethrowFatalOcrError(error)) throw error
        }
    }

    private fun releaseOnce() {
        if (released.compareAndSet(false, true) && !bitmap.isRecycled) bitmap.recycle()
    }
}

internal suspend fun runPrimaryOcrPassSafely(recognize: suspend () -> String): String = try {
    recognize()
} catch (cancelled: kotlinx.coroutines.CancellationException) {
    throw cancelled
} catch (_: Exception) {
    ""
}

internal suspend fun <T> runStructuredOcrPassSafely(
    fallback: T,
    recognize: suspend () -> T
): T = try {
    recognize()
} catch (cancelled: kotlinx.coroutines.CancellationException) {
    throw cancelled
} catch (_: Exception) {
    fallback
}

enum class OcrEngine { ML_KIT, TESSERACT }
enum class OcrPassKind { ORIGINAL, ENHANCED }

data class StructuredOcrPass(
    val engine: OcrEngine,
    val pass: OcrPassKind,
    val text: String,
    /** All rectangles are normalized to the original screenshot's pixel coordinates. */
    val boxes: List<OcrTextBox>,
    val sourceWidth: Int,
    val sourceHeight: Int
)

data class StructuredOcrResult(
    val text: String,
    val boxes: List<OcrTextBox>,
    val passes: List<StructuredOcrPass>,
    val sourceWidth: Int,
    val sourceHeight: Int
)

object LandsOfJailOcrParser {
    private val KNOWN_HEROES = listOf(
        "Tyronn", "Phoenix", "Rin", "Rex", "Boogie", "Edwin", "Ada", "Otto",
        "Marcus", "Gerd", "Lee", "Jasser", "Patrick", "Mia", "Kate", "Darius",
        "Victor", "Molly", "Clara", "Hector", "Rico", "Vesper"
    )
    private val KNOWN_ROBOTS = listOf(
        "Musashimaru", "Phantom Cat", "Ranger", "Infercore", "Hercules",
        "Halo", "Light Cone", "Atlax", "Yokozuna", "Bastion", "Pluto",
        "Dauntless", "Valiant", "Scorpio", "Chat Fantôme"
    )

    // Explicit, unambiguous building labels only. Generic terms such as
    // "barracks" are deliberately excluded because they can refer to several buildings.
    private val KNOWN_BUILDING_ALIASES = linkedMapOf(
        "lab" to listOf("lab", "laboratory", "laboratoire", "laboratorio", "лаборатория", "实验室"),
        "warehouse" to listOf("warehouse", "entrepot", "entrepôt", "lager", "magazzino", "depo", "склад", "仓库"),
        "infirmary" to listOf("infirmary", "infirmerie", "infermeria", "krankenstation", "медпункт", "医疗站"),
        "communication_center" to listOf("communication center", "communications center", "centre des communications", "centro comunicazioni", "kommunikationszentrum", "центр связи", "通讯中心"),
        "command_center" to listOf("command center", "centre de commandement", "centro di comando", "kommandozentrum", "командный центр", "指挥中心", "司令部"),
        "gate" to listOf("gate", "porte", "cancello", "tor", "kapı", "ворота", "大门", "門"),
        "kitchen" to listOf("kitchen", "cuisine", "cucina", "kuche", "küche", "mutfak", "кухня", "厨房"),
        "cell" to listOf("cell", "cellule", "cella", "zelle", "hücre", "камера", "牢房", "独房"),
        "factory" to listOf("factory", "usine", "fabbrica", "fabrik", "fabrika", "завод", "工厂"),
        "robot_center" to listOf("robot center", "centre robot", "centro robot", "roboterzentrum", "robot merkezi", "центр роботов", "机器人中心"),
        "yard" to listOf("yard", "cour", "cortile", "hof", "avlu", "двор", "院子"),
        "warden_office" to listOf("warden office", "warden's office", "director's office", "bureau du directeur", "bureau directeur", "qg", "hq", "офис начальника", "典狱长办公室")
    )

    /** Compatibility API. New production callers should consume structured geometry. */
    suspend fun recognizeBitmap(context: Context, bitmap: Bitmap, languageCode: String): String =
        recognizeBitmapStructured(context, bitmap, languageCode).text

    /**
     * Runs the available OCR engines without discarding geometry. Every box is expressed
     * in the original screenshot coordinate space, including the enhanced ML Kit pass.
     */
    suspend fun recognizeBitmapStructured(
        context: Context,
        bitmap: Bitmap,
        languageCode: String
    ): StructuredOcrResult {
        val language = normalizeOcrLanguageCode(languageCode)
        val passes = mutableListOf<StructuredOcrPass>()
        val emptyPass = StructuredOcrPass(
            OcrEngine.ML_KIT, OcrPassKind.ORIGINAL, "", emptyList(), bitmap.width, bitmap.height
        )
        val primary = runStructuredOcrPassSafely(emptyPass) {
            recognizeWithMlKit(bitmap, language).copy(pass = OcrPassKind.ORIGINAL)
        }
        passes += primary

        if (maxOf(bitmap.width, bitmap.height) <= 2400) {
            val enhanced = try {
                OcrImagePreprocessor.enhanceForOcrWithTransform(bitmap)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (shouldRethrowFatalOcrError(error)) throw error
                null
            }
            if (enhanced != null) {
                try {
                    val enhancedPass = runStructuredOcrPassSafely(
                        emptyPass.copy(pass = OcrPassKind.ENHANCED)
                    ) {
                        val recognized = recognizeWithMlKit(enhanced.bitmap, language)
                        recognized.copy(
                            pass = OcrPassKind.ENHANCED,
                            boxes = OcrImagePreprocessor.mapBoxesToOriginal(recognized.boxes, enhanced),
                            sourceWidth = bitmap.width,
                            sourceHeight = bitmap.height
                        )
                    }
                    passes += enhancedPass
                } finally {
                    if (!enhanced.bitmap.isRecycled) enhanced.bitmap.recycle()
                }
            }
        }

        if (language == "RU") {
            val russianBoxes = try {
                RussianTesseractOcr.recognize(context.applicationContext, bitmap)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (shouldRethrowFatalOcrError(error)) throw error
                emptyList()
            }
            passes += StructuredOcrPass(
                engine = OcrEngine.TESSERACT,
                pass = OcrPassKind.ORIGINAL,
                text = russianBoxes.joinToString("\n") { it.text },
                boxes = russianBoxes,
                sourceWidth = bitmap.width,
                sourceHeight = bitmap.height
            )
        }

        val text = mergeOcrPasses(*passes.map { it.text }.toTypedArray())
        val boxes = mergeStructuredOcrBoxes(passes)
        return StructuredOcrResult(text, boxes, passes, bitmap.width, bitmap.height)
    }

    @OptIn(InternalCoroutinesApi::class)
    private suspend fun recognizeWithMlKit(
        bitmap: Bitmap,
        languageCode: String
    ): StructuredOcrPass =
        suspendCancellableCoroutine { cont ->
            // Each asynchronous ML Kit task owns a copy; caller may recycle its bitmap safely.
            val taskBitmap = try {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
                    ?: throw IllegalStateException("Copie bitmap OCR impossible.")
            } catch (error: Throwable) {
                if (shouldRethrowFatalOcrError(error)) throw error
                cont.tryResumeWithException(error)?.let(cont::completeResume)
                return@suspendCancellableCoroutine
            }
            val recognizer = try {
                when (languageCode) {
                    "ZH" -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
                    "JA" -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
                    "KO" -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
                    else -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                }
            } catch (error: Throwable) {
                if (!taskBitmap.isRecycled) taskBitmap.recycle()
                if (shouldRethrowFatalOcrError(error)) throw error
                cont.tryResumeWithException(error)?.let(cont::completeResume)
                return@suspendCancellableCoroutine
            }
            val resources = OcrTaskBitmapResources(taskBitmap) { recognizer.close() }
            cont.invokeOnCancellation { resources.cancel() }
            if (!cont.isActive) {
                resources.abortBeforeStart()
                return@suspendCancellableCoroutine
            }
            try {
                recognizer.process(InputImage.fromBitmap(taskBitmap, 0))
                    .addOnSuccessListener { result ->
                        val boxes = buildList {
                            for (block in result.textBlocks) {
                                block.boundingBox?.let { rect ->
                                    if (rect.width() > 0 && rect.height() > 0) {
                                        add(OcrTextBox(block.text, rect.left, rect.top, rect.right, rect.bottom, OcrTextGranularity.BLOCK))
                                    }
                                }
                                for (line in block.lines) {
                                    line.boundingBox?.let { rect ->
                                        if (rect.width() > 0 && rect.height() > 0) {
                                            add(OcrTextBox(line.text, rect.left, rect.top, rect.right, rect.bottom, OcrTextGranularity.LINE))
                                        }
                                    }
                                    for (element in line.elements) {
                                        element.boundingBox?.let { rect ->
                                            if (rect.width() > 0 && rect.height() > 0) {
                                                add(OcrTextBox(element.text, rect.left, rect.top, rect.right, rect.bottom, OcrTextGranularity.WORD))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        val structured = StructuredOcrPass(
                            engine = OcrEngine.ML_KIT,
                            pass = OcrPassKind.ORIGINAL,
                            text = result.text,
                            boxes = boxes,
                            sourceWidth = bitmap.width,
                            sourceHeight = bitmap.height
                        )
                        resources.finish()
                        cont.tryResume(structured)?.let(cont::completeResume)
                    }
                    .addOnFailureListener { error ->
                        resources.finish()
                        cont.tryResumeWithException(error)?.let(cont::completeResume)
                    }
            } catch (error: Throwable) {
                resources.finish()
                if (shouldRethrowFatalOcrError(error)) throw error
                cont.tryResumeWithException(error)?.let(cont::completeResume)
            }
        }

    private fun containsKnownRobotIdentity(line: String): Boolean =
        KNOWN_ROBOTS.any { robotName ->
            Regex("""(?<![\p{L}\p{N}])${Regex.escape(robotName)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
                .containsMatchIn(line)
        }

    private fun findKnownBuildingLevel(line: String): Pair<String, Int>? {
        val levelMarker = """(?:niv\.?|niveau|lv\.?|level|livello|seviye|ур\.?|уровень|等级|等級|レベル|레벨|stufe|nivel)"""
        for ((buildingId, aliases) in KNOWN_BUILDING_ALIASES) {
            for (alias in aliases.sortedByDescending { it.length }) {
                val label = Regex.escape(alias)
                val afterLabel = Regex(
                    """(?<![\p{L}\p{N}])$label(?![\p{L}\p{N}])\s*(?:$levelMarker\s*)?[:：#-]?\s*(\d{1,2})(?!\d)""",
                    RegexOption.IGNORE_CASE
                ).find(line)
                val beforeLabel = Regex(
                    """(?<![\p{L}\p{N}])$levelMarker\s*(\d{1,2})\s*$label(?![\p{L}\p{N}])""",
                    RegexOption.IGNORE_CASE
                ).find(line)
                val level = (afterLabel?.groupValues?.getOrNull(1)
                    ?: beforeLabel?.groupValues?.getOrNull(1))?.toIntOrNull()
                if (level != null) return buildingId to level
            }
        }
        return null
    }

    /** Routes structured OCR line boxes before falling back to text-only parsing. */
    fun parseStructuredOcrResult(result: StructuredOcrResult): LocalOcrExtraction {
        val lineBoxes = result.boxes.filter { it.granularity == OcrTextGranularity.LINE }
        val hasBagLabel = result.text.lineSequence().any { line ->
            Regex("""\b(?:bag|inventory|sac|inventaire|inventario|inventar|envanter|инвентарь)\b""", RegexOption.IGNORE_CASE)
                .containsMatchIn(line) || listOf("库存", "背包", "物品", "道具").any(line::contains)
        }
        // A stray inventory/menu word on a profile or event screen must not
        // relabel every resource in the capture as coming from the Bag.
        val screenRecognition = ScreenRecognitionEngine.analyze(result.text)
        val screenCategory = screenRecognition.category
        val hasExplicitProfileLabel = Regex(
            """(?:\bplayer\s+profile\b|\bprofile\b|\bprofil\b|профиль|档案)""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(result.text)
        // Resource labels can tie with the inventory heading, leaving the
        // classifier at ocr_local with both categories as alternatives.
        // Accept only that narrow tie when no explicit player-profile label
        // is present; a stray Inventory menu word on a profile stays UNKNOWN.
        val inventoryResourceTie = screenCategory == "ocr_local" &&
            "items" in screenRecognition.alternativeCategories &&
            "ressources" in screenRecognition.alternativeCategories &&
            !hasExplicitProfileLabel
        val hasBagContext = hasBagLabel &&
            (screenCategory in setOf("items", "ressources") || inventoryResourceTie)
        val origins = lineBoxes.map { box ->
            val isResource = Regex(
                """(?:food|nourriture|vivres|comida|cibo|nahrung|еда|yiyecek|粮食|食物|wood|bois|lumber|madera|legno|holz|дерево|odun|木材|steel|acier|iron|acero|acciaio|stahl|сталь|çelik|钢材|fuel|essence|gasoline|benzina|benzin|бензин|汽油|diamonds?|diamants?|gems?|gemmes?|diamanti|diamanten|алмазы|elmas|钻石|gold|cash|oro|золото|altın|黄金)""",
                RegexOption.IGNORE_CASE
            ).containsMatchIn(box.text)
            val origin = when {
                !isResource -> ResourceOrigin.UNKNOWN
                // The game's top resource strip remains the main display even
                // while the Bag overlay is open.
                result.sourceHeight > 0 && box.top >= 0 &&
                    box.bottom.toFloat() / result.sourceHeight.toFloat() <= 0.18f ->
                    ResourceOrigin.MAIN_DISPLAY
                hasBagContext -> ResourceOrigin.BAG
                else -> ResourceOrigin.UNKNOWN
            }
            box.text.trim() to origin
        }.groupBy({ it.first }, { it.second })
        return parseLocalOcrText(result.text, lineResourceOrigins = origins)
    }

    fun parseLocalOcrText(
        rawText: String,
        resourceOrigin: ResourceOrigin = ResourceOrigin.UNKNOWN,
        lineResourceOrigins: Map<String, List<ResourceOrigin>> = emptyMap()
    ): LocalOcrExtraction {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val originOccurrencesConsumed = mutableMapOf<String, Int>()
        val uncertain = mutableListOf<UncertainItem>()
        val resources = mutableListOf<ResourceRecord>()
        val heroes = mutableListOf<HeroRecord>()
        val robots = mutableListOf<RobotRecord>()
        val seenHeroKeys = mutableSetOf<String>()
        val seenRobotKeys = mutableSetOf<String>()
        val seenResKeys = mutableSetOf<Pair<String, ResourceOrigin>>()
        var power: PowerMetric? = null
        var wardenLevel: String? = null
        val buildingLevels = mutableListOf<BuildingLevelObservation>()
        val seenBuildingIds = mutableSetOf<String>()

        val powerRegex = Regex("""(?:puissance(?:\s+(?:totale|du\s+compte|du\s+joueur))?|power(?:\s+(?:total|player|account|of\s+account))?|potenza(?:\s+(?:totale|account|del\s+giocatore))?|macht(?:\s+(?:gesamt|des\s+konto(?:s)?|des\s+spielers))?|kampfkraft|(?:hesap\s+g[uü][çc](?:ü|u)?|toplam\s+g[uü][çc](?:ü|u)?|g[uü][çc](?:ü|u)?(?:\s+(?:toplam|hesap))?)|мощь(?:\s+(?:аккаунта|игрока|общая))?|comb\.?\s*power|cp|战斗力|戰鬥力|战力|戰力|账号战力|帳號戰力|戦闘力|戦力|전투력)\s*[:：\-]?\s*([0-9][0-9\s.,kmbKMB]+)""", RegexOption.IGNORE_CASE)
        val levelRegex = Regex("""(?:niv\.?|niveau|livello|seviye|lv\.?|level|等级|等級|レベル|레벨|ур\.?|уровень|stufe|nivel)\s*([0-9]+)""", RegexOption.IGNORE_CASE)
        val wardenRegex = Regex("""(?:warden\s*office|warden['’]s\s*office|director['’]s\s*office|bureau\s*du\s*directeur|qg|hq|офис\s+начальника|典狱长办公室)\s*(?:niv\.?|lv\.?|level|ур\.?)?\s*([0-9]+)""", RegexOption.IGNORE_CASE)
        val resourcePatterns = listOf(
            "Nourriture (Food)" to Regex("""(?:nourriture|food|vivres|comida|cibo|nahrung|еда|yiyecek|粮食|食物)\s*[:\-]?\s*([0-9]{1,3}(?:[., ][0-9]{3})+\s*[kmbKMB]?|[0-9]+(?:[.,][0-9]+)?\s*[kmbKMB]?)""", RegexOption.IGNORE_CASE),
            "Bois (Wood)" to Regex("""(?:bois|wood|lumber|madera|legno|holz|дерево|odun|木材)\s*[:\-]?\s*([0-9]{1,3}(?:[., ][0-9]{3})+\s*[kmbKMB]?|[0-9]+(?:[.,][0-9]+)?\s*[kmbKMB]?)""", RegexOption.IGNORE_CASE),
            "Acier (Steel)" to Regex("""(?:acier|steel|fer|iron|acero|acciaio|stahl|сталь|çelik|钢材|鋼材)\s*[:\-]?\s*([0-9]{1,3}(?:[., ][0-9]{3})+\s*[kmbKMB]?|[0-9]+(?:[.,][0-9]+)?\s*[kmbKMB]?)""", RegexOption.IGNORE_CASE),
            "Essence (Gasoline)" to Regex("""(?:essence|gasoline|fuel|p[ée]trole|gasolina|benzina|benzin|бензин|benzin|汽油)\s*[:\-]?\s*([0-9]{1,3}(?:[., ][0-9]{3})+\s*[kmbKMB]?|[0-9]+(?:[.,][0-9]+)?\s*[kmbKMB]?)""", RegexOption.IGNORE_CASE),
            "Diamants (Gems)" to Regex("""(?:diamants?|diamonds?|gemmes?|gems?|diamantes?|diamanti|diamanten|алмазы|elmas|钻石|鑽石)\s*[:\-]?\s*([0-9]{1,3}(?:[., ][0-9]{3})+\s*[kmbKMB]?|[0-9]+(?:[.,][0-9]+)?\s*[kmbKMB]?)""", RegexOption.IGNORE_CASE),
            "Cash / Or" to Regex("""(?:cash|gold|or|oro|золото|altın|黄金|黃金)\s*[:\-]?\s*([0-9]{1,3}(?:[., ][0-9]{3})+\s*[kmbKMB]?|[0-9]+(?:[.,][0-9]+)?\s*[kmbKMB]?)""", RegexOption.IGNORE_CASE)
        )

        for (line in lines) {
            val occurrenceOrigins = lineResourceOrigins[line]
            val occurrenceIndex = originOccurrencesConsumed[line] ?: 0
            val lineResourceOrigin = occurrenceOrigins?.getOrNull(occurrenceIndex) ?: resourceOrigin
            if (occurrenceOrigins != null) {
                originOccurrencesConsumed[line] = occurrenceIndex + 1
            }
            findKnownBuildingLevel(line)?.let { (buildingId, level) ->
                if (seenBuildingIds.add(buildingId)) {
                    buildingLevels += BuildingLevelObservation(
                        buildingId = buildingId,
                        level = level,
                        confirmed = false,
                        reason = "Libellé de bâtiment explicite détecté par OCR ; confirmation du joueur requise"
                    )
                }
            }
            val normalizedWardenLine = line.replace(
                Regex("""ур\.?\s*([0-9]+)\s*(офис\s+начальника)""", RegexOption.IGNORE_CASE),
                "\$2 ур. \$1"
            )
            wardenRegex.find(normalizedWardenLine)?.let { match ->
                if (wardenLevel == null) wardenLevel = "Niv. ${match.groupValues[1]}"
            }
            if (!containsKnownRobotIdentity(line)) {
                powerRegex.find(line)?.let { powerMatch ->
                    if (power == null) {
                        val valueText = powerMatch.groupValues[1].trim()
                        val numeric = parseCompactNumeric(valueText)
                        val isAmbiguous = valueText.contains("k", true) || valueText.contains("m", true) ||
                            valueText.contains("b", true) || numeric == null
                        power = PowerMetric(valueText, numeric.toNonNegativeWholeLongOrNull(), wardenLevel, isAmbiguous,
                            if (isAmbiguous) "Abréviation ou séparateur OCR à confirmer" else null)
                    }
                }
            }
            for ((resLabel, regex) in resourcePatterns) {
                val resourceKey = resLabel to lineResourceOrigin
                if (resourceKey in seenResKeys) continue
                val match = regex.find(line)
                if (match != null) {
                    val qtyText = match.groupValues[1].trim()
                    seenResKeys.add(resourceKey)
                    resources.add(ResourceRecord(resLabel, qtyText, parseCompactNumeric(qtyText),
                        qtyText.contains("k", true) || qtyText.contains("m", true) ||
                            qtyText.contains("b", true), "Valeur OCR locale abrégée", lineResourceOrigin))
                }
            }
            for (heroName in KNOWN_HEROES) {
                val heroPattern = Regex("""(?<![A-Za-zÀ-ÿ])${Regex.escape(heroName)}(?![A-Za-zÀ-ÿ])""", RegexOption.IGNORE_CASE)
                if (heroPattern.containsMatchIn(line) && !seenHeroKeys.contains(heroName.lowercase())) {
                    val lvl = levelRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()
                    seenHeroKeys.add(heroName.lowercase())
                    heroes.add(HeroRecord(
                        nom = heroName,
                        niveau = lvl,
                        niveauTexte = if (lvl != null) "Niv. $lvl" else "Niveau non lu",
                        incertain = lvl == null,
                        raisonIncertitude = if (lvl == null) "Héros repéré par OCR mais niveau non lu" else null,
                        niveauProvenance = if (lvl != null) FieldProvenance.OCR_UNVERIFIED else FieldProvenance.UNKNOWN
                    ))
                }
            }
            val robotMatches = KNOWN_ROBOTS.sortedByDescending { it.length }.mapNotNull { robotName ->
                val pattern = Regex("""(?<![\p{L}\p{N}])${Regex.escape(robotName)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
                if (pattern.containsMatchIn(line)) robotName to canonicalRobotIdentity(robotName) else null
            }.filter { it.second.isNotBlank() }
            val distinctRobotIdentitiesOnLine = robotMatches.map { it.second }.distinct()
            for ((robotName, identity) in robotMatches) {
                if (seenRobotKeys.add(identity)) {
                    val canAttributeLineStats = distinctRobotIdentitiesOnLine.size == 1
                    val robotLevel = if (canAttributeLineStats) levelRegex.find(line)?.groupValues?.get(1) else null
                    val robotPower = if (canAttributeLineStats) Regex(
                        """(?:robot\s+)?(?:combat\s+power|robot\s+power|puissance|power|战斗力|戰鬥力|战力|戰力|戦闘力|戦力|전투력|мощь|kampfkraft|potenza|güç)\s*[:\-]?\s*([0-9][0-9\s.,kmbKMB]*)""",
                        RegexOption.IGNORE_CASE
                    ).find(line)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() } else null
                    val robotRarity = if (canAttributeLineStats) Regex(
                        """(?:rarity|rarete|rareté|rar\.?|stars?|étoiles?|稀有度|レアリティ|희귀도|редкость|seltenheit|rarità|nadirlik)\s*[:\-]?\s*([0-9]{1,2}|common|rare|epic|legendary|commun|épique|légendaire|普通|稀有|史诗|史詩|传说|傳說|コモン|レア|エピック|レジェンド|일반|희귀|영웅|전설|обычный|редкий|эпический|легендарный)""",
                        RegexOption.IGNORE_CASE
                    ).find(line)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() } else null
                    robots.add(RobotRecord(
                        nom = if (identity == "phantom cat") "Phantom Cat" else robotName,
                        niveau = robotLevel,
                        puissance = robotPower,
                        rarete = robotRarity,
                        niveauProvenance = if (robotLevel != null) FieldProvenance.OCR_UNVERIFIED else FieldProvenance.UNKNOWN,
                        puissanceProvenance = if (!robotPower.isNullOrBlank()) FieldProvenance.OCR_UNVERIFIED else FieldProvenance.UNKNOWN,
                        rareteProvenance = if (!robotRarity.isNullOrBlank()) FieldProvenance.OCR_UNVERIFIED else FieldProvenance.UNKNOWN,
                        incertain = true,
                        raisonIncertitude = if (canAttributeLineStats)
                            "Données OCR partielles ; niveau, puissance, rareté et compétences doivent être vérifiés"
                        else "Plusieurs robots détectés sur la même ligne ; statistiques non attribuées sans géométrie"
                    ))
                }
            }
        }
        val hasEliminationCounter = lines.any { line ->
            Regex("""(?:eliminations?|eliminaciones|eliminazioni|eliminierungen|убийств\w*|擊殺|击杀|撃破数|처치)""", RegexOption.IGNORE_CASE)
                .containsMatchIn(line)
        }
        val detectedCategory = ScreenRecognitionEngine.analyze(rawText).category
        // Unlabelled large numbers are only a fallback on a recognized player
        // profile. Other screens (heroes, equipment, events) contain unrelated
        // power values that must never be copied into the player's account power.
        if (power == null && resources.isEmpty() && !hasEliminationCounter &&
            detectedCategory == "profil") {
            val topPowerLine = lines.take(6).firstOrNull { l ->
                !containsKnownRobotIdentity(l) &&
                    Regex("""\b\d{1,3}(?:[.,\s]\d{3}){2,}\b|\b\d+(?:[.,]\d+)?\s*[MB]\b""").containsMatchIn(l)
            }
            if (topPowerLine != null) {
                val valueText = Regex("""\d{1,3}(?:[.,\s]\d{3}){2,}|\d+(?:[.,]\d+)?\s*[MB]""")
                    .find(topPowerLine)?.value?.trim() ?: topPowerLine
                power = PowerMetric(valueText, parseCompactNumeric(valueText).toNonNegativeWholeLongOrNull(), wardenLevel,
                    true, "Nombre détecté en haut d'écran (probablement Puissance)")
            }
        }
        if (power != null && power?.niveauPrisonOuQG == null && wardenLevel != null) {
            power = power?.copy(niveauPrisonOuQG = wardenLevel)
        }
        if (lines.isEmpty()) uncertain.add(UncertainItem("Texte OCR", "Aucun texte reconnu",
            "Capture sombre, sans texte lisible ou en chargement"))
        val reviewedRobots = robots.map { robot ->
            robot.copy(incertain = true, raisonIncertitude = robot.raisonIncertitude
                ?: "Données OCR partielles ; champs et compétences à vérifier")
        }
        val ocrSnippet = if (lines.isNotEmpty()) lines.take(6).joinToString(" · ").take(240)
            else "Image capturée (aucun texte OCR lisible)"
        val buildingLevelResults = buildingLevels.toList()
        return LocalOcrExtraction(rawText, detectedCategory, ocrSnippet, power, resources, heroes, reviewedRobots, uncertain, buildingLevelResults)
    }

    internal fun parseCompactNumeric(text: String): Double? {
        val compact = text.trim().lowercase()
            .replace(" ", "").replace("\u00a0", "").replace("\u202f", "")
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
                if (number.lastIndexOf('.') > number.lastIndexOf(',')) number.replace(",", "")
                else number.replace(".", "").replace(',', '.')
            }
            number.count { it == ',' } > 1 || number.count { it == '.' } > 1 -> {
                if (!Regex("""[0-9]{1,3}(?:[,.][0-9]{3})+""").matches(number)) return null
                number.replace(",", "").replace(".", "")
            }
            number.contains(',') || number.contains('.') -> {
                val separator = if (number.contains(',')) ',' else '.'
                val fraction = number.substringAfter(separator)
                if (fraction.length == 3 && number.substringBefore(separator).length in 1..3)
                    number.replace(separator.toString(), "")
                else number.replace(',', '.')
            }
            else -> number
        }
        if (!normalized.matches(Regex("""[0-9]+(?:\.[0-9]+)?"""))) return null
        val parsed = normalized.toDoubleOrNull() ?: return null
        val scaled = parsed * multiplier
        return scaled.takeIf { it.isFinite() }
    }
}
