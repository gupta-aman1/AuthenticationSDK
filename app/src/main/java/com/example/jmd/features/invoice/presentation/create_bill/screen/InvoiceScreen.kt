package com.example.jmd.features.invoice.presentation.create_bill.screen

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.jmd.features.invoice.presentation.create_bill.component.BottomBar
import com.example.jmd.features.invoice.presentation.create_bill.component.InvoiceStepper
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep
import com.example.jmd.features.invoice.presentation.create_bill.screen.step.CustomerStep
import com.example.jmd.features.invoice.presentation.create_bill.screen.step.ItemStep
import com.example.jmd.features.invoice.presentation.create_bill.screen.step.OrderFormContent
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import com.example.core.states.UiEvent

@Composable
fun InvoiceScreen(
    viewModel: InvoiceViewModel,
    onNavigate: (String, String) -> Unit
) {

    val state = viewModel.formState
    val uistate = viewModel.uistate
    val context = LocalContext.current
    Scaffold(

        bottomBar = {
            BottomBar(
                step = state.step,
                onNext = viewModel::onNextClick,
                onBack = viewModel::previousStep
            )
        }

    ) { padding ->



        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {


            // Stepper
            InvoiceStepper(state.step)

            // Scrollable Content
            Column(
                modifier = Modifier
                    .weight(1f)

            )

            {

                when (state.step) {

                    InvoiceStep.CUSTOMER -> {
                        CustomerStep(
                            state = state.customer,
                            stateList = state.stateList,

                            onNameChange = { name ->
                                viewModel.updateCustomer { it.copy(name = name) }
                            },

                            onPhoneChange = { phone ->
                                viewModel.updateCustomer { it.copy(phone = phone) }
                            },
                            onAddressChange = { address ->
                                viewModel.updateCustomer { it.copy(address = address) }
                            },

                            onStateSelected = { selectedState ->
                                viewModel.updateCustomer {
                                    it.copy(state = selectedState)
                                }
                            },

                            onGstinChange = viewModel::onCustomerGstinChange,

                            onSuggestionSelected = viewModel::onCustomerSuggestionSelected,

                            onSameAsBuyerChange = { checked ->
                                viewModel.setSameAsBuyer(checked)
                            },

                            onConsigneeNameChange = { name ->
                                viewModel.updateCustomer {
                                    it.copy(
                                        consigneeState = it.consigneeState.copy(
                                            Consgineename = name
                                        )
                                    )
                                }
                            },

                            onConsigneePhoneChange = { phone ->
                                viewModel.updateCustomer {
                                    it.copy(
                                        consigneeState = it.consigneeState.copy(
                                            Consgineephone = phone
                                        )
                                    )
                                }
                            },

                            onConsigneeAddressChange = { address ->
                                viewModel.updateCustomer {
                                    it.copy(
                                        consigneeState = it.consigneeState.copy(
                                            Consigneeaddress = address
                                        )
                                    )
                                }
                            },
                            onConsigneeGstinChange = { gstin ->
                                viewModel.updateCustomer {
                                    it.copy(
                                        consigneeState = it.consigneeState.copy(
                                            ConsigneeGstin = gstin
                                        )
                                    )
                                }
                            },
                            onConsigneeStateSelected = { selected ->
                                viewModel.updateCustomer {
                                    it.copy(
                                        consigneeState = it.consigneeState.copy(
                                            Consigneestate = selected
                                        )
                                    )
                                }
                            }
                        )
                    }

                    InvoiceStep.ORDER_DETAILS->{

                        OrderFormContent(
                            state = state.order,
                            onEvent = viewModel::onEvent
                        )
                    }

                    InvoiceStep.ITEMS -> {
                        ItemStep(
                            items = state.items,
                            subtotal = state.subtotal,
                            tax = state.tax,
                            total = state.total,
                            selectedTax = state.selectedTax,
                            isRoundOffEnabled = state.isRoundOffEnabled,
                            onTaxSelected = viewModel::onTaxSelected,
                            onRoundOffToggle = viewModel::onRoundOffToggle,
                            onAddItem = viewModel::addItem,
                            onRemoveItem = viewModel::removeItem
                        )
                    }

                    //InvoiceStep.PREVIEW -> {
                        //PreviewStep(state)
//                        InvoicePreviewScreen(
//                            state= state,
//                            onLoadInvoiceFromDB = {viewModel.loadLatestInvoice()},
//                            onGenerateHtml = {viewModel.generateHtml(context)}
//                        )
                  //  }
                   /* InvoiceStep.GENERATE_PDF -> {
                        InvoicePreviewScreen(
                            state= state,
                            onLoadInvoiceFromDB = {viewModel.loadLatestInvoice()},
                            onGenerateHtml = {viewModel.generateHtml(context)}
                        )
                    }*/
                }
            }
        }
    }

    if (uistate.value.isLoading) {
        CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary
        )
    }
    else
    {

    }


    LaunchedEffect(Unit) {
        viewModel.event.collect { event ->

            when (event) {


                is UiEvent.NavigateToPreview -> {


                    Toast.makeText(
                        context,
                        "Invoice saved! ID: ${event.invoiceId}",
                        Toast.LENGTH_SHORT
                    ).show()

                    onNavigate(event.invoiceId,"bill")
                }


                is UiEvent.ShowSuccess -> {
//                    Toast.makeText(
//                        context,
//                        "Invoice saved! ID: ${event.id}",
//                        Toast.LENGTH_SHORT
//                    ).show()

                    Toast.makeText(
                        context,
                        "Invoice saved! ID:",
                        Toast.LENGTH_SHORT
                    ).show()


                }

                is UiEvent.ShowError -> {
                    Toast.makeText(
                        context,
                        event.message,
                        Toast.LENGTH_SHORT
                    ).show()
                }

                else -> {

                }
            }
        }
    }
}