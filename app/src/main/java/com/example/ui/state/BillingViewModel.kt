package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.LedgerRepository
import com.example.domain.model.BillTransaction
import com.example.domain.model.CurrencyUtils
import com.example.domain.model.CustomerSummary
import com.example.domain.model.DateUtils
import com.example.domain.model.GstBreakdown
import com.example.domain.model.GstCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BillingFormState(
    val editingBillId: Long? = null,
    val serialNumberInput: String = "",
    val invoiceNumberInput: String = "",
    val billingDateIso: String = DateUtils.todayIso(),
    val selectedCustomerId: Long? = null,
    val customerNameInput: String = "",
    val accountNumberInput: String = "",
    val taxableAmountInput: String = "",
    val descriptionInput: String = "",
    val sgstRateBps: Int = 900,
    val cgstRateBps: Int = 900,
    val currencySymbol: String = "₹",
    val invoicePrefix: String = "INV-",
    val isInvoiceManuallyEdited: Boolean = false,
    val isSerialManuallyEdited: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val savedBill: BillTransaction? = null
) {
    val parsedTaxablePaise: Long
        get() = CurrencyUtils.parseToPaiseOrNull(taxableAmountInput) ?: 0L

    val breakdown: GstBreakdown
        get() = GstCalculator.calculate(
            taxablePaise = parsedTaxablePaise,
            sgstRateBps = sgstRateBps,
            cgstRateBps = cgstRateBps
        )

    val hasAnyUserInput: Boolean
        get() = customerNameInput.isNotBlank() ||
            accountNumberInput.isNotBlank() ||
            taxableAmountInput.isNotBlank() ||
            descriptionInput.isNotBlank()
}

data class BillingScreenUiState(
    val form: BillingFormState = BillingFormState(),
    val customers: List<CustomerSummary> = emptyList(),
    val nextSuggestedSerial: Long = 1L
)

class BillingViewModel(
    private val repository: LedgerRepository
) : ViewModel() {

    private val _form = MutableStateFlow(BillingFormState())

    val uiState: StateFlow<BillingScreenUiState> = combine(
        _form,
        repository.customersWithStats,
        repository.nextSuggestedSerial,
        repository.settings
    ) { form, customers, nextSerial, settings ->
        var syncedForm = form.copy(currencySymbol = settings.currencySymbol, invoicePrefix = settings.invoicePrefix)
        if (syncedForm.editingBillId == null) {
            if (!syncedForm.isSerialManuallyEdited && syncedForm.serialNumberInput.isBlank()) {
                syncedForm = syncedForm.copy(serialNumberInput = nextSerial.toString())
            }
            if (!syncedForm.isInvoiceManuallyEdited && syncedForm.invoiceNumberInput.isBlank()) {
                val serialPart = syncedForm.serialNumberInput.ifBlank { nextSerial.toString() }
                syncedForm = syncedForm.copy(invoiceNumberInput = "${settings.invoicePrefix}$serialPart")
            }
            if (syncedForm.sgstRateBps != settings.defaultSgstRateBps ||
                syncedForm.cgstRateBps != settings.defaultCgstRateBps
            ) {
                syncedForm = syncedForm.copy(
                    sgstRateBps = settings.defaultSgstRateBps,
                    cgstRateBps = settings.defaultCgstRateBps
                )
            }
        }
        BillingScreenUiState(
            form = syncedForm,
            customers = customers,
            nextSuggestedSerial = nextSerial
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BillingScreenUiState()
    )

    init {
        viewModelScope.launch {
            val settings = repository.settings.first()
            val nextSerial = repository.nextSuggestedSerial.first()
            _form.update {
                if (it.editingBillId == null) {
                    it.copy(
                        serialNumberInput = nextSerial.toString(),
                        invoiceNumberInput = "${settings.invoicePrefix}$nextSerial",
                        sgstRateBps = settings.defaultSgstRateBps,
                        cgstRateBps = settings.defaultCgstRateBps,
                        currencySymbol = settings.currencySymbol,
                        invoicePrefix = settings.invoicePrefix
                    )
                } else it
            }
        }
    }

    fun loadBillForEdit(billId: Long?) {
        if (billId == null || billId <= 0L) {
            startNewBill()
            return
        }
        viewModelScope.launch {
            val bill = repository.getBillById(billId) ?: return@launch
            val settings = repository.getSettingsOnce()
            _form.value = BillingFormState(
                editingBillId = bill.id,
                serialNumberInput = bill.serialNumber.toString(),
                invoiceNumberInput = bill.invoiceNumber,
                billingDateIso = bill.billingDateIso,
                selectedCustomerId = bill.customerId,
                customerNameInput = bill.customerName,
                accountNumberInput = bill.accountNumber,
                taxableAmountInput = CurrencyUtils.paiseToPlainDecimal(bill.taxableAmountPaise),
                descriptionInput = bill.description,
                sgstRateBps = bill.sgstRateBps,
                cgstRateBps = bill.cgstRateBps,
                currencySymbol = settings.currencySymbol,
                invoicePrefix = settings.invoicePrefix,
                isInvoiceManuallyEdited = true,
                isSerialManuallyEdited = true
            )
        }
    }

    fun startNewBill() {
        viewModelScope.launch {
            val settings = repository.getSettingsOnce()
            val nextSerial = repository.nextSuggestedSerial.first()
            _form.value = BillingFormState(
                serialNumberInput = nextSerial.toString(),
                invoiceNumberInput = "${settings.invoicePrefix}$nextSerial",
                billingDateIso = DateUtils.todayIso(),
                sgstRateBps = settings.defaultSgstRateBps,
                cgstRateBps = settings.defaultCgstRateBps,
                currencySymbol = settings.currencySymbol,
                invoicePrefix = settings.invoicePrefix
            )
        }
    }

    fun updateSerialNumber(value: String) {
        val digitsOnly = value.filter { it.isDigit() }
        _form.update { state ->
            val updatedInvoice = if (!state.isInvoiceManuallyEdited && state.editingBillId == null) {
                "${state.invoicePrefix}$digitsOnly"
            } else {
                state.invoiceNumberInput
            }
            state.copy(
                serialNumberInput = digitsOnly,
                invoiceNumberInput = updatedInvoice,
                isSerialManuallyEdited = true,
                errorMessage = null
            )
        }
    }

    fun updateInvoiceNumber(value: String) {
        _form.update {
            it.copy(
                invoiceNumberInput = value,
                isInvoiceManuallyEdited = true,
                errorMessage = null
            )
        }
    }

    fun updateBillingDate(dateIso: String) {
        _form.update { it.copy(billingDateIso = dateIso, errorMessage = null) }
    }

    fun updateCustomerName(value: String) {
        _form.update {
            it.copy(
                customerNameInput = value,
                selectedCustomerId = null,
                errorMessage = null
            )
        }
    }

    fun updateAccountNumber(value: String) {
        _form.update { it.copy(accountNumberInput = value, errorMessage = null) }
    }

    fun selectExistingCustomer(summary: CustomerSummary) {
        _form.update {
            it.copy(
                selectedCustomerId = summary.customer.id,
                customerNameInput = summary.customer.name,
                accountNumberInput = summary.customer.accountNumber,
                errorMessage = null
            )
        }
    }

    fun updateTaxableAmount(value: String) {
        val filtered = buildString {
            var hasDot = false
            for (ch in value) {
                if (ch.isDigit()) {
                    append(ch)
                } else if (ch == '.' && !hasDot) {
                    hasDot = true
                    append(ch)
                }
            }
        }
        _form.update { it.copy(taxableAmountInput = filtered, errorMessage = null) }
    }

    fun updateDescription(value: String) {
        _form.update { it.copy(descriptionInput = value) }
    }

    fun dismissSavedDialog() {
        _form.update { it.copy(savedBill = null) }
    }

    fun saveBill() {
        val current = uiState.value.form
        val serial = current.serialNumberInput.toLongOrNull()
        if (serial == null || serial <= 0L) {
            _form.update { it.copy(errorMessage = "Please enter a valid positive Serial Number.") }
            return
        }
        if (current.invoiceNumberInput.isBlank()) {
            _form.update { it.copy(errorMessage = "Invoice Number cannot be empty.") }
            return
        }
        if (current.customerNameInput.isBlank()) {
            _form.update { it.copy(errorMessage = "Please enter or select a Customer Name.") }
            return
        }
        if (current.accountNumberInput.isBlank()) {
            _form.update { it.copy(errorMessage = "Please enter an Account Number.") }
            return
        }
        val taxablePaise = CurrencyUtils.parseToPaiseOrNull(current.taxableAmountInput)
        if (taxablePaise == null || taxablePaise <= 0L) {
            _form.update { it.copy(errorMessage = "Please enter a valid Taxable Amount greater than ₹0.00.") }
            return
        }

        _form.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            val result = repository.saveBill(
                editingBillId = current.editingBillId,
                serialNumber = serial,
                invoiceNumber = current.invoiceNumberInput,
                billingDateIso = current.billingDateIso,
                selectedCustomerId = current.selectedCustomerId,
                customerName = current.customerNameInput,
                accountNumber = current.accountNumberInput,
                taxablePaise = taxablePaise,
                sgstRateBps = current.sgstRateBps,
                cgstRateBps = current.cgstRateBps,
                description = current.descriptionInput
            )
            result.fold(
                onSuccess = { saved ->
                    val settings = repository.getSettingsOnce()
                    val nextSerial = repository.nextSuggestedSerial.first()
                    _form.value = BillingFormState(
                        serialNumberInput = nextSerial.toString(),
                        invoiceNumberInput = "${settings.invoicePrefix}$nextSerial",
                        billingDateIso = current.billingDateIso,
                        sgstRateBps = settings.defaultSgstRateBps,
                        cgstRateBps = settings.defaultCgstRateBps,
                        currencySymbol = settings.currencySymbol,
                        invoicePrefix = settings.invoicePrefix,
                        savedBill = saved
                    )
                },
                onFailure = { err ->
                    _form.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.message ?: "Failed to save bill."
                        )
                    }
                }
            )
        }
    }
}
