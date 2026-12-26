package com.tantalum.onefinance.data.repository

import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.db.AccountEventEntity
import com.tantalum.onefinance.data.db.AccountWithBalance
import com.tantalum.onefinance.data.db.BillEntity
import com.tantalum.onefinance.data.db.CartItemEntity
import com.tantalum.onefinance.data.db.CategoryEntity
import com.tantalum.onefinance.data.db.InvestmentEntity
import com.tantalum.onefinance.data.db.InvestmentEventEntity
import com.tantalum.onefinance.data.db.LoanEntity
import com.tantalum.onefinance.data.db.QuickItemEntity
import com.tantalum.onefinance.data.db.TransactionRow
import com.tantalum.onefinance.domain.model.Account
import com.tantalum.onefinance.domain.model.AccountEvent
import com.tantalum.onefinance.domain.model.Bill
import com.tantalum.onefinance.domain.model.CartItem
import com.tantalum.onefinance.domain.model.Category
import com.tantalum.onefinance.domain.model.Investment
import com.tantalum.onefinance.domain.model.InvestmentEvent
import com.tantalum.onefinance.domain.model.Loan
import com.tantalum.onefinance.domain.model.QuickItem
import com.tantalum.onefinance.domain.model.Transaction

fun AccountWithBalance.toDomain() = Account(
    id = account.id, name = account.name, kind = account.kind, details = account.details,
    balance = Money(balance), createdAt = account.createdAt,
)

fun CategoryEntity.toDomain() = Category(id, name, color, sortOrder)

fun TransactionRow.toDomain() = Transaction(
    id = tx.id, accountId = tx.accountId, accountName = accountName, accountKind = accountKind,
    type = tx.type, amount = Money(tx.amount), description = tx.description,
    category = if (tx.categoryId != null && categoryName != null) Category(tx.categoryId, categoryName, categoryColor ?: 0, 0) else null,
    timestamp = tx.timestamp, transferGroupId = tx.transferGroupId,
    counterAccountId = tx.counterAccountId, counterAccountName = counterAccountName,
)

fun AccountEventEntity.toDomain() = AccountEvent(id, accountId, text, timestamp)

fun BillEntity.toDomain() = Bill(id, title, Money(amount), isPaid, paidDate, dueDate, isMonthly, lastPaidYearMonth, remarks, remind)
fun Bill.toEntity() = BillEntity(id, title, amount.minor, isPaid, paidDate, dueDate, isMonthly, lastPaidYearMonth, remarks, remind)

fun LoanEntity.toDomain() = Loan(id, direction, person, Money(amount), startDate, dueDate, settled, settledDate, details)
fun Loan.toEntity() = LoanEntity(id, direction, person, amount.minor, startDate, dueDate, settled, settledDate, details)

fun CartItemEntity.toDomain() = CartItem(id, name, Money(unitPrice), quantity, checked, createdAt)
fun CartItem.toEntity() = CartItemEntity(id, name.trim(), unitPrice.minor, quantity, checked, createdAt)

fun InvestmentEntity.toDomain() = Investment(id, title, description, Money(invested), Money(returned), startedAt, tag)
fun InvestmentEventEntity.toDomain() = InvestmentEvent(id, investmentId, kind, amount?.let(::Money), note, timestamp)

fun QuickItemEntity.toDomain(categories: Map<Long, Category>) =
    QuickItem(id, name, Money(price), categoryId?.let(categories::get), accountId, sortOrder)
