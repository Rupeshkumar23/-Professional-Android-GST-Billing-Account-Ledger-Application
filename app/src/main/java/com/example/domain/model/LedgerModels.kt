package com.example.domain.model

data class Customer(
    val id: Long = 0L,
    val name: String,
    val accountNumber: String,
    val phone: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class CustomerSummary(
    val customer: Customer,
    val transactionCount: Int,
    val totalBillingPaise: Long
)

data class BillTransaction(
    val id: Long = 0L,
    val serialNumber: Long,
    val invoiceNumber: String,
    val customerId: Long? = null,
    val customerName: String,
    val accountNumber: String,
    val billingDateIso: String,
    val taxableAmountPaise: Long,
    val sgstRateBps: Int,
    val sgstAmountPaise: Long,
    val cgstRateBps: Int,
    val cgstAmountPaise: Long,
    val grandTotalPaise: Long,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class BusinessSettings(
    val businessName: String = "",
    val businessAddress: String = "",
    val gstin: String = "",
    val phoneNumber: String = "",
    val invoicePrefix: String = "INV-",
    val defaultSgstRateBps: Int = 900,
    val defaultCgstRateBps: Int = 900,
    val currencyCode: String = "INR",
    val currencySymbol: String = "₹",
    val pdfFooterNote: String = "Thank you for your business!",
    val pdfShowAccountNumber: Boolean = true,
    val pdfShowSerialNumber: Boolean = true
)

data class DashboardSummary(
    val todayTotalBillingPaise: Long = 0L,
    val todayTransactionCount: Int = 0,
    val totalTaxablePaise: Long = 0L,
    val totalSgstPaise: Long = 0L,
    val totalCgstPaise: Long = 0L,
    val grandTotalPaise: Long = 0L,
    val monthlyBillingPaise: Long = 0L,
    val totalTransactions: Int = 0,
    val totalCustomers: Int = 0
)

data class DailySummary(
    val billingDateIso: String,
    val transactionCount: Int,
    val totalTaxablePaise: Long,
    val totalSgstPaise: Long,
    val totalCgstPaise: Long,
    val grandTotalPaise: Long
)

data class AccountSummary(
    val accountNumber: String,
    val transactionCount: Int,
    val totalBillingPaise: Long,
    val totalTaxablePaise: Long,
    val totalSgstPaise: Long,
    val totalCgstPaise: Long,
    val sharePercentage: Double
)

data class PeriodSummary(
    val periodKey: String,
    val periodLabel: String,
    val transactionCount: Int,
    val totalTaxablePaise: Long,
    val totalSgstPaise: Long,
    val totalCgstPaise: Long,
    val grandTotalPaise: Long
)

data class LedgerTotals(
    val count: Int = 0,
    val totalTaxablePaise: Long = 0L,
    val totalSgstPaise: Long = 0L,
    val totalCgstPaise: Long = 0L,
    val grandTotalPaise: Long = 0L
)

data class ExcelImportRow(
    val rowNumber: Int,
    val serialNumber: Long,
    val billingDateIso: String,
    val customerName: String,
    val accountNumber: String,
    val taxableAmountPaise: Long,
    val sgstAmountPaise: Long,
    val cgstAmountPaise: Long,
    val grandTotalPaise: Long
)

data class InvalidExcelRow(
    val rowNumber: Int,
    val reason: String,
    val rawPreview: String
)

data class ExcelImportPreview(
    val sheetName: String,
    val validRows: List<ExcelImportRow>,
    val duplicateSerialNumbers: List<Long>,
    val skippedSummaryRows: Int,
    val invalidRows: List<InvalidExcelRow>,
    val previewTaxablePaise: Long,
    val previewSgstPaise: Long,
    val previewCgstPaise: Long,
    val previewGrandTotalPaise: Long
)

data class ExcelImportResult(
    val importedCount: Int,
    val skippedDuplicateCount: Int,
    val invalidCount: Int
)

enum class ExcelExportType(val title: String, val subtitle: String) {
    ALL_TRANSACTIONS("All Transactions", "Full Account Ledger (8 columns + summary)"),
    FILTERED_TRANSACTIONS("Date-Filtered Transactions", "Transactions in selected date range"),
    DAILY_SUMMARIES("Daily Summaries", "Date-wise billing and GST breakdown"),
    ACCOUNT_SUMMARIES("Account-Wise Summaries", "Account totals and billing share %")
}

data class BackupPreview(
    val exportedAtMillis: Long,
    val customerCount: Int,
    val transactionCount: Int,
    val hasSettings: Boolean,
    val rawJson: String
)
