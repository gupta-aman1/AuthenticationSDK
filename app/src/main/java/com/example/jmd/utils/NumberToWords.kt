package com.example.jmd.utils

import kotlin.math.roundToInt

object NumberToWords {

    private val units = arrayOf(
        "", "ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX",
        "SEVEN", "EIGHT", "NINE", "TEN", "ELEVEN", "TWELVE",
        "THIRTEEN", "FOURTEEN", "FIFTEEN", "SIXTEEN",
        "SEVENTEEN", "EIGHTEEN", "NINETEEN"
    )

    private val tens = arrayOf(
        "", "", "TWENTY", "THIRTY", "FORTY",
        "FIFTY", "SIXTY", "SEVENTY", "EIGHTY", "NINETY"
    )

    /*fun convert(amount: Double): String {
        val rupees = amount.toInt()
        val paise = ((amount - rupees) * 100).toInt()

        val rupeesPart = if (rupees == 0) "ZERO" else convertNumber(rupees)
        val paisePart = if (paise == 0) "" else " AND ${convertNumber(paise)} PAISE"

        return "$rupeesPart$paisePart ONLY"
    }*/

    fun convert(amount: Double): String {
        val rupees = amount.toInt()
        val paise = ((amount - rupees) * 100).toInt()

        val rupeesPart = if (rupees == 0) "ZERO" else convertNumber(rupees)
        val paisePart = if (paise == 0) {
            " AND ZERO PAISE"
        } else {
            " AND ${convertNumber(paise)} PAISE"
        }

        return "$rupeesPart$paisePart ONLY"
    }

    private fun convertNumber(number: Int): String {
        var num = number
        var result = ""

        if (num >= 10000000) {
            result += convertNumber(num / 10000000) + " CRORE "
            num %= 10000000
        }

        if (num >= 100000) {
            result += convertNumber(num / 100000) + " LAKH "
            num %= 100000
        }

        if (num >= 1000) {
            result += convertNumber(num / 1000) + " THOUSAND "
            num %= 1000
        }

        if (num >= 100) {
            result += convertNumber(num / 100) + " HUNDRED "
            num %= 100
        }

        if (num > 0) {
            if (num < 20) {
                result += units[num]
            } else {
                result += tens[num / 10]
                if (num % 10 > 0) {
                    result += " " + units[num % 10]
                }
            }
        }

        return result.trim()
    }
}