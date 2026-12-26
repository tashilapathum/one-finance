package com.tantalum.onefinance.feature.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.app.UndoBus
import com.tantalum.onefinance.app.UndoMessage
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.PeriodKind
import com.tantalum.onefinance.data.db.LoanDirection
import com.tantalum.onefinance.data.repository.AccountRepository
import com.tantalum.onefinance.data.repository.BillRepository
import com.tantalum.onefinance.data.repository.CartRepository
import com.tantalum.onefinance.data.repository.LoanRepository
import com.tantalum.onefinance.data.repository.TransactionRepository
import com.tantalum.onefinance.domain.Summaries
import com.tantalum.onefinance.domain.model.Bill
import com.tantalum.onefinance.domain.model.CartItem
import com.tantalum.onefinance.domain.model.Loan
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ToolsUiState(
    val cartCount: Int = 0,
    val cartTotal: Money = Money.ZERO,
    val billsDue: Int = 0,
    val billsDueTotal: Money = Money.ZERO,
    val nextBill: Bill? = null,
    val overdue: Int = 0,
    val lentOut: Money = Money.ZERO,
    val borrowed: Money = Money.ZERO,
    val monthSpent: Money = Money.ZERO,
)

class ToolsViewModel(cart: CartRepository, bills: BillRepository, loans: LoanRepository, transactions: TransactionRepository) : ViewModel() {
    val state: StateFlow<ToolsUiState> = combine(cart.items, bills.bills, loans.loans, transactions.allIncomeExpense) { c, b, l, tx ->
        val today = LocalDate.now()
        val due = b.filter { it.isDue(today) }
        ToolsUiState(
            cartCount = c.count { !it.checked }, cartTotal = Money(c.filter { !it.checked }.sumOf { it.total.minor }),
            billsDue = due.size, billsDueTotal = Money(due.sumOf { it.amount.minor }),
            nextBill = due.filter { it.dueDate != null }.minByOrNull { it.dueDate!! },
            overdue = due.count { it.isOverdue(today) },
            lentOut = Money(l.filter { !it.settled && it.direction == LoanDirection.LENT }.sumOf { it.amount.minor }),
            borrowed = Money(l.filter { !it.settled && it.direction == LoanDirection.BORROWED }.sumOf { it.amount.minor }),
            monthSpent = Summaries.summarize(tx, PeriodKind.MONTH, today, Money.ZERO).expense,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ToolsUiState())
}

data class CartUiState(val items: List<CartItem> = emptyList()) {
    val total: Money get() = Money(items.sumOf { it.total.minor })
    val checkedTotal: Money get() = Money(items.filter { it.checked }.sumOf { it.total.minor })
    val toBuy: List<CartItem> get() = items.filter { !it.checked }
    val inBasket: List<CartItem> get() = items.filter { it.checked }
}

class CartViewModel(
    private val cart: CartRepository,
    private val accounts: AccountRepository,
    private val transactions: TransactionRepository,
    private val undoBus: UndoBus,
) : ViewModel() {
    val state: StateFlow<CartUiState> = cart.items.map { CartUiState(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CartUiState())

    fun save(item: CartItem) = viewModelScope.launch { cart.save(item) }
    fun toggle(item: CartItem) = viewModelScope.launch { cart.setChecked(item, !item.checked) }
    fun delete(item: CartItem, text: String, undo: String) = viewModelScope.launch {
        cart.delete(item)
        undoBus.post(UndoMessage(text, undo) { cart.save(item) })
    }
    fun clear(text: String, undo: String) = viewModelScope.launch {
        val all = state.value.items
        cart.clear()
        undoBus.post(UndoMessage(text, undo) { cart.restore(all) })
    }

    /** Logs the ticked items as one wallet expense and clears them from the list. */
    fun checkout(description: String, savedText: String) = viewModelScope.launch {
        val total = state.value.checkedTotal
        if (!total.isPositive) return@launch
        transactions.addExpense(accounts.walletId(), total, description, null, System.currentTimeMillis())
        cart.clearChecked()
        undoBus.post(UndoMessage(savedText))
    }
}

class BillsViewModel(private val bills: BillRepository, private val accounts: AccountRepository,
                     private val transactions: TransactionRepository, private val undoBus: UndoBus) : ViewModel() {
    val state: StateFlow<List<Bill>> = bills.bills.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun save(bill: Bill) = viewModelScope.launch { bills.save(bill) }
    fun markPaid(bill: Bill, logExpense: Boolean, savedText: String) = viewModelScope.launch {
        bills.markPaid(bill)
        if (logExpense) {
            transactions.addExpense(accounts.walletId(), bill.amount, bill.title, null, System.currentTimeMillis())
            undoBus.post(UndoMessage(savedText))
        }
    }
    fun markDue(bill: Bill) = viewModelScope.launch { bills.markDue(bill) }
    fun delete(bill: Bill, text: String, undo: String) = viewModelScope.launch {
        bills.delete(bill); undoBus.post(UndoMessage(text, undo) { bills.save(bill) })
    }
}

class LoansViewModel(private val loans: LoanRepository, private val undoBus: UndoBus) : ViewModel() {
    val state: StateFlow<List<Loan>> = loans.loans.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun save(loan: Loan) = viewModelScope.launch { loans.save(loan) }
    fun toggleSettled(loan: Loan) = viewModelScope.launch { loans.setSettled(loan, !loan.settled) }
    fun delete(loan: Loan, text: String, undo: String) = viewModelScope.launch {
        loans.delete(loan); undoBus.post(UndoMessage(text, undo) { loans.save(loan) })
    }
}
