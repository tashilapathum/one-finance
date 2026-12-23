package com.tantalum.onefinance.domain

import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.PeriodKind
import com.tantalum.onefinance.core.time.startMillis
import com.tantalum.onefinance.data.db.AccountKind
import com.tantalum.onefinance.data.db.TxType
import com.tantalum.onefinance.domain.model.Category
import com.tantalum.onefinance.domain.model.Transaction
import com.tantalum.onefinance.feature.tools.Calc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SummariesTest {
    private val day = LocalDate.of(2026, 12, 24)
    private val food = Category(1, "Food", 0, 0)
    private fun tx(type: TxType, minor: Long, date: LocalDate, cat: Category? = null, hour: Long = 10) = Transaction(
        0, 1, "Wallet", AccountKind.WALLET, type, Money(minor), "", cat, date.startMillis() + hour * 3_600_000, null, null, null,
    )

    @Test fun budgetSplitsLikeOnePointX() {
        assertEquals(Money(193548), Summaries.budgetFor(PeriodKind.DAY, Money(6_000_000), day)) // 60,000 / 31
        assertEquals(Money(193548 * 7), Summaries.budgetFor(PeriodKind.WEEK, Money(6_000_000), day))
        assertNull(Summaries.budgetFor(PeriodKind.MONTH, Money.ZERO, day))
    }

    @Test fun periodTotalsAndComparison() {
        val all = listOf(
            tx(TxType.EXPENSE, -1000, day, food), tx(TxType.EXPENSE, -500, day), tx(TxType.INCOME, 5000, day),
            tx(TxType.TRANSFER, -9999, day), tx(TxType.EXPENSE, -300, day.minusMonths(1), food),
        )
        val s = Summaries.summarize(all, PeriodKind.MONTH, day, Money(6_000_000))
        assertEquals(Money(1500), s.expense)
        assertEquals(Money(5000), s.income)
        assertEquals(Money(300), s.previousExpense)
        assertEquals(Money(-1000), s.highestExpense!!.amount)
        assertEquals(listOf("Food", null), s.byCategory.map { it.category?.name })
        assertEquals(31, s.series.size)
        assertEquals(Money(1500), s.series[23])
    }

    @Test fun calculator() {
        assertEquals("0.3", Calc.evaluate("0.1+0.2")!!.toPlainString())
        assertEquals("7", Calc.evaluate("1+2×3")!!.toPlainString())
        assertEquals("2.5", Calc.evaluate("10÷4")!!.toPlainString())
        assertEquals("15", Calc.evaluate("150×10%")!!.toPlainString())
        assertEquals("-4", Calc.evaluate("1−5")!!.toPlainString())
        assertNull(Calc.evaluate("5÷0"))
    }
}
