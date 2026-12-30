package com.example.jmd.features.poscan.extraction

import java.math.BigDecimal
import java.util.Locale

/** Parsing of the value formats found on Indian purchase orders. */
object PoValues {

    const val DATE =
        """(?:\d{4}[-./]\d{1,2}[-./]\d{1,2}|\d{1,2}\s?[-./]\s?\d{1,2}\s?[-./]\s?\d{2,4}|\d{1,2}[-./\s]?[A-Za-z]{3,9}[-./,\s]{0,2}\d{2,4})"""

    const val NUMBER = """\d[\d,]*(?:\.\d+)?"""

    /** Also accepts l, I, | and O inside a figure: OCR often confuses them with 1 and 0. */
    const val MONEY =
        """(?:(?:Rs|INR)\b\.?|₹)?\s*[:.\-]*\s*((?:\d|[lI|](?=[\d,]))[\d,lI|O]*(?:\.[\dO]+)?)"""

    val GSTIN = Regex("""\b\d{2}[A-Z]{5}\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]\b""")

    private const val GSTIN_ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"

    private val MONTHS = listOf(
        "jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"
    )

    private val UNITS = mapOf(
        "NOS" to "NOS", "NO" to "NOS", "NUMBER" to "NOS", "NUMBERS" to "NOS",
        "EA" to "EACH", "EACH" to "EACH",
        "PC" to "PCS", "PCS" to "PCS", "PIECE" to "PCS", "PIECES" to "PCS",
        "SET" to "SET", "SETS" to "SET", "PAIR" to "PAIR", "PAIRS" to "PAIR",
        "KG" to "KG", "KGS" to "KG", "KILOGRAM" to "KG", "GM" to "GM", "GMS" to "GM",
        "MT" to "MT", "TON" to "TON", "TONNE" to "TON", "TONNES" to "TON",
        "MTR" to "MTR", "MTRS" to "MTR", "METER" to "MTR", "METERS" to "MTR",
        "METRE" to "MTR", "METRES" to "MTR",
        "SQM" to "SQM", "CUM" to "CUM", "FT" to "FT", "FEET" to "FT",
        "LTR" to "LTR", "LTRS" to "LTR", "LITRE" to "LTR", "LITRES" to "LTR",
        "BOX" to "BOX", "BOXES" to "BOX", "PKT" to "PKT", "ROLL" to "ROLL", "ROLLS" to "ROLL",
        "LOT" to "LOT", "JOB" to "JOB", "BAG" to "BAG", "BAGS" to "BAG"
    )

    /** Null when the text is not a unit we know; units are never guessed. */
    fun unit(text: String): String? =
        UNITS[text.trim().trim('.', ',').uppercase(Locale.ENGLISH)]

    /** Turns letters that OCR confuses with digits back into digits. Callers must flag the result. */
    fun repairDigits(text: String): String = text
        .replace(Regex("[lI|]"), "1")
        .replace(Regex("[oO]"), "0")

    fun hasLookalikes(text: String): Boolean =
        text.any(Char::isDigit) && text.any { it in "lI|oO" } && number(repairDigits(text)) != null

    /** Handles Indian grouping (1,45,376.00), currency prefixes and a trailing "/-". */
    fun number(text: String): Double? = text
        .replace(Regex("""(?i)rs\.?|inr|₹|/-|\s"""), "")
        .replace(",", "")
        .takeIf { it.matches(Regex("""\d+(\.\d+)?""")) }
        ?.toDoubleOrNull()

    /**
     * Converts any supported date to the "d/M/yyyy" form the invoice date
     * picker stores. Day-first is assumed, as on Indian documents.
     */
    fun date(text: String): String? {

        val clean = text.trim()

        Regex("""^(\d{4})[-./](\d{1,2})[-./](\d{1,2})$""").find(clean)?.let {
            val (y, m, d) = it.destructured
            return buildDate(d.toInt(), m.toInt(), y)
        }

        Regex("""^(\d{1,2})\s?[-./]\s?(\d{1,2})\s?[-./]\s?(\d{4}|\d{2})$""").find(clean)?.let {
            val (d, m, y) = it.destructured
            return buildDate(d.toInt(), m.toInt(), y)
        }

        Regex("""^(\d{1,2})[-./\s]?([A-Za-z]{3,9})[-./,\s]{0,2}(\d{4}|\d{2})$""").find(clean)?.let {
            val (d, name, y) = it.destructured
            val month = MONTHS.indexOf(name.take(3).lowercase(Locale.ENGLISH)) + 1
            return buildDate(d.toInt(), month, y)
        }

        return null
    }

    private fun buildDate(day: Int, month: Int, yearText: String): String? {

        val year = yearText.toInt().let { if (yearText.length == 2) 2000 + it else it }

        if (month !in 1..12 || year !in 2000..2099) return null

        val daysInMonth = when (month) {
            2 -> if (year % 4 == 0) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }

        return if (day in 1..daysInMonth) "$day/$month/$year" else null
    }

    /** Verifies the GSTIN check digit, which catches most single-character OCR errors. */
    fun isValidGstin(gstin: String): Boolean {

        if (!GSTIN.matches(gstin)) return false

        val sum = gstin.take(14).mapIndexed { index, char ->
            val product = GSTIN_ALPHABET.indexOf(char) * if (index % 2 == 0) 1 else 2
            product / 36 + product % 36
        }.sum()

        return GSTIN_ALPHABET[(36 - sum % 36) % 36] == gstin[14]
    }

    fun plain(value: Double): String =
        BigDecimal(value.toString()).stripTrailingZeros().toPlainString()
}
