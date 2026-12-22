package com.example.data.documents

import android.content.Context
import android.graphics.Canvas
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.RectF
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import com.example.R
import com.example.domain.journal.JournalMath
import com.example.domain.model.AssessmentTest
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.HomeworkRecord
import com.example.domain.model.OmrBlankSheetConfig
import com.example.domain.model.PaymentRecord
import com.example.domain.model.QuestionType
import com.example.domain.model.RaschAnalysisResult
import com.example.domain.model.ReportKind
import com.example.domain.model.StudentAnalytics
import com.example.domain.model.StudentRecord
import com.example.domain.model.TestAttempt
import com.example.domain.model.TestQuestion
import com.example.domain.omr.OmrProcessor
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin PDF, Excel (.xlsx/.xls/.csv), Word (.docx/.doc), and native Android PdfDocument engine
 * for importing test questions and exporting OMR bubble sheets + all 9 reports.
 */
object DocumentImportExportEngine {

    // --- 1. IMPORT TEST QUESTIONS FROM PDF, EXCEL (.xlsx/.xls/.csv), OR WORD (.docx/.doc) ---

    fun importQuestionsFromUri(context: Context, uri: Uri, mimeOrName: String): List<TestQuestion> =
        importQuestionsDetailedFromUri(context, uri, mimeOrName).questions

    fun importQuestionsDetailedFromUri(
        context: Context,
        uri: Uri,
        mimeOrName: String = ""
    ): ParsedTestImportResult {
        val displayName = resolveUriDisplayName(context, uri)
        val mime = context.contentResolver.getType(uri).orEmpty()
        val combinedHint = listOf(displayName, mime, mimeOrName)
            .filter { it.isNotBlank() }
            .joinToString(" | ")
        context.contentResolver.openInputStream(uri)?.use { stream ->
            return TestDocumentParser.parseStream(stream, combinedHint)
        }
        return ParsedTestImportResult(
            questions = emptyList(),
            detectedFormatUz = "Fayl ochilmadi",
            warnings = listOf("Tanlangan faylni o'qish uchun oqim ochilmadi.")
        )
    }

    private fun resolveUriDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx).orEmpty()
                }
            }
        }
        return uri.lastPathSegment.orEmpty()
    }

    // --- 2. EXPORT PRINTABLE OMR BUBBLE ANSWER SHEET PDF (YOPIQ + OCHIQ + EVALBEE KEY) ---

    fun exportOmrAnswerSheetPdf(
        context: Context,
        test: AssessmentTest,
        studentName: String? = null,
        includePreFilledKey: Boolean = false
    ): File {
        val closed = test.closedQuestions()
        val open = test.openQuestions()
        val effectiveClosed = if (closed.isEmpty() && open.isEmpty()) {
            test.questionCount.toInt().coerceIn(1, 60)
        } else {
            closed.size.coerceIn(1, 60)
        }
        val keyList = if (includePreFilledKey) {
            closed.map { it.correctOption.trim().uppercase() }
        } else {
            emptyList()
        }
        return exportCustomOmrBlankPdf(
            context = context,
            config = OmrBlankSheetConfig(
                title = test.title.ifBlank { "OMR Test Varaqasi" },
                centerName = "Ta'lim Nazorati Markazi",
                subject = test.subject.ifBlank { "Umumiy" },
                studentName = studentName,
                closedQuestionCount = effectiveClosed,
                optionCount = test.maxOptionCount(),
                openQuestionCount = open.size.coerceIn(0, 15),
                includeVariantGrid = true,
                includeStudentCodeGrid = true,
                answerKeyPreview = keyList
            )
        )
    }

    fun exportCustomOmrBlankPdf(
        context: Context,
        config: OmrBlankSheetConfig
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = config.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(26).ifBlank { "OMR_Blanka" }
        val suffix = if (config.answerKeyPreview.isNotEmpty()) "_Kalit" else ""
        val outFile = File(dir, "OMR_${safeTitle}${suffix}.pdf")

        val pageWidth = 595 // A4 72dpi
        val pageHeight = 842
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.FILL }
        val filledBubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
        }
        val boxStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
        }
        val accentFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1565C0") }
        val softFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EFF6FF") }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 15.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1565C0")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bubbleLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 8.8f
            textAlign = Paint.Align.CENTER
        }
        val smallHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8.5f
        }

        // 4 Bold Black Fiducial Corner Squares matching OmrProcessor connected-component centroids
        val margin = 28f
        val marker = 20f
        canvas.drawRect(margin, margin, margin + marker, margin + marker, blackPaint)
        canvas.drawRect(pageWidth - margin - marker, margin, pageWidth - margin, margin + marker, blackPaint)
        canvas.drawRect(margin, pageHeight - margin - marker, margin + marker, pageHeight - margin, blackPaint)
        canvas.drawRect(pageWidth - margin - marker, pageHeight - margin - marker, pageWidth - margin, pageHeight - margin, blackPaint)

        val boundsLeft = margin + marker / 2f
        val boundsTop = margin + marker / 2f
        val boundsWidth = (pageWidth - margin - marker / 2f) - boundsLeft
        val boundsHeight = (pageHeight - margin - marker / 2f) - boundsTop

        val closedCount = config.closedQuestionCount.coerceIn(1, 60)
        val openCount = config.openQuestionCount.coerceIn(0, 15)
        val optCount = config.optionCount.coerceIn(4, 5)
        val isKeySheet = config.answerKeyPreview.isNotEmpty()

        // Header Banner inside quiet-zone-safe center span
        val headerLeft = margin + marker + 16f
        val headerRight = pageWidth - margin - marker - 16f
        val mainHeadline = if (isKeySheet) {
            "${config.centerName.uppercase()} — EVALBEE KALIT VARAQASI"
        } else {
            "${config.centerName.uppercase()} — OMR JAVOB VARAQASI"
        }
        canvas.drawText(mainHeadline.take(50), headerLeft, 47f, titlePaint)
        canvas.drawText(
            "Test: ${config.title.take(26)}  |  Fan: ${config.subject.take(16)}  |  1-bet (Yopiq): $closedCount ta (${OmrProcessor.optionsForCount(optCount).joinToString("/")})" +
                if (openCount > 0) "  |  2-bet (Ochiq): $openCount ta" else "",
            headerLeft,
            65f,
            subtitlePaint
        )

        // Student Info & Variant Row
        val studentLabel = config.studentName?.take(28) ?: "___________________________"
        canvas.drawText("F.I.Sh: $studentLabel", headerLeft, 85f, subtitlePaint)
        canvas.drawText("Guruh/Sana: ______________", headerLeft + 266f, 85f, subtitlePaint)

        if (config.includeVariantGrid) {
            canvas.drawRoundRect(headerLeft, 94f, headerLeft + 210f, 120f, 5f, 5f, softFillPaint)
            canvas.drawRoundRect(headerLeft, 94f, headerLeft + 210f, 120f, 5f, 5f, boxStrokePaint)
            canvas.drawText("Variant:", headerLeft + 8f, 111f, sectionPaint)
            listOf("A", "B", "C", "D").forEachIndexed { vIdx, vLabel ->
                val vx = headerLeft + 72f + vIdx * 33f
                val vy = 107f
                if (config.variantLabel.equals(vLabel, ignoreCase = true)) {
                    canvas.drawCircle(vx, vy, 8f, filledBubblePaint)
                } else {
                    canvas.drawCircle(vx, vy, 8f, strokePaint)
                    canvas.drawText(vLabel, vx, vy + 3f, bubbleLabelPaint)
                }
            }
        }

        if (config.includeStudentCodeGrid) {
            val codeLeft = headerLeft + 220f
            canvas.drawRoundRect(codeLeft, 94f, headerRight, 120f, 5f, 5f, boxStrokePaint)
            canvas.drawText("ID Kod:", codeLeft + 8f, 111f, sectionPaint)
            for (dIdx in 0 until 6) {
                val bx = codeLeft + 60f + dIdx * 23f
                canvas.drawRect(bx, 99f, bx + 17f, 115f, boxStrokePaint)
            }
        }

        canvas.drawRect(headerLeft, 128f, headerRight, 130f, accentFillPaint)
        val instruction = when {
            isKeySheet -> "EVALBEE KALIT: To'g'ri javoblar oldindan qoraytirildi. Skanerdan kalit sifatida foydalaning."
            openCount > 0 -> "Ko'rsatma: 1-betda Yopiq savollarni bo'yang. Ochiq (yozma) savollarni ORQA BETGA (2-sahifaga) yozing."
            else -> "Ko'rsatma: Har bir savol doirachasini to'liq qoraytirib bo'yang (A–${OmrProcessor.optionsForCount(optCount).last()})."
        }
        canvas.drawText(instruction, headerLeft, 144f, smallHintPaint)

        // Page 1 is 100% dedicated to Yopiq Bubble Grid (hasOpenSection = false for max scan precision!)
        val layout = OmrProcessor.computeSheetLayout(
            boundsLeft = boundsLeft,
            boundsTop = boundsTop,
            boundsWidth = boundsWidth,
            boundsHeight = boundsHeight,
            closedQuestionCount = closedCount,
            optionCount = optCount,
            hasOpenSection = false
        )

        canvas.drawText(
            "1-BO'LIM (OLD BET). YOPIQ SAVOLLAR ($closedCount ta • ${layout.optionLabels.joinToString("/")})",
            headerLeft,
            boundsTop + boundsHeight * 0.193f,
            sectionPaint
        )

        layout.rows.forEachIndexed { idx, row ->
            canvas.drawText("${row.questionIndex}.", row.numberLabelX, row.centerY + 3.5f, subtitlePaint)
            val keyAnswer = config.answerKeyPreview.getOrNull(idx)?.trim()?.uppercase().orEmpty()
            layout.optionLabels.forEach { opt ->
                val cx = row.centerXByOption[opt] ?: return@forEach
                if (isKeySheet && keyAnswer == opt) {
                    canvas.drawCircle(cx, row.centerY, row.radius * 0.92f, filledBubblePaint)
                } else {
                    canvas.drawCircle(cx, row.centerY, row.radius, strokePaint)
                    canvas.drawText(opt, cx, row.centerY + 3f, bubbleLabelPaint)
                }
            }
        }

        if (openCount > 0) {
            canvas.drawText(
                "➡ 2-bo'lim ($openCount ta ochiq yozma savol) varaqaning ORQA BETIDA (2-sahifada).",
                headerLeft,
                pageHeight - margin - 6f,
                smallHintPaint
            )
        }

        pdf.finishPage(page)

        // PAGE 2 (ORQA BET): Dedicated full-page Ochiq (Written) Questions Sheet
        if (openCount > 0) {
            val page2Info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 2).create()
            val page2 = pdf.startPage(page2Info)
            val c2 = page2.canvas
            val p2Left = 36f
            val p2Right = pageWidth - 36f
            val p2Span = p2Right - p2Left

            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }

            c2.drawRoundRect(p2Left, 28f, p2Right, 86f, 8f, 8f, softFillPaint)
            c2.drawRoundRect(p2Left, 28f, p2Right, 86f, 8f, 8f, boxStrokePaint)
            c2.drawText(
                "${config.centerName.uppercase()} — 2-BO'LIM: OCHIQ (YOZMA) SAVOLLAR (ORQA BET)",
                p2Left + 12f,
                48f,
                titlePaint
            )
            c2.drawText(
                "Test: ${config.title.take(28)}  |  Fan: ${config.subject.take(18)}  |  Ochiq savollar: ${closedCount + 1}–${closedCount + openCount}",
                p2Left + 12f,
                65f,
                subtitlePaint
            )
            c2.drawText(
                "F.I.Sh: ${config.studentName?.take(28) ?: "___________________________"}    Variant: ${config.variantLabel.ifBlank { "____" }}    Sana: ____________",
                p2Left + 12f,
                79f,
                smallHintPaint
            )

            val twoCols = openCount > 7
            val rowsPerCol = if (twoCols) (openCount + 1) / 2 else openCount
            val startY = 102f
            val footerReserve = 34f
            val availH = (pageHeight - startY - footerReserve).coerceAtLeast(180f)
            val cardSlotH = availH / rowsPerCol.coerceAtLeast(1)
            val colW = if (twoCols) (p2Span - 14f) / 2f else p2Span

            for (i in 0 until openCount) {
                val colIdx = if (twoCols && i >= rowsPerCol) 1 else 0
                val rowIdx = if (twoCols && i >= rowsPerCol) i - rowsPerCol else i
                val x0 = p2Left + colIdx * (colW + 14f)
                val y0 = startY + rowIdx * cardSlotH + 3f
                val cardH = (cardSlotH - 8f).coerceIn(48f, 118f)

                c2.drawRoundRect(x0, y0, x0 + colW, y0 + cardH, 6f, 6f, boxStrokePaint)
                val qNum = closedCount + i + 1
                c2.drawText("$qNum-savol (Yechim va javob):", x0 + 10f, y0 + 16f, sectionPaint)

                // Teacher grading checkboxes in top-right of each open question card
                val chkRight = x0 + colW - 10f
                val chkY = y0 + 6f
                c2.drawText("Ball: ___", chkRight - 96f, y0 + 16f, smallHintPaint)
                c2.drawRect(chkRight - 50f, chkY, chkRight - 36f, chkY + 13f, boxStrokePaint)
                c2.drawText("✓", chkRight - 46f, chkY + 10f, smallHintPaint)
                c2.drawRect(chkRight - 32f, chkY, chkRight - 18f, chkY + 13f, boxStrokePaint)
                c2.drawText("½", chkRight - 29f, chkY + 10f, smallHintPaint)
                c2.drawRect(chkRight - 14f, chkY, chkRight, chkY + 13f, boxStrokePaint)
                c2.drawText("✗", chkRight - 10f, chkY + 10f, smallHintPaint)

                // Ruled writing lines inside card
                val linesTop = y0 + 26f
                val ansStripH = 18f
                val linesAreaBottom = (y0 + cardH - ansStripH - 8f).coerceAtLeast(linesTop + 10f)
                var ly = linesTop + 14f
                while (ly < linesAreaBottom) {
                    c2.drawLine(x0 + 10f, ly, x0 + colW - 10f, ly, linePaint)
                    ly += 15f
                }

                // Final written answer box at bottom of card
                val ansY = y0 + cardH - ansStripH - 5f
                c2.drawRoundRect(x0 + 10f, ansY, x0 + colW - 10f, ansY + ansStripH, 4f, 4f, softFillPaint)
                c2.drawRoundRect(x0 + 10f, ansY, x0 + colW - 10f, ansY + ansStripH, 4f, 4f, boxStrokePaint)
                c2.drawText("Yakuniy javob:", x0 + 16f, ansY + 12.5f, smallHintPaint)
            }

            c2.drawText(
                "2-sahifa (Orqa bet) • Ochiq savollar o'qituvchi tomonidan tekshirilgach ballar OMR natijalariga qo'shiladi.",
                p2Left,
                pageHeight - 16f,
                smallHintPaint
            )

            pdf.finishPage(page2)
        }

        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    // --- 3. REPORT DATA BUILDER & EXCEL (.xlsx) + PDF EXPORTERS ---

    data class TabularReport(
        val title: String,
        val subtitle: String,
        val headers: List<String>,
        val rows: List<List<String>>,
        val footerSummary: String,
        /** Sahifa bo'linganda har bo'lakda takrorlanadigan chap ustunlar soni (#, ism, guruh). */
        val frozenColumns: Int = 0
    )

    fun buildReportData(
        kind: ReportKind,
        analyticsList: List<StudentAnalytics>,
        students: List<StudentRecord>,
        attendance: List<AttendanceRecord>,
        homework: List<HomeworkRecord>,
        attempts: List<TestAttempt>,
        payments: List<PaymentRecord>,
        rasch: RaschAnalysisResult?,
        monthKey: String,
        fromDate: String? = null,
        toDate: String? = null
    ): TabularReport {
        val nf = NumberFormat.getNumberInstance(Locale("uz", "UZ"))
        // Davr matni: berilgan oraliq yoki bitta oy
        val periodText = if (fromDate != null && toDate != null) "Davr: $fromDate — $toDate" else "Oy: $monthKey"
        return when (kind) {
            ReportKind.JURNAL -> buildJournalReportData(
                groupName = "Barcha guruhlar",
                monthKey = monthKey,
                students = students,
                analyticsList = analyticsList,
                attendance = attendance,
                homework = homework
            )

            ReportKind.OQUVCHILAR -> TabularReport(
                title = kind.titleUz,
                subtitle = "Jami o'quvchilar: ${students.size}",
                headers = listOf("Ism-familiya", "Guruh", "Fan", "Telefon", "Oylik to'lov"),
                rows = students.map {
                    listOf(it.fullName, it.groupName, it.subject, it.phone, "${nf.format(it.netMonthlyFee().toLong())} so'm")
                },
                footerSummary = "Ro'yxatdagi jami o'quvchilar: ${students.size} nafar"
            )

            ReportKind.DAVOMAT -> TabularReport(
                title = kind.titleUz,
                subtitle = periodText,
                headers = listOf("O'quvchi", "Davomat %", "Keldi", "Kechikdi", "Kelmadi"),
                rows = analyticsList.map {
                    listOf(
                        it.student.fullName,
                        String.format(Locale.US, "%.1f%%", it.attendancePercent),
                        it.presentCount.toString(),
                        it.lateCount.toString(),
                        it.absentCount.toString()
                    )
                },
                footerSummary = "Jami qaydlar: ${attendance.size} ta"
            )

            ReportKind.VAZIFALAR -> TabularReport(
                title = kind.titleUz,
                subtitle = "Bajarilish va tayyorgarlik tahlili",
                headers = listOf("O'quvchi", "Bajarish %", "Tayyorgarlik", "Vazifalar soni"),
                rows = analyticsList.map { a ->
                    val count = homework.count { it.studentId == a.student.id }
                    listOf(
                        a.student.fullName,
                        String.format(Locale.US, "%.1f%%", a.homeworkCompletionPercent),
                        String.format(Locale.US, "%.0f/100", a.averageReadinessScore),
                        count.toString()
                    )
                },
                footerSummary = "Jami baholangan vazifalar: ${homework.size} ta"
            )

            ReportKind.TESTLAR -> TabularReport(
                title = kind.titleUz,
                subtitle = "Onlayn va Qog'oz (OMR) natijalari",
                headers = listOf("Test", "O'quvchi", "Usul", "To'g'ri/Xato", "Foiz"),
                rows = attempts.map { att ->
                    val name = students.firstOrNull { it.id == att.studentId }?.fullName ?: att.studentId
                    listOf(att.testTitle, name, att.modeEnum().labelUz, "${att.correctCount}/${att.wrongCount}", String.format(Locale.US, "%.1f%%", att.percentage))
                },
                footerSummary = "Jami test topshiriqlari: ${attempts.size} ta"
            )

            ReportKind.RASCH -> TabularReport(
                title = kind.titleUz,
                subtitle = rasch?.testTitle ?: "Tanlangan test",
                headers = listOf("O'quvchi", "Ball", "Theta", "SE", "Infit/Outfit"),
                rows = rasch?.persons?.map {
                    listOf(
                        it.studentName,
                        "${it.rawScore}/${it.totalItems}",
                        String.format(Locale.US, "%.2f", it.theta),
                        String.format(Locale.US, "%.2f", it.standardError),
                        String.format(Locale.US, "%.2f / %.2f", it.infitMnsq, it.outfitMnsq)
                    )
                } ?: emptyList(),
                footerSummary = if (rasch?.isReliable == true) "Statistik ishonchli (JMLE)" else "Ogohlantirish: Ma'lumot kam"
            )

            ReportKind.REYTING -> TabularReport(
                title = kind.titleUz,
                subtitle = "Umumiy rivojlanish reytingi",
                headers = listOf("#", "O'quvchi", "Test %", "Davomat %", "Vazifa %", "Reyting"),
                rows = analyticsList.sortedByDescending { it.overallRatingScore }.mapIndexed { i, a ->
                    listOf(
                        "${i + 1}",
                        a.student.fullName,
                        String.format(Locale.US, "%.1f%%", a.averageTestPercent),
                        String.format(Locale.US, "%.1f%%", a.attendancePercent),
                        String.format(Locale.US, "%.1f%%", a.homeworkCompletionPercent),
                        String.format(Locale.US, "%.1f", a.overallRatingScore)
                    )
                },
                footerSummary = "Eng yuqori ball: ${analyticsList.maxOfOrNull { it.overallRatingScore }?.let { String.format(Locale.US, "%.1f", it) } ?: "0"}"
            )

            ReportKind.OYLIK_TOLOVLAR -> {
                val monthPays = if (fromDate != null) payments else payments.filter { it.monthKey == monthKey }
                TabularReport(
                    title = kind.titleUz,
                    subtitle = periodText,
                    headers = listOf("O'quvchi", "Sana", "Turi", "To'landi", "Qarzdorlik"),
                    rows = monthPays.map {
                        listOf(it.studentName, it.paymentDate, it.typeEnum().labelUz, nf.format(it.paidAmount.toLong()), nf.format(it.debtAmount.toLong()))
                    },
                    footerSummary = "Jami tushum: ${nf.format(monthPays.sumOf { it.paidAmount }.toLong())} so'm"
                )
            }

            ReportKind.QARZDORLAR -> {
                val debtors = analyticsList.filter { it.currentMonthDebt > 0.0 }
                TabularReport(
                    title = kind.titleUz,
                    subtitle = periodText,
                    headers = listOf("O'quvchi", "Telefon", "Belgilangan", "To'langan", "Qarzdorlik"),
                    rows = debtors.map {
                        listOf(
                            it.student.fullName,
                            it.student.parentPhone.ifBlank { it.student.phone },
                            nf.format(it.currentMonthDue.toLong()),
                            nf.format(it.currentMonthPaid.toLong()),
                            nf.format(it.currentMonthDebt.toLong())
                        )
                    },
                    footerSummary = "Jami qarzdorlar: ${debtors.size} ta | Summa: ${nf.format(debtors.sumOf { it.currentMonthDebt }.toLong())} so'm"
                )
            }

            ReportKind.UMUMIY_MOLIYA -> {
                val totalDue = analyticsList.sumOf { it.currentMonthDue }
                val totalPaid = analyticsList.sumOf { it.currentMonthPaid }
                val totalDebt = analyticsList.sumOf { it.currentMonthDebt }
                TabularReport(
                    title = kind.titleUz,
                    subtitle = periodText,
                    headers = listOf("Ko'rsatkich", "Qiymat"),
                    rows = listOf(
                        listOf("Jami kutilayotgan tushum", "${nf.format(totalDue.toLong())} so'm"),
                        listOf("To'langan summa", "${nf.format(totalPaid.toLong())} so'm"),
                        listOf("Qolgan qarzdorlik", "${nf.format(totalDebt.toLong())} so'm"),
                        listOf("Yig'im foizi", if (totalDue > 0) String.format(Locale.US, "%.1f%%", (totalPaid / totalDue) * 100.0) else "0%")
                    ),
                    footerSummary = "Moliyaviy yakun: $monthKey"
                )
            }
        }
    }

    fun buildJournalReportData(
        groupName: String,
        monthKey: String,
        students: List<StudentRecord>,
        analyticsList: List<StudentAnalytics>,
        attendance: List<AttendanceRecord>,
        homework: List<HomeworkRecord>,
        attempts: List<TestAttempt> = emptyList(),
        fromDate: String? = null,
        toDate: String? = null
    ): TabularReport {
        val studentIds = students.map { it.id }.toSet()
        // Davr: fromDate..toDate berilsa markaz ochilganidan boshlab hammasi, aks holda faqat monthKey oyi
        val isRange = fromDate != null && toDate != null
        fun inPeriod(yyyyMmDd: String): Boolean =
            if (isRange) yyyyMmDd >= fromDate!! && yyyyMmDd <= toDate!! else yyyyMmDd.startsWith(monthKey)
        // Sana ko'rinishi: kun.oy (oy ichida) yoki kun.oy.yil (bir necha yil uchun)
        fun shortDate(yyyyMmDd: String): String = when {
            yyyyMmDd.length < 10 -> yyyyMmDd
            isRange -> "${yyyyMmDd.substring(8, 10)}.${yyyyMmDd.substring(5, 7)}.${yyyyMmDd.substring(2, 4)}"
            else -> "${yyyyMmDd.substring(8, 10)}.${yyyyMmDd.substring(5, 7)}"
        }
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fun dayOf(epochSec: Long): String = dayFmt.format(java.util.Date(epochSec * 1000L))

        // Testlar: har bir (test nomi, sana) juftligi alohida ustun bo'ladi
        val periodAttempts = attempts.filter { a ->
            a.studentId in studentIds && a.submittedAtEpoch > 0L && inPeriod(dayOf(a.submittedAtEpoch))
        }
        val testColumns = periodAttempts
            .map { a -> a.testTitle.ifBlank { "Test" } to dayOf(a.submittedAtEpoch) }
            .distinct()
            .sortedWith(compareBy({ it.second }, { it.first }))
        val testLookup = periodAttempts
            .groupBy { a -> "${a.studentId}|${a.testTitle.ifBlank { "Test" }}|${dayOf(a.submittedAtEpoch)}" }
            .mapValues { (_, list) -> list.map { it.percentage }.average() }
        val periodDates = (
            attendance.filter { it.studentId in studentIds && inPeriod(it.date) }.map { it.date } +
                homework.filter { it.studentId in studentIds && inPeriod(it.assignedDate) }.map { it.assignedDate }
            ).distinct().sorted()

        val activeDates = when {
            periodDates.isNotEmpty() -> periodDates
            isRange -> emptyList()
            else -> listOf("$monthKey-01")
        }
        val attLookup = attendance
            .filter { it.studentId in studentIds && inPeriod(it.date) }
            .associateBy { "${it.studentId}|${it.date}" }
        val hwLookup = homework
            .filter { it.studentId in studentIds && inPeriod(it.assignedDate) }
            .groupBy { "${it.studentId}|${it.assignedDate}" }
            .mapValues { (_, list) -> list.maxByOrNull { it.updatedAtEpoch } }
        val analyticsById = analyticsList.associateBy { it.student.id }

        val headers = buildList {
            add("#")
            add("Öquvçi")
            add("Guruh")
            activeDates.forEach { d -> add(shortDate(d)) }
            add("Dars bahosi örtaçasi (0–100)")
            testColumns.forEach { (title, day) -> add("Test: $title (${shortDate(day)}), %") }
            add("Test örtaçasi, %")
            add("Davomat, %")
        }

        val rows = students.mapIndexed { idx, st ->
            val stuScores = mutableListOf<Long>()
            val dateCells = activeDates.map { d ->
                val att = attLookup["${st.id}|$d"]
                val hw = hwLookup["${st.id}|$d"]
                val attCode = when (att?.statusEnum()) {
                    AttendanceStatus.KELDI -> "K"
                    AttendanceStatus.KECHIKDI -> "Kch"
                    AttendanceStatus.KELMADI -> "Y"
                    AttendanceStatus.SABABLI -> "S"
                    null -> ""
                }
                if (hw != null) stuScores.add(hw.readinessScore)
                when {
                    attCode.isNotBlank() && hw != null -> "$attCode/${hw.readinessScore}"
                    hw != null -> "${hw.readinessScore}"
                    attCode.isNotBlank() -> attCode
                    else -> "—"
                }
            }
            val avgScore = if (stuScores.isNotEmpty()) String.format(Locale.US, "%.0f", stuScores.average()) else "—"
            val testCells = testColumns.map { (title, day) ->
                testLookup["${st.id}|$title|$day"]?.let { String.format(Locale.US, "%.0f", it) } ?: "—"
            }
            // Ekrandagi bilan bir xil: avval kunlik, keyin kunlar o'rtachasi
            val testsAvg = JournalMath.dailyAverage(
                periodAttempts.filter { it.studentId == st.id }.map { dayOf(it.submittedAtEpoch) to it.percentage }
            )?.let { String.format(Locale.US, "%.0f", it) } ?: "—"
            val attPct = analyticsById[st.id]?.attendancePercent?.let { String.format(Locale.US, "%.0f", it) } ?: "—"
            listOf("${idx + 1}", st.fullName, st.groupName) + dateCells + listOf(avgScore) + testCells + listOf(testsAvg, attPct)
        }

        val periodLabel = if (isRange) "$fromDate — $toDate" else monthKey
        return TabularReport(
            title = "Elektron jurnal ($periodLabel)",
            subtitle = "Guruh: $groupName • O'quvchilar: ${students.size} • Dars kunlari: ${activeDates.size} • " +
                "Belgilar: K — keldi, Kch — kechikdi, Y — kelmadi, S — sababli. \"K/85\" = davomat/ball. " +
                "Sana: ${if (isRange) "kun.oy.yil" else "kun.oy"}",
            headers = headers,
            rows = rows,
            footerSummary = "Jami ${students.size} o'quvchi, ${activeDates.size} ta dars sanasi ($periodLabel)",
            frozenColumns = 3
        )
    }

    /** O'quvchi bo'yicha xronologik hisobot: davomat, uy vazifasi, test, to'lov. */
    fun buildStudentReport(
        student: StudentRecord,
        attendance: List<AttendanceRecord>,
        homework: List<HomeworkRecord>,
        attempts: List<TestAttempt>,
        payments: List<PaymentRecord>,
        fromDate: String?,
        toDate: String?
    ): TabularReport {
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fun inPeriod(day: String): Boolean =
            fromDate == null || toDate == null || (day >= fromDate && day <= toDate)
        val nf = NumberFormat.getNumberInstance(Locale("uz", "UZ"))

        data class Entry(val date: String, val type: String, val detail: String)
        val entries = mutableListOf<Entry>()

        val myAttendance = attendance.filter { it.studentId == student.id && inPeriod(it.date) }
        myAttendance.forEach { a ->
            val label = when (a.statusEnum()) {
                AttendanceStatus.KELDI -> "Keldi"
                AttendanceStatus.KECHIKDI -> "Kechikdi"
                AttendanceStatus.KELMADI -> "Kelmadi"
                AttendanceStatus.SABABLI -> "Sababli"
            }
            val note = if (a.note.isNotBlank()) " — ${a.note}" else ""
            entries.add(Entry(a.date, "Davomat", label + note))
        }
        homework.filter { it.studentId == student.id && inPeriod(it.assignedDate) }.forEach { h ->
            entries.add(Entry(h.assignedDate, "Uy vazifasi", "${h.title.ifBlank { "Vazifa" }}: ${h.readinessScore}/100"))
        }
        attempts.filter { t ->
            t.studentId == student.id && t.submittedAtEpoch > 0L &&
                inPeriod(dayFmt.format(java.util.Date(t.submittedAtEpoch * 1000L)))
        }.forEach { t ->
            val day = dayFmt.format(java.util.Date(t.submittedAtEpoch * 1000L))
            val pct = String.format(Locale.US, "%.1f%%", t.percentage)
            entries.add(Entry(day, "Test", "${t.testTitle.ifBlank { "Test" }}: ${t.correctCount}/${t.wrongCount}, $pct"))
        }
        payments.filter { it.studentId == student.id && inPeriod(it.paymentDate) }.forEach { p ->
            entries.add(
                Entry(
                    p.paymentDate,
                    "To'lov",
                    "${p.typeEnum().labelUz}: ${nf.format(p.paidAmount.toLong())} so'm, qarz ${nf.format(p.debtAmount.toLong())} so'm"
                )
            )
        }

        val sorted = entries.sortedWith(compareBy({ it.date }, { it.type }))
        val presentCount = myAttendance.count {
            it.statusEnum() == AttendanceStatus.KELDI || it.statusEnum() == AttendanceStatus.KECHIKDI
        }
        val attendancePct = if (myAttendance.isEmpty()) "—"
        else String.format(Locale.US, "%.0f%%", presentCount * 100.0 / myAttendance.size)
        val periodLabel = if (fromDate != null && toDate != null) "$fromDate — $toDate" else "Markaz ochilganidan bugungacha"

        return TabularReport(
            title = "O'quvchi hisoboti: ${student.fullName}",
            subtitle = "Guruh: ${student.groupName} • Davr: $periodLabel • Davomat: $attendancePct",
            headers = listOf("Sana", "Turi", "Tafsilot"),
            rows = sorted.map { listOf(it.date, it.type, it.detail) },
            footerSummary = "Jami yozuvlar: ${sorted.size} ta • Davomat foizi: $attendancePct",
            frozenColumns = 0
        )
    }

    fun sampleTestTemplateCsv(): String = """
        Savol,A,B,C,D,Javob
        2 + 2 * 2 nechiga teng?,4,6,8,10,B
        O'zbekiston poytaxti qaysi shahar?,Samarqand,Buxoro,Toshkent,Xiva,C
        10 ning kvadrati nechiga teng?,OCHIQ,100,,,
    """.trimIndent()


    /** Matnni katakka sig'diradi: ortiqcha qismi "…" bilan qisqartiriladi (so'z o'rtasidan emas, oxiridan). */
    private fun fitText(text: String, paint: Paint, maxW: Float): String {
        if (maxW <= 0f) return ""
        if (paint.measureText(text) <= maxW) return text
        val ellipsis = "…"
        val ellW = paint.measureText(ellipsis)
        var end = text.length
        while (end > 0 && paint.measureText(text, 0, end) + ellW > maxW) end--
        return text.substring(0, end) + ellipsis
    }

    /**
     * PDF: A4 gorizontal. Keng jadval (masalan, butun markaz jurnali) ustunlar bo'yicha bo'linadi,
     * har bo'lakda # / ism / guruh ustunlari takrorlanadi. Har sahifada sarlavha, jadval boshi va sahifa raqami bor.
     */
    fun exportReportPdf(context: Context, report: TabularReport): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = report.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28)
        val outFile = File(dir, "${safeName}.pdf")

        val pageWidth = 842
        val pageHeight = 595
        val margin = 28f
        val usableW = pageWidth - 2 * margin
        val bandH = 62f
        val headTop = 72f
        val headH = 22f
        val rowH = 18f
        val footerY = pageHeight - 12f

        val cols = report.headers.size.coerceAtLeast(1)
        val frozen = report.frozenColumns.coerceIn(0, cols)

        val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val bandBg = Paint().apply { color = Color.parseColor("#1565C0") }
        val headBg = Paint().apply { color = Color.parseColor("#1E3A8A") }
        val zebra = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 0.6f }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 16f; typeface = bold }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DBEAFE"); textSize = 9.5f }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 9.5f; typeface = bold }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A"); textSize = 9f }
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E3A8A"); textSize = 9.5f; typeface = bold }
        val pagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B"); textSize = 8.5f }

        // Ustun kengligi: sarlavha va eng uzun katak bo'yicha (chegaralangan)
        val colWidths = FloatArray(cols) { c ->
            var widest = thPaint.measureText(report.headers.getOrElse(c) { "" })
            for (row in report.rows) {
                val w = cellPaint.measureText(row.getOrElse(c) { "" })
                if (w > widest) widest = w
            }
            (widest + 14f).coerceIn(44f, 180f)
        }

        // Ustunlarni sahifalarga bo'lish: chap "frozen" ustunlar har bo'lakda qoladi
        val frozenIdx = (0 until frozen).toList()
        val frozenW = frozenIdx.sumOf { colWidths[it].toDouble() }.toFloat()
        val dataIdx = (frozen until cols).toList()
        val groups = mutableListOf<List<Int>>()
        if (dataIdx.isEmpty()) {
            groups.add((0 until cols).toList())
        } else {
            var cur = frozenIdx.toMutableList()
            var w = frozenW
            var hasData = false
            for (c in dataIdx) {
                if (hasData && w + colWidths[c] > usableW) {
                    groups.add(cur.toList())
                    cur = frozenIdx.toMutableList()
                    w = frozenW
                    hasData = false
                }
                cur.add(c)
                w += colWidths[c]
                hasData = true
            }
            groups.add(cur.toList())
        }

        val rowsPerPage = ((pageHeight - 40f - (headTop + headH)) / rowH).toInt().coerceAtLeast(5)
        val rowChunks: List<List<List<String>>> =
            if (report.rows.isEmpty()) listOf(emptyList()) else report.rows.chunked(rowsPerPage)
        val plans = groups.flatMap { g -> rowChunks.map { chunk -> g to chunk } }
        val totalPages = plans.size

        // Ilova logotipi (launcher ikonkasi) — sarlavha bandining o'ng tomonida
        val logo = runCatching { BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher) }.getOrNull()
        val titleW = if (logo != null) usableW - 56f else usableW

        val pdf = PdfDocument()
        plans.forEachIndexed { pageIdx, plan ->
            val (visible, pageRows) = plan
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val canvas: Canvas = page.canvas

            canvas.drawRect(0f, 0f, pageWidth.toFloat(), bandH, bandBg)
            logo?.let { bmp ->
                canvas.drawBitmap(bmp, null, RectF(pageWidth - margin - 46f, 8f, pageWidth - margin, 54f), null)
            }
            canvas.drawText(fitText(report.title, titlePaint, titleW), margin, 30f, titlePaint)
            canvas.drawText(fitText(report.subtitle, subPaint, titleW), margin, 50f, subPaint)

            // Jadval sarlavhasi (har sahifada takrorlanadi)
            canvas.drawRect(margin, headTop, pageWidth - margin, headTop + headH, headBg)
            var x = margin
            visible.forEach { c ->
                canvas.drawText(fitText(report.headers.getOrElse(c) { "" }, thPaint, colWidths[c] - 10f), x + 5f, headTop + 15f, thPaint)
                x += colWidths[c]
            }

            if (pageRows.isEmpty()) {
                canvas.drawText("Ma'lumot yo'q", margin + 5f, headTop + headH + 13f, cellPaint)
            }
            pageRows.forEachIndexed { rIdx, row ->
                val top = headTop + headH + rIdx * rowH
                if (rIdx % 2 == 1) canvas.drawRect(margin, top, pageWidth - margin, top + rowH, zebra)
                var cx = margin
                visible.forEach { c ->
                    canvas.drawText(fitText(row.getOrElse(c) { "" }, cellPaint, colWidths[c] - 10f), cx + 5f, top + 12.5f, cellPaint)
                    cx += colWidths[c]
                }
                canvas.drawLine(margin, top + rowH, pageWidth - margin, top + rowH, linePaint)
            }

            if (pageIdx == plans.lastIndex) {
                canvas.drawText(fitText(report.footerSummary, footPaint, usableW - 120f), margin, footerY, footPaint)
            }
            val pageLabel = "Sahifa ${pageIdx + 1}/$totalPages"
            canvas.drawText(pageLabel, pageWidth - margin - pagePaint.measureText(pageLabel), footerY, pagePaint)

            pdf.finishPage(page)
        }

        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    /**
     * Haqiqiy OOXML .xlsx: sarlavha, qatlangan (muzlatilgan) sarlavha qatori, filtr, ustun kengliklari,
     * sonlar raqam sifatida (saralash/hisoblash uchun), davomat belgilari rangli.
     */
    fun exportReportXlsx(context: Context, report: TabularReport): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = report.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28)
        val outFile = File(dir, "${safeName}.xlsx")

        val sharedStrings = mutableListOf<String>()
        val stringIndex = mutableMapOf<String, Int>()
        fun intern(s: String): Int = stringIndex.getOrPut(s) {
            sharedStrings.add(s)
            sharedStrings.lastIndex
        }

        val headerRow = 3
        val dataStart = headerRow + 1
        val cols = report.headers.size.coerceAtLeast(1)
        val frozen = report.frozenColumns.coerceIn(0, cols)
        val numberRegex = Regex("^-?\\d+(\\.\\d+)?$")

        // Ustun kengligi (belgi soni bo'yicha)
        val widths = IntArray(cols) { c ->
            val body = report.rows.maxOfOrNull { r -> r.getOrNull(c)?.length ?: 0 } ?: 0
            val head = minOf(report.headers.getOrElse(c) { "" }.length, 18)
            (maxOf(body, head) + 2).coerceIn(8, 48)
        }

        // Style indekslari (styles.xml bilan mos): 0 oddiy, 1 sarlavha, 2 izoh, 3 jadval boshi,
        // 4 katak, 5 yakuniy qator, 6 yashil (K), 7 sariq (Kch), 8 qizil (Y), 9 kulrang (S)
        fun bodyStyle(value: String): Int = when {
            value == "K" || value.startsWith("K/") -> 6
            value == "Kch" || value.startsWith("Kch/") -> 7
            value == "Y" || value.startsWith("Y/") -> 8
            value == "S" || value.startsWith("S/") -> 9
            else -> 4
        }

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
            append("<sheetViews><sheetView workbookViewId=\"0\">")
            if (frozen > 0) {
                append("""<pane xSplit="$frozen" ySplit="$headerRow" topLeftCell="${toExcelColumnLetter(frozen)}$dataStart" activePane="bottomRight" state="frozen"/>""")
            } else {
                append("""<pane ySplit="$headerRow" topLeftCell="A$dataStart" activePane="bottomLeft" state="frozen"/>""")
            }
            append("</sheetView></sheetViews>")
            append("""<sheetFormatPr defaultRowHeight="15"/>""")
            append("<cols>")
            widths.forEachIndexed { i, w ->
                append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""")
            }
            append("</cols><sheetData>")

            append("""<row r="1" ht="24" customHeight="1"><c r="A1" s="1" t="s"><v>${intern(report.title)}</v></c></row>""")
            append("""<row r="2"><c r="A2" s="2" t="s"><v>${intern(report.subtitle)}</v></c></row>""")
            append("""<row r="$headerRow" ht="32" customHeight="1">""")
            report.headers.forEachIndexed { c, h ->
                append("""<c r="${toExcelColumnLetter(c)}$headerRow" s="3" t="s"><v>${intern(h)}</v></c>""")
            }
            append("</row>")

            report.rows.forEachIndexed { rIdx, row ->
                val rNum = dataStart + rIdx
                append("""<row r="$rNum">""")
                row.forEachIndexed { c, value ->
                    val ref = "${toExcelColumnLetter(c)}$rNum"
                    val style = bodyStyle(value)
                    if (numberRegex.matches(value) && value.length <= 15) {
                        append("""<c r="$ref" s="$style"><v>$value</v></c>""")
                    } else {
                        append("""<c r="$ref" s="$style" t="s"><v>${intern(value)}</v></c>""")
                    }
                }
                append("</row>")
            }

            val footerRow = dataStart + report.rows.size + 1
            append("""<row r="$footerRow" ht="20" customHeight="1"><c r="A$footerRow" s="5" t="s"><v>${intern(report.footerSummary)}</v></c></row>""")
            append("</sheetData>")
            if (report.rows.isNotEmpty()) {
                val lastDataRow = dataStart + report.rows.size - 1
                append("""<autoFilter ref="A$headerRow:${toExcelColumnLetter(cols - 1)}$lastDataRow"/>""")
            }
            append("</worksheet>")
        }

        val sharedStringsXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${sharedStrings.size}" uniqueCount="${sharedStrings.size}">""")
            sharedStrings.forEach { s ->
                val esc = s
                    .replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                    .replace("'", "&apos;")
                append("<si><t xml:space=\"preserve\">$esc</t></si>")
            }
            append("</sst>")
        }

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <fonts count="5">
                <font><sz val="11"/><color rgb="FF0F172A"/><name val="Calibri"/><family val="2"/></font>
                <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/><family val="2"/></font>
                <font><b/><sz val="15"/><color rgb="FF1E3A8A"/><name val="Calibri"/><family val="2"/></font>
                <font><sz val="10"/><color rgb="FF475569"/><name val="Calibri"/><family val="2"/></font>
                <font><b/><sz val="11"/><color rgb="FF1E3A8A"/><name val="Calibri"/><family val="2"/></font>
              </fonts>
              <fills count="8">
                <fill><patternFill patternType="none"/></fill>
                <fill><patternFill patternType="gray125"/></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FF1565C0"/><bgColor indexed="64"/></patternFill></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FFEFF6FF"/><bgColor indexed="64"/></patternFill></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FFDCFCE7"/><bgColor indexed="64"/></patternFill></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FFFEF3C7"/><bgColor indexed="64"/></patternFill></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FFFEE2E2"/><bgColor indexed="64"/></patternFill></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FFE2E8F0"/><bgColor indexed="64"/></patternFill></fill>
              </fills>
              <borders count="2">
                <border><left/><right/><top/><bottom/><diagonal/></border>
                <border><left style="thin"><color rgb="FFCBD5E1"/></left><right style="thin"><color rgb="FFCBD5E1"/></right><top style="thin"><color rgb="FFCBD5E1"/></top><bottom style="thin"><color rgb="FFCBD5E1"/></bottom><diagonal/></border>
              </borders>
              <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
              <cellXfs count="10">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
                <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1"/>
                <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
                <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
                <xf numFmtId="0" fontId="4" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
                <xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
                <xf numFmtId="0" fontId="0" fillId="5" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
                <xf numFmtId="0" fontId="0" fillId="6" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
                <xf numFmtId="0" fontId="0" fillId="7" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
              </cellXfs>
              <cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
            </styleSheet>"""

        val definedNames = if (report.rows.isNotEmpty()) {
            val lastDataRow = dataStart + report.rows.size - 1
            val filterRef = "Hisobot!\$A\$$headerRow:\$${toExcelColumnLetter(cols - 1)}\$$lastDataRow"
            "<definedNames><definedName name=\"_xlnm._FilterDatabase\" localSheetId=\"0\" hidden=\"1\">$filterRef</definedName></definedNames>"
        } else ""

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            fun addEntry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            addEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                  <Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>
                  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                </Types>""".trimIndent()
            )
            addEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>""".trimIndent()
            )
            addEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets><sheet name="Hisobot" sheetId="1" r:id="rId1"/></sheets>
                  $definedNames
                </workbook>""".trimIndent()
            )
            addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>
                  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
                </Relationships>""".trimIndent()
            )
            addEntry("xl/styles.xml", stylesXml)
            addEntry("xl/sharedStrings.xml", sharedStringsXml)
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }

        return outFile
    }

    fun toExcelColumnLetter(zeroBasedIndex: Int): String {
        var n = zeroBasedIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }
}
