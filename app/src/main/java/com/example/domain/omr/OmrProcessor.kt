package com.example.domain.omr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.example.domain.model.OmrNormalizedBounds
import com.example.domain.model.OmrQuestionDetection
import com.example.domain.model.OmrScanResult
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Optical Mark Recognition (OMR) & EvalBee-style Answer Key engine.
 *
 * Features:
 * - Adaptive local-threshold connected-component 4-corner fiducial detection
 *   with 3-of-4 parallelogram fallback (resilient to partial finger/shadow occlusion).
 * - Exact 3x3 projective homography from normalized sheet space [0,1]^2 to photo pixels
 *   so angled, tilted, or keystone-distorted photos align sub-pixel accurately.
 * - Core-vs-paper-halo bubble scoring relative to row baseline to reject empty outlines
 *   while detecting light blue ink, black pen, or 2B pencil under uneven lighting.
 * - Ultra-fast live CameraX ImageAnalysis fiducial lock tracker.
 */
/** Bitta qatorning o'lchangan natijalari (qaror keyin, butun varaq bo'yicha qabul qilinadi). */
private data class RowReading(
    val questionIndex: Int,
    val vCenter: Float,
    val baseline: Float,
    val netScores: Map<String, Float>,
    val rawScores: Map<String, Float>,
    val normXs: Map<String, Float>,
    val normYs: Map<String, Float>,
    val radiusNorm: Float
)

/**
 * Varaqdagi barcha bubble qorong'iligi qiymatlaridan eng katta bo'shliqni topadi va
 * shu bo'shliq o'rtasini "belgilangan" chegarasi sifatida qaytaradi. Bo'shliq topilmasa, 0.125.
 */
internal fun adaptiveFillThreshold(values: List<Float>): Float {
    val fallback = 0.125f
    val v = values.filter { it in 0f..1f }.sorted()
    if (v.size < 8) return fallback
    var bestGap = 0f
    var bestMid = fallback
    for (k in 0 until v.size - 1) {
        val a = v[k]
        val b = v[k + 1]
        if (b < 0.05f || a > 0.6f) continue
        val gap = b - a
        if (gap > bestGap) {
            bestGap = gap
            bestMid = (a + b) / 2f
        }
    }
    if (bestGap < 0.04f) return fallback
    return bestMid.coerceIn(0.08f, 0.2f)
}

object OmrProcessor {

    private val ALL_OPTIONS = listOf("A", "B", "C", "D", "E")

    data class SheetPoint(val x: Float, val y: Float)

    data class LiveFiducialStatus(
        val lockedCorners: Int,
        val isReadyToCapture: Boolean,
        val tlX: Float,
        val tlY: Float,
        val trX: Float,
        val trY: Float,
        val blX: Float,
        val blY: Float,
        val brX: Float,
        val brY: Float
    )

    data class OmrBubbleRowGeometry(
        val questionIndex: Int,
        val centerXByOption: Map<String, Float>,
        val numberLabelX: Float,
        val centerY: Float,
        val radius: Float
    )

    data class OmrSheetLayout(
        val rows: List<OmrBubbleRowGeometry>,
        val optionLabels: List<String>,
        val twoColumns: Boolean,
        val rowsPerColumn: Int,
        val openSectionTopY: Float,
        val openSectionBottomY: Float
    )

    fun optionsForCount(optionCount: Int): List<String> =
        ALL_OPTIONS.take(optionCount.coerceIn(4, 5))

    /**
     * Computes exact bubble centers inside the fiducial-bounded sheet rectangle.
     * Both [DocumentImportExportEngine] (PDF generator Page 1) and [OmrProcessor] (scanner)
     * use this method so print & scan geometry match identically.
     */
    fun computeSheetLayout(
        boundsLeft: Float,
        boundsTop: Float,
        boundsWidth: Float,
        boundsHeight: Float,
        closedQuestionCount: Int,
        optionCount: Int = 4,
        hasOpenSection: Boolean = false
    ): OmrSheetLayout {
        val safeQuestions = closedQuestionCount.coerceIn(1, 60)
        val safeOptions = optionsForCount(optionCount)
        val twoColumns = safeQuestions > 20
        val rowsPerCol = if (twoColumns) (safeQuestions + 1) / 2 else safeQuestions

        val gridTop = boundsTop + boundsHeight * 0.21f
        val gridHeight = if (hasOpenSection) boundsHeight * 0.54f else boundsHeight * 0.73f
        val rowStep = gridHeight / max(rowsPerCol, 1)

        val rows = ArrayList<OmrBubbleRowGeometry>(safeQuestions)
        for (qIdx in 0 until safeQuestions) {
            val col = if (twoColumns && qIdx >= rowsPerCol) 1 else 0
            val row = if (twoColumns && qIdx >= rowsPerCol) qIdx - rowsPerCol else qIdx

            val colStartX = if (!twoColumns) {
                boundsLeft + boundsWidth * 0.22f
            } else if (col == 0) {
                boundsLeft + boundsWidth * 0.11f
            } else {
                boundsLeft + boundsWidth * 0.56f
            }
            val colSpanX = if (!twoColumns) boundsWidth * 0.58f else boundsWidth * 0.35f
            val cy = gridTop + (row + 0.5f) * rowStep
            val radius = minOf(
                rowStep * 0.34f,
                colSpanX / (safeOptions.size * 3.05f)
            ).coerceAtLeast(boundsWidth * 0.009f)

            val centers = LinkedHashMap<String, Float>(safeOptions.size)
            safeOptions.forEachIndexed { optIdx, label ->
                centers[label] = colStartX + (optIdx + 0.5f) * (colSpanX / safeOptions.size.toFloat())
            }
            val labelX = colStartX - radius * 2.2f
            rows += OmrBubbleRowGeometry(
                questionIndex = qIdx + 1,
                centerXByOption = centers,
                numberLabelX = labelX,
                centerY = cy,
                radius = radius
            )
        }

        return OmrSheetLayout(
            rows = rows,
            optionLabels = safeOptions,
            twoColumns = twoColumns,
            rowsPerColumn = rowsPerCol,
            openSectionTopY = boundsTop + boundsHeight * 0.77f,
            openSectionBottomY = boundsTop + boundsHeight * 0.96f
        )
    }

    /**
     * Fast live fiducial check on a CameraX Y-plane buffer for real-time alignment feedback.
     */
    fun detectLiveFiducials(
        yPlane: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
        pixelStride: Int,
        rotationDegrees: Int
    ): LiveFiducialStatus {
        if (width <= 16 || height <= 16) {
            return LiveFiducialStatus(0, false, 0.06f, 0.06f, 0.94f, 0.06f, 0.06f, 0.94f, 0.94f, 0.94f)
        }
        val rotated90or270 = rotationDegrees == 90 || rotationDegrees == 270
        val rotW = if (rotated90or270) height else width
        val rotH = if (rotated90or270) width else height

        val targetW = 240
        val targetH = ((rotH.toFloat() / rotW.coerceAtLeast(1)) * targetW).toInt().coerceIn(160, 420)
        val gray = FloatArray(targetW * targetH)
        val buf = yPlane.duplicate()
        val limit = buf.limit()

        for (ty in 0 until targetH) {
            val ry = (ty * rotH) / targetH
            for (tx in 0 until targetW) {
                val rx = (tx * rotW) / targetW
                val (sx, sy) = when (rotationDegrees) {
                    90 -> ry to (height - 1 - rx)
                    180 -> (width - 1 - rx) to (height - 1 - ry)
                    270 -> (width - 1 - ry) to rx
                    else -> rx to ry
                }
                val idx = sy.coerceIn(0, height - 1) * rowStride + sx.coerceIn(0, width - 1) * pixelStride
                val luma = if (idx in 0 until limit) (buf.get(idx).toInt() and 0xFF).toFloat() else 255f
                gray[ty * targetW + tx] = luma
            }
        }

        val quad = detectCornerQuad(gray, targetW, targetH)
        val spanW = abs(quad.tr.x - quad.tl.x) / targetW.toFloat()
        val spanH = abs(quad.bl.y - quad.tl.y) / targetH.toFloat()
        val ready = quad.lockedCorners == 4 && spanW >= 0.42f && spanH >= 0.42f

        return LiveFiducialStatus(
            lockedCorners = quad.lockedCorners,
            isReadyToCapture = ready,
            tlX = (quad.tl.x / targetW).coerceIn(0f, 1f),
            tlY = (quad.tl.y / targetH).coerceIn(0f, 1f),
            trX = (quad.tr.x / targetW).coerceIn(0f, 1f),
            trY = (quad.tr.y / targetH).coerceIn(0f, 1f),
            blX = (quad.bl.x / targetW).coerceIn(0f, 1f),
            blY = (quad.bl.y / targetH).coerceIn(0f, 1f),
            brX = (quad.br.x / targetW).coerceIn(0f, 1f),
            brY = (quad.br.y / targetH).coerceIn(0f, 1f)
        )
    }

    fun processBitmap(
        bitmap: Bitmap,
        questionCount: Int,
        optionCount: Int = 4,
        hasOpenSection: Boolean = false,
        manualCorners: FloatArray? = null
    ): OmrScanResult {
        val safeQuestions = questionCount.coerceIn(1, 60)
        val safeOptCount = optionCount.coerceIn(4, 5)
        val scaledWidth = 760
        val scaledHeight = ((bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1)) * scaledWidth)
            .toInt().coerceIn(520, 1520)
        val working = Bitmap.createScaledBitmap(bitmap, scaledWidth, scaledHeight, true)

        val pixels = IntArray(scaledWidth * scaledHeight)
        working.getPixels(pixels, 0, scaledWidth, 0, 0, scaledWidth, scaledHeight)

        val gray = FloatArray(pixels.size) { idx ->
            val c = pixels[idx]
            0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)
        }

        return processLuminance(
            gray = gray,
            scaledWidth = scaledWidth,
            scaledHeight = scaledHeight,
            questionCount = safeQuestions,
            optionCount = safeOptCount,
            hasOpenSection = hasOpenSection,
            manualCorners = manualCorners
        )
    }

    /**
     * Foydalanuvchi qo'lda belgilagan 4 burchak (normallangan, tartib: TL, TR, BL, BR; jami 8 qiymat).
     * Yaroqsiz bo'lsa null qaytaradi, shunda avtomatik aniqlash ishlaydi.
     */
    private fun manualQuad(corners: FloatArray, w: Int, h: Int): DetectedQuad? {
        if (corners.size != 8) return null
        if (corners.any { it.isNaN() || it < -0.05f || it > 1.05f }) return null
        val tl = SheetPoint(corners[0] * w, corners[1] * h)
        val tr = SheetPoint(corners[2] * w, corners[3] * h)
        val bl = SheetPoint(corners[4] * w, corners[5] * h)
        val br = SheetPoint(corners[6] * w, corners[7] * h)
        // Tekis va o'z-o'zini kesmaydigan to'rtburchak bo'lishi kerak (oddiy tekshiruv)
        val area = 0.5f * ((tl.x * tr.y - tr.x * tl.y) + (tr.x * br.y - br.x * tr.y) +
            (br.x * bl.y - bl.x * br.y) + (bl.x * tl.y - tl.x * bl.y))
        if (abs(area) < w * h * 0.05f) return null
        return DetectedQuad(tl, tr, bl, br, lockedCorners = 4, allFourValid = true)
    }

    internal fun processLuminance(
        gray: FloatArray,
        scaledWidth: Int,
        scaledHeight: Int,
        questionCount: Int,
        optionCount: Int = 4,
        hasOpenSection: Boolean = false,
        manualCorners: FloatArray? = null
    ): OmrScanResult {
        val safeQuestions = questionCount.coerceIn(1, 60)
        val safeOptCount = optionCount.coerceIn(4, 5)
        val qualityWarnings = imageQualityWarnings(gray, scaledWidth, scaledHeight)
        val quad = manualCorners?.let { manualQuad(it, scaledWidth, scaledHeight) }
            ?: detectCornerQuad(gray, scaledWidth, scaledHeight)
        // Blankaning 4 burchagi aniq topilmasa, javoblarni TAXMIN QILMAYMIZ:
        // hamma savol "noaniq" deb belgilanadi va foydalanuvchiga sabab ko'rsatiladi.
        if (!quad.allFourValid) {
            val unknown = (1..safeQuestions).map { idx ->
                OmrQuestionDetection(
                    questionIndex = idx,
                    detectedOption = null,
                    optionConfidences = emptyMap(),
                    uncertain = true,
                    reasonUz = "Blanka to'liq topilmadi"
                )
            }
            return OmrScanResult(
                detections = unknown,
                uncertainCount = safeQuestions,
                previewSummaryUz = (listOf("Blanka to'liq topilmadi. Rasmni to'g'ri, tekis va 4 burchagi ko'rinadigan qilib, yorug' joyda qayta oling.") + qualityWarnings).joinToString(" "),
                optionCount = safeOptCount,
                imageWidth = scaledWidth,
                imageHeight = scaledHeight,
                qualityWarningsUz = qualityWarnings
            )
        }
        val homography = SheetHomography.fromQuad(quad.tl, quad.tr, quad.bl, quad.br)

        // Compute normalized bubble grid in canonical [0..1] x [0..1] sheet space
        val normLayout = computeSheetLayout(
            boundsLeft = 0f,
            boundsTop = 0f,
            boundsWidth = 1f,
            boundsHeight = 1f,
            closedQuestionCount = safeQuestions,
            optionCount = safeOptCount,
            hasOpenSection = hasOpenSection
        )

        val rowStepNorm = if (normLayout.rows.size >= 2) {
            val secondSameCol = normLayout.rows.getOrNull(1)
            if (secondSameCol != null && secondSameCol.centerY > normLayout.rows[0].centerY) {
                secondSameCol.centerY - normLayout.rows[0].centerY
            } else {
                0.73f / normLayout.rowsPerColumn.coerceAtLeast(1)
            }
        } else {
            0.05f
        }

        val detections = ArrayList<OmrQuestionDetection>(normLayout.rows.size)
        val rowPending = ArrayList<RowReading>(normLayout.rows.size)

        for (rowGeom in normLayout.rows) {
            val vCenter = rowGeom.centerY
            val rNorm = rowGeom.radius
            val maxU = rowGeom.centerXByOption.values.maxOrNull() ?: 0.5f

            // Sample clean paper luminance right next to this row and slightly above/below it
            val pRightPaper = homography.project((maxU + rNorm * 2.5f).coerceIn(0.05f, 0.96f), vCenter)
            val pGapPaper = homography.project(
                ((rowGeom.centerXByOption.values.minOrNull() ?: 0.3f) + maxU) * 0.5f,
                (vCenter - rowStepNorm * 0.48f).coerceIn(0.08f, 0.95f)
            )
            val pOuterMargin = homography.project(0.045f, vCenter)

            val pFirst = homography.project(rowGeom.centerXByOption.values.first(), vCenter)
            val pEdgeRight = homography.project(rowGeom.centerXByOption.values.first() + rNorm, vCenter)
            val pEdgeDown = homography.project(rowGeom.centerXByOption.values.first(), vCenter + rNorm)
            val rPxFloat = 0.5f * (
                hypot(pEdgeRight.x - pFirst.x, pEdgeRight.y - pFirst.y) +
                    hypot(pEdgeDown.x - pFirst.x, pEdgeDown.y - pFirst.y)
                )
            val rPx = rPxFloat.coerceIn(4f, scaledWidth * 0.05f)
            val samplePaperR = max(3, (rPx * 0.7f).toInt())

            val bgSamples = floatArrayOf(
                sampleMean(gray, scaledWidth, scaledHeight, pRightPaper.x, pRightPaper.y, samplePaperR),
                sampleMean(gray, scaledWidth, scaledHeight, pGapPaper.x, pGapPaper.y, samplePaperR),
                sampleMean(gray, scaledWidth, scaledHeight, pOuterMargin.x, pOuterMargin.y, samplePaperR)
            ).sortedArray()
            // Take upper-middle paper brightness to ignore tiny text smudges
            val bgLuma = max(bgSamples[1], bgSamples[2]).coerceAtLeast(70f)

            val rawScores = LinkedHashMap<String, Float>(normLayout.optionLabels.size)
            val normXs = LinkedHashMap<String, Float>(normLayout.optionLabels.size)
            val normYs = LinkedHashMap<String, Float>(normLayout.optionLabels.size)

            val rCore = max(2.2f, rPx * 0.58f)

            val measuredRadii = mutableListOf<Float>()
            normLayout.optionLabels.forEach { label ->
                val u = rowGeom.centerXByOption[label] ?: 0.5f
                val projected = homography.project(u, vCenter)
                // Markazni aniq bosilgan (qora) joyga tuzatamiz: doira ham shu joyda chiziladi
                val refined = refineBubbleCenter(
                    gray = gray,
                    w = scaledWidth,
                    h = scaledHeight,
                    cx = projected.x,
                    cy = projected.y,
                    radius = rPx * 0.9f,
                    bgLuma = bgLuma
                )
                if (refined.third > 0f) measuredRadii += refined.third
                val score = sampleBubbleCoreFill(
                    gray = gray,
                    w = scaledWidth,
                    h = scaledHeight,
                    cx = refined.first,
                    cy = refined.second,
                    coreRadius = rCore,
                    bgLuma = bgLuma
                )
                rawScores[label] = score
                normXs[label] = (refined.first / scaledWidth.toFloat()).coerceIn(0f, 1f)
                normYs[label] = (refined.second / scaledHeight.toFloat()).coerceIn(0f, 1f)
            }

            // Subtract row empty-bubble baseline (average of the 2 lightest bubbles in this row)
            val ascending = rawScores.values.sorted()
            val baseline = ((ascending.getOrElse(0) { 0f } + ascending.getOrElse(1) { ascending.getOrElse(0) { 0f } }) * 0.5f)

            val netScores = LinkedHashMap<String, Float>(rawScores.size)
            rawScores.forEach { (k, raw) ->
                netScores[k] = (raw - baseline).coerceIn(0f, 1f)
            }

            rowPending += RowReading(
                questionIndex = rowGeom.questionIndex,
                vCenter = vCenter,
                baseline = baseline,
                netScores = LinkedHashMap(netScores),
                rawScores = LinkedHashMap(rawScores),
                normXs = LinkedHashMap(normXs),
                normYs = LinkedHashMap(normYs),
                radiusNorm = (measuredRadii.sorted().let { if (it.isEmpty()) rPx * 0.85f else it[it.size / 2] } / scaledWidth.toFloat())
                    .coerceIn(0.006f, 0.05f)
            )
        }

        // Chegara shu varaq bo'yicha: barcha bubble'lardagi bo'shliqdan aniqlanadi (qalam/yorug'lik o'zgarsa ham ishlaydi)
        val fillThreshold = adaptiveFillThreshold(rowPending.flatMap { it.netScores.values })
        rowPending.forEach { p ->
            val sorted = p.netScores.entries.sortedByDescending { it.value }
            val top1 = sorted[0]
            val top2 = sorted.getOrNull(1)
            val top1Raw = p.rawScores[top1.key] ?: 0f

            val fillRawMinimum = 0.165f
            val ambiguityMargin = 0.08f
            val doubleMarkMinNet = 0.135f

            val (detected, uncertain, reason) = when {
                top1.value < fillThreshold || top1Raw < fillRawMinimum -> Triple(
                    null,
                    true,
                    "Belgi aniqlanmadi (bo'sh yoki xira)"
                )
                top2 != null && top2.value >= doubleMarkMinNet && (top1.value - top2.value) < ambiguityMargin -> Triple(
                    null,
                    true,
                    "Ikki variant belgilangan (${top1.key}/${top2.key}) — o'zingiz tanlang"
                )
                else -> Triple(
                    top1.key,
                    false,
                    "Aniq belgilangan (${((p.baseline + top1.value).coerceAtMost(1f) * 100).toInt()}%)"
                )
            }

            val midY = p.normYs.values.average().toFloat().takeIf { !it.isNaN() }
                ?: (homography.project(0.5f, p.vCenter).y / scaledHeight.toFloat()).coerceIn(0f, 1f)

            detections += OmrQuestionDetection(
                questionIndex = p.questionIndex,
                detectedOption = detected,
                optionConfidences = p.netScores,
                uncertain = uncertain,
                reasonUz = reason,
                rowNormalizedY = midY.coerceIn(0f, 1f),
                optionNormalizedXs = p.normXs,
                optionNormalizedYs = p.normYs,
                radiusNormalized = p.radiusNorm
            )
        }

        val uncertainCount = detections.count { it.uncertain }
        val lockBadge = if (quad.lockedCorners >= 3) {
            "${quad.lockedCorners}/4 burchak aniqlandi"
        } else {
            "Burchak belgilarini tekshiring (${quad.lockedCorners}/4)"
        }
        val baseSummary = if (uncertainCount == 0) {
            "Barcha $safeQuestions ta yopiq savol aniq o'qildi (${normLayout.optionLabels.joinToString("/")}) • $lockBadge."
        } else {
            "$safeQuestions ta savoldan $uncertainCount tasi noaniq: javobni o'zingiz tanlang yoki bo'sh qoldiring • $lockBadge."
        }
        val summary = (listOf(baseSummary) + qualityWarnings).joinToString(" ")

        val minX = min(quad.tl.x, quad.bl.x) / scaledWidth.toFloat()
        val maxX = max(quad.tr.x, quad.br.x) / scaledWidth.toFloat()
        val minY = min(quad.tl.y, quad.tr.y) / scaledHeight.toFloat()
        val maxY = max(quad.bl.y, quad.br.y) / scaledHeight.toFloat()

        return OmrScanResult(
            detections = detections,
            uncertainCount = uncertainCount,
            previewSummaryUz = summary,
            optionCount = safeOptCount,
            sheetBounds = OmrNormalizedBounds(
                left = minX.coerceIn(0f, 1f),
                top = minY.coerceIn(0f, 1f),
                width = (maxX - minX).coerceIn(0.1f, 1f),
                height = (maxY - minY).coerceIn(0.1f, 1f),
                tlX = (quad.tl.x / scaledWidth.toFloat()).coerceIn(0f, 1f),
                tlY = (quad.tl.y / scaledHeight.toFloat()).coerceIn(0f, 1f),
                trX = (quad.tr.x / scaledWidth.toFloat()).coerceIn(0f, 1f),
                trY = (quad.tr.y / scaledHeight.toFloat()).coerceIn(0f, 1f),
                blX = (quad.bl.x / scaledWidth.toFloat()).coerceIn(0f, 1f),
                blY = (quad.bl.y / scaledHeight.toFloat()).coerceIn(0f, 1f),
                brX = (quad.br.x / scaledWidth.toFloat()).coerceIn(0f, 1f),
                brY = (quad.br.y / scaledHeight.toFloat()).coerceIn(0f, 1f),
                lockedCorners = quad.lockedCorners,
                perspectiveDetected = quad.allFourValid
            ),
            imageWidth = scaledWidth,
            imageHeight = scaledHeight,
            qualityWarningsUz = qualityWarnings
        )
    }

    /**
     * Rasm sifatini oldindan tekshiradi: juda qorong'i, juda yorug' yoki xira bo'lsa ogohlantiradi.
     * Javoblarga ta'sir qilmaydi, faqat foydalanuvchini qayta suratga olishga undaydi.
     */
    internal fun imageQualityWarnings(gray: FloatArray, w: Int, h: Int): List<String> {
        if (w < 3 || h < 3 || gray.size < w * h) return emptyList()
        var sum = 0.0
        var grad = 0.0
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val v = gray[row + x]
                sum += v
                if (x + 1 < w) grad += kotlin.math.abs(gray[row + x + 1] - v)
                if (y + 1 < h) grad += kotlin.math.abs(gray[row + w + x] - v)
            }
        }
        val n = (w * h).toDouble()
        val mean = (sum / n).toFloat()
        val sharpness = (grad / (2.0 * n)).toFloat()
        val warnings = ArrayList<String>(2)
        if (mean < 60f) warnings += "⚠️ Rasm juda qorong'i — yorug'roq joyda qayta oling."
        if (mean > 235f) warnings += "⚠️ Rasm juda yorug' (yorqinlik/soya) — soyasiz oling."
        if (sharpness < 1.2f) warnings += "⚠️ Rasm xira — fokusni sozlab qayta oling."
        return warnings
    }

    /**
     * Parses pasted EvalBee-style answer keys such as:
     * "ABCDA..." or "1-A, 2-B, 3-C" or "1. A\n2. B"
     */
    fun parseAnswerKeyString(
        raw: String,
        expectedCount: Int,
        optionCount: Int = 4
    ): List<String> {
        val allowed = optionsForCount(optionCount).toSet()
        val cleaned = raw.trim().uppercase()
        if (cleaned.isEmpty()) return List(expectedCount.coerceAtLeast(1)) { "A" }

        val numberedMatches = Regex("(\\d+)\\s*[-.:)]\\s*([A-E])").findAll(cleaned).toList()
        if (numberedMatches.isNotEmpty()) {
            val map = mutableMapOf<Int, String>()
            numberedMatches.forEach { m ->
                val qNum = m.groupValues[1].toIntOrNull()
                val letter = m.groupValues[2]
                if (qNum != null && letter in allowed) {
                    map[qNum] = letter
                }
            }
            val size = maxOf(expectedCount, map.keys.maxOrNull() ?: expectedCount).coerceIn(1, 60)
            return (1..size).map { idx -> map[idx] ?: "A" }
        }

        val letters = cleaned.mapNotNull { ch ->
            val s = ch.toString()
            if (s in allowed) s else null
        }
        val size = expectedCount.coerceIn(1, 60)
        return (0 until size).map { idx -> letters.getOrNull(idx) ?: "A" }
    }

    /**
     * Generates a realistic filled A4-proportioned OMR bitmap for instant in-app EvalBee scanner demo/testing.
     */
    fun generateSampleFilledBitmap(
        questionCount: Int,
        optionCount: Int = 4,
        selectedAnswers: List<String>,
        hasOpenSection: Boolean = false
    ): Bitmap {
        val w = 720
        val h = 1018
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
        }
        val fillBubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            style = Paint.Style.FILL
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 14f
        }
        val bubbleLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 11f
            textAlign = Paint.Align.CENTER
        }

        val margin = 34f
        val marker = 24f
        canvas.drawRect(margin, margin, margin + marker, margin + marker, blackPaint)
        canvas.drawRect(w - margin - marker, margin, w - margin, margin + marker, blackPaint)
        canvas.drawRect(margin, h - margin - marker, margin + marker, h - margin, blackPaint)
        canvas.drawRect(w - margin - marker, h - margin - marker, w - margin, h - margin, blackPaint)

        val boundsLeft = margin + marker / 2f
        val boundsTop = margin + marker / 2f
        val boundsWidth = (w - margin - marker / 2f) - boundsLeft
        val boundsHeight = (h - margin - marker / 2f) - boundsTop

        canvas.drawText("EVALBEE NAMUNA OMR VARAQA", boundsLeft + 34f, boundsTop + 28f, textPaint)
        canvas.drawText("Yopiq savollar: $questionCount ta (${optionsForCount(optionCount).joinToString("/")})", boundsLeft + 34f, boundsTop + 54f, labelPaint)

        val layout = computeSheetLayout(
            boundsLeft = boundsLeft,
            boundsTop = boundsTop,
            boundsWidth = boundsWidth,
            boundsHeight = boundsHeight,
            closedQuestionCount = questionCount,
            optionCount = optionCount,
            hasOpenSection = hasOpenSection
        )

        layout.rows.forEachIndexed { idx, row ->
            canvas.drawText("${row.questionIndex}.", row.numberLabelX - 18f, row.centerY + 4f, labelPaint)
            val chosen = selectedAnswers.getOrNull(idx)?.trim()?.uppercase().orEmpty()
            layout.optionLabels.forEach { opt ->
                val cx = row.centerXByOption[opt] ?: return@forEach
                if (chosen == opt) {
                    canvas.drawCircle(cx, row.centerY, row.radius * 0.92f, fillBubblePaint)
                } else {
                    canvas.drawCircle(cx, row.centerY, row.radius, strokePaint)
                    canvas.drawText(opt, cx, row.centerY + 4f, bubbleLabelPaint)
                }
            }
        }

        return bmp
    }

    private data class DetectedQuad(
        val tl: SheetPoint,
        val tr: SheetPoint,
        val bl: SheetPoint,
        val br: SheetPoint,
        val lockedCorners: Int,
        val allFourValid: Boolean
    )

    internal class SheetHomography private constructor(
        private val a: Float,
        private val b: Float,
        private val c: Float,
        private val d: Float,
        private val e: Float,
        private val f: Float,
        private val g: Float,
        private val h: Float
    ) {
        fun project(u: Float, v: Float): SheetPoint {
            val denom = g * u + h * v + 1f
            if (abs(denom) < 1e-5f) return SheetPoint(c, f)
            return SheetPoint(
                x = (a * u + b * v + c) / denom,
                y = (d * u + e * v + f) / denom
            )
        }

        fun map(u: Float, v: Float): SheetPoint = project(u, v)

        companion object {
            /**
             * Exact 3x3 projective homography from unit square
             * (0,0)=TL, (1,0)=TR, (0,1)=BL, (1,1)=BR to detected sheet corners.
             */
            fun fromQuad(tl: SheetPoint, tr: SheetPoint, bl: SheetPoint, br: SheetPoint): SheetHomography {
                val x0 = tl.x; val y0 = tl.y
                val x1 = tr.x; val y1 = tr.y
                val x2 = br.x; val y2 = br.y
                val x3 = bl.x; val y3 = bl.y

                val dx1 = x1 - x2
                val dx2 = x3 - x2
                val dx3 = x0 - x1 + x2 - x3
                val dy1 = y1 - y2
                val dy2 = y3 - y2
                val dy3 = y0 - y1 + y2 - y3

                val det = dx1 * dy2 - dx2 * dy1
                if (abs(det) < 1e-4f) {
                    return SheetHomography(
                        a = x1 - x0, b = x3 - x0, c = x0,
                        d = y1 - y0, e = y3 - y0, f = y0,
                        g = 0f, h = 0f
                    )
                }
                val g = (dx3 * dy2 - dx2 * dy3) / det
                val h = (dx1 * dy3 - dx3 * dy1) / det
                return SheetHomography(
                    a = x1 - x0 + g * x1,
                    b = x3 - x0 + h * x3,
                    c = x0,
                    d = y1 - y0 + g * y1,
                    e = y3 - y0 + h * y3,
                    f = y0,
                    g = g,
                    h = h
                )
            }
        }
    }

    private fun detectCornerQuad(gray: FloatArray, w: Int, h: Int): DetectedQuad {
        val roiW = (w * 0.34f).toInt().coerceAtLeast(24)
        val roiH = (h * 0.28f).toInt().coerceAtLeast(24)

        val tl = findFiducialInRoi(gray, w, h, 0, 0, roiW, roiH, preferLeft = true, preferTop = true)
        val tr = findFiducialInRoi(gray, w, h, w - roiW, 0, w, roiH, preferLeft = false, preferTop = true)
        val bl = findFiducialInRoi(gray, w, h, 0, h - roiH, roiW, h, preferLeft = true, preferTop = false)
        val br = findFiducialInRoi(gray, w, h, w - roiW, h - roiH, w, h, preferLeft = false, preferTop = false)

        val foundList = listOfNotNull(tl, tr, bl, br)
        val rawFoundCount = foundList.size

        // 3-of-4 parallelogram geometric recovery if 1 corner was obscured by finger/glare
        var fTl = tl
        var fTr = tr
        var fBl = bl
        var fBr = br

        if (rawFoundCount == 3) {
            if (fTl == null && fTr != null && fBl != null && fBr != null) {
                fTl = SheetPoint(fTr.x + fBl.x - fBr.x, fTr.y + fBl.y - fBr.y)
            } else if (fTr == null && fTl != null && fBl != null && fBr != null) {
                fTr = SheetPoint(fTl.x + fBr.x - fBl.x, fTl.y + fBr.y - fBl.y)
            } else if (fBl == null && fTl != null && fTr != null && fBr != null) {
                fBl = SheetPoint(fTl.x + fBr.x - fTr.x, fTl.y + fBr.y - fTr.y)
            } else if (fBr == null && fTl != null && fTr != null && fBl != null) {
                fBr = SheetPoint(fTr.x + fBl.x - fTl.x, fTr.y + fBl.y - fTl.y)
            }
        }

        val defTl = SheetPoint(w * 0.062f, h * 0.044f)
        val defTr = SheetPoint(w * 0.938f, h * 0.044f)
        val defBl = SheetPoint(w * 0.062f, h * 0.956f)
        val defBr = SheetPoint(w * 0.938f, h * 0.956f)

        val finalTl = fTl ?: defTl
        val finalTr = fTr ?: defTr
        val finalBl = fBl ?: defBl
        val finalBr = fBr ?: defBr

        val geometryValid = finalTr.x - finalTl.x > w * 0.38f &&
            finalBr.x - finalBl.x > w * 0.38f &&
            finalBl.y - finalTl.y > h * 0.38f &&
            finalBr.y - finalTr.y > h * 0.38f

        return if (geometryValid && rawFoundCount == 4) {
            DetectedQuad(
                tl = finalTl,
                tr = finalTr,
                bl = finalBl,
                br = finalBr,
                lockedCorners = rawFoundCount,
                allFourValid = true
            )
        } else {
            DetectedQuad(
                tl = defTl,
                tr = defTr,
                bl = defBl,
                br = defBr,
                lockedCorners = rawFoundCount,
                allFourValid = false
            )
        }
    }

    /**
     * Connected-component square fiducial finder inside one corner quadrant.
     * Adapts automatically to shadows/flash using local histogram percentiles and
     * verifies a surrounding white quiet zone so dark table edges are ignored.
     */
    private fun findFiducialInRoi(
        gray: FloatArray,
        w: Int,
        h: Int,
        x0Raw: Int,
        y0Raw: Int,
        x1Raw: Int,
        y1Raw: Int,
        preferLeft: Boolean,
        preferTop: Boolean
    ): SheetPoint? {
        val x0 = x0Raw.coerceIn(0, w - 1)
        val y0 = y0Raw.coerceIn(0, h - 1)
        val x1 = x1Raw.coerceIn(x0 + 1, w)
        val y1 = y1Raw.coerceIn(y0 + 1, h)

        val stride = max(1, w / 380)
        val gw = ((x1 - x0) + stride - 1) / stride
        val gh = ((y1 - y0) + stride - 1) / stride
        if (gw < 6 || gh < 6) return null

        val hist = IntArray(256)
        var totalSamples = 0
        for (gy in 0 until gh) {
            val py = (y0 + gy * stride).coerceAtMost(h - 1)
            val rowOffset = py * w
            for (gx in 0 until gw) {
                val px = (x0 + gx * stride).coerceAtMost(w - 1)
                val v = gray[rowOffset + px].toInt().coerceIn(0, 255)
                hist[v]++
                totalSamples++
            }
        }
        if (totalSamples < 16) return null

        val pDark = histogramPercentile(hist, totalSamples, 0.002f)
        val pPaper = histogramPercentile(hist, totalSamples, 0.85f)
        val contrast = pPaper - pDark
        if (contrast < 28f) return null

        val darkThreshold = (pDark + contrast * 0.34f).coerceIn(25f, 165f)

        val darkMask = BooleanArray(gw * gh)
        for (gy in 0 until gh) {
            val py = (y0 + gy * stride).coerceAtMost(h - 1)
            val rowOffset = py * w
            for (gx in 0 until gw) {
                val px = (x0 + gx * stride).coerceAtMost(w - 1)
                darkMask[gy * gw + gx] = gray[rowOffset + px] <= darkThreshold
            }
        }

        val visited = BooleanArray(gw * gh)
        val queue = IntArray(gw * gh)
        var bestScore = -1f
        var bestCenter: SheetPoint? = null

        val minBoxPx = (w * 0.011f).coerceAtLeast(4f)
        val maxBoxPx = (w * 0.14f).coerceAtLeast(minBoxPx + 4f)

        for (startY in 0 until gh) {
            for (startX in 0 until gw) {
                val startIdx = startY * gw + startX
                if (!darkMask[startIdx] || visited[startIdx]) continue

                var head = 0
                var tail = 0
                queue[tail++] = startIdx
                visited[startIdx] = true

                var count = 0
                var sumX = 0L
                var sumY = 0L
                var minGx = startX
                var maxGx = startX
                var minGy = startY
                var maxGy = startY
                var lumaSum = 0f

                while (head < tail) {
                    val cur = queue[head++]
                    val cx = cur % gw
                    val cy = cur / gw
                    val px = (x0 + cx * stride).coerceAtMost(w - 1)
                    val py = (y0 + cy * stride).coerceAtMost(h - 1)

                    count++
                    sumX += px
                    sumY += py
                    lumaSum += gray[py * w + px]
                    if (cx < minGx) minGx = cx
                    if (cx > maxGx) maxGx = cx
                    if (cy < minGy) minGy = cy
                    if (cy > maxGy) maxGy = cy

                    // 4-neighbor expansion
                    if (cx > 0) {
                        val ni = cur - 1
                        if (darkMask[ni] && !visited[ni]) { visited[ni] = true; queue[tail++] = ni }
                    }
                    if (cx + 1 < gw) {
                        val ni = cur + 1
                        if (darkMask[ni] && !visited[ni]) { visited[ni] = true; queue[tail++] = ni }
                    }
                    if (cy > 0) {
                        val ni = cur - gw
                        if (darkMask[ni] && !visited[ni]) { visited[ni] = true; queue[tail++] = ni }
                    }
                    if (cy + 1 < gh) {
                        val ni = cur + gw
                        if (darkMask[ni] && !visited[ni]) { visited[ni] = true; queue[tail++] = ni }
                    }
                }

                if (count < 4) continue
                val boxW = ((maxGx - minGx + 1) * stride).toFloat()
                val boxH = ((maxGy - minGy + 1) * stride).toFloat()
                if (boxW < minBoxPx || boxH < minBoxPx || boxW > maxBoxPx || boxH > maxBoxPx) continue

                val aspect = boxW / boxH
                if (aspect < 0.50f || aspect > 2.0f) continue

                val areaPx = (count * stride * stride).toFloat()
                val fillDensity = (areaPx / (boxW * boxH)).coerceIn(0f, 1f)
                if (fillDensity < 0.44f) continue

                val centerX = sumX.toFloat() / count
                val centerY = sumY.toFloat() / count

                // Check quiet white halo around this square so desk borders/letters aren't mistaken
                val haloOffset = max(boxW, boxH) * 0.85f
                val haloDirs = arrayOf(
                    SheetPoint(centerX + haloOffset, centerY),
                    SheetPoint(centerX - haloOffset, centerY),
                    SheetPoint(centerX, centerY + haloOffset),
                    SheetPoint(centerX, centerY - haloOffset)
                )
                var whiteDirs = 0
                var haloBrightnessSum = 0f
                for (hp in haloDirs) {
                    val hx = hp.x.toInt().coerceIn(0, w - 1)
                    val hy = hp.y.toInt().coerceIn(0, h - 1)
                    val hl = gray[hy * w + hx]
                    haloBrightnessSum += hl
                    if (hl > darkThreshold + contrast * 0.28f) whiteDirs++
                }
                if (whiteDirs < 2) continue

                val avgDark = lumaSum / count
                val avgHalo = haloBrightnessSum / haloDirs.size
                val localContrast = (avgHalo - avgDark).coerceAtLeast(0f)

                // Slight preference toward the expected outer corner of this quadrant
                val normX = (centerX - x0) / (x1 - x0).coerceAtLeast(1)
                val normY = (centerY - y0) / (y1 - y0).coerceAtLeast(1)
                val distX = if (preferLeft) normX else 1f - normX
                val distY = if (preferTop) normY else 1f - normY
                val cornerBonus = (1.25f - 0.55f * ((distX + distY) * 0.5f)).coerceIn(0.5f, 1.25f)

                val squareBonus = 1f - 0.3f * abs(1f - aspect)
                val score = fillDensity * squareBonus * localContrast * cornerBonus
                if (score > bestScore) {
                    bestScore = score
                    bestCenter = SheetPoint(centerX, centerY)
                }
            }
        }

        return bestCenter
    }

    private fun histogramPercentile(hist: IntArray, total: Int, fraction: Float): Float {
        val target = (total * fraction).toInt().coerceIn(0, total - 1)
        var acc = 0
        for (i in 0 until 256) {
            acc += hist[i]
            if (acc > target) return i.toFloat()
        }
        return 255f
    }

    /**
     * Bubble markazini qora (to'ldirilgan) piksellarning og'irlik markazi bilan tuzatadi.
     * Qorong'i piksel kam yoki siljish katta bo'lsa, proyeksiya markazi o'zgarmay qaytadi.
     */
    private fun refineBubbleCenter(
        gray: FloatArray,
        w: Int,
        h: Int,
        cx: Float,
        cy: Float,
        radius: Float,
        bgLuma: Float
    ): Triple<Float, Float, Float> {
        val rSq = radius * radius
        val minY = (cy - radius).toInt().coerceIn(0, h - 1)
        val maxY = (cy + radius).toInt().coerceIn(0, h - 1)
        val minX = (cx - radius).toInt().coerceIn(0, w - 1)
        val maxX = (cx + radius).toInt().coerceIn(0, w - 1)
        val cutoff = bgLuma * 0.8f
        var wSum = 0f
        var sx = 0f
        var sy = 0f
        var darkCount = 0
        for (y in minY..maxY) {
            val dy = y - cy
            for (x in minX..maxX) {
                val dx = x - cx
                if (dx * dx + dy * dy > rSq) continue
                val luma = gray[y * w + x]
                if (luma >= cutoff) continue
                val weight = cutoff - luma
                wSum += weight
                sx += weight * x
                sy += weight * y
                darkCount++
            }
        }
        if (darkCount < 6 || wSum <= 0f) return Triple(cx, cy, -1f)
        val nx = sx / wSum
        val ny = sy / wSum
        val ddx = nx - cx
        val ddy = ny - cy
        if (kotlin.math.sqrt(ddx * ddx + ddy * ddy) > radius * 0.5f) return Triple(cx, cy, -1f)
        // Bosilgan doiraning haqiqiy radiusi: qorong'i piksellar markazdan o'rtacha masofasi
        var msd = 0f
        for (y in minY..maxY) {
            val ey = y - ny
            for (x in minX..maxX) {
                val ex = x - nx
                if (ex * ex + ey * ey > rSq) continue
                val luma = gray[y * w + x]
                if (luma >= cutoff) continue
                msd += (cutoff - luma) * (ex * ex + ey * ey)
            }
        }
        val measured = kotlin.math.sqrt(2f * msd / wSum)
        return Triple(nx, ny, measured.coerceIn(radius * 0.3f, radius))
    }

    private fun sampleBubbleCoreFill(
        gray: FloatArray,
        w: Int,
        h: Int,
        cx: Float,
        cy: Float,
        coreRadius: Float,
        bgLuma: Float
    ): Float {
        val rSq = coreRadius * coreRadius
        val minY = (cy - coreRadius).toInt().coerceIn(0, h - 1)
        val maxY = (cy + coreRadius).toInt().coerceIn(0, h - 1)
        val minX = (cx - coreRadius).toInt().coerceIn(0, w - 1)
        val maxX = (cx + coreRadius).toInt().coerceIn(0, w - 1)

        var sumLuma = 0f
        var count = 0
        var darkPixels = 0
        val darkCutoff = bgLuma * 0.72f

        for (y in minY..maxY) {
            val dy = y - cy
            val rowOff = y * w
            for (x in minX..maxX) {
                val dx = x - cx
                if (dx * dx + dy * dy <= rSq) {
                    val lum = gray[rowOff + x]
                    sumLuma += lum
                    if (lum < darkCutoff) darkPixels++
                    count++
                }
            }
        }
        if (count == 0) return 0f
        val meanLuma = sumLuma / count
        val darkness = ((bgLuma - meanLuma) / bgLuma).coerceIn(0f, 1f)
        val darkRatio = darkPixels.toFloat() / count.toFloat()
        return (0.60f * darkness + 0.40f * darkRatio).coerceIn(0f, 1f)
    }

    private fun sampleMean(
        gray: FloatArray,
        w: Int,
        h: Int,
        cx: Float,
        cy: Float,
        r: Int
    ): Float {
        var sum = 0f
        var count = 0
        val rSq = r * r
        val minY = (cy.toInt() - r).coerceIn(0, h - 1)
        val maxY = (cy.toInt() + r).coerceIn(0, h - 1)
        val minX = (cx.toInt() - r).coerceIn(0, w - 1)
        val maxX = (cx.toInt() + r).coerceIn(0, w - 1)

        for (y in minY..maxY) {
            val dy = y - cy
            val rowOff = y * w
            for (x in minX..maxX) {
                val dx = x - cx
                if (dx * dx + dy * dy <= rSq) {
                    sum += gray[rowOff + x]
                    count++
                }
            }
        }
        return if (count > 0) sum / count else 255f
    }
}
