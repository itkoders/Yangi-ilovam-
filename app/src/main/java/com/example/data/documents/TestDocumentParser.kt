package com.example.data.documents

import com.example.domain.model.QuestionType
import com.example.domain.model.TestQuestion
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.util.Locale
import java.util.zip.Inflater
import java.util.zip.ZipInputStream
import kotlin.math.abs

data class ParsedTestImportResult(
    val questions: List<TestQuestion>,
    val detectedFormatUz: String,
    val warnings: List<String> = emptyList(),
    val title: String? = null,
    val durationMinutes: Int? = null
)

/**
 * Pure-Kotlin multi-format test document parser supporting:
 * - PDF (.pdf): FlateDecode decompression, ToUnicode CMaps, BT/ET text operators & visual line sorting
 * - Excel (.xlsx, .xls XML/HTML/BIFF, .csv): sparse column references, rich sharedStrings, header mapping, RFC-4180 CSV
 * - Word (.docx, .doc XML/HTML/binary): paragraphs, line breaks, Word tables (<w:tbl>), bold/highlight answer detection
 * - Inline A) ... B) ... C) ... D) ... splitting, OCHIQ/OPEN questions, and end-of-document answer keys ("Javoblar: 1-A, 2-B...")
 */
object TestDocumentParser {

    private val VALID_OPTION_LETTERS = setOf("A", "B", "C", "D", "E")

    fun parseBytes(rawBytes: ByteArray, mimeOrName: String = ""): ParsedTestImportResult {
        if (rawBytes.isEmpty()) {
            return ParsedTestImportResult(emptyList(), "Bo'sh fayl", listOf("Fayl bo'sh."))
        }
        val lower = mimeOrName.lowercase(Locale.ROOT)
        tryParseEmbeddedHtmlTest(rawBytes, lower)?.let { return it }
        val hasPdfMagic = indexOfAscii(rawBytes, "%PDF-", limit = 1024) >= 0
        val isZipMagic = rawBytes.size >= 4 &&
            rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte() &&
            (rawBytes[2] == 0x03.toByte() || rawBytes[2] == 0x05.toByte())
        val isOle2Magic = rawBytes.size >= 8 &&
            rawBytes[0] == 0xD0.toByte() && rawBytes[1] == 0xCF.toByte() &&
            rawBytes[2] == 0x11.toByte() && rawBytes[3] == 0xE0.toByte() &&
            rawBytes[4] == 0xA1.toByte() && rawBytes[5] == 0xB1.toByte()

        if (hasPdfMagic || lower.endsWith(".pdf") || lower.contains("application/pdf")) {
            val lines = extractPdfLines(rawBytes)
            val qs = parseStructuredTextLines(lines)
            val warn = if (qs.isEmpty()) {
                listOf("PDF matn qatlami topilmadi (agar rasm-skaner PDF bo'lsa, matnli PDF yoki Word/Excel yuklang).")
            } else emptyList()
            return ParsedTestImportResult(qs, "PDF (.pdf)", warn)
        }

        if (isZipMagic) {
            val zipEntries = try {
                readZipEntries(rawBytes)
            } catch (e: IllegalArgumentException) {
                return ParsedTestImportResult(emptyList(), "ZIP arxiv", listOf(e.message ?: "ZIP arxivni o'qib bo'lmadi."))
            }
            val hasDocx = zipEntries.keys.any { it.equals("word/document.xml", ignoreCase = true) }
            val hasXlsx = zipEntries.keys.any {
                it.startsWith("xl/", ignoreCase = true) && it.endsWith(".xml", ignoreCase = true)
            }
            return when {
                hasDocx || (lower.endsWith(".docx") && !hasXlsx) -> {
                    val qs = parseDocxEntries(zipEntries)
                    ParsedTestImportResult(qs, "Word (.docx)")
                }
                hasXlsx || lower.endsWith(".xlsx") -> {
                    val qs = parseXlsxEntries(zipEntries)
                    ParsedTestImportResult(qs, "Excel (.xlsx)")
                }
                else -> {
                    val textEntries = zipEntries.entries
                        .filter { it.key.endsWith(".txt", true) || it.key.endsWith(".csv", true) }
                        .flatMap { parseCsvOrTextBytes(it.value).questions }
                    ParsedTestImportResult(textEntries, "ZIP arxiv")
                }
            }
        }

        if (isOle2Magic) {
            return parseLegacyOle2Binary(rawBytes, lower)
        }

        val textSample = decodeBestText(rawBytes, maxLen = 4096).trimStart()
        val textLower = textSample.lowercase(Locale.ROOT)
        return when {
            textLower.contains("schemas-microsoft-com:office:spreadsheet") ||
                (textLower.contains("<workbook") && textLower.contains("<worksheet")) -> {
                val rows = parseSpreadsheetMl2003Rows(rawBytes)
                val qs = rowsToQuestionsWithFallback(rows)
                ParsedTestImportResult(qs, "Excel XML (.xls)")
            }
            textLower.contains("<w:document") || textLower.contains("schemas.openxmlformats.org/wordprocessingml") ||
                textLower.contains("schemas.microsoft.com/office/word") -> {
                val qs = parseDocxXmlBytes(rawBytes)
                ParsedTestImportResult(qs, "Word XML (.doc/.xml)")
            }
            textLower.contains("<table") && textLower.contains("<tr") -> {
                val (rows, lines) = extractHtmlTableAndLines(decodeBestText(rawBytes))
                val fromRows = rowsToQuestions(rows)
                val qs = if (fromRows.isNotEmpty()) fromRows else parseStructuredTextLines(lines)
                val fmt = if (lower.endsWith(".doc") || lower.contains("msword")) "Word HTML (.doc)" else "Excel HTML (.xls)"
                ParsedTestImportResult(qs, fmt)
            }
            else -> parseCsvOrTextBytes(rawBytes)
        }
    }

    fun parseStream(input: InputStream, mimeOrName: String = ""): ParsedTestImportResult =
        parseBytes(input.readBytes(), mimeOrName)

    // ==================== ZIP / XML HELPERS ====================

    private class SimpleXmlPullReader(rawBytes: ByteArray) {
        companion object {
            const val START_DOCUMENT = 0
            const val END_DOCUMENT = 1
            const val START_TAG = 2
            const val END_TAG = 3
            const val TEXT = 4
        }

        private val xml: String = decodeXmlText(rawBytes)
        private val len: Int = xml.length
        private var pos: Int = 0
        private var pendingEndTag: String? = null
        private var currentAttrs: List<Pair<String, String>> = emptyList()

        var eventType: Int = START_DOCUMENT
            private set
        var name: String = ""
            private set
        var text: String = ""
            private set

        val attributeCount: Int
            get() = currentAttrs.size

        fun getAttributeName(index: Int): String = currentAttrs.getOrNull(index)?.first.orEmpty()
        fun getAttributeValue(index: Int): String = currentAttrs.getOrNull(index)?.second.orEmpty()

        init {
            next()
        }

        fun next(): Int {
            pendingEndTag?.let { selfClosedName ->
                pendingEndTag = null
                name = selfClosedName
                text = ""
                currentAttrs = emptyList()
                eventType = END_TAG
                return eventType
            }

            while (pos < len) {
                val ch = xml[pos]
                if (ch == '<') {
                    if (xml.startsWith("<!--", pos)) {
                        val end = xml.indexOf("-->", pos + 4)
                        pos = if (end >= 0) end + 3 else len
                        continue
                    }
                    if (xml.startsWith("<?", pos)) {
                        val end = xml.indexOf("?>", pos + 2)
                        pos = if (end >= 0) end + 2 else len
                        continue
                    }
                    if (xml.startsWith("<![CDATA[", pos)) {
                        val end = xml.indexOf("]]>", pos + 9)
                        val cdata = if (end >= 0) xml.substring(pos + 9, end) else xml.substring(pos + 9)
                        pos = if (end >= 0) end + 3 else len
                        name = ""
                        currentAttrs = emptyList()
                        text = cdata
                        eventType = TEXT
                        return eventType
                    }
                    if (xml.startsWith("<!", pos)) {
                        val end = xml.indexOf('>', pos + 2)
                        pos = if (end >= 0) end + 1 else len
                        continue
                    }
                    if (pos + 1 < len && xml[pos + 1] == '/') {
                        val end = xml.indexOf('>', pos + 2)
                        val tagName = if (end >= 0) xml.substring(pos + 2, end).trim() else ""
                        pos = if (end >= 0) end + 1 else len
                        name = tagName
                        text = ""
                        currentAttrs = emptyList()
                        eventType = END_TAG
                        return eventType
                    }

                    // Parse start tag <name attr="val" ...> or <name .../>
                    val tagEnd = findTagEnd(pos + 1)
                    val inner = if (tagEnd > pos + 1) xml.substring(pos + 1, tagEnd) else ""
                    val selfClosing = inner.endsWith('/')
                    val trimmedInner = (if (selfClosing) inner.dropLast(1) else inner).trim()
                    pos = if (tagEnd < len) tagEnd + 1 else len

                    var splitIdx = 0
                    while (splitIdx < trimmedInner.length && !trimmedInner[splitIdx].isWhitespace()) {
                        splitIdx++
                    }
                    val tagName = trimmedInner.substring(0, splitIdx)
                    val attrSection = trimmedInner.substring(splitIdx)
                    currentAttrs = parseAttributes(attrSection)
                    name = tagName
                    text = ""
                    eventType = START_TAG
                    if (selfClosing) {
                        pendingEndTag = tagName
                    }
                    return eventType
                } else {
                    val nextLt = xml.indexOf('<', pos)
                    val rawTxt = if (nextLt >= 0) xml.substring(pos, nextLt) else xml.substring(pos)
                    pos = if (nextLt >= 0) nextLt else len
                    if (rawTxt.isNotEmpty()) {
                        name = ""
                        currentAttrs = emptyList()
                        text = decodeXmlEntities(rawTxt)
                        eventType = TEXT
                        return eventType
                    }
                }
            }

            name = ""
            text = ""
            currentAttrs = emptyList()
            eventType = END_DOCUMENT
            return eventType
        }

        fun nextText(): String {
            if (eventType != START_TAG) return ""
            val sb = StringBuilder()
            var depth = 1
            while (depth > 0) {
                val ev = next()
                when (ev) {
                    END_DOCUMENT -> break
                    START_TAG -> depth++
                    END_TAG -> depth--
                    TEXT -> sb.append(text)
                }
            }
            return sb.toString()
        }

        private fun findTagEnd(startIdx: Int): Int {
            var i = startIdx
            var quote: Char? = null
            while (i < len) {
                val c = xml[i]
                if (quote != null) {
                    if (c == quote) quote = null
                } else {
                    if (c == '"' || c == '\'') quote = c
                    else if (c == '>') return i
                }
                i++
            }
            return len
        }

        private fun parseAttributes(raw: String): List<Pair<String, String>> {
            if (raw.isBlank()) return emptyList()
            val attrs = mutableListOf<Pair<String, String>>()
            var i = 0
            val n = raw.length
            while (i < n) {
                while (i < n && raw[i].isWhitespace()) i++
                if (i >= n) break
                val nameStart = i
                while (i < n && !raw[i].isWhitespace() && raw[i] != '=') i++
                val attrName = raw.substring(nameStart, i)
                while (i < n && raw[i].isWhitespace()) i++
                var attrVal = ""
                if (i < n && raw[i] == '=') {
                    i++
                    while (i < n && raw[i].isWhitespace()) i++
                    if (i < n && (raw[i] == '"' || raw[i] == '\'')) {
                        val q = raw[i++]
                        val vStart = i
                        while (i < n && raw[i] != q) i++
                        attrVal = decodeXmlEntities(raw.substring(vStart, i))
                        if (i < n && raw[i] == q) i++
                    } else {
                        val vStart = i
                        while (i < n && !raw[i].isWhitespace()) i++
                        attrVal = decodeXmlEntities(raw.substring(vStart, i))
                    }
                }
                if (attrName.isNotEmpty()) {
                    attrs += attrName to attrVal
                }
            }
            return attrs
        }

        private fun decodeXmlText(bytes: ByteArray): String {
            return when {
                bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                    String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
                bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                    String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
                else -> String(stripUtf8Bom(bytes), Charsets.UTF_8)
            }
        }

        private fun decodeXmlEntities(s: String): String {
            if (!s.contains('&')) return s
            val sb = StringBuilder(s.length)
            var i = 0
            while (i < s.length) {
                if (s[i] == '&') {
                    val semi = s.indexOf(';', i + 1)
                    if (semi > i + 1 && semi - i <= 12) {
                        val ent = s.substring(i + 1, semi)
                        val replacement = when {
                            ent == "amp" -> "&"
                            ent == "lt" -> "<"
                            ent == "gt" -> ">"
                            ent == "quot" -> "\""
                            ent == "apos" -> "'"
                            ent == "nbsp" -> " "
                            ent.startsWith("#x", ignoreCase = true) -> {
                                ent.substring(2).toIntOrNull(16)?.let { code ->
                                    runCatching { String(Character.toChars(code)) }.getOrNull()
                                }
                            }
                            ent.startsWith("#") -> {
                                ent.substring(1).toIntOrNull(10)?.let { code ->
                                    runCatching { String(Character.toChars(code)) }.getOrNull()
                                }
                            }
                            else -> null
                        }
                        if (replacement != null) {
                            sb.append(replacement)
                            i = semi + 1
                            continue
                        }
                    }
                }
                sb.append(s[i])
                i++
            }
            return sb.toString()
        }
    }

    private fun newXmlParser(bytes: ByteArray): SimpleXmlPullReader = SimpleXmlPullReader(bytes)

    // Zip bomb himoyasi: fayllar soni, bitta fayl va umumiy hajm chegaralangan
    private const val ZIP_MAX_ENTRIES = 2000
    private const val ZIP_MAX_ENTRY_BYTES = 10L * 1024 * 1024
    private const val ZIP_MAX_TOTAL_BYTES = 50L * 1024 * 1024

    private fun readZipEntries(bytes: ByteArray): Map<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        var total = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entries.size >= ZIP_MAX_ENTRIES) throw IllegalArgumentException("ZIP ichida fayllar juda ko'p.")
                if (!entry.isDirectory) {
                    val data = readBoundedBytes(zip, ZIP_MAX_ENTRY_BYTES)
                    total += data.size
                    if (total > ZIP_MAX_TOTAL_BYTES) throw IllegalArgumentException("ZIP arxivning ochilgan hajmi juda katta.")
                    entries[entry.name] = data
                }
                entry = zip.nextEntry
            }
        }
        return entries
    }

    private fun readBoundedBytes(input: java.io.InputStream, max: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var read = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            read += n
            if (read > max) throw IllegalArgumentException("ZIP ichidagi fayl juda katta.")
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    // ==================== EXCEL (.xlsx) PARSER ====================

    private fun parseXlsxEntries(entries: Map<String, ByteArray>): List<TestQuestion> {
        val byLower = entries.entries.associate { it.key.lowercase(Locale.ROOT) to it.value }
        val sharedStrings = byLower["xl/sharedstrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()

        val sheetTargets = resolveWorkbookSheetPaths(byLower)
        for (path in sheetTargets) {
            val sheetBytes = byLower[path.lowercase(Locale.ROOT)] ?: continue
            val rows = parseWorksheetRows(sheetBytes, sharedStrings)
            val parsed = rowsToQuestionsWithFallback(rows)
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
    }

    private fun resolveWorkbookSheetPaths(byLower: Map<String, ByteArray>): List<String> {
        val relsMap = mutableMapOf<String, String>()
        byLower["xl/_rels/workbook.xml.rels"]?.let { relBytes ->
            runCatching {
                val p = newXmlParser(relBytes)
                var event = p.eventType
                while (event != SimpleXmlPullReader.END_DOCUMENT) {
                    if (event == SimpleXmlPullReader.START_TAG && localTagName(p.name) == "relationship") {
                        val id = attrIgnoreCase(p, "Id")
                        val target = attrIgnoreCase(p, "Target").trimStart('/')
                        if (id.isNotBlank() && target.isNotBlank()) {
                            val normalized = if (target.startsWith("xl/", true)) target else "xl/$target"
                            relsMap[id] = normalized
                        }
                    }
                    event = p.next()
                }
            }
        }

        val ordered = mutableListOf<String>()
        byLower["xl/workbook.xml"]?.let { wbBytes ->
            runCatching {
                val p = newXmlParser(wbBytes)
                var event = p.eventType
                while (event != SimpleXmlPullReader.END_DOCUMENT) {
                    if (event == SimpleXmlPullReader.START_TAG && localTagName(p.name) == "sheet") {
                        val rId = attrIgnoreCase(p, "r:id").ifBlank { attrIgnoreCase(p, "id") }
                        relsMap[rId]?.let { ordered += it }
                    }
                    event = p.next()
                }
            }
        }

        val fallbackSheets = byLower.keys
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sortedBy { path ->
                Regex("(\\d+)\\.xml$").find(path)?.groupValues?.get(1)?.toIntOrNull() ?: 999
            }
        return (ordered + fallbackSheets).distinct()
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = newXmlParser(bytes)
        var inSi = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != SimpleXmlPullReader.END_DOCUMENT) {
            when (event) {
                SimpleXmlPullReader.START_TAG -> {
                    val tag = localTagName(parser.name)
                    if (tag == "si") {
                        inSi = true
                        current.clear()
                    } else if (inSi && tag == "t") {
                        current.append(parser.nextText())
                    }
                }
                SimpleXmlPullReader.END_TAG -> {
                    if (localTagName(parser.name) == "si" && inSi) {
                        result += current.toString()
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorksheetRows(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = newXmlParser(bytes)
        var rowCells = sortedMapOf<Int, String>()
        var nextAutoCol = 0
        var cellColIdx = 0
        var cellType = ""
        var inRow = false
        var inCell = false
        val inlineBuf = StringBuilder()

        var event = parser.eventType
        while (event != SimpleXmlPullReader.END_DOCUMENT) {
            when (event) {
                SimpleXmlPullReader.START_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "row" -> {
                            inRow = true
                            rowCells = sortedMapOf()
                            nextAutoCol = 0
                        }
                        "c" -> if (inRow) {
                            inCell = true
                            cellType = attrIgnoreCase(parser, "t")
                            val ref = attrIgnoreCase(parser, "r")
                            cellColIdx = if (ref.isNotBlank()) excelRefToColIndex(ref) else nextAutoCol
                            nextAutoCol = cellColIdx + 1
                            inlineBuf.clear()
                        }
                        "v" -> if (inRow && inCell) {
                            val raw = parser.nextText().trim()
                            val value = when (cellType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                                "b" -> if (raw == "1") "TRUE" else if (raw == "0") "FALSE" else raw
                                else -> cleanNumericCell(raw)
                            }
                            rowCells[cellColIdx] = value.trim()
                        }
                        "t" -> if (inRow && inCell && (cellType == "inlineStr" || cellType == "str")) {
                            inlineBuf.append(parser.nextText())
                        }
                    }
                }
                SimpleXmlPullReader.END_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "c" -> {
                            if (inRow && inCell && inlineBuf.isNotEmpty() && !rowCells.containsKey(cellColIdx)) {
                                rowCells[cellColIdx] = inlineBuf.toString().trim()
                            }
                            inCell = false
                        }
                        "row" -> if (inRow) {
                            if (rowCells.values.any { it.isNotBlank() }) {
                                val maxCol = rowCells.keys.maxOrNull() ?: 0
                                val dense = MutableList(maxCol + 1) { col -> rowCells[col].orEmpty() }
                                rows += dense
                            }
                            inRow = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun parseSpreadsheetMl2003Rows(bytes: ByteArray): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = newXmlParser(bytes)
        var rowCells = sortedMapOf<Int, String>()
        var inRow = false
        var nextCol = 0
        var activeCol = 0
        var event = parser.eventType
        while (event != SimpleXmlPullReader.END_DOCUMENT) {
            when (event) {
                SimpleXmlPullReader.START_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "row" -> {
                            inRow = true
                            rowCells = sortedMapOf()
                            nextCol = 0
                        }
                        "cell" -> if (inRow) {
                            val explicitIdx = attrIgnoreCase(parser, "ss:Index")
                                .ifBlank { attrIgnoreCase(parser, "Index") }
                                .toIntOrNull()
                            activeCol = if (explicitIdx != null && explicitIdx >= 1) explicitIdx - 1 else nextCol
                            nextCol = activeCol + 1
                        }
                        "data" -> if (inRow) {
                            val text = parser.nextText().trim()
                            if (text.isNotEmpty()) {
                                rowCells[activeCol] = cleanNumericCell(text)
                            }
                        }
                    }
                }
                SimpleXmlPullReader.END_TAG -> {
                    if (localTagName(parser.name) == "row" && inRow) {
                        if (rowCells.values.any { it.isNotBlank() }) {
                            val maxCol = rowCells.keys.maxOrNull() ?: 0
                            rows += MutableList(maxCol + 1) { col -> rowCells[col].orEmpty() }
                        }
                        inRow = false
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    // ==================== WORD (.docx) PARSER ====================

    private fun parseDocxEntries(entries: Map<String, ByteArray>): List<TestQuestion> {
        val byLower = entries.entries.associate { it.key.lowercase(Locale.ROOT) to it.value }
        val docBytes = byLower["word/document.xml"] ?: return emptyList()
        return parseDocxXmlBytes(docBytes)
    }

    private data class DocxParagraph(
        val text: String,
        val hasHighlightOrBold: Boolean,
        val boldParts: List<String>
    )

    private sealed interface DocxBlock {
        data class Para(val p: DocxParagraph) : DocxBlock
        data class Table(val rows: List<List<String>>) : DocxBlock
    }

    private fun parseDocxXmlBytes(xmlBytes: ByteArray): List<TestQuestion> {
        val parser = newXmlParser(xmlBytes)
        val bodyBlocks = mutableListOf<DocxBlock>()

        var tableDepth = 0
        var currentTableRows = mutableListOf<List<String>>()
        var currentRowCells = mutableListOf<String>()
        var currentCellParagraphs = mutableListOf<String>()

        var inP = false
        var inR = false
        var inRPr = false
        var runIsMarked = false
        val pText = StringBuilder()
        val runText = StringBuilder()
        val markedParts = mutableListOf<String>()
        var pHasMarked = false

        fun finishRun() {
            if (runText.isNotEmpty()) {
                val txt = runText.toString()
                pText.append(txt)
                if (runIsMarked && txt.trim().isNotEmpty()) {
                    pHasMarked = true
                    markedParts += txt.trim()
                }
                runText.clear()
            }
            runIsMarked = false
        }

        fun emitParagraph() {
            finishRun()
            val cleaned = pText.toString().replace(Regex("[\\t ]+"), " ").trim()
            if (cleaned.isNotBlank()) {
                if (tableDepth > 0) {
                    currentCellParagraphs += cleaned
                } else {
                    bodyBlocks += DocxBlock.Para(DocxParagraph(cleaned, pHasMarked, markedParts.toList()))
                }
            }
            pText.clear()
            markedParts.clear()
            pHasMarked = false
            inP = false
        }

        var event = parser.eventType
        while (event != SimpleXmlPullReader.END_DOCUMENT) {
            when (event) {
                SimpleXmlPullReader.START_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "tbl" -> {
                            tableDepth++
                            if (tableDepth == 1) currentTableRows = mutableListOf()
                        }
                        "tr" -> if (tableDepth == 1) {
                            currentRowCells = mutableListOf()
                        }
                        "tc" -> if (tableDepth == 1) {
                            currentCellParagraphs = mutableListOf()
                        }
                        "p" -> {
                            inP = true
                            pText.clear()
                            markedParts.clear()
                            pHasMarked = false
                        }
                        "r" -> if (inP) {
                            inR = true
                            runIsMarked = false
                            runText.clear()
                        }
                        "rpr" -> if (inR) {
                            inRPr = true
                        }
                        "b", "u" -> if (inRPr) {
                            val v = attrIgnoreCase(parser, "w:val").ifBlank { attrIgnoreCase(parser, "val") }
                            if (!v.equals("0", true) && !v.equals("false", true) && !v.equals("none", true)) {
                                runIsMarked = true
                            }
                        }
                        "highlight" -> if (inRPr) {
                            val v = attrIgnoreCase(parser, "w:val").ifBlank { attrIgnoreCase(parser, "val") }
                            if (!v.equals("none", true)) {
                                runIsMarked = true
                            }
                        }
                        "color" -> if (inRPr) {
                            val v = attrIgnoreCase(parser, "w:val").ifBlank { attrIgnoreCase(parser, "val") }
                            if (v.isNotBlank() && !v.equals("auto", true) && v != "000000" && v != "000") {
                                runIsMarked = true
                            }
                        }
                        "t" -> if (inP) {
                            runText.append(parser.nextText())
                        }
                        "tab" -> if (inP) {
                            runText.append(' ')
                        }
                        "br", "cr" -> if (inP) {
                            emitParagraph()
                            inP = true
                        }
                    }
                }
                SimpleXmlPullReader.END_TAG -> {
                    val tag = localTagName(parser.name)
                    when (tag) {
                        "rpr" -> inRPr = false
                        "r" -> if (inR) {
                            finishRun()
                            inR = false
                        }
                        "p" -> if (inP) {
                            emitParagraph()
                        }
                        "tc" -> if (tableDepth == 1) {
                            currentRowCells += currentCellParagraphs.joinToString("\n").trim()
                        }
                        "tr" -> if (tableDepth == 1) {
                            if (currentRowCells.any { it.isNotBlank() }) {
                                currentTableRows += currentRowCells.toList()
                            }
                        }
                        "tbl" -> {
                            if (tableDepth == 1 && currentTableRows.isNotEmpty()) {
                                bodyBlocks += DocxBlock.Table(currentTableRows.toList())
                            }
                            tableDepth = (tableDepth - 1).coerceAtLeast(0)
                        }
                    }
                }
            }
            event = parser.next()
        }

        val combined = mutableListOf<TestQuestion>()
        val pendingLines = mutableListOf<String>()

        fun flushPendingLines() {
            if (pendingLines.isNotEmpty()) {
                combined += parseStructuredTextLines(pendingLines)
                pendingLines.clear()
            }
        }

        bodyBlocks.forEach { block ->
            when (block) {
                is DocxBlock.Para -> {
                    val p = block.p
                    p.text.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { line ->
                        val isSingleOptionLine = line.matches(Regex("^\\(?[A-Ea-e]\\)?[).:\\-]\\s+.*"))
                        val hasStarAlready = line.startsWith("*") || line.startsWith("+") || line.startsWith("✓")
                        val boldMatchesOption = p.hasHighlightOrBold && p.boldParts.any { bp ->
                            bp.length >= 2 && (line.contains(bp) || bp.contains(line))
                        }
                        pendingLines += if (isSingleOptionLine && !hasStarAlready && boldMatchesOption) {
                            "*$line"
                        } else {
                            line
                        }
                    }
                }
                is DocxBlock.Table -> {
                    val fromTbl = rowsToQuestions(block.rows)
                    if (fromTbl.isNotEmpty()) {
                        flushPendingLines()
                        combined += fromTbl
                    } else {
                        block.rows.forEach { row ->
                            row.forEach { cell ->
                                cell.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { pendingLines += it }
                            }
                        }
                    }
                }
            }
        }
        flushPendingLines()
        return renumberQuestions(combined)
    }

    // ==================== LEGACY BINARY (.doc / .xls) ====================

    private fun parseLegacyOle2Binary(rawBytes: ByteArray, lowerName: String): ParsedTestImportResult {
        val textRuns = extractPrintableBinaryRuns(rawBytes)
        val lines = textRuns
            .flatMap { it.lines() }
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.length >= 2 && !it.startsWith("Root Entry") && !it.startsWith("Microsoft") }

        val qs = parseStructuredTextLines(lines)
        val fmt = if (lowerName.endsWith(".xls") || lowerName.contains("excel")) "Excel (.xls)" else "Word (.doc)"
        val warn = if (qs.isEmpty()) {
            listOf("Eski ikkilik $fmt formatida matn o'qilmadi. Faylni .docx/.xlsx yoki .pdf formatda saqlab ko'ring.")
        } else emptyList()
        return ParsedTestImportResult(qs, fmt, warn)
    }

    private fun extractPrintableBinaryRuns(bytes: ByteArray): List<String> {
        val runs = mutableListOf<String>()
        // Extract UTF-16LE runs (used by Word .doc and Excel BIFF8)
        val utf16Buf = StringBuilder()
        var i = 0
        while (i + 1 < bytes.size) {
            val code = (bytes[i].toInt() and 0xFF) or ((bytes[i + 1].toInt() and 0xFF) shl 8)
            val isPrintable = code == 0x09 || code == 0x0A || code == 0x0D ||
                code in 0x0020..0x007E ||
                code in 0x00A0..0x024F || // Latin extended (Uzbek)
                code in 0x0400..0x04FF || // Cyrillic
                code == 0x2018 || code == 0x2019 || code == 0x02BB || code == 0x02BC || code == 0x2713
            if (isPrintable) {
                utf16Buf.append(if (code == 0x0D) '\n' else code.toChar())
                i += 2
            } else {
                if (utf16Buf.length >= 4) {
                    runs += utf16Buf.toString()
                }
                utf16Buf.clear()
                i += 1
            }
        }
        if (utf16Buf.length >= 4) runs += utf16Buf.toString()

        // Also extract single-byte ASCII/CP1251 fallback if UTF-16 yielded very little
        if (runs.sumOf { it.length } < 80) {
            val asciiBuf = StringBuilder()
            for (b in bytes) {
                val u = b.toInt() and 0xFF
                val ok = u == 0x0A || u == 0x0D || u == 0x09 || u in 0x20..0x7E
                if (ok) {
                    asciiBuf.append(if (u == 0x0D) '\n' else u.toChar())
                } else {
                    if (asciiBuf.length >= 5) runs += asciiBuf.toString()
                    asciiBuf.clear()
                }
            }
            if (asciiBuf.length >= 5) runs += asciiBuf.toString()
        }
        return runs
    }

    // ==================== HTML TABLE (.xls / .doc HTML export) ====================

    private fun extractHtmlTableAndLines(html: String): Pair<List<List<String>>, List<String>> {
        val noScripts = html
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
        val rows = mutableListOf<List<String>>()
        val trRegex = Regex("(?is)<tr[^>]*>(.*?)</tr>")
        val tdRegex = Regex("(?is)<t[dh][^>]*>(.*?)</t[dh]>")
        for (trMatch in trRegex.findAll(noScripts)) {
            val cells = tdRegex.findAll(trMatch.groupValues[1])
                .map { decodeHtmlEntities(stripTags(it.groupValues[1])).trim() }
                .toList()
            if (cells.any { it.isNotBlank() }) rows += cells
        }
        val plain = decodeHtmlEntities(
            noScripts
                .replace(Regex("(?i)<br\\s*/?>"), "\n")
                .replace(Regex("(?i)</(p|div|li|tr|h[1-6])>"), "\n")
                .replace(Regex("<[^>]+>"), " ")
        )
        val lines = plain.lines().map { it.replace(Regex("[ \\t]+"), " ").trim() }.filter { it.isNotBlank() }
        return rows to lines
    }

    private fun stripTags(raw: String): String =
        raw.replace(Regex("(?i)<br\\s*/?>"), " ").replace(Regex("<[^>]+>"), " ")

    private fun decodeHtmlEntities(s: String): String = s
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")

    // ==================== PDF TEXT EXTRACTOR ====================

    private data class PdfTextPiece(
        val pageIndex: Int,
        val y: Float,
        val x: Float,
        val text: String
    )

    private data class PdfCMap(
        val charMap: Map<Int, String>,
        val codeByteLength: Int
    )

    internal fun extractPdfLines(pdfBytes: ByteArray): List<String> {
        val rawLatin = String(pdfBytes, Charsets.ISO_8859_1)

        // 1. Parse all indirect objects (N 0 obj ... endobj) and decompress streams
        val objectDicts = mutableMapOf<Int, String>()
        val decompressedStreams = mutableMapOf<Int, ByteArray>()
        val orderedStreamBytes = mutableListOf<Pair<String, ByteArray>>()

        val objRegex = Regex("(?s)(\\d+)\\s+(\\d+)\\s+obj\\b(.*?)\\bendobj")
        for (match in objRegex.findAll(rawLatin)) {
            val objNum = match.groupValues[1].toIntOrNull() ?: continue
            val bodyStartInFile = match.range.first + match.groupValues[1].length + 1 + match.groupValues[2].length + 1 + 4
            val bodyStr = match.groupValues[3]
            val streamIdxRel = bodyStr.indexOf("stream")
            if (streamIdxRel >= 0) {
                val dictPart = bodyStr.substring(0, streamIdxRel)
                objectDicts[objNum] = dictPart
                var dataStart = match.groups[3]!!.range.first + streamIdxRel + 6
                if (dataStart < pdfBytes.size && pdfBytes[dataStart] == 0x0D.toByte()) dataStart++
                if (dataStart < pdfBytes.size && pdfBytes[dataStart] == 0x0A.toByte()) dataStart++
                val endStreamIdxRel = bodyStr.lastIndexOf("endstream")
                if (endStreamIdxRel > streamIdxRel) {
                    var dataEnd = match.groups[3]!!.range.first + endStreamIdxRel
                    while (dataEnd > dataStart && (pdfBytes[dataEnd - 1] == 0x0A.toByte() || pdfBytes[dataEnd - 1] == 0x0D.toByte())) {
                        dataEnd--
                    }
                    if (dataEnd > dataStart) {
                        val slice = pdfBytes.copyOfRange(dataStart, dataEnd)
                        val decoded = decodePdfStream(slice, dictPart)
                        decompressedStreams[objNum] = decoded
                        orderedStreamBytes += dictPart to decoded
                    }
                }
            } else {
                objectDicts[objNum] = bodyStr
            }
            @Suppress("UNUSED_VARIABLE")
            val unused = bodyStartInFile
        }

        // Fallback if PDF lacked standard `obj ... endobj` boundaries around streams
        if (orderedStreamBytes.isEmpty()) {
            var cursor = 0
            while (cursor < pdfBytes.size) {
                val sPos = indexOfAscii(pdfBytes, "stream", from = cursor)
                if (sPos < 0) break
                val ePos = indexOfAscii(pdfBytes, "endstream", from = sPos + 6)
                if (ePos < 0) break
                var ds = sPos + 6
                if (ds < pdfBytes.size && pdfBytes[ds] == 0x0D.toByte()) ds++
                if (ds < pdfBytes.size && pdfBytes[ds] == 0x0A.toByte()) ds++
                var de = ePos
                while (de > ds && (pdfBytes[de - 1] == 0x0A.toByte() || pdfBytes[de - 1] == 0x0D.toByte())) de--
                val dictLookback = String(pdfBytes, (sPos - 400).coerceAtLeast(0), (sPos - (sPos - 400).coerceAtLeast(0)), Charsets.ISO_8859_1)
                if (de > ds) {
                    orderedStreamBytes += dictLookback to decodePdfStream(pdfBytes.copyOfRange(ds, de), dictLookback)
                }
                cursor = ePos + 9
            }
        }

        // 2. Parse ToUnicode CMaps and Font mappings
        val cmapsByObj = mutableMapOf<Int, PdfCMap>()
        decompressedStreams.forEach { (objNum, bytes) ->
            val asStr = String(bytes, Charsets.ISO_8859_1)
            if (asStr.contains("beginbfchar") || asStr.contains("beginbfrange")) {
                cmapsByObj[objNum] = parseToUnicodeCMap(asStr)
            }
        }
        val fontToCmap = mutableMapOf<String, PdfCMap>()
        val allCMaps = cmapsByObj.values.toList()
        val fontRefRegex = Regex("/([A-Za-z0-9_+.-]+)\\s+(\\d+)\\s+\\d+\\s+R")
        objectDicts.values.forEach { dict ->
            if (dict.contains("/Font")) {
                for (m in fontRefRegex.findAll(dict)) {
                    val fontName = m.groupValues[1]
                    val fontObj = m.groupValues[2].toIntOrNull() ?: continue
                    val fontDict = objectDicts[fontObj].orEmpty()
                    val tuMatch = Regex("/ToUnicode\\s+(\\d+)\\s+\\d+\\s+R").find(fontDict)
                    val tuObj = tuMatch?.groupValues?.get(1)?.toIntOrNull()
                    val cmap = tuObj?.let { cmapsByObj[it] }
                    if (cmap != null) fontToCmap[fontName] = cmap
                }
            }
        }
        val mergedFallbackCMap = if (allCMaps.size == 1) allCMaps.first() else null

        // 3. Extract positioned text pieces from page content streams
        val pieces = mutableListOf<PdfTextPiece>()
        var pageCounter = 0
        orderedStreamBytes.forEach { (_, streamBytes) ->
            val content = String(streamBytes, Charsets.ISO_8859_1)
            if (content.contains("BT") && (content.contains("Tj") || content.contains("TJ") || content.contains("'"))) {
                val pagePieces = parsePdfContentStream(content, pageCounter, fontToCmap, mergedFallbackCMap)
                if (pagePieces.isNotEmpty()) {
                    pieces += pagePieces
                    pageCounter++
                }
            }
        }

        if (pieces.isEmpty()) return emptyList()

        // 4. Sort pieces by page -> visual top-to-bottom Y (PDF Y increases upward, so descending Y!) -> X
        val lines = mutableListOf<String>()
        pieces.groupBy { it.pageIndex }.toSortedMap().values.forEach { pagePieces ->
            val sortedY = pagePieces.sortedWith(compareByDescending<PdfTextPiece> { it.y }.thenBy { it.x })
            val visualRows = mutableListOf<MutableList<PdfTextPiece>>()
            for (piece in sortedY) {
                val lastRow = visualRows.lastOrNull()
                if (lastRow != null && abs(lastRow.first().y - piece.y) <= 4.0f) {
                    lastRow += piece
                } else {
                    visualRows += mutableListOf(piece)
                }
            }
            for (row in visualRows) {
                val ordered = row.sortedBy { it.x }
                val sb = StringBuilder()
                var prevX = Float.NaN
                for (p in ordered) {
                    val clean = p.text
                    if (clean.isEmpty()) continue
                    if (!prevX.isNaN() && (p.x - prevX) > 1.5f && !sb.endsWith(" ") && !clean.startsWith(" ")) {
                        sb.append(' ')
                    }
                    sb.append(clean)
                    prevX = p.x + clean.length * 3.8f
                }
                val finalLine = sb.toString().replace(Regex("[ \\t]+"), " ").trim()
                if (finalLine.isNotBlank()) {
                    lines += finalLine
                }
            }
        }
        return lines
    }

    private fun decodePdfStream(slice: ByteArray, dictHint: String): ByteArray {
        val hexDecoded = if (dictHint.contains("/ASCIIHexDecode")) {
            decodeAsciiHex(slice)
        } else {
            slice
        }
        val shouldInflate = dictHint.contains("/FlateDecode") || dictHint.contains("/Fl ") ||
            (hexDecoded.size >= 2 && (hexDecoded[0].toInt() and 0xFF) == 0x78)
        if (!shouldInflate) return hexDecoded

        return tryInflate(hexDecoded, nowrap = false)
            ?: tryInflate(hexDecoded, nowrap = true)
            ?: hexDecoded
    }

    private fun tryInflate(data: ByteArray, nowrap: Boolean): ByteArray? = runCatching {
        val inflater = Inflater(nowrap)
        inflater.setInput(data)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        while (!inflater.finished()) {
            val count = inflater.inflate(buf)
            if (count == 0) {
                if (inflater.needsInput() || inflater.needsDictionary()) break
            } else {
                out.write(buf, 0, count)
            }
        }
        inflater.end()
        out.toByteArray().takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun decodeAsciiHex(slice: ByteArray): ByteArray {
        val hex = String(slice, Charsets.ISO_8859_1).replace(Regex("[^0-9A-Fa-f]"), "")
        val out = ByteArrayOutputStream()
        var i = 0
        while (i + 1 < hex.length) {
            out.write(hex.substring(i, i + 2).toInt(16))
            i += 2
        }
        return out.toByteArray()
    }

    private fun parseToUnicodeCMap(cmapStr: String): PdfCMap {
        val map = mutableMapOf<Int, String>()
        var codeByteLen = 2

        val bfCharBlock = Regex("(?s)beginbfchar(.*?)endbfchar")
        val bfCharEntry = Regex("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>")
        for (blk in bfCharBlock.findAll(cmapStr)) {
            for (m in bfCharEntry.findAll(blk.groupValues[1])) {
                val srcHex = m.groupValues[1]
                val dstHex = m.groupValues[2]
                if (srcHex.length <= 2) codeByteLen = 1
                val code = srcHex.toIntOrNull(16) ?: continue
                map[code] = hexToUtf16BeString(dstHex)
            }
        }

        val bfRangeBlock = Regex("(?s)beginbfrange(.*?)endbfrange")
        val rangeScalar = Regex("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>")
        val rangeArray = Regex("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>\\s*\\[(.*?)\\]")
        for (blk in bfRangeBlock.findAll(cmapStr)) {
            val body = blk.groupValues[1]
            for (m in rangeScalar.findAll(body)) {
                val startHex = m.groupValues[1]
                if (startHex.length <= 2) codeByteLen = 1
                val start = startHex.toIntOrNull(16) ?: continue
                val end = m.groupValues[2].toIntOrNull(16) ?: continue
                var dst = m.groupValues[3].toIntOrNull(16) ?: continue
                for (c in start..end.coerceAtMost(start + 1024)) {
                    map[c] = String(Character.toChars(dst))
                    dst++
                }
            }
            for (m in rangeArray.findAll(body)) {
                val start = m.groupValues[1].toIntOrNull(16) ?: continue
                val end = m.groupValues[2].toIntOrNull(16) ?: continue
                val items = Regex("<([0-9A-Fa-f]+)>").findAll(m.groupValues[3]).map { it.groupValues[1] }.toList()
                for ((offset, dstHex) in items.withIndex()) {
                    val code = start + offset
                    if (code <= end) map[code] = hexToUtf16BeString(dstHex)
                }
            }
        }
        return PdfCMap(map, codeByteLen)
    }

    private fun hexToUtf16BeString(hex: String): String {
        val padded = if (hex.length % 2 == 1) "0$hex" else hex
        val bytes = ByteArray(padded.length / 2) { idx ->
            padded.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
        return if (bytes.size >= 2) {
            String(bytes, Charsets.UTF_16BE)
        } else {
            String(bytes, Charsets.ISO_8859_1)
        }
    }

    private fun parsePdfContentStream(
        content: String,
        pageIndex: Int,
        fontToCmap: Map<String, PdfCMap>,
        fallbackCMap: PdfCMap?
    ): List<PdfTextPiece> {
        val result = mutableListOf<PdfTextPiece>()
        var inText = false
        var tmX = 0f
        var tmY = 800f
        var lineX = 0f
        var lineY = 800f
        var leading = 14f
        var activeFontName = ""
        val numStack = mutableListOf<Float>()
        val strStack = mutableListOf<String>()
        var idx = 0
        val n = content.length

        fun activeCMap(): PdfCMap? = fontToCmap[activeFontName] ?: fallbackCMap

        fun emitPiece(txt: String) {
            if (txt.isEmpty()) return
            result += PdfTextPiece(pageIndex, tmY, tmX, txt)
            tmX += txt.length * 4.2f
        }

        while (idx < n) {
            val ch = content[idx]
            when {
                ch.isWhitespace() -> idx++
                ch == '%' -> {
                    while (idx < n && content[idx] != '\n' && content[idx] != '\r') idx++
                }
                ch == '(' -> {
                    val (decoded, nextIdx) = readPdfLiteralString(content, idx)
                    strStack += decoded
                    idx = nextIdx
                }
                ch == '<' && idx + 1 < n && content[idx + 1] != '<' -> {
                    val end = content.indexOf('>', idx + 1)
                    if (end < 0) {
                        idx++
                    } else {
                        val hex = content.substring(idx + 1, end).replace(Regex("\\s+"), "")
                        strStack += decodePdfHexString(hex, activeCMap())
                        idx = end + 1
                    }
                }
                ch == '<' && idx + 1 < n && content[idx + 1] == '<' -> {
                    idx += 2
                }
                ch == '>' && idx + 1 < n && content[idx + 1] == '>' -> {
                    idx += 2
                }
                ch == '[' -> {
                    val (tjText, nextIdx) = readPdfTjArray(content, idx, activeCMap())
                    strStack += tjText
                    idx = nextIdx
                }
                ch == '/' -> {
                    val start = idx + 1
                    var end = start
                    while (end < n && !content[end].isWhitespace() && content[end] !in "()<>[]{}/%") end++
                    activeFontName = content.substring(start, end)
                    idx = end
                }
                ch.isDigit() || ch == '-' || ch == '+' || ch == '.' -> {
                    val start = idx
                    var end = idx + 1
                    while (end < n && (content[end].isDigit() || content[end] == '.')) end++
                    content.substring(start, end).toFloatOrNull()?.let { numStack += it }
                    idx = end
                }
                else -> {
                    val start = idx
                    var end = idx
                    while (end < n && !content[end].isWhitespace() && content[end] !in "()<>[]{}/%") end++
                    val op = content.substring(start, end)
                    idx = end
                    when (op) {
                        "BT" -> {
                            inText = true
                            tmX = 0f; tmY = 800f; lineX = 0f; lineY = 800f
                            numStack.clear(); strStack.clear()
                        }
                        "ET" -> {
                            inText = false
                            numStack.clear(); strStack.clear()
                        }
                        "Tf" -> {
                            numStack.clear()
                        }
                        "TL" -> {
                            numStack.lastOrNull()?.let { if (it > 0f) leading = it }
                            numStack.clear()
                        }
                        "Td" -> if (inText && numStack.size >= 2) {
                            val ty = numStack.removeAt(numStack.lastIndex)
                            val tx = numStack.removeAt(numStack.lastIndex)
                            lineX += tx
                            lineY += ty
                            tmX = lineX
                            tmY = lineY
                            numStack.clear()
                        }
                        "TD" -> if (inText && numStack.size >= 2) {
                            val ty = numStack.removeAt(numStack.lastIndex)
                            val tx = numStack.removeAt(numStack.lastIndex)
                            leading = -ty
                            lineX += tx
                            lineY += ty
                            tmX = lineX
                            tmY = lineY
                            numStack.clear()
                        }
                        "Tm" -> if (inText && numStack.size >= 6) {
                            val f = numStack[numStack.lastIndex]
                            val e = numStack[numStack.lastIndex - 1]
                            lineX = e; lineY = f; tmX = e; tmY = f
                            numStack.clear()
                        }
                        "T*" -> if (inText) {
                            lineY -= leading
                            tmX = lineX
                            tmY = lineY
                            numStack.clear()
                        }
                        "Tj", "TJ" -> if (inText && strStack.isNotEmpty()) {
                            emitPiece(strStack.removeAt(strStack.lastIndex))
                            numStack.clear()
                        }
                        "'", "\"" -> if (inText && strStack.isNotEmpty()) {
                            lineY -= leading
                            tmX = lineX
                            tmY = lineY
                            emitPiece(strStack.removeAt(strStack.lastIndex))
                            numStack.clear()
                        }
                        else -> numStack.clear()
                    }
                }
            }
        }
        return result
    }

    private fun readPdfLiteralString(content: String, startIdx: Int): Pair<String, Int> {
        val out = ByteArrayOutputStream()
        var i = startIdx + 1
        var depth = 1
        val n = content.length
        while (i < n && depth > 0) {
            val c = content[i]
            when (c) {
                '\\' -> {
                    i++
                    if (i >= n) break
                    when (val esc = content[i]) {
                        'n' -> { out.write('\n'.code); i++ }
                        'r' -> { out.write('\r'.code); i++ }
                        't' -> { out.write('\t'.code); i++ }
                        'b' -> { out.write('\b'.code); i++ }
                        'f' -> { out.write(0x0C); i++ }
                        '(', ')', '\\' -> { out.write(esc.code); i++ }
                        '\r' -> {
                            i++
                            if (i < n && content[i] == '\n') i++
                        }
                        '\n' -> i++
                        in '0'..'7' -> {
                            var oct = "$esc"
                            i++
                            repeat(2) {
                                if (i < n && content[i] in '0'..'7') {
                                    oct += content[i]
                                    i++
                                }
                            }
                            out.write(oct.toInt(8))
                        }
                        else -> { out.write(esc.code); i++ }
                    }
                }
                '(' -> {
                    depth++
                    out.write('('.code)
                    i++
                }
                ')' -> {
                    depth--
                    if (depth > 0) out.write(')'.code)
                    i++
                }
                else -> {
                    out.write(c.code and 0xFF)
                    i++
                }
            }
        }
        val raw = out.toByteArray()
        val decoded = if (raw.size >= 2 && raw[0] == 0xFE.toByte() && raw[1] == 0xFF.toByte()) {
            String(raw, 2, raw.size - 2, Charsets.UTF_16BE)
        } else {
            val asUtf8 = String(raw, Charsets.UTF_8)
            if (asUtf8.contains('\uFFFD')) String(raw, Charsets.ISO_8859_1) else asUtf8
        }
        return decoded to i
    }

    private fun readPdfTjArray(content: String, startIdx: Int, cmap: PdfCMap?): Pair<String, Int> {
        val sb = StringBuilder()
        var i = startIdx + 1
        val n = content.length
        while (i < n) {
            val ch = content[i]
            when {
                ch == ']' -> {
                    i++
                    break
                }
                ch.isWhitespace() -> i++
                ch == '(' -> {
                    val (lit, nextIdx) = readPdfLiteralString(content, i)
                    sb.append(lit)
                    i = nextIdx
                }
                ch == '<' -> {
                    val end = content.indexOf('>', i + 1)
                    if (end < 0) {
                        i++
                    } else {
                        val hex = content.substring(i + 1, end).replace(Regex("\\s+"), "")
                        sb.append(decodePdfHexString(hex, cmap))
                        i = end + 1
                    }
                }
                ch == '-' || ch == '+' || ch.isDigit() || ch == '.' -> {
                    val s = i
                    var e = i + 1
                    while (e < n && (content[e].isDigit() || content[e] == '.')) e++
                    val kern = content.substring(s, e).toFloatOrNull() ?: 0f
                    if (kern <= -140f && sb.isNotEmpty() && !sb.endsWith(" ")) {
                        sb.append(' ')
                    }
                    i = e
                }
                else -> i++
            }
        }
        return sb.toString() to i
    }

    private fun decodePdfHexString(hex: String, cmap: PdfCMap?): String {
        if (hex.isEmpty()) return ""
        val clean = if (hex.length % 2 == 1) "${hex}0" else hex
        if (clean.startsWith("FEFF", ignoreCase = true) && clean.length >= 4) {
            return hexToUtf16BeString(clean.substring(4))
        }
        if (cmap != null && cmap.charMap.isNotEmpty()) {
            val step = if (cmap.codeByteLength == 1 && clean.length % 2 == 0) 2 else if (clean.length % 4 == 0) 4 else 2
            val out = StringBuilder()
            var i = 0
            var matched = false
            while (i + step <= clean.length) {
                val code = clean.substring(i, i + step).toIntOrNull(16) ?: 0
                val mapped = cmap.charMap[code]
                if (mapped != null) {
                    out.append(mapped)
                    matched = true
                } else {
                    out.append(code.toChar())
                }
                i += step
            }
            if (matched) return out.toString()
        }
        val bytes = ByteArray(clean.length / 2) { idx ->
            clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
        val utf8 = String(bytes, Charsets.UTF_8)
        return if (!utf8.contains('\uFFFD')) utf8 else String(bytes, Charsets.ISO_8859_1)
    }

    // ==================== CSV / STRUCTURED TEXT ====================

    /**
     * HTML test fayli: sahifa ichidagi `const questions=[...]` (yoki `savollar`) massividan savollarni oladi.
     * - opts bor va javob harf/indeks/variant matni bo'lsa: yopiq test (javob kaliti HTML'dan olinadi).
     * - opts yo'q yoki type "open"/"ochiq" bo'lsa: yozma (ochiq) savol, to'g'ri javob matni kalit sifatida olinadi.
     * Bir nechta to'g'ri javob ";" yoki "|" bilan yozilsa, server ularning birortasini qabul qiladi.
     */
    // Ixcham format: ["savol", ["A", "B", "C", "D"], to'g'ri_indeks]
    private fun compactQuestionToObject(a: org.json.JSONArray): org.json.JSONObject? {
        if (a.length() < 3) return null
        val opts = a.optJSONArray(1) ?: return null
        return org.json.JSONObject().put("q", a.optString(0)).put("opts", opts).put("a", a.opt(2))
    }

    private fun tryParseEmbeddedHtmlTest(rawBytes: ByteArray, lowerName: String): ParsedTestImportResult? {
        val isHtmlName = lowerName.contains(".html") || lowerName.contains(".htm") || lowerName.contains("text/html")
        val text = decodeBestText(rawBytes)
        if (!isHtmlName && !text.contains("<html", ignoreCase = true)) return null
        val match = Regex("(?:const|let|var)\\s+(?:questions|savollar|Q)\\s*=\\s*(\\[[\\s\\S]*?\\])\\s*;").find(text) ?: return null
        val arr = try {
            org.json.JSONArray(match.groupValues[1])
        } catch (e: Exception) {
            return ParsedTestImportResult(emptyList(), "HTML (test fayli)", listOf("HTML ichidagi savollarni o'qib bo'lmadi."))
        }
        val letters = "ABCDE"
        val list = mutableListOf<TestQuestion>()
        var skipped = 0
        var noKeyClosed = 0
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i)
                ?: arr.optJSONArray(i)?.let { compactQuestionToObject(it) }
                ?: run { skipped++; null } ?: continue
            val qText = obj.optString("q").ifBlank { obj.optString("savol") }.trim()
            if (qText.isBlank()) { skipped++; continue }
            val type = obj.optString("type").lowercase(Locale.ROOT)
            val opts = obj.optJSONArray("opts") ?: obj.optJSONArray("options")
            val rawAnswer = listOf("a", "answer", "javob")
                .map { obj.opt(it) }
                .firstOrNull { it != null && it != org.json.JSONObject.NULL }

            val isOpen = type == "open" || type == "ochiq" || opts == null || opts.length() < 2
            if (isOpen) {
                val ans = rawAnswer?.toString()?.trim().orEmpty()
                if (ans.isBlank()) { skipped++; continue }
                list += TestQuestion(
                    index = (list.size + 1).toLong(),
                    text = qText,
                    correctOption = ans,
                    type = QuestionType.OCHIQ.name
                )
                continue
            }

            val options = (0 until opts.length()).map { opts.optString(it, "") }
            val letter = when (rawAnswer) {
                is Number -> letters.getOrElse(rawAnswer.toInt()) { 'A' }.toString()
                null -> { noKeyClosed++; "A" }
                else -> {
                    val s = rawAnswer.toString().trim()
                    val byText = options.indexOfFirst { it.equals(s, ignoreCase = true) }
                    when {
                        byText >= 0 -> letters.getOrElse(byText) { 'A' }.toString()
                        s.length == 1 && s.uppercase(Locale.ROOT) in letters -> s.uppercase(Locale.ROOT)
                        s.toIntOrNull() != null -> letters.getOrElse(s.toInt()) { 'A' }.toString()
                        else -> { noKeyClosed++; "A" }
                    }
                }
            }
            list += TestQuestion(
                index = (list.size + 1).toLong(),
                text = qText,
                optionA = options.getOrElse(0) { "A variant" }.ifBlank { "A variant" },
                optionB = options.getOrElse(1) { "B variant" }.ifBlank { "B variant" },
                optionC = options.getOrElse(2) { "C variant" }.ifBlank { "C variant" },
                optionD = options.getOrElse(3) { "D variant" }.ifBlank { "D variant" },
                correctOption = letter,
                type = QuestionType.YOPIQ.name
            )
        }
        val warnings = mutableListOf<String>()
        if (list.isEmpty()) warnings += "HTML ichida savollar topilmadi."
        if (skipped > 0) warnings += "$skipped ta savol o'qilmadi (matn yoki javob yo'q)."
        // Javob kaliti aniq bo'lmagan yopiq savollar "A" deb olinadi: buni foydalanuvchi bilishi kerak
        if (noKeyClosed > 0) warnings += "$noKeyClosed ta yopiq savolda javob kaliti aniqlanmadi, ular A deb olindi. Tekshiring."
        // Bir xil matnli savollar (dublikat) ro'yxatdan o'tkazilgan bo'lishi mumkin
        val duplicateCount = list.groupBy { it.text.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim() }
            .values.sumOf { g -> if (g.size > 1) g.size - 1 else 0 }
        if (duplicateCount > 0) warnings += "$duplicateCount ta savol matni takrorlanadi. Dublikatlarni tekshiring."
        val rawTitle = Regex("<title>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1).orEmpty()
        val title = rawTitle.substringBefore("\u2014").substringBefore(" - ").trim().ifBlank { null }
        val minutes = Regex("Umumiy vaqt:\\s*(\\d+)\\s*daqiqa", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("\\bleft\\s*=\\s*(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull()?.let { it / 60 }
        return ParsedTestImportResult(list, "HTML (test fayli)", warnings, title, minutes)
    }

    private fun parseCsvOrTextBytes(rawBytes: ByteArray): ParsedTestImportResult {
        val text = decodeBestText(rawBytes)
        val rawLines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (rawLines.isEmpty()) return ParsedTestImportResult(emptyList(), "Matn / CSV")

        val delimiter = detectCsvDelimiter(rawLines)
        if (delimiter != null) {
            val csvRows = parseDelimitedCsv(text, delimiter)
            val fromTable = rowsToQuestions(csvRows)
            if (fromTable.isNotEmpty()) {
                return ParsedTestImportResult(fromTable, if (delimiter == '\t') "TSV / Excel" else "CSV (.csv)")
            }
        }
        return ParsedTestImportResult(parseStructuredTextLines(rawLines), "Matnli test (.txt)")
    }

    internal fun detectCsvDelimiter(lines: List<String>): Char? {
        val sample = lines.take(8)
        val candidates = listOf('\t', ';', ',')
        for (sep in candidates) {
            val counts = sample.map { countUnquotedSeparator(it, sep) }
            val multiColLines = counts.count { it >= 1 }
            if (multiColLines >= 2 || (sample.size == 1 && counts[0] >= 4)) {
                return sep
            }
        }
        return null
    }

    private fun countUnquotedSeparator(line: String, sep: Char): Int {
        var inQuotes = false
        var count = 0
        for (ch in line) {
            if (ch == '"') inQuotes = !inQuotes
            else if (ch == sep && !inQuotes) count++
        }
        return count
    }

    internal fun parseDelimitedCsv(text: String, sep: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < n && text[i + 1] == '"') {
                        cell.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    sep -> {
                        currentRow += cell.toString().trim()
                        cell.clear()
                    }
                    '\r' -> {
                        if (i + 1 < n && text[i + 1] == '\n') i++
                        currentRow += cell.toString().trim()
                        cell.clear()
                        if (currentRow.any { it.isNotBlank() }) rows += currentRow.toList()
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow += cell.toString().trim()
                        cell.clear()
                        if (currentRow.any { it.isNotBlank() }) rows += currentRow.toList()
                        currentRow.clear()
                    }
                    else -> cell.append(c)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow += cell.toString().trim()
            if (currentRow.any { it.isNotBlank() }) rows += currentRow.toList()
        }
        return rows
    }

    // ==================== TABULAR ROWS -> QUESTIONS ====================

    private fun rowsToQuestionsWithFallback(rows: List<List<String>>): List<TestQuestion> {
        val fromTable = rowsToQuestions(rows)
        if (fromTable.isNotEmpty()) return fromTable
        val flattened = rows.flatMap { r ->
            r.filter { it.isNotBlank() }.flatMap { cell ->
                cell.lines().map { it.trim() }.filter { it.isNotBlank() }
            }
        }
        return parseStructuredTextLines(flattened)
    }

    internal fun rowsToQuestions(rows: List<List<String>>): List<TestQuestion> {
        if (rows.isEmpty()) return emptyList()

        // Detect optional header row with named columns
        val firstRow = rows.firstOrNull().orEmpty()
        val headerMap = detectHeaderColumnMap(firstRow)
        val dataRows = if (headerMap != null) rows.drop(1) else rows

        val list = mutableListOf<TestQuestion>()
        var idx = 1L
        for (cols in dataRows) {
            if (cols.all { it.isBlank() }) continue

            if (headerMap != null) {
                val qText = headerMap.questionIdx?.let { cols.getOrNull(it)?.trim() }.orEmpty()
                if (qText.isBlank()) continue
                val typeRaw = headerMap.typeIdx?.let { cols.getOrNull(it)?.trim() }.orEmpty()
                val optA = headerMap.aIdx?.let { cols.getOrNull(it)?.trim() }.orEmpty()
                val optB = headerMap.bIdx?.let { cols.getOrNull(it)?.trim() }.orEmpty()
                val optC = headerMap.cIdx?.let { cols.getOrNull(it)?.trim() }.orEmpty()
                val optD = headerMap.dIdx?.let { cols.getOrNull(it)?.trim() }.orEmpty()
                val optE = headerMap.eIdx?.let { cols.getOrNull(it)?.trim() }.orEmpty()
                val ansRaw = headerMap.answerIdx?.let { cols.getOrNull(it)?.trim() }.orEmpty()
                val anchorId = headerMap.anchorIdx?.let { cols.getOrNull(it)?.trim() }.orEmpty()

                val isOpen = typeRaw.equals("OCHIQ", true) || typeRaw.equals("OPEN", true) ||
                    optA.equals("OCHIQ", true) || optA.equals("OPEN", true) ||
                    (optB.isBlank() && optC.isBlank() && optD.isBlank() && ansRaw.isNotBlank() && ansRaw.uppercase() !in VALID_OPTION_LETTERS)

                if (isOpen) {
                    val openAns = ansRaw.ifBlank { if (optA.equals("OCHIQ", true) || optA.equals("OPEN", true)) optB else optA }
                    if (openAns.isNotBlank()) {
                        list += TestQuestion(
                            index = idx++,
                            text = qText,
                            correctOption = openAns,
                            anchorId = anchorId,
                            type = QuestionType.OCHIQ.name
                        )
                    }
                    continue
                }

                if (optA.isBlank() && optB.isBlank()) continue
                val cleanAns = cleanOptionAnswerLetter(ansRaw) ?: "A"
                list += TestQuestion(
                    index = idx++,
                    text = qText,
                    optionA = optA.ifBlank { "A variant" },
                    optionB = optB.ifBlank { "B variant" },
                    optionC = optC.ifBlank { "C variant" },
                    optionD = optD.ifBlank { "D variant" },
                    optionE = optE,
                    correctOption = cleanAns,
                    anchorId = anchorId,
                    type = QuestionType.YOPIQ.name
                )
                continue
            }

            // Positional format (handles optional leading № column!)
            val offset = if (cols.size >= 6 && cols[0].trim().matches(Regex("^\\d{1,3}[.)]?$"))) 1 else 0
            if (cols.size - offset < 2) continue
            val text = cols.getOrNull(offset)?.trim().orEmpty()
            if (text.isBlank()) continue
            if (text.equals("savol", true) || text.equals("question", true)) continue

            val c1 = cols.getOrNull(offset + 1)?.trim().orEmpty()
            val c2 = cols.getOrNull(offset + 2)?.trim().orEmpty()
            val c3 = cols.getOrNull(offset + 3)?.trim().orEmpty()
            val c4 = cols.getOrNull(offset + 4)?.trim().orEmpty()
            val c5 = cols.getOrNull(offset + 5)?.trim().orEmpty()
            val c6 = cols.getOrNull(offset + 6)?.trim().orEmpty()

            val isExplicitOpen = c1.equals("OCHIQ", true) || c1.equals("OPEN", true) ||
                (c2.isBlank() && c3.isBlank() && c4.isBlank() && c1.isNotBlank())

            if (isExplicitOpen) {
                val openAns = if (c1.equals("OCHIQ", true) || c1.equals("OPEN", true)) {
                    c2.ifBlank { c5 }.ifBlank { c6 }
                } else c1
                if (openAns.isNotBlank()) {
                    list += TestQuestion(
                        index = idx++,
                        text = text,
                        correctOption = openAns,
                        type = QuestionType.OCHIQ.name
                    )
                }
                continue
            }

            if (cols.size - offset < 5) continue
            val ans6 = cleanOptionAnswerLetter(c6)
            val ans5 = cleanOptionAnswerLetter(c5)
            val hasOptE = cols.size - offset >= 7 && c5.isNotBlank() && ans6 != null
            val optE = if (hasOptE) c5 else ""
            val correct = (if (hasOptE) ans6 else ans5) ?: "A"
            val anchorId = cols.getOrNull(offset + if (hasOptE) 7 else 6)?.trim().orEmpty()

            list += TestQuestion(
                index = idx++,
                text = text,
                optionA = c1.ifBlank { "A variant" },
                optionB = c2.ifBlank { "B variant" },
                optionC = c3.ifBlank { "C variant" },
                optionD = c4.ifBlank { "D variant" },
                optionE = optE,
                correctOption = correct,
                anchorId = anchorId,
                type = QuestionType.YOPIQ.name
            )
        }
        return list
    }

    private data class HeaderColumnMap(
        val questionIdx: Int?,
        val typeIdx: Int?,
        val aIdx: Int?,
        val bIdx: Int?,
        val cIdx: Int?,
        val dIdx: Int?,
        val eIdx: Int?,
        val answerIdx: Int?,
        val anchorIdx: Int?
    )

    private fun detectHeaderColumnMap(row: List<String>): HeaderColumnMap? {
        if (row.size < 2) return null
        val norm = row.map { it.lowercase(Locale.ROOT).trim().replace(Regex("[`'’ʻ]"), "'") }
        val qIdx = norm.indexOfFirst {
            it == "savol" || it == "question" || it.contains("savol matn") || it.contains("question text")
        }.takeIf { it >= 0 } ?: return null

        val typeIdx = norm.indexOfFirst { it == "turi" || it == "type" || it.contains("savol turi") }.takeIf { it >= 0 }
        val aIdx = norm.indexOfFirst { it == "a" || it == "a variant" || it == "optiona" || it == "variant a" }.takeIf { it >= 0 }
        val bIdx = norm.indexOfFirst { it == "b" || it == "b variant" || it == "optionb" || it == "variant b" }.takeIf { it >= 0 }
        val cIdx = norm.indexOfFirst { it == "c" || it == "c variant" || it == "optionc" || it == "variant c" }.takeIf { it >= 0 }
        val dIdx = norm.indexOfFirst { it == "d" || it == "d variant" || it == "optiond" || it == "variant d" }.takeIf { it >= 0 }
        val eIdx = norm.indexOfFirst { it == "e" || it == "e variant" || it == "optione" || it == "variant e" }.takeIf { it >= 0 }
        val ansIdx = norm.indexOfFirst {
            it.contains("javob") || it.contains("answer") || it == "kalit" || it == "correct" || it == "correctoption"
        }.takeIf { it >= 0 }
        val ancIdx = norm.indexOfFirst { it.contains("anchor") }.takeIf { it >= 0 }

        return HeaderColumnMap(qIdx, typeIdx, aIdx, bIdx, cIdx, dIdx, eIdx, ansIdx, ancIdx)
    }

    // ==================== STRUCTURED TEXT PARSER (INLINE + KEYS + OCHIQ + YOPIQ) ====================

    internal fun parseStructuredTextLines(rawLines: List<String>): List<TestQuestion> {
        // 1. Extract optional bottom-of-document Answer Key section (e.g. "Javoblar: 1-A, 2-B, 3-42")
        val (bodyLines, bottomAnswerKey) = extractBottomAnswerKey(rawLines)

        // 2. Split any lines containing inline options like "2+2=? A) 3 B) 4 C) 5 D) 6" or "A) 3  B) 4"
        val expandedLines = bodyLines.flatMap { expandInlineOptionsAndAnswers(it) }

        val result = mutableListOf<TestQuestion>()
        var explicitNum: Int? = null
        var qText = ""
        var a = ""
        var b = ""
        var c = ""
        var d = ""
        var e = ""
        var correct: String? = null
        var qType = QuestionType.YOPIQ
        var seqIndex = 1L

        fun hasAnyOption(): Boolean = a.isNotBlank() || b.isNotBlank() || c.isNotBlank() || d.isNotBlank()

        fun flush() {
            if (qText.isNotBlank()) {
                val targetKeyLookup = explicitNum ?: seqIndex.toInt()
                val keyFromFooter = bottomAnswerKey[targetKeyLookup]
                if (qType == QuestionType.OCHIQ || (!hasAnyOption() && (correct != null || keyFromFooter != null))) {
                    val ans = (correct ?: keyFromFooter).orEmpty().ifBlank { "TO'G'RI" }
                    result += TestQuestion(
                        index = seqIndex++,
                        text = qText.trim(),
                        correctOption = ans,
                        type = QuestionType.OCHIQ.name
                    )
                } else if (hasAnyOption()) {
                    val finalAns = cleanOptionAnswerLetter(correct)
                        ?: cleanOptionAnswerLetter(keyFromFooter)
                        ?: "A"
                    result += TestQuestion(
                        index = seqIndex++,
                        text = qText.trim(),
                        optionA = a.ifBlank { "A variant" },
                        optionB = b.ifBlank { "B variant" },
                        optionC = c.ifBlank { "C variant" },
                        optionD = d.ifBlank { "D variant" },
                        optionE = e,
                        correctOption = finalAns,
                        type = QuestionType.YOPIQ.name
                    )
                }
            }
            explicitNum = null; qText = ""; a = ""; b = ""; c = ""; d = ""; e = ""; correct = null; qType = QuestionType.YOPIQ
        }

        val optionPattern = Regex("^([*+✓])?\\s*\\(?([A-Ea-e])\\)?\\s*[).:\\-]\\s*(.+)$")
        val altMarkedOptionPattern = Regex("^([*+✓])\\s*([A-Ea-e])\\s+(.+)$")
        val numberedQuestionPattern = Regex("^(?:№\\s*|Savol\\s*|Q\\s*)?(\\d{1,3})(?:\\s*-\\s*savol)?\\s*[).:\\-]+\\s*(.+)$", RegexOption.IGNORE_CASE)
        val answerLinePattern = Regex("^(?:to['’`ʻ]?g['’`ʻ]?ri\\s+)?(?:javob(?:lar)?|answer|kalit)\\s*[:\\-]\\s*(.+)$", RegexOption.IGNORE_CASE)
        val openLinePattern = Regex("^(?:ochiq(?:\\s+savol)?|open|yozma)\\s*[:\\-]\\s*(.+)$", RegexOption.IGNORE_CASE)

        for (rawLine in expandedLines) {
            val clean = rawLine.trim()
            if (clean.isEmpty()) continue

            val optMatch = optionPattern.find(clean) ?: altMarkedOptionPattern.find(clean)
            val ansMatch = answerLinePattern.find(clean)
            val openMatch = openLinePattern.find(clean)
            val qNumMatch = numberedQuestionPattern.find(clean)

            when {
                openMatch != null -> {
                    if (qText.isNotBlank() && (hasAnyOption() || qType == QuestionType.OCHIQ || correct != null)) {
                        flush()
                    }
                    qType = QuestionType.OCHIQ
                    qText = openMatch.groupValues[1].trim()
                }
                optMatch != null && (qText.isNotBlank() || hasAnyOption()) -> {
                    val markPrefix = optMatch.groupValues[1]
                    val letter = optMatch.groupValues[2].uppercase(Locale.US)
                    var optText = optMatch.groupValues[3].trim()
                    val markSuffix = optText.endsWith(" *") || optText.endsWith(" (+)") || optText.endsWith(" ✓")
                    if (markSuffix) {
                        optText = optText.removeSuffix("*").removeSuffix("(+)").removeSuffix("✓").trim()
                    }
                    if (markPrefix.isNotEmpty() || markSuffix) {
                        correct = letter
                    }
                    when (letter) {
                        "A" -> a = optText
                        "B" -> b = optText
                        "C" -> c = optText
                        "D" -> d = optText
                        "E" -> e = optText
                    }
                }
                ansMatch != null -> {
                    val rawAns = ansMatch.groupValues[1].trim()
                    if (!hasAnyOption()) {
                        qType = QuestionType.OCHIQ
                        correct = rawAns
                    } else {
                        cleanOptionAnswerLetter(rawAns)?.let { correct = it }
                    }
                }
                qNumMatch != null -> {
                    if (qText.isNotBlank() && (hasAnyOption() || qType == QuestionType.OCHIQ || correct != null)) {
                        flush()
                    }
                    val parsedNum = qNumMatch.groupValues[1].toIntOrNull()
                    if (qText.isBlank()) {
                        explicitNum = parsedNum
                        qText = qNumMatch.groupValues[2].trim()
                    } else {
                        qText = "$qText ${qNumMatch.groupValues[2].trim()}"
                    }
                }
                else -> {
                    if (qText.isNotBlank() && (hasAnyOption() || qType == QuestionType.OCHIQ || correct != null)) {
                        flush()
                    }
                    if (qText.isBlank()) {
                        qText = clean
                    } else if (!hasAnyOption()) {
                        // Continuation of multi-line question stem
                        qText = "$qText $clean"
                    }
                }
            }
        }
        flush()
        return renumberQuestions(result)
    }

    private fun extractBottomAnswerKey(rawLines: List<String>): Pair<List<String>, Map<Int, String>> {
        val headerRegex = Regex("^(?:test\\s+)?(?:to['’`ʻ]?g['’`ʻ]?ri\\s+)?(?:javoblar|kalitlar|kalit|answers|answer\\s+key|keys?)\\s*[:\\-]?\\s*(.*)$", RegexOption.IGNORE_CASE)
        val headerIdx = rawLines.indexOfLast { line ->
            headerRegex.matches(line.trim())
        }
        if (headerIdx < 0 || headerIdx < rawLines.size / 3) {
            return rawLines to emptyMap()
        }
        val keyMap = mutableMapOf<Int, String>()
        val keyLines = rawLines.subList(headerIdx, rawLines.size)
        val headerTail = headerRegex.find(keyLines.first().trim())?.groupValues?.get(1).orEmpty()
        val combinedKeyText = (listOf(headerTail) + keyLines.drop(1)).joinToString(" , ")

        // Match 1-A, 1.A, 1)A, 1:A or 1-42.5 (up to whitespace/comma/semicolon)
        val pairRegex = Regex("(\\d{1,3})\\s*[.):\\-]+\\s*([^,;]+)")
        for (m in pairRegex.findAll(combinedKeyText)) {
            val num = m.groupValues[1].toIntOrNull() ?: continue
            val value = m.groupValues[2].trim()
            if (value.isNotEmpty()) {
                keyMap[num] = value
            }
        }
        if (keyMap.isEmpty()) {
            // Match bare letter sequence e.g. "ABCDABCD"
            val lettersOnly = combinedKeyText.replace(Regex("\\s+"), "")
            if (lettersOnly.length >= 2 && lettersOnly.all { it.uppercaseChar() in 'A'..'E' }) {
                lettersOnly.forEachIndexed { idx, ch -> keyMap[idx + 1] = ch.uppercase() }
            }
        }
        return if (keyMap.isNotEmpty()) {
            rawLines.subList(0, headerIdx) to keyMap
        } else {
            rawLines to emptyMap()
        }
    }

    private fun expandInlineOptionsAndAnswers(line: String): List<String> {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Find option markers inside a single line such as "A) x  B) y  C) z  D) w" or "1. Q? A) 1 B) 2"
        val inlineMarkerRegex = Regex("(?<=^|\\s)([*+✓]?\\(?[A-Ea-e]\\)?[).:]\\s+)")
        val matches = inlineMarkerRegex.findAll(trimmed).toList()
        val pieces = if (matches.size >= 2 || (matches.size == 1 && matches[0].range.first > 3)) {
            val splitPoints = matches.map { it.range.first }
            val out = mutableListOf<String>()
            if (splitPoints.first() > 0) {
                out += trimmed.substring(0, splitPoints.first()).trim()
            }
            for (k in splitPoints.indices) {
                val start = splitPoints[k]
                val end = if (k + 1 < splitPoints.size) splitPoints[k + 1] else trimmed.length
                out += trimmed.substring(start, end).trim()
            }
            out.filter { it.isNotBlank() }
        } else {
            listOf(trimmed)
        }

        // Also split inline "[Javob: ...]" or "Javob: ..." at end of a question/option line
        return pieces.flatMap { segment ->
            val inlineAns = Regex("\\s+\\[(?:Javob|Answer|Kalit)\\s*[:\\-]\\s*([^\\]]+)]$", RegexOption.IGNORE_CASE).find(segment)
            if (inlineAns != null) {
                val mainPart = segment.substring(0, inlineAns.range.first).trim()
                val ansPart = "Javob: ${inlineAns.groupValues[1].trim()}"
                listOfNotNull(mainPart.takeIf { it.isNotBlank() }, ansPart)
            } else {
                listOf(segment)
            }
        }
    }

    private fun cleanOptionAnswerLetter(raw: String?): String? {
        val clean = raw?.trim().orEmpty().uppercase(Locale.US)
        if (clean.isEmpty()) return null
        if (clean in VALID_OPTION_LETTERS) return clean
        val match = Regex("([A-E])").find(clean)
        return if (match != null && clean.length <= 5) match.groupValues[1] else null
    }

    private fun renumberQuestions(items: List<TestQuestion>): List<TestQuestion> =
        items.mapIndexed { idx, q -> q.copy(index = (idx + 1).toLong()) }

    // ==================== LOW-LEVEL UTILITIES ====================

    private fun localTagName(raw: String?): String =
        raw.orEmpty().substringAfterLast(':').lowercase(Locale.ROOT)

    private fun attrIgnoreCase(parser: SimpleXmlPullReader, name: String): String {
        for (i in 0 until parser.attributeCount) {
            val attrName = parser.getAttributeName(i)
            if (attrName.equals(name, ignoreCase = true) ||
                attrName.substringAfterLast(':').equals(name.substringAfterLast(':'), ignoreCase = true)
            ) {
                return parser.getAttributeValue(i)
            }
        }
        return ""
    }

    private fun excelRefToColIndex(ref: String): Int {
        var col = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                col = col * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                col = col * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun cleanNumericCell(raw: String): String {
        if (raw.endsWith(".0") && raw.dropLast(2).all { it.isDigit() || it == '-' }) {
            return raw.dropLast(2)
        }
        return raw
    }

    private fun stripUtf8Bom(bytes: ByteArray): ByteArray =
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            bytes.copyOfRange(3, bytes.size)
        } else bytes

    private fun decodeBestText(bytes: ByteArray, maxLen: Int = Int.MAX_VALUE): String {
        val slice = if (bytes.size > maxLen) bytes.copyOfRange(0, maxLen) else bytes
        if (slice.size >= 2) {
            if (slice[0] == 0xFF.toByte() && slice[1] == 0xFE.toByte()) {
                return String(slice, 2, slice.size - 2, Charsets.UTF_16LE)
            }
            if (slice[0] == 0xFE.toByte() && slice[1] == 0xFF.toByte()) {
                return String(slice, 2, slice.size - 2, Charsets.UTF_16BE)
            }
        }
        val clean = stripUtf8Bom(slice)
        val utf8 = String(clean, Charsets.UTF_8)
        if (!utf8.contains('\uFFFD')) return utf8
        val win1251 = runCatching { Charset.forName("windows-1251") }.getOrNull() ?: Charsets.ISO_8859_1
        return String(clean, win1251)
    }

    private fun indexOfAscii(haystack: ByteArray, needle: String, from: Int = 0, limit: Int = haystack.size): Int {
        val pat = needle.toByteArray(Charsets.US_ASCII)
        val maxEnd = limit.coerceAtMost(haystack.size) - pat.size
        for (i in from.coerceAtLeast(0)..maxEnd) {
            var ok = true
            for (j in pat.indices) {
                if (haystack[i + j] != pat[j]) {
                    ok = false
                    break
                }
            }
            if (ok) return i
        }
        return -1
    }
}
