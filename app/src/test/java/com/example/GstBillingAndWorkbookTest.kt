package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.excel.ExcelWorkbookReader
import com.example.data.excel.ExcelWorkbookWriter
import com.example.data.local.BusinessSettingsEntity
import com.example.data.local.GstLedgerDatabase
import com.example.data.pdf.PdfInvoiceGenerator
import com.example.data.repository.LedgerRepository
import com.example.domain.model.BillTransaction
import com.example.domain.model.BusinessSettings
import com.example.domain.model.CurrencyUtils
import com.example.domain.model.DateUtils
import com.example.domain.model.GstCalculator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GstBillingAndWorkbookTest {

    private lateinit var context: Context
    private lateinit var database: GstLedgerDatabase
    private lateinit var repository: LedgerRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, GstLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            database.businessSettingsDao().upsert(BusinessSettingsEntity())
        }
        repository = LedgerRepository(context, database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `gst calculation matches exact 9 percent SGST and 9 percent CGST example`() {
        val taxablePaise = CurrencyUtils.parseToPaiseOrNull("1000.00")!!
        val breakdown = GstCalculator.calculate(
            taxablePaise = taxablePaise,
            sgstRateBps = 900,
            cgstRateBps = 900
        )
        assertEquals(100_000L, breakdown.taxablePaise)
        assertEquals(9_000L, breakdown.sgstPaise)
        assertEquals(9_000L, breakdown.cgstPaise)
        assertEquals(118_000L, breakdown.grandTotalPaise)
        assertEquals("₹1,180.00", CurrencyUtils.formatInr(breakdown.grandTotalPaise))
    }

    @Test
    fun `decimal rounding uses half up accurately without floating point drift`() {
        // ₹100.55 * 9% = 9.0495 -> ₹9.05 (905 paise)
        val breakdown = GstCalculator.calculate(
            taxablePaise = 10_055L,
            sgstRateBps = 900,
            cgstRateBps = 900
        )
        assertEquals(905L, breakdown.sgstPaise)
        assertEquals(905L, breakdown.cgstPaise)
        assertEquals(11_865L, breakdown.grandTotalPaise)

        // ₹100.50 * 9% = 9.045 -> ₹9.05 (905 paise) HALF_UP
        val halfUp = GstCalculator.calculate(
            taxablePaise = 10_050L,
            sgstRateBps = 900,
            cgstRateBps = 900
        )
        assertEquals(905L, halfUp.sgstPaise)
        assertEquals(905L, halfUp.cgstPaise)
        assertEquals(11_860L, halfUp.grandTotalPaise)
    }

    @Test
    fun `date parsing supports DD_MM_YYYY and Excel serial numbers`() {
        assertEquals("2026-11-02", DateUtils.parseToIsoOrNull("02.11.2026"))
        assertEquals("2026-11-19", DateUtils.parseToIsoOrNull("19.11.2026"))
        assertEquals("02.11.2026", DateUtils.isoToDisplay("2026-11-02"))
        // Excel serial 46328 -> 2026-11-02
        assertEquals("2026-11-02", DateUtils.excelSerialToIso(46328))
    }

    @Test
    fun `excel import of 178 rows reproduces exact workbook totals and advances serial to 32001`() = runBlocking {
        val sampleDataset = build178WorkbookDataset()
        val out = ByteArrayOutputStream()
        ExcelWorkbookWriter().writeTransactionsWorkbook(out, sampleDataset, "Account Ledger")
        val xlsxBytes = out.toByteArray()

        val previewResult = repository.inspectExcelWorkbook(ByteArrayInputStream(xlsxBytes))
        assertTrue(previewResult.isSuccess)
        val preview = previewResult.getOrThrow()

        assertEquals("Account Ledger", preview.sheetName)
        assertEquals(178, preview.validRows.size)
        assertEquals(1, preview.skippedSummaryRows) // Trailing Total row excluded
        assertEquals(0, preview.invalidRows.size)
        assertEquals(19_960_712L, preview.previewTaxablePaise) // ₹199,607.12
        assertEquals(1_796_494L, preview.previewSgstPaise)     // ₹17,964.94
        assertEquals(1_796_494L, preview.previewCgstPaise)     // ₹17,964.94
        assertEquals(23_553_700L, preview.previewGrandTotalPaise) // ₹235,537.00

        val importResult = repository.commitExcelImport(preview).getOrThrow()
        assertEquals(178, importResult.importedCount)

        // Verify Dashboard summary matches exact figures
        val dashboard = repository.dashboardSummary.first()
        assertEquals(178, dashboard.totalTransactions)
        assertEquals(19_960_712L, dashboard.totalTaxablePaise)
        assertEquals(1_796_494L, dashboard.totalSgstPaise)
        assertEquals(1_796_494L, dashboard.totalCgstPaise)
        assertEquals(23_553_700L, dashboard.grandTotalPaise)
        assertEquals("₹1,99,607.12", CurrencyUtils.formatInr(dashboard.totalTaxablePaise))
        assertEquals("₹17,964.94", CurrencyUtils.formatInr(dashboard.totalSgstPaise))
        assertEquals("₹2,35,537.00", CurrencyUtils.formatInr(dashboard.grandTotalPaise))

        // Verify next auto serial number is 32001
        val nextSerial = repository.nextSuggestedSerial.first()
        assertEquals(32001L, nextSerial)

        // Re-importing same workbook detects all 178 as duplicates
        val secondPreview = repository.inspectExcelWorkbook(ByteArrayInputStream(xlsxBytes)).getOrThrow()
        assertEquals(0, secondPreview.validRows.size)
        assertEquals(178, secondPreview.duplicateSerialNumbers.size)

        // Verify Tamil customer name preserved
        val importedBills = repository.allTransactions.first()
        assertTrue(importedBills.any { it.customerName.contains("முருகன்") })

        // Verify Daily Summaries sum to exact totals
        val dailySummaries = repository.dailySummaries.first()
        assertEquals(178, dailySummaries.sumOf { it.transactionCount })
        assertEquals(23_553_700L, dailySummaries.sumOf { it.grandTotalPaise })

        // Verify Account-wise Summaries sum to exact totals and 100%
        val accountSummaries = repository.accountSummaries.first()
        assertEquals(178, accountSummaries.sumOf { it.transactionCount })
        assertEquals(23_553_700L, accountSummaries.sumOf { it.totalBillingPaise })
        val totalShare = accountSummaries.sumOf { it.sharePercentage }
        assertEquals(100.0, totalShare, 0.01)
    }

    @Test
    fun `duplicate serial and duplicate invoice numbers are rejected when saving bills`() = runBlocking {
        val firstSave = repository.saveBill(
            serialNumber = 32001L,
            invoiceNumber = "INV-32001",
            billingDateIso = "2026-11-20",
            selectedCustomerId = null,
            customerName = "ஸ்ரீ பாலாஜி டிரேடர்ஸ்",
            accountNumber = "1001",
            taxablePaise = 100_000L,
            sgstRateBps = 900,
            cgstRateBps = 900,
            description = "Test bill"
        )
        assertTrue(firstSave.isSuccess)

        val dupSerial = repository.saveBill(
            serialNumber = 32001L,
            invoiceNumber = "INV-32002",
            billingDateIso = "2026-11-20",
            selectedCustomerId = null,
            customerName = "Another Customer",
            accountNumber = "1002",
            taxablePaise = 50_000L,
            sgstRateBps = 900,
            cgstRateBps = 900,
            description = ""
        )
        assertTrue(dupSerial.isFailure)

        val dupInvoice = repository.saveBill(
            serialNumber = 32002L,
            invoiceNumber = "INV-32001",
            billingDateIso = "2026-11-20",
            selectedCustomerId = null,
            customerName = "Another Customer",
            accountNumber = "1002",
            taxablePaise = 50_000L,
            sgstRateBps = 900,
            cgstRateBps = 900,
            description = ""
        )
        assertTrue(dupInvoice.isFailure)
    }

    @Test
    fun `pdf invoice generator draws exact invoice totals and customer details`() {
        val bill = BillTransaction(
            id = 1L,
            serialNumber = 32001L,
            invoiceNumber = "INV-32001",
            customerId = 1L,
            customerName = "முருகன் ஸ்டோர்ஸ்",
            accountNumber = "ACC-042",
            billingDateIso = "2026-11-20",
            taxableAmountPaise = 100_000L,
            sgstRateBps = 900,
            sgstAmountPaise = 9_000L,
            cgstRateBps = 900,
            cgstAmountPaise = 9_000L,
            grandTotalPaise = 118_000L
        )
        val settings = BusinessSettings(
            businessName = "Sample Trading Co",
            businessAddress = "Chennai, TN",
            gstin = "33ABCDE1234F1Z5",
            phoneNumber = "9876543210"
        )
        val bitmap = android.graphics.Bitmap.createBitmap(
            PdfInvoiceGenerator.PAGE_WIDTH,
            PdfInvoiceGenerator.PAGE_HEIGHT,
            android.graphics.Bitmap.Config.ARGB_8888
        )
        val canvas = android.graphics.Canvas(bitmap)
        PdfInvoiceGenerator(context).drawInvoice(canvas, bill, settings)

        val shadowCanvas = org.robolectric.Shadows.shadowOf(canvas)
        val drawnTexts = (0 until shadowCanvas.textHistoryCount).map {
            shadowCanvas.getDrawnTextEvent(it).text
        }
        assertTrue(drawnTexts.any { it.contains("Sample Trading Co") })
        assertTrue(drawnTexts.any { it.contains("INV-32001") })
        assertTrue(drawnTexts.any { it.contains("32001") })
        assertTrue(drawnTexts.any { it.contains("ACC-042") })
        assertTrue(drawnTexts.any { it.contains("₹1,000.00") })
        assertTrue(drawnTexts.any { it.contains("₹90.00") })
        assertTrue(drawnTexts.any { it.contains("₹1,180.00") })
    }

    @Test
    fun `settings viewmodel excel export and import work end to end without stream closed errors`() = runBlocking {
        repository.saveBill(
            serialNumber = 32001L,
            invoiceNumber = "INV-32001",
            billingDateIso = "2026-11-20",
            selectedCustomerId = null,
            customerName = "முருகன் ஸ்டோர்ஸ்",
            accountNumber = "AC-901",
            taxablePaise = 100_000L,
            sgstRateBps = 900,
            cgstRateBps = 900,
            description = ""
        ).getOrThrow()

        val exportOut = ByteArrayOutputStream()
        val exportResult = repository.exportTransactionsToStream(exportOut)
        assertTrue(exportResult.isSuccess)
        val exportedBytes = exportOut.toByteArray()
        assertTrue(exportedBytes.isNotEmpty())

        // Verify exported file parses cleanly when re-inspected via ByteArrayInputStream
        val parsed = ExcelWorkbookReader().parseWorkbook(
            ByteArrayInputStream(exportedBytes),
            emptySet()
        )
        assertEquals(1, parsed.validRows.size)
        assertEquals(32001L, parsed.validRows.first().serialNumber)
        assertEquals("முருகன் ஸ்டோர்ஸ்", parsed.validRows.first().customerName)
        assertEquals(118_000L, parsed.previewGrandTotalPaise)
    }

    /**
     * Generates a synthetic 178-row validation dataset (S.No 31823..32000, Nov 02..Nov 19, 2026)
     * with Tamil customer names whose sums exactly reproduce the workbook validation figures:
     * Entries = 178, Taxable = ₹199,607.12, SGST = ₹17,964.94, CGST = ₹17,964.94, Grand = ₹235,537.00.
     */
    private fun build178WorkbookDataset(): List<BillTransaction> {
        val names = listOf(
            "முருகன் டிரேடர்ஸ்",
            "லக்ஷ்மி ஸ்டோர்ஸ்",
            "அண்ணாமலை ஏஜென்சீஸ்",
            "கணேஷ் எண்டர்பிரைசஸ்",
            "Sakthi Enterprises"
        )
        val accounts = listOf("AC-101", "AC-102", "AC-103", "AC-104", "AC-105")
        val list = mutableListOf<BillTransaction>()

        // 177 uniform rows + 1 balancing row so sum matches exact workbook totals to the paise
        val baseTaxable = 112_138L // ₹1,121.38
        var sumTaxable = 0L
        var sumSgst = 0L
        var sumCgst = 0L
        var sumTotal = 0L

        for (i in 0 until 177) {
            val serial = 31823L + i
            val day = 2 + (i % 18) // 02..19 Nov 2026
            val dateIso = DateUtils.formatIso(2026, 11, day)
            val bd = GstCalculator.calculate(baseTaxable, 900, 900)
            sumTaxable += bd.taxablePaise
            sumSgst += bd.sgstPaise
            sumCgst += bd.cgstPaise
            sumTotal += bd.grandTotalPaise

            list.add(
                BillTransaction(
                    serialNumber = serial,
                    invoiceNumber = "INV-$serial",
                    customerName = names[i % names.size],
                    accountNumber = accounts[i % accounts.size],
                    billingDateIso = dateIso,
                    taxableAmountPaise = bd.taxablePaise,
                    sgstRateBps = 900,
                    sgstAmountPaise = bd.sgstPaise,
                    cgstRateBps = 900,
                    cgstAmountPaise = bd.cgstPaise,
                    grandTotalPaise = bd.grandTotalPaise
                )
            )
        }

        val remTaxable = 19_960_712L - sumTaxable
        val remSgst = 1_796_494L - sumSgst
        val remCgst = 1_796_494L - sumCgst
        val remTotal = 23_553_700L - sumTotal

        list.add(
            BillTransaction(
                serialNumber = 32000L,
                invoiceNumber = "INV-32000",
                customerName = "முருகன் டிரேடர்ஸ்",
                accountNumber = "AC-101",
                billingDateIso = "2026-11-19",
                taxableAmountPaise = remTaxable,
                sgstRateBps = 900,
                sgstAmountPaise = remSgst,
                cgstRateBps = 900,
                cgstAmountPaise = remCgst,
                grandTotalPaise = remTotal
            )
        )
        return list
    }
}
