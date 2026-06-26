package com.example.jmd.features.invoice.presentation.create_bill.component


import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.core.model.StateModel


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StateDropdown(
    stateList: List<StateModel>,
    selectedState: StateModel?,
    onStateSelected: (StateModel) -> Unit
) {

    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {

        OutlinedTextField(
            value = selectedState?.stateName ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text("State") },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded)
            },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {

            stateList.forEach { stateModel ->

                DropdownMenuItem(
                    text = { Text(stateModel.stateName) },
                    onClick = {

                        expanded = false
                        onStateSelected(stateModel)
                    }
                )
            }
        }
    }
}