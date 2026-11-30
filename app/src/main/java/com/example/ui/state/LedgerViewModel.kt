package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.LedgerRepository
import com.example.domain.model.BillTransaction
import com.example.domain.model.BusinessSettings
import com.example.domain.model.LedgerTotals
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LedgerSortOrder(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First")
}

data class LedgerFilterState(
    val searchQuery: String = "",
    val selectedDateIso: String? = null,
    val selectedAccountNumber: String? = null,
    val sortOrder: LedgerSortOrder = LedgerSortOrder.NEWEST
)

data class LedgerUiState(
    val filter: LedgerFilterState = LedgerFilterState(),
    val transactions: List<BillTransaction> = emptyList(),
    val availableAccounts: List<String> = emptyList(),
    val totals: LedgerTotals = LedgerTotals(),
    val settings: BusinessSettings = BusinessSettings()
)

class LedgerViewModel(
    private val repository: LedgerRepository
) : ViewModel() {

    private val _filter = MutableStateFlow(LedgerFilterState())

    val uiState: StateFlow<LedgerUiState> = combine(
        _filter,
        repository.allTransactions,
        repository.settings
    ) { filter, allBills, settings ->
        val query = filter.searchQuery.trim().lowercase()
        val filtered = allBills.filter { bill ->
            val matchesQuery = query.isEmpty() ||
                bill.customerName.lowercase().contains(query) ||
                bill.accountNumber.lowercase().contains(query) ||
                bill.serialNumber.toString().contains(query) ||
                bill.invoiceNumber.lowercase().contains(query)

            val matchesDate = filter.selectedDateIso == null ||
                bill.billingDateIso == filter.selectedDateIso

            val matchesAccount = filter.selectedAccountNumber == null ||
                bill.accountNumber == filter.selectedAccountNumber

            matchesQuery && matchesDate && matchesAccount
        }.let { list ->
            when (filter.sortOrder) {
                LedgerSortOrder.NEWEST -> list.sortedWith(
                    compareByDescending<BillTransaction> { it.billingDateIso }
                        .thenByDescending { it.serialNumber }
                )
                LedgerSortOrder.OLDEST -> list.sortedWith(
                    compareBy<BillTransaction> { it.billingDateIso }
                        .thenBy { it.serialNumber }
                )
            }
        }

        val totals = LedgerTotals(
            count = filtered.size,
            totalTaxablePaise = filtered.sumOf { it.taxableAmountPaise },
            totalSgstPaise = filtered.sumOf { it.sgstAmountPaise },
            totalCgstPaise = filtered.sumOf { it.cgstAmountPaise },
            grandTotalPaise = filtered.sumOf { it.grandTotalPaise }
        )

        val accounts = allBills
            .map { it.accountNumber }
            .distinct()
            .sorted()

        LedgerUiState(
            filter = filter,
            transactions = filtered,
            availableAccounts = accounts,
            totals = totals,
            settings = settings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LedgerUiState()
    )

    fun updateSearchQuery(query: String) {
        _filter.update { it.copy(searchQuery = query) }
    }

    fun setDateFilter(dateIso: String?) {
        _filter.update { it.copy(selectedDateIso = dateIso) }
    }

    fun setAccountFilter(accountNumber: String?) {
        _filter.update { it.copy(selectedAccountNumber = accountNumber) }
    }

    fun toggleSortOrder() {
        _filter.update {
            it.copy(
                sortOrder = if (it.sortOrder == LedgerSortOrder.NEWEST) {
                    LedgerSortOrder.OLDEST
                } else {
                    LedgerSortOrder.NEWEST
                }
            )
        }
    }

    fun clearAllFilters() {
        _filter.value = LedgerFilterState()
    }

    fun deleteBill(billId: Long) {
        viewModelScope.launch {
            repository.deleteBill(billId)
        }
    }
}
