package com.example.jmd.features.invoice.domain.repository

/**
 * Works out the next invoice number from the format of the previous one, so
 * the prefix, suffix, padding and year always come from the user's own bills.
 *
 * The last group of digits that is not a year is the sequence:
 * INV-2026-0045 -> INV-2026-0046, INV/045/26-27 -> INV/046/26-27.
 */
object InvoiceNumberGenerator {

    /** Used only until the first bill is saved; after that the saved format is followed. */
    const val FIRST_INVOICE_NUMBER = "INV-001"

    private const val MAX_YEARS_BACK = 5

    private val digits = Regex("\\d+")

    /** Digit groups that name a year: one for "2026", two for "26-27" or "2026-27". */
    private class YearToken(val groups: List<IntRange>, val startYear: Int)

    /**
     * @param financialYearStart 2026 for FY 26-27. If [previous] carries an older
     * year, the year moves forward and the sequence restarts at 1.
     */
    fun next(previous: String?, financialYearStart: Int): String {

        val groups = digits.findAll(previous.orEmpty()).map { it.range }.toList()

        if (previous == null || groups.isEmpty()) return FIRST_INVOICE_NUMBER

        val year = findYear(previous, groups, financialYearStart)
        val sequence = groups.last { year == null || it !in year.groups }
        val sequenceText = previous.substring(sequence)

        if (year == null || year.startYear >= financialYearStart) {
            val next = (sequenceText.toBigInteger() + 1.toBigInteger()).toString()
            return previous.replaceRange(sequence, next.padStart(sequenceText.length, '0'))
        }

        // Every replacement keeps its length, so the other ranges stay valid
        val restarted = previous.replaceRange(sequence, "1".padStart(sequenceText.length, '0'))

        return year.groups.foldIndexed(restarted) { offset, number, range ->
            val newYear = (financialYearStart + offset).toString()
            number.replaceRange(range, newYear.takeLast(range.count()))
        }
    }

    /** Null when there is no year, or when nothing but the year would be left as sequence. */
    private fun findYear(
        number: String,
        groups: List<IntRange>,
        financialYearStart: Int
    ): YearToken? {

        // Digits outside this window (e.g. "01-02") are ordinary numbers, not years
        val plausible = financialYearStart - MAX_YEARS_BACK..financialYearStart + 1

        fun separatorOf(token: YearToken) = number[token.groups.first().last + 1]

        val financialYear = groups.zipWithNext()
            .mapNotNull { (first, second) ->

                val start = number.substring(first).asYear() ?: return@mapNotNull null
                val end = number.substring(second).asYear()
                val separator = number.substring(first.last + 1, second.first)

                YearToken(listOf(first, second), start).takeIf {
                    separator in listOf("-", "/", "_") &&
                            start in plausible &&
                            end == start + 1 &&
                            second.count() <= first.count()
                }
            }
            // "24/25-26": the dashed pair is the year, the slash only separates
            .sortedWith(
                compareByDescending<YearToken> { separatorOf(it) == '-' }
                    .thenByDescending { it.startYear == financialYearStart }
            )
            .firstOrNull()

        if (financialYear != null && groups.size > 2) return financialYear

        if (groups.size < 2) return null

        return groups
            .firstOrNull { it.count() == 4 && number.substring(it).toInt() in plausible }
            ?.let { YearToken(listOf(it), number.substring(it).toInt()) }
    }

    private fun String.asYear(): Int? = when (length) {
        2 -> 2000 + toInt()
        4 -> toInt()
        else -> null
    }
}
