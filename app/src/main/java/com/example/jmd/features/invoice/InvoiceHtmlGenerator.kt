package com.example.jmd.features.invoice

import android.content.Context
import com.example.jmd.features.invoice.domain.repository.model.InvoiceRequest
import com.example.jmd.utils.NumberFormatter
import com.example.jmd.utils.NumberToWords
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.round
import kotlin.math.roundToInt


class InvoiceHtmlGenerator {

    fun generate(context: Context, request: InvoiceRequest): String {

        println("BUYER NAME = ${request.buyer.name}")
        println("FULL REQUEST = $request")
        var html = loadHTMLFromAssets(context)

        // ✅ ITEMS TABLE
        val itemsHtml = request.items.mapIndexed { index, item ->

            val amount = item.quantity * item.rate

            """
            <tr>
                    <td style="width:7%;border-left:1px solid black;border-right:1px solid black;">${index + 1}</td>
                      <td style="width:65%;border-left:1px solid black;border-right:1px solid black;">${item.description}</td>
        <td style="width:5%;border-left:1px solid black;border-right:1px solid black;"><b>${item.hsnCode}</b></td>
        <td style="width:5%;border-left:1px solid black;border-right:1px solid black;"><b>${NumberFormatter.formatQuantity(item.quantity)}</b></td>
        <td style="width:5%;border-left:1px solid black;border-right:1px solid black;"><b>${item.unit}</b></td>
        <td style="width:5%;border-left:1px solid black;border-right:1px solid black;"><b>${NumberFormatter.formatRate(item.rate)}</b></td>
        <td style="width:8%;border-left:1px solid black;border-right:1px solid black;"><b>${"%.2f".format(amount)}</b></td>
        
            </tr>
            """.trimIndent()

        }.joinToString("")

        val rowHeightPx = 45   // ek row approx height
        val tableAvailableHeightPx = 500   // trial se set karo (A4 ke hisaab se)

        val maxRows = tableAvailableHeightPx / rowHeightPx

        val currentRows = request.items.size
        val emptyRowsCount = (maxRows - currentRows).coerceAtLeast(0)

        val emptyRows = (1..emptyRowsCount).joinToString("") {
            """
    <tr style="height:${rowHeightPx}px;">
        <td style="border-left:1px solid black;border-right:1px solid black;"></td>
        <td style="border-right:1px solid black;"></td>
        <td style="border-right:1px solid black;"></td>
        <td style="border-right:1px solid black;"></td>
        <td style="border-right:1px solid black;"></td>
        <td style="border-right:1px solid black;"></td>
        <td style="border-right:1px solid black;"></td>
    </tr>
    """.trimIndent()
        }

        // ✅ CALCULATIONS
        val subTotal = request.items.sumOf { it.quantity * it.rate }

        /*val cgst = if (request.taxType == "CGST_SGST") subTotal * 0.025 else 0.0
        val sgst = if (request.taxType == "CGST_SGST") subTotal * 0.025 else 0.0
        val igst = if (request.taxType == "IGST") subTotal * 0.05 else 0.0

        val final = subTotal + cgst + sgst + igst*/

        val selectedTaxSlab = request.taxSlab.toDouble()

        val halfTax = selectedTaxSlab / 2.0

        val cgst = if (request.taxType == "CGST_SGST") {
            (subTotal * (halfTax / 100.0)).roundTo2()
        } else 0.0

        val sgst = if (request.taxType == "CGST_SGST") {
            (subTotal * (halfTax / 100.0)).roundTo2()
        } else 0.0

        val igst = if (request.taxType == "IGST") {
            (subTotal * (selectedTaxSlab / 100.0)).roundTo2()
        } else 0.0

        val taxRows = buildString {

            if (request.taxType == "CGST_SGST") {

                append("""
            <tr>
                <td style="border-right:1px solid black;border-left:1px solid black;"></td>

                <td style="border-right:1px solid black;text-align:right;">
                    <b><i>CGST @ ${halfTax.toInt()} %</i></b>
                </td>

                <td style="border-right:1px solid black;"></td>
                <td style="border-right:1px solid black;"></td>
                <td style="border-right:1px solid black;"></td>

                <td style="text-align:left;border-right:1px solid black;">
                    <b><i>${halfTax.toInt()} %</i></b>
                </td>

                <td style="border-right:1px solid black;">
                    <b>${"%.2f".format(cgst)}</b>
                </td>
            </tr>
        """.trimIndent())

                append("""
            <tr>
                <td style="border-right:1px solid black;border-left:1px solid black;"></td>

                <td style="border-right:1px solid black;text-align:right;">
                    <b><i>SGST @ ${halfTax.toInt()} %</i></b>
                </td>

                <td style="border-right:1px solid black;"></td>
                <td style="border-right:1px solid black;"></td>
                <td style="border-right:1px solid black;"></td>

                <td style="text-align:left;border-right:1px solid black;">
                    <b><i>${halfTax.toInt()} %</i></b>
                </td>

                <td style="border-right:1px solid black;">
                    <b>${"%.2f".format(sgst)}</b>
                </td>
            </tr>
        """.trimIndent())
            }

            if (request.taxType == "IGST") {

                append("""
            <tr>
                <td style="border-right:1px solid black;border-left:1px solid black;"></td>

                <td style="border-right:1px solid black;text-align:right;">
                    <b><i>IGST @ ${selectedTaxSlab.toInt()} %</i></b>
                </td>

                <td style="border-right:1px solid black;"></td>
                <td style="border-right:1px solid black;"></td>
                <td style="border-right:1px solid black;"></td>

                <td style="text-align:left;border-right:1px solid black;">
                    <b><i>$selectedTaxSlab %</i></b>
                </td>

                <td style="border-right:1px solid black;">
                     <b>${"%.2f".format(igst)}</b>
                </td>
            </tr>
        """.trimIndent())
            }
        }

        println("CGST NAME = ${request.taxSlab.toString()}")


        val totalBeforeRoundOff = (subTotal + cgst + sgst + igst).roundTo2()
        val finalTotal = if (request.isRoundOffEnabled) {
            Math.round(totalBeforeRoundOff).toDouble()
        } else {
            totalBeforeRoundOff
        }
        val roundOffValue = finalTotal - totalBeforeRoundOff

        val finalFormatted = String.format("%.2f", finalTotal)

        val roundOffRow = if (request.isRoundOffEnabled && Math.abs(roundOffValue) > 0.001) {
            """
            <tr>
                <td style="border-right:1px solid black;border-left:1px solid black;"></td>

                <td style="border-right:1px solid black;text-align:right;">
                    <b><i>Round Off</i></b>
                </td>

                <td style="border-right:1px solid black;"></td>
                <td style="border-right:1px solid black;"></td>
                <td style="border-right:1px solid black;"></td>

                <td style="text-align:left;border-right:1px solid black;">
                </td>

                <td style="border-right:1px solid black;">
                    <b>${"%.2f".format(roundOffValue)}</b>
                </td>
            </tr>
        """.trimIndent()
        } else ""

        // ✅ PLACEHOLDER MAP (MATCHED WITH TEMPLATE)
        val placeholders = mapOf(
            "{{invoice_no}}" to request.invoiceNo,
            "{{invoice_date}}" to request.invoiceDate,
            "{{tax_type}}" to request.taxType,
            "{{tax_slab}}" to request.taxSlab.toString(),

            "{{buyer_name}}" to request.buyer.name,
            "{{buyer_address}}" to request.buyer.address,
            "{{buyer_gstin}}" to request.buyer.gstin,
            "{{buyer_state}}" to request.buyer.state,
            "{{buyer_state_code}}" to request.buyer.stateId,

            "{{consignee_name}}" to request.consignee.name,
            "{{consignee_address}}" to request.consignee.address,
            "{{consignee_gstin}}" to request.consignee.gstin,
            "{{consignee_state}}" to request.consignee.state,
            "{{consignee_state_code}}" to request.consignee.stateId,

            "{{po_no}}" to request.purchaseOrderNo,
            "{{po_date}}" to request.purchaseOrderDate,

            // 🔥 FIXED KEYS (IMPORTANT)
            "{{challan_no}}" to request.deliveryChallanNo,
            "{{challan_date}}" to request.deliveryChallanDate,
            "{{transport}}" to request.transportation,
            "{{weight}}" to request.weightApprox,

            "{{total}}" to "%.2f".format(subTotal),
            "{{AMT_IN_WORDS}}" to NumberToWords.convert(finalTotal),
            "{{cgst}}" to "%.2f".format(cgst),
            "{{sgst}}" to "%.2f".format(sgst),
            "{{igst}}" to "%.2f".format(igst),

            // 🔥 TEMPLATE MATCH
            "CGST_AMT" to "%.2f".format(cgst),
            "SGST_AMT" to "%.2f".format(sgst),
            "AMT_AFTER_TAX" to finalFormatted,

        )

        // ✅ REPLACE
        html = html.replaceAll(placeholders)

        // ✅ ITEMS INSERT
        html = html.replace("{{items}}", itemsHtml)
        html = html.replace("{{empty_rows}}", emptyRows)
        html = html.replace("{{tax_rows}}", taxRows + roundOffRow)

        return html
    }

    private fun String.replaceAll(map: Map<String, String>): String {
        var result = this
        map.forEach { (key, value) ->
            result = result.replace(key, value)
        }
        return result
    }

    private fun loadHTMLFromAssets(context: Context): String {
        return try {
            context.assets.open("invoice_template.html")
                .bufferedReader()
                .use { it.readText() }
        } catch (e: Exception) {
            ""
        }
    }
    fun Double.roundTo2(): Double {
        return BigDecimal(this).setScale(2, RoundingMode.HALF_UP).toDouble()
    }
}