package com.example.data.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.domain.model.BillTransaction
import com.example.domain.model.BusinessSettings
import com.example.domain.model.CurrencyUtils
import com.example.domain.model.DateUtils
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

class PdfInvoiceGenerator(private val context: Context) {

    companion object {
        const val PAGE_WIDTH = 595   // A4 width in points (72 dpi)
        const val PAGE_HEIGHT = 842  // A4 height in points
        private const val MARGIN = 40f
    }

    fun writePdfToStream(
        bill: BillTransaction,
        settings: BusinessSettings,
        outputStream: OutputStream
    ) {
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = document.startPage(pageInfo)
            drawInvoice(page.canvas, bill, settings)
            document.finishPage(page)
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    fun createShareablePdfUri(bill: BillTransaction, settings: BusinessSettings): android.net.Uri {
        val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeInvoice = bill.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(pdfDir, "Invoice_${safeInvoice}_${bill.serialNumber}.pdf")
        FileOutputStream(file).use { out ->
            writePdfToStream(bill, settings, out)
        }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun printInvoice(bill: BillTransaction, settings: BusinessSettings) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "GST Invoice ${bill.invoiceNumber}"
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("Invoice_${bill.invoiceNumber}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        writePdfToStream(bill, settings, out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    internal fun drawInvoice(
        canvas: Canvas,
        bill: BillTransaction,
        settings: BusinessSettings
    ) {
        val contentWidth = PAGE_WIDTH - MARGIN * 2

        val primaryBlue = Color.parseColor("#155EEF")
        val darkText = Color.parseColor("#111827")
        val mutedText = Color.parseColor("#4B5563")
        val borderColor = Color.parseColor("#E5E7EB")
        val softBg = Color.parseColor("#F8FAFC")
        val accentBg = Color.parseColor("#EFF6FF")

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = borderColor
            strokeWidth = 1f
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 10.5f
        }
        val sectionLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 11.5f
        }
        val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkText
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rightBodyPaint = TextPaint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBoldPaint = TextPaint(boldBodyPaint).apply { textAlign = Paint.Align.RIGHT }

        // Top Banner
        fillPaint.color = primaryBlue
        canvas.drawRoundRect(
            RectF(MARGIN, MARGIN, PAGE_WIDTH - MARGIN, MARGIN + 86f),
            10f,
            10f,
            fillPaint
        )

        val businessTitle = settings.businessName.ifBlank { "TAX INVOICE" }
        canvas.drawText(businessTitle, MARGIN + 18f, MARGIN + 34f, titlePaint)

        val subLines = buildList {
            if (settings.businessAddress.isNotBlank()) add(settings.businessAddress)
            val contactParts = buildList {
                if (settings.gstin.isNotBlank()) add("GSTIN: ${settings.gstin}")
                if (settings.phoneNumber.isNotBlank()) add("Phone: ${settings.phoneNumber}")
            }
            if (contactParts.isNotEmpty()) add(contactParts.joinToString("  |  "))
        }
        var subY = MARGIN + 53f
        for (line in subLines.take(2)) {
            canvas.drawText(line, MARGIN + 18f, subY, headerSubPaint)
            subY += 15f
        }

        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("TAX INVOICE", PAGE_WIDTH - MARGIN - 18f, MARGIN + 32f, badgePaint)
        canvas.drawText(
            DateUtils.isoToDisplay(bill.billingDateIso),
            PAGE_WIDTH - MARGIN - 18f,
            MARGIN + 52f,
            TextPaint(headerSubPaint).apply { textAlign = Paint.Align.RIGHT }
        )

        // Customer & Invoice Meta Cards
        var cursorY = MARGIN + 106f
        val cardHeight = 96f
        val halfWidth = (contentWidth - 14f) / 2f

        fillPaint.color = softBg
        val leftCard = RectF(MARGIN, cursorY, MARGIN + halfWidth, cursorY + cardHeight)
        val rightCard = RectF(MARGIN + halfWidth + 14f, cursorY, PAGE_WIDTH - MARGIN, cursorY + cardHeight)
        canvas.drawRoundRect(leftCard, 8f, 8f, fillPaint)
        canvas.drawRoundRect(leftCard, 8f, 8f, strokePaint)
        canvas.drawRoundRect(rightCard, 8f, 8f, fillPaint)
        canvas.drawRoundRect(rightCard, 8f, 8f, strokePaint)

        canvas.drawText("BILLED TO", leftCard.left + 14f, leftCard.top + 20f, sectionLabelPaint)
        drawWrappedText(
            canvas = canvas,
            text = bill.customerName,
            paint = boldBodyPaint,
            x = leftCard.left + 14f,
            y = leftCard.top + 28f,
            width = (halfWidth - 28f).toInt()
        )
        if (settings.pdfShowAccountNumber) {
            canvas.drawText(
                "Account No: ${bill.accountNumber}",
                leftCard.left + 14f,
                leftCard.bottom - 14f,
                bodyPaint
            )
        }

        canvas.drawText("INVOICE DETAILS", rightCard.left + 14f, rightCard.top + 20f, sectionLabelPaint)
        canvas.drawText("Invoice No: ${bill.invoiceNumber}", rightCard.left + 14f, rightCard.top + 42f, boldBodyPaint)
        if (settings.pdfShowSerialNumber) {
            canvas.drawText("Serial No: ${bill.serialNumber}", rightCard.left + 14f, rightCard.top + 61f, bodyPaint)
        }
        canvas.drawText(
            "Date: ${DateUtils.isoToDisplay(bill.billingDateIso)}",
            rightCard.left + 14f,
            rightCard.bottom - 14f,
            bodyPaint
        )

        cursorY += cardHeight + 24f

        // Tax Breakdown Table Header
        fillPaint.color = accentBg
        val tableHeader = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 34f)
        canvas.drawRoundRect(tableHeader, 6f, 6f, fillPaint)
        canvas.drawText("PARTICULARS", MARGIN + 14f, cursorY + 21f, sectionLabelPaint)
        canvas.drawText("RATE", PAGE_WIDTH - MARGIN - 150f, cursorY + 21f, TextPaint(sectionLabelPaint).apply {
            textAlign = Paint.Align.RIGHT
        })
        canvas.drawText("AMOUNT (${settings.currencySymbol})", PAGE_WIDTH - MARGIN - 14f, cursorY + 21f, TextPaint(sectionLabelPaint).apply {
            textAlign = Paint.Align.RIGHT
        })

        cursorY += 44f
        val sym = settings.currencySymbol

        fun drawRow(label: String, rateText: String, amountPaise: Long) {
            canvas.drawText(label, MARGIN + 14f, cursorY + 18f, bodyPaint)
            canvas.drawText(rateText, PAGE_WIDTH - MARGIN - 150f, cursorY + 18f, rightBodyPaint)
            canvas.drawText(CurrencyUtils.formatInr(amountPaise, sym), PAGE_WIDTH - MARGIN - 14f, cursorY + 18f, rightBodyPaint)
            canvas.drawLine(MARGIN, cursorY + 30f, PAGE_WIDTH - MARGIN, cursorY + 30f, strokePaint)
            cursorY += 36f
        }

        drawRow(
            label = if (bill.description.isNotBlank()) "Taxable Value (${bill.description})" else "Taxable Amount (Amount 1)",
            rateText = "Base",
            amountPaise = bill.taxableAmountPaise
        )
        drawRow(
            label = "SGST (Amount 2)",
            rateText = CurrencyUtils.bpsToDisplayPercent(bill.sgstRateBps),
            amountPaise = bill.sgstAmountPaise
        )
        drawRow(
            label = "CGST (Amount 3)",
            rateText = CurrencyUtils.bpsToDisplayPercent(bill.cgstRateBps),
            amountPaise = bill.cgstAmountPaise
        )

        cursorY += 12f

        // Grand Total Box
        fillPaint.color = primaryBlue
        val totalBox = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 50f)
        canvas.drawRoundRect(totalBox, 8f, 8f, fillPaint)
        canvas.drawText(
            "GRAND TOTAL",
            MARGIN + 18f,
            cursorY + 30f,
            TextPaint(titlePaint).apply { textSize = 14f }
        )
        canvas.drawText(
            CurrencyUtils.formatInr(bill.grandTotalPaise, sym),
            PAGE_WIDTH - MARGIN - 18f,
            cursorY + 31f,
            TextPaint(titlePaint).apply {
                textSize = 18f
                textAlign = Paint.Align.RIGHT
            }
        )

        cursorY += 80f

        // Summary Verification Block
        canvas.drawText(
            "Tax Summary: Taxable ${CurrencyUtils.formatInr(bill.taxableAmountPaise, sym)} + " +
                "SGST ${CurrencyUtils.formatInr(bill.sgstAmountPaise, sym)} + " +
                "CGST ${CurrencyUtils.formatInr(bill.cgstAmountPaise, sym)} = " +
                CurrencyUtils.formatInr(bill.grandTotalPaise, sym),
            MARGIN,
            cursorY,
            TextPaint(sectionLabelPaint).apply { typeface = Typeface.DEFAULT }
        )

        // Footer Note
        if (settings.pdfFooterNote.isNotBlank()) {
            canvas.drawLine(MARGIN, PAGE_HEIGHT - 86f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 86f, strokePaint)
            canvas.drawText(settings.pdfFooterNote, MARGIN, PAGE_HEIGHT - 60f, bodyPaint)
        }
        canvas.drawText(
            "Authorized Signatory",
            PAGE_WIDTH - MARGIN,
            PAGE_HEIGHT - 60f,
            rightBoldPaint
        )
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int
    ) {
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(40))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
