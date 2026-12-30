package com.example.jmd.features.poscan

import com.example.jmd.features.poscan.extraction.PoValues
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PoValuesTest {

    @Test
    fun `dates become the invoice date format`() {
        mapOf(
            "19-JUN-25" to "19/6/2025",
            "19/07/25" to "19/7/2025",
            "05.11.2025" to "5/11/2025",
            "2025.06.19" to "19/6/2025",
            "3 March 2026" to "3/3/2026"
        ).forEach { (input, expected) -> assertThat(PoValues.date(input)).isEqualTo(expected) }
    }

    @Test
    fun `impossible dates are rejected`() {
        listOf("31/02/2025", "10/13/2025", "19-XYZ-25", "")
            .forEach { assertThat(PoValues.date(it)).isNull() }
    }

    @Test
    fun `Indian amounts are parsed`() {
        assertThat(PoValues.number("Rs. 1,45,376.00")).isEqualTo(145376.0)
        assertThat(PoValues.number("₹7,700/-")).isEqualTo(7700.0)
        assertThat(PoValues.number("7O0")).isNull()
    }

    @Test
    fun `GSTIN check digit catches a misread character`() {
        assertThat(PoValues.isValidGstin("09AZWPG3298F1ZQ")).isTrue()
        assertThat(PoValues.isValidGstin("09AZWPG3293F1ZQ")).isFalse()
    }
}
