package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.LedgerRepository
import com.example.domain.model.BillTransaction
import com.example.domain.model.BusinessSettings
import com.example.domain.model.DashboardSummary
import com.example.domain.model.DateUtils
import com.example.ui.components.BarChartEntry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DashboardUiState(
    val summary: DashboardSummary = DashboardSummary(),
    val latestTransactions: List<BillTransaction> = emptyList(),
    val chartEntries: List<BarChartEntry> = emptyList(),
    val settings: BusinessSettings = BusinessSettings()
)

class DashboardViewModel(
    repository: LedgerRepository
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.dashboardSummary,
        repository.allTransactions,
        repository.dailySummaries,
        repository.settings
    ) { summary, allBills, daily, settings ->
        val latest = allBills.take(8)
        val recentDaily = daily
            .take(7)
            .reversed()
            .map { d ->
                val display = DateUtils.isoToDisplay(d.billingDateIso)
                BarChartEntry(
                    label = display.take(5),
                    valuePaise = d.grandTotalPaise
                )
            }
        DashboardUiState(
            summary = summary,
            latestTransactions = latest,
            chartEntries = recentDaily,
            settings = settings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )
}
