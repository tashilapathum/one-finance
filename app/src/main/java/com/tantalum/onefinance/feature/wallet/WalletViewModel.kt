package com.tantalum.onefinance.feature.wallet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.app.UndoBus
import com.tantalum.onefinance.app.UndoMessage
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.PeriodKind
import com.tantalum.onefinance.data.billing.ProRepository
import com.tantalum.onefinance.data.prefs.SettingsRepository
import com.tantalum.onefinance.data.repository.AccountRepository
import com.tantalum.onefinance.data.repository.QuickItemRepository
import com.tantalum.onefinance.data.repository.TransactionRepository
import com.tantalum.onefinance.domain.PeriodSummary
import com.tantalum.onefinance.domain.Summaries
import com.tantalum.onefinance.domain.model.Account
import com.tantalum.onefinance.domain.model.QuickItem
import com.tantalum.onefinance.domain.model.Transaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class WalletUiState(
    val loading: Boolean = true,
    val wallet: Account? = null,
    val netWorth: Money = Money.ZERO,
    val hasBanks: Boolean = false,
    val quickItems: List<QuickItem> = emptyList(),
    val showQuickHint: Boolean = false,
    val period: PeriodKind = PeriodKind.DAY,
    val summary: PeriodSummary? = null,
    val recent: List<Transaction> = emptyList(),
    val showProBadge: Boolean = false,
)

class WalletViewModel(
    accounts: AccountRepository,
    private val transactions: TransactionRepository,
    quickItems: QuickItemRepository,
    private val settings: SettingsRepository,
    private val undoBus: UndoBus,
    pro: ProRepository,
) : ViewModel() {

    private val period = MutableStateFlow(PeriodKind.DAY)

    val state: StateFlow<WalletUiState> = combine(
        accounts.accounts, transactions.allIncomeExpense, transactions.feed, quickItems.items, combine(settings.settings, period, pro.isPro, ::Triple),
    ) { accs, incomeExpense, feed, quick, (s, p, isPro) ->
        WalletUiState(
            loading = false,
            wallet = accs.firstOrNull { it.isWallet },
            netWorth = Money(accs.sumOf { it.balance.minor }),
            hasBanks = accs.any { !it.isWallet },
            quickItems = quick,
            showQuickHint = quick.isEmpty() && !s.quickListHintDismissed,
            period = p,
            summary = Summaries.summarize(incomeExpense, p, LocalDate.now(), Money(s.monthlyBudget)),
            recent = feed.take(5),
            showProBadge = !isPro,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WalletUiState())

    fun setPeriod(p: PeriodKind) { period.value = p }

    fun dismissQuickHint() = viewModelScope.launch { settings.update { it.copy(quickListHintDismissed = true) } }

    fun logQuickItem(item: QuickItem, savedText: String, undoText: String) = viewModelScope.launch {
        val account = item.accountId ?: state.value.wallet?.id ?: return@launch
        val id = transactions.addExpense(account, item.price, item.name, item.category?.id, System.currentTimeMillis())
        undoBus.post(UndoMessage(savedText, undoText) { transactions.delete(id) })
    }

    fun setWalletBalance(target: Money, note: String) = viewModelScope.launch {
        val id = state.value.wallet?.id ?: return@launch
        transactions.setBalance(id, target, note)
    }
}
