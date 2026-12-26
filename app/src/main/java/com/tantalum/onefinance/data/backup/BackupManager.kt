package com.tantalum.onefinance.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.toLocalDateTime
import com.tantalum.onefinance.data.db.AccountEntity
import com.tantalum.onefinance.data.db.AccountEventEntity
import com.tantalum.onefinance.data.db.AccountKind
import com.tantalum.onefinance.data.db.AppDatabase
import com.tantalum.onefinance.data.db.BillEntity
import com.tantalum.onefinance.data.db.CartItemEntity
import com.tantalum.onefinance.data.db.CategoryEntity
import com.tantalum.onefinance.data.db.InvestmentEntity
import com.tantalum.onefinance.data.db.InvestmentEventEntity
import com.tantalum.onefinance.data.db.InvestmentEventKind
import com.tantalum.onefinance.data.db.LoanDirection
import com.tantalum.onefinance.data.db.LoanEntity
import com.tantalum.onefinance.data.db.QuickItemEntity
import com.tantalum.onefinance.data.db.TransactionEntity
import com.tantalum.onefinance.data.db.TxType
import com.tantalum.onefinance.data.prefs.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** Portable, versioned copy of everything the user entered. Amounts are minor units; dates ISO-8601. */
@Serializable
data class Backup(
    val format: Int = 1,
    val createdAt: Long,
    val app: String = "One Finance",
    val currencySymbol: String,
    val monthlyBudget: Long,
    val accounts: List<A>, val categories: List<C>, val transactions: List<T>, val accountEvents: List<E>,
    val bills: List<B>, val loans: List<L>, val cart: List<K>, val investments: List<I>, val investmentEvents: List<IE>,
    val quickItems: List<Q>,
) {
    @Serializable data class A(val id: Long, val name: String, val kind: String, val details: String, val sortOrder: Int, val archived: Boolean, val createdAt: Long)
    @Serializable data class C(val id: Long, val name: String, val color: Int, val sortOrder: Int, val archived: Boolean)
    @Serializable data class T(val id: Long, val accountId: Long, val type: String, val amount: Long, val description: String, val categoryId: Long?,
                               val timestamp: Long, val transferGroupId: String?, val counterAccountId: Long?, val createdAt: Long)
    @Serializable data class E(val id: Long, val accountId: Long, val text: String, val timestamp: Long)
    @Serializable data class B(val id: Long, val title: String, val amount: Long, val isPaid: Boolean, val paidDate: String?, val dueDate: String?,
                               val isMonthly: Boolean, val lastPaidYearMonth: Int?, val remarks: String, val remind: Boolean)
    @Serializable data class L(val id: Long, val direction: String, val person: String, val amount: Long, val startDate: String?, val dueDate: String?,
                               val settled: Boolean, val settledDate: String?, val details: String)
    @Serializable data class K(val id: Long, val name: String, val unitPrice: Long, val quantity: Int, val checked: Boolean, val createdAt: Long)
    @Serializable data class I(val id: Long, val title: String, val description: String, val invested: Long, val returned: Long, val startedAt: Long, val tag: String)
    @Serializable data class IE(val id: Long, val investmentId: Long, val kind: String, val amount: Long?, val note: String, val timestamp: Long)
    @Serializable data class Q(val id: Long, val name: String, val price: Long, val categoryId: Long?, val accountId: Long?, val sortOrder: Int)
}

class BackupManager(private val context: Context, private val db: AppDatabase, private val settings: SettingsRepository) {
    private val json = Json { prettyPrint = false; ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun create(): Backup = withContext(Dispatchers.IO) {
        val s = settings.current()
        Backup(
            createdAt = System.currentTimeMillis(), currencySymbol = s.currencySymbol, monthlyBudget = s.monthlyBudget,
            accounts = db.accountDao().all().map { Backup.A(it.id, it.name, it.kind.name, it.details, it.sortOrder, it.archived, it.createdAt) },
            categories = db.categoryDao().all().map { Backup.C(it.id, it.name, it.color, it.sortOrder, it.archived) },
            transactions = db.transactionDao().all().map { Backup.T(it.id, it.accountId, it.type.name, it.amount, it.description, it.categoryId, it.timestamp, it.transferGroupId, it.counterAccountId, it.createdAt) },
            accountEvents = db.accountEventDao().all().map { Backup.E(it.id, it.accountId, it.text, it.timestamp) },
            bills = db.billDao().all().map { Backup.B(it.id, it.title, it.amount, it.isPaid, it.paidDate?.toString(), it.dueDate?.toString(), it.isMonthly, it.lastPaidYearMonth, it.remarks, it.remind) },
            loans = db.loanDao().all().map { Backup.L(it.id, it.direction.name, it.person, it.amount, it.startDate?.toString(), it.dueDate?.toString(), it.settled, it.settledDate?.toString(), it.details) },
            cart = db.cartDao().all().map { Backup.K(it.id, it.name, it.unitPrice, it.quantity, it.checked, it.createdAt) },
            investments = db.investmentDao().all().map { Backup.I(it.id, it.title, it.description, it.invested, it.returned, it.startedAt, it.tag) },
            investmentEvents = db.investmentDao().allEvents().map { Backup.IE(it.id, it.investmentId, it.kind.name, it.amount, it.note, it.timestamp) },
            quickItems = db.quickItemDao().all().map { Backup.Q(it.id, it.name, it.price, it.categoryId, it.accountId, it.sortOrder) },
        )
    }

    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val text = json.encodeToString(Backup.serializer(), create())
        context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
    }

    fun parse(text: String): Backup = json.decodeFromString(Backup.serializer(), text).also {
        require(it.format == 1) { "Unsupported backup format ${it.format}" }
    }

    /** Replaces all data with the backup's contents in one transaction. */
    suspend fun restore(uri: Uri) = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        restore(parse(text))
    }

    suspend fun restore(b: Backup) {
        fun d(s: String?) = s?.let(LocalDate::parse)
        db.withTransaction {
            db.openHelper.writableDatabase.apply {
                listOf("quick_items", "investment_events", "investments", "cart_items", "loans", "bills", "account_events", "transactions", "categories", "accounts")
                    .forEach { execSQL("DELETE FROM $it") }
            }
            b.accounts.forEach { db.accountDao().insert(AccountEntity(it.id, it.name, AccountKind.valueOf(it.kind), it.details, it.sortOrder, it.archived, it.createdAt)) }
            b.categories.forEach { db.categoryDao().insert(CategoryEntity(it.id, it.name, it.color, it.sortOrder, it.archived)) }
            db.transactionDao().insertAll(b.transactions.map { TransactionEntity(it.id, it.accountId, TxType.valueOf(it.type), it.amount, it.description, it.categoryId, it.timestamp, it.transferGroupId, it.counterAccountId, it.createdAt) })
            db.accountEventDao().insertAll(b.accountEvents.map { AccountEventEntity(it.id, it.accountId, it.text, it.timestamp) })
            db.billDao().insertAll(b.bills.map { BillEntity(it.id, it.title, it.amount, it.isPaid, d(it.paidDate), d(it.dueDate), it.isMonthly, it.lastPaidYearMonth, it.remarks, it.remind) })
            db.loanDao().insertAll(b.loans.map { LoanEntity(it.id, LoanDirection.valueOf(it.direction), it.person, it.amount, d(it.startDate), d(it.dueDate), it.settled, d(it.settledDate), it.details) })
            db.cartDao().insertAll(b.cart.map { CartItemEntity(it.id, it.name, it.unitPrice, it.quantity, it.checked, it.createdAt) })
            b.investments.forEach { db.investmentDao().insert(InvestmentEntity(it.id, it.title, it.description, it.invested, it.returned, it.startedAt, it.tag)) }
            db.investmentDao().insertEvents(b.investmentEvents.map { InvestmentEventEntity(it.id, it.investmentId, InvestmentEventKind.valueOf(it.kind), it.amount, it.note, it.timestamp) })
            db.quickItemDao().insertAll(b.quickItems.map { QuickItemEntity(it.id, it.name, it.price, it.categoryId, it.accountId, it.sortOrder) })
        }
        settings.update { it.copy(currencySymbol = b.currencySymbol, monthlyBudget = b.monthlyBudget, onboardingDone = true) }
    }

    /** Spreadsheet-friendly list of every visible entry. */
    suspend fun exportCsv(uri: Uri) = withContext(Dispatchers.IO) {
        val accounts = db.accountDao().all().associateBy { it.id }
        val categories = db.categoryDao().all().associateBy { it.id }
        val rows = db.transactionDao().all().sortedByDescending { it.timestamp }
        val sb = StringBuilder("date,time,account,type,amount,category,description,transfer_with\n")
        rows.forEach { t ->
            val dt = t.timestamp.toLocalDateTime()
            sb.append(dt.toLocalDate()).append(',').append(dt.toLocalTime().withNano(0)).append(',')
                .append(csv(accounts[t.accountId]?.name.orEmpty())).append(',').append(t.type.name.lowercase()).append(',')
                .append(Money(t.amount).toPlainString()).append(',').append(csv(t.categoryId?.let { categories[it]?.name }.orEmpty())).append(',')
                .append(csv(t.description)).append(',').append(csv(t.counterAccountId?.let { accounts[it]?.name }.orEmpty())).append('\n')
        }
        context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(sb.toString().toByteArray()) }
    }

    private fun csv(s: String) = if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
}
