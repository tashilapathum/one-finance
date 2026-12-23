package com.tantalum.onefinance.domain

import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.DateRanges
import com.tantalum.onefinance.core.time.PeriodKind
import com.tantalum.onefinance.core.time.TimeRange
import com.tantalum.onefinance.core.time.toLocalDate
import com.tantalum.onefinance.data.db.TxType
import com.tantalum.onefinance.domain.model.Category
import com.tantalum.onefinance.domain.model.Transaction
import java.time.LocalDate

data class PeriodSummary(
    val kind: PeriodKind,
    val date: LocalDate,
    val range: TimeRange,
    val income: Money,
    val expense: Money,
    val previousIncome: Money,
    val previousExpense: Money,
    /** Budget for this period derived from the monthly budget, or null when no budget is set. */
    val budget: Money?,
    val highestExpense: Transaction?,
    val byCategory: List<CategoryShare>,
    /** Expense per day (DAY: per hour bucket of 24) for the bar chart. */
    val series: List<Money>,
) {
    val net: Money get() = income - expense
    val budgetLeft: Money? get() = budget?.let { it - expense }
    val budgetUsed: Float get() = budget?.takeIf { it.isPositive }?.let { (expense.minor.toFloat() / it.minor).coerceIn(0f, 1.5f) } ?: 0f
}

data class CategoryShare(val category: Category?, val total: Money, val fraction: Float)

object Summaries {
    /** Daily budget = monthly / days in month; weekly = daily × 7 (same rule as 1.x). */
    fun budgetFor(kind: PeriodKind, monthly: Money, date: LocalDate): Money? {
        if (!monthly.isPositive) return null
        val daily = Money(monthly.minor / date.lengthOfMonth())
        return when (kind) {
            PeriodKind.DAY -> daily
            PeriodKind.WEEK -> daily * 7
            PeriodKind.MONTH -> monthly
        }
    }

    fun summarize(all: List<Transaction>, kind: PeriodKind, date: LocalDate, monthlyBudget: Money): PeriodSummary {
        val range = DateRanges.of(kind, date)
        val prev = DateRanges.of(kind, DateRanges.previous(kind, date))
        val inRange = all.filter { it.timestamp in range }
        val inPrev = all.filter { it.timestamp in prev }
        val expenses = inRange.filter { it.type == TxType.EXPENSE }
        val expenseTotal = Money(-expenses.sumOf { it.amount.minor })
        val byCategory = expenses.groupBy { it.category?.id }
            .map { (_, list) -> list.first().category to Money(-list.sumOf { it.amount.minor }) }
            .sortedByDescending { it.second.minor }
            .map { (c, m) -> CategoryShare(c, m, if (expenseTotal.isZero) 0f else m.minor.toFloat() / expenseTotal.minor) }

        val series: List<Money> = when (kind) {
            PeriodKind.DAY -> List(24) { h ->
                Money(-expenses.filter { java.time.Instant.ofEpochMilli(it.timestamp).atZone(DateRanges.zone).hour == h }.sumOf { it.amount.minor })
            }
            else -> {
                val start = range.startMillis.toLocalDate()
                val days = ((range.endMillis - range.startMillis) / 86_400_000L).toInt().coerceAtLeast(1)
                List(days) { i ->
                    val d = start.plusDays(i.toLong())
                    Money(-expenses.filter { it.timestamp.toLocalDate() == d }.sumOf { it.amount.minor })
                }
            }
        }

        return PeriodSummary(
            kind = kind, date = date, range = range,
            income = Money(inRange.filter { it.type == TxType.INCOME }.sumOf { it.amount.minor }),
            expense = expenseTotal,
            previousIncome = Money(inPrev.filter { it.type == TxType.INCOME }.sumOf { it.amount.minor }),
            previousExpense = Money(-inPrev.filter { it.type == TxType.EXPENSE }.sumOf { it.amount.minor }),
            budget = budgetFor(kind, monthlyBudget, date),
            highestExpense = expenses.minByOrNull { it.amount.minor },
            byCategory = byCategory,
            series = series,
        )
    }
}
