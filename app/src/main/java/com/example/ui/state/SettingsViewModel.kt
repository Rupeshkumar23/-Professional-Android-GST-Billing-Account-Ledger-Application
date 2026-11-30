package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.LedgerRepository
import com.example.domain.model.BackupPreview
import com.example.domain.model.BusinessSettings
import com.example.domain.model.CurrencyUtils
import com.example.domain.model.ExcelExportType
import com.example.domain.model.ExcelImportPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream

data class SettingsUiState(
    val settings: BusinessSettings = BusinessSettings(),
    val importPreview: ExcelImportPreview? = null,
    val backupPreview: BackupPreview? = null,
    val pendingExportType: ExcelExportType = ExcelExportType.ALL_TRANSACTIONS,
    val exportFromDateIso: String? = null,
    val exportToDateIso: String? = null,
    val isBusy: Boolean = false,
    val statusMessage: String? = null
)

class SettingsViewModel(
    private val repository: LedgerRepository
) : ViewModel() {

    private val _transient = MutableStateFlow(SettingsUiState())

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.settings,
        _transient
    ) { settings, transient ->
        transient.copy(settings = settings)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun saveSettings(
        businessName: String,
        businessAddress: String,
        gstin: String,
        phoneNumber: String,
        invoicePrefix: String,
        sgstPercentText: String,
        cgstPercentText: String,
        pdfFooterNote: String,
        pdfShowAccountNumber: Boolean,
        pdfShowSerialNumber: Boolean
    ) {
        val sgstBps = CurrencyUtils.parsePercentToBpsOrNull(sgstPercentText)
        val cgstBps = CurrencyUtils.parsePercentToBpsOrNull(cgstPercentText)
        if (sgstBps == null || cgstBps == null) {
            _transient.update { it.copy(statusMessage = "Please enter valid SGST and CGST percentages (0–100%).") }
            return
        }
        viewModelScope.launch {
            val current = repository.getSettingsOnce()
            repository.saveSettings(
                current.copy(
                    businessName = businessName.trim(),
                    businessAddress = businessAddress.trim(),
                    gstin = gstin.trim().uppercase(),
                    phoneNumber = phoneNumber.trim(),
                    invoicePrefix = invoicePrefix.trim().ifEmpty { "INV-" },
                    defaultSgstRateBps = sgstBps,
                    defaultCgstRateBps = cgstBps,
                    pdfFooterNote = pdfFooterNote.trim(),
                    pdfShowAccountNumber = pdfShowAccountNumber,
                    pdfShowSerialNumber = pdfShowSerialNumber
                )
            )
            _transient.update { it.copy(statusMessage = "Settings saved successfully.") }
        }
    }

    fun inspectExcelFile(openInputStream: () -> InputStream?) {
        _transient.update { it.copy(isBusy = true, statusMessage = null) }
        viewModelScope.launch {
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val stream = openInputStream()
                    ?: return@withContext Result.failure(IllegalStateException("Unable to open selected Excel file."))
                stream.use { repository.inspectExcelWorkbook(it) }
            }
            result.fold(
                onSuccess = { preview ->
                    _transient.update {
                        it.copy(isBusy = false, importPreview = preview)
                    }
                },
                onFailure = { err ->
                    _transient.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = "Excel read failed: ${err.message}"
                        )
                    }
                }
            )
        }
    }

    fun confirmExcelImport() {
        val preview = _transient.value.importPreview ?: return
        _transient.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            val result = repository.commitExcelImport(preview)
            result.fold(
                onSuccess = { res ->
                    _transient.update {
                        it.copy(
                            isBusy = false,
                            importPreview = null,
                            statusMessage = "Imported ${res.importedCount} bills " +
                                "(${res.skippedDuplicateCount} duplicates skipped, ${res.invalidCount} invalid rows)."
                        )
                    }
                },
                onFailure = { err ->
                    _transient.update {
                        it.copy(
                            isBusy = false,
                            importPreview = null,
                            statusMessage = "Import failed: ${err.message}"
                        )
                    }
                }
            )
        }
    }

    fun dismissImportPreview() {
        _transient.update { it.copy(importPreview = null) }
    }

    fun configureExport(type: ExcelExportType, fromDateIso: String? = null, toDateIso: String? = null) {
        _transient.update {
            it.copy(
                pendingExportType = type,
                exportFromDateIso = fromDateIso,
                exportToDateIso = toDateIso
            )
        }
    }

    fun writeExcelExport(openOutputStream: () -> OutputStream?) {
        val state = _transient.value
        _transient.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val buffer = java.io.ByteArrayOutputStream()
                val exportResult = when (state.pendingExportType) {
                    ExcelExportType.ALL_TRANSACTIONS ->
                        repository.exportTransactionsToStream(buffer)
                    ExcelExportType.FILTERED_TRANSACTIONS ->
                        repository.exportTransactionsToStream(
                            buffer,
                            fromDateIso = state.exportFromDateIso,
                            toDateIso = state.exportToDateIso
                        )
                    ExcelExportType.DAILY_SUMMARIES -> {
                        val daily = repository.dailySummaries.first()
                        repository.exportDailySummariesToStream(buffer, daily)
                    }
                    ExcelExportType.ACCOUNT_SUMMARIES -> {
                        val accounts = repository.accountSummaries.first()
                        repository.exportAccountSummariesToStream(buffer, accounts)
                    }
                }
                exportResult.fold(
                    onSuccess = { count ->
                        val out = openOutputStream()
                            ?: return@withContext Result.failure(IllegalStateException("Unable to open destination file."))
                        out.use {
                            it.write(buffer.toByteArray())
                            it.flush()
                        }
                        Result.success(count)
                    },
                    onFailure = { Result.failure(it) }
                )
            }
            result.fold(
                onSuccess = { count ->
                    _transient.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = "Exported $count rows to Excel successfully."
                        )
                    }
                },
                onFailure = { err ->
                    _transient.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = "Export failed: ${err.message}"
                        )
                    }
                }
            )
        }
    }

    fun writeBackupJson(openOutputStream: () -> OutputStream?) {
        _transient.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                val json = repository.createBackupJson()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val out = openOutputStream()
                        ?: throw IllegalStateException("Unable to open backup destination.")
                    out.use {
                        it.write(json.toByteArray(Charsets.UTF_8))
                        it.flush()
                    }
                }
                _transient.update {
                    it.copy(isBusy = false, statusMessage = "Database backup saved successfully.")
                }
            } catch (e: Exception) {
                _transient.update {
                    it.copy(isBusy = false, statusMessage = "Backup failed: ${e.message}")
                }
            }
        }
    }

    fun inspectBackupJson(rawJson: String) {
        _transient.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            repository.inspectBackup(rawJson).fold(
                onSuccess = { preview ->
                    _transient.update { it.copy(isBusy = false, backupPreview = preview) }
                },
                onFailure = { err ->
                    _transient.update {
                        it.copy(isBusy = false, statusMessage = "Invalid backup file: ${err.message}")
                    }
                }
            )
        }
    }

    fun confirmRestoreBackup(replaceAll: Boolean) {
        val preview = _transient.value.backupPreview ?: return
        _transient.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            repository.restoreBackup(preview.rawJson, replaceAll).fold(
                onSuccess = { count ->
                    _transient.update {
                        it.copy(
                            isBusy = false,
                            backupPreview = null,
                            statusMessage = "Restored $count transactions from backup."
                        )
                    }
                },
                onFailure = { err ->
                    _transient.update {
                        it.copy(
                            isBusy = false,
                            backupPreview = null,
                            statusMessage = "Restore failed: ${err.message}"
                        )
                    }
                }
            )
        }
    }

    fun dismissBackupPreview() {
        _transient.update { it.copy(backupPreview = null) }
    }

    fun clearStatusMessage() {
        _transient.update { it.copy(statusMessage = null) }
    }
}
