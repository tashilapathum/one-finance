package com.tantalum.onefinance.feature.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tantalum.onefinance.R
import com.tantalum.onefinance.app.LocalNavigator
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.EmptyState
import com.tantalum.onefinance.core.designsystem.FinanceTheme
import com.tantalum.onefinance.core.designsystem.IconBadge
import com.tantalum.onefinance.core.designsystem.RollingAmount
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.designsystem.enterOnce
import com.tantalum.onefinance.core.time.Formats
import com.tantalum.onefinance.feature.common.AmountDialog
import com.tantalum.onefinance.feature.common.BackTopBar
import com.tantalum.onefinance.feature.common.TransactionListItem
import com.tantalum.onefinance.feature.entry.EntryKind
import com.tantalum.onefinance.feature.entry.EntryRequest
import com.tantalum.onefinance.feature.entry.TransactionSheet
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDetailScreen(id: Long, vm: AccountDetailViewModel = koinViewModel(key = "acc$id") { parametersOf(id) }) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = LocalNavigator.current
    val account = state.account
    var entry by remember { mutableStateOf<EntryRequest?>(null) }
    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var settingBalance by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val adjustNote = stringResource(R.string.balance_adjusted)

    LaunchedEffect(state.deleted) { if (state.deleted && !state.loading) nav.back() }
    if (account == null) return
    val walletId = state.otherAccounts.firstOrNull { it.isWallet }?.id

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            BackTopBar(account.name, scroll) {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.more)) }
                DropdownMenu(menu, { menu = false }) {
                    if (!account.isWallet) DropdownMenuItem({ Text(stringResource(R.string.edit_account)) }, { menu = false; editing = true },
                        leadingIcon = { Icon(Icons.Rounded.Edit, null) })
                    DropdownMenuItem({ Text(stringResource(R.string.set_balance)) }, { menu = false; settingBalance = true },
                        leadingIcon = { Icon(Icons.Rounded.Tune, null) })
                    if (!account.isWallet) DropdownMenuItem({ Text(stringResource(R.string.delete_account)) }, { menu = false; confirmDelete = true },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) })
                }
            }
        },
    ) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp)) {
            item(key = "head") {
                Column(Modifier.padding(horizontal = Spacing.gutter, vertical = Spacing.md).enterOnce(0)) {
                    Text(stringResource(R.string.balance), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    RollingAmount(account.balance, style = AmountStyles.hero)
                    if (account.details.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(account.details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item(key = "actions") {
                Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.gutter, vertical = Spacing.sm).enterOnce(1),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    val id = account.id
                    if (account.isWallet) {
                        Action(stringResource(R.string.expense), Icons.Rounded.ArrowUpward, Modifier.weight(1f)) { entry = EntryRequest(EntryKind.EXPENSE, id, lockKind = true) }
                        Action(stringResource(R.string.income), Icons.Rounded.ArrowDownward, Modifier.weight(1f)) { entry = EntryRequest(EntryKind.INCOME, id, lockKind = true) }
                    } else {
                        Action(stringResource(R.string.deposit), Icons.Rounded.ArrowDownward, Modifier.weight(1f)) { entry = EntryRequest(EntryKind.INCOME, id, lockKind = true, title = R.string.deposit) }
                        Action(stringResource(R.string.pay), Icons.Rounded.Payments, Modifier.weight(1f)) { entry = EntryRequest(EntryKind.EXPENSE, id, lockKind = true, title = R.string.pay) }
                        if (walletId != null) Action(stringResource(R.string.withdraw), Icons.Rounded.ArrowUpward, Modifier.weight(1f)) {
                            entry = EntryRequest(EntryKind.TRANSFER, id, transferToId = walletId, lockKind = true, title = R.string.withdraw_to_wallet)
                        }
                    }
                    if (state.otherAccounts.isNotEmpty()) Action(stringResource(R.string.transfer), Icons.Rounded.SwapHoriz, Modifier.weight(1f)) {
                        entry = EntryRequest(EntryKind.TRANSFER, id, lockKind = true)
                    }
                }
            }
            item(key = "h") {
                Text(stringResource(R.string.history), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = Spacing.gutter, top = Spacing.lg, bottom = Spacing.xs))
            }
            if (state.history.isEmpty()) item(key = "empty") {
                EmptyState(Icons.Rounded.History, stringResource(R.string.no_history), stringResource(R.string.no_history_body))
            }
            items(state.history, key = { when (it) { is HistoryItem.Entry -> "t${it.tx.id}"; is HistoryItem.Note -> "n${it.event.id}" } }) { item ->
                when (item) {
                    is HistoryItem.Entry -> TransactionListItem(item.tx, Modifier.animateItem(), showAccount = false, showDate = true,
                        onClick = if (item.tx.type == com.tantalum.onefinance.data.db.TxType.ADJUSTMENT) null else ({ entry = EntryRequest(edit = item.tx) }))
                    is HistoryItem.Note -> NoteRow(item.event.text, item.event.timestamp)
                }
            }
        }
    }

    entry?.let { TransactionSheet(it) { entry = null } }
    if (editing) NewAccountSheet(account.name, account.details, showOpening = false, title = stringResource(R.string.edit_account),
        onDismiss = { editing = false }) { n, d, _ -> vm.rename(n, d); editing = false }
    if (settingBalance) AmountDialog(stringResource(R.string.set_balance), account.balance, { settingBalance = false },
        { vm.setBalance(it, adjustNote); settingBalance = false }, message = stringResource(R.string.set_balance_body), allowZero = true)
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.delete_account_q, account.name)) },
        text = { Text(stringResource(R.string.delete_account_body)) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete() }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun Action(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = modifier.height(64.dp), shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(4.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun NoteRow(text: String, timestamp: Long) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.gutter, vertical = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(Icons.Rounded.History, FinanceTheme.colors.transfer)
        Spacer(Modifier.width(Spacing.md))
        Column {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            Text(Formats.formatDateTime(timestamp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
