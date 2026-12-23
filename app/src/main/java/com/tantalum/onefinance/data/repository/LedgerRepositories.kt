package com.tantalum.onefinance.data.repository

import androidx.room.withTransaction
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.TimeRange
import com.tantalum.onefinance.data.db.AccountEntity
import com.tantalum.onefinance.data.db.AccountEventEntity
import com.tantalum.onefinance.data.db.AccountKind
import com.tantalum.onefinance.data.db.AppDatabase
import com.tantalum.onefinance.data.db.CategoryEntity
import com.tantalum.onefinance.data.db.CategoryTotal
import com.tantalum.onefinance.data.db.TransactionEntity
import com.tantalum.onefinance.data.db.TxType
import com.tantalum.onefinance.domain.model.Account
import com.tantalum.onefinance.domain.model.AccountEvent
import com.tantalum.onefinance.domain.model.Category
import com.tantalum.onefinance.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class AccountRepository(private val db: AppDatabase) {
    private val dao = db.accountDao()
    private val events = db.accountEventDao()
    private val txDao = db.transactionDao()

    val accounts: Flow<List<Account>> = dao.observeWithBalances().map { list -> list.map { it.toDomain() } }

    fun account(id: Long): Flow<Account?> = dao.observeWithBalance(id).map { it?.toDomain() }

    fun events(accountId: Long): Flow<List<AccountEvent>> =
        events.observeForAccount(accountId).map { list -> list.map { it.toDomain() } }

    /** The wallet always exists once onboarding or migration has run; created lazily otherwise. */
    suspend fun walletId(defaultName: String = "Wallet"): Long =
        dao.wallet()?.id ?: dao.insert(AccountEntity(name = defaultName, kind = AccountKind.WALLET))

    suspend fun bankCount(): Int = dao.bankCount()

    /** The wallet can't be renamed by the user, so it always carries the current UI language's name. */
    suspend fun syncWalletName(localized: String) {
        val wallet = dao.wallet() ?: return
        if (wallet.name != localized) dao.update(wallet.copy(name = localized))
    }

    suspend fun createBank(name: String, details: String, opening: Money, createdNote: String): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val id = dao.insert(AccountEntity(name = name.trim(), kind = AccountKind.BANK, details = details.trim(), createdAt = now))
        if (!opening.isZero) {
            txDao.insert(TransactionEntity(accountId = id, type = TxType.ADJUSTMENT, amount = opening.minor, timestamp = now))
        }
        events.insert(AccountEventEntity(accountId = id, text = createdNote, timestamp = now))
        id
    }

    suspend fun updateDetails(id: Long, name: String, details: String) {
        val current = dao.byId(id) ?: return
        dao.update(current.copy(name = name.trim(), details = details.trim()))
    }

    suspend fun delete(id: Long) {
        val current = dao.byId(id) ?: return
        if (current.kind == AccountKind.WALLET) return
        dao.delete(current)
    }
}

class CategoryRepository(private val db: AppDatabase) {
    private val dao = db.categoryDao()

    val categories: Flow<List<Category>> = dao.observeActive().map { list -> list.map { it.toDomain() } }

    suspend fun add(name: String, color: Int): Long =
        dao.insert(CategoryEntity(name = name.trim(), color = color, sortOrder = dao.nextSortOrder()))

    suspend fun update(category: Category) {
        dao.update(CategoryEntity(category.id, category.name.trim(), category.color, category.sortOrder))
    }

    /** Archived, not deleted: past transactions keep their label and colour. */
    suspend fun archive(category: Category) {
        dao.update(CategoryEntity(category.id, category.name, category.color, category.sortOrder, archived = true))
    }

    suspend fun reorder(ordered: List<Category>) {
        dao.updateAll(ordered.mapIndexed { i, c -> CategoryEntity(c.id, c.name, c.color, i) })
    }

    suspend fun seedIfEmpty(defaults: List<Pair<String, Int>>) {
        if (dao.all().isNotEmpty()) return
        defaults.forEachIndexed { i, (name, color) -> dao.insert(CategoryEntity(name = name, color = color, sortOrder = i)) }
    }
}

/** What an edit dialog can change on an existing entry. */
data class TransactionEdit(
    val amount: Money,
    val description: String,
    val categoryId: Long?,
    val timestamp: Long,
)

class TransactionRepository(private val db: AppDatabase) {
    private val dao = db.transactionDao()

    val feed: Flow<List<Transaction>> = dao.observeFeed().map { list -> list.map { it.toDomain() } }

    val allIncomeExpense: Flow<List<Transaction>> = dao.observeAllIncomeExpense().map { list -> list.map { it.toDomain() } }

    fun forAccount(accountId: Long): Flow<List<Transaction>> =
        dao.observeForAccount(accountId).map { list -> list.map { it.toDomain() } }

    fun incomeExpense(range: TimeRange): Flow<List<Transaction>> =
        dao.observeIncomeExpense(range.startMillis, range.endMillis).map { list -> list.map { it.toDomain() } }

    fun expenseByCategory(range: TimeRange): Flow<List<CategoryTotal>> =
        dao.observeExpenseByCategory(range.startMillis, range.endMillis)

    suspend fun suggestions(type: TxType): List<String> = dao.recentDescriptions(type).map { it.trim() }.distinct()

    suspend fun addExpense(accountId: Long, amount: Money, description: String, categoryId: Long?, timestamp: Long): Long =
        dao.insert(TransactionEntity(accountId = accountId, type = TxType.EXPENSE, amount = -amount.abs().minor,
            description = description.trim(), categoryId = categoryId, timestamp = timestamp))

    suspend fun addIncome(accountId: Long, amount: Money, description: String, categoryId: Long?, timestamp: Long): Long =
        dao.insert(TransactionEntity(accountId = accountId, type = TxType.INCOME, amount = amount.abs().minor,
            description = description.trim(), categoryId = categoryId, timestamp = timestamp))

    suspend fun transfer(fromId: Long, toId: Long, amount: Money, description: String, timestamp: Long) {
        require(fromId != toId) { "Cannot transfer to the same account" }
        val group = UUID.randomUUID().toString()
        val a = amount.abs().minor
        db.withTransaction {
            dao.insert(TransactionEntity(accountId = fromId, type = TxType.TRANSFER, amount = -a, description = description.trim(),
                timestamp = timestamp, transferGroupId = group, counterAccountId = toId))
            dao.insert(TransactionEntity(accountId = toId, type = TxType.TRANSFER, amount = a, description = description.trim(),
                timestamp = timestamp, transferGroupId = group, counterAccountId = fromId))
        }
    }

    /** Sets an account's balance to [target] by recording the difference as an adjustment. */
    suspend fun setBalance(accountId: Long, target: Money, note: String) {
        db.withTransaction {
            val current = db.accountDao().balanceOf(accountId)
            val diff = target.minor - current
            if (diff != 0L) {
                dao.insert(TransactionEntity(accountId = accountId, type = TxType.ADJUSTMENT, amount = diff,
                    description = note, timestamp = System.currentTimeMillis()))
            }
        }
    }

    suspend fun update(id: Long, edit: TransactionEdit) = db.withTransaction {
        val tx = dao.byId(id) ?: return@withTransaction
        val magnitude = edit.amount.abs().minor
        when (tx.type) {
            TxType.TRANSFER -> {
                val group = tx.transferGroupId
                val rows = if (group != null) dao.transferGroup(group) else listOf(tx)
                rows.forEach { row ->
                    dao.update(row.copy(amount = if (row.amount < 0) -magnitude else magnitude,
                        description = edit.description.trim(), timestamp = edit.timestamp))
                }
            }
            TxType.EXPENSE -> dao.update(tx.copy(amount = -magnitude, description = edit.description.trim(),
                categoryId = edit.categoryId, timestamp = edit.timestamp))
            TxType.INCOME -> dao.update(tx.copy(amount = magnitude, description = edit.description.trim(),
                categoryId = edit.categoryId, timestamp = edit.timestamp))
            TxType.ADJUSTMENT -> dao.update(tx.copy(description = edit.description.trim(), timestamp = edit.timestamp))
        }
    }

    /** Deletes the entry (both sides of a transfer) and returns what was removed, for undo. */
    suspend fun delete(id: Long): List<TransactionEntity> = db.withTransaction {
        val tx = dao.byId(id) ?: return@withTransaction emptyList()
        val group = tx.transferGroupId
        if (group != null) {
            val rows = dao.transferGroup(group)
            dao.deleteTransferGroup(group)
            rows
        } else {
            dao.delete(tx)
            listOf(tx)
        }
    }

    suspend fun restore(rows: List<TransactionEntity>) = dao.insertAll(rows)
}
