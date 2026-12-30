package com.example.jmd.features.invoice.presentation.create_bill.screen

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.example.core.states.UiEvent
import com.example.jmd.R
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep
import com.example.jmd.features.invoice.presentation.create_bill.component.AdditionalChargesSection
import com.example.jmd.features.invoice.presentation.create_bill.component.BottomBar
import com.example.jmd.features.invoice.presentation.create_bill.component.InvoiceStepper
import com.example.jmd.features.invoice.presentation.create_bill.component.MissingFieldsDialog
import com.example.jmd.features.invoice.presentation.create_bill.component.withProblems
import com.example.jmd.features.invoice.presentation.create_bill.screen.step.CustomerStep
import com.example.jmd.features.invoice.presentation.create_bill.screen.step.ItemStep
import com.example.jmd.features.invoice.presentation.create_bill.screen.step.OrderFormContent
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import com.example.jmd.features.language.LanguageIconButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceScreen(
    viewModel: InvoiceViewModel,
    onNavigate: (String, String) -> Unit
) {

    val state = viewModel.formState
    val uistate = viewModel.uistate
    val context = LocalContext.current
    // Events are collected for as long as the screen is open, in whichever language is selected by then.
    val resources by rememberUpdatedState(LocalResources.current)
    val isEditMode = viewModel.isEditMode
    val problems = viewModel.highlightedProblems
    val problemToShow = viewModel.problemToShow

    if (viewModel.missingFields.isNotEmpty()) {
        MissingFieldsDialog(
            problems = viewModel.missingFields,
            isEditMode = isEditMode,
            onFill = viewModel::fillMissingFields,
            onGenerateAnyway = viewModel::generateAnyway,
            onDismiss = viewModel::dismissMissingFields
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,

        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = stringResource(if (isEditMode) R.string.invoice_edit else R.string.invoice_create),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = { LanguageIconButton() },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },

        bottomBar = {
            BottomBar(
                step = state.step,
                onNext = viewModel::onNextClick,
                onBack = viewModel::previousStep,
                isSubmitting = uistate.value.isLoading,
                isEditMode = isEditMode
            )
        }

    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {

            InvoiceStepper(state.step)

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (state.step) {

                InvoiceStep.CUSTOMER -> {
                    CustomerStep(
                        state = state.customer.withProblems(problems),
                        stateList = state.stateList,
                        fieldToShow = problemToShow?.field,
                        onFieldShown = viewModel::onProblemShown,

                        onNameChange = viewModel::onCustomerNameChange,
                        onPhoneChange = viewModel::onCustomerPhoneChange,
                        onAddressChange = viewModel::onCustomerAddressChange,
                        onStateSelected = viewModel::onCustomerStateSelected,
                        onGstinChange = viewModel::onCustomerGstinChange,
                        onSuggestionSelected = viewModel::onCustomerSuggestionSelected,

                        onSameAsBuyerChange = viewModel::setSameAsBuyer,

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

                InvoiceStep.ORDER_DETAILS -> {
                    OrderFormContent(
                        state = state.order.withProblems(problems),
                        onEvent = viewModel::onEvent,
                        fieldToShow = problemToShow?.field,
                        onFieldShown = viewModel::onProblemShown
                    )
                }

                InvoiceStep.ITEMS -> {
                    ItemStep(
                        items = state.items,
                        charges = state.charges,
                        subtotal = state.subtotal,
                        taxableValue = state.taxableValue,
                        tax = state.tax,
                        total = state.total,
                        selectedTax = state.selectedTax,
                        isRoundOffEnabled = state.isRoundOffEnabled,
                        onTaxSelected = viewModel::onTaxSelected,
                        onRoundOffToggle = viewModel::onRoundOffToggle,
                        onAddItem = viewModel::addItem,
                        onUpdateItem = viewModel::updateItem,
                        onRemoveItem = viewModel::removeItemAt,
                        problems = problems,
                        problemToShow = problemToShow,
                        onProblemShown = viewModel::onProblemShown,
                        chargesSection = { badge ->
                            AdditionalChargesSection(
                                charges = state.charges,
                                form = state.chargeForm,
                                badge = badge,
                                onTypeSelected = viewModel::onChargeTypeSelected,
                                onAmountChange = viewModel::onChargeAmountChange,
                                onSave = viewModel::saveCharge,
                                onCancelEdit = viewModel::cancelChargeEdit,
                                onEdit = viewModel::editCharge,
                                onRemove = viewModel::removeChargeAt
                            )
                        }
                    )
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.event.collect { event ->

            when (event) {

                is UiEvent.NavigateToPreview -> {

                    Toast.makeText(
                        context,
                        // VM se seedha padha ja raha hai — ye LaunchedEffect(Unit)
                        // sirf ek baar chalta hai, isliye capture ki hui value
                        // edit-load hone se pehle ki purani ho sakti hai.
                        if (viewModel.isEditMode) {
                            resources.getString(R.string.invoice_updated)
                        } else {
                            resources.getString(R.string.invoice_saved_with_id, event.invoiceId)
                        },
                        Toast.LENGTH_SHORT
                    ).show()

                    onNavigate(event.invoiceId, "bill")
                }

                is UiEvent.ShowSuccess -> {
                    Toast.makeText(
                        context,
                        event.message.resolve(resources),
                        Toast.LENGTH_SHORT
                    ).show()
                }

                is UiEvent.ShowError -> {
                    Toast.makeText(
                        context,
                        event.message.resolve(resources),
                        Toast.LENGTH_SHORT
                    ).show()
                }

                else -> {}
            }
        }
    }
}
