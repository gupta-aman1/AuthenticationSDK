package com.example.jmd.features.poscan

import com.example.jmd.features.poscan.OcrFixtures.Line
import com.example.jmd.features.poscan.OcrFixtures.extractor
import com.example.jmd.features.poscan.OcrFixtures.page
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** The "Consignee" column of the delivery schedule, where the whole cell is the name. */
class ConsigneeCellTest {

    private fun consignee(vararg body: Line) = extractor.extract(
        listOf(
            page(
                Line(300f, 380f, "DELIVERY SCHEDULE"),
                Line(50f, 400f, "Consignee"), Line(190f, 392f, "PO"), Line(190f, 410f, "Sr."),
                Line(230f, 408f, "Commence"), Line(320f, 408f, "Complete"), Line(410f, 408f, "Ordered Qty."),
                *body
            )
        )
    ).consignee

    private val western = arrayOf(
        Line(20f, 440f, "SENIOR SECTION"), Line(320f, 440f, "05/08/24"), Line(410f, 440f, "1.000"),
        Line(20f, 458f, "ENGINEER (C&W)"), Line(188f, 458f, "001"), Line(230f, 462f, "As per GeM contract"),
        Line(20f, 476f, "PORBUNDAR")
    )

    @Test
    fun `every line of the cell is the name`() {
        val found = consignee(*western, Line(20f, 500f, "Other Terms and Conditions"))

        assertThat(found.name?.value).isEqualTo("SENIOR SECTION ENGINEER (C&W) PORBUNDAR")
        assertThat(found.address).isNull()
    }

    @Test
    fun `a second consignee is not added to the first one's name`() {
        val found = consignee(
            *western,
            Line(20f, 498f, "DEPOT MATERIAL"), Line(20f, 516f, "SUPERINTENDENT"), Line(188f, 516f, "002"),
            Line(20f, 534f, "RATLAM")
        )

        assertThat(found.name?.value).isEqualTo("SENIOR SECTION ENGINEER (C&W) PORBUNDAR")
    }

    @Test
    fun `a block with a PIN code keeps its separate address`() {
        val found = consignee(Line(20f, 440f, "Acme Plant 2"), Line(20f, 458f, "Pune - 411001"))

        assertThat(found.name?.value).isEqualTo("Acme Plant 2")
        assertThat(found.address?.value).isEqualTo("Pune - 411001")
    }
}
