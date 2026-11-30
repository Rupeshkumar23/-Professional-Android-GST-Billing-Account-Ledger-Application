package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.example.domain.model.BillTransaction
import com.example.domain.model.CurrencyUtils
import com.example.domain.model.CustomerSummary
import com.example.domain.model.DateUtils
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.LedgerDatePickerDialog
import com.example.ui.state.BillingScreenUiState
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.MonoFinancialStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateBillScreen(
    uiState: BillingScreenUiState,
    onSerialChange: (String) -> Unit,
    onInvoiceChange: (String) -> Unit,
    onDateChange: (String) -> Unit,
    onCustomerNameChange: (String) -> Unit,
    onAccountNumberChange: (String) -> Unit,
    onSelectCustomer: (CustomerSummary) -> Unit,
    onTaxableAmountChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onSaveBill: () -> Unit,
    onClearForm: () -> Unit,
    onDismissSavedDialog: () -> Unit,
    onViewSavedBill: (BillTransaction) -> Unit,
    onPrintSavedBill: (BillTransaction) -> Unit,
    onDownloadSavedPdf: (BillTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val form = uiState.form
    val breakdown = form.breakdown
    val sym = form.currencySymbol

    var showDatePicker by remember { mutableStateOf(false) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val quickSuggestions = remember(form.customerNameInput, uiState.customers) {
        val q = form.customerNameInput.trim().lowercase()
        if (q.isEmpty() || form.selectedCustomerId != null) {
            emptyList()
        } else {
            uiState.customers.filter {
                it.customer.name.lowercase().contains(q) ||
                    it.customer.accountNumber.lowercase().contains(q)
            }.take(4)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (form.editingBillId != null) "Edit GST Bill" else "Create New Bill",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1
                    )
                    Text(
                        text = if (form.editingBillId != null) {
                            "Updating historical transaction (rates preserved)"
                        } else {
                            "Next auto serial: #${uiState.nextSuggestedSerial}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { showCustomerPicker = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("pick_customer_button")
                ) {
                    Icon(Icons.Default.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Customers", maxLines = 1, softWrap = false)
                }
            }

            if (form.errorMessage != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = form.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Serial, Invoice & Date Card
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Bill Identifiers",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = form.serialNumberInput,
                            onValueChange = onSerialChange,
                            label = { Text("Serial No (S.No)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bill_serial_input")
                        )
                        OutlinedTextField(
                            value = form.invoiceNumberInput,
                            onValueChange = onInvoiceChange,
                            label = { Text("Invoice No") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("bill_invoice_input")
                        )
                    }
                    OutlinedTextField(
                        value = DateUtils.isoToDisplay(form.billingDateIso),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Billing Date (DD.MM.YYYY)") },
                        trailingIcon = {
                            IconButton(onClick = { showDatePicker = true }) {
                                Icon(Icons.Default.CalendarToday, contentDescription = "Pick billing date")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDatePicker = true }
                            .testTag("bill_date_input")
                    )
                }
            }

            // Customer Details Card
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Customer & Account",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (form.selectedCustomerId != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = EmeraldAccent.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Linked Customer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        } else if (form.customerNameInput.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Will Auto-Register",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = form.customerNameInput,
                        onValueChange = onCustomerNameChange,
                        label = { Text("Customer Name (Tamil / English)") },
                        placeholder = { Text("Enter name or tap Customers to select") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bill_customer_name_input")
                    )

                    if (quickSuggestions.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Matching Customers:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            quickSuggestions.forEach { suggestion ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectCustomer(suggestion) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = suggestion.customer.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "A/C: ${suggestion.customer.accountNumber}",
                                            style = MonoFinancialStyle.copy(fontSize = 12.sp),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = form.accountNumberInput,
                        onValueChange = onAccountNumberChange,
                        label = { Text("Account Number") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bill_account_input")
                    )
                }
            }

            // Taxable Amount & Real-Time GST Calculation Card
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "GST Billing Calculation",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = form.taxableAmountInput,
                        onValueChange = onTaxableAmountChange,
                        label = { Text("Taxable Amount ($sym) — Amount 1") },
                        placeholder = { Text("e.g. 1000.00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        prefix = { Text("$sym ") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bill_taxable_input")
                    )

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TaxLineRow(
                                label = "Taxable Amount (Amount 1)",
                                value = CurrencyUtils.formatInr(breakdown.taxablePaise, sym)
                            )
                            TaxLineRow(
                                label = "SGST (${CurrencyUtils.bpsToDisplayPercent(breakdown.sgstRateBps)}) — Amount 2",
                                value = CurrencyUtils.formatInr(breakdown.sgstPaise, sym),
                                tag = "bill_sgst_preview"
                            )
                            TaxLineRow(
                                label = "CGST (${CurrencyUtils.bpsToDisplayPercent(breakdown.cgstRateBps)}) — Amount 3",
                                value = CurrencyUtils.formatInr(breakdown.cgstPaise, sym),
                                tag = "bill_cgst_preview"
                            )
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Grand Total",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Incl. ${CurrencyUtils.bpsToDisplayPercent(breakdown.sgstRateBps + breakdown.cgstRateBps)} GST",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                            Text(
                                text = CurrencyUtils.formatInr(breakdown.grandTotalPaise, sym),
                                style = MonoFinancialStyle.copy(fontSize = 24.sp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.testTag("bill_grand_total_preview")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = form.descriptionInput,
                        onValueChange = onDescriptionChange,
                        label = { Text("Description / Notes (Optional)") },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bill_description_input")
                    )
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (form.hasAnyUserInput || form.editingBillId != null) {
                            showClearConfirm = true
                        } else {
                            onClearForm()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("bill_clear_button")
                ) {
                    Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (form.editingBillId != null) "Cancel Edit" else "Clear")
                }

                Button(
                    onClick = onSaveBill,
                    enabled = !form.isSaving,
                    modifier = Modifier
                        .weight(1.6f)
                        .height(50.dp)
                        .testTag("bill_save_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (form.editingBillId != null) "Update Bill" else "Save Bill")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showDatePicker) {
        LedgerDatePickerDialog(
            initialIsoDate = form.billingDateIso,
            onDateSelected = {
                onDateChange(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showClearConfirm) {
        ConfirmDialog(
            title = if (form.editingBillId != null) "Discard Changes?" else "Clear Entered Bill?",
            message = "All entered billing details on this form will be cleared.",
            confirmText = "Clear",
            isDestructive = true,
            onConfirm = {
                showClearConfirm = false
                onClearForm()
            },
            onDismiss = { showClearConfirm = false }
        )
    }

    if (showCustomerPicker) {
        CustomerPickerSheet(
            customers = uiState.customers,
            currencySymbol = sym,
            onSelect = {
                onSelectCustomer(it)
                showCustomerPicker = false
            },
            onDismiss = { showCustomerPicker = false }
        )
    }

    val savedBill = form.savedBill
    if (savedBill != null) {
        AlertDialog(
            onDismissRequest = onDismissSavedDialog,
            icon = {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = EmeraldAccent,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = { Text("Bill Saved Successfully") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${savedBill.invoiceNumber} (S.No ${savedBill.serialNumber})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${savedBill.customerName}  •  A/C ${savedBill.accountNumber}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Grand Total: ${CurrencyUtils.formatInr(savedBill.grandTotalPaise, sym)}",
                        style = MonoFinancialStyle.copy(fontSize = 17.sp),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onDownloadSavedPdf(savedBill) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onPrintSavedBill(savedBill) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Print", maxLines = 1)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismissSavedDialog,
                    modifier = Modifier.testTag("saved_bill_next_button")
                ) {
                    Text("Next Bill")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onDismissSavedDialog()
                        onViewSavedBill(savedBill)
                    }
                ) {
                    Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("View Details")
                }
            }
        )
    }
}

@Composable
private fun TaxLineRow(
    label: String,
    value: String,
    tag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MonoFinancialStyle.copy(fontSize = 14.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = if (tag != null) Modifier.testTag(tag) else Modifier
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerPickerSheet(
    customers: List<CustomerSummary>,
    currencySymbol: String,
    onSelect: (CustomerSummary) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, customers) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) customers else customers.filter {
            it.customer.name.lowercase().contains(q) ||
                it.customer.accountNumber.lowercase().contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Select Existing Customer",
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search Tamil/English name or account...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (filtered.isEmpty()) {
                Text(
                    text = "No matching customers found. Type the name directly in the bill form to auto-register.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.customer.id }) { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(item) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.customer.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "A/C: ${item.customer.accountNumber}  •  ${item.transactionCount} bills",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = CurrencyUtils.formatInr(item.totalBillingPaise, currencySymbol),
                                    style = MonoFinancialStyle.copy(fontSize = 13.sp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
