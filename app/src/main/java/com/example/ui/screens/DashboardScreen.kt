package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BillTransaction
import com.example.domain.model.CurrencyUtils
import com.example.domain.model.DateUtils
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.components.SimpleBillingBarChart
import com.example.ui.state.DashboardUiState
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueDark
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.MonoFinancialStyle
import com.example.ui.theme.SlateTeal

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onCreateNewBill: () -> Unit,
    onOpenLedger: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenExcelImport: () -> Unit,
    onSelectBill: (BillTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val sym = uiState.settings.currencySymbol
    val summary = uiState.summary

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.settings.businessName.ifBlank { "GST Billing & Ledger" },
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (uiState.settings.gstin.isNotBlank()) {
                                "GSTIN: ${uiState.settings.gstin}  •  Offline Ledger"
                            } else {
                                "Daily Billing & Account Ledger  •  Offline"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${summary.totalTransactions} Bills",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Hero Summary Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(BrandBlue, BrandBlueDark)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Grand Total Billing",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = CurrencyUtils.formatInr(summary.grandTotalPaise, sym),
                                    style = MonoFinancialStyle.copy(fontSize = 28.sp),
                                    color = Color.White,
                                    modifier = Modifier.testTag("dashboard_grand_total")
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = "Today",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = CurrencyUtils.formatInr(summary.todayTotalBillingPaise, sym),
                                        style = MonoFinancialStyle.copy(fontSize = 14.sp),
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${summary.todayTransactionCount} txns",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            HeroSubStat(
                                label = "Taxable Amount",
                                value = CurrencyUtils.formatInr(summary.totalTaxablePaise, sym),
                                modifier = Modifier.weight(1f)
                            )
                            HeroSubStat(
                                label = "CGST",
                                value = CurrencyUtils.formatInr(summary.totalCgstPaise, sym),
                                modifier = Modifier.weight(1f)
                            )
                            HeroSubStat(
                                label = "SGST",
                                value = CurrencyUtils.formatInr(summary.totalSgstPaise, sym),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Quick Actions Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onCreateNewBill,
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("dashboard_new_bill_button")
                    ) {
                        Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Bill", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenExcelImport,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_import_excel_button")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenCustomers,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_customers_button")
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buyers", maxLines = 1)
                    }
                }
            }

            // Metric Grid (2x3)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricCard(
                            title = "Today's Billing",
                            value = CurrencyUtils.formatInr(summary.todayTotalBillingPaise, sym),
                            subtitle = "${summary.todayTransactionCount} transactions today",
                            icon = Icons.Default.Today,
                            tint = BrandBlue,
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            title = "Monthly Billing",
                            value = CurrencyUtils.formatInr(summary.monthlyBillingPaise, sym),
                            subtitle = DateUtils.formatMonthLabel(DateUtils.currentYearMonthIso()),
                            icon = Icons.Default.CalendarMonth,
                            tint = EmeraldAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricCard(
                            title = "Total Taxable",
                            value = CurrencyUtils.formatInr(summary.totalTaxablePaise, sym),
                            subtitle = "Taxable Amount base",
                            icon = Icons.Default.AccountBalanceWallet,
                            tint = BrandBlue,
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            title = "Total Buyers",
                            value = summary.totalCustomers.toString(),
                            subtitle = "Registered buyers",
                            icon = Icons.Default.Groups,
                            tint = SlateTeal,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onOpenCustomers)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricCard(
                            title = "Total CGST",
                            value = CurrencyUtils.formatInr(summary.totalCgstPaise, sym),
                            subtitle = "CGST collected",
                            icon = Icons.Default.Percent,
                            tint = EmeraldAccent,
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            title = "Total SGST",
                            value = CurrencyUtils.formatInr(summary.totalSgstPaise, sym),
                            subtitle = "SGST collected",
                            icon = Icons.Default.Percent,
                            tint = SlateTeal,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Recent Billing Trend Chart
            if (uiState.chartEntries.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Recent Daily Billing Trend",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Last ${uiState.chartEntries.size} active billing days",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            SimpleBillingBarChart(
                                entries = uiState.chartEntries,
                                currencySymbol = sym
                            )
                        }
                    }
                }
            }

            // Latest Transactions Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Latest Transactions",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (uiState.latestTransactions.isNotEmpty()) {
                        TextButton(onClick = onOpenLedger) {
                            Text("View Ledger")
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (uiState.latestTransactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.ReceiptLong,
                        title = "No Bills Recorded Yet",
                        message = "Import your Excel Account Ledger (.xlsx) in Settings or tap New Bill to create your first GST invoice.",
                        actionLabel = "Create First Bill",
                        onAction = onCreateNewBill
                    )
                }
            } else {
                items(uiState.latestTransactions, key = { it.id }) { bill ->
                    DashboardBillRow(
                        bill = bill,
                        currencySymbol = sym,
                        onClick = { onSelectBill(bill) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSubStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f)
        )
        Text(
            text = value,
            style = MonoFinancialStyle.copy(fontSize = 13.sp),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DashboardBillRow(
    bill: BillTransaction,
    currencySymbol: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("dashboard_bill_card_${bill.serialNumber}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Bill No ${bill.serialNumber}",
                            style = MonoFinancialStyle.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = DateUtils.isoToDisplay(bill.billingDateIso),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = bill.customerName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Code: ${bill.accountNumber}  •  Taxable ${CurrencyUtils.formatInr(bill.taxableAmountPaise, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyUtils.formatInr(bill.grandTotalPaise, currencySymbol),
                    style = MonoFinancialStyle.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "GST ${CurrencyUtils.formatInr(bill.sgstAmountPaise + bill.cgstAmountPaise, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
