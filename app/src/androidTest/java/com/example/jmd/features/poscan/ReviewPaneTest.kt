package com.example.jmd.features.poscan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.core.localization.UiText
import com.example.core.states.StateRepository
import com.example.jmd.R
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.PoDocument
import com.example.jmd.features.poscan.domain.PoField
import com.example.jmd.features.poscan.domain.PoItem
import com.example.jmd.features.poscan.domain.PoParty
import com.example.jmd.features.poscan.presentation.PoReviewMapper
import com.example.jmd.features.poscan.presentation.ReviewPane
import com.example.jmd.ui.theme.JmdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewPaneTest {

    @get:Rule
    val compose = createComposeRule()

    private fun read(value: String, confidence: Float = 0.95f) = Extracted(value, confidence, 1, null, value)

    @Test
    fun doubtfulValuesAreMarkedAndCanBeCorrected() {

        val states = StateRepository().getStates()
        var review by mutableStateOf(
            PoReviewMapper.toReview(
                PoDocument(
                    fields = mapOf(PoField.PO_NUMBER to read("4500118", confidence = 0.45f)),
                    buyer = PoParty(name = read("Acme Fabricators")),
                    items = listOf(PoItem(description = read("Flat bar"), quantity = read("20"), rate = read("50"))),
                    warnings = listOf(UiText(R.string.review_warn_no_items))
                ),
                states
            )
        )
        var confirmed = false

        compose.setContent {
            JmdTheme {
                ReviewPane(
                    review = review,
                    states = states,
                    onChange = { change -> review = review.edited(change) },
                    onBuyerLinkChange = { link, isLinked -> review = review.setBuyerLink(link, isLinked) },
                    onItemChange = { _, _ -> },
                    onAddItem = {},
                    onRemoveItem = {},
                    onUseCustomer = {},
                    onConfirm = { confirmed = true }
                )
            }
        }

        compose.onNodeWithText("No items could be read. Please add them manually.").assertIsDisplayed()
        compose.onNodeWithText("Please check (45% sure)").assertIsDisplayed()

        compose.onNodeWithText("4500118").performTextReplacement("PO 4500119")
        compose.onNodeWithText("Please check (45% sure)").assertDoesNotExist()
        assertEquals("4500119", review.poNumber.value)

        compose.onNodeWithText("Flat bar").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Fill invoice form").performClick()
        assertTrue(confirmed)
    }
}
