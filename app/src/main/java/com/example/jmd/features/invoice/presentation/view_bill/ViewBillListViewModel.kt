package com.example.jmd.features.invoice.presentation.view_bill

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jmd.features.invoice.ChallanHtmlGenerator
import com.example.jmd.features.invoice.GuaranteeHtmlGenerator
import com.example.jmd.features.invoice.InvoiceHtmlGenerator
import com.example.jmd.features.invoice.data.local.relation.InvoiceWithFullData
import com.example.jmd.features.invoice.data.mapper.InvoiceMapper
import com.example.jmd.features.invoice.domain.repository.model.Invoice
import com.example.jmd.features.invoice.domain.repository.usecases.GetInvoicesUseCase
import com.example.jmd.features.invoice.export.DocumentType
import com.example.jmd.features.invoice.export.ExportDocument
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ViewBillListViewModel @Inject constructor(private val getInvoicesUseCase: GetInvoicesUseCase) : ViewModel() {

    private val _state = MutableStateFlow(ViewBillListState())
    val state = _state.asStateFlow()

    private val _invoiceData = MutableStateFlow<InvoiceWithFullData?>(null)

    val invoiceData = _invoiceData.asStateFlow()



    private val _action = MutableSharedFlow<ViewBillListAction>()

    val action = _action.asSharedFlow()

    init {
        loadInvoices()
    }

    private fun loadInvoices() {
        viewModelScope.launch {

            getInvoicesUseCase()
                .onStart {
                    _state.update {
                        it.copy(isLoading = true)
                    }
                }
                .catch { exception ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = exception.message
                        )
                    }
                }
                .collect { invoices ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            invoiceList = invoices
                        )
                    }
                }
        }
    }

    fun onEvent(event: ViewBillListEvent) {

        when (event) {

            is ViewBillListEvent.OnViewBillClick -> {
                openBill(event.invoice)
            }

            is ViewBillListEvent.OnViewChallanClick -> {
                openChallan(event.invoice)
            }

            is ViewBillListEvent.OnViewCertificateClick -> {
                openCertificate(event.invoice)
            }

            is ViewBillListEvent.OnEditClick -> {
                openEdit(event.invoice)
            }
        }
    }

    private fun openEdit(invoice: Invoice) {
        viewModelScope.launch {
            // Edit screen invoice ki row id se load hota hai, invoiceNumber se
            // nahi — invoiceNumber user-editable hai aur duplicate ho sakta hai.
            _action.emit(
                ViewBillListAction.OpenEdit(invoice.id)
            )
        }
    }

    private fun openBill(invoice: Invoice) {
        viewModelScope.launch {

//            val path = invoice.billPath

           /* if (path.isNullOrEmpty()) {
                _action.send(
                    ViewBillListAction.ShowError("Bill not found")
                )
                return@launch
            }*/

            val invoiceNumber = invoice.invoiceNumber

            _action.emit(
                ViewBillListAction.OpenBill(invoiceNumber)
            )
        }
    }

    private fun openChallan(invoice: Invoice) {
        viewModelScope.launch {

//            val path = invoice.challanPath
//
//            if (path.isNullOrEmpty()) {
//                _action.emit(
//                    ViewBillListAction.ShowError("Challan not found")
//                )
//                return@launch
//            }
            val invoiceNumber = invoice.invoiceNumber

            _action.emit(
                ViewBillListAction.OpenChallan(invoiceNumber)
            )
        }
    }

    private fun openCertificate(invoice: Invoice) {
        viewModelScope.launch {

//            val path = invoice.certificatePath
//
//            if (path.isNullOrEmpty()) {
//                _action.emit(
//                    ViewBillListAction.ShowError("Certificate not found")
//                )
//                return@launch
//            }


            val invoiceNumber = invoice.invoiceNumber
            _action.emit(
                ViewBillListAction.OpenCertificate(invoiceNumber)
            )
        }
    }


    fun loadInvoiceByNumber(invoiceNumber: String) {

        getInvoicesUseCase.getInvoiceByNumber(invoiceNumber)
            .onEach { result ->

                _invoiceData.value = result

            }
            .launchIn(viewModelScope)
    }

    /** The three documents of an invoice, with the same HTML as in the preview. */
    suspend fun loadDocuments(invoiceNumber: String, context: Context): List<ExportDocument> {

        val invoice = getInvoicesUseCase.getInvoiceByNumber(invoiceNumber).first() ?: return emptyList()

        return listOf("bill", "challan", "certificate").mapNotNull { type ->
            // One that cannot be made must not stop the other two
            runCatching { generateInvoiceHtml(invoice, context, type) }
                .onFailure { Log.e("ViewBillList", "Cannot make $type", it) }
                .getOrNull()
                ?.let { ExportDocument(DocumentType.fromRoute(type), invoice.invoice.invoiceNumber, it) }
        }
    }

    fun generateInvoiceHtml(
        invoice: InvoiceWithFullData,
        context: Context,
        type: String?
    ): String {

        val request =
            InvoiceMapper.toRequestFromDB(invoice)

        return if(type == "bill") {
            InvoiceHtmlGenerator()
                .generate(context, request)
        }
        else if (type == "challan"){
            ChallanHtmlGenerator()
                .generate(context, request)
        }
        else{
            GuaranteeHtmlGenerator()
                .generate(context, request)
        }
    }

}
