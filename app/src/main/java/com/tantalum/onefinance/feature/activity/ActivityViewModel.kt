package com.tantalum.onefinance.feature.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.app.UndoBus
import com.tantalum.onefinance.app.UndoMessage
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.DateRanges
import com.tantalum.onefinance.core.time.TimeRange
import com.tantalum.onefinance.core.time.toLocalDate
import com.tantalum.onefinance.data.db.TxType
import com.tantalum.onefinance.data.repository.CategoryRepository
import com.tantalum.onefinance.data.repository.TransactionRepository
import com.tantalum.onefinance.domain.model.Category
import com.tantalum.onefinance.domain.model.Transaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class TypeFilter { ALL, EXPENSE, INCOME, TRANSFER }
enum class DateFilter { ALL, TODAY, YESTERDAY, THIS_WEEK, LAST_WEEK, THIS_MONTH, LAST_MONTH }
enum class SortOrder { NEWEST, OLDEST, LARGEST }

data class ActivityFilters(
    val query: String = "",
    val type: TypeFilter = TypeFilter.ALL,
    val date: DateFilter = DateFilter.ALL,
    /** null in the set stands for uncategorized expenses. */
    val categoryIds: Set<Long?> = emptySet(),
    val sort: SortOrder = SortOrder.NEWEST,
) {
    val active: Boolean get() = type != TypeFilter.ALL || date != DateFilter.ALL || categoryIds.isNotEmpty() || sort != SortOrder.NEWEST
}

data class DaySection(val date: LocalDate, val items: List<Transaction>, val net: Money)

data class ActivityUiState(
    val loading: Boolean = true,
    val filters: ActivityFilters = ActivityFilters(),
    val sections: List<DaySection> = emptyList(),
    /** Flat list used when sorting by amount (no day grouping). */
    val flat: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val totalIn: Money = Money.ZERO,
    val totalOut: Money = Money.ZERO,
    val hasAny: Boolean = false,
)

class ActivityViewModel(
    private val transactions: TransactionRepository,
    categories: CategoryRepository,
    private val undoBus: UndoBus,
) : ViewModel() {
    private val filters = MutableStateFlow(ActivityFilters())

    val state: StateFlow<ActivityUiState> = combine(transactions.feed, categories.categories, filters) { feed, cats, f ->
        val range = f.date.range()
        val q = f.query.trim()
        val filtered = feed.filter { tx ->
            (range == null || tx.timestamp in range) &&
                when (f.type) {
                    TypeFilter.ALL -> true
                    TypeFilter.EXPENSE -> tx.type == TxType.EXPENSE
                    TypeFilter.INCOME -> tx.type == TxType.INCOME
                    TypeFilter.TRANSFER -> tx.type == TxType.TRANSFER
                } &&
                (f.categoryIds.isEmpty() || tx.matchesCategory(f.categoryIds)) &&
                (q.isEmpty() || tx.description.contains(q, true) || tx.category?.name?.contains(q, true) == true ||
                    tx.accountName.contains(q, true) || tx.amount.abs().toPlainString().contains(q))
        }
        val sorted = when (f.sort) {
            SortOrder.NEWEST -> filtered
            SortOrder.OLDEST -> filtered.reversed()
            SortOrder.LARGEST -> filtered.sortedByDescending { it.amount.abs().minor }
        }
        ActivityUiState(
            loading = false, filters = f, categories = cats, hasAny = feed.isNotEmpty(),
            sections = if (f.sort == SortOrder.LARGEST) emptyList() else sorted.groupBy { it.timestamp.toLocalDate() }
                .map { (d, items) -> DaySection(d, items, Money(items.filter { it.type != TxType.TRANSFER }.sumOf { it.amount.minor })) },
            flat = if (f.sort == SortOrder.LARGEST) sorted else emptyList(),
            totalIn = Money(filtered.filter { it.type == TxType.INCOME }.sumOf { it.amount.minor }),
            totalOut = Money(-filtered.filter { it.type == TxType.EXPENSE }.sumOf { it.amount.minor }),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ActivityUiState())

    fun setQuery(q: String) = filters.update { it.copy(query = q) }
    fun setType(t: TypeFilter) = filters.update { it.copy(type = t) }
    fun setDate(d: DateFilter) = filters.update { it.copy(date = d) }
    fun toggleCategory(id: Long?) = filters.update { f -> f.copy(categoryIds = if (id in f.categoryIds) f.categoryIds - id else f.categoryIds + id) }
    fun setSort(s: SortOrder) = filters.update { it.copy(sort = s) }
    fun clearFilters() = filters.update { ActivityFilters(query = it.query) }

    fun delete(tx: Transaction, text: String, undo: String) = viewModelScope.launch {
        val rows = transactions.delete(tx.id)
        undoBus.post(UndoMessage(text, undo) { transactions.restore(rows) })
    }
}

/** Only expenses can have a category, so incomes and transfers are never "uncategorized". */
private fun Transaction.matchesCategory(ids: Set<Long?>) = category?.id in ids && (category != null || type == TxType.EXPENSE)

fun DateFilter.range(today: LocalDate = LocalDate.now()): TimeRange? = when (this) {
    DateFilter.ALL -> null
    DateFilter.TODAY -> DateRanges.day(today)
    DateFilter.YESTERDAY -> DateRanges.day(today.minusDays(1))
    DateFilter.THIS_WEEK -> DateRanges.week(today)
    DateFilter.LAST_WEEK -> DateRanges.week(today.minusWeeks(1))
    DateFilter.THIS_MONTH -> DateRanges.month(today)
    DateFilter.LAST_MONTH -> DateRanges.month(today.minusMonths(1))
}
