package com.example.jmd.features.invoice.presentation.create_bill.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jmd.R
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep

@Composable
fun BottomBar(
    step: InvoiceStep,
    onNext: () -> Unit,
    onBack: () -> Unit,
    isSubmitting: Boolean = false,
    isEditMode: Boolean = false
) {

    val isLastStep = step == InvoiceStep.ITEMS

    Surface(color = MaterialTheme.colorScheme.surface) {

        androidx.compose.foundation.layout.Column {

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                if (step != InvoiceStep.CUSTOMER) {

                    OutlinedButton(
                        onClick = onBack,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.action_back),
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }

                Button(
                    onClick = onNext,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(if (step == InvoiceStep.CUSTOMER) 1f else 1.4f)
                        .height(50.dp)
                ) {

                    if (isSubmitting) {

                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )

                    } else {

                        Text(
                            text = when {
                                !isLastStep -> stringResource(R.string.invoice_next)
                                isEditMode -> stringResource(R.string.invoice_update)
                                else -> stringResource(R.string.invoice_generate)
                            },
                            fontWeight = FontWeight.SemiBold
                        )

                        Icon(
                            imageVector = if (isLastStep) {
                                Icons.Default.Check
                            } else {
                                Icons.AutoMirrored.Filled.ArrowForward
                            },
                            contentDescription = null,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
