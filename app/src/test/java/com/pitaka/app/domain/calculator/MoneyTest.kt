package com.pitaka.app.domain.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun formatPhp_formatsZeroPositiveNegativeAndThousands() {
        assertEquals("₱0.00", Money.formatPhp(0L))
        assertEquals("₱85.00", Money.formatPhp(8_500L))
        assertEquals("₱1,250.50", Money.formatPhp(125_050L))
        assertEquals("₱1,000,000.05", Money.formatPhp(100_000_005L))
        assertEquals("-₱450.00", Money.formatPhp(-45_000L))
    }

    @Test
    fun formatPhp_withShowSign_prefixesPositiveAmountsWithPlus() {
        assertEquals("+₱2,000.00", Money.formatPhp(200_000L, showSign = true))
        assertEquals("-₱85.00", Money.formatPhp(-8_500L, showSign = true))
        assertEquals("₱0.00", Money.formatPhp(0L, showSign = true))
    }

    @Test
    fun parsePesosToCentavos_acceptsValidInputsAndRejectsInvalidOnes() {
        assertEquals(0L, Money.parsePesosToCentavos("0"))
        assertEquals(8_500L, Money.parsePesosToCentavos("85"))
        assertEquals(12_550L, Money.parsePesosToCentavos("125.5"))
        assertEquals(129_999L, Money.parsePesosToCentavos(" 1,299.99 "))
        assertEquals(50L, Money.parsePesosToCentavos(".5"))

        assertNull(Money.parsePesosToCentavos(""))
        assertNull(Money.parsePesosToCentavos("   "))
        assertNull(Money.parsePesosToCentavos("-50"))
        assertNull(Money.parsePesosToCentavos("12.345"))
        assertNull(Money.parsePesosToCentavos("abc"))
        assertNull(Money.parsePesosToCentavos("12.3.4"))
    }

    @Test
    fun formatPhp_handlesLongMinAndMaxValueWithoutOverflow() {
        assertEquals("-₱92,233,720,368,547,758.08", Money.formatPhp(Long.MIN_VALUE))
        assertEquals("-₱92,233,720,368,547,758.08", Money.formatPhp(Long.MIN_VALUE, showSign = true))
        assertEquals("₱92,233,720,368,547,758.07", Money.formatPhp(Long.MAX_VALUE))
        assertEquals("+₱92,233,720,368,547,758.07", Money.formatPhp(Long.MAX_VALUE, showSign = true))
    }
}
