package com.example.data.excel

import android.util.Xml
import com.example.domain.model.CurrencyUtils
import com.example.domain.model.DateUtils
import com.example.domain.model.ExcelImportPreview
import com.example.domain.model.ExcelImportRow
import com.example.domain.model.InvalidExcelRow
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.math.BigDecimal
import java.util.zip.ZipInputStream

class ExcelWorkbookReader {

    fun parseWorkbook(
        inputStream: InputStream,
        existingSerialNumbers: Set<Long>
    ): ExcelImportPreview {
        val rawBytes = inputStream.readBytes()
        if (rawBytes.size < 4 || rawBytes[0] != 0x50.toByte() || rawBytes[1] != 0x4B.toByte()) {
            val isLegacyXls = rawBytes.size >= 4 &&
                rawBytes[0] == 0xD0.toByte() &&
                rawBytes[1] == 0xCF.toByte()
            if (isLegacyXls) {
                throw IllegalArgumentException(
                    "Legacy .xls binary format is not supported. Please save/open the file as .xlsx."
                )
            }
            throw IllegalArgumentException("The selected file is empty or not a valid .xlsx workbook.")
        }

        val entries = readZipEntries(ByteArrayInputStream(rawBytes))
        if (entries.isEmpty()) {
            throw IllegalArgumentException("The selected .xlsx workbook has no readable worksheet entries.")
        }

        val sharedStrings = entries["xl/sharedstrings.xml"]
            ?.let { parseSharedStrings(it) }
            ?: emptyList()

        val targetSheetPath = resolveTargetSheetPath(entries)
            ?: throw IllegalArgumentException("No worksheet found inside the Excel workbook.")

        val sheetName = targetSheetPath.first
        val sheetBytes = entries[targetSheetPath.second.lowercase()]
            ?: throw IllegalArgumentException("Could not read sheet '$sheetName' from workbook.")

        val rawRows = parseSheetRows(sheetBytes, sharedStrings)
        if (rawRows.isEmpty()) {
            throw IllegalArgumentException("The '$sheetName' sheet contains no rows.")
        }

        return mapRowsToPreview(
            sheetName = sheetName,
            rawRows = rawRows,
            existingSerialNumbers = existingSerialNumbers
        )
    }

    private fun readZipEntries(inputStream: InputStream): Map<String, ByteArray> {
        val map = LinkedHashMap<String, ByteArray>()
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val normalizedName = entry.name.trimStart('/').lowercase()
                    map[normalizedName] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return map
    }

    /**
     * Resolves the "Account Ledger" sheet if present; otherwise picks the first worksheet.
     * Returns Pair(sheetDisplayName, normalizedZipPath).
     */
    private fun resolveTargetSheetPath(entries: Map<String, ByteArray>): Pair<String, String>? {
        val workbookBytes = entries["xl/workbook.xml"]
        val relsBytes = entries["xl/_rels/workbook.xml.rels"]

        if (workbookBytes != null && relsBytes != null) {
            val relMap = parseWorkbookRels(relsBytes)
            val sheets = parseWorkbookSheets(workbookBytes)
            if (sheets.isNotEmpty()) {
                val preferred = sheets.firstOrNull {
                    it.name.trim().equals("Account Ledger", ignoreCase = true)
                } ?: sheets.firstOrNull {
                    it.name.contains("ledger", ignoreCase = true)
                } ?: sheets.first()

                val target = relMap[preferred.rId]
                if (target != null) {
                    val cleanPath = if (target.startsWith("/")) {
                        target.trimStart('/')
                    } else if (target.startsWith("xl/", ignoreCase = true)) {
                        target
                    } else {
                        "xl/$target"
                    }
                    if (entries.containsKey(cleanPath.lowercase())) {
                        return preferred.name to cleanPath.lowercase()
                    }
                }
            }
        }

        val fallbackKey = entries.keys
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sorted()
            .firstOrNull()
            ?: return null

        return "Account Ledger" to fallbackKey
    }

    private data class SheetRef(val name: String, val rId: String)

    private fun parseWorkbookSheets(bytes: ByteArray): List<SheetRef> {
        val list = mutableListOf<SheetRef>()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name.localTagName() == "sheet") {
                val name = parser.getAttributeValue(null, "name") ?: "Sheet1"
                val rId = parser.getAttributeValue(null, "r:id")
                    ?: (0 until parser.attributeCount)
                        .firstOrNull { parser.getAttributeName(it).endsWith(":id") || parser.getAttributeName(it) == "id" }
                        ?.let { parser.getAttributeValue(it) }
                    ?: ""
                if (rId.isNotEmpty()) {
                    list.add(SheetRef(name, rId))
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorkbookRels(bytes: ByteArray): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name.localTagName() == "Relationship") {
                val id = parser.getAttributeValue(null, "Id")
                val target = parser.getAttributeValue(null, "Target")
                if (!id.isNullOrEmpty() && !target.isNullOrEmpty()) {
                    map[id] = target
                }
            }
            event = parser.next()
        }
        return map
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val strings = mutableListOf<String>()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
        var event = parser.eventType
        var insideSi = false
        var insidePhonetic = false
        val currentText = StringBuilder()

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.localTagName()
                    if (tag == "si") {
                        insideSi = true
                        currentText.clear()
                    } else if (tag == "rPh") {
                        insidePhonetic = true
                    } else if (tag == "t" && insideSi && !insidePhonetic) {
                        currentText.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.localTagName()
                    if (tag == "rPh") {
                        insidePhonetic = false
                    } else if (tag == "si" && insideSi) {
                        strings.add(currentText.toString())
                        insideSi = false
                    }
                }
            }
            event = parser.next()
        }
        return strings
    }

    private fun parseSheetRows(
        bytes: ByteArray,
        sharedStrings: List<String>
    ): List<Pair<Int, Map<Int, String>>> {
        val rows = mutableListOf<Pair<Int, Map<Int, String>>>()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
        var event = parser.eventType
        var currentRowNum = 0
        var currentRowMap = mutableMapOf<Int, String>()
        var currentColIndex = -1
        var currentCellType = ""
        var insideCell = false
        var insideInlineStr = false
        val inlineBuilder = StringBuilder()
        var cellValue = ""

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.localTagName()) {
                        "row" -> {
                            currentRowNum = parser.getAttributeValue(null, "r")?.toIntOrNull()
                                ?: (rows.size + 1)
                            currentRowMap = mutableMapOf()
                        }
                        "c" -> {
                            insideCell = true
                            val ref = parser.getAttributeValue(null, "r")
                            currentColIndex = if (ref != null) columnIndexFromRef(ref) else currentRowMap.size
                            currentCellType = parser.getAttributeValue(null, "t") ?: ""
                            cellValue = ""
                            inlineBuilder.clear()
                        }
                        "is" -> {
                            if (insideCell) insideInlineStr = true
                        }
                        "t" -> {
                            if (insideCell && insideInlineStr) {
                                inlineBuilder.append(parser.nextText())
                            }
                        }
                        "v" -> {
                            if (insideCell) {
                                cellValue = parser.nextText()
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name.localTagName()) {
                        "is" -> insideInlineStr = false
                        "c" -> {
                            if (insideCell && currentColIndex >= 0) {
                                val resolved = when (currentCellType) {
                                    "s" -> {
                                        val idx = cellValue.trim().toIntOrNull()
                                        if (idx != null && idx in sharedStrings.indices) {
                                            sharedStrings[idx]
                                        } else {
                                            ""
                                        }
                                    }
                                    "inlineStr" -> inlineBuilder.toString()
                                    else -> cellValue
                                }
                                if (resolved.isNotEmpty()) {
                                    currentRowMap[currentColIndex] = resolved.trim()
                                }
                            }
                            insideCell = false
                        }
                        "row" -> {
                            if (currentRowMap.isNotEmpty()) {
                                rows.add(currentRowNum to currentRowMap)
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun mapRowsToPreview(
        sheetName: String,
        rawRows: List<Pair<Int, Map<Int, String>>>,
        existingSerialNumbers: Set<Long>
    ): ExcelImportPreview {
        val headerMatch = detectHeaderRow(rawRows)
        val headerRowIndex = headerMatch.first
        val colMap = headerMatch.second

        val validRows = mutableListOf<ExcelImportRow>()
        val duplicateSerials = mutableListOf<Long>()
        val invalidRows = mutableListOf<InvalidExcelRow>()
        var skippedSummaryRows = 0

        val seenInFile = HashSet<Long>()
        var totalTaxable = 0L
        var totalSgst = 0L
        var totalCgst = 0L
        var totalGrand = 0L

        val dataRows = if (headerRowIndex >= 0) {
            rawRows.drop(headerRowIndex + 1)
        } else {
            rawRows
        }

        for ((rowNum, cells) in dataRows) {
            val rawSno = cells[colMap.billNoCol]?.trim().orEmpty()
            val rawDate = cells[colMap.dateCol]?.trim().orEmpty()
            val rawName = cells[colMap.buyerNameCol]?.trim().orEmpty()
            val rawAccount = cells[colMap.codeCol]?.trim().orEmpty()
            val rawAmount1 = cells[colMap.taxableCol]?.trim().orEmpty()
            val rawCgst = cells[colMap.cgstCol]?.trim().orEmpty()
            val rawSgst = cells[colMap.sgstCol]?.trim().orEmpty()
            val rawTotal = cells[colMap.totalCol]?.trim().orEmpty()

            if (isBlankRow(rawSno, rawDate, rawName, rawAccount, rawAmount1, rawTotal)) {
                continue
            }

            if (isSummaryRow(rawSno, rawDate, rawName)) {
                skippedSummaryRows++
                continue
            }

            val serialNumber = parseSerialNumber(rawSno)
            if (serialNumber == null || serialNumber <= 0L) {
                invalidRows.add(
                    InvalidExcelRow(
                        rowNumber = rowNum,
                        reason = "Invalid Bill No '$rawSno'",
                        rawPreview = "$rawSno | $rawDate | $rawName"
                    )
                )
                continue
            }

            if (serialNumber in existingSerialNumbers || serialNumber in seenInFile) {
                duplicateSerials.add(serialNumber)
                continue
            }

            val dateIso = DateUtils.parseToIsoOrNull(rawDate)
            if (dateIso == null) {
                invalidRows.add(
                    InvalidExcelRow(
                        rowNumber = rowNum,
                        reason = "Invalid Date '$rawDate' (expected DD.MM.YYYY)",
                        rawPreview = "Bill No $serialNumber | $rawDate | $rawName"
                    )
                )
                continue
            }

            if (rawName.isBlank()) {
                invalidRows.add(
                    InvalidExcelRow(
                        rowNumber = rowNum,
                        reason = "Buyer's Name is empty",
                        rawPreview = "Bill No $serialNumber | $rawDate"
                    )
                )
                continue
            }

            val normalizedAccount = normalizeAccountString(rawAccount)
            if (normalizedAccount.isBlank()) {
                invalidRows.add(
                    InvalidExcelRow(
                        rowNumber = rowNum,
                        reason = "Code is empty",
                        rawPreview = "Bill No $serialNumber | $rawName"
                    )
                )
                continue
            }

            val taxablePaise = CurrencyUtils.parseToPaiseOrNull(rawAmount1)
            val cgstPaise = CurrencyUtils.parseToPaiseOrNull(rawCgst)
            val sgstPaise = CurrencyUtils.parseToPaiseOrNull(rawSgst)
            val grandPaise = CurrencyUtils.parseToPaiseOrNull(rawTotal)

            if (taxablePaise == null || cgstPaise == null || sgstPaise == null || grandPaise == null) {
                invalidRows.add(
                    InvalidExcelRow(
                        rowNumber = rowNum,
                        reason = "Invalid numeric amount(s)",
                        rawPreview = "Bill No $serialNumber | Taxable=$rawAmount1, CGST=$rawCgst, SGST=$rawSgst, Total=$rawTotal"
                    )
                )
                continue
            }

            seenInFile.add(serialNumber)
            validRows.add(
                ExcelImportRow(
                    rowNumber = rowNum,
                    serialNumber = serialNumber,
                    billingDateIso = dateIso,
                    customerName = rawName,
                    accountNumber = normalizedAccount,
                    taxableAmountPaise = taxablePaise,
                    sgstAmountPaise = sgstPaise,
                    cgstAmountPaise = cgstPaise,
                    grandTotalPaise = grandPaise
                )
            )
            totalTaxable += taxablePaise
            totalSgst += sgstPaise
            totalCgst += cgstPaise
            totalGrand += grandPaise
        }

        return ExcelImportPreview(
            sheetName = sheetName,
            validRows = validRows,
            duplicateSerialNumbers = duplicateSerials,
            skippedSummaryRows = skippedSummaryRows,
            invalidRows = invalidRows,
            previewTaxablePaise = totalTaxable,
            previewSgstPaise = totalSgst,
            previewCgstPaise = totalCgst,
            previewGrandTotalPaise = totalGrand
        )
    }

    private data class ColumnMapping(
        val billNoCol: Int = 0,
        val dateCol: Int = 1,
        val buyerNameCol: Int = 2,
        val codeCol: Int = 3,
        val taxableCol: Int = 4,
        val cgstCol: Int = 5,
        val sgstCol: Int = 6,
        val totalCol: Int = 7
    )

    private fun detectHeaderRow(rawRows: List<Pair<Int, Map<Int, String>>>): Pair<Int, ColumnMapping> {
        for (i in 0 until minOf(10, rawRows.size)) {
            val cells = rawRows[i].second
            val normalized = cells.mapValues {
                it.value.lowercase()
                    .replace(".", "")
                    .replace("_", " ")
                    .replace("'", "")
                    .trim()
            }
            val hasBillOrSno = normalized.values.any {
                it == "bill no" || it == "billno" || it == "bill number" ||
                    it == "s no" || it == "sno" || it == "serial no" || it == "serial number"
            }
            val hasDate = normalized.values.any { it.contains("date") }
            val hasTotal = normalized.values.any { it == "total" || it.contains("final") || it.contains("grand") }
            if (hasBillOrSno || (hasDate && hasTotal)) {
                fun findCol(defaultCol: Int, predicate: (String) -> Boolean): Int {
                    return normalized.entries.firstOrNull { predicate(it.value) }?.key ?: defaultCol
                }
                val hasExplicitCgst = normalized.values.any { it.contains("cgst") }
                val hasExplicitSgst = normalized.values.any { it.contains("sgst") }

                val mapping = ColumnMapping(
                    billNoCol = findCol(0) {
                        it == "bill no" || it == "billno" || it.contains("bill no") ||
                            it == "s no" || it == "sno" || it.contains("serial")
                    },
                    dateCol = findCol(1) { it.contains("date") },
                    buyerNameCol = findCol(2) {
                        it.contains("buyer") || it.contains("name") || it.contains("customer")
                    },
                    codeCol = findCol(3) {
                        it == "code" || it.contains("code") || it.contains("account") || it.contains("acc")
                    },
                    taxableCol = findCol(4) { it.contains("taxable") || it.contains("amount 1") },
                    cgstCol = if (hasExplicitCgst) {
                        findCol(5) { it.contains("cgst") }
                    } else if (normalized.values.any { it.contains("amount 3") }) {
                        findCol(6) { it.contains("amount 3") }
                    } else {
                        5
                    },
                    sgstCol = if (hasExplicitSgst) {
                        findCol(6) { it.contains("sgst") }
                    } else if (normalized.values.any { it.contains("amount 2") }) {
                        findCol(5) { it.contains("amount 2") }
                    } else {
                        6
                    },
                    totalCol = findCol(7) { it == "total" || it.contains("grand total") || it.contains("final") }
                )
                return i to mapping
            }
        }
        return -1 to ColumnMapping()
    }

    private fun isBlankRow(vararg values: String): Boolean = values.all { it.isBlank() }

    private fun isSummaryRow(sno: String, date: String, name: String): Boolean {
        val combined = "$sno $date $name".lowercase()
        if (sno.isBlank() && (combined.contains("total") || combined.contains("summary"))) return true
        val snoLower = sno.lowercase()
        return snoLower == "total" || snoLower == "grand total" || snoLower == "summary" || snoLower == "sub total"
    }

    private fun parseSerialNumber(raw: String): Long? {
        val trimmed = raw.trim().replace(",", "")
        if (trimmed.isEmpty()) return null
        trimmed.toLongOrNull()?.let { return it }
        return try {
            BigDecimal(trimmed).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Preserves string account numbers and strips trailing ".0" only if Excel stored a pure integer as float.
     */
    private fun normalizeAccountString(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.endsWith(".0")) {
            val base = trimmed.dropLast(2)
            if (base.all { it.isDigit() }) return base
        }
        return trimmed
    }

    private fun columnIndexFromRef(ref: String): Int {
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
        return col - 1
    }

    private fun String.localTagName(): String {
        val idx = indexOf(':')
        return if (idx >= 0) substring(idx + 1) else this
    }
}
