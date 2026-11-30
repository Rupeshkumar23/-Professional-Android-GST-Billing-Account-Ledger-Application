package com.example.data.excel

import com.example.domain.model.AccountSummary
import com.example.domain.model.BillTransaction
import com.example.domain.model.CurrencyUtils
import com.example.domain.model.DailySummary
import com.example.domain.model.DateUtils
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExcelWorkbookWriter {

    private sealed class CellValue {
        data class Text(val value: String, val styleIndex: Int = 0) : CellValue()
        data class Number(val value: String, val styleIndex: Int = 0) : CellValue()
    }

    fun writeTransactionsWorkbook(
        outputStream: OutputStream,
        transactions: List<BillTransaction>,
        sheetTitle: String = "Account Ledger"
    ) {
        val rows = mutableListOf<List<CellValue>>()
        rows.add(
            listOf(
                CellValue.Text("S.No", styleIndex = 1),
                CellValue.Text("Date", styleIndex = 1),
                CellValue.Text("Name (In Tamil)", styleIndex = 1),
                CellValue.Text("Account No", styleIndex = 1),
                CellValue.Text("Amount 1", styleIndex = 1),
                CellValue.Text("Amount 2", styleIndex = 1),
                CellValue.Text("Amount 3", styleIndex = 1),
                CellValue.Text("Total", styleIndex = 1)
            )
        )

        var sumTaxable = 0L
        var sumSgst = 0L
        var sumCgst = 0L
        var sumTotal = 0L

        for (tx in transactions.sortedBy { it.serialNumber }) {
            sumTaxable += tx.taxableAmountPaise
            sumSgst += tx.sgstAmountPaise
            sumCgst += tx.cgstAmountPaise
            sumTotal += tx.grandTotalPaise

            rows.add(
                listOf(
                    CellValue.Number(tx.serialNumber.toString(), styleIndex = 0),
                    CellValue.Text(DateUtils.isoToDisplay(tx.billingDateIso), styleIndex = 0),
                    CellValue.Text(tx.customerName, styleIndex = 0),
                    CellValue.Text(tx.accountNumber, styleIndex = 0),
                    CellValue.Number(CurrencyUtils.paiseToPlainDecimal(tx.taxableAmountPaise), styleIndex = 2),
                    CellValue.Number(CurrencyUtils.paiseToPlainDecimal(tx.sgstAmountPaise), styleIndex = 2),
                    CellValue.Number(CurrencyUtils.paiseToPlainDecimal(tx.cgstAmountPaise), styleIndex = 2),
                    CellValue.Number(CurrencyUtils.paiseToPlainDecimal(tx.grandTotalPaise), styleIndex = 2)
                )
            )
        }

        // Recalculated summary row matching original workbook convention
        rows.add(
            listOf(
                CellValue.Text("Total", styleIndex = 1),
                CellValue.Text("${transactions.size} Bills", styleIndex = 1),
                CellValue.Text("", styleIndex = 1),
                CellValue.Text("", styleIndex = 1),
                CellValue.Number(CurrencyUtils.paiseToPlainDecimal(sumTaxable), styleIndex = 3),
                CellValue.Number(CurrencyUtils.paiseToPlainDecimal(sumSgst), styleIndex = 3),
                CellValue.Number(CurrencyUtils.paiseToPlainDecimal(sumCgst), styleIndex = 3),
                CellValue.Number(CurrencyUtils.paiseToPlainDecimal(sumTotal), styleIndex = 3)
            )
        )

        writeSingleSheetWorkbook(outputStream, sheetTitle, rows)
    }

    fun writeDailySummariesWorkbook(
        outputStream: OutputStream,
        summaries: List<DailySummary>
    ) {
        val rows = mutableListOf<List<CellValue>>()
        rows.add(
            listOf(
                CellValue.Text("Date", styleIndex = 1),
                CellValue.Text("Transactions", styleIndex = 1),
                CellValue.Text("Taxable Amount", styleIndex = 1),
                CellValue.Text("SGST", styleIndex = 1),
                CellValue.Text("CGST", styleIndex = 1),
                CellValue.Text("Grand Total", styleIndex = 1)
            )
        )

        var totalTx = 0
        var sumTaxable = 0L
        var sumSgst = 0L
        var sumCgst = 0L
        var sumGrand = 0L

        for (item in summaries) {
            totalTx += item.transactionCount
            sumTaxable += item.totalTaxablePaise
            sumSgst += item.totalSgstPaise
            sumCgst += item.totalCgstPaise
            sumGrand += item.grandTotalPaise

            rows.add(
                listOf(
                    CellValue.Text(DateUtils.isoToDisplay(item.billingDateIso), styleIndex = 0),
                    CellValue.Number(item.transactionCount.toString(), styleIndex = 0),
                    CellValue.Number(CurrencyUtils.paiseToPlainDecimal(item.totalTaxablePaise), styleIndex = 2),
                    CellValue.Number(CurrencyUtils.paiseToPlainDecimal(item.totalSgstPaise), styleIndex = 2),
                    CellValue.Number(CurrencyUtils.paiseToPlainDecimal(item.totalCgstPaise), styleIndex = 2),
                    CellValue.Number(CurrencyUtils.paiseToPlainDecimal(item.grandTotalPaise), styleIndex = 2)
                )
            )
        }

        rows.add(
            listOf(
                CellValue.Text("Total", styleIndex = 1),
                CellValue.Number(totalTx.toString(), styleIndex = 1),
                CellValue.Number(CurrencyUtils.paiseToPlainDecimal(sumTaxable), styleIndex = 3),
                CellValue.Number(CurrencyUtils.paiseToPlainDecimal(sumSgst), styleIndex = 3),
                CellValue.Number(CurrencyUtils.paiseToPlainDecimal(sumCgst), styleIndex = 3),
                CellValue.Number(CurrencyUtils.paiseToPlainDecimal(sumGrand), styleIndex = 3)
            )
        )

        writeSingleSheetWorkbook(outputStream, "Daily Summaries", rows)
    }

    fun writeAccountSummariesWorkbook(
        outputStream: OutputStream,
        summaries: List<AccountSummary>
    ) {
        val rows = mutableListOf<List<CellValue>>()
        rows.add(
            listOf(
                CellValue.Text("Account No", styleIndex = 1),
                CellValue.Text("Transactions", styleIndex = 1),
                CellValue.Text("Taxable Amount", styleIndex = 1),
                CellValue.Text("SGST", styleIndex = 1),
                CellValue.Text("CGST", styleIndex = 1),
                CellValue.Text("Total Billing Amount", styleIndex = 1),
                CellValue.Text("Share %", styleIndex = 1)
            )
        )

        var totalTx = 0
        var sumTaxable = 0L
        var sumSgst = 0L
        var sumCgst = 0L
        var sumGrand = 0L

        for (item in summaries) {
            totalTx += item.transactionCount
            sumTaxable += item.totalTaxablePaise
            sumSgst += item.totalSgstPaise
            sumCgst += item.totalCgstPaise
            sumGrand += item.totalBillingPaise

            rows.add(
                listOf(
                    CellValue.Text(item.accountNumber, styleIndex = 0),
                    CellValue.Number(item.transactionCount.toString(), styleIndex = 0),
                    CellValue.Number(CurrencyUtils.paiseToPlainDecimal(item.totalTaxablePaise), styleIndex = 2),
                    CellValue.Number(CurrencyUtils.paiseToPlainDecimal(item.totalSgstPaise), styleIndex = 2),
                    CellValue.Number(CurrencyUtils.paiseToPlainDecimal(item.totalCgstPaise), styleIndex = 2),
                    CellValue.Number(CurrencyUtils.paiseToPlainDecimal(item.totalBillingPaise), styleIndex = 2),
                    CellValue.Text(String.format(java.util.Locale.US, "%.1f%%", item.sharePercentage), styleIndex = 0)
                )
            )
        }

        rows.add(
            listOf(
                CellValue.Text("Total", styleIndex = 1),
                CellValue.Number(totalTx.toString(), styleIndex = 1),
                CellValue.Number(CurrencyUtils.paiseToPlainDecimal(sumTaxable), styleIndex = 3),
                CellValue.Number(CurrencyUtils.paiseToPlainDecimal(sumSgst), styleIndex = 3),
                CellValue.Number(CurrencyUtils.paiseToPlainDecimal(sumCgst), styleIndex = 3),
                CellValue.Number(CurrencyUtils.paiseToPlainDecimal(sumGrand), styleIndex = 3),
                CellValue.Text("100.0%", styleIndex = 1)
            )
        )

        writeSingleSheetWorkbook(outputStream, "Account Summaries", rows)
    }

    private fun writeSingleSheetWorkbook(
        outputStream: OutputStream,
        sheetName: String,
        rows: List<List<CellValue>>
    ) {
        val safeSheetName = sheetName.take(31).replace(Regex("[\\\\/?*\\[\\]:]"), " ")
        ZipOutputStream(outputStream).use { zos ->
            writeZipEntry(zos, "[Content_Types].xml", contentTypesXml())
            writeZipEntry(zos, "_rels/.rels", rootRelsXml())
            writeZipEntry(zos, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeZipEntry(zos, "xl/workbook.xml", workbookXml(safeSheetName))
            writeZipEntry(zos, "xl/styles.xml", stylesXml())
            writeZipEntry(zos, "xl/worksheets/sheet1.xml", sheetXml(rows))
        }
    }

    private fun writeZipEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun sheetXml(rows: List<List<CellValue>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("<sheetData>")
        rows.forEachIndexed { rIdx, cols ->
            val rowNum = rIdx + 1
            sb.append("""<row r="$rowNum">""")
            cols.forEachIndexed { cIdx, cell ->
                val ref = "${colLetter(cIdx)}$rowNum"
                when (cell) {
                    is CellValue.Text -> {
                        val escaped = escapeXml(cell.value)
                        sb.append("""<c r="$ref" t="inlineStr" s="${cell.styleIndex}"><is><t xml:space="preserve">$escaped</t></is></c>""")
                    }
                    is CellValue.Number -> {
                        sb.append("""<c r="$ref" t="n" s="${cell.styleIndex}"><v>${cell.value}</v></c>""")
                    }
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = n / 26 - 1
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun contentTypesXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private fun rootRelsXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookRelsXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun workbookXml(sheetName: String) = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="${escapeXml(sheetName)}" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

    // Styles:
    // 0: normal text/number
    // 1: bold text
    // 2: 2-decimal number (0.00)
    // 3: bold 2-decimal number (0.00)
    private fun stylesXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><name val="Calibri"/></font>
  </fonts>
  <fills count="2">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="4">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="2" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="2" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""
}
