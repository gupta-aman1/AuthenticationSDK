package com.example.jmd.features.invoice

import com.example.jmd.features.invoice.domain.repository.InvoiceNumberGenerator
import org.junit.Assert.assertEquals
import org.junit.Test

class InvoiceNumberGeneratorTest {

    private fun assertNext(expected: String, previous: String?, financialYearStart: Int = 2026) =
        assertEquals(expected, InvoiceNumberGenerator.next(previous, financialYearStart))

    @Test
    fun `first invoice uses the app's default number`() {
        assertNext("INV-001", null)
        assertNext("INV-001", "DRAFT")
    }

    @Test
    fun `prefix suffix and padding are preserved`() {
        assertNext("INV-002", "INV-001")
        assertNext("INV-1000", "INV-999")
        assertNext("102", "101")
        assertNext("INV-0046/A", "INV-0045/A")
        assertNext("INV-123456789012345678901", "INV-123456789012345678900")
    }

    @Test
    fun `the year is not mistaken for the sequence`() {
        assertNext("INV-2026-0046", "INV-2026-0045")
        assertNext("0046/2026", "0045/2026")
        assertNext("INV/046/26-27", "INV/045/26-27")
        assertNext("INV/2026-27/046", "INV/2026-27/045")
        assertNext("INV/2026-2027/9", "INV/2026-2027/8")
        assertNext("26/26-27", "25/26-27")
    }

    @Test
    fun `a sequence that only looks like a year still counts up`() {
        assertNext("INV-2027", "INV-2026")
        assertNext("INV-2026-2027", "INV-2026-2026")
        assertNext("INV-2026-2028", "INV-2026-2027")
        assertNext("INV-26-28", "INV-26-27")
        assertNext("JMD/01-02/004", "JMD/01-02/003")
    }

    @Test
    fun `a new financial year moves the year forward and restarts the sequence`() {
        assertNext("INV-2027-0001", "INV-2026-0045", financialYearStart = 2027)
        assertNext("INV/001/27-28", "INV/045/26-27", financialYearStart = 2027)
        assertNext("INV/2027-28/001", "INV/2026-27/045", financialYearStart = 2027)
        assertNext("INV/2027-2028/1", "INV/2026-2027/8", financialYearStart = 2027)
    }

    @Test
    fun `numbers without a year continue across financial years`() {
        assertNext("INV-046", "INV-045", financialYearStart = 2027)
    }

    @Test
    fun `a year ahead of the financial year is never moved back`() {
        assertNext("INV-2027-0002", "INV-2027-0001", financialYearStart = 2026)
    }
}
