package com.tantalum.onefinance.domain.model

import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.db.AccountKind
import com.tantalum.onefinance.data.db.InvestmentEventKind
import com.tantalum.onefinance.data.db.LoanDirection
import com.tantalum.onefinance.data.db.TxType
import java.time.LocalDate
import java.time.YearMonth

data class Account(
    val id: Long,
    val name: String,
    val kind: AccountKind,
    val details: String,
    val balance: Money,
    val createdAt: Long,
) {
    val isWallet get() = kind == AccountKind.WALLET
}

data class Category(val id: Long, val name: String, val color: Int, val sortOrder: Int)

data class Transaction(
    val id: Long,
    val accountId: Long,
    val accountName: String,
    val accountKind: AccountKind,
    val type: TxType,
    /** Signed delta on the account. */
    val amount: Money,
    val description: String,
    val category: Category?,
    val timestamp: Long,
    val transferGroupId: String?,
    val counterAccountId: Long?,
    val counterAccountName: String?,
) {
    val isExpense get() = type == TxType.EXPENSE
    val isIncome get() = type == TxType.INCOME
    val isTransfer get() = type == TxType.TRANSFER
}

data class AccountEvent(val id: Long, val accountId: Long, val text: String, val timestamp: Long)

data class Bill(
    val id: Long,
    val title: String,
    val amount: Money,
    val isPaid: Boolean,
    val paidDate: LocalDate?,
    val dueDate: LocalDate?,
    val isMonthly: Boolean,
    val lastPaidYearMonth: Int?,
    val remarks: String,
    val remind: Boolean,
) {
    /** A monthly bill paid in an earlier month is due again. */
    fun isDue(today: LocalDate = LocalDate.now()): Boolean {
        if (!isPaid) return true
        if (!isMonthly) return false
        val current = YearMonth.from(today).let { it.year * 100 + it.monthValue }
        return (lastPaidYearMonth ?: 0) < current
    }

    fun isOverdue(today: LocalDate = LocalDate.now()) = isDue(today) && dueDate != null && dueDate.isBefore(today)
}

data class Loan(
    val id: Long,
    val direction: LoanDirection,
    val person: String,
    val amount: Money,
    val startDate: LocalDate?,
    val dueDate: LocalDate?,
    val settled: Boolean,
    val settledDate: LocalDate?,
    val details: String,
)

data class CartItem(
    val id: Long,
    val name: String,
    val unitPrice: Money,
    val quantity: Int,
    val checked: Boolean,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val total: Money get() = unitPrice * quantity
}

data class Investment(
    val id: Long,
    val title: String,
    val description: String,
    val invested: Money,
    val returned: Money,
    val startedAt: Long,
    val tag: String,
) {
    /** 1.x and 2.0 both treat a zero return as "nothing recorded yet", not as a total loss. */
    val hasReturn: Boolean get() = !returned.isZero
    val value: Money get() = if (hasReturn) returned else invested
    val profit: Money get() = value - invested
    val profitPercent: Double get() = if (invested.isZero) 0.0 else profit.minor * 100.0 / invested.minor
}

data class InvestmentEvent(
    val id: Long,
    val investmentId: Long,
    val kind: InvestmentEventKind,
    val amount: Money?,
    val note: String,
    val timestamp: Long,
)

data class QuickItem(
    val id: Long,
    val name: String,
    val price: Money,
    val category: Category?,
    val accountId: Long?,
    val sortOrder: Int,
)
