package com.tantalum.onefinance.core.money

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Locale

/** Formats [Money] with the user's chosen currency symbol and the device's number conventions. */
class MoneyFormatter(
    val symbol: String,
    private val locale: Locale = Locale.getDefault(),
) {
    private val grouped: DecimalFormat = (NumberFormat.getNumberInstance(locale) as DecimalFormat).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
        isGroupingUsed = true
    }
    private val plain: DecimalFormat = (NumberFormat.getNumberInstance(locale) as DecimalFormat).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
        isGroupingUsed = false
    }

    private val separator = if (symbol.isNotEmpty() && symbol.last().let {
            it.isLetter() || it == '.' || Character.getType(it) == Character.NON_SPACING_MARK.toInt() || Character.getType(it) == Character.COMBINING_SPACING_MARK.toInt()
        }) "\u00A0" else ""

    /** "Rs. 1,234.50", "-$12.00", or "+Rs. 5.00" with [signed]. */
    fun format(money: Money, signed: Boolean = false, withSymbol: Boolean = true): String {
        val number = grouped.format(money.abs().toBigDecimal())
        val sign = when {
            money.isNegative -> "−"
            signed && money.isPositive -> "+"
            else -> ""
        }
        return if (withSymbol && symbol.isNotEmpty()) "$sign$symbol$separator$number" else "$sign$number"
    }

    /** Number only, no grouping, using the locale's decimal separator; for pre-filling inputs. */
    fun formatForInput(money: Money): String = plain.format(money.toBigDecimal())

    /** Compact form for charts, e.g. "12.4k". */
    fun formatCompact(money: Money): String {
        val v = money.toBigDecimal().toDouble()
        val abs = kotlin.math.abs(v)
        return when {
            abs >= 1_000_000 -> String.format(locale, "%.1fM", v / 1_000_000)
            abs >= 1_000 -> String.format(locale, "%.1fk", v / 1_000)
            else -> String.format(locale, "%.0f", v)
        }
    }

    val decimalSeparator: Char get() = DecimalFormatSymbols.getInstance(locale).decimalSeparator
}
