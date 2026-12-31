package com.example.jmd.features.poscan

import com.example.core.localization.UiText
import com.example.jmd.R
import com.example.jmd.features.poscan.OcrFixtures.Line
import com.example.jmd.features.poscan.OcrFixtures.extractor
import com.example.jmd.features.poscan.OcrFixtures.page
import com.example.jmd.features.poscan.domain.Extracted
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.domain.PoDocument
import com.example.jmd.features.poscan.domain.PoField
import com.example.jmd.features.poscan.domain.PoItem
import com.example.jmd.features.poscan.extraction.AmountInWords
import com.example.jmd.features.poscan.extraction.PoValues
import com.example.jmd.features.poscan.extraction.ReadingReconciler
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** Buyer mapping sources, damaged figures and disagreeing readings. */
class PoIntegrityTest {

    private fun field(page: OcrPage, field: PoField) = extractor.extract(listOf(page)).fields[field]

    // ── Organisation in the heading ─────────────────────────────

    private fun headed(vararg heading: Line) = page(
        *heading,
        Line(151f, 112f, "P.O.No.: 53255358100368 dated 19-JUN-25"),
        Line(486f, 111f, "PURCHASE ORDER (NON-STOCK)"),
        Line(150f, 135f, "To,"),
        Line(421f, 135f, "From,"),
        Line(150f, 154f, "S K G PRODUCTS-KANPUR"),
        Line(421f, 154f, "Office of Dy. CMM, General Stores Depot,"),
        Line(150f, 172f, "Kanpur, Uttar Pradesh, 208003"),
        Line(421f, 172f, "Some Other Railway")
    )

    @Test
    fun `any organisation in the heading is read as printed`() {
        listOf(
            "NORTH CENTRAL RAILWAY", "NORTH EASTERN RAILWAY", "WESTERN RAILWAY", "NORTHERN RAILWAY",
            "EASTERN RAILWAY", "Konkan Railway Corporation Ltd", "INTEGRAL COACH FACTORY",
            "BHARAT HEAVY ELECTRICALS LIMITED"
        ).forEach { name ->
            val found = field(headed(Line(508f, 92f, name)), PoField.ORGANISATION)
            assertWithMessage(name).that(found?.value).isEqualTo(name)
            assertWithMessage(name).that(found?.status).isEqualTo(FieldStatus.OK)
        }
    }

    @Test
    fun `a name printed over two lines is joined`() {
        val wrapped = headed(Line(508f, 76f, "SOUTH EAST CENTRAL"), Line(540f, 92f, "RAILWAY"))
        val doubtful = headed(Line(508f, 76f, "BHARAT HEAVY"), Line(508f, 92f, "ELECTRICALS LIMITED"))

        assertThat(field(wrapped, PoField.ORGANISATION)?.value).isEqualTo("SOUTH EAST CENTRAL RAILWAY")
        assertThat(field(doubtful, PoField.ORGANISATION)?.value).isEqualTo("BHARAT HEAVY ELECTRICALS LIMITED")
        assertThat(field(doubtful, PoField.ORGANISATION)?.status).isEqualTo(FieldStatus.REVIEW)
    }

    @Test
    fun `the parent ministry is not taken for the buyer`() {
        val page = headed(Line(508f, 60f, "MINISTRY OF RAILWAYS"), Line(508f, 92f, "NORTHERN RAILWAY"))

        assertThat(field(page, PoField.ORGANISATION)?.value).isEqualTo("NORTHERN RAILWAY")
    }

    @Test
    fun `an unclear heading always asks for confirmation`() {
        val fromSender = field(headed(), PoField.ORGANISATION)
        val two = field(headed(Line(300f, 60f, "NORTHERN RAILWAY"), Line(508f, 92f, "WESTERN RAILWAY")), PoField.ORGANISATION)
        val weak = field(headed(Line(508f, 92f, "NORTH CNTRAL RAILWAY", 0.6f)), PoField.ORGANISATION)

        assertThat(fromSender?.value).isEqualTo("Some Other Railway")
        assertThat(listOf(fromSender, two, weak).map { it?.status }.distinct()).containsExactly(FieldStatus.REVIEW)
    }

    // ── Designation in the signature ────────────────────────────

    private fun signed(vararg lines: String) = page(
        *lines.mapIndexed { index, text -> Line(570f, 974f + index * 20, text) }.toTypedArray()
    )

    @Test
    fun `designations are read in different formats`() {
        listOf(
            signed("Digitally Signed by RAMESH KUMAR", "SHARMA, AMM") to "AMM",
            signed("Digitally Signed by RAMESH KUMAR", "SHARMA, SSE/Stores") to "SSE/Stores",
            signed("Digitally Signed by RAMESH KUMAR SHARMA, DMM") to "DMM",
            signed("Digitally Signed by RAMESH KUMAR SHARMA", "GM") to "GM",
            signed("Digitally Signed by RAMESH KUMAR SHARMA", "Assistant Materials Manager") to "Assistant Materials Manager",
            signed("Digitally Signed by RAMESH KUMAR", "SHARMA, Dy. CMM", "for Dy.CMM/GSD/CNB/NCR") to "Dy. CMM",
            signed("Digitally Signed by RAMESH KUMAR SHARMA. AMM") to "AMM",
            signed("Digitally Signed by RAMESH KUMAR", "SHARMA, AMM", "0", "for Dy.CMM/GSD") to "AMM"
        ).forEach { (page, expected) ->
            val po = extractor.extract(listOf(page))
            assertThat(po.fields[PoField.SIGNER_DESIGNATION]?.value).isEqualTo(expected)
            assertThat(po.fields[PoField.SIGNER_DESIGNATION]?.status).isEqualTo(FieldStatus.OK)
            assertThat(po.fields[PoField.SIGNED_BY]?.value).isEqualTo("RAMESH KUMAR SHARMA")
        }
    }

    @Test
    fun `the email under the signature is not part of the designation`() {
        listOf(
            "admm@bvp.railnet.gov.in", "admm @bvp.railnet.gov.in", "admm@ bvp. railnet.gov.in",
            "admm©bvp.railnet.gov.in", "admmbvp.railnet.gov.in", "Email: admm@bvp.railnet.gov.in"
        ).forEach { email ->
            listOf(
                signed("Digitally Signed by RAMESH B SHARMA, AMM-BVP", email, "for Sr DMM Bhavnagar"),
                signed("Digitally Signed by RAMESH B", "SHARMA, AMM-BVP", email, "for Sr DMM Bhavnagar"),
                signed("Digitally Signed by RAMESH B SHARMA, AMM-BVP $email")
            ).forEach { page ->
                val found = field(page, PoField.SIGNER_DESIGNATION)
                assertWithMessage(email).that(found?.value).isEqualTo("AMM-BVP")
                assertWithMessage(email).that(found?.status).isEqualTo(FieldStatus.OK)
            }
        }
    }

    @Test
    fun `a missing designation stays empty and is never the signer's name`() {
        val page = signed("Digitally Signed by RAMESH KUMAR", "SHARMA", "for Dy.CMM/GSD/CNB/NCR")

        assertThat(field(page, PoField.SIGNER_DESIGNATION)).isNull()
        assertThat(field(page, PoField.SIGNED_BY)?.value).isEqualTo("RAMESH KUMAR SHARMA")
    }

    @Test
    fun `an unusual designation is kept but must be checked`() {
        val page = signed("Digitally Signed by RAMESH KUMAR SHARMA, KANPUR")

        assertThat(field(page, PoField.SIGNER_DESIGNATION)?.status).isEqualTo(FieldStatus.REVIEW)
    }

    // ── Damaged figures ─────────────────────────────────────────

    @Test
    fun `damaged figures are repaired only with a warning`() {
        assertThat(PoValues.amount("7.700.00")).isEqualTo(7700.0)
        assertThat(PoValues.amount("1,45,3 76.00")).isEqualTo(145376.0)
        assertThat(PoValues.amount("Rs. 7,700.00")).isEqualTo(7700.0)

        listOf("7.700.00", "1,45,3 76.00", "l,45,376.00", "1,45,37600", "1,45,3").forEach {
            assertWithMessage(it).that(PoValues.isUnclear(it)).isTrue()
        }
        listOf("1,45,376.00", "145,376.00", "7,700", "7700.00", "16.000", "Rs. 7,700.00", "500/-").forEach {
            assertWithMessage(it).that(PoValues.isUnclear(it)).isFalse()
        }
    }

    private fun total(figure: String, words: String) = field(
        page(Line(146f, 412f, "Total Order Value: Rs.$figure (Rupees $words"), Line(146f, 431f, "only)")),
        PoField.TOTAL_VALUE
    )!!

    private val inWords = "One Lakh Forty-Five Thousand Three Hundred Seventy-Six"

    @Test
    fun `the amount in words confirms a figure`() {
        assertThat(AmountInWords.parse("(Rupees $inWords only)")).isEqualTo(145376.0)
        assertThat(AmountInWords.parse("(Rupees Two Crore Seven Thousand and Nine only)")).isEqualTo(20007009.0)
        assertThat(AmountInWords.parse("(Rupees One Lakn Five only)")).isNull()
        assertThat(AmountInWords.parse("(Rupees $inWords")).isNull()

        assertThat(total("1,45,376.00", inWords).isConfirmed).isTrue()
        assertThat(total("1,45,376.50", inWords).isConfirmed).isFalse()
        assertThat(total("l,45,376.00", inWords).status).isEqualTo(FieldStatus.OK)
        assertThat(total("l,45,376.00", "Unreadable text").status).isEqualTo(FieldStatus.REVIEW)
    }

    @Test
    fun `a lost decimal point is questioned and the figure is not changed`() {
        val found = total("1,45,37600", inWords)

        assertThat(found.value).isEqualTo("14537600")
        assertThat(found.status).isEqualTo(FieldStatus.REVIEW)
        assertThat(found.note).isEqualTo(UiText(R.string.review_note_amount_in_words, "145376"))
    }

    // ── PO number ───────────────────────────────────────────────

    private fun poNumber(line: String) = field(page(Line(40f, 60f, line)), PoField.PO_NUMBER)

    @Test
    fun `a clean PO number is kept exactly as printed`() {
        listOf(
            "P.O.No.: 53255358100368 dated 19-JUN-25" to "53255358100368",
            "PO Number: 00453255" to "00453255",
            "Purchase Order No. 53255358100368," to "53255358100368",
            "PO No: 4500012345 19/06/2025" to "4500012345"
        ).forEach { (line, expected) ->
            assertWithMessage(line).that(poNumber(line)?.value).isEqualTo(expected)
            assertWithMessage(line).that(poNumber(line)?.status).isEqualTo(FieldStatus.OK)
        }
    }

    @Test
    fun `misread digits are repaired only for the user to confirm`() {
        listOf(
            "S32SS3S81OO368" to "53255358100368", "532553581oo36B" to "53255358100368",
            "5325S3S8I00368" to "53255358100368", "53Z55358l00368" to "53255358100368",
            "532553 58100368" to "53255358100368"
        ).forEach { (text, expected) ->
            val found = poNumber("P.O.No.: $text dated 19-JUN-25")
            assertWithMessage(text).that(found?.value).isEqualTo(expected)
            assertWithMessage(text).that(found?.status).isEqualTo(FieldStatus.REVIEW)
        }
    }

    @Test
    fun `a PO number that cannot be established is left empty, never shortened`() {
        listOf("532553se100368", "AF/2025/118", "53255?58100368", "19/06/2025", "5325-ABC").forEach {
            assertWithMessage(it).that(poNumber("P.O.No.: $it")).isNull()
        }
    }

    @Test
    fun `other numbers are not taken for the PO number`() {
        val others = page(
            Line(40f, 60f, "Tender No.53255358"), Line(40f, 90f, "Bid Id No.18514776 dated 16/06/25"),
            Line(40f, 120f, "PL No : 332101240042"), Line(40f, 150f, "Kanpur 208004"),
            Line(40f, 180f, "PO Date: 19/06/2025"), Line(40f, 210f, "[PO.Key: 6366434; ;Autogenerated PO(non-")
        )
        assertThat(field(others, PoField.PO_NUMBER)).isNull()

        val same = page(Line(40f, 60f, "P.O.No.: 53255358"), Line(40f, 90f, "Tender No.53255358"))
        assertThat(field(same, PoField.PO_NUMBER)?.status).isEqualTo(FieldStatus.REVIEW)
    }

    @Test
    fun `a clean second reading settles a repaired PO number`() {
        val repaired = extractor.read(listOf(page(Line(40f, 60f, "P.O.No.: S3255358100368"))))
        val clean = extractor.read(listOf(page(Line(40f, 60f, "P.O.No.: 53255358100368"))))

        val found = ReadingReconciler.combine(listOf(repaired, clean)).fields.getValue(PoField.PO_NUMBER)
        assertThat(found.value).isEqualTo("53255358100368")
        assertThat(found.status).isEqualTo(FieldStatus.OK)

        val unproven = ReadingReconciler.combine(listOf(repaired, repaired)).fields.getValue(PoField.PO_NUMBER)
        assertThat(unproven.status).isEqualTo(FieldStatus.REVIEW)
    }

    // ── City above the PIN code ─────────────────────────────────

    private fun buyerCity(vararg from: String) = extractor.extract(
        listOf(
            page(
                Line(150f, 135f, "To,"), Line(421f, 135f, "From,"),
                Line(150f, 154f, "S K G PRODUCTS"), Line(150f, 172f, "Lucknow"), Line(150f, 190f, "226001"),
                *from.mapIndexed { index, text -> Line(421f, 154f + index * 18, text) }.toTypedArray()
            )
        )
    ).buyer.city

    @Test
    fun `the city is read from the PIN code line of the From section`() {
        val depot = "Office of Dy. CMM, General Stores Depot,"
        listOf(
            arrayOf(depot, "North Central Railway", "Near Tat Mill Chauraha, G.T. Road", "Kanpur", "208004") to "Kanpur",
            arrayOf(depot, "Western Railway", "Station Road", "JAIPUR - 302006") to "JAIPUR",
            arrayOf(depot, "Northern Railway", "Baroda House, New Delhi", "PIN: 110001") to "New Delhi",
            arrayOf(depot, "Northern Railway", "State Entry Road", "Delhi", "110055") to "Delhi",
            arrayOf(depot, "Eastern Railway", "17 N.S. Road, Kolkata, West Bengal", "700001") to "Kolkata",
            arrayOf(depot, "Western Railway", "Jaipur Rajasthan 302 006") to "Jaipur",
            arrayOf(depot, "North Central Railway", "Kanpur", "Uttar Pradesh, India, 208004") to "Kanpur",
            arrayOf(depot, "South Western Railway", "Distt. Hubballi", "580020", "Ph.: 08360000001") to "Hubballi"
        ).forEach { (from, city) ->
            assertWithMessage(from.last()).that(buyerCity(*from)?.value).isEqualTo(city)
            assertWithMessage(from.last()).that(buyerCity(*from)?.status).isEqualTo(FieldStatus.OK)
        }
    }

    @Test
    fun `a street, depot or railway is never taken for the city`() {
        assertThat(buyerCity("Office of Dy. CMM", "Western Railway", "Near Station Road", "302006")).isNull()
        assertThat(buyerCity("Western Railway", "General Stores Depot", "302006")).isNull()
        assertThat(buyerCity("Office of Dy. CMM", "Western Railway", "302006")).isNull()
        assertThat(buyerCity("Western Railway", "type : MSE 302006")).isNull()
        assertThat(buyerCity("Western Railway", "Pradesh, India", "302006")).isNull()
        assertThat(buyerCity("Office of Dy. CMM", "Western Railway")).isNull()
    }

    @Test
    fun `a letter inside an item code must be checked`() {
        assertThat(PoValues.looksMisread("532553se100368")).isTrue()
        assertThat(PoValues.looksMisread("AF/2025/118")).isFalse()
        assertThat(PoValues.looksMisread("PO123456")).isFalse()
    }

    // ── Several readings ────────────────────────────────────────

    private fun read(value: String, confidence: Float = 0.9f) = Extracted(value, confidence, 1, null, value)

    private fun reading(po: String? = "1", rate: String = "7700", confidence: Float = 0.9f) = PoDocument(
        fields = listOfNotNull(po?.let { PoField.PO_NUMBER to read(it, confidence) }).toMap(),
        items = listOf(PoItem(rate = read(rate), quantity = read("16")))
    )

    private fun combined(vararg readings: PoDocument) = ReadingReconciler.combine(readings.toList())

    @Test
    fun `readings that disagree are shown and the majority is suggested`() {
        val number = combined(reading("33210124004"), reading("332101240042"), reading("332101240042"))
            .fields.getValue(PoField.PO_NUMBER)

        assertThat(number.value).isEqualTo("332101240042")
        assertThat(number.status).isEqualTo(FieldStatus.REVIEW)
        assertThat(number.note).isEqualTo(UiText(R.string.review_note_also_read, "33210124004"))
    }

    @Test
    fun `a confident figure is still questioned when another reading differs`() {
        val rate = combined(reading(rate = "7700"), reading(rate = "7100")).items.single().rate!!

        assertThat(rate.status).isEqualTo(FieldStatus.REVIEW)
    }

    @Test
    fun `agreeing readings stay trusted and fill gaps`() {
        val po = combined(reading(po = null), reading("55"), reading("55", confidence = 0.6f))

        assertThat(po.fields.getValue(PoField.PO_NUMBER).value).isEqualTo("55")
        assertThat(po.fields.getValue(PoField.PO_NUMBER).status).isEqualTo(FieldStatus.OK)
        assertThat(po.items.single().rate?.status).isEqualTo(FieldStatus.OK)
    }

    @Test
    fun `a figure confirmed in words wins over repeated misreadings`() {
        fun total(value: Extracted) = PoDocument(fields = mapOf(PoField.TOTAL_VALUE to value))
        val wrong = total(read("1453"))

        val found = combined(wrong, wrong, total(read("145376", 0.7f).confirm())).fields.getValue(PoField.TOTAL_VALUE)

        assertThat(found.value).isEqualTo("145376")
        assertThat(found.status).isEqualTo(FieldStatus.OK)
    }

    @Test
    fun `checking stops only when the important values agree`() {
        val page = extractor.read(listOf(OcrFixtures.railwayPage()))

        assertThat(ReadingReconciler.isSettled(listOf(page))).isFalse()
        assertThat(ReadingReconciler.isSettled(listOf(page, page))).isTrue()
        assertThat(ReadingReconciler.isSettled(listOf(page, page.copy(items = emptyList())))).isFalse()
    }
}
