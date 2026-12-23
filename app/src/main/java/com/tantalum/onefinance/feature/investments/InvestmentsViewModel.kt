package com.tantalum.onefinance.feature.investments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.billing.ProLimits
import com.tantalum.onefinance.data.billing.ProRepository
import com.tantalum.onefinance.data.repository.InvestmentRepository
import com.tantalum.onefinance.domain.model.Investment
import com.tantalum.onefinance.domain.model.InvestmentEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class InvestmentSort { RECENT, PROFITABLE, RETURN, LONGEST }

data class InvestmentsUiState(
    val loading: Boolean = true,
    val items: List<Investment> = emptyList(),
    val sort: InvestmentSort = InvestmentSort.RECENT,
    val tags: List<String> = emptyList(),
    val tag: String? = null,
    val invested: Money = Money.ZERO,
    val value: Money = Money.ZERO,
    val canAdd: Boolean = true,
) {
    val profit: Money get() = value - invested
}

class InvestmentsViewModel(private val repo: InvestmentRepository, pro: ProRepository) : ViewModel() {
    private val sort = MutableStateFlow(InvestmentSort.RECENT)
    private val tag = MutableStateFlow<String?>(null)

    val state: StateFlow<InvestmentsUiState> = combine(repo.investments, sort, tag, pro.isPro) { list, s, t, isPro ->
        val filtered = if (t == null) list else list.filter { it.tag.equals(t, true) }
        val sorted = when (s) {
            InvestmentSort.RECENT -> filtered.sortedByDescending { it.id }
            InvestmentSort.PROFITABLE -> filtered.sortedByDescending { it.profitPercent }
            InvestmentSort.RETURN -> filtered.sortedByDescending { it.value.minor }
            InvestmentSort.LONGEST -> filtered.sortedBy { it.startedAt }
        }
        InvestmentsUiState(
            loading = false, items = sorted, sort = s, tag = t,
            tags = list.map { it.tag.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() },
            invested = Money(filtered.sumOf { it.invested.minor }), value = Money(filtered.sumOf { it.value.minor }),
            canAdd = isPro || list.size < ProLimits.INVESTMENTS,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InvestmentsUiState())

    fun setSort(s: InvestmentSort) { sort.value = s }
    fun setTag(t: String?) { tag.value = if (tag.value == t) null else t }

    fun create(title: String, description: String, invested: Money, startedAt: Long, tag: String) =
        viewModelScope.launch { repo.create(title, description, invested, startedAt, tag) }
}

data class InvestmentDetailUiState(
    val loading: Boolean = true,
    val investment: Investment? = null,
    val events: List<InvestmentEvent> = emptyList(),
)

class InvestmentDetailViewModel(private val id: Long, private val repo: InvestmentRepository) : ViewModel() {
    val state: StateFlow<InvestmentDetailUiState> = combine(repo.investment(id), repo.events(id)) { inv, ev ->
        InvestmentDetailUiState(false, inv, ev)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InvestmentDetailUiState())

    fun addFunds(m: Money) = viewModelScope.launch { repo.addFunds(id, m) }
    fun addReturn(m: Money) = viewModelScope.launch { repo.addReturn(id, m) }
    fun addNote(note: String) = viewModelScope.launch { repo.addNote(id, note) }
    fun edit(i: Investment) = viewModelScope.launch { repo.edit(i) }
    fun delete() = viewModelScope.launch { repo.delete(id) }
}
