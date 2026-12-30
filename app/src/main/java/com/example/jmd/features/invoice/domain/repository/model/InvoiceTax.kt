package com.example.jmd.features.invoice.domain.repository.model

import java.math.BigDecimal
import java.math.RoundingMode

/** GST and final amount of a bill. The form, the database and the printed bill all use this. */
data class InvoiceTax(
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val roundOffAmount: Double,
    val total: Double
) {
    val tax: Double get() = (cgst + sgst + igst).roundTo2()

    companion object {

        const val CGST_SGST = "CGST_SGST"
        const val IGST = "IGST"

        /** GST rates a bill can have. */
        val SLABS = listOf(5, 12, 18, 28)

        private const val HOME_STATE_CODE = "09"

        fun typeFor(buyerStateId: String): String =
            if (buyerStateId == HOME_STATE_CODE) CGST_SGST else IGST

        /** CGST and SGST are printed separately, so each is rounded to the paisa on its own. */
        fun calculate(
            taxableValue: Double,
            taxSlab: Int,
            taxType: String,
            isRoundOffEnabled: Boolean
        ): InvoiceTax {

            val half = if (taxType == CGST_SGST) {
                (taxableValue * (taxSlab / 2.0 / 100.0)).roundTo2()
            } else 0.0

            val igst = if (taxType == IGST) {
                (taxableValue * (taxSlab / 100.0)).roundTo2()
            } else 0.0

            val beforeRoundOff = (taxableValue + half + half + igst).roundTo2()

            val total = if (isRoundOffEnabled) {
                Math.round(beforeRoundOff).toDouble()
            } else {
                beforeRoundOff
            }

            return InvoiceTax(half, half, igst, total - beforeRoundOff, total)
        }

        private fun Double.roundTo2(): Double =
            BigDecimal(this).setScale(2, RoundingMode.HALF_UP).toDouble()
    }
}
