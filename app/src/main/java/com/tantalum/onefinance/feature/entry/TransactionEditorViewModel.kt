package com.tantalum.onefinance.feature.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.core.money.AmountParser
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.atTimeOf
import com.tantalum.onefinance.core.time.toLocalDate
import com.tantalum.onefinance.data.db.TxType
import com.tantalum.onefinance.data.prefs.SettingsRepository
import com.tantalum.onefinance.data.repository.AccountRepository
import com.tantalum.onefinance.data.repository.CategoryRepository
import com.tantalum.onefinance.data.repository.TransactionEdit
import com.tantalum.onefinance.data.repository.TransactionRepository
import com.tantalum.onefinance.data.db.TransactionEntity
import com.tantalum.onefinance.domain.model.Account
import com.tantalum.onefinance.domain.model.Category
import com.tantalum.onefinance.domain.model.Transaction
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class EntryKind { EXPENSE, INCOME, TRANSFER }

/** What the sheet should open with. */
data class EntryRequest(
    val kind: EntryKind = EntryKind.EXPENSE,
    /** Account the money comes from (expense/transfer) or goes to (income). null = wallet. */
    val accountId: Long? = null,
    val transferToId: Long? = null,
    /** Edit an existing entry instead of creating one. */
    val edit: Transaction? = null,
    val lockKind: Boolean = false,
    val amount: Money? = null,
    /** Sheet title when [lockKind] (e.g. "Deposit", "Withdraw"). */
    val title: Int? = null,
)

enum class EntryError { AMOUNT, SAME_ACCOUNT, NO_TARGET, INSUFFICIENT }

data class EntryUiState(
    val kind: EntryKind = EntryKind.EXPENSE,
    val amountText: String = "",
    val description: String = "",
    val categoryId: Long? = null,
    val fromId: Long? = null,
    val toId: Long? = null,
    val date: LocalDate = LocalDate.now(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val error: EntryError? = null,
    val isEdit: Boolean = false,
    val lockKind: Boolean = false,
    /** Opened from an account screen: that account is fixed. */
    val lockFrom: Boolean = false,
    /** Target preset (withdraw to wallet): fixed too. */
    val lockTo: Boolean = false,
    val title: Int? = null,
) {
    val amount: Money? get() = AmountParser.parse(amountText)?.abs()
    val canTransfer: Boolean get() = accounts.size > 1
    val matchingSuggestions: List<String>
        get() = if (description.isBlank()) suggestions.take(6)
        else suggestions.filter { it.contains(description, ignoreCase = true) && !it.equals(description, ignoreCase = true) }.take(6)
}

sealed interface EntryEvent {
    data object Saved : EntryEvent
    data class Deleted(val rows: List<TransactionEntity>) : EntryEvent
}

class TransactionEditorViewModel(
    private val request: EntryRequest,
    private val accounts: AccountRepository,
    categories: CategoryRepository,
    private val transactions: TransactionRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(initial())
    val state: StateFlow<EntryUiState> = _state.asStateFlow()

    private val _events = Channel<EntryEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var editTime: Long = request.edit?.timestamp ?: System.currentTimeMillis()

    init {
        viewModelScope.launch {
            combine(accounts.accounts, categories.categories) { a, c -> a to c }.collect { (accs, cats) ->
                _state.update { s ->
                    val walletId = accs.firstOrNull { it.isWallet }?.id
                    s.copy(
                        accounts = accs, categories = cats,
                        fromId = s.fromId ?: walletId,
                        toId = s.toId ?: if (s.kind == EntryKind.TRANSFER) accs.firstOrNull { it.id != (s.fromId ?: walletId) }?.id else null,
                    )
                }
            }
        }
        loadSuggestions()
    }

    private fun initial(): EntryUiState {
        val e = request.edit
        if (e != null) {
            val kind = when (e.type) {
                TxType.INCOME -> EntryKind.INCOME
                TxType.TRANSFER -> EntryKind.TRANSFER
                else -> EntryKind.EXPENSE
            }
            val (from, to) = if (kind == EntryKind.TRANSFER) {
                if (e.amount.isNegative) e.accountId to e.counterAccountId else e.counterAccountId to e.accountId
            } else e.accountId to null
            return EntryUiState(
                kind = kind, amountText = com.tantalum.onefinance.core.money.MoneyFormatter("").formatForInput(e.amount.abs()),
                description = e.description, categoryId = e.category?.id, fromId = from, toId = to,
                date = e.timestamp.toLocalDate(), isEdit = true, lockKind = true,
            )
        }
        return EntryUiState(kind = request.kind, fromId = request.accountId, toId = request.transferToId, lockKind = request.lockKind,
            lockFrom = request.lockKind && request.accountId != null, lockTo = request.transferToId != null, title = request.title,
            amountText = request.amount?.let { com.tantalum.onefinance.core.money.MoneyFormatter("").formatForInput(it) }.orEmpty())
    }

    private fun loadSuggestions() = viewModelScope.launch {
        val type = when (_state.value.kind) { EntryKind.INCOME -> TxType.INCOME; EntryKind.TRANSFER -> TxType.TRANSFER; else -> TxType.EXPENSE }
        _state.update { it.copy(suggestions = transactions.suggestions(type)) }
    }

    fun setKind(kind: EntryKind) {
        _state.update { s ->
            s.copy(kind = kind, error = null,
                toId = if (kind == EntryKind.TRANSFER) s.toId ?: s.accounts.firstOrNull { it.id != s.fromId }?.id else null)
        }
        loadSuggestions()
    }

    fun setAmount(text: String) {
        val clean = text.filter { it.isDigit() || it == '.' || it == ',' }.take(15)
        _state.update { it.copy(amountText = clean, error = if (it.error == EntryError.AMOUNT) null else it.error) }
    }

    fun setDescription(text: String) = _state.update { it.copy(description = text.take(200)) }
    fun setCategory(id: Long?) = _state.update { it.copy(categoryId = if (it.categoryId == id) null else id) }
    fun setFrom(id: Long) = _state.update { s -> s.copy(fromId = id, toId = if (s.toId == id) s.accounts.firstOrNull { it.id != id }?.id else s.toId, error = null) }
    fun setTo(id: Long) = _state.update { it.copy(toId = id, error = null) }
    fun setDate(date: LocalDate) = _state.update { it.copy(date = date) }

    fun save() = viewModelScope.launch {
        val s = _state.value
        val amount = s.amount
        if (amount == null || amount.isZero) { fail(EntryError.AMOUNT); return@launch }
        val from = s.fromId ?: accounts.walletId()
        val timestamp = if (s.date == LocalDate.now() && !s.isEdit) System.currentTimeMillis() else s.date.atTimeOf(editTime)

        if (s.kind != EntryKind.INCOME && !settings.current().allowNegativeBalance) {
            val balance = s.accounts.firstOrNull { it.id == from }?.balance ?: Money.ZERO
            val already = if (s.isEdit && request.edit?.accountId == from) request.edit.amount.abs() else Money.ZERO
            if (balance + already - amount < Money.ZERO && s.accounts.firstOrNull { it.id == from }?.isWallet == true) {
                fail(EntryError.INSUFFICIENT); return@launch
            }
        }

        val edit = request.edit
        if (edit != null) {
            transactions.update(edit.id, TransactionEdit(amount, s.description, s.categoryId, timestamp))
        } else when (s.kind) {
            EntryKind.EXPENSE -> transactions.addExpense(from, amount, s.description, s.categoryId, timestamp)
            EntryKind.INCOME -> transactions.addIncome(from, amount, s.description, null, timestamp)
            EntryKind.TRANSFER -> {
                val to = s.toId ?: run { fail(EntryError.NO_TARGET); return@launch }
                if (to == from) { fail(EntryError.SAME_ACCOUNT); return@launch }
                transactions.transfer(from, to, amount, s.description, timestamp)
            }
        }
        _events.send(EntryEvent.Saved)
    }

    fun delete() = viewModelScope.launch {
        val edit = request.edit ?: return@launch
        val rows = transactions.delete(edit.id)
        _events.send(EntryEvent.Deleted(rows))
    }

    private fun fail(error: EntryError) = _state.update { it.copy(error = error) }

}
