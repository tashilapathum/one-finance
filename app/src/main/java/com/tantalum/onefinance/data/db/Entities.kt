package com.tantalum.onefinance.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

enum class AccountKind { WALLET, BANK }

/** EXPENSE/INCOME are real money in/out; TRANSFER rows come in linked pairs; ADJUSTMENT fixes a balance. */
enum class TxType { EXPENSE, INCOME, TRANSFER, ADJUSTMENT }

enum class LoanDirection { LENT, BORROWED }

enum class InvestmentEventKind { CREATED, FUNDS_ADDED, RETURN_ADDED, NOTE, EDITED, LEGACY }

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: AccountKind,
    val details: String = "",
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** ARGB colour int. */
    val color: Int,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("accountId"), Index("categoryId"), Index("timestamp"), Index("transferGroupId")],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val type: TxType,
    /** Signed delta on [accountId], in minor units. */
    val amount: Long,
    val description: String = "",
    val categoryId: Long? = null,
    val timestamp: Long,
    /** Shared by the two rows of a transfer. */
    val transferGroupId: String? = null,
    /** The other side of a transfer, for display. */
    val counterAccountId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "account_events",
    foreignKeys = [ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("accountId")],
)
data class AccountEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val text: String,
    val timestamp: Long,
)

@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Long,
    val isPaid: Boolean,
    val paidDate: LocalDate? = null,
    val dueDate: LocalDate? = null,
    val isMonthly: Boolean = false,
    /** yyyymm of the last payment; a monthly bill falls due again once the month changes. */
    val lastPaidYearMonth: Int? = null,
    val remarks: String = "",
    val remind: Boolean = true,
)

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: LoanDirection,
    val person: String,
    val amount: Long,
    val startDate: LocalDate? = null,
    val dueDate: LocalDate? = null,
    val settled: Boolean = false,
    val settledDate: LocalDate? = null,
    val details: String = "",
)

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val unitPrice: Long,
    val quantity: Int = 1,
    val checked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val total: Long get() = unitPrice * quantity
}

@Entity(tableName = "investments")
data class InvestmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val invested: Long,
    val returned: Long = 0,
    val startedAt: Long,
    val tag: String = "",
)

@Entity(
    tableName = "investment_events",
    foreignKeys = [ForeignKey(InvestmentEntity::class, ["id"], ["investmentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("investmentId")],
)
data class InvestmentEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val investmentId: Long,
    val kind: InvestmentEventKind,
    val amount: Long? = null,
    val note: String = "",
    val timestamp: Long,
)

@Entity(
    tableName = "quick_items",
    foreignKeys = [
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("categoryId"), Index("accountId")],
)
data class QuickItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val price: Long,
    val categoryId: Long? = null,
    /** null = the wallet. */
    val accountId: Long? = null,
    val sortOrder: Int = 0,
)

/* ---------- query projections ---------- */

data class AccountWithBalance(
    @Embedded val account: AccountEntity,
    val balance: Long,
)

data class TransactionRow(
    @Embedded val tx: TransactionEntity,
    @ColumnInfo(name = "categoryName") val categoryName: String?,
    @ColumnInfo(name = "categoryColor") val categoryColor: Int?,
    @ColumnInfo(name = "accountName") val accountName: String,
    @ColumnInfo(name = "accountKind") val accountKind: AccountKind,
    @ColumnInfo(name = "counterAccountName") val counterAccountName: String?,
)

data class CategoryTotal(
    val categoryId: Long?,
    val name: String?,
    val color: Int?,
    val total: Long,
)
