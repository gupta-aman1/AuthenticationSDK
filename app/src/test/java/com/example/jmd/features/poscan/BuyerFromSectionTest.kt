package com.example.jmd.features.poscan

import com.example.core.states.StateRepository
import com.example.jmd.features.poscan.OcrFixtures.Line
import com.example.jmd.features.poscan.OcrFixtures.extractor
import com.example.jmd.features.poscan.OcrFixtures.page
import com.example.jmd.features.poscan.presentation.PoReviewMapper
import com.example.jmd.features.poscan.presentation.ReviewParty
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** The buyer's PIN code, city and phone come from the "From" section; only the name is the signer's designation. */
class BuyerFromSectionTest {

    /** The Western Railway sample, whose "To" section has a PIN code and city of its own. */
    private fun buyer(
        to: Line? = Line(20f, 95f, "To,"),
        from: String = "From,",
        pin: String = "364003",
        vararg extra: Line
    ): ReviewParty {
        val lines = listOfNotNull(
            Line(420f, 50f, "WESTERN RAILWAY"),
            Line(20f, 70f, "P.O.No.: 88235501100369 dated 06-JUN-24"),
            Line(450f, 70f, "PURCHASE ORDER (NON-STOCK)"),
            to,
            Line(360f, 95f, from),
            Line(20f, 113f, "SAMARTH SUPPLIERS-RATLAM"),
            Line(360f, 113f, "Office of the Sr DMM"),
            Line(20f, 131f, "89, CS AVENUE, KASBA VIKRAMGARH,"),
            Line(360f, 131f, "DRM Building"),
            Line(20f, 149f, "ALOT, RATLAM , RATLAM, Madhya Pradesh ,"),
            Line(360f, 149f, "BHAVNAGAR"),
            Line(20f, 167f, "India, 457114"),
            Line(360f, 167f, pin),
            Line(20f, 185f, "( vcode::1032137 )"),
            Line(360f, 185f, "Ph.:02780000001"),
            Line(20f, 203f, "( Industry type : MSE )"),
            Line(360f, 203f, "Website: https://www.ireps.gov.in/"),
            Line(20f, 221f, "Ph.: 09700000001,919700000001"),
            Line(20f, 260f, "With reference to your Bid Id No.16775503 dated 02/06/24 against this office Tender No.88235501A"),
            Line(500f, 800f, "Digitally Signed by RAMESH B SHARMA, AMM-BVP"),
            Line(500f, 840f, "for Sr DMM Bhavnagar")
        )
        val po = extractor.extract(listOf(page(*lines.toTypedArray(), *extra)))
        return PoReviewMapper.toReview(po, StateRepository().getStates()).buyer
    }

    private fun assertFromSection(buyer: ReviewParty) {
        assertThat(buyer.pin.value).isEqualTo("364003")
        assertThat(buyer.address.value).isEqualTo("WESTERN RAILWAY, BHAVNAGAR")
        assertThat(buyer.phone.value).isEqualTo("02780000001")
        // Left for the PIN code lookup; the supplier's Madhya Pradesh must not be used.
        assertThat(buyer.state).isNull()
        assertThat(buyer.name.value).startsWith("AMM")
    }

    @Test
    fun `PIN code, city and phone are read from the From section`() = assertFromSection(buyer())

    @Test
    fun `the supplier's address is not used when the To label is not recognised`() =
        assertFromSection(buyer(to = null))

    @Test
    fun `the supplier's address is not used when a tilted photo puts To and From on different rows`() =
        assertFromSection(buyer(to = Line(20f, 86f, "To,")))

    @Test
    fun `a misread From label is still found`() = assertFromSection(buyer(from = "Frorn,"))

    @Test
    fun `a PIN code with a space is still searched`() = assertFromSection(buyer(pin = "364 003"))

    @Test
    fun `a PIN code is found wherever it is printed in the section`() {
        listOf(
            "PIN: 364003", "Pin Code - 364003", "Bhavnagar-364003.", "Gujarat, India, 364003",
            "364003 Ph.:02780000001", "364003, Email: dmm@example.com"
        ).forEach { assertWithMessage(it).that(buyer(pin = it).pin.value).isEqualTo("364003") }

        val oneLine = extractor.extract(
            listOf(page(Line(20f, 95f, "To,"), Line(360f, 95f, "From,"), Line(360f, 113f, "Office of the Sr DMM, Bhavnagar 364003")))
        )
        assertThat(oneLine.buyer.pin?.value).isEqualTo("364003")
    }

    @Test
    fun `digits read as letters are repaired`() {
        listOf(
            "364OO3", "364oo3", "3640O3", "364 OO3", "PIN: 364OO3", "Gujarat, India, 364OO3", "364OO3 Ph.:02780000001"
        ).forEach { assertWithMessage(it).that(buyer(pin = it).pin.value).isEqualTo("364003") }

        listOf("4OOOO1" to "400001", "4OOOOl" to "400001", "ZOBOO4" to "208004", "S60OO1" to "560001", "B00OI3" to "800013")
            .forEach { (read, printed) ->
                val found = buyer(pin = read)
                assertWithMessage(read).that(found.pin.value).isEqualTo(printed)
                // The city above it is still found.
                assertWithMessage(read).that(found.address.value).isEqualTo("WESTERN RAILWAY, BHAVNAGAR")
            }
    }

    @Test
    fun `ordinary words and codes are not taken for a PIN code`() {
        listOf("BOSSES", "OBOOL", "Room 100 BIS", "3640032", "36400X", "O64003", "SOLIZO").forEach {
            assertWithMessage(it).that(buyer(pin = it).pin.value).isEmpty()
        }
    }

    @Test
    fun `the signature stamp beside the section is ignored`() = assertFromSection(
        buyer(
            extra = arrayOf(
                Line(700f, 122f, "Digitally signed by"),
                Line(700f, 131f, "Digitally signed by"),
                Line(700f, 149f, "Date: 2024.06.06"),
                Line(700f, 158f, "Reason: Signed P.O.")
            )
        )
    )

    @Test
    fun `another buyer label does not replace the From section`() = assertFromSection(
        buyer(
            extra = arrayOf(
                Line(20f, 500f, "Bill To:"),
                Line(20f, 518f, "Western Railway Accounts"),
                Line(20f, 536f, "GSTIN: 27AAAGM0289C1ZL"),
                Line(20f, 554f, "Mumbai, Maharashtra, 400020"),
                Line(20f, 572f, "Ph.: 02220000001")
            )
        )
    )
}
