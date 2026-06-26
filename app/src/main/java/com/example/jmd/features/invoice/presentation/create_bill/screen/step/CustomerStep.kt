package com.example.jmd.features.invoice.presentation.create_bill.screen.step

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.StateModel
import com.example.jmd.features.invoice.presentation.create_bill.component.StateDropdown
import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerStep(
    state: CustomerFormState,
    stateList: List<StateModel>,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onStateSelected: (StateModel) -> Unit,
    onGstinChange: (String) -> Unit,
    onSameAsBuyerChange: (Boolean) -> Unit,
    onConsigneeNameChange: (String) -> Unit,
    onConsigneePhoneChange: (String) -> Unit,
    onConsigneeGstinChange: (String) -> Unit,
    onConsigneeAddressChange: (String) -> Unit,
    onConsigneeStateSelected: (StateModel) -> Unit,
) {


    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {

        Text(
            text = "Customer Details",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = state.name,
            onValueChange = onNameChange,
            label = { Text("Customer Name") },
            isError = state.nameError != null,
            supportingText = {
                state.nameError?.let { Text(it) }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = state.phone,
            onValueChange = onPhoneChange,
            label = { Text("Phone Number") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            isError = state.phoneError != null,
            supportingText = {
                state.phoneError?.let { Text(it) }
            },
            modifier = Modifier.fillMaxWidth()
        )



        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = state.address,
            onValueChange = onAddressChange,
            label = { Text("Address") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            isError = state.addressError != null,
            supportingText = {
                state.addressError?.let { Text(it) }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.gstin,
            onValueChange = {
                onGstinChange(it.uppercase())
            },
            label = { Text("Customer GSTIN") },
            isError = state.gstinError != null,
            supportingText = {
                state.gstinError?.let { Text(it) }
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                keyboardType = KeyboardType.Text
            ),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )



        Spacer(Modifier.height(12.dp))

        StateDropdown(stateList =stateList,
            selectedState = state.state,
            onStateSelected = onStateSelected)

        Spacer(Modifier.height(20.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {

            Checkbox(
                checked = state.isSameAsBuyer,
                onCheckedChange = onSameAsBuyerChange
            )

            Text("Same as Buyer")
        }

        if (state.isSameAsBuyer) {

            Spacer(Modifier.height(24.dp))

            Text("Consignee Details")

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.consigneeState.Consgineename,
                onValueChange = onConsigneeNameChange,
                label = { Text("Consignee Name") },
                isError = state.consigneeState.nameError != null,
                supportingText = {
                    state.consigneeState.nameError?.let { Text(it) }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.consigneeState.Consgineephone,
                onValueChange = onConsigneePhoneChange,
                label = { Text("Consignee Phone") },
                        isError = state.consigneeState.phoneError != null,
                supportingText = {
                    state.consigneeState.phoneError?.let { Text(it) }
                },
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.consigneeState.Consigneeaddress,
                onValueChange = onConsigneeAddressChange,
                label = { Text("Consignee Address") },
                isError = state.consigneeState.addressError != null,
                supportingText = {
                    state.consigneeState.addressError?.let { Text(it) }
                },
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.consigneeState.ConsigneeGstin,
                onValueChange = {
                    onConsigneeGstinChange(it.uppercase())
                },
                label = { Text("Consignee GSTIN") },
                isError = state.consigneeState.gstinError != null,
                supportingText = {
                    state.consigneeState.gstinError?.let { Text(it) }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Text
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            StateDropdown(
                stateList = stateList,
                selectedState = state.consigneeState.Consigneestate,
                onStateSelected = onConsigneeStateSelected
            )




        }

    }
    if (state.stateError != null) {
        Text(
            text = state.stateError,
            color = MaterialTheme.colorScheme.error
        )
    }

    if (state.consigneeState.stateError != null) {
        Text(
            text = state.consigneeState.stateError,
            color = MaterialTheme.colorScheme.error
        )
    }
}