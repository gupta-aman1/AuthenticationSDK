package com.example.jmd.features.invoice.presentation.create_bill.screen.step

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.StateModel
import com.example.jmd.features.invoice.domain.InvoiceField
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.invoice.presentation.create_bill.component.FormField
import com.example.jmd.features.invoice.presentation.create_bill.component.SectionCard
import com.example.jmd.features.invoice.presentation.create_bill.component.StateDropdown
import com.example.jmd.features.invoice.presentation.create_bill.component.showWhen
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
    fieldToShow: InvoiceField? = null,
    onFieldShown: () -> Unit = {}
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        // ── 1. Buyer ────────────────────────────────────────────
        SectionCard(
            title = "Buyer Details",
            subtitle = "Bill kiske naam par banega",
            badge = "1"
        ) {

            FormField(
                label = "Customer GSTIN",
                value = state.gstin,
                onValueChange = { onGstinChange(it.uppercase()) },
                placeholder = "09AAACJ1234A1Z5",
                helper = "GSTIN type karein — purane customers apne aap dikhenge",
                error = state.gstinError,
                leadingIcon = Icons.Default.Badge,
                trailingContent = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Text
                )
            )

            AnimatedVisibility(visible = state.gstinSuggestions.isNotEmpty()) {
                CustomerSuggestionList(
                    suggestions = state.gstinSuggestions,
                    onSuggestionSelected = onSuggestionSelected
                )
            }

            FormField(
                label = "Customer Name",
                value = state.name,
                onValueChange = onNameChange,
                placeholder = "Ram Traders",
                error = state.nameError,
                leadingIcon = Icons.Default.Person,
                modifier = Modifier.showWhen(fieldToShow == InvoiceField.BUYER_NAME, onFieldShown)
            )

            FormField(
                label = "Phone Number",
                value = state.phone,
                onValueChange = onPhoneChange,
                placeholder = "9876543210",
                error = state.phoneError,
                leadingIcon = Icons.Default.Phone,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )

            FormField(
                label = "Address",
                value = state.address,
                onValueChange = onAddressChange,
                placeholder = "Plot 12, Industrial Area",
                error = state.addressError,
                leadingIcon = Icons.Default.Home,
                singleLine = false,
                minLines = 2,
                modifier = Modifier.showWhen(fieldToShow == InvoiceField.BUYER_ADDRESS, onFieldShown)
            )

            StateDropdown(
                stateList = stateList,
                selectedState = state.state,
                onStateSelected = onStateSelected,
                error = state.stateError,
                modifier = Modifier.showWhen(fieldToShow == InvoiceField.BUYER_STATE, onFieldShown)
            )
        }

        // ── 2. Consignee ────────────────────────────────────────
        SectionCard(
            title = "Consignee Details",
            subtitle = "Maal kahan bhejna hai (Ship to)",
            badge = "2",
            expanded = !state.isSameAsBuyer,
            content = {

                FormField(
                    label = "Consignee GSTIN",
                    value = state.consigneeState.ConsigneeGstin,
                    onValueChange = { onConsigneeGstinChange(it.uppercase()) },
                    placeholder = "09AAACJ1234A1Z5",
                    error = state.consigneeState.gstinError,
                    leadingIcon = Icons.Default.Badge,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Text
                    )
                )

                FormField(
                    label = "Consignee Name",
                    value = state.consigneeState.Consgineename,
                    onValueChange = onConsigneeNameChange,
                    error = state.consigneeState.nameError,
                    leadingIcon = Icons.Default.Person,
                    modifier = Modifier.showWhen(fieldToShow == InvoiceField.CONSIGNEE_NAME, onFieldShown)
                )

                FormField(
                    label = "Consignee Phone",
                    value = state.consigneeState.Consgineephone,
                    onValueChange = onConsigneePhoneChange,
                    error = state.consigneeState.phoneError,
                    leadingIcon = Icons.Default.Phone,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )

                FormField(
                    label = "Consignee Address",
                    value = state.consigneeState.Consigneeaddress,
                    onValueChange = onConsigneeAddressChange,
                    error = state.consigneeState.addressError,
                    leadingIcon = Icons.Default.Home,
                    singleLine = false,
                    minLines = 2,
                    modifier = Modifier.showWhen(fieldToShow == InvoiceField.CONSIGNEE_ADDRESS, onFieldShown)
                )

                StateDropdown(
                    stateList = stateList,
                    selectedState = state.consigneeState.Consigneestate,
                    onStateSelected = onConsigneeStateSelected,
                    error = state.consigneeState.stateError,
                    modifier = Modifier.showWhen(fieldToShow == InvoiceField.CONSIGNEE_STATE, onFieldShown)
                )
            }
        )

        SameAsBuyerToggle(
            checked = state.isSameAsBuyer,
            onCheckedChange = onSameAsBuyerChange
        )

        Spacer(Modifier.height(4.dp))
    }
}

/**
 * On hone par consignee fields chhup jaate hain aur buyer ki value
 * copy ho jaati hai — user ko dobara wahi cheez bharni na pade.
 */
@Composable
private fun SameAsBuyerToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (checked) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Icon(
                imageVector = Icons.Default.LocalShipping,
                contentDescription = null,
                tint = if (checked) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )

            Spacer(Modifier.size(12.dp))

            Column(modifier = Modifier.weight(1f)) {

                Text(
                    text = "Consignee same as buyer",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (checked) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )

                Text(
                    text = if (checked) {
                        "Buyer ki details copy ho gayi hain"
                    } else {
                        "Alag address ke liye upar bharein"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (checked) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Composable
private fun CustomerSuggestionList(
    suggestions: List<CustomerSuggestion>,
    onSuggestionSelected: (CustomerSuggestion) -> Unit
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {

        Text(
            text = "${suggestions.size} saved customer mile — tap karke select karein",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )

        // list lambi ho sakti hai, isliye height cap + apna scroll,
        // taaki neeche ke form fields dur na chale jayein
        Column(
            modifier = Modifier
                .heightIn(max = 240.dp)
                .verticalScroll(rememberScrollState())
                .background(MaterialTheme.colorScheme.surface)
        ) {

            suggestions.forEachIndexed { index, suggestion ->

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSuggestionSelected(suggestion) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {

                    Text(
                        text = suggestion.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = suggestion.gstin,
                        style = MaterialTheme.typography.labelSmall,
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

                if (index != suggestions.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}
