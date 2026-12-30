package com.example.jmd.features.poscan

import com.example.core.states.StateRepository
import com.example.jmd.features.poscan.domain.OcrBox
import com.example.jmd.features.poscan.domain.OcrPage
import com.example.jmd.features.poscan.domain.OcrWord
import com.example.jmd.features.poscan.extraction.PoExtractor
import com.example.jmd.features.poscan.extraction.PoValidator

/** Builds OCR pages from text placed at (x, y), as an OCR engine would report them. */
object OcrFixtures {

    val extractor = PoExtractor(StateRepository(), PoValidator())

    class Line(val x: Float, val y: Float, val text: String, val confidence: Float = 0.95f)

    fun page(vararg lines: Line) = OcrPage(
        number = 1,
        lines = lines.map { line ->
            var x = line.x
            line.text.split(" ").map { word ->
                val width = word.length * CHAR_WIDTH
                OcrWord(word, OcrBox(x, line.y - 7, x + width, line.y + 7), line.confidence)
                    .also { x += width + CHAR_WIDTH }
            }
        }
    )

    private const val CHAR_WIDTH = 6.6f

    /** Page 1 of the North Central Railway sample, transcribed with its approximate layout. */
    fun railwayPage() = page(
        Line(508f, 92f, "NORTH CENTRAL RAILWAY"),
        Line(151f, 112f, "P.O.No.: 53255358100368 dated 19-JUN-25"),
        Line(486f, 111f, "PURCHASE ORDER (NON-STOCK)"),
        Line(150f, 135f, "To,"),
        Line(421f, 133f, "From,"),
        Line(700f, 136f, "Signature"),
        Line(150f, 154f, "S K G PRODUCTS-KANPUR"),
        Line(421f, 152f, "Office of Dy. CMM, General Stores Depot,"),
        Line(700f, 153f, "Not Verified"),
        Line(149f, 172f, "85/67 JHAKAR KATI,KANPUR , KANPUR,"),
        Line(421f, 170f, "North Central Railway"),
        Line(700f, 170f, "Digitally signed by"),
        Line(149f, 190f, "Uttar Pradesh, India, 208003"),
        Line(421f, 187f, "Near Tat Mill Chauraha, G.T. Road"),
        Line(700f, 186f, "RAMESH KUMAR"),
        Line(149f, 208f, "( vcode::59903 )"),
        Line(421f, 205f, "Kanpur"),
        Line(700f, 201f, "Date: 2025.06.19"),
        Line(149f, 226f, "( Industry type : MSE )"),
        Line(421f, 223f, "208004"),
        Line(148f, 244f, "Ph.: 05120000001,919000000001"),
        Line(421f, 241f, "Ph.:05120000002"),
        Line(148f, 262f, "Email: supplier@example.com"),
        Line(421f, 259f, "Website: https://www.ireps.gov.in/"),
        Line(147f, 287f, "This is an auto-generated Purchase Order based on online tender decision."),
        Line(147f, 312f, "With reference to your Bid Id No.18514776 dated 16/06/25 against this office Tender No.53255358"),
        Line(147f, 331f, "opened on 17/06/25, please deliver to the Consignee(s) mentioned below, the under mentioned articles"),
        Line(146f, 412f, "Total Order Value: Rs.1,45,376.00 (Rupees One Lakh Forty-Five Thousand Three Hundred Seventy-Six"),
        Line(146f, 431f, "only)"),
        Line(144f, 498f, "PL No :"),
        Line(249f, 497f, "Item Qty : 16 Nos."),
        Line(492f, 491f, "Inspection agency : Consignee"),
        Line(143f, 517f, "332101240042"),
        Line(143f, 538f, "Description : Arrangement for Piping of Moisture Separator and auto-drain Valve M.S Flat bar without"),
        Line(143f, 557f, "any leakage in ICF 3-Phase Alstom rake. As per attached \"Annexure\". MAKE- OWN MADE"),
        Line(142f, 576f, "(Warranty Period : Upto 12 months from the date of delivery.)"),
        Line(142f, 598f, "Basic Rate: Rs. 7,700.00 (Rupees Seven Thousand Seven Hundred only)"),
        Line(427f, 619f, "DELIVERY SCHEDULE"),
        Line(194f, 644f, "Consignee"),
        Line(330f, 633f, "PO"),
        Line(330f, 653f, "Sr."),
        Line(368f, 654f, "Commence"),
        Line(464f, 652f, "Complete"),
        Line(573f, 640f, "Ordered"),
        Line(600f, 660f, "Qty."),
        Line(637f, 636f, "S.Tax/VAT"),
        Line(141f, 691f, "OS/MEMU/CNB"),
        Line(328f, 698f, "001"),
        Line(466f, 686f, "19/07/25"),
        Line(565f, 685f, "16.000"),
        Line(645f, 683f, "GST @"),
        Line(652f, 703f, "18 %"),
        Line(140f, 732f, "Other Terms and Conditions"),
        Line(141f, 757f, "1 FOR Destination"),
        Line(141f, 806f, "3 Payment Terms i) 95% payment against inspection certificate and proof of dispatch/ delivery to"),
        Line(141f, 893f, "4 Security Money N/A"),
        Line(570f, 974f, "Digitally Signed by RAMESH KUMAR"),
        Line(684f, 994f, "SHARMA, AMM"),
        Line(644f, 1035f, "for Dy.CMM/GSD/CNB/NCR"),
        Line(472f, 1196f, "Page 1/3")
    )

    /** One OCR line with its full bounding box; words are spread evenly across it. */
    private fun line(left: Int, top: Int, right: Int, bottom: Int, text: String): List<OcrWord> {
        val charWidth = (right - left).toFloat() / text.length
        var x = left.toFloat()
        return text.split(" ").map { word ->
            val width = word.length * charWidth
            OcrWord(word, OcrBox(x, top.toFloat(), x + width, bottom.toFloat()), 0.85f)
                .also { x += width + charWidth }
        }
    }

    /**
     * What ML Kit returned for the photographed sample on a real phone,
     * including its mistakes: "From.", "Rs.l,45,376.00" and an address line
     * that runs across two columns. Personal details are replaced.
     */
    fun railwayPageFromPhone() = OcrPage(
        1,
        listOf(
            line(325, 225, 975, 252, "P.O.No.: 53255358100368 dated 19-jUN-25"),
            line(327, 279, 361, 301, "To,"),
            line(322, 317, 672, 340, "SKG PRODUCTS-KANPUR"),
            line(320, 394, 709, 419, "Uttar Pradesh, India, 208003"),
            line(331, 428, 540, 455, "( vcode::59903 )"),
            line(321, 346, 1195, 382, "85/67 JHAKAR KATI,KANPUR. KANPUR. North Central Railway"),
            line(327, 468, 621, 502, "( Industry type : MSE)"),
            line(326, 505, 783, 538, "Ph.: 05120000001,919000000001"),
            line(315, 600, 1337, 632, "This is an auto-generated Purchase Order based on online tender decision."),
            line(314, 647, 1741, 681, "With reference to your Bid ld No.185147 76 dated 16/06/25 against this office Tender No.53255358"),
            line(326, 1051, 421, 1079, "PL No:"),
            line(308, 1091, 513, 1119, "332101240042"),
            line(534, 1048, 804, 1076, "Item Qty : 16 Nos."),
            line(417, 1367, 562, 1395, "Consignee"),
            line(302, 1464, 506, 1494, "OS/MEMU/CNB"),
            line(904, 274, 976, 296, "From."),
            line(904, 311, 1451, 337, "office of Dy. CMM, General Stores Depot.,"),
            line(322, 862, 1762, 895, "Total Order Value: Rs.l,45,376.00 (Rupees One Lakh Forty-Five Thousand Three Hundred Seventy-Six"),
            line(711, 1342, 746, 1364, "PO"),
            line(712, 1386, 740, 1407, "Sr."),
            line(302, 1557, 749, 1587, "Other Terms and Conditions"),
            line(905, 387, 1360, 412, "Near Tat Mill Chauraha, G.T. Road"),
            line(905, 429, 1000, 454, "Kanpur"),
            line(906, 465, 1005, 488, "208004"),
            line(703, 1484, 751, 1505, "001"),
            line(1091, 185, 1480, 207, "NORTH CENTRAL RAILWAY"),
            line(1045, 226, 1525, 251, "PURCHASE ORDER (NON-STOCK)"),
            line(905, 500, 1140, 527, "Ph.:05120000002"),
            line(306, 1269, 1334, 1300, "Basic Rate: Rs. 7,700.00 (Rupees Seven Thousand Seven Hundred only)"),
            line(905, 543, 1373, 570, "Website: https:/www.ireps.gov.inl"),
            line(308, 1137, 1775, 1169, "Description : Arrangement for Piping of Moisture Separator and auto-drain Valve M.S Flat bar without"),
            line(306, 1184, 1543, 1211, "any leakage in ICF 3-Phase Alstom rake. As per attached \"Annexure\". MAKE- OWN MADE"),
            line(308, 1220, 1202, 1253, "(Warranty Period: Upto 12 months from the date of delivery.)"),
            line(789, 1389, 945, 1410, "Commence"),
            line(1500, 278, 1647, 310, "Signature"),
            line(1501, 307, 1681, 344, "Not Verified"),
            line(997, 1382, 1127, 1411, "Complete"),
            line(1005, 1457, 1125, 1481, "19/07/25"),
            line(1212, 1450, 1303, 1475, "16.000"),
            line(1229, 1348, 1505, 1386, "Ordered| S.Tax/VAT"),
            line(1306, 1398, 1343, 1428, "Qty."),
            line(1386, 1451, 1472, 1476, "GST @"),
            line(1400, 1492, 1466, 1514, "18 %"),
            line(1011, 2546, 1118, 2581, "Page 1/3")
        )
    )
}
