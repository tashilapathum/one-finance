package com.tantalum.onefinance.data.repository

import androidx.room.withTransaction
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.db.AppDatabase
import com.tantalum.onefinance.data.db.InvestmentEntity
import com.tantalum.onefinance.data.db.InvestmentEventEntity
import com.tantalum.onefinance.data.db.InvestmentEventKind
import com.tantalum.onefinance.data.db.QuickItemEntity
import com.tantalum.onefinance.domain.model.Bill
import com.tantalum.onefinance.domain.model.CartItem
import com.tantalum.onefinance.domain.model.Investment
import com.tantalum.onefinance.domain.model.InvestmentEvent
import com.tantalum.onefinance.domain.model.Loan
import com.tantalum.onefinance.domain.model.QuickItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

class BillRepository(private val db: AppDatabase) {
    private val dao = db.billDao()
    val bills: Flow<List<Bill>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun save(bill: Bill): Long = dao.upsert(bill.toEntity())
    suspend fun delete(bill: Bill) = dao.delete(bill.toEntity())

    suspend fun markPaid(bill: Bill, on: LocalDate = LocalDate.now()) {
        val ym = YearMonth.from(on).let { it.year * 100 + it.monthValue }
        val nextDue = if (bill.isMonthly) bill.dueDate?.let { due ->
            var d = due
            while (!d.isAfter(on.withDayOfMonth(on.lengthOfMonth()))) d = d.plusMonths(1)
            d
        } else bill.dueDate
        dao.upsert(bill.copy(isPaid = true, paidDate = on, lastPaidYearMonth = ym, dueDate = nextDue).toEntity())
    }

    suspend fun markDue(bill: Bill) = dao.upsert(bill.copy(isPaid = false, lastPaidYearMonth = null).toEntity())
}

class LoanRepository(private val db: AppDatabase) {
    private val dao = db.loanDao()
    val loans: Flow<List<Loan>> = dao.observeAll().map { list -> list.map { it.toDomain() } }
    suspend fun save(loan: Loan): Long = dao.upsert(loan.toEntity())
    suspend fun delete(loan: Loan) = dao.delete(loan.toEntity())
    suspend fun setSettled(loan: Loan, settled: Boolean) =
        dao.upsert(loan.copy(settled = settled, settledDate = if (settled) LocalDate.now() else null).toEntity())
}

class CartRepository(private val db: AppDatabase) {
    private val dao = db.cartDao()
    val items: Flow<List<CartItem>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun save(item: CartItem): Long = dao.upsert(item.toEntity())

    suspend fun setChecked(item: CartItem, checked: Boolean) = save(item.copy(checked = checked))
    suspend fun delete(item: CartItem) = dao.delete(item.toEntity())
    suspend fun clear() = dao.clear()
    suspend fun clearChecked() = dao.clearChecked()
    suspend fun restore(items: List<CartItem>) = items.forEach { save(it) }
}

class InvestmentRepository(private val db: AppDatabase) {
    private val dao = db.investmentDao()
    val investments: Flow<List<Investment>> = dao.observeAll().map { list -> list.map { it.toDomain() } }
    fun investment(id: Long): Flow<Investment?> = dao.observe(id).map { it?.toDomain() }
    fun events(id: Long): Flow<List<InvestmentEvent>> = dao.observeEvents(id).map { list -> list.map { it.toDomain() } }
    suspend fun count() = dao.count()

    suspend fun create(title: String, description: String, invested: Money, startedAt: Long, tag: String): Long = db.withTransaction {
        val id = dao.insert(InvestmentEntity(title = title.trim(), description = description.trim(), invested = invested.minor,
            startedAt = startedAt, tag = tag.trim()))
        dao.insertEvent(InvestmentEventEntity(investmentId = id, kind = InvestmentEventKind.CREATED, amount = invested.minor, timestamp = System.currentTimeMillis()))
        id
    }

    suspend fun edit(investment: Investment) = db.withTransaction {
        dao.update(InvestmentEntity(investment.id, investment.title.trim(), investment.description.trim(),
            investment.invested.minor, investment.returned.minor, investment.startedAt, investment.tag.trim()))
        dao.insertEvent(InvestmentEventEntity(investmentId = investment.id, kind = InvestmentEventKind.EDITED, timestamp = System.currentTimeMillis()))
    }

    suspend fun addFunds(id: Long, amount: Money) = db.withTransaction {
        val inv = dao.byId(id) ?: return@withTransaction
        dao.update(inv.copy(invested = inv.invested + amount.minor))
        dao.insertEvent(InvestmentEventEntity(investmentId = id, kind = InvestmentEventKind.FUNDS_ADDED, amount = amount.minor, timestamp = System.currentTimeMillis()))
    }

    suspend fun addReturn(id: Long, amount: Money) = db.withTransaction {
        val inv = dao.byId(id) ?: return@withTransaction
        dao.update(inv.copy(returned = inv.returned + amount.minor))
        dao.insertEvent(InvestmentEventEntity(investmentId = id, kind = InvestmentEventKind.RETURN_ADDED, amount = amount.minor, timestamp = System.currentTimeMillis()))
    }

    suspend fun addNote(id: Long, note: String) =
        dao.insertEvent(InvestmentEventEntity(investmentId = id, kind = InvestmentEventKind.NOTE, note = note.trim(), timestamp = System.currentTimeMillis()))

    suspend fun delete(id: Long) { dao.byId(id)?.let { dao.delete(it) } }
}

class QuickItemRepository(private val db: AppDatabase, categories: CategoryRepository) {
    private val dao = db.quickItemDao()
    val items: Flow<List<QuickItem>> = combine(dao.observeAll(), categories.categories) { items, cats ->
        val byId = cats.associateBy { it.id }
        items.map { it.toDomain(byId) }
    }
    suspend fun count() = dao.count()
    suspend fun save(item: QuickItem): Long =
        dao.upsert(QuickItemEntity(item.id, item.name.trim(), item.price.minor, item.category?.id, item.accountId, item.sortOrder))
    suspend fun delete(item: QuickItem) =
        dao.delete(QuickItemEntity(item.id, item.name, item.price.minor, item.category?.id, item.accountId, item.sortOrder))
}
