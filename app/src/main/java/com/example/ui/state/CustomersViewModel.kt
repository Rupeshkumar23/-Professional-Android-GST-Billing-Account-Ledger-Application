package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.LedgerRepository
import com.example.domain.model.BillTransaction
import com.example.domain.model.BusinessSettings
import com.example.domain.model.Customer
import com.example.domain.model.CustomerSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CustomersUiState(
    val searchQuery: String = "",
    val customers: List<CustomerSummary> = emptyList(),
    val selectedCustomer: CustomerSummary? = null,
    val selectedCustomerBills: List<BillTransaction> = emptyList(),
    val settings: BusinessSettings = BusinessSettings(),
    val message: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class CustomersViewModel(
    private val repository: LedgerRepository
) : ViewModel() {

    private val _search = MutableStateFlow("")
    private val _selectedCustomerId = MutableStateFlow<Long?>(null)
    private val _message = MutableStateFlow<String?>(null)

    private val selectedBillsFlow = _selectedCustomerId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeTransactionsByCustomer(id)
    }

    val uiState: StateFlow<CustomersUiState> = combine(
        _search,
        repository.customersWithStats,
        _selectedCustomerId,
        selectedBillsFlow,
        repository.settings,
        _message
    ) { values ->
        val query = (values[0] as String).trim().lowercase()
        @Suppress("UNCHECKED_CAST")
        val allCustomers = values[1] as List<CustomerSummary>
        val selectedId = values[2] as Long?
        @Suppress("UNCHECKED_CAST")
        val selectedBills = values[3] as List<BillTransaction>
        val settings = values[4] as BusinessSettings
        val message = values[5] as String?

        val filtered = if (query.isEmpty()) {
            allCustomers
        } else {
            allCustomers.filter {
                it.customer.name.lowercase().contains(query) ||
                    it.customer.accountNumber.lowercase().contains(query) ||
                    it.customer.phone.lowercase().contains(query)
            }
        }

        CustomersUiState(
            searchQuery = values[0] as String,
            customers = filtered,
            selectedCustomer = allCustomers.firstOrNull { it.customer.id == selectedId },
            selectedCustomerBills = selectedBills,
            settings = settings,
            message = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CustomersUiState()
    )

    fun updateSearch(query: String) {
        _search.value = query
    }

    fun selectCustomer(customerId: Long?) {
        _selectedCustomerId.value = customerId
    }

    fun saveCustomer(
        id: Long = 0L,
        name: String,
        accountNumber: String,
        phone: String,
        notes: String
    ) {
        viewModelScope.launch {
            val result = repository.saveCustomer(
                Customer(
                    id = id,
                    name = name,
                    accountNumber = accountNumber,
                    phone = phone,
                    notes = notes
                )
            )
            result.fold(
                onSuccess = {
                    _message.value = if (id > 0L) "Customer updated" else "Customer added"
                },
                onFailure = { err ->
                    _message.value = err.message ?: "Unable to save customer"
                }
            )
        }
    }

    fun deleteCustomer(customerId: Long) {
        viewModelScope.launch {
            repository.deleteCustomer(customerId)
            if (_selectedCustomerId.value == customerId) {
                _selectedCustomerId.value = null
            }
            _message.value = "Customer removed (historical bills preserved)"
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
