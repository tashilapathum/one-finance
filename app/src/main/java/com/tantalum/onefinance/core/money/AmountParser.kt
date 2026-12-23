package com.tantalum.onefinance.core.money

import java.math.BigDecimal
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Lenient amount parser shared by the input fields and the 1.x importer.
 *
 * Accepts "1234.5", "1,234.50", "1.234,50", "1234,5", "Rs.80.00", "$ 12", "-3.10" and similar.
 * Rules, in order:
 * 1. Everything except digits, '.', ',' and a leading '-' is dropped (currency symbols, spaces).
 * 2. Both '.' and ',' present: the right-most one is the decimal separator.
 * 3. One kind of separator present: it is a decimal separator when it appears once and is followed
 *    by one or two digits, or by exactly three digits while being the locale's decimal separator.
 *    Otherwise it is a grouping separator.
 */
object AmountParser {
    private val SCIENTIFIC = Regex("-?\\d+(\\.\\d+)?[eE][+-]?\\d+")

    fun parse(raw: String?, locale: Locale = Locale.getDefault()): Money? {
        if (raw.isNullOrBlank()) return null
        // Machine-written doubles from 1.x, including scientific notation ("1.5E7").
        val trimmed = raw.trim()
        if (SCIENTIFIC.matches(trimmed)) return runCatching { Money.of(BigDecimal(trimmed)) }.getOrNull()
        val negative = raw.trim().let { it.startsWith("-") || it.startsWith("−") || (it.startsWith("(") && it.endsWith(")")) }
        // Currency symbols such as "Rs." contain a dot before any digit: drop everything up to the first digit.
        val firstDigit = raw.indexOfFirst { it.isDigit() }
        if (firstDigit < 0) return null
        val body = raw.substring(firstDigit).filter { it.isDigit() || it == '.' || it == ',' }
            .trimEnd('.', ',')
        if (body.isEmpty()) return null

        val lastDot = body.lastIndexOf('.')
        val lastComma = body.lastIndexOf(',')
        val decimalChar: Char? = when {
            lastDot >= 0 && lastComma >= 0 -> if (lastDot > lastComma) '.' else ','
            lastDot >= 0 -> decideSingle(body, '.', locale)
            lastComma >= 0 -> decideSingle(body, ',', locale)
            else -> null
        }

        val normalized = buildString {
            val decimalIndex = decimalChar?.let { body.lastIndexOf(it) } ?: -1
            body.forEachIndexed { i, c ->
                when {
                    c.isDigit() -> append(c)
                    i == decimalIndex -> append('.')
                }
            }
        }
        if (normalized.isEmpty() || normalized == ".") return null
        return runCatching {
            val money = Money.of(BigDecimal(normalized))
            if (negative) -money else money
        }.getOrNull()
    }

    private fun decideSingle(body: String, sep: Char, locale: Locale): Char? {
        val count = body.count { it == sep }
        if (count > 1) return null
        val digitsAfter = body.length - body.indexOf(sep) - 1
        return when {
            digitsAfter in 1..2 -> sep
            digitsAfter == 3 -> if (DecimalFormatSymbols.getInstance(locale).decimalSeparator == sep) sep else null
            digitsAfter == 0 -> sep
            else -> null
        }
    }
}
