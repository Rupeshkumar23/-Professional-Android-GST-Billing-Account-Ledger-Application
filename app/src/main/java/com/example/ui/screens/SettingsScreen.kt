package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BackupPreview
import com.example.domain.model.CurrencyUtils
import com.example.domain.model.DateUtils
import com.example.domain.model.ExcelExportType
import com.example.domain.model.ExcelImportPreview
import com.example.ui.components.LedgerDatePickerDialog
import com.example.ui.state.SettingsUiState
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.MonoFinancialStyle

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onSaveSettings: (
        businessName: String,
        businessAddress: String,
        gstin: String,
        phoneNumber: String,
        invoicePrefix: String,
        sgstPercent: String,
        cgstPercent: String,
        pdfFooterNote: String,
        pdfShowAccountNumber: Boolean,
        pdfShowSerialNumber: Boolean
    ) -> Unit,
    onPickExcelToImport: () -> Unit,
    onConfirmExcelImport: () -> Unit,
    onDismissExcelImport: () -> Unit,
    onTriggerExcelExport: (ExcelExportType, String?, String?) -> Unit,
    onTriggerBackup: () -> Unit,
    onPickBackupToRestore: () -> Unit,
    onConfirmRestoreBackup: (replaceAll: Boolean) -> Unit,
    onDismissRestoreBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = uiState.settings

    var businessName by remember(s) { mutableStateOf(s.businessName) }
    var businessAddress by remember(s) { mutableStateOf(s.businessAddress) }
    var gstin by remember(s) { mutableStateOf(s.gstin) }
    var phoneNumber by remember(s) { mutableStateOf(s.phoneNumber) }
    var invoicePrefix by remember(s) { mutableStateOf(s.invoicePrefix) }
    var sgstInput by remember(s) { mutableStateOf(CurrencyUtils.bpsToInputString(s.defaultSgstRateBps)) }
    var cgstInput by remember(s) { mutableStateOf(CurrencyUtils.bpsToInputString(s.defaultCgstRateBps)) }
    var pdfFooter by remember(s) { mutableStateOf(s.pdfFooterNote) }
    var showAccount by remember(s) { mutableStateOf(s.pdfShowAccountNumber) }
    var showSerial by remember(s) { mutableStateOf(s.pdfShowSerialNumber) }

    var showExportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(s) {
        businessName = s.businessName
        businessAddress = s.businessAddress
        gstin = s.gstin
        phoneNumber = s.phoneNumber
        invoicePrefix = s.invoicePrefix
        sgstInput = CurrencyUtils.bpsToInputString(s.defaultSgstRateBps)
        cgstInput = CurrencyUtils.bpsToInputString(s.defaultCgstRateBps)
        pdfFooter = s.pdfFooterNote
        showAccount = s.pdfShowAccountNumber
        showSerial = s.pdfShowSerialNumber
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 800.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Settings & Data Tools",
                style = MaterialTheme.typography.headlineMedium
            )

            if (uiState.isBusy) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Processing workbook or database operation...", style = MaterialTheme.typography.bodySmall)
                }
            }

            // Excel Import & Export Card (Prominent for daily operations)
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.TableView, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Excel Import & Export (.xlsx)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Import your Account Ledger workbook (preserving Tamil names & serials) or export reports.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onPickExcelToImport,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_import_excel_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import Excel")
                        }
                        OutlinedButton(
                            onClick = { showExportDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_export_excel_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export Excel")
                        }
                    }
                }
            }

            // Backup & Restore Card
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Database Backup & Restore", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Save a complete offline JSON backup of all bills, customers, and business settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onTriggerBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_backup_button")
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup")
                        }
                        OutlinedButton(
                            onClick = onPickBackupToRestore,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_restore_button")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                }
            }

            // Business Identity & GST Settings
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Business Profile & GST Rates", style = MaterialTheme.typography.titleMedium)
                    }

                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text("Business Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_business_name_input")
                    )
                    OutlinedTextField(
                        value = businessAddress,
                        onValueChange = { businessAddress = it },
                        label = { Text("Business Address") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = gstin,
                            onValueChange = { gstin = it },
                            label = { Text("GSTIN") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            label = { Text("Phone Number") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = invoicePrefix,
                            onValueChange = { invoicePrefix = it },
                            label = { Text("Invoice Prefix") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = "${s.currencyCode} (${s.currencySymbol})",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Currency") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = sgstInput,
                            onValueChange = { sgstInput = it },
                            label = { Text("Default SGST %") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            suffix = { Text("%") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_sgst_input")
                        )
                        OutlinedTextField(
                            value = cgstInput,
                            onValueChange = { cgstInput = it },
                            label = { Text("Default CGST %") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            suffix = { Text("%") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_cgst_input")
                        )
                    }
                }
            }

            // PDF Settings Card
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("PDF Invoice Settings", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = pdfFooter,
                        onValueChange = { pdfFooter = it },
                        label = { Text("Invoice Footer Note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show Account Number on PDF", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = showAccount, onCheckedChange = { showAccount = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show Serial Number on PDF", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = showSerial, onCheckedChange = { showSerial = it })
                    }
                }
            }

            Button(
                onClick = {
                    onSaveSettings(
                        businessName,
                        businessAddress,
                        gstin,
                        phoneNumber,
                        invoicePrefix,
                        sgstInput,
                        cgstInput,
                        pdfFooter,
                        showAccount,
                        showSerial
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_save_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Settings")
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    // Excel Import Preview Dialog
    val preview = uiState.importPreview
    if (preview != null) {
        ExcelImportPreviewDialog(
            preview = preview,
            currencySymbol = s.currencySymbol,
            onConfirm = onConfirmExcelImport,
            onDismiss = onDismissExcelImport
        )
    }

    // Excel Export Options Dialog
    if (showExportDialog) {
        ExcelExportOptionsDialog(
            onExport = { type, fromIso, toIso ->
                showExportDialog = false
                onTriggerExcelExport(type, fromIso, toIso)
            },
            onDismiss = { showExportDialog = false }
        )
    }

    // Backup Restore Preview Dialog
    val backupPreview = uiState.backupPreview
    if (backupPreview != null) {
        RestoreBackupDialog(
            preview = backupPreview,
            onRestoreMerge = { onConfirmRestoreBackup(false) },
            onRestoreReplace = { onConfirmRestoreBackup(true) },
            onDismiss = onDismissRestoreBackup
        )
    }
}

@Composable
private fun ExcelImportPreviewDialog(
    preview: ExcelImportPreview,
    currencySymbol: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Excel Import Preview") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sheet: ${preview.sheetName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Valid New Bills: ${preview.validRows.size}",
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldAccent
                        )
                        Text(
                            text = "Duplicate Serials Skipped: ${preview.duplicateSerialNumbers.size}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Summary Rows Excluded: ${preview.skippedSummaryRows}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Invalid Rows: ${preview.invalidRows.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (preview.invalidRows.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (preview.validRows.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Recalculated Import Totals:", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = "Taxable: ${CurrencyUtils.formatInr(preview.previewTaxablePaise, currencySymbol)}",
                            style = MonoFinancialStyle.copy(fontSize = 12.sp)
                        )
                        Text(
                            text = "SGST: ${CurrencyUtils.formatInr(preview.previewSgstPaise, currencySymbol)}  |  CGST: ${CurrencyUtils.formatInr(preview.previewCgstPaise, currencySymbol)}",
                            style = MonoFinancialStyle.copy(fontSize = 12.sp)
                        )
                        Text(
                            text = "Grand Total: ${CurrencyUtils.formatInr(preview.previewGrandTotalPaise, currencySymbol)}",
                            style = MonoFinancialStyle.copy(fontSize = 14.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (preview.invalidRows.isNotEmpty()) {
                    Text(
                        text = "Invalid Rows (${preview.invalidRows.size}):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    LazyColumn(modifier = Modifier.height(100.dp)) {
                        items(preview.invalidRows.take(20)) { err ->
                            Text(
                                text = "Row ${err.rowNumber}: ${err.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = preview.validRows.isNotEmpty()
            ) {
                Text("Import ${preview.validRows.size} Bills")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ExcelExportOptionsDialog(
    onExport: (ExcelExportType, String?, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(ExcelExportType.ALL_TRANSACTIONS) }
    var fromIso by remember { mutableStateOf<String?>(null) }
    var toIso by remember { mutableStateOf<String?>(null) }
    var datePickerTarget by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export to Excel (.xlsx)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExcelExportType.entries.forEach { type ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RadioButton(
                            selected = selectedType == type,
                            onClick = { selectedType = type }
                        )
                        Column(modifier = Modifier.padding(start = 6.dp)) {
                            Text(type.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(type.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (selectedType == ExcelExportType.FILTERED_TRANSACTIONS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { datePickerTarget = "from" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(fromIso?.let { DateUtils.isoToDisplay(it) } ?: "From Date", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { datePickerTarget = "to" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(toIso?.let { DateUtils.isoToDisplay(it) } ?: "To Date", maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onExport(selectedType, fromIso, toIso) }) {
                Text("Choose Location")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (datePickerTarget != null) {
        LedgerDatePickerDialog(
            initialIsoDate = (if (datePickerTarget == "from") fromIso else toIso) ?: DateUtils.todayIso(),
            onDateSelected = { picked ->
                if (datePickerTarget == "from") fromIso = picked else toIso = picked
                datePickerTarget = null
            },
            onDismiss = { datePickerTarget = null }
        )
    }
}

@Composable
private fun RestoreBackupDialog(
    preview: BackupPreview,
    onRestoreMerge: () -> Unit,
    onRestoreReplace: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restore Database Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (preview.exportedAtMillis > 0L) {
                    Text(
                        text = "Backup created: ${DateUtils.formatTimestamp(preview.exportedAtMillis)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text("Customers: ${preview.customerCount}", style = MaterialTheme.typography.bodyMedium)
                Text("Transactions: ${preview.transactionCount}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "Choose Merge to keep existing records and skip duplicate serials, or Replace All to overwrite local data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRestoreReplace,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Replace All")
                }
                Button(onClick = onRestoreMerge) {
                    Text("Merge")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
