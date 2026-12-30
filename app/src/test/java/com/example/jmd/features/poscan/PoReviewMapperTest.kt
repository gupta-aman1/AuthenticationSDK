package com.example.jmd.features.poscan

import com.example.core.localization.UiText
import com.example.core.states.StateRepository
import com.example.jmd.MainDispatcherRule
import com.example.jmd.R
import com.example.jmd.doubles.FakeInvoiceRepository
import com.example.jmd.features.invoice.domain.InvoiceValidator
import com.example.jmd.features.invoice.presentation.viewmodel.InvoiceViewModel
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.PoDocument
import com.example.jmd.features.poscan.domain.PoField
import com.example.jmd.features.poscan.domain.PoItem
import com.example.jmd.features.poscan.domain.PoParty
import com.example.jmd.features.poscan.presentation.PoReview
import com.example.jmd.features.poscan.presentation.PoReviewMapper
import com.example.jmd.utils.DateFormatter
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class PoReviewMapperTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val states = StateRepository().getStates()
    private val uttarPradesh = states.first { it.stateCode == "09" }

    private fun railwayReview(): PoReview =
        PoReviewMapper.toReview(OcrFixtures.extractor.extract(listOf(OcrFixtures.railwayPage())), states)

    /** What the invoice form would ask for after "Fill invoice form". */
    private fun missingFrom(review: PoReview): List<UiText> {
        val viewModel = InvoiceViewModel(StateRepository(), FakeInvoiceRepository())
        viewModel.prefillFromPo(PoReviewMapper.toPrefill(review))
        return InvoiceValidator.validate(viewModel.formState).map { it.label }
    }

    @Test
    fun `the railway PO fills the invoice form and the existing totals match the PO`() {
        val review = railwayReview().let { it.copy(buyer = it.buyer.copy(state = uttarPradesh)) }
        val viewModel = InvoiceViewModel(StateRepository(), FakeInvoiceRepository())

        viewModel.prefillFromPo(PoReviewMapper.toPrefill(review))
        val form = viewModel.formState

        assertThat(form.customer.name).isEqualTo("AMM")
        assertThat(form.customer.address).isEqualTo("NORTH CENTRAL RAILWAY, KANPUR")
        assertThat(form.customer.phone).isEqualTo("05120000002")
        assertThat(form.customer.state).isEqualTo(uttarPradesh)
        assertThat(form.customer.consigneeState.Consgineename).isEqualTo("OS/MEMU/CNB")
        assertThat(form.order.poNumber).isEqualTo("53255358100368")
        assertThat(form.order.poDate).isEqualTo("19/6/2025")
        assertThat(DateFormatter.formatDate(form.order.poDate)).isEqualTo("19-Jun-25")
        assertThat(form.order.invoiceNumber).isEmpty()
        assertThat(form.selectedTax).isEqualTo(18)
        assertThat(form.items.single().unit).isEqualTo("NOS")
        assertThat(form.subtotal).isEqualTo(123200.0)
        assertThat(form.total).isEqualTo(145376.0)
        assertThat(form.stateList).isNotEmpty()
        assertThat(viewModel.isEditMode).isFalse()
    }

    @Test
    fun `a missing designation or organisation must be entered by the user`() {
        val review = PoReviewMapper.toReview(PoDocument(), states)

        assertThat(review.buyer.name.value).isEmpty()
        assertThat(review.buyer.name.needsReview).isTrue()
        assertThat(review.buyer.address.needsReview).isTrue()
        assertThat(review.poNumber.needsReview).isTrue()
        assertThat(review.fieldsToCheck).isEqualTo(2)
        assertThat(review.buyer.name.edit("GM").needsReview).isFalse()
    }

    @Test
    fun `the buyer address joins organisation and city and is flagged when either is unclear`() {
        fun read(value: String, confidence: Float = 0.9f) = Extracted(value, confidence, 1, null, value)
        fun address(organisation: Extracted, city: Extracted?) = PoReviewMapper.toReview(
            PoDocument(fields = mapOf(PoField.ORGANISATION to organisation), buyer = PoParty(city = city)), states
        ).buyer.address

        assertThat(address(read("Western Railway"), read("Jaipur")).value).isEqualTo("WESTERN RAILWAY, JAIPUR")
        assertThat(address(read("Western Railway"), read("Jaipur")).needsReview).isFalse()
        assertThat(address(read("Western Railway"), read("Jaipur", 0.5f)).needsReview).isTrue()
        assertThat(address(read("RAIL COACH FACTORY KAPURTHALA"), read("Kapurthala")).value)
            .isEqualTo("RAIL COACH FACTORY KAPURTHALA")

        val noCity = address(read("Western Railway"), null)
        assertThat(noCity.value).isEqualTo("WESTERN RAILWAY")
        assertThat(noCity.needsReview).isTrue()
    }

    @Test
    fun `the buyer state must be chosen when the PO does not show it`() {
        val review = railwayReview()

        assertThat(review.buyer.state).isNull()
        assertThat(missingFrom(review)).contains(UiText(R.string.problem_buyer_state))
        assertThat(missingFrom(review.copy(buyer = review.buyer.copy(state = uttarPradesh)))).doesNotContain(UiText(R.string.problem_buyer_state))
    }

    private val rateOfFirstItem = UiText(R.string.problem_of_item, 1, UiText(R.string.field_rate))

    @Test
    fun `an item without a rate is reported by the invoice form`() {
        val review = railwayReview().let { it.copy(buyer = it.buyer.copy(state = uttarPradesh)) }
        val broken = review.copy(items = review.items.map { it.copy(rate = it.rate.edit("")) })

        assertThat(missingFrom(broken)).contains(rateOfFirstItem)
        assertThat(missingFrom(review)).doesNotContain(rateOfFirstItem)
    }

    @Test
    fun `editing a doubtful value clears its warning`() {
        val doubtful = Extracted("PO-1", 0.4f, 1, null, "PO-1")
        val review = PoReviewMapper.toReview(PoDocument(mapOf(PoField.PO_NUMBER to doubtful)), states)

        assertThat(review.poNumber.needsReview).isTrue()
        assertThat(review.poNumber.edit("PO-7").needsReview).isFalse()
    }

    @Test
    fun `unsupported or mixed GST rates are left for the user`() {
        fun item(rate: String) = PoItem(gstRate = Extracted(rate, 0.9f, 1, null, rate))

        val mixed = PoReviewMapper.toReview(PoDocument(items = listOf(item("5"), item("18"))), states)
        val unsupported = PoReviewMapper.toReview(PoDocument(items = listOf(item("40"))), states)

        assertThat(mixed.taxRate).isNull()
        assertThat(mixed.warnings).containsExactly(UiText(R.string.review_warn_mixed_gst))
        assertThat(unsupported.taxRate).isNull()
        assertThat(unsupported.warnings.single().args.single().toString()).contains("40")
    }

    @Test
    fun `a blank PO date no longer breaks the bill`() {
        assertThat(DateFormatter.formatDate("")).isEmpty()
    }
}
