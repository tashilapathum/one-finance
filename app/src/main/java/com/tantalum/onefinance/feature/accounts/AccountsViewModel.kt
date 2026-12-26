package com.tantalum.onefinance.feature.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.billing.ProLimits
import com.tantalum.onefinance.data.billing.ProRepository
import com.tantalum.onefinance.data.repository.AccountRepository
import com.tantalum.onefinance.data.repository.TransactionRepository
import com.tantalum.onefinance.domain.model.Account
import com.tantalum.onefinance.domain.model.AccountEvent
import com.tantalum.onefinance.domain.model.Transaction
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountsUiState(
    val loading: Boolean = true,
    val wallet: Account? = null,
    val banks: List<Account> = emptyList(),
    val netWorth: Money = Money.ZERO,
    val canAddBank: Boolean = true,
)

class AccountsViewModel(
    private val accounts: AccountRepository,
    pro: ProRepository,
) : ViewModel() {
    val state: StateFlow<AccountsUiState> = combine(accounts.accounts, pro.isPro) { list, isPro ->
        val banks = list.filter { !it.isWallet }
        AccountsUiState(
            loading = false, wallet = list.firstOrNull { it.isWallet }, banks = banks,
            netWorth = Money(list.sumOf { it.balance.minor }),
            canAddBank = isPro || banks.size < ProLimits.BANK_ACCOUNTS,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountsUiState())

    private val _created = Channel<Long>(Channel.BUFFERED)
    val created = _created.receiveAsFlow()

    fun create(name: String, details: String, opening: Money, createdNote: String) = viewModelScope.launch {
        _created.send(accounts.createBank(name, details, opening, createdNote))
    }
}

/** A row in the account timeline: either a real entry or a 1.x activity note. */
sealed interface HistoryItem {
    val timestamp: Long
    data class Entry(val tx: Transaction) : HistoryItem { override val timestamp get() = tx.timestamp }
    data class Note(val event: AccountEvent) : HistoryItem { override val timestamp get() = event.timestamp }
}

data class AccountDetailUiState(
    val loading: Boolean = true,
    val account: Account? = null,
    val history: List<HistoryItem> = emptyList(),
    val otherAccounts: List<Account> = emptyList(),
    val deleted: Boolean = false,
)

class AccountDetailViewModel(
    private val id: Long,
    private val accounts: AccountRepository,
    private val transactions: TransactionRepository,
) : ViewModel() {
    val state: StateFlow<AccountDetailUiState> = combine(
        accounts.account(id), transactions.forAccount(id), accounts.events(id), accounts.accounts,
    ) { account, txs, events, all ->
        AccountDetailUiState(
            loading = false, account = account, deleted = account == null,
            history = (txs.filter { it.type != com.tantalum.onefinance.data.db.TxType.ADJUSTMENT || it.description.isNotBlank() }
                .map { HistoryItem.Entry(it) } + events.map { HistoryItem.Note(it) }).sortedByDescending { it.timestamp },
            otherAccounts = all.filter { it.id != id },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountDetailUiState())

    fun rename(name: String, details: String) = viewModelScope.launch { accounts.updateDetails(id, name, details) }
    fun setBalance(target: Money, note: String) = viewModelScope.launch { transactions.setBalance(id, target, note) }
    fun delete() = viewModelScope.launch { accounts.delete(id) }
}
