package com.tantalum.onefinance.core.money

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * An amount of money in minor units (cents). All amounts in the app use two decimal places, the
 * same precision 1.x used. Signed: negative values are debits.
 */
@JvmInline
value class Money(val minor: Long) : Comparable<Money> {
    operator fun plus(other: Money) = Money(minor + other.minor)
    operator fun minus(other: Money) = Money(minor - other.minor)
    operator fun unaryMinus() = Money(-minor)
    operator fun times(factor: Int) = Money(minor * factor)
    override fun compareTo(other: Money) = minor.compareTo(other.minor)

    val isZero get() = minor == 0L
    val isNegative get() = minor < 0L
    val isPositive get() = minor > 0L
    fun abs() = Money(kotlin.math.abs(minor))

    fun toBigDecimal(): BigDecimal = BigDecimal.valueOf(minor, 2)

    /** Plain machine string with a '.' decimal point, e.g. "1234.50". */
    fun toPlainString(): String = toBigDecimal().toPlainString()

    companion object {
        val ZERO = Money(0)

        fun of(value: BigDecimal): Money =
            Money(value.setScale(2, RoundingMode.HALF_UP).unscaledValue().toLong())

        fun ofMajor(major: Long) = Money(major * 100)
    }
}

fun Iterable<Money>.sum(): Money = Money(sumOf { it.minor })

inline fun <T> Iterable<T>.sumOfMoney(selector: (T) -> Money): Money = Money(sumOf { selector(it).minor })
