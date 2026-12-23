package com.tantalum.onefinance.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Insert suspend fun insert(account: AccountEntity): Long
    @Update suspend fun update(account: AccountEntity)
    @Delete suspend fun delete(account: AccountEntity)

    @Query(
        """SELECT a.*, COALESCE((SELECT SUM(t.amount) FROM transactions t WHERE t.accountId = a.id), 0) AS balance
           FROM accounts a WHERE a.archived = 0 ORDER BY CASE a.kind WHEN 'WALLET' THEN 0 ELSE 1 END, a.sortOrder, a.id"""
    )
    fun observeWithBalances(): Flow<List<AccountWithBalance>>

    @Query(
        """SELECT a.*, COALESCE((SELECT SUM(t.amount) FROM transactions t WHERE t.accountId = a.id), 0) AS balance
           FROM accounts a WHERE a.id = :id"""
    )
    fun observeWithBalance(id: Long): Flow<AccountWithBalance?>

    @Query("SELECT * FROM accounts WHERE kind = 'WALLET' LIMIT 1")
    suspend fun wallet(): AccountEntity?

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun byId(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts ORDER BY CASE kind WHEN 'WALLET' THEN 0 ELSE 1 END, sortOrder, id")
    suspend fun all(): List<AccountEntity>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE accountId = :id")
    suspend fun balanceOf(id: Long): Long

    @Query("SELECT COUNT(*) FROM accounts WHERE kind = 'BANK' AND archived = 0")
    suspend fun bankCount(): Int
}

private const val TX_ROW_SELECT = """
    SELECT t.*, c.name AS categoryName, c.color AS categoryColor,
           a.name AS accountName, a.kind AS accountKind, ca.name AS counterAccountName
    FROM transactions t
    JOIN accounts a ON a.id = t.accountId
    LEFT JOIN categories c ON c.id = t.categoryId
    LEFT JOIN accounts ca ON ca.id = t.counterAccountId
"""

@Dao
interface TransactionDao {
    @Insert suspend fun insert(tx: TransactionEntity): Long
    @Insert suspend fun insertAll(txs: List<TransactionEntity>)
    @Update suspend fun update(tx: TransactionEntity)
    @Delete suspend fun delete(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE transferGroupId = :groupId")
    suspend fun deleteTransferGroup(groupId: String)

    @Query("SELECT * FROM transactions WHERE transferGroupId = :groupId")
    suspend fun transferGroup(groupId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun byId(id: Long): TransactionEntity?

    /** Everything a user normally sees: adjustments hidden, transfers shown once (outgoing side). */
    @Query("$TX_ROW_SELECT WHERE t.type != 'ADJUSTMENT' AND NOT (t.type = 'TRANSFER' AND t.amount > 0) ORDER BY t.timestamp DESC, t.id DESC")
    fun observeFeed(): Flow<List<TransactionRow>>

    @Query("$TX_ROW_SELECT WHERE t.accountId = :accountId ORDER BY t.timestamp DESC, t.id DESC")
    fun observeForAccount(accountId: Long): Flow<List<TransactionRow>>

    @Query("$TX_ROW_SELECT WHERE t.timestamp >= :start AND t.timestamp < :end AND t.type IN ('EXPENSE','INCOME') ORDER BY t.timestamp DESC")
    fun observeIncomeExpense(start: Long, end: Long): Flow<List<TransactionRow>>

    @Query("$TX_ROW_SELECT WHERE t.type IN ('EXPENSE','INCOME') ORDER BY t.timestamp DESC")
    fun observeAllIncomeExpense(): Flow<List<TransactionRow>>

    @Query(
        """SELECT t.categoryId AS categoryId, c.name AS name, c.color AS color, -SUM(t.amount) AS total
           FROM transactions t LEFT JOIN categories c ON c.id = t.categoryId
           WHERE t.type = 'EXPENSE' AND t.timestamp >= :start AND t.timestamp < :end
           GROUP BY t.categoryId ORDER BY total DESC"""
    )
    fun observeExpenseByCategory(start: Long, end: Long): Flow<List<CategoryTotal>>

    @Query("SELECT DISTINCT description FROM transactions WHERE description != '' AND type = :type ORDER BY timestamp DESC LIMIT 200")
    suspend fun recentDescriptions(type: TxType): List<String>

    @Query("SELECT * FROM transactions ORDER BY timestamp, id")
    suspend fun all(): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE type != 'ADJUSTMENT'")
    suspend fun visibleCount(): Int
}

@Dao
interface CategoryDao {
    @Insert suspend fun insert(category: CategoryEntity): Long
    @Update suspend fun update(category: CategoryEntity)
    @Update suspend fun updateAll(categories: List<CategoryEntity>)
    @Delete suspend fun delete(category: CategoryEntity)

    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder, id")
    suspend fun all(): List<CategoryEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM categories")
    suspend fun nextSortOrder(): Int
}

@Dao
interface AccountEventDao {
    @Insert suspend fun insert(event: AccountEventEntity): Long
    @Insert suspend fun insertAll(events: List<AccountEventEntity>)

    @Query("SELECT * FROM account_events WHERE accountId = :accountId ORDER BY timestamp DESC")
    fun observeForAccount(accountId: Long): Flow<List<AccountEventEntity>>

    @Query("SELECT * FROM account_events ORDER BY timestamp")
    suspend fun all(): List<AccountEventEntity>
}

@Dao
interface BillDao {
    @Upsert suspend fun upsert(bill: BillEntity): Long
    @Insert suspend fun insertAll(bills: List<BillEntity>)
    @Delete suspend fun delete(bill: BillEntity)
    @Query("SELECT * FROM bills ORDER BY isPaid, CASE WHEN dueDate IS NULL THEN 1 ELSE 0 END, dueDate, id DESC")
    fun observeAll(): Flow<List<BillEntity>>
    @Query("SELECT * FROM bills")
    suspend fun all(): List<BillEntity>
}

@Dao
interface LoanDao {
    @Upsert suspend fun upsert(loan: LoanEntity): Long
    @Insert suspend fun insertAll(loans: List<LoanEntity>)
    @Delete suspend fun delete(loan: LoanEntity)
    @Query("SELECT * FROM loans ORDER BY settled, CASE WHEN dueDate IS NULL THEN 1 ELSE 0 END, dueDate, id DESC")
    fun observeAll(): Flow<List<LoanEntity>>
    @Query("SELECT * FROM loans")
    suspend fun all(): List<LoanEntity>
}

@Dao
interface CartDao {
    @Upsert suspend fun upsert(item: CartItemEntity): Long
    @Insert suspend fun insertAll(items: List<CartItemEntity>)
    @Delete suspend fun delete(item: CartItemEntity)
    @Query("DELETE FROM cart_items") suspend fun clear()
    @Query("DELETE FROM cart_items WHERE checked = 1") suspend fun clearChecked()
    @Query("SELECT * FROM cart_items ORDER BY checked, createdAt DESC, id DESC")
    fun observeAll(): Flow<List<CartItemEntity>>
    @Query("SELECT * FROM cart_items")
    suspend fun all(): List<CartItemEntity>
}

@Dao
interface InvestmentDao {
    @Insert suspend fun insert(investment: InvestmentEntity): Long
    @Update suspend fun update(investment: InvestmentEntity)
    @Delete suspend fun delete(investment: InvestmentEntity)
    @Insert suspend fun insertEvent(event: InvestmentEventEntity): Long
    @Insert suspend fun insertEvents(events: List<InvestmentEventEntity>)
    @Query("SELECT * FROM investments ORDER BY id DESC")
    fun observeAll(): Flow<List<InvestmentEntity>>
    @Query("SELECT * FROM investments WHERE id = :id")
    fun observe(id: Long): Flow<InvestmentEntity?>
    @Query("SELECT * FROM investments WHERE id = :id")
    suspend fun byId(id: Long): InvestmentEntity?
    @Query("SELECT * FROM investment_events WHERE investmentId = :id ORDER BY timestamp DESC, id DESC")
    fun observeEvents(id: Long): Flow<List<InvestmentEventEntity>>
    @Query("SELECT * FROM investments")
    suspend fun all(): List<InvestmentEntity>
    @Query("SELECT * FROM investment_events")
    suspend fun allEvents(): List<InvestmentEventEntity>
    @Query("SELECT COUNT(*) FROM investments")
    suspend fun count(): Int
}

@Dao
interface QuickItemDao {
    @Upsert suspend fun upsert(item: QuickItemEntity): Long
    @Insert suspend fun insertAll(items: List<QuickItemEntity>)
    @Delete suspend fun delete(item: QuickItemEntity)
    @Query("SELECT * FROM quick_items ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<QuickItemEntity>>
    @Query("SELECT * FROM quick_items")
    suspend fun all(): List<QuickItemEntity>
    @Query("SELECT COUNT(*) FROM quick_items")
    suspend fun count(): Int
}
