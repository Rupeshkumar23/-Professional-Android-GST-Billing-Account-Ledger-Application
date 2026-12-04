package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BillTransaction
import com.example.domain.model.CurrencyUtils
import com.example.domain.model.DateUtils
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LedgerDatePickerDialog
import com.example.ui.state.LedgerUiState
import com.example.ui.theme.MonoFinancialStyle

@Composable
fun LedgerScreen(
    uiState: LedgerUiState,
    onSearchQueryChange: (String) -> Unit,
    onDateFilterChange: (String?) -> Unit,
    onAccountFilterChange: (String?) -> Unit,
    onToggleSortOrder: () -> Unit,
    onClearFilters: () -> Unit,
    onSelectBill: (BillTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val sym = uiState.settings.currencySymbol
    val filter = uiState.filter
    var showDatePicker by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var isTableView by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
        ) {
            // Header & Search & Filters
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Account Ledger",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "${uiState.totals.count} matching transactions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { isTableView = !isTableView },
                        modifier = Modifier.testTag("ledger_view_toggle")
                    ) {
                        Icon(
                            imageVector = if (isTableView) Icons.Default.ViewAgenda else Icons.Default.TableChart,
                            contentDescription = "Toggle table or card view",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                OutlinedTextField(
                    value = filter.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search Buyer's Name (தமிழ் / English), Code, or Bill No...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (filter.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ledger_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = filter.selectedDateIso != null,
                        onClick = {
                            if (filter.selectedDateIso != null) {
                                onDateFilterChange(null)
                            } else {
                                showDatePicker = true
                            }
                        },
                        label = {
                            Text(
                                filter.selectedDateIso?.let { DateUtils.isoToDisplay(it) } ?: "Date"
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        trailingIcon = if (filter.selectedDateIso != null) {
                            { Icon(Icons.Default.Close, contentDescription = "Clear date filter", modifier = Modifier.size(14.dp)) }
                        } else null
                    )

                    Box {
                        FilterChip(
                            selected = filter.selectedAccountNumber != null,
                            onClick = { showAccountMenu = true },
                            label = {
                                Text(filter.selectedAccountNumber?.let { "Code: $it" } ?: "Code")
                            },
                            leadingIcon = {
                                Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                        DropdownMenu(
                            expanded = showAccountMenu,
                            onDismissRequest = { showAccountMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Codes") },
                                onClick = {
                                    onAccountFilterChange(null)
                                    showAccountMenu = false
                                }
                            )
                            uiState.availableAccounts.forEach { account ->
                                DropdownMenuItem(
                                    text = { Text(account) },
                                    onClick = {
                                        onAccountFilterChange(account)
                                        showAccountMenu = false
                                    }
                                )
                            }
                        }
                    }

                    FilterChip(
                        selected = true,
                        onClick = onToggleSortOrder,
                        label = { Text(filter.sortOrder.label) },
                        leadingIcon = {
                            Icon(Icons.Default.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )

                    if (filter.searchQuery.isNotBlank() ||
                        filter.selectedDateIso != null ||
                        filter.selectedAccountNumber != null
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = onClearFilters,
                            label = { Text("Reset") },
                            leadingIcon = {
                                Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }
            }

            // Main Ledger Content
            if (uiState.transactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(16.dp)
                ) {
                    EmptyStateCard(
                        icon = Icons.Default.ReceiptLong,
                        title = "No Transactions Found",
                        message = "Adjust your search or filters, or import your Excel Account Ledger in Settings."
                    )
                }
            } else if (isTableView) {
                val hScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(hScroll)
                ) {
                    LedgerTableHeader()
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(uiState.transactions, key = { it.id }) { bill ->
                            LedgerTableRow(
                                bill = bill,
                                currencySymbol = sym,
                                onClick = { onSelectBill(bill) }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.transactions, key = { it.id }) { bill ->
                        LedgerCardItem(
                            bill = bill,
                            currencySymbol = sym,
                            onClick = { onSelectBill(bill) }
                        )
                    }
                }
            }

            // Bottom Filtered Totals Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ledger_totals_bar")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Filtered Total (${uiState.totals.count} bills)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = CurrencyUtils.formatInr(uiState.totals.grandTotalPaise, sym),
                            style = MonoFinancialStyle.copy(fontSize = 16.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Taxable: ${CurrencyUtils.formatInr(uiState.totals.totalTaxablePaise, sym)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "CGST: ${CurrencyUtils.formatInr(uiState.totals.totalCgstPaise, sym)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "SGST: ${CurrencyUtils.formatInr(uiState.totals.totalSgstPaise, sym)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        LedgerDatePickerDialog(
            initialIsoDate = filter.selectedDateIso ?: DateUtils.todayIso(),
            onDateSelected = {
                onDateFilterChange(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
private fun LedgerCardItem(
    bill: BillTransaction,
    currencySymbol: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("ledger_item_${bill.serialNumber}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Bill No ${bill.serialNumber}",
                            style = MonoFinancialStyle.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = DateUtils.isoToDisplay(bill.billingDateIso),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = CurrencyUtils.formatInr(bill.grandTotalPaise, currencySymbol),
                    style = MonoFinancialStyle.copy(fontSize = 16.sp),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bill.customerName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Code: ${bill.accountNumber}",
                    style = MonoFinancialStyle.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LedgerMiniAmount("Taxable Amount", CurrencyUtils.formatInr(bill.taxableAmountPaise, currencySymbol))
                LedgerMiniAmount("CGST", CurrencyUtils.formatInr(bill.cgstAmountPaise, currencySymbol))
                LedgerMiniAmount("SGST", CurrencyUtils.formatInr(bill.sgstAmountPaise, currencySymbol))
            }
        }
    }
}

@Composable
private fun LedgerMiniAmount(label: String, amount: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = amount,
            style = MonoFinancialStyle.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LedgerTableHeader() {
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TableHeaderCell("Bill No", 76.dp)
        TableHeaderCell("Date", 96.dp)
        TableHeaderCell("Buyer's Name", 170.dp)
        TableHeaderCell("Code", 96.dp)
        TableHeaderCell("Taxable Amount", 115.dp, TextAlign.End)
        TableHeaderCell("CGST", 90.dp, TextAlign.End)
        TableHeaderCell("SGST", 90.dp, TextAlign.End)
        TableHeaderCell("Total", 110.dp, TextAlign.End)
    }
}

@Composable
private fun LedgerTableRow(
    bill: BillTransaction,
    currencySymbol: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TableCell(bill.serialNumber.toString(), 76.dp, isMono = true)
        TableCell(DateUtils.isoToDisplay(bill.billingDateIso), 96.dp)
        TableCell(bill.customerName, 170.dp, bold = true)
        TableCell(bill.accountNumber, 96.dp, isMono = true)
        TableCell(CurrencyUtils.formatInr(bill.taxableAmountPaise, currencySymbol), 115.dp, TextAlign.End, isMono = true)
        TableCell(CurrencyUtils.formatInr(bill.cgstAmountPaise, currencySymbol), 90.dp, TextAlign.End, isMono = true)
        TableCell(CurrencyUtils.formatInr(bill.sgstAmountPaise, currencySymbol), 90.dp, TextAlign.End, isMono = true)
        TableCell(CurrencyUtils.formatInr(bill.grandTotalPaise, currencySymbol), 110.dp, TextAlign.End, isMono = true, bold = true)
    }
}

@Composable
private fun TableHeaderCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    align: TextAlign = TextAlign.Start
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

@Composable
private fun TableCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    align: TextAlign = TextAlign.Start,
    isMono: Boolean = false,
    bold: Boolean = false
) {
    Text(
        text = text,
        style = if (isMono) MonoFinancialStyle.copy(fontSize = 12.sp) else MaterialTheme.typography.bodySmall,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}
