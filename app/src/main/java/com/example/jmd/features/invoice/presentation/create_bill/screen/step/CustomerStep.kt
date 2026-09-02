package com.example.jmd.features.invoice.presentation.create_bill.screen.step

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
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
    onSuggestionSelected: (CustomerSuggestion) -> Unit,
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
            value = state.gstin,
            onValueChange = {
                onGstinChange(it.uppercase())
            },
            label = { Text("Customer GSTIN") },
            isError = state.gstinError != null,
            supportingText = {
                state.gstinError?.let { Text(it) }
                    ?: Text("GSTIN type karein, purane customers list me aayenge")
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                keyboardType = KeyboardType.Text
            ),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        if (state.gstinSuggestions.isNotEmpty()) {

            Spacer(Modifier.height(4.dp))

            CustomerSuggestionList(
                suggestions = state.gstinSuggestions,
                onSuggestionSelected = onSuggestionSelected
            )
        }

        Spacer(Modifier.height(12.dp))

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

@Composable
private fun CustomerSuggestionList(
    suggestions: List<CustomerSuggestion>,
    onSuggestionSelected: (CustomerSuggestion) -> Unit
) {

    Card(modifier = Modifier.fillMaxWidth()) {

        Text(
            text = "${suggestions.size} customer mile — select karein",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )

        HorizontalDivider()

        // list lambi ho sakti hai, isliye height cap + apna scroll,
        // taaki neeche ke form fields dur na chale jayein
        Column(
            modifier = Modifier
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState())
        ) {

            suggestions.forEachIndexed { index, suggestion ->

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSuggestionSelected(suggestion) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {

                    Text(
                        text = suggestion.name,
                        style = MaterialTheme.typography.bodyLarge
                    )

                    Text(
                        text = suggestion.gstin,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // ek hi GSTIN par kai records ho sakte hain, isliye
                    // address/state/phone dikhana zaroori hai — inhi se
                    // user farq pehchan kar sahi wala select karega
                    Text(
                        text = listOf(
                            suggestion.address,
                            suggestion.stateName,
                            suggestion.phone
                        ).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (index != suggestions.lastIndex) HorizontalDivider()
            }
        }
    }
}