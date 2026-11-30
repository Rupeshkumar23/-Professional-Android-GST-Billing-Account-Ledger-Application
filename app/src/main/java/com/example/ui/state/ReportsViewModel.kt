package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.LedgerRepository
import com.example.domain.model.AccountSummary
import com.example.domain.model.BillTransaction
import com.example.domain.model.BusinessSettings
import com.example.domain.model.DailySummary
import com.example.domain.model.DateUtils
import com.example.domain.model.LedgerTotals
import com.example.domain.model.PeriodSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

enum class ReportPeriodMode(val label: String) {
    DAILY("Daily"),
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

data class ReportsUiState(
    val selectedDateFilter: String? = null,
    val fromDateIso: String? = null,
    val toDateIso: String? = null,
    val periodMode: ReportPeriodMode = ReportPeriodMode.MONTHLY,
    val dailySummaries: List<DailySummary> = emptyList(),
    val selectedDayTransactions: List<BillTransaction> = emptyList(),
    val accountSummaries: List<AccountSummary> = emptyList(),
    val selectedAccount: String? = null,
    val selectedAccountTransactions: List<BillTransaction> = emptyList(),
    val periodSummaries: List<PeriodSummary> = emptyList(),
    val rangeTotals: LedgerTotals = LedgerTotals(),
    val settings: BusinessSettings = BusinessSettings()
)

@OptIn(ExperimentalCoroutinesApi::class)
class ReportsViewModel(
    private val repository: LedgerRepository
) : ViewModel() {

    private val _selectedDateFilter = MutableStateFlow<String?>(null)
    private val _fromDateIso = MutableStateFlow<String?>(null)
    private val _toDateIso = MutableStateFlow<String?>(null)
    private val _periodMode = MutableStateFlow(ReportPeriodMode.MONTHLY)
    private val _selectedAccount = MutableStateFlow<String?>(null)

    private val dayTransactionsFlow = _selectedDateFilter.flatMapLatest { date ->
        if (date == null) flowOf(emptyList()) else repository.observeTransactionsByDate(date)
    }

    private val accountTransactionsFlow = _selectedAccount.flatMapLatest { acc ->
        if (acc == null) flowOf(emptyList()) else repository.observeTransactionsByAccount(acc)
    }

    val uiState: StateFlow<ReportsUiState> = combine(
        repository.allTransactions,
        repository.dailySummaries,
        repository.accountSummaries,
        repository.settings,
        _selectedDateFilter,
        _fromDateIso,
        _toDateIso,
        _periodMode,
        _selectedAccount,
        dayTransactionsFlow,
        accountTransactionsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allBills = values[0] as List<BillTransaction>
        @Suppress("UNCHECKED_CAST")
        val daily = values[1] as List<DailySummary>
        @Suppress("UNCHECKED_CAST")
        val accounts = values[2] as List<AccountSummary>
        val settings = values[3] as BusinessSettings
        val selectedDate = values[4] as String?
        val fromDate = values[5] as String?
        val toDate = values[6] as String?
        val periodMode = values[7] as ReportPeriodMode
        val selectedAccount = values[8] as String?
        @Suppress("UNCHECKED_CAST")
        val dayTxs = values[9] as List<BillTransaction>
        @Suppress("UNCHECKED_CAST")
        val accTxs = values[10] as List<BillTransaction>

        val rangeFiltered = allBills.filter { bill ->
            val afterStart = fromDate == null || bill.billingDateIso >= fromDate
            val beforeEnd = toDate == null || bill.billingDateIso <= toDate
            afterStart && beforeEnd
        }

        val rangeTotals = LedgerTotals(
            count = rangeFiltered.size,
            totalTaxablePaise = rangeFiltered.sumOf { it.taxableAmountPaise },
            totalSgstPaise = rangeFiltered.sumOf { it.sgstAmountPaise },
            totalCgstPaise = rangeFiltered.sumOf { it.cgstAmountPaise },
            grandTotalPaise = rangeFiltered.sumOf { it.grandTotalPaise }
        )

        val periodSummaries = buildPeriodSummaries(rangeFiltered, periodMode)

        val filteredDaily = if (selectedDate == null) {
            daily
        } else {
            daily.filter { it.billingDateIso == selectedDate }
        }

        ReportsUiState(
            selectedDateFilter = selectedDate,
            fromDateIso = fromDate,
            toDateIso = toDate,
            periodMode = periodMode,
            dailySummaries = filteredDaily,
            selectedDayTransactions = dayTxs,
            accountSummaries = accounts,
            selectedAccount = selectedAccount,
            selectedAccountTransactions = accTxs,
            periodSummaries = periodSummaries,
            rangeTotals = rangeTotals,
            settings = settings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReportsUiState()
    )

    private fun buildPeriodSummaries(
        bills: List<BillTransaction>,
        mode: ReportPeriodMode
    ): List<PeriodSummary> {
        val grouped = when (mode) {
            ReportPeriodMode.DAILY -> bills.groupBy { it.billingDateIso }
            ReportPeriodMode.MONTHLY -> bills.groupBy { it.billingDateIso.take(7) }
            ReportPeriodMode.YEARLY -> bills.groupBy { it.billingDateIso.take(4) }
        }
        return grouped.entries
            .sortedByDescending { it.key }
            .map { (key, list) ->
                val label = when (mode) {
                    ReportPeriodMode.DAILY -> DateUtils.isoToDisplay(key)
                    ReportPeriodMode.MONTHLY -> DateUtils.formatMonthLabel(key)
                    ReportPeriodMode.YEARLY -> key
                }
                PeriodSummary(
                    periodKey = key,
                    periodLabel = label,
                    transactionCount = list.size,
                    totalTaxablePaise = list.sumOf { it.taxableAmountPaise },
                    totalSgstPaise = list.sumOf { it.sgstAmountPaise },
                    totalCgstPaise = list.sumOf { it.cgstAmountPaise },
                    grandTotalPaise = list.sumOf { it.grandTotalPaise }
                )
            }
    }

    fun selectDailyDate(dateIso: String?) {
        _selectedDateFilter.value = dateIso
    }

    fun selectAccount(accountNumber: String?) {
        _selectedAccount.value = accountNumber
    }

    fun setPeriodMode(mode: ReportPeriodMode) {
        _periodMode.value = mode
    }

    fun setFromDate(dateIso: String?) {
        _fromDateIso.value = dateIso
    }

    fun setToDate(dateIso: String?) {
        _toDateIso.value = dateIso
    }

    fun clearDateRange() {
        _fromDateIso.value = null
        _toDateIso.value = null
    }
}
