package com.example.jmd.features.poscan.extraction

import java.math.BigDecimal
import java.util.Locale

/** Parsing of the value formats found on Indian purchase orders. */
object PoValues {

    const val DATE =
        """(?:\d{4}[-./]\d{1,2}[-./]\d{1,2}|\d{1,2}\s?[-./]\s?\d{1,2}\s?[-./]\s?\d{2,4}|\d{1,2}[-./\s]?[A-Za-z]{3,9}[-./,\s]{0,2}\d{2,4})"""

    const val NUMBER = """\d[\d,]*(?:\.\d+)?"""

    /**
     * Also accepts damage OCR often does to a figure: l, I, | or O for a digit,
     * a dot for a comma ("7.700.00") and a stray gap ("1,45,3 76.00").
     * [isUnclear] reports all of these, so that such a value is always flagged.
     */
    const val MONEY =
        """(?:(?:Rs|INR)\b\.?|₹)?\s*[:.\-]*\s*((?:\d|[lI|](?=[\d,]))(?:[\dlI|]{0,2},[\d,lI|O]*\s[\d,]{1,7}\.\d{2}\b|[\d,lI|O]*(?:\.[\dO]+)*))"""

    val GSTIN = Regex("""\b\d{2}[A-Z]{5}\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]\b""")

    private val CURRENCY = Regex("""(?i)rs\.?|inr|₹|/-""")

    private const val MIN_PO_DIGITS = 3
    private val COLON_READ_AS_ONE = Regex("""^1\s(?=\S{8})""")
    private val INSIDE_DIGITS = Regex("""\d[A-Za-z]{1,2}\d""")

    /** 1,45,376 or 145,376 */
    private val GROUPED = Regex("""\d{1,2}(?:,\d{2})*,\d{3}|\d{1,3}(?:,\d{3})+""")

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

    /** Reads a figure as OCR left it. Callers must flag the result when [isUnclear] is true. */
    fun amount(text: String): Double? {
        val parts = repairDigits(text.replace(CURRENCY, "")).split('.')
        // Only the last dot can be the decimal point.
        return number(if (parts.size > 2) parts.dropLast(1).joinToString("") + "." + parts.last() else parts.joinToString("."))
    }

    fun isUnclear(text: String): Boolean {
        val figure = text.replace(CURRENCY, "").trim(' ', ',', '.')
        if (amount(figure) == null) return false
        return hasLookalikes(figure) || figure.count { it == '.' } > 1 || figure.any(Char::isWhitespace) ||
                (',' in figure && !GROUPED.matches(figure.substringBefore('.')))
    }

    /** Letters OCR confuses with a digit, for numbers that are known to have no letters. */
    private val LOOKALIKES = mapOf(
        'O' to '0', 'o' to '0', 'I' to '1', 'l' to '1', '|' to '1', 'S' to '5', 's' to '5',
        'B' to '8', 'Z' to '2', 'z' to '2'
    )

    /** The start of a PO number, and any further groups when OCR split it at a gap. */
    const val PO_NUMBER = """(?=\S*\d)\S+(?:\s(?=[A-Z|]*\d)[\dOISBZL|]{2,}(?=[\s,.;)]|$))*"""

    /**
     * A PO number never contains letters. Digits are kept exactly as printed,
     * with leading zeros. Null when any character cannot stand for a digit:
     * leaving part of the number out would give a wrong number.
     * Callers must flag the result when it differs from the text.
     */
    fun poNumber(text: String): String? = text.replace(COLON_READ_AS_ONE, "").trimEnd('.', ',', ';', ':', ')')
        .filterNot(Char::isWhitespace)
        .map { if (it in '0'..'9') it else LOOKALIKES[it] ?: return null }
        .joinToString("")
        .takeIf { it.length >= MIN_PO_DIGITS }

    /** A letter inside a long number, as in "S3255358100368", is probably a misread digit. */
    fun looksMisread(code: String): Boolean {
        val letters = code.filter(Char::isLetter)
        return code.count(Char::isDigit) >= 6 && letters.length in 1..2 && code.all(Char::isLetterOrDigit) &&
                (letters.all { it in "SsOoIlBZz" } || INSIDE_DIGITS.containsMatchIn(code))
    }

    /** Handles Indian grouping (1,45,376.00), currency prefixes and a trailing "/-". */
    fun number(text: String): Double? = text
        .replace(CURRENCY, "")
        .replace(Regex("""\s"""), "")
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
