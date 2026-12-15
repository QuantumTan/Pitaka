package com.pitaka.app.domain.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountExpressionEvaluatorTest {

    @Test
    fun evaluateCentavos_handlesPlainNumbersAndAddSubtractExpressions() {
        assertEquals(8_500L, AmountExpressionEvaluator.evaluateCentavos("85"))
        assertEquals(8_500L, AmountExpressionEvaluator.evaluateCentavos("45+40"))
        assertEquals(12_450L, AmountExpressionEvaluator.evaluateCentavos("150-25.5"))
        assertEquals(13_550L, AmountExpressionEvaluator.evaluateCentavos("50+100-14.50"))
        assertEquals(8_500L, AmountExpressionEvaluator.evaluateCentavos("85+"))
    }

    @Test
    fun evaluateCentavos_rejectsEmptyNegativeOrMalformedExpressions() {
        assertNull(AmountExpressionEvaluator.evaluateCentavos(""))
        assertNull(AmountExpressionEvaluator.evaluateCentavos("0"))
        assertNull(AmountExpressionEvaluator.evaluateCentavos("50-80"))
        assertNull(AmountExpressionEvaluator.evaluateCentavos("12.345"))
        assertNull(AmountExpressionEvaluator.evaluateCentavos("10++5"))
    }
}
