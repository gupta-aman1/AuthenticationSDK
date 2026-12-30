package com.example.jmd.features.poscan.extraction

import java.util.Locale

/** Reads "Rupees One Lakh Forty-Five Thousand ... only", which POs print beside a figure. */
object AmountInWords {

    private val UNITS = listOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"
    ).withIndex().associate { (value, word) -> word to value.toLong() }

    private val TENS = listOf("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
        .withIndex().associate { (index, word) -> word to (index + 2) * 10L }

    private val SCALES = mapOf(
        "thousand" to 1_000L, "lakh" to 100_000L, "lakhs" to 100_000L, "lac" to 100_000L, "lacs" to 100_000L,
        "crore" to 10_000_000L, "crores" to 10_000_000L
    )

    private val AMOUNT = Regex("""\bRupees\b(.*?)\bonly\b""", RegexOption.IGNORE_CASE)

    /** Null unless every word is understood, so a misread word is never taken as a disagreement. */
    fun parse(text: String): Double? {

        val words = AMOUNT.find(text)?.groupValues?.get(1)?.lowercase(Locale.ENGLISH)
            ?.split(Regex("[^a-z0-9]+"))
            ?.filter { it.isNotEmpty() && it != "and" }
            ?.takeIf { it.isNotEmpty() } ?: return null

        var total = 0L
        var group = 0L

        for (word in words) {
            when (word) {
                in UNITS -> group += UNITS.getValue(word)
                in TENS -> group += TENS.getValue(word)
                "hundred" -> group *= 100
                in SCALES -> {
                    total += group * SCALES.getValue(word)
                    group = 0
                }
                // Includes "paise": figures with paise are left to the other checks.
                else -> return null
            }
        }

        return (total + group).toDouble().takeIf { it > 0 }
    }
}
