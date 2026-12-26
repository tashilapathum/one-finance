package com.tantalum.onefinance.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.DateRanges
import com.tantalum.onefinance.core.time.PeriodKind
import com.tantalum.onefinance.data.prefs.SettingsRepository
import com.tantalum.onefinance.data.repository.TransactionRepository
import com.tantalum.onefinance.domain.PeriodSummary
import com.tantalum.onefinance.domain.Summaries
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate

data class ReportsUiState(
    val kind: PeriodKind = PeriodKind.MONTH,
    val date: LocalDate = LocalDate.now(),
    val summary: PeriodSummary? = null,
) {
    val canGoForward: Boolean get() = DateRanges.of(kind, DateRanges.next(kind, date)).startMillis <= System.currentTimeMillis()
}

class ReportsViewModel(initialKind: PeriodKind, transactions: TransactionRepository, settings: SettingsRepository) : ViewModel() {
    private val selection = MutableStateFlow(initialKind to LocalDate.now())

    val state: StateFlow<ReportsUiState> = combine(transactions.allIncomeExpense, settings.settings, selection) { all, s, (kind, date) ->
        ReportsUiState(kind, date, Summaries.summarize(all, kind, date, Money(s.monthlyBudget)))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUiState(initialKind))

    fun setKind(kind: PeriodKind) = selection.update { kind to LocalDate.now() }
    fun previous() = selection.update { (k, d) -> k to DateRanges.previous(k, d) }
    fun next() = selection.update { (k, d) -> k to DateRanges.next(k, d).coerceAtMost(LocalDate.now()) }
    fun pick(date: LocalDate) = selection.update { (k, _) -> k to date }
}

private fun LocalDate.coerceAtMost(max: LocalDate) = if (isAfter(max)) max else this
