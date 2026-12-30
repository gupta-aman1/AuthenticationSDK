package com.example.jmd.features.poscan

import com.example.core.model.StateModel
import com.example.core.states.StateRepository
import com.example.jmd.features.poscan.presentation.BuyerLink
import com.example.jmd.features.poscan.presentation.PoReview
import com.example.jmd.features.poscan.presentation.PoReviewMapper
import com.example.jmd.features.poscan.presentation.ReviewField
import com.example.jmd.features.poscan.presentation.ReviewParty
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** The "Set as Buyer" boxes on the review screen. */
class BuyerLinkTest {

    private val states = StateRepository().getStates()
    private val up = states.first { it.stateCode == "09" }
    private val bihar = states.first { it.stateName == "Bihar" }

    private fun party(gstin: String, address: String, state: StateModel?) =
        ReviewParty(gstin = ReviewField(gstin), address = ReviewField(address), state = state)

    private val review = PoReview(
        buyer = party("09BUYER", "KANPUR", up),
        consignee = party("10CONSIGNEE", "PATNA", bihar)
    )

    private fun PoReview.values() = listOf(buyer.gstin.value, buyer.address.value, buyer.state)

    private fun PoReview.editConsignee(change: (ReviewParty) -> ReviewParty) =
        edited { it.copy(consignee = change(it.consignee)) }

    private fun PoReview.editBuyer(change: (ReviewParty) -> ReviewParty) =
        edited { it.copy(buyer = change(it.buyer)) }

    @Test
    fun `every combination copies only the ticked fields`() {
        assertThat(review.buyerLinks).isEmpty()

        for (mask in 0..7) {
            val ticked = BuyerLink.entries.filter { mask shr it.ordinal and 1 == 1 }
            val linked = ticked.fold(review) { current, link -> current.setBuyerLink(link, true) }

            assertThat(linked.values()).containsExactly(
                if (BuyerLink.GSTIN in ticked) "10CONSIGNEE" else "09BUYER",
                if (BuyerLink.ADDRESS in ticked) "PATNA" else "KANPUR",
                if (BuyerLink.STATE in ticked) bihar else up
            ).inOrder()

            // Later consignee changes reach only the ticked fields.
            val changed = linked.editConsignee { party("27NEW", "MUMBAI", states.first { it.stateCode == "27" }) }
            assertThat(changed.buyer.gstin.value == "27NEW").isEqualTo(BuyerLink.GSTIN in ticked)
            assertThat(changed.buyer.address.value == "MUMBAI").isEqualTo(BuyerLink.ADDRESS in ticked)
            assertThat(changed.buyer.state?.stateCode == "27").isEqualTo(BuyerLink.STATE in ticked)

            val unticked = ticked.fold(changed) { current, link -> current.setBuyerLink(link, false) }
            assertThat(unticked.values()).isEqualTo(review.values())
            assertThat(unticked.editConsignee { review.consignee }.values()).isEqualTo(review.values())
        }
    }

    @Test
    fun `editing a copied buyer field keeps the user's text and unticks only its box`() {
        val linked = review.setBuyerLink(BuyerLink.ADDRESS, true).setBuyerLink(BuyerLink.GSTIN, true)
            .editBuyer { it.copy(address = it.address.edit("PATNA CITY")) }

        assertThat(linked.buyerLinks.keys).containsExactly(BuyerLink.GSTIN)

        val changed = linked.editConsignee { it.copy(address = it.address.edit("GAYA"), gstin = it.gstin.edit("10X")) }
        assertThat(changed.buyer.address.value).isEqualTo("PATNA CITY")
        assertThat(changed.buyer.gstin.value).isEqualTo("10X")
    }

    @Test
    fun `other buyer edits leave the boxes ticked`() {
        val linked = review.setBuyerLink(BuyerLink.STATE, true).editBuyer { it.copy(name = it.name.edit("AMM")) }
        assertThat(linked.buyerLinks.keys).containsExactly(BuyerLink.STATE)
        assertThat(linked.buyer.state).isEqualTo(bihar)
    }

    @Test
    fun `an empty consignee erases nothing and is copied once it is filled`() {
        val empty = BuyerLink.entries.fold(review.copy(consignee = ReviewParty())) { current, link ->
            current.setBuyerLink(link, true)
        }
        assertThat(empty.values()).isEqualTo(review.values())

        val typed = empty.editBuyer { it.copy(gstin = it.gstin.edit("09TYPED")) }
        assertThat(typed.setBuyerLink(BuyerLink.GSTIN, false).buyer.gstin.value).isEqualTo("09TYPED")

        val filled = empty.editConsignee { review.consignee }
        assertThat(filled.values()).containsExactly("10CONSIGNEE", "PATNA", bihar).inOrder()
    }

    @Test
    fun `the copied values reach the invoice form with the real dropdown state`() {
        val linked = BuyerLink.entries.fold(review) { current, link -> current.setBuyerLink(link, true) }
        val customer = PoReviewMapper.toPrefill(linked).customer

        assertThat(customer.gstin).isEqualTo("10CONSIGNEE")
        assertThat(customer.address).isEqualTo("PATNA")
        assertThat(customer.state).isSameInstanceAs(bihar)
        assertThat(customer.consigneeState.Consigneestate).isSameInstanceAs(bihar)
    }
}
