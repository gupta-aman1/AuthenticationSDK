package com.example.jmd.features.poscan

import com.example.jmd.features.poscan.OcrFixtures.Line
import com.example.jmd.features.poscan.OcrFixtures.extractor
import com.example.jmd.features.poscan.OcrFixtures.page
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.domain.PoItem
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** A set of 94 pieces that is ordered once: "Item Qty : 1 Nos." with "TOTAL QUANTITY = 94 NOS" in its description. */
class ItemQuantityTest {

    private val inline = listOf("mm - 06 NOS (12) Wooden wedges - 10 NOS TOTAL QUANTITY = 94 NOS")

    private fun item(
        itemQty: String?,
        lastLines: List<String> = inline,
        ordered: String? = "1.000"
    ): PoItem {
        val below = 330f + lastLines.size * 18
        val lines = listOfNotNull(
            Line(20f, 260f, "PL No :"),
            itemQty?.let { Line(130f, 268f, it) },
            Line(400f, 268f, "Inspection agency : Consignee"),
            Line(20f, 277f, "930700040510"),
            Line(20f, 312f, "Description : WOODEN PACKING OF VARIOUS SIZES (1) 300x300x25 mm - 12 NOS (2) 300x300x50"),
            *lastLines.mapIndexed { index, text -> Line(20f, 330f + index * 18, text) }.toTypedArray(),
            Line(20f, below + 4, "Basic Rate: Rs. 71,550.00 (Rupees Seventy-One Thousand Five Hundred Fifty only)"),
            Line(410f, below + 60, "Ordered Qty."),
            ordered?.let { Line(420f, below + 85, it) }
        )
        return extractor.extract(listOf(page(*lines.toTypedArray()))).items.single()
    }

    @Test
    fun `the item quantity is used, not the total inside the description`() {
        val found = item("Item Qty : 1 Nos.")

        assertThat(found.quantity?.value).isEqualTo("1")
        assertThat(found.quantity?.status).isEqualTo(FieldStatus.OK)
        assertThat(found.unit?.value).isEqualTo("NOS")
        assertThat(found.rate?.value).isEqualTo("71550")
        assertThat(found.description?.value).endsWith("TOTAL QUANTITY = 94 NOS")
    }

    @Test
    fun `a one read as a letter is repaired and must be checked`() {
        listOf("Item Qty : l Nos.", "Item Qty : I Nos.", "Item Qty : | Nos.", "ltem Qty : l Nos.").forEach {
            assertWithMessage(it).that(item(it).quantity?.value).isEqualTo("1")
            assertWithMessage(it).that(item(it).quantity?.status).isEqualTo(FieldStatus.REVIEW)
            assertWithMessage(it).that(item(it).unit?.value).isEqualTo("NOS")
        }
        assertThat(item("Item Qty : l6 Nos.").quantity?.value).isEqualTo("16")
    }

    @Test
    fun `the ordered quantity of the schedule is used when the item quantity is not read`() {
        listOf("Item Qty : Nos.", null).forEach {
            assertWithMessage("$it").that(item(it).quantity?.value).isEqualTo("1")
        }
    }

    @Test
    fun `a description line that starts with the total is still part of the description`() {
        listOf("TOTAL QUANTITY = 94 NOS", "QUANTITY = 94 NOS").forEach { last ->
            val found = item("Item Qty : Nos.", listOf("(12) Wooden wedges - 10 NOS", last))
            assertWithMessage(last).that(found.quantity?.value).isEqualTo("1")
            assertWithMessage(last).that(found.description?.value).endsWith(last)
        }
        val lostSign = item("Item Qty : Nos.", listOf("(12) Wooden wedges - 10 NOS", "TOTAL QUANTITY 94 NOS"))
        assertThat(lostSign.quantity?.value).isEqualTo("1")
    }

    @Test
    fun `without any other quantity the total is never accepted unchecked`() {
        assertThat(item("Item Qty : Nos.", ordered = null).quantity).isNull()
        assertThat(item(null, ordered = null).quantity?.status).isEqualTo(FieldStatus.REVIEW)
    }
}
