package com.tantalum.onefinance.feature.tools

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.tantalum.onefinance.feature.common.AppScaffold
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.AmountText
import com.tantalum.onefinance.core.designsystem.AppCard
import com.tantalum.onefinance.core.designsystem.EmptyState
import com.tantalum.onefinance.core.designsystem.FinanceTheme
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.core.designsystem.PrimaryFab
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.money.AmountParser
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.Formats
import com.tantalum.onefinance.data.db.LoanDirection
import com.tantalum.onefinance.domain.model.Bill
import com.tantalum.onefinance.domain.model.Loan
import com.tantalum.onefinance.feature.common.BackTopBar
import com.tantalum.onefinance.feature.common.addToCalendar
import com.tantalum.onefinance.feature.common.toCalendarEvent
import com.tantalum.onefinance.feature.entry.DateChip
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate

/* ------------------------------------------------ Bills ------------------------------------------------ */

@Composable
fun BillsScreen(vm: BillsViewModel = koinViewModel()) {
    val bills by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Bill?>(null) }
    var paying by remember { mutableStateOf<Bill?>(null) }
    val today = LocalDate.now()
    val due = bills.filter { it.isDue(today) }
    val paid = bills.filter { !it.isDue(today) }
    val deleted = stringResource(R.string.bill_deleted)
    val undo = stringResource(R.string.undo)
    val logged = stringResource(R.string.logged_expense)

    AppScaffold(
        topBar = { Column { BackTopBar(stringResource(R.string.bills)); Tabs(tab, listOf(stringResource(R.string.to_pay) + " · ${due.size}", stringResource(R.string.paid))) { tab = it } } },
        floatingActionButton = { PrimaryFab(stringResource(R.string.add_bill), Icons.Rounded.Add, { editing = newBill() }) },
    ) { padding ->
        AnimatedContent(tab, label = "bills-tab", transitionSpec = { Motion.fadeThrough() }) { t ->
            val list = if (t == 0) due else paid
            LazyColumn(contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, top = padding.calculateTopPadding() + Spacing.md, bottom = padding.calculateBottomPadding() + 120.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (list.isEmpty()) item {
                    EmptyState(if (t == 0) Icons.Rounded.TaskAlt else Icons.AutoMirrored.Rounded.ReceiptLong,
                        stringResource(if (t == 0) R.string.bills_none_due else R.string.bills_none_paid),
                        stringResource(if (t == 0) R.string.bills_none_due_body else R.string.bills_none_paid_body))
                }
                items(list, key = { it.id }) { bill ->
                    BillCard(bill, today, Modifier.animateItem(), onClick = { editing = bill },
                        onToggle = { if (bill.isDue(today)) paying = bill else vm.markDue(bill) })
                }
            }
        }
    }

    editing?.let { b ->
        BillSheet(b, onDismiss = { editing = null }, onDelete = if (b.id != 0L) ({ vm.delete(b, deleted, undo); editing = null }) else null) {
            vm.save(it); editing = null
        }
    }
    paying?.let { b ->
        var log by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { paying = null },
            title = { Text(stringResource(R.string.mark_paid_q, b.title)) },
            text = {
                Row(Modifier.clickable { log = !log }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(log, { log = it }); Text(stringResource(R.string.also_log_expense))
                }
            },
            confirmButton = { TextButton({ vm.markPaid(b, log, logged); paying = null }) { Text(stringResource(R.string.mark_paid)) } },
            dismissButton = { TextButton({ paying = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}

private fun newBill() = Bill(0, "", Money.ZERO, false, null, LocalDate.now(), false, null, "", true)

@Composable
private fun BillCard(bill: Bill, today: LocalDate, modifier: Modifier, onClick: () -> Unit, onToggle: () -> Unit) {
    val due = bill.isDue(today)
    val overdue = bill.isOverdue(today)
    AppCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(bill.title, style = MaterialTheme.typography.titleMedium)
                    if (bill.isMonthly) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.Repeat, stringResource(R.string.monthly), Modifier.padding(top = 2.dp).width(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                val sub = when {
                    !due -> bill.paidDate?.let { stringResource(R.string.paid_on, Formats.formatDate(it)) } ?: stringResource(R.string.paid)
                    bill.dueDate == null -> stringResource(R.string.no_due_date)
                    overdue -> stringResource(R.string.overdue_since, Formats.formatDate(bill.dueDate))
                    bill.dueDate == today -> stringResource(R.string.due_today)
                    else -> stringResource(R.string.due_on, Formats.formatDate(bill.dueDate))
                }
                Text(sub, style = MaterialTheme.typography.bodySmall, color = if (overdue) FinanceTheme.colors.expense else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                AmountText(bill.amount, style = AmountStyles.row)
            }
            FilledTonalIconToggleButton(checked = !due, onCheckedChange = { onToggle() }) {
                Icon(Icons.Rounded.Check, stringResource(if (due) R.string.mark_paid else R.string.mark_due))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BillSheet(bill: Bill, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (Bill) -> Unit) {
    val f = LocalMoneyFormatter.current
    var title by remember { mutableStateOf(bill.title) }
    var amount by remember { mutableStateOf(if (bill.amount.isZero) "" else f.formatForInput(bill.amount)) }
    var due by remember { mutableStateOf(bill.dueDate) }
    var monthly by remember { mutableStateOf(bill.isMonthly) }
    var remind by remember { mutableStateOf(bill.remind) }
    var remarks by remember { mutableStateOf(bill.remarks) }
    val context = LocalContext.current
    fun draft() = bill.copy(title = title.trim(), amount = AmountParser.parse(amount)?.abs() ?: Money.ZERO, dueDate = due, isMonthly = monthly,
        remind = remind, remarks = remarks.trim())
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.gutter).imePadding().navigationBarsPadding().padding(bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(stringResource(if (bill.id == 0L) R.string.add_bill else R.string.edit_bill), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(title, { title = it.take(60) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.bill_name)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' } }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.amount)) }, singleLine = true, prefix = { Text(f.symbol) }, textStyle = AmountStyles.row,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.due_date), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                if (due != null) { DateChip(due!!) { due = it }; IconButton({ due = null }) { Icon(Icons.Rounded.Close, stringResource(R.string.clear)) } }
                else OutlinedButton({ due = LocalDate.now() }) { Text(stringResource(R.string.set_date)) }
            }
            draft().toCalendarEvent(context, f)?.let { CalendarButton { context.addToCalendar(it) } }
            ToggleRow(stringResource(R.string.repeats_monthly), monthly) { monthly = it }
            ToggleRow(stringResource(R.string.remind_me), remind) { remind = it }
            OutlinedTextField(remarks, { remarks = it.take(300) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.notes)) })
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (onDelete != null) OutlinedButton(onDelete, Modifier.height(52.dp), shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                Button(onClick = { onSave(draft()) }, enabled = title.isNotBlank(), modifier = Modifier.weight(1f).height(52.dp), shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.save)) }
            }
        }
    }
}

@Composable
private fun CalendarButton(onClick: () -> Unit) {
    OutlinedButton(onClick, Modifier.fillMaxWidth().height(48.dp), shape = MaterialTheme.shapes.medium) {
        Icon(Icons.Rounded.EditCalendar, null, Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.sm))
        Text(stringResource(R.string.add_to_calendar))
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
private fun Tabs(selected: Int, titles: List<String>, onSelect: (Int) -> Unit) {
    PrimaryTabRow(selectedTabIndex = selected, containerColor = Color.Transparent) {
        titles.forEachIndexed { i, t -> Tab(selected == i, { onSelect(i) }, text = { Text(t) }) }
    }
}

/* ------------------------------------------------ Loans ------------------------------------------------ */

@Composable
fun LoansScreen(vm: LoansViewModel = koinViewModel()) {
    val loans by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Loan?>(null) }
    val deleted = stringResource(R.string.loan_deleted)
    val undo = stringResource(R.string.undo)
    val direction = if (tab == 0) LoanDirection.LENT else LoanDirection.BORROWED
    val f = LocalMoneyFormatter.current
    val open = loans.filter { !it.settled }
    val lent = Money(open.filter { it.direction == LoanDirection.LENT }.sumOf { it.amount.minor })
    val owe = Money(open.filter { it.direction == LoanDirection.BORROWED }.sumOf { it.amount.minor })

    AppScaffold(
        topBar = { Column { BackTopBar(stringResource(R.string.loans)); Tabs(tab, listOf(stringResource(R.string.lent_x, f.format(lent)), stringResource(R.string.borrowed_x, f.format(owe)))) { tab = it } } },
        floatingActionButton = { PrimaryFab(stringResource(R.string.add_loan), Icons.Rounded.Add, {
            editing = Loan(0, direction, "", Money.ZERO, LocalDate.now(), null, false, null, "")
        }) },
    ) { padding ->
        AnimatedContent(tab, label = "loan-tab", transitionSpec = { Motion.fadeThrough() }) { t ->
            val list = loans.filter { it.direction == (if (t == 0) LoanDirection.LENT else LoanDirection.BORROWED) }
            LazyColumn(contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, top = padding.calculateTopPadding() + Spacing.md, bottom = padding.calculateBottomPadding() + 120.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (list.isEmpty()) item {
                    EmptyState(Icons.Rounded.Handshake, stringResource(if (t == 0) R.string.no_lent else R.string.no_borrowed), stringResource(R.string.loans_empty_body))
                }
                items(list, key = { it.id }) { loan -> LoanCard(loan, Modifier.animateItem(), { editing = loan }) { vm.toggleSettled(loan) } }
            }
        }
    }
    editing?.let { l ->
        LoanSheet(l, { editing = null }, if (l.id != 0L) ({ vm.delete(l, deleted, undo); editing = null }) else null) { vm.save(it); editing = null }
    }
}

@Composable
private fun LoanCard(loan: Loan, modifier: Modifier, onClick: () -> Unit, onToggle: () -> Unit) {
    val today = LocalDate.now()
    val overdue = !loan.settled && loan.dueDate?.isBefore(today) == true
    AppCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(loan.person, style = MaterialTheme.typography.titleMedium, textDecoration = if (loan.settled) TextDecoration.LineThrough else null)
                val sub = when {
                    loan.settled -> stringResource(R.string.settled_on, loan.settledDate?.let(Formats::formatDate) ?: "")
                    loan.dueDate != null -> stringResource(if (overdue) R.string.overdue_since else R.string.due_on, Formats.formatDate(loan.dueDate))
                    loan.startDate != null -> stringResource(R.string.since, Formats.formatDate(loan.startDate))
                    else -> ""
                }
                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = if (overdue) FinanceTheme.colors.expense else MaterialTheme.colorScheme.onSurfaceVariant)
                if (loan.details.isNotBlank()) Text(loan.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                Spacer(Modifier.height(4.dp))
                AmountText(loan.amount, style = AmountStyles.row)
            }
            FilledTonalIconToggleButton(checked = loan.settled, onCheckedChange = { onToggle() }) {
                Icon(Icons.Rounded.Check, stringResource(if (loan.settled) R.string.mark_open else R.string.mark_settled))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoanSheet(loan: Loan, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (Loan) -> Unit) {
    val f = LocalMoneyFormatter.current
    var direction by remember { mutableStateOf(loan.direction) }
    var person by remember { mutableStateOf(loan.person) }
    var amount by remember { mutableStateOf(if (loan.amount.isZero) "" else f.formatForInput(loan.amount)) }
    var start by remember { mutableStateOf(loan.startDate ?: LocalDate.now()) }
    var due by remember { mutableStateOf(loan.dueDate) }
    var details by remember { mutableStateOf(loan.details) }
    val context = LocalContext.current
    fun draft() = loan.copy(direction = direction, person = person.trim(), amount = AmountParser.parse(amount)?.abs() ?: Money.ZERO,
        startDate = start, dueDate = due, details = details.trim())
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.gutter).imePadding().navigationBarsPadding().padding(bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                LoanDirection.entries.forEachIndexed { i, d ->
                    SegmentedButton(direction == d, { direction = d }, SegmentedButtonDefaults.itemShape(i, 2)) {
                        Text(stringResource(if (d == LoanDirection.LENT) R.string.i_lent else R.string.i_borrowed))
                    }
                }
            }
            OutlinedTextField(person, { person = it.take(50) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.person)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' } }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.amount)) }, singleLine = true, prefix = { Text(f.symbol) }, textStyle = AmountStyles.row,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.date), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                DateChip(start) { start = it }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.pay_back_by), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                if (due != null) { DateChip(due!!) { due = it }; IconButton({ due = null }) { Icon(Icons.Rounded.Close, stringResource(R.string.clear)) } }
                else OutlinedButton({ due = LocalDate.now().plusMonths(1) }) { Text(stringResource(R.string.set_date)) }
            }
            draft().toCalendarEvent(context, f)?.let { CalendarButton { context.addToCalendar(it) } }
            OutlinedTextField(details, { details = it.take(300) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.notes)) })
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (onDelete != null) OutlinedButton(onDelete, Modifier.height(52.dp), shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                Button(onClick = { onSave(draft()) }, enabled = person.isNotBlank() && AmountParser.parse(amount) != null, modifier = Modifier.weight(1f).height(52.dp),
                    shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.save)) }
            }
        }
    }
}
