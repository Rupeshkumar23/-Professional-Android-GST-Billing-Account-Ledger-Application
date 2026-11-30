package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.backup.DatabaseBackupManager
import com.example.data.excel.ExcelWorkbookReader
import com.example.data.excel.ExcelWorkbookWriter
import com.example.data.local.BillTransactionEntity
import com.example.data.local.BusinessSettingsEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.GstLedgerDatabase
import com.example.data.pdf.PdfInvoiceGenerator
import com.example.domain.model.AccountSummary
import com.example.domain.model.BackupPreview
import com.example.domain.model.BillTransaction
import com.example.domain.model.BusinessSettings
import com.example.domain.model.Customer
import com.example.domain.model.CustomerSummary
import com.example.domain.model.DailySummary
import com.example.domain.model.DashboardSummary
import com.example.domain.model.DateUtils
import com.example.domain.model.ExcelImportPreview
import com.example.domain.model.ExcelImportResult
import com.example.domain.model.GstCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream

class LedgerRepository(
    private val context: Context,
    private val database: GstLedgerDatabase,
    private val excelReader: ExcelWorkbookReader = ExcelWorkbookReader(),
    private val excelWriter: ExcelWorkbookWriter = ExcelWorkbookWriter(),
    private val pdfGenerator: PdfInvoiceGenerator = PdfInvoiceGenerator(context),
    private val backupManager: DatabaseBackupManager = DatabaseBackupManager()
) {
    private val customerDao = database.customerDao()
    private val billDao = database.billTransactionDao()
    private val settingsDao = database.businessSettingsDao()

    val settings: Flow<BusinessSettings> = settingsDao.observeSettings().map { entity ->
        (entity ?: BusinessSettingsEntity()).toDomain()
    }

    val allTransactions: Flow<List<BillTransaction>> = billDao.observeAllTransactions().map { list ->
        list.map { it.toDomain() }
    }

    val customersWithStats: Flow<List<CustomerSummary>> = customerDao.observeCustomersWithStats().map { rows ->
        rows.map { row ->
            CustomerSummary(
                customer = row.customer.toDomain(),
                transactionCount = row.transactionCount,
                totalBillingPaise = row.totalBillingPaise
            )
        }
    }

    val nextSuggestedSerial: Flow<Long> = billDao.observeMaxSerialNumber().map { maxSerial ->
        if (maxSerial <= 0L) 1L else maxSerial + 1L
    }

    val dailySummaries: Flow<List<DailySummary>> = billDao.observeDailySummaries().map { rows ->
        rows.map { r ->
            DailySummary(
                billingDateIso = r.billingDateIso,
                transactionCount = r.transactionCount,
                totalTaxablePaise = r.totalTaxablePaise,
                totalSgstPaise = r.totalSgstPaise,
                totalCgstPaise = r.totalCgstPaise,
                grandTotalPaise = r.grandTotalPaise
            )
        }
    }

    val accountSummaries: Flow<List<AccountSummary>> = billDao.observeAccountSummaries().map { rows ->
        val grandTotalAll = rows.sumOf { it.grandTotalPaise }.coerceAtLeast(1L)
        rows.map { r ->
            AccountSummary(
                accountNumber = r.accountNumberSnapshot,
                transactionCount = r.transactionCount,
                totalBillingPaise = r.grandTotalPaise,
                totalTaxablePaise = r.totalTaxablePaise,
                totalSgstPaise = r.totalSgstPaise,
                totalCgstPaise = r.totalCgstPaise,
                sharePercentage = (r.grandTotalPaise.toDouble() * 100.0) / grandTotalAll.toDouble()
            )
        }
    }

    val dashboardSummary: Flow<DashboardSummary> = combine(
        billDao.observeAllTransactions(),
        customerDao.observeCustomerCount()
    ) { bills, customerCount ->
        val today = DateUtils.todayIso()
        val currentMonth = DateUtils.currentYearMonthIso()

        var todayTotal = 0L
        var todayCount = 0
        var totalTaxable = 0L
        var totalSgst = 0L
        var totalCgst = 0L
        var grandTotal = 0L
        var monthlyTotal = 0L

        for (b in bills) {
            totalTaxable += b.taxableAmountPaise
            totalSgst += b.sgstAmountPaise
            totalCgst += b.cgstAmountPaise
            grandTotal += b.grandTotalPaise
            if (b.billingDateIso == today) {
                todayTotal += b.grandTotalPaise
                todayCount++
            }
            if (b.billingDateIso.startsWith(currentMonth)) {
                monthlyTotal += b.grandTotalPaise
            }
        }

        DashboardSummary(
            todayTotalBillingPaise = todayTotal,
            todayTransactionCount = todayCount,
            totalTaxablePaise = totalTaxable,
            totalSgstPaise = totalSgst,
            totalCgstPaise = totalCgst,
            grandTotalPaise = grandTotal,
            monthlyBillingPaise = monthlyTotal,
            totalTransactions = bills.size,
            totalCustomers = customerCount
        )
    }

    fun observeBillById(billId: Long): Flow<BillTransaction?> =
        billDao.observeById(billId).map { it?.toDomain() }

    fun observeTransactionsByCustomer(customerId: Long): Flow<List<BillTransaction>> =
        billDao.observeByCustomerId(customerId).map { list -> list.map { it.toDomain() } }

    fun observeTransactionsByAccount(accountNumber: String): Flow<List<BillTransaction>> =
        billDao.observeByAccountNumber(accountNumber).map { list -> list.map { it.toDomain() } }

    fun observeTransactionsByDate(dateIso: String): Flow<List<BillTransaction>> =
        billDao.observeByDate(dateIso).map { list -> list.map { it.toDomain() } }

    suspend fun getBillById(billId: Long): BillTransaction? = withContext(Dispatchers.IO) {
        billDao.getById(billId)?.toDomain()
    }

    suspend fun getSettingsOnce(): BusinessSettings = withContext(Dispatchers.IO) {
        (settingsDao.getSettings() ?: BusinessSettingsEntity()).toDomain()
    }

    suspend fun saveSettings(settings: BusinessSettings) = withContext(Dispatchers.IO) {
        settingsDao.upsert(settings.toEntity())
    }

    suspend fun saveBill(
        editingBillId: Long? = null,
        serialNumber: Long,
        invoiceNumber: String,
        billingDateIso: String,
        selectedCustomerId: Long?,
        customerName: String,
        accountNumber: String,
        taxablePaise: Long,
        sgstRateBps: Int,
        cgstRateBps: Int,
        description: String
    ): Result<BillTransaction> = withContext(Dispatchers.IO) {
        try {
            val cleanName = customerName.trim()
            val cleanAccount = accountNumber.trim()
            val cleanInvoice = invoiceNumber.trim()
            val excludeId = editingBillId ?: -1L

            if (serialNumber <= 0L) {
                return@withContext Result.failure(IllegalArgumentException("Serial number must be greater than 0."))
            }
            if (cleanInvoice.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Invoice number is required."))
            }
            if (cleanName.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Customer name is required."))
            }
            if (cleanAccount.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Account number is required."))
            }
            if (taxablePaise <= 0L) {
                return@withContext Result.failure(IllegalArgumentException("Taxable amount must be greater than 0."))
            }

            val savedEntity = database.withTransaction {
                if (billDao.countBySerialExcludingId(serialNumber, excludeId) > 0) {
                    throw IllegalStateException("Duplicate serial number $serialNumber already exists.")
                }
                if (billDao.countByInvoiceExcludingId(cleanInvoice, excludeId) > 0) {
                    throw IllegalStateException("Duplicate invoice number '$cleanInvoice' already exists.")
                }

                val now = System.currentTimeMillis()
                val resolvedCustomerId = resolveOrCreateCustomer(
                    selectedCustomerId = selectedCustomerId,
                    name = cleanName,
                    accountNumber = cleanAccount,
                    now = now
                )

                val breakdown = GstCalculator.calculate(
                    taxablePaise = taxablePaise,
                    sgstRateBps = sgstRateBps,
                    cgstRateBps = cgstRateBps
                )

                val existing = editingBillId?.let { billDao.getById(it) }
                if (existing != null) {
                    val updated = existing.copy(
                        serialNumber = serialNumber,
                        invoiceNumber = cleanInvoice,
                        customerId = resolvedCustomerId,
                        customerNameSnapshot = cleanName,
                        accountNumberSnapshot = cleanAccount,
                        billingDateIso = billingDateIso,
                        taxableAmountPaise = breakdown.taxablePaise,
                        sgstRateBps = breakdown.sgstRateBps,
                        sgstAmountPaise = breakdown.sgstPaise,
                        cgstRateBps = breakdown.cgstRateBps,
                        cgstAmountPaise = breakdown.cgstPaise,
                        grandTotalPaise = breakdown.grandTotalPaise,
                        description = description.trim(),
                        updatedAt = now
                    )
                    billDao.update(updated)
                    updated
                } else {
                    val entity = BillTransactionEntity(
                        serialNumber = serialNumber,
                        invoiceNumber = cleanInvoice,
                        customerId = resolvedCustomerId,
                        customerNameSnapshot = cleanName,
                        accountNumberSnapshot = cleanAccount,
                        billingDateIso = billingDateIso,
                        taxableAmountPaise = breakdown.taxablePaise,
                        sgstRateBps = breakdown.sgstRateBps,
                        sgstAmountPaise = breakdown.sgstPaise,
                        cgstRateBps = breakdown.cgstRateBps,
                        cgstAmountPaise = breakdown.cgstPaise,
                        grandTotalPaise = breakdown.grandTotalPaise,
                        description = description.trim(),
                        createdAt = now,
                        updatedAt = now
                    )
                    val id = billDao.insert(entity)
                    entity.copy(id = id)
                }
            }

            Result.success(savedEntity.toDomain())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun resolveOrCreateCustomer(
        selectedCustomerId: Long?,
        name: String,
        accountNumber: String,
        now: Long
    ): Long {
        if (selectedCustomerId != null) {
            val existingById = customerDao.getById(selectedCustomerId)
            if (existingById != null &&
                existingById.name == name &&
                existingById.accountNumber == accountNumber
            ) {
                return existingById.id
            }
        }
        val exactMatch = customerDao.findByNameAndAccount(name, accountNumber)
        if (exactMatch != null) return exactMatch.id

        return customerDao.insert(
            CustomerEntity(
                name = name,
                accountNumber = accountNumber,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteBill(billId: Long) = withContext(Dispatchers.IO) {
        billDao.deleteById(billId)
    }

    suspend fun saveCustomer(customer: Customer): Result<Customer> = withContext(Dispatchers.IO) {
        try {
            val cleanName = customer.name.trim()
            val cleanAccount = customer.accountNumber.trim()
            if (cleanName.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Customer name is required."))
            }
            if (cleanAccount.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Account number is required."))
            }
            val now = System.currentTimeMillis()
            val saved = if (customer.id > 0L) {
                val updated = customer.copy(
                    name = cleanName,
                    accountNumber = cleanAccount,
                    phone = customer.phone.trim(),
                    notes = customer.notes.trim(),
                    updatedAt = now
                )
                customerDao.update(updated.toEntity())
                updated
            } else {
                val entity = CustomerEntity(
                    name = cleanName,
                    accountNumber = cleanAccount,
                    phone = customer.phone.trim(),
                    notes = customer.notes.trim(),
                    createdAt = now,
                    updatedAt = now
                )
                val id = customerDao.insert(entity)
                entity.copy(id = id).toDomain()
            }
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(customerId: Long) = withContext(Dispatchers.IO) {
        customerDao.deleteById(customerId)
    }

    suspend fun inspectExcelWorkbook(inputStream: InputStream): Result<ExcelImportPreview> =
        withContext(Dispatchers.IO) {
            try {
                val existingSerials = billDao.getAllSerialNumbers().toHashSet()
                val preview = excelReader.parseWorkbook(inputStream, existingSerials)
                Result.success(preview)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun commitExcelImport(preview: ExcelImportPreview): Result<ExcelImportResult> =
        withContext(Dispatchers.IO) {
            try {
                val result = database.withTransaction {
                    val settings = settingsDao.getSettings() ?: BusinessSettingsEntity()
                    val existingSerials = billDao.getAllSerialNumbers().toHashSet()
                    val customerCache = customerDao.getAllOnce()
                        .associateBy { it.name to it.accountNumber }
                        .toMutableMap()

                    val toInsert = mutableListOf<BillTransactionEntity>()
                    var skippedDupes = preview.duplicateSerialNumbers.size
                    val now = System.currentTimeMillis()

                    for (row in preview.validRows) {
                        if (row.serialNumber in existingSerials) {
                            skippedDupes++
                            continue
                        }
                        val key = row.customerName to row.accountNumber
                        val customerId = customerCache[key]?.id ?: run {
                            val newCustomer = CustomerEntity(
                                name = row.customerName,
                                accountNumber = row.accountNumber,
                                createdAt = now,
                                updatedAt = now
                            )
                            val newId = customerDao.insert(newCustomer)
                            customerCache[key] = newCustomer.copy(id = newId)
                            newId
                        }

                        var candidateInvoice = "${settings.invoicePrefix}${row.serialNumber}"
                        if (billDao.countByInvoiceExcludingId(candidateInvoice, -1L) > 0) {
                            candidateInvoice = "${settings.invoicePrefix}${row.serialNumber}-$now"
                        }

                        val sgstRateBps = GstCalculator.inferRateBps(
                            taxablePaise = row.taxableAmountPaise,
                            taxPaise = row.sgstAmountPaise,
                            defaultRateBps = settings.defaultSgstRateBps
                        )
                        val cgstRateBps = GstCalculator.inferRateBps(
                            taxablePaise = row.taxableAmountPaise,
                            taxPaise = row.cgstAmountPaise,
                            defaultRateBps = settings.defaultCgstRateBps
                        )

                        existingSerials.add(row.serialNumber)
                        toInsert.add(
                            BillTransactionEntity(
                                serialNumber = row.serialNumber,
                                invoiceNumber = candidateInvoice,
                                customerId = customerId,
                                customerNameSnapshot = row.customerName,
                                accountNumberSnapshot = row.accountNumber,
                                billingDateIso = row.billingDateIso,
                                taxableAmountPaise = row.taxableAmountPaise,
                                sgstRateBps = sgstRateBps,
                                sgstAmountPaise = row.sgstAmountPaise,
                                cgstRateBps = cgstRateBps,
                                cgstAmountPaise = row.cgstAmountPaise,
                                grandTotalPaise = row.grandTotalPaise,
                                description = "",
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                    }

                    val insertedIds = if (toInsert.isNotEmpty()) {
                        billDao.insertIgnoreBatch(toInsert)
                    } else {
                        emptyList()
                    }
                    val actualInserted = insertedIds.count { it != -1L }

                    ExcelImportResult(
                        importedCount = actualInserted,
                        skippedDuplicateCount = skippedDupes,
                        invalidCount = preview.invalidRows.size
                    )
                }
                Result.success(result)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun exportTransactionsToStream(
        outputStream: OutputStream,
        fromDateIso: String? = null,
        toDateIso: String? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val all = billDao.getAllOnce().map { it.toDomain() }
            val filtered = all.filter { tx ->
                val afterStart = fromDateIso == null || tx.billingDateIso >= fromDateIso
                val beforeEnd = toDateIso == null || tx.billingDateIso <= toDateIso
                afterStart && beforeEnd
            }
            excelWriter.writeTransactionsWorkbook(outputStream, filtered)
            Result.success(filtered.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportDailySummariesToStream(
        outputStream: OutputStream,
        summaries: List<DailySummary>
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            excelWriter.writeDailySummariesWorkbook(outputStream, summaries)
            Result.success(summaries.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportAccountSummariesToStream(
        outputStream: OutputStream,
        summaries: List<AccountSummary>
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            excelWriter.writeAccountSummariesWorkbook(outputStream, summaries)
            Result.success(summaries.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun writePdfToStream(
        bill: BillTransaction,
        outputStream: OutputStream
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val settings = getSettingsOnce()
            pdfGenerator.writePdfToStream(bill, settings, outputStream)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createShareablePdfUri(bill: BillTransaction): Result<Uri> =
        withContext(Dispatchers.IO) {
            try {
                val settings = getSettingsOnce()
                Result.success(pdfGenerator.createShareablePdfUri(bill, settings))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun printBill(bill: BillTransaction) {
        val settings = getSettingsOnce()
        withContext(Dispatchers.Main) {
            pdfGenerator.printInvoice(bill, settings)
        }
    }

    suspend fun createBackupJson(): String = withContext(Dispatchers.IO) {
        val settings = settingsDao.getSettings() ?: BusinessSettingsEntity()
        val customers = customerDao.getAllOnce()
        val transactions = billDao.getAllOnce()
        backupManager.serializeToJson(settings, customers, transactions)
    }

    suspend fun inspectBackup(rawJson: String): Result<BackupPreview> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(backupManager.inspectBackupJson(rawJson))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun restoreBackup(rawJson: String, replaceAll: Boolean): Result<Int> =
        withContext(Dispatchers.IO) {
            try {
                val parsed = backupManager.parseBackupJson(rawJson)
                val restoredCount = database.withTransaction {
                    if (replaceAll) {
                        billDao.deleteAll()
                        customerDao.deleteAll()
                        parsed.settings?.let { settingsDao.upsert(it) }
                    } else if (parsed.settings != null) {
                        val current = settingsDao.getSettings()
                        if (current == null || current.businessName.isBlank()) {
                            settingsDao.upsert(parsed.settings)
                        }
                    }

                    val existingCustomers = customerDao.getAllOnce()
                        .associateBy { it.name to it.accountNumber }
                        .toMutableMap()
                    val oldToNewCustomerId = mutableMapOf<Long, Long>()

                    for (c in parsed.customers) {
                        val key = c.name to c.accountNumber
                        val existing = existingCustomers[key]
                        if (existing != null) {
                            oldToNewCustomerId[c.id] = existing.id
                        } else {
                            val newId = customerDao.insert(c.copy(id = 0L))
                            existingCustomers[key] = c.copy(id = newId)
                            oldToNewCustomerId[c.id] = newId
                        }
                    }

                    val existingSerials = billDao.getAllSerialNumbers().toHashSet()
                    val toInsert = mutableListOf<BillTransactionEntity>()
                    for (tx in parsed.transactions) {
                        if (tx.serialNumber in existingSerials) continue
                        val mappedCustomerId = tx.customerId?.let { oldToNewCustomerId[it] }
                            ?: existingCustomers[tx.customerNameSnapshot to tx.accountNumberSnapshot]?.id
                        existingSerials.add(tx.serialNumber)
                        toInsert.add(
                            tx.copy(
                                id = 0L,
                                customerId = mappedCustomerId
                            )
                        )
                    }

                    if (toInsert.isNotEmpty()) {
                        billDao.insertIgnoreBatch(toInsert).count { it != -1L }
                    } else {
                        0
                    }
                }
                Result.success(restoredCount)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}

private fun CustomerEntity.toDomain() = Customer(
    id = id,
    name = name,
    accountNumber = accountNumber,
    phone = phone,
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun Customer.toEntity() = CustomerEntity(
    id = id,
    name = name,
    accountNumber = accountNumber,
    phone = phone,
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun BillTransactionEntity.toDomain() = BillTransaction(
    id = id,
    serialNumber = serialNumber,
    invoiceNumber = invoiceNumber,
    customerId = customerId,
    customerName = customerNameSnapshot,
    accountNumber = accountNumberSnapshot,
    billingDateIso = billingDateIso,
    taxableAmountPaise = taxableAmountPaise,
    sgstRateBps = sgstRateBps,
    sgstAmountPaise = sgstAmountPaise,
    cgstRateBps = cgstRateBps,
    cgstAmountPaise = cgstAmountPaise,
    grandTotalPaise = grandTotalPaise,
    description = description,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun BusinessSettingsEntity.toDomain() = BusinessSettings(
    businessName = businessName,
    businessAddress = businessAddress,
    gstin = gstin,
    phoneNumber = phoneNumber,
    invoicePrefix = invoicePrefix,
    defaultSgstRateBps = defaultSgstRateBps,
    defaultCgstRateBps = defaultCgstRateBps,
    currencyCode = currencyCode,
    currencySymbol = currencySymbol,
    pdfFooterNote = pdfFooterNote,
    pdfShowAccountNumber = pdfShowAccountNumber,
    pdfShowSerialNumber = pdfShowSerialNumber
)

private fun BusinessSettings.toEntity() = BusinessSettingsEntity(
    id = 1,
    businessName = businessName,
    businessAddress = businessAddress,
    gstin = gstin,
    phoneNumber = phoneNumber,
    invoicePrefix = invoicePrefix,
    defaultSgstRateBps = defaultSgstRateBps,
    defaultCgstRateBps = defaultCgstRateBps,
    currencyCode = currencyCode,
    currencySymbol = currencySymbol,
    pdfFooterNote = pdfFooterNote,
    pdfShowAccountNumber = pdfShowAccountNumber,
    pdfShowSerialNumber = pdfShowSerialNumber
)
