package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.BillTransaction
import com.example.domain.model.DateUtils
import com.example.domain.model.ExcelExportType
import com.example.ui.components.BillDetailSheet
import com.example.ui.components.ConfirmDialog
import com.example.ui.screens.CreateBillScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.AppViewModelFactory
import com.example.ui.state.BillingViewModel
import com.example.ui.state.CustomersViewModel
import com.example.ui.state.DashboardViewModel
import com.example.ui.state.LedgerViewModel
import com.example.ui.state.ReportsViewModel
import com.example.ui.state.SettingsViewModel
import com.example.ui.theme.GstLedgerTheme
import kotlinx.coroutines.launch

object Routes {
    const val DASHBOARD = "dashboard"
    const val NEW_BILL = "new_bill"
    const val LEDGER = "ledger"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val CUSTOMERS = "customers"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PrimaryTabs = listOf(
    NavTab(
        route = Routes.DASHBOARD,
        label = "Dashboard",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_dashboard"
    ),
    NavTab(
        route = Routes.NEW_BILL,
        label = "New Bill",
        selectedIcon = Icons.Filled.AddCircle,
        unselectedIcon = Icons.Outlined.AddCircleOutline,
        testTag = "nav_new_bill"
    ),
    NavTab(
        route = Routes.LEDGER,
        label = "Ledger",
        selectedIcon = Icons.AutoMirrored.Filled.ReceiptLong,
        unselectedIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
        testTag = "nav_ledger"
    ),
    NavTab(
        route = Routes.REPORTS,
        label = "Reports",
        selectedIcon = Icons.Filled.Assessment,
        unselectedIcon = Icons.Outlined.Assessment,
        testTag = "nav_reports"
    ),
    NavTab(
        route = Routes.SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as GstLedgerApp
        val factory = AppViewModelFactory(app.repository)

        setContent {
            GstLedgerTheme {
                GstLedgerRoot(
                    app = app,
                    factory = factory
                )
            }
        }
    }
}

@Composable
private fun GstLedgerRoot(
    app: GstLedgerApp,
    factory: AppViewModelFactory
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val dashboardVm: DashboardViewModel = viewModel(factory = factory)
    val billingVm: BillingViewModel = viewModel(factory = factory)
    val ledgerVm: LedgerViewModel = viewModel(factory = factory)
    val customersVm: CustomersViewModel = viewModel(factory = factory)
    val reportsVm: ReportsViewModel = viewModel(factory = factory)
    val settingsVm: SettingsViewModel = viewModel(factory = factory)

    val dashboardState by dashboardVm.uiState.collectAsStateWithLifecycle()
    val billingState by billingVm.uiState.collectAsStateWithLifecycle()
    val ledgerState by ledgerVm.uiState.collectAsStateWithLifecycle()
    val customersState by customersVm.uiState.collectAsStateWithLifecycle()
    val reportsState by reportsVm.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsVm.uiState.collectAsStateWithLifecycle()

    var inspectedBill by remember { mutableStateOf<BillTransaction?>(null) }
    var billToDelete by remember { mutableStateOf<BillTransaction?>(null) }
    var pendingPdfBill by remember { mutableStateOf<BillTransaction?>(null) }

    // SAF Launchers
    val excelImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    settingsVm.inspectExcelFile(stream)
                } ?: scope.launch {
                    snackbarHostState.showSnackbar("Unable to open selected Excel file.")
                }
            } catch (e: Exception) {
                scope.launch {
                    snackbarHostState.showSnackbar("Error reading file: ${e.message}")
                }
            }
        }
    }

    val excelExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    settingsVm.writeExcelExport(out)
                }
            } catch (e: Exception) {
                scope.launch {
                    snackbarHostState.showSnackbar("Error exporting file: ${e.message}")
                }
            }
        }
    }

    val pdfSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bill = pendingPdfBill
        if (uri != null && bill != null) {
            scope.launch {
                try {
                    val result = context.contentResolver.openOutputStream(uri)?.use { out ->
                        app.repository.writePdfToStream(bill, out)
                    }
                    if (result?.isSuccess == true) {
                        snackbarHostState.showSnackbar("PDF invoice saved successfully.")
                    } else {
                        snackbarHostState.showSnackbar("Could not save PDF invoice.")
                    }
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar("PDF error: ${e.message}")
                } finally {
                    pendingPdfBill = null
                }
            }
        } else {
            pendingPdfBill = null
        }
    }

    val backupSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    settingsVm.writeBackupJson(out)
                }
            } catch (e: Exception) {
                scope.launch {
                    snackbarHostState.showSnackbar("Backup failed: ${e.message}")
                }
            }
        }
    }

    val backupOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                if (raw != null) {
                    settingsVm.inspectBackupJson(raw)
                }
            } catch (e: Exception) {
                scope.launch {
                    snackbarHostState.showSnackbar("Unable to read backup: ${e.message}")
                }
            }
        }
    }

    LaunchedEffect(settingsState.statusMessage) {
        val msg = settingsState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            settingsVm.clearStatusMessage()
        }
    }

    LaunchedEffect(customersState.message) {
        val msg = customersState.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            customersVm.clearMessage()
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun sharePdfForBill(bill: BillTransaction) {
        scope.launch {
            app.repository.createShareablePdfUri(bill).fold(
                onSuccess = { uri ->
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "GST Invoice ${bill.invoiceNumber}")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share GST Invoice"))
                },
                onFailure = { err ->
                    snackbarHostState.showSnackbar("Share failed: ${err.message}")
                }
            )
        }
    }

    fun downloadPdfForBill(bill: BillTransaction) {
        pendingPdfBill = bill
        val safeInv = bill.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        pdfSaveLauncher.launch("Invoice_${safeInv}_${bill.serialNumber}.pdf")
    }

    fun printBill(bill: BillTransaction) {
        scope.launch {
            app.repository.printBill(bill)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        PrimaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab.route == Routes.NEW_BILL && currentRoute != Routes.NEW_BILL) {
                                        billingVm.startNewBill()
                                    }
                                    navigateToTab(tab.route)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        PrimaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab.route == Routes.NEW_BILL && currentRoute != Routes.NEW_BILL) {
                                        billingVm.startNewBill()
                                    }
                                    navigateToTab(tab.route)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.DASHBOARD) {
                        DashboardScreen(
                            uiState = dashboardState,
                            onCreateNewBill = {
                                billingVm.startNewBill()
                                navigateToTab(Routes.NEW_BILL)
                            },
                            onOpenLedger = { navigateToTab(Routes.LEDGER) },
                            onOpenCustomers = { navController.navigate(Routes.CUSTOMERS) },
                            onOpenExcelImport = {
                                navigateToTab(Routes.SETTINGS)
                                excelImportLauncher.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            },
                            onSelectBill = { inspectedBill = it }
                        )
                    }

                    composable(Routes.NEW_BILL) {
                        CreateBillScreen(
                            uiState = billingState,
                            onSerialChange = billingVm::updateSerialNumber,
                            onInvoiceChange = billingVm::updateInvoiceNumber,
                            onDateChange = billingVm::updateBillingDate,
                            onCustomerNameChange = billingVm::updateCustomerName,
                            onAccountNumberChange = billingVm::updateAccountNumber,
                            onSelectCustomer = billingVm::selectExistingCustomer,
                            onTaxableAmountChange = billingVm::updateTaxableAmount,
                            onDescriptionChange = billingVm::updateDescription,
                            onSaveBill = billingVm::saveBill,
                            onClearForm = billingVm::startNewBill,
                            onDismissSavedDialog = billingVm::dismissSavedDialog,
                            onViewSavedBill = { inspectedBill = it },
                            onPrintSavedBill = { printBill(it) },
                            onDownloadSavedPdf = { downloadPdfForBill(it) }
                        )
                    }

                    composable(Routes.LEDGER) {
                        LedgerScreen(
                            uiState = ledgerState,
                            onSearchQueryChange = ledgerVm::updateSearchQuery,
                            onDateFilterChange = ledgerVm::setDateFilter,
                            onAccountFilterChange = ledgerVm::setAccountFilter,
                            onToggleSortOrder = ledgerVm::toggleSortOrder,
                            onClearFilters = ledgerVm::clearAllFilters,
                            onSelectBill = { inspectedBill = it }
                        )
                    }

                    composable(Routes.REPORTS) {
                        ReportsScreen(
                            uiState = reportsState,
                            onSelectDailyDate = reportsVm::selectDailyDate,
                            onSelectAccount = reportsVm::selectAccount,
                            onPeriodModeChange = reportsVm::setPeriodMode,
                            onFromDateChange = reportsVm::setFromDate,
                            onToDateChange = reportsVm::setToDate,
                            onClearDateRange = reportsVm::clearDateRange,
                            onOpenCustomers = { navController.navigate(Routes.CUSTOMERS) },
                            onSelectBill = { inspectedBill = it }
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            uiState = settingsState,
                            onSaveSettings = settingsVm::saveSettings,
                            onPickExcelToImport = {
                                excelImportLauncher.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            },
                            onConfirmExcelImport = settingsVm::confirmExcelImport,
                            onDismissExcelImport = settingsVm::dismissImportPreview,
                            onTriggerExcelExport = { type, fromIso, toIso ->
                                settingsVm.configureExport(type, fromIso, toIso)
                                val filePrefix = when (type) {
                                    ExcelExportType.ALL_TRANSACTIONS -> "Account_Ledger_Export"
                                    ExcelExportType.FILTERED_TRANSACTIONS -> "Account_Ledger_Filtered"
                                    ExcelExportType.DAILY_SUMMARIES -> "Daily_Billing_Summary"
                                    ExcelExportType.ACCOUNT_SUMMARIES -> "Account_Wise_Summary"
                                }
                                val dateTag = DateUtils.todayIso().replace("-", "")
                                excelExportLauncher.launch("${filePrefix}_$dateTag.xlsx")
                            },
                            onTriggerBackup = {
                                val dateTag = DateUtils.todayIso().replace("-", "")
                                backupSaveLauncher.launch("GST_Ledger_Backup_$dateTag.json")
                            },
                            onPickBackupToRestore = {
                                backupOpenLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            onConfirmRestoreBackup = settingsVm::confirmRestoreBackup,
                            onDismissRestoreBackup = settingsVm::dismissBackupPreview
                        )
                    }

                    composable(Routes.CUSTOMERS) {
                        CustomersScreen(
                            uiState = customersState,
                            onSearchChange = customersVm::updateSearch,
                            onSelectCustomer = customersVm::selectCustomer,
                            onSaveCustomer = customersVm::saveCustomer,
                            onDeleteCustomer = customersVm::deleteCustomer,
                            onSelectBill = { inspectedBill = it },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    val selectedBill = inspectedBill
    if (selectedBill != null) {
        BillDetailSheet(
            bill = selectedBill,
            currencySymbol = dashboardState.settings.currencySymbol,
            onDismiss = { inspectedBill = null },
            onDownloadPdf = { downloadPdfForBill(it) },
            onSharePdf = { sharePdfForBill(it) },
            onPrintPdf = { printBill(it) },
            onEditBill = { bill ->
                inspectedBill = null
                billingVm.loadBillForEdit(bill.id)
                navigateToTab(Routes.NEW_BILL)
            },
            onDeleteBill = { bill ->
                inspectedBill = null
                billToDelete = bill
            }
        )
    }

    val deleting = billToDelete
    if (deleting != null) {
        ConfirmDialog(
            title = "Delete Bill #${deleting.serialNumber}?",
            message = "Delete ${deleting.invoiceNumber} for ${deleting.customerName} (${
                com.example.domain.model.CurrencyUtils.formatInr(deleting.grandTotalPaise)
            })? This cannot be undone.",
            confirmText = "Delete Bill",
            isDestructive = true,
            onConfirm = {
                ledgerVm.deleteBill(deleting.id)
                billToDelete = null
                scope.launch {
                    snackbarHostState.showSnackbar("Bill #${deleting.serialNumber} deleted.")
                }
            },
            onDismiss = { billToDelete = null }
        )
    }
}
