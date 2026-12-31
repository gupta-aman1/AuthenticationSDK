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

/** The consignee's "Set as Buyer" boxes, which copy the buyer's details to the consignee. */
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

    private fun ReviewParty.values() = listOf(gstin.value, address.value, state)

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

            assertThat(linked.buyer).isEqualTo(review.buyer)
            assertThat(linked.consignee.values()).containsExactly(
                if (BuyerLink.GSTIN in ticked) "09BUYER" else "10CONSIGNEE",
                if (BuyerLink.ADDRESS in ticked) "KANPUR" else "PATNA",
                if (BuyerLink.STATE in ticked) up else bihar
            ).inOrder()

            // Later buyer changes reach only the ticked fields.
            val changed = linked.editBuyer { party("27NEW", "MUMBAI", states.first { it.stateCode == "27" }) }
            assertThat(changed.consignee.gstin.value == "27NEW").isEqualTo(BuyerLink.GSTIN in ticked)
            assertThat(changed.consignee.address.value == "MUMBAI").isEqualTo(BuyerLink.ADDRESS in ticked)
            assertThat(changed.consignee.state?.stateCode == "27").isEqualTo(BuyerLink.STATE in ticked)

            val unticked = ticked.fold(changed) { current, link -> current.setBuyerLink(link, false) }
            assertThat(unticked.consignee.values()).isEqualTo(review.consignee.values())
            assertThat(unticked.editBuyer { review.buyer }.consignee.values()).isEqualTo(review.consignee.values())
        }
    }

    @Test
    fun `editing a copied consignee field keeps the user's text and unticks only its box`() {
        val linked = review.setBuyerLink(BuyerLink.ADDRESS, true).setBuyerLink(BuyerLink.GSTIN, true)
            .editConsignee { it.copy(address = it.address.edit("KANPUR CITY")) }

        assertThat(linked.buyerLinks.keys).containsExactly(BuyerLink.GSTIN)

        val changed = linked.editBuyer { it.copy(address = it.address.edit("AGRA"), gstin = it.gstin.edit("09X")) }
        assertThat(changed.consignee.address.value).isEqualTo("KANPUR CITY")
        assertThat(changed.consignee.gstin.value).isEqualTo("09X")
    }

    @Test
    fun `other consignee edits leave the boxes ticked`() {
        val linked = review.setBuyerLink(BuyerLink.STATE, true).editConsignee { it.copy(name = it.name.edit("SSE")) }
        assertThat(linked.buyerLinks.keys).containsExactly(BuyerLink.STATE)
        assertThat(linked.consignee.state).isEqualTo(up)
    }

    @Test
    fun `an empty buyer erases nothing and is copied once it is filled`() {
        val empty = BuyerLink.entries.fold(review.copy(buyer = ReviewParty())) { current, link ->
            current.setBuyerLink(link, true)
        }
        assertThat(empty.consignee.values()).isEqualTo(review.consignee.values())

        val typed = empty.editConsignee { it.copy(gstin = it.gstin.edit("10TYPED")) }
        assertThat(typed.setBuyerLink(BuyerLink.GSTIN, false).consignee.gstin.value).isEqualTo("10TYPED")

        val filled = empty.editBuyer { review.buyer }
        assertThat(filled.consignee.values()).containsExactly("09BUYER", "KANPUR", up).inOrder()
    }

    @Test
    fun `the copied values reach the invoice form with the real dropdown state`() {
        val linked = BuyerLink.entries.fold(review) { current, link -> current.setBuyerLink(link, true) }
        val customer = PoReviewMapper.toPrefill(linked).customer

        assertThat(customer.consigneeState.ConsigneeGstin).isEqualTo("09BUYER")
        assertThat(customer.consigneeState.Consigneeaddress).isEqualTo("KANPUR")
        assertThat(customer.consigneeState.Consigneestate).isSameInstanceAs(up)
        assertThat(customer.state).isSameInstanceAs(up)
    }
}
