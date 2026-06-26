package com.example.jmd.features.invoice

import android.content.Context
import com.example.jmd.features.invoice.domain.repository.model.InvoiceRequest
import com.example.jmd.utils.DateFormatter
import com.example.jmd.utils.NumberToWords
import java.math.BigDecimal
import java.math.RoundingMode

class GuaranteeHtmlGenerator {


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
        <td style="width:5%;border-left:1px solid black;border-right:1px solid black;text-align:center; vertical-align:middle;"><b>${item.quantity} ${item.unit}</b></td>
        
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


        val cgst = if (request.taxType == "CGST_SGST") (subTotal * 0.025).roundTo2() else 0.0
        val sgst = if (request.taxType == "CGST_SGST") (subTotal * 0.025).roundTo2() else 0.0
        val igst = if (request.taxType == "IGST") (subTotal * 0.05).roundTo2() else 0.0

        val final = (subTotal + cgst + sgst + igst).roundTo2()

            val refPrefix = "JMD/L/${request.invoiceNo}/${DateFormatter.getCurrentFinancialYear()}"
        // ✅ PLACEHOLDER MAP (MATCHED WITH TEMPLATE)
        val placeholders = mapOf(
            "{{invoice_no}}" to request.invoiceNo,
            "{{invoice_date}}" to request.invoiceDate,
            "{{reference_no}}" to refPrefix,
            "{{certificate_date}}" to request.invoiceDate,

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

            "{{total}}" to subTotal.toString(),
            "{{AMT_IN_WORDS}}" to NumberToWords.convert(final),
            "{{cgst}}" to cgst.toString(),
            "{{sgst}}" to sgst.toString(),
            "{{igst}}" to igst.toString(),

            // 🔥 TEMPLATE MATCH
            "CGST_AMT" to cgst.toString(),
            "SGST_AMT" to sgst.toString(),
            "AMT_AFTER_TAX" to final.toString(),

            )

        // ✅ REPLACE
        html = html.replaceAll(placeholders)

        // ✅ ITEMS INSERT
        html = html.replace("{{items}}", itemsHtml)
        html = html.replace("{{empty_rows}}", emptyRows)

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
            context.assets.open("guarantee_template.html")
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