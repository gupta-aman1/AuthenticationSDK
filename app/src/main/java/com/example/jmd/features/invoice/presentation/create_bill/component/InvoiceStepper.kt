package com.example.jmd.features.invoice.presentation.create_bill.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.jmd.R
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep

private val STEPS = listOf(
    InvoiceStep.CUSTOMER to R.string.invoice_step_customer,
    InvoiceStep.ORDER_DETAILS to R.string.invoice_step_order,
    InvoiceStep.ITEMS to R.string.invoice_step_items
)

@Composable
fun InvoiceStepper(current: InvoiceStep) {

    val currentIndex = STEPS.indexOfFirst { it.first == current }.coerceAtLeast(0)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {

            Text(
                text = stringResource(R.string.invoice_step_progress, currentIndex + 1, STEPS.size),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.Top) {

                STEPS.forEachIndexed { index, (_, title) ->

                    StepNode(
                        index = index,
                        title = stringResource(title),
                        currentIndex = currentIndex,
                        modifier = Modifier.weight(1f)
                    )

                    if (index != STEPS.lastIndex) {
                        StepConnector(isDone = index < currentIndex)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepNode(
    index: Int,
    title: String,
    currentIndex: Int,
    modifier: Modifier = Modifier
) {

    val isDone = index < currentIndex
    val isActive = index == currentIndex

    val circleColor by animateColorAsState(
        targetValue = when {
            isDone -> MaterialTheme.colorScheme.tertiary
            isActive -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        label = "stepCircle"
    )

    val labelColor = when {
        isActive -> MaterialTheme.colorScheme.primary
        isDone -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(circleColor),
            contentAlignment = Alignment.Center
        ) {

            if (isDone) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
            color = labelColor,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StepConnector(isDone: Boolean) {

    val color by animateColorAsState(
        targetValue = if (isDone) {
            MaterialTheme.colorScheme.tertiary
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        label = "connector"
    )

    // circle ke center (14.dp) ke level pe line
    Box(
        modifier = Modifier
            .padding(top = 13.dp)
            .height(2.dp)
            .width(24.dp)
            .clip(RoundedCornerShape(1.dp))
            .background(color)
    )
}
