package com.pitaka.app.domain.calculator

object AmountExpressionEvaluator {
    private val validExpression = Regex("^[\\d.,+\\-\\s]+$")

    /**
     * Evaluates a quick-entry amount expression containing digits, decimals, '+' and '-'.
     * A trailing '+' or '-' (while the user is mid-entry) is ignored for live total preview.
     * Returns null if empty, malformed, zero, or negative.
     */
    fun evaluateCentavos(raw: String): Long? {
        val compact = raw.replace(" ", "").replace(",", "")
        if (compact.isEmpty() || !validExpression.matches(compact)) return null

        val trimmed = if (compact.endsWith('+') || compact.endsWith('-')) {
            compact.dropLast(1)
        } else {
            compact
        }
        if (trimmed.isEmpty() || trimmed.startsWith('+') || trimmed.startsWith('-')) return null

        var total = 0L
        var sign = 1L
        val token = StringBuilder()

        fun flushToken(): Boolean {
            if (token.isEmpty()) return false
            val centavos = Money.parsePesosToCentavos(token.toString()) ?: return false
            total = try {
                Math.addExact(total, Math.multiplyExact(sign, centavos))
            } catch (_: ArithmeticException) {
                return false
            }
            token.setLength(0)
            return true
        }

        for (ch in trimmed) {
            if (ch == '+' || ch == '-') {
                if (!flushToken()) return null
                sign = if (ch == '+') 1L else -1L
            } else {
                token.append(ch)
            }
        }
        if (!flushToken()) return null

        return total.takeIf { it > 0L }
    }
}
