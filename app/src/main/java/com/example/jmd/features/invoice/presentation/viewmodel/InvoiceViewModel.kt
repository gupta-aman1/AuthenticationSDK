package com.example.jmd.features.invoice.presentation.viewmodel

import android.content.Context
import androidx.compose.runtime.mutableStateOf

import com.example.jmd.features.invoice.data.mapper.InvoiceMapper
import com.example.jmd.features.invoice.domain.repository.InvoiceRepository
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep
import com.example.jmd.features.invoice.presentation.create_bill.event.InvoiceFormEvent
import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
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


    init {

        loadStates()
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

    fun setSameAsBuyer(value: Boolean) {

        updateCustomer { customer ->

            if (value) {

                customer.copy(
                    isSameAsBuyer = true,
                    consigneeState = customer.consigneeState.copy(
                        Consgineename = customer.name,
                        Consgineephone = customer.phone,
                        Consigneeaddress = customer.address,
                        ConsigneeGstin = customer.gstin,
                        Consigneestate = customer.state
                    )
                )

            } else {

                customer.copy(isSameAsBuyer = false)
            }
        }
    }


    fun loadStates() {
        formState = formState.copy(stateList = staterepo.getStates())
    }


    fun addItem(item: InvoiceItem) {

        val updatedItems = formState.items + item

        formState = formState.copy(
            items = updatedItems
        )
        calculateFinalAmount()
    }

    fun removeItem(item: InvoiceItem) {

        val updatedItems = formState.items - item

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

            when (val result = repository.createInvoice(formState)) {
                is ApiResult.Success<String> -> {
                    _Uistate.value = UiState(isLoading = false)
                    _event.emit(
                        UiEvent.NavigateToPreview(result.data)
                    )
                    // _Uistate.value = UiState(data = Unit)
                    // _event.emit(UiEvent.ShowSuccess("Success"))
                }

                is ApiResult.Error -> {

                    _Uistate.value = UiState(isLoading = false)

                    _event.emit(
                        UiEvent.ShowError(result.message)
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

            is InvoiceFormEvent.InvoiceNumberChanged -> {
                formState = formState.copy(
                    order = formState.order.copy(
                        invoiceNumber = event.value
                    )
                )
            }

            is InvoiceFormEvent.InvoiceDateChanged -> {
                formState = formState.copy(
                    order = formState.order.copy(
                        invoiceDate = event.value
                    )
                )
            }

            is InvoiceFormEvent.ChallanNumberChanged -> {
                formState = formState.copy(
                    order = formState.order.copy(
                        challanNumber = event.value
                    )
                )
            }

            is InvoiceFormEvent.ChallanDateChanged -> {
                formState = formState.copy(
                    order = formState.order.copy(
                        challanDate = event.value
                    )
                )
            }

            is InvoiceFormEvent.PoNumberChanged -> {
                formState = formState.copy(
                    order = formState.order.copy(
                        poNumber = event.value
                    )
                )
            }

            is InvoiceFormEvent.PoDateChanged -> {
                formState = formState.copy(
                    order = formState.order.copy(
                        poDate = event.value
                    )
                )
            }

            is InvoiceFormEvent.TransportationChanged -> {
                formState = formState.copy(
                    order = formState.order.copy(
                        transportation = event.value
                    )
                )
            }

            is InvoiceFormEvent.WeightChanged -> {
                formState = formState.copy(
                    order = formState.order.copy(
                        weightApprox = event.value
                    )
                )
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

