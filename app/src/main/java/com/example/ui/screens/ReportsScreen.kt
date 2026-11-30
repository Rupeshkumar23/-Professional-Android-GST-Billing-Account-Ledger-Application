package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AccountSummary
import com.example.domain.model.BillTransaction
import com.example.domain.model.CurrencyUtils
import com.example.domain.model.DailySummary
import com.example.domain.model.DateUtils
import com.example.domain.model.PeriodSummary
import com.example.ui.components.BarChartEntry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LedgerDatePickerDialog
import com.example.ui.components.SimpleBillingBarChart
import com.example.ui.state.ReportPeriodMode
import com.example.ui.state.ReportsUiState
import com.example.ui.theme.MonoFinancialStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    uiState: ReportsUiState,
    onSelectDailyDate: (String?) -> Unit,
    onSelectAccount: (String?) -> Unit,
    onPeriodModeChange: (ReportPeriodMode) -> Unit,
    onFromDateChange: (String?) -> Unit,
    onToDateChange: (String?) -> Unit,
    onClearDateRange: () -> Unit,
    onOpenCustomers: () -> Unit,
    onSelectBill: (BillTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val sym = uiState.settings.currencySymbol
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeDatePickerTarget by remember { mutableStateOf<String?>(null) } // "daily", "from", "to"
    var openedDayIso by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reports & Analytics",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Daily, account & period summaries",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = onOpenCustomers,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("reports_customers_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Customers",
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Daily") },
                    modifier = Modifier.testTag("reports_tab_daily")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Accounts") },
                    modifier = Modifier.testTag("reports_tab_accounts")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Period") },
                    modifier = Modifier.testTag("reports_tab_period")
                )
            }

            when (selectedTab) {
                0 -> DailyReportsTab(
                    dailySummaries = uiState.dailySummaries,
                    selectedDateFilter = uiState.selectedDateFilter,
                    currencySymbol = sym,
                    onPickDate = { activeDatePickerTarget = "daily" },
                    onClearDate = { onSelectDailyDate(null) },
                    onOpenDay = { dateIso ->
                        onSelectDailyDate(dateIso)
                        openedDayIso = dateIso
                    }
                )
                1 -> AccountReportsTab(
                    accountSummaries = uiState.accountSummaries,
                    currencySymbol = sym,
                    onOpenAccount = { acc -> onSelectAccount(acc) }
                )
                2 -> PeriodReportsTab(
                    uiState = uiState,
                    currencySymbol = sym,
                    onPeriodModeChange = onPeriodModeChange,
                    onPickFromDate = { activeDatePickerTarget = "from" },
                    onPickToDate = { activeDatePickerTarget = "to" },
                    onClearDateRange = onClearDateRange
                )
            }
        }
    }

    if (activeDatePickerTarget != null) {
        val initialIso = when (activeDatePickerTarget) {
            "daily" -> uiState.selectedDateFilter ?: DateUtils.todayIso()
            "from" -> uiState.fromDateIso ?: DateUtils.todayIso()
            else -> uiState.toDateIso ?: DateUtils.todayIso()
        }
        LedgerDatePickerDialog(
            initialIsoDate = initialIso,
            onDateSelected = { picked ->
                when (activeDatePickerTarget) {
                    "daily" -> {
                        onSelectDailyDate(picked)
                        openedDayIso = picked
                    }
                    "from" -> onFromDateChange(picked)
                    "to" -> onToDateChange(picked)
                }
                activeDatePickerTarget = null
            },
            onDismiss = { activeDatePickerTarget = null }
        )
    }

    // Drill-down sheet for a selected Day
    val dayIso = openedDayIso
    if (dayIso != null) {
        TransactionsDrillDownSheet(
            title = "Bills on ${DateUtils.isoToDisplay(dayIso)}",
            transactions = uiState.selectedDayTransactions,
            currencySymbol = sym,
            onSelectBill = onSelectBill,
            onDismiss = {
                openedDayIso = null
                onSelectDailyDate(null)
            }
        )
    }

    // Drill-down sheet for a selected Account
    val acc = uiState.selectedAccount
    if (acc != null) {
        TransactionsDrillDownSheet(
            title = "Account No: $acc",
            transactions = uiState.selectedAccountTransactions,
            currencySymbol = sym,
            onSelectBill = onSelectBill,
            onDismiss = { onSelectAccount(null) }
        )
    }
}

@Composable
private fun DailyReportsTab(
    dailySummaries: List<DailySummary>,
    selectedDateFilter: String?,
    currencySymbol: String,
    onPickDate: () -> Unit,
    onClearDate: () -> Unit,
    onOpenDay: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedDateFilter != null,
                onClick = onPickDate,
                label = {
                    Text(selectedDateFilter?.let { DateUtils.isoToDisplay(it) } ?: "Select Date")
                },
                leadingIcon = {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            )
            if (selectedDateFilter != null) {
                FilterChip(
                    selected = false,
                    onClick = onClearDate,
                    label = { Text("Show All") },
                    leadingIcon = {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
            }
        }

        if (dailySummaries.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.Assessment,
                title = "No Daily Data",
                message = "No billing transactions found for the selected date."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(dailySummaries, key = { it.billingDateIso }) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDay(item.billingDateIso) },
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
                                Column {
                                    Text(
                                        text = DateUtils.isoToDisplay(item.billingDateIso),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${item.transactionCount} transactions  •  Tap to view bills",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = CurrencyUtils.formatInr(item.grandTotalPaise, currencySymbol),
                                    style = MonoFinancialStyle.copy(fontSize = 16.sp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Taxable: ${CurrencyUtils.formatInr(item.totalTaxablePaise, currencySymbol)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "SGST: ${CurrencyUtils.formatInr(item.totalSgstPaise, currencySymbol)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "CGST: ${CurrencyUtils.formatInr(item.totalCgstPaise, currencySymbol)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountReportsTab(
    accountSummaries: List<AccountSummary>,
    currencySymbol: String,
    onOpenAccount: (String) -> Unit
) {
    if (accountSummaries.isEmpty()) {
        Box(modifier = Modifier.padding(16.dp)) {
            EmptyStateCard(
                icon = Icons.Default.AccountBalance,
                title = "No Account Summaries",
                message = "Record or import bills to view account-wise billing totals and shares."
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(accountSummaries, key = { it.accountNumber }) { acc ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenAccount(acc.accountNumber) },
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
                        Column {
                            Text(
                                text = "Account No: ${acc.accountNumber}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${acc.transactionCount} transactions",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = CurrencyUtils.formatInr(acc.totalBillingPaise, currencySymbol),
                                style = MonoFinancialStyle.copy(fontSize = 16.sp),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = String.format(java.util.Locale.US, "%.1f%% share", acc.sharePercentage),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { (acc.sharePercentage / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodReportsTab(
    uiState: ReportsUiState,
    currencySymbol: String,
    onPeriodModeChange: (ReportPeriodMode) -> Unit,
    onPickFromDate: () -> Unit,
    onPickToDate: () -> Unit,
    onClearDateRange: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportPeriodMode.entries.forEach { mode ->
                    FilterChip(
                        selected = uiState.periodMode == mode,
                        onClick = { onPeriodModeChange(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.fromDateIso != null,
                    onClick = onPickFromDate,
                    label = { Text(uiState.fromDateIso?.let { "From: ${DateUtils.isoToDisplay(it)}" } ?: "From Date") },
                    leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = uiState.toDateIso != null,
                    onClick = onPickToDate,
                    label = { Text(uiState.toDateIso?.let { "To: ${DateUtils.isoToDisplay(it)}" } ?: "To Date") },
                    leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                if (uiState.fromDateIso != null || uiState.toDateIso != null) {
                    FilterChip(
                        selected = false,
                        onClick = onClearDateRange,
                        label = { Text("Reset Range") },
                        leadingIcon = { Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }
        }

        item {
            val totals = uiState.rangeTotals
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Period Grand Total (${totals.count} bills)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = CurrencyUtils.formatInr(totals.grandTotalPaise, currencySymbol),
                            style = MonoFinancialStyle.copy(fontSize = 18.sp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Taxable: ${CurrencyUtils.formatInr(totals.totalTaxablePaise, currencySymbol)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "SGST: ${CurrencyUtils.formatInr(totals.totalSgstPaise, currencySymbol)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "CGST: ${CurrencyUtils.formatInr(totals.totalCgstPaise, currencySymbol)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        if (uiState.periodSummaries.isNotEmpty()) {
            item {
                val chartEntries = uiState.periodSummaries
                    .take(7)
                    .reversed()
                    .map { BarChartEntry(it.periodLabel.take(8), it.grandTotalPaise) }
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "${uiState.periodMode.label} Comparison",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        SimpleBillingBarChart(entries = chartEntries, currencySymbol = currencySymbol)
                    }
                }
            }

            items(uiState.periodSummaries, key = { it.periodKey }) { period ->
                PeriodSummaryCard(period = period, currencySymbol = currencySymbol)
            }
        } else {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Assessment,
                    title = "No Data In Range",
                    message = "No billing transactions match the selected date range."
                )
            }
        }
    }
}

@Composable
private fun PeriodSummaryCard(period: PeriodSummary, currencySymbol: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${period.periodLabel} (${period.transactionCount} bills)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = CurrencyUtils.formatInr(period.grandTotalPaise, currencySymbol),
                    style = MonoFinancialStyle.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Taxable: ${CurrencyUtils.formatInr(period.totalTaxablePaise, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "SGST: ${CurrencyUtils.formatInr(period.totalSgstPaise, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "CGST: ${CurrencyUtils.formatInr(period.totalCgstPaise, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionsDrillDownSheet(
    title: String,
    transactions: List<BillTransaction>,
    currencySymbol: String,
    onSelectBill: (BillTransaction) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            val total = transactions.sumOf { it.grandTotalPaise }
            Text(
                text = "${transactions.size} bills  •  Total ${CurrencyUtils.formatInr(total, currencySymbol)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider()
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(transactions, key = { it.id }) { bill ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectBill(bill) },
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
                                    text = bill.customerName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "S.No ${bill.serialNumber}  •  ${DateUtils.isoToDisplay(bill.billingDateIso)}  •  A/C ${bill.accountNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = CurrencyUtils.formatInr(bill.grandTotalPaise, currencySymbol),
                                style = MonoFinancialStyle.copy(fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
