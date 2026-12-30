package com.example.jmd.features.invoice.presentation.viewmodel

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateOf

import com.example.jmd.features.invoice.data.mapper.InvoiceMapper
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep
import com.example.jmd.features.invoice.presentation.create_bill.event.InvoiceFormEvent
import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoicePrefill
import com.example.jmd.features.invoice.presentation.create_bill.state.OrderFormState
import com.example.core.states.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlin.collections.plus
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.example.core.base.BaseViewModel
import com.example.core.network.ApiResult
import com.example.core.states.StateRepository
import com.example.jmd.features.invoice.ChallanHtmlGenerator
import com.example.jmd.features.invoice.GuaranteeHtmlGenerator
import com.example.jmd.features.invoice.InvoiceHtmlGenerator
import com.example.core.states.UiEvent
import com.example.core.model.StateModel
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

@HiltViewModel
class InvoiceViewModel @Inject constructor(private val staterepo: StateRepository, private val repository: InvoiceRepository) : BaseViewModel() {


    lateinit var name: String  // ❌ Error

    var formState by mutableStateOf(InvoiceFormState())
        private set

    private val _Uistate = mutableStateOf(UiState<Unit>())
    val uistate get() = _Uistate

    private val _event = MutableSharedFlow<UiEvent>()
    val event = _event.asSharedFlow()

    private var gstinSearchJob: Job? = null

    /**
     * null = naya bill, non-null = us id ka existing bill edit ho raha hai.
     * Compose state hai taaki edit data async load hone par UI (title/button)
     * apne aap "Edit" mode me switch ho jaye.
     */
    var editingInvoiceId by mutableStateOf<Int?>(null)
        private set

    val isEditMode: Boolean get() = editingInvoiceId != null


    init {

        loadStates()
    }

    companion object {
        private const val TAG = "InvoiceViewModel"
        private const val SAVE_ERROR_MESSAGE = "Could not save invoice"
        private const val GSTIN_SEARCH_MIN_LENGTH = 2
        private const val GSTIN_SEARCH_DEBOUNCE_MS = 300L
    }

    val additionOperation = { x: Int, y: Int -> x + y }



    fun addition(a: Int, b: Int): Int = a + b


    fun calculate(a: Int, b: Int, operation: (Int, Int) -> Int): Int {
        return operation(a, b)
    }


    fun testing() {


        calculate(2, 3, additionOperation)


        //   formState.subtotal=20.0 // can not change due to immutability means "subtotal variable is val"

        // formState= formState.copy(subtotal=20.0) // it will change due to copy()function bcz copy() creates new object so the address in the memory for the formState will be change so that when the object get new memory address that why recomposition happens


        /*Golden Rule for Compose App
        =============================
        1) reference (memory address) change hota hai → UI ko pata chal jata hai → recomposition / update hota hai
        2) State should be IMMUTABLE and should be Update using copy()*/


        /*

        Shallow Copy
        =============

        1) formState.customer.name = "aman" // suppose if 'name' field type is 'var', then recomposition not happen bcz only outer class i.e; "InvoiceFormState" new object
        will be created but inner object reference will be same

      2) formState.copy(customer = CustomerState(name = "Aman")) // here both inner and outer object will be created and recomposition happens

         */

    }

    fun updateCustomer(update: (CustomerFormState) -> CustomerFormState) {

        formState = formState.copy(customer = update(formState.customer))
    }

    private fun updateOrder(update: (OrderFormState) -> OrderFormState) {

        formState = formState.copy(order = update(formState.order))
    }

    fun setSameAsBuyer(value: Boolean) {

        updateCustomer { customer ->
            customer.copy(isSameAsBuyer = value)
        }

        if (value) syncConsigneeWithBuyer()
    }

    private fun syncConsigneeWithBuyer() {

        updateCustomer { customer ->

            customer.copy(
                consigneeState = customer.consigneeState.copy(
                    Consgineename = customer.name,
                    Consgineephone = customer.phone,
                    Consigneeaddress = customer.address,
                    ConsigneeGstin = customer.gstin,
                    Consigneestate = customer.state
                )
            )
        }
    }

    // Buyer ke har field ka entry point VM me hai, taaki "same as buyer"
    // on hone par consignee turant sync ho jaye — screen se seedha
    // updateCustomer call karne se ye sync miss ho jata tha.

    fun onCustomerNameChange(value: String) {
        updateCustomer { it.copy(name = value) }
        syncConsigneeIfSameAsBuyer()
    }

    fun onCustomerPhoneChange(value: String) {
        updateCustomer { it.copy(phone = value) }
        syncConsigneeIfSameAsBuyer()
    }

    fun onCustomerAddressChange(value: String) {
        updateCustomer { it.copy(address = value) }
        syncConsigneeIfSameAsBuyer()
    }

    fun onCustomerStateSelected(value: StateModel) {
        updateCustomer { it.copy(state = value) }
        syncConsigneeIfSameAsBuyer()
    }

    private fun syncConsigneeIfSameAsBuyer() {
        if (formState.customer.isSameAsBuyer) syncConsigneeWithBuyer()
    }

    /**
     * GSTIN field ka single entry point: value update + DB me purane
     * customers ka debounced search.
     */
    fun onCustomerGstinChange(gstin: String) {

        updateCustomer { it.copy(gstin = gstin) }

        syncConsigneeIfSameAsBuyer()

        searchCustomersByGstin(gstin)
    }

    private fun searchCustomersByGstin(query: String) {

        gstinSearchJob?.cancel()

        if (query.length < GSTIN_SEARCH_MIN_LENGTH) {
            updateCustomer { it.copy(gstinSuggestions = emptyList()) }
            return
        }

        gstinSearchJob = viewModelScope.launch {

            delay(GSTIN_SEARCH_DEBOUNCE_MS)

            val matches = repository.searchCustomersByGstin(query)

            updateCustomer { it.copy(gstinSuggestions = matches) }
        }
    }

    /**
     * List me se customer choose karne par poora buyer block auto-fill.
     */
    fun onCustomerSuggestionSelected(suggestion: CustomerSuggestion) {

        gstinSearchJob?.cancel()

        updateCustomer { customer ->

            customer.copy(
                name = suggestion.name,
                phone = suggestion.phone,
                address = suggestion.address,
                gstin = suggestion.gstin,
                state = resolveState(suggestion),
                gstinSuggestions = emptyList(),
                nameError = null,
                phoneError = null,
                addressError = null,
                gstinError = null,
                stateError = null
            )
        }

        syncConsigneeIfSameAsBuyer()
    }

    /** Saved stateId ko current dropdown list ke StateModel se match karo. */
    private fun resolveState(suggestion: CustomerSuggestion): StateModel? {

        return formState.stateList.firstOrNull {
            it.stateCode == suggestion.stateId
        } ?: suggestion.stateName
            .takeIf { it.isNotBlank() }
            ?.let { StateModel(it, suggestion.stateId) }
    }


    fun loadStates() {
        formState = formState.copy(stateList = staterepo.getStates())
    }

    /**
     * Edit screen open hote hi saved invoice ko form me auto-fill karta hai.
     * Dobara call hone par kuch nahi karta, warna user ke kiye hue edits
     * har recomposition/config-change par wapas DB value se overwrite ho jate.
     */
    fun loadInvoiceForEdit(invoiceId: Int) {

        if (editingInvoiceId == invoiceId) return

        launchSafe(
            onError = { message ->
                viewModelScope.launch { _event.emit(UiEvent.ShowError(message)) }
            }
        ) {
            val data = repository.getInvoiceById(invoiceId)

            if (data == null) {
                _event.emit(UiEvent.ShowError("Invoice not found"))
                return@launchSafe
            }

            editingInvoiceId = invoiceId

            formState = InvoiceMapper.toFormState(data, formState.stateList)
        }
    }


    /**
     * PO scan review ke baad form bharta hai. Kuch save nahi hota — user
     * wahi teen steps dekh kar khud "Generate Invoice" dabata hai.
     */
    fun prefillFromPo(prefill: InvoicePrefill) {

        gstinSearchJob?.cancel()

        editingInvoiceId = null

        formState = InvoiceFormState(
            stateList = formState.stateList,
            customer = prefill.customer,
            order = prefill.order,
            items = prefill.items,
            selectedTax = prefill.taxRate
        )

        syncConsigneeIfSameAsBuyer()
        calculateFinalAmount()
    }

    fun addItem(item: InvoiceItem) {

        val updatedItems = formState.items + item

        formState = formState.copy(
            items = updatedItems
        )
        calculateFinalAmount()
    }

    fun updateItem(index: Int, item: InvoiceItem) {

        if (index !in formState.items.indices) return

        val updatedItems = formState.items.toMutableList().apply {
            set(index, item)
        }

        formState = formState.copy(
            items = updatedItems
        )
        calculateFinalAmount()
    }

    fun removeItemAt(index: Int) {

        if (index !in formState.items.indices) return

        val updatedItems = formState.items.toMutableList().apply {
            removeAt(index)
        }

        formState = formState.copy(
            items = updatedItems
        )
        calculateFinalAmount()
    }


    fun onNextClick() {

        when (formState.step) {

            InvoiceStep.CUSTOMER -> {


                //  val isCustomerValid = validateCustomer()
                //val isConsigneeValid = validateConsignee()

                //  if (isCustomerValid && isConsigneeValid) {
                nextStep()
                //}
                // nextStep()
            }

            InvoiceStep.ORDER_DETAILS -> {
                nextStep()
            }

            InvoiceStep.ITEMS -> {

                if (formState.items.isEmpty()) {
                    return // optionally show toast/snackbar later
                }

                if (formState.selectedTax == null) {
                    viewModelScope.launch {
                        _event.emit(UiEvent.ShowError("Please select a Tax Slab"))
                    }
                    return
                }

                calculateFinalAmount()
                nextStep()

                generateeInvoice()
            }

            /*InvoiceStep.PREVIEW -> {
                // final submit later

                //generateeInvoice()
            }*/
        }
    }

    fun onTaxSelected(tax: Int) {

        formState = formState.copy(
            selectedTax = tax,
            showTaxDialog = false
        )

        calculateFinalAmount()
    }

    fun onRoundOffToggle(enabled: Boolean) {
        formState = formState.copy(isRoundOffEnabled = enabled)
        calculateFinalAmount()
    }

    fun dismissTaxDialog() {
        formState = formState.copy(showTaxDialog = false)
    }

    private fun calculateFinalAmount() {

        val subtotal = formState.items.sumOf {
            it.qty * it.price
        }

        val taxPercent = formState.selectedTax ?: 0

        val taxAmount = subtotal * taxPercent / 100

        var total = subtotal + taxAmount
        var roundOffAmount = 0.0

        if (formState.isRoundOffEnabled) {
            val roundedTotal = Math.round(total).toDouble()
            roundOffAmount = roundedTotal - total
            total = roundedTotal
        }

        formState = formState.copy(
            subtotal = subtotal,
            tax = taxAmount,
            roundOffAmount = roundOffAmount,
            total = total
        )
    }

    fun nextStep() {
        formState = formState.copy(
            step = when (formState.step) {
                InvoiceStep.CUSTOMER -> InvoiceStep.ORDER_DETAILS
                InvoiceStep.ORDER_DETAILS -> InvoiceStep.ITEMS
                // InvoiceStep.ITEMS -> InvoiceStep.PREVIEW
                //  InvoiceStep.PREVIEW -> InvoiceStep.PREVIEW
                InvoiceStep.ITEMS -> InvoiceStep.ITEMS
            }
        )
    }

    fun previousStep() {
        formState = formState.copy(
            step = when (formState.step) {
                //  InvoiceStep.PREVIEW -> InvoiceStep.ITEMS
                InvoiceStep.ITEMS -> InvoiceStep.ORDER_DETAILS
                InvoiceStep.ORDER_DETAILS -> InvoiceStep.CUSTOMER
                InvoiceStep.CUSTOMER -> InvoiceStep.CUSTOMER
                // InvoiceStep.CUSTOMER -> TODO()
            }
        )
    }

    fun validateCustomer(): Boolean {

        var isValid = true

        updateCustomer { customer ->

            val nameError =
                if (customer.name.isBlank()) "Name required" else null

            val phoneError =
                if (customer.phone.length < 10) "Invalid phone" else null

            val addError =
                if (customer.address.isEmpty()) "Invalid Address" else null

            val stateError =
                if (customer.state == null) "Select state" else null

            val gstinError =
                if (customer.gstin.length != 15) "Invalid GSTIN" else null

            if (nameError != null || phoneError != null || addError != null ||
                stateError != null || gstinError != null
            ) {
                isValid = false
            }

            customer.copy(
                nameError = nameError,
                phoneError = phoneError,
                addressError = addError,
                stateError = stateError,
                gstinError = gstinError
            )
        }

        return isValid
    }

    fun validateConsignee(): Boolean {

        var isValid = true

        updateCustomer { customer ->

            if (!customer.isSameAsBuyer) {

                val cons = customer.consigneeState

                val nameError =
                    if (cons.Consgineename.isBlank()) "Required" else null

                val phoneError =
                    if (cons.Consgineephone.length < 10) "Invalid" else null

                val addError =
                    if (cons.Consigneeaddress.isEmpty()) "Invalid Address" else null

                val gstinError =
                    if (cons.ConsigneeGstin.isEmpty()) "Invalid GSTIN" else null

                val stateError =
                    if (cons.Consigneestate == null) "Select state" else null

                if (nameError != null || phoneError != null || addError != null || gstinError != null || stateError != null) {
                    isValid = false
                }

                customer.copy(
                    consigneeState = cons.copy(
                        nameError = nameError,
                        phoneError = phoneError,
                        gstinError = gstinError,
                        addressError = addError,
                        stateError = stateError
                    )
                )

            } else customer
        }

        return isValid
    }

    fun generateeInvoice() {

        // ✅ BUSINESS VALIDATION
//        if (email.isBlank() || password.isBlank()) {
//            _state.value = UiState(error = "Email and password cannot be empty")
//            return
//        }

        // ✅ SINGLE coroutine entry point
        launchSafe(
            onError = { message ->
                _Uistate.value = UiState(error = message)
            }
        ) {
            _Uistate.value = UiState(isLoading = true)

            val editId = editingInvoiceId

            val saveResult = if (editId != null) {
                repository.updateInvoice(editId, formState)
            } else {
                repository.createInvoice(formState)
            }

            when (val result = saveResult) {
                is ApiResult.Success<String> -> {
                    _Uistate.value = UiState(isLoading = false)
                    _event.emit(
                        UiEvent.NavigateToPreview(result.data)
                    )
                    // _Uistate.value = UiState(data = Unit)
                    // _event.emit(UiEvent.ShowSuccess("Success"))
                }

                is ApiResult.Error -> {

                    // Asli reason log me, user ko simple message
                    Log.e(TAG, "Invoice save failed: ${result.message}")

                    _Uistate.value = UiState(isLoading = false)

                    _event.emit(
                        UiEvent.ShowError(SAVE_ERROR_MESSAGE)
                    )
//                    _Uistate.value = UiState(error = result.message)
//                    _event.emit(UiEvent.ShowSuccess("Error"))
                }

                else -> {
                    _Uistate.value = UiState(isLoading = false)
                    System.out.println(result.toString())
                    _event.emit(UiEvent.ShowSuccess("Err"))
                }
            }
        }
    }


//
//    fun generateHtml(context: Context): String? {
//
//        val state = formState ?: return null
//
//        val request = InvoiceMapper.toRequest(state)
//
//        return InvoiceHtmlGenerator().generate(context, request)
//    }


    /*private fun updateOrder(
        update: OrderFormState.() -> OrderFormState
    ) {
        formState = formState.copy(
            order = formState.order.update()
        )
    }

    fun onEvent(event: InvoiceFormEvent) {
        when (event) {

            is InvoiceFormEvent.InvoiceNumberChanged -> {
                updateOrder {
                    copy(invoiceNumber = event.value)
                }
            }
++
            is InvoiceFormEvent.InvoiceDateChanged -> {
                updateOrder {
                    copy(invoiceDate = event.value)
                }
            }

            is InvoiceFormEvent.ChallanNumberChanged -> {
                updateOrder {
                    copy(challanNumber = event.value)
                }
            }

            is InvoiceFormEvent.ChallanDateChanged -> {
                updateOrder {
                    copy(challanDate = event.value)
                }
            }
            }*/


//    fun onEvent(event: InvoiceFormEvent) {
//        when (event) {
//
//            is InvoiceFormEvent.InvoiceNumberChanged -> {
//                formState = formState.copy(abc = event.value)
//            }
//
//            is InvoiceFormEvent.InvoiceDateChanged -> {
//                state = state.copy(invoiceDate = event.value)
//            }
//
//            is InvoiceFormEvent.ChallanNumberChanged -> {
//                state = state.copy(challanNumber = event.value)
//            }
//
//            is InvoiceFormEvent.ChallanDateChanged -> {
//                state = state.copy(challanDate = event.value)
//            }
//
//            is InvoiceFormEvent.PoNumberChanged -> {
//                state = state.copy(poNumber = event.value)
//            }
//
//            is InvoiceFormEvent.PoDateChanged -> {
//                state = state.copy(poDate = event.value)
//            }
//
//            is InvoiceFormEvent.TransportationChanged -> {
//                state = state.copy(transportation = event.value)
//            }
//
//            is InvoiceFormEvent.WeightChanged -> {
//                state = state.copy(weightApprox = event.value)
//            }
//        }
//    }


    fun onEvent(event: InvoiceFormEvent) {
        when (event) {

            // Invoice change hote hi challan hamesha uski value le leta hai.
            // Challan ko user baad me edit kar sakta hai, par agli baar
            // invoice badla to wo edit overwrite ho jayega.
            is InvoiceFormEvent.InvoiceNumberChanged -> {
                updateOrder {
                    it.copy(
                        invoiceNumber = event.value,
                        challanNumber = event.value
                    )
                }
            }

            is InvoiceFormEvent.InvoiceDateChanged -> {
                updateOrder {
                    it.copy(
                        invoiceDate = event.value,
                        challanDate = event.value
                    )
                }
            }

            is InvoiceFormEvent.ChallanNumberChanged -> {
                updateOrder { it.copy(challanNumber = event.value) }
            }

            is InvoiceFormEvent.ChallanDateChanged -> {
                updateOrder { it.copy(challanDate = event.value) }
            }

            is InvoiceFormEvent.PoNumberChanged -> {
                updateOrder { it.copy(poNumber = event.value) }
            }

            is InvoiceFormEvent.PoDateChanged -> {
                updateOrder { it.copy(poDate = event.value) }
            }

            is InvoiceFormEvent.TransportationChanged -> {
                updateOrder { it.copy(transportation = event.value) }
            }

            is InvoiceFormEvent.WeightChanged -> {
                updateOrder { it.copy(weightApprox = event.value) }
            }
        }


    }

    /* fun generateHtml(): InvoiceRequest? {
        val state = formState ?: return null
        return InvoiceMapper.toRequest(state)
    }*/

    fun generateHtml(context: Context): String? {
        val state = formState ?: return null

        val request = InvoiceMapper.toRequest(state)

        return InvoiceHtmlGenerator().generate(context, request)
    }



    suspend fun loadLatestInvoice(context: Context): String {

        return repository.getLatestInvoice()?.let { data ->

            val request = InvoiceMapper.toRequestFromDB(data)
            InvoiceHtmlGenerator().generate(context, request)

        } ?: ""
    }

    suspend fun loadLatestChallan(context: Context): String {

        return repository.getLatestInvoice()?.let { data ->

            val request = InvoiceMapper.toRequestFromDB(data)
            ChallanHtmlGenerator().generate(context, request)

        } ?: ""
    }

    suspend fun loadLatestGuarantee(context: Context): String {

        return repository.getLatestInvoice()?.let { data ->

            val request = InvoiceMapper.toRequestFromDB(data)
            GuaranteeHtmlGenerator().generate(context, request)

        } ?: ""
    }

}

