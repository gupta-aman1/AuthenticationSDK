package com.example.jmd.features.poscan

import com.example.core.localization.UiText
import com.example.jmd.R
import com.example.jmd.features.poscan.OcrFixtures.Line
import com.example.jmd.features.poscan.OcrFixtures.extractor
import com.example.jmd.features.poscan.OcrFixtures.page
import com.example.jmd.features.poscan.domain.FieldStatus
import com.example.jmd.features.poscan.domain.PoDocument
import com.example.jmd.features.poscan.domain.PoField
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PoExtractorTest {

    private fun PoDocument.value(field: PoField) = fields[field]?.value

    @Test
    fun `railway PO header values are read`() {
        val po = extractor.extract(listOf(OcrFixtures.railwayPage()))

        assertThat(po.value(PoField.PO_NUMBER)).isEqualTo("53255358100368")
        assertThat(po.value(PoField.PO_DATE)).isEqualTo("19/6/2025")
        assertThat(po.value(PoField.TENDER_NUMBER)).isEqualTo("53255358")
        assertThat(po.value(PoField.PO_TYPE)).isEqualTo("NON-STOCK")
        assertThat(po.value(PoField.DELIVERY_DATE)).isEqualTo("19/7/2025")
        assertThat(po.value(PoField.TOTAL_VALUE)).isEqualTo("145376")
        assertThat(po.value(PoField.GST_RATE)).isEqualTo("18")
        assertThat(po.value(PoField.INSPECTION_AGENCY)).isEqualTo("Consignee")
        assertThat(po.value(PoField.WARRANTY)).startsWith("Upto 12 months")
        assertThat(po.value(PoField.SIGNED_BY)).isEqualTo("RAMESH KUMAR SHARMA")
        assertThat(po.value(PoField.SIGNER_DESIGNATION)).isEqualTo("AMM")
        assertThat(po.value(PoField.SIGNATURE_DATE)).isEqualTo("19/6/2025")
        assertThat(po.value(PoField.ORGANISATION)).isEqualTo("NORTH CENTRAL RAILWAY")
    }

    @Test
    fun `railway PO keeps supplier, buyer and consignee apart`() {
        val po = extractor.extract(listOf(OcrFixtures.railwayPage()))

        assertThat(po.supplier.name?.value).isEqualTo("S K G PRODUCTS-KANPUR")
        assertThat(po.supplier.state?.value).isEqualTo("Uttar Pradesh")
        assertThat(po.supplier.pin?.value).isEqualTo("208003")
        assertThat(po.supplier.phone?.value).isEqualTo("05120000001")
        assertThat(po.buyer.name?.value).isEqualTo("North Central Railway")
        assertThat(po.buyer.address?.value).contains("Near Tat Mill Chauraha")
        assertThat(po.buyer.address?.value).doesNotContain("KATI")
        assertThat(po.buyer.phone?.value).isEqualTo("05120000002")
        assertThat(po.consignee.name?.value).isEqualTo("OS/MEMU/CNB")
    }

    @Test
    fun `values missing from the railway PO are not invented`() {
        val po = extractor.extract(listOf(OcrFixtures.railwayPage()))

        assertThat(po.buyer.gstin).isNull()
        assertThat(po.buyer.state).isNull()
        assertThat(po.supplier.gstin).isNull()
        assertThat(po.items.single().hsn).isNull()
        assertThat(po.value(PoField.FREIGHT)).isNull()
    }

    @Test
    fun `railway PO item is read and its total reconciles`() {
        val po = extractor.extract(listOf(OcrFixtures.railwayPage()))
        val item = po.items.single()

        assertThat(item.description?.value).startsWith("Arrangement for Piping of Moisture Separator")
        assertThat(item.description?.value).contains("Alstom rake.")
        assertThat(item.description?.value).doesNotContain("Warranty")
        assertThat(item.code?.value).isEqualTo("332101240042")
        assertThat(item.quantity?.value).isEqualTo("16")
        assertThat(item.unit?.value).isEqualTo("NOS")
        assertThat(item.rate?.value).isEqualTo("7700")
        assertThat(po.fields.getValue(PoField.TOTAL_VALUE).status).isEqualTo(FieldStatus.OK)
    }

    @Test
    fun `missing pages and a different supplier are reported`() {
        val warnings = extractor.extract(listOf(OcrFixtures.railwayPage())).warnings

        assertThat(warnings).hasSize(2)
        assertThat(warnings[0]).isEqualTo(UiText(R.string.review_warn_missing_pages, 3, 1))
        assertThat(warnings[1].id).isEqualTo(R.string.review_warn_other_supplier)
        assertThat(warnings[1].args.first().toString()).contains("S K G PRODUCTS-KANPUR")
    }

    @Test
    fun `real phone OCR of the railway PO is read despite its mistakes`() {
        val po = extractor.extract(listOf(OcrFixtures.railwayPageFromPhone()))

        assertThat(po.value(PoField.PO_NUMBER)).isEqualTo("53255358100368")
        assertThat(po.value(PoField.PO_DATE)).isEqualTo("19/6/2025")
        assertThat(po.supplier.address?.value).doesNotContain("Railway")
        assertThat(po.supplier.city?.value).isEqualTo("KANPUR")
        assertThat(po.buyer.name?.value).isEqualTo("North Central Railway")
        assertThat(po.buyer.address?.value).contains("Near Tat Mill Chauraha")
        assertThat(po.buyer.address?.value).endsWith("208004")
        assertThat(po.buyer.pin?.value).isEqualTo("208004")
        assertThat(po.buyer.city?.value).isEqualTo("Kanpur")
        assertThat(po.buyer.phone?.value).isEqualTo("05120000002")
        assertThat(po.consignee.name?.value).isEqualTo("OS/MEMU/CNB")
        assertThat(po.items.single().rate?.value).isEqualTo("7700")

        // "l,45,376.00" is repaired; its words are cut off, so the user is asked to confirm it.
        val total = po.fields.getValue(PoField.TOTAL_VALUE)
        assertThat(total.value).isEqualTo("145376")
        assertThat(total.status).isEqualTo(FieldStatus.REVIEW)
    }

    private fun tablePo(amount: String = "5,000.00", confidence: Float = 0.95f) = page(
        Line(40f, 20f, "ACME FABRICATORS PVT LTD"),
        Line(40f, 60f, "Purchase Order No: 0025000118"),
        Line(500f, 60f, "PO Date: 05/11/2025"),
        Line(40f, 100f, "Vendor:"),
        Line(500f, 100f, "Ship To:"),
        Line(40f, 118f, "JMD Enterprises"),
        Line(500f, 118f, "Acme Plant 2"),
        Line(40f, 136f, "GSTIN: 09AZWPG3298F1ZQ"),
        Line(500f, 136f, "Pune, Maharashtra - 411001"),
        Line(40f, 220f, "Sr No"),
        Line(120f, 220f, "Description of Goods"),
        Line(400f, 220f, "HSN"),
        Line(480f, 220f, "Qty"),
        Line(560f, 220f, "UOM"),
        Line(640f, 220f, "Unit Rate"),
        Line(760f, 220f, "GST %"),
        Line(860f, 220f, "Amount"),
        Line(45f, 250f, "1"),
        Line(120f, 250f, "MS Angle 50x50"),
        Line(400f, 250f, "7216"),
        Line(480f, 250f, "100"),
        Line(560f, 250f, "KG"),
        Line(640f, 250f, "50.00", confidence),
        Line(765f, 250f, "18"),
        Line(860f, 250f, amount),
        Line(120f, 268f, "galvanised, 6 mm thick"),
        Line(45f, 296f, "2"),
        Line(120f, 296f, "Flat bar"),
        Line(400f, 296f, "7215"),
        Line(480f, 296f, "20"),
        Line(560f, 296f, "Nos"),
        Line(640f, 296f, "1,250.50"),
        Line(765f, 296f, "18"),
        Line(860f, 296f, "25,010.00"),
        Line(120f, 330f, "Sub Total"),
        Line(860f, 330f, "30,010.00"),
        Line(120f, 360f, "Grand Total"),
        Line(860f, 360f, "35,411.80")
    )

    @Test
    fun `table rows keep their own quantity, rate and wrapped description`() {
        val po = extractor.extract(listOf(tablePo()))

        assertThat(po.items).hasSize(2)
        val (angle, flat) = po.items
        assertThat(angle.description?.value).isEqualTo("MS Angle 50x50 galvanised, 6 mm thick")
        assertThat(listOf(angle.hsn, angle.quantity, angle.unit, angle.rate, angle.gstRate).map { it?.value })
            .containsExactly("7216", "100", "KG", "50", "18").inOrder()
        assertThat(flat.description?.value).isEqualTo("Flat bar")
        assertThat(listOf(flat.quantity, flat.unit, flat.rate, flat.amount).map { it?.value })
            .containsExactly("20", "NOS", "1250.5", "25010").inOrder()
    }

    @Test
    fun `a different layout gives the right parties and no false warnings`() {
        val po = extractor.extract(listOf(tablePo()))

        assertThat(po.value(PoField.PO_NUMBER)).isEqualTo("0025000118")
        assertThat(po.value(PoField.PO_DATE)).isEqualTo("5/11/2025")
        assertThat(po.value(PoField.ORGANISATION)).isEqualTo("ACME FABRICATORS PVT LTD")
        assertThat(po.value(PoField.SIGNER_DESIGNATION)).isNull()
        assertThat(po.value(PoField.TOTAL_VALUE)).isEqualTo("35411.8")
        assertThat(po.buyer.name?.value).isEqualTo("ACME FABRICATORS PVT LTD")
        assertThat(po.supplier.name?.value).isEqualTo("JMD Enterprises")
        assertThat(po.consignee.name?.value).isEqualTo("Acme Plant 2")
        assertThat(po.consignee.state?.value).isEqualTo("Maharashtra")
        assertThat(po.consignee.city?.value).isEqualTo("Pune")
        assertThat(po.warnings).isEmpty()
    }

    @Test
    fun `an amount that does not match quantity times rate is flagged, not changed`() {
        val item = extractor.extract(listOf(tablePo(amount = "8,000.00"))).items.first()

        assertThat(item.amount?.value).isEqualTo("8000")
        assertThat(item.amount?.status).isEqualTo(FieldStatus.REVIEW)
        assertThat(item.quantity?.status).isEqualTo(FieldStatus.REVIEW)
    }

    @Test
    fun `a low confidence amount needs review`() {
        val item = extractor.extract(listOf(tablePo(confidence = 0.5f))).items.first()

        assertThat(item.rate?.status).isEqualTo(FieldStatus.REVIEW)
        assertThat(item.quantity?.status).isEqualTo(FieldStatus.OK)
    }

    @Test
    fun `missing PO number, quantity and unit stay empty`() {
        val po = extractor.extract(
            listOf(
                page(
                    Line(40f, 20f, "PURCHASE ORDER"),
                    Line(40f, 60f, "Description: Steel cabinet"),
                    Line(40f, 90f, "Basic Rate: Rs. 500.00")
                )
            )
        )

        assertThat(po.value(PoField.PO_NUMBER)).isNull()
        assertThat(po.items.single().quantity).isNull()
        assertThat(po.items.single().unit).isNull()
        assertThat(po.items.single().rate?.value).isEqualTo("500")
    }

    @Test
    fun `items on several pages are combined`() {
        val first = tablePo()
        val po = extractor.extract(listOf(first, first.copy(number = 2)))

        assertThat(po.items).hasSize(4)
        assertThat(po.items.last().description?.page).isEqualTo(2)
    }

    @Test
    fun `a page with no text gives an empty document`() {
        val po = extractor.extract(listOf(page()))

        assertThat(po.fields).isEmpty()
        assertThat(po.warnings).containsExactly(UiText(R.string.review_warn_no_items))
    }
}
