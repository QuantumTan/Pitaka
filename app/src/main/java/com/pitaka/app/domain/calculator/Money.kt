package com.pitaka.app.domain.calculator

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object Money {
    private const val PESO_SYMBOL = "₱"
    private val commaFormatSymbols = DecimalFormatSymbols(Locale.US)
    private val inputPattern = Regex("^\\d*(?:\\.\\d{0,2})?$")

    fun formatPhp(centavos: Long, showSign: Boolean = false): String {
        val negative = centavos < 0L
        val absCentavos: ULong = if (negative) 0UL - centavos.toULong() else centavos.toULong()
        val pesos = (absCentavos / 100UL).toLong()
        val cents = (absCentavos % 100UL).toLong()
        val pesosFormatted = DecimalFormat("#,##0", commaFormatSymbols).format(pesos)
        val centsFormatted = cents.toString().padStart(2, '0')
        val prefix = when {
            negative -> "-$PESO_SYMBOL"
            showSign && centavos > 0L -> "+$PESO_SYMBOL"
            else -> PESO_SYMBOL
        }
        return "$prefix$pesosFormatted.$centsFormatted"
    }

    fun parsePesosToCentavos(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty() || cleaned == ".") return null
        if (!inputPattern.matches(cleaned)) return null

        val parts = cleaned.split('.')
        val pesosPart = if (parts[0].isEmpty()) 0L else parts[0].toLongOrNull() ?: return null
        val centsPart = when {
            parts.size == 1 || parts[1].isEmpty() -> 0L
            parts[1].length == 1 -> (parts[1].toLongOrNull() ?: return null) * 10L
            else -> parts[1].toLongOrNull() ?: return null
        }

        return try {
            Math.addExact(Math.multiplyExact(pesosPart, 100L), centsPart)
        } catch (_: ArithmeticException) {
            null
        }
    }
}
