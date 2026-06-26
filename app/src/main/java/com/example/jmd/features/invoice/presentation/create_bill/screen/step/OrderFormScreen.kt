package com.example.jmd.features.invoice.presentation.create_bill.screen.step

import androidx.compose.runtime.Composable
import com.example.jmd.features.invoice.presentation.create_bill.event.InvoiceFormEvent
import com.example.jmd.features.invoice.presentation.create_bill.state.OrderFormState

@Composable
fun OrderFormScreen(

    state: OrderFormState,
    event: InvoiceFormEvent,
) {


    OrderFormContent(
        state = state,
        onEvent = {

        }
    )
}