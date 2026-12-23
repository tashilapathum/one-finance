package com.tantalum.onefinance.feature.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tantalum.onefinance.R
import com.tantalum.onefinance.app.LocalNavigator
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.AmountText
import com.tantalum.onefinance.core.designsystem.AppCard
import com.tantalum.onefinance.core.designsystem.EmptyState
import com.tantalum.onefinance.core.designsystem.IconBadge
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.designsystem.PrimaryFab
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.designsystem.enterOnce
import com.tantalum.onefinance.core.money.AmountParser
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.domain.model.Account
import com.tantalum.onefinance.feature.common.TabTopBar
import com.tantalum.onefinance.navigation.AccountDetailRoute
import com.tantalum.onefinance.navigation.ProRoute
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(vm: AccountsViewModel = koinViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = LocalNavigator.current
    var creating by remember { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    LaunchedEffect(vm) { vm.created.collect { nav.open(AccountDetailRoute(it)) } }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { TabTopBar(stringResource(R.string.tab_accounts), scroll) },
        floatingActionButton = {
            PrimaryFab(
                label = stringResource(R.string.new_account),
                icon = if (state.canAddBank) Icons.Rounded.Add else Icons.Rounded.Lock,
                onClick = { if (state.canAddBank) creating = true else nav.open(ProRoute) },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, top = padding.calculateTopPadding(), bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item(key = "net") {
                Column(Modifier.padding(vertical = Spacing.sm).enterOnce(0)) {
                    Text(stringResource(R.string.net_worth), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AmountText(state.netWorth, style = AmountStyles.hero)
                }
            }
            state.wallet?.let { w ->
                item(key = w.id) { AccountCard(w, Modifier.enterOnce(1)) { nav.open(AccountDetailRoute(w.id)) } }
            }
            itemsIndexed(state.banks, key = { _, a -> a.id }) { i, a ->
                AccountCard(a, Modifier.animateItem().enterOnce(i + 2)) { nav.open(AccountDetailRoute(a.id)) }
            }
            if (state.banks.isEmpty() && !state.loading) {
                item(key = "empty") {
                    EmptyState(Icons.Rounded.AccountBalance, stringResource(R.string.no_accounts), stringResource(R.string.no_accounts_body),
                        actionLabel = stringResource(R.string.new_account), onAction = { creating = true })
                }
            }
        }
    }

    if (creating) {
        val note = stringResource(R.string.account_created)
        NewAccountSheet(onDismiss = { creating = false }) { name, details, opening ->
            vm.create(name, details, opening, note.format(name)); creating = false
        }
    }
}

@Composable
private fun AccountCard(account: Account, modifier: Modifier = Modifier, onClick: () -> Unit) {
    AppCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(if (account.isWallet) Icons.Rounded.AccountBalanceWallet else Icons.Rounded.AccountBalance, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(account.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = if (account.isWallet) stringResource(R.string.wallet_subtitle) else account.details.ifBlank { stringResource(R.string.bank_account) }
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            AmountText(account.balance, style = AmountStyles.row)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewAccountSheet(
    initialName: String = "",
    initialDetails: String = "",
    showOpening: Boolean = true,
    title: String = stringResource(R.string.new_account),
    onDismiss: () -> Unit,
    onSave: (String, String, Money) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var details by remember { mutableStateOf(initialDetails) }
    var opening by remember { mutableStateOf("") }
    val formatter = LocalMoneyFormatter.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = Spacing.gutter).imePadding().navigationBarsPadding().padding(bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.account_name)) },
                singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            if (showOpening) OutlinedTextField(opening, { opening = it.filter { c -> c.isDigit() || c == '.' || c == ',' || c == '-' } },
                Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.current_balance)) }, singleLine = true,
                prefix = { Text(formatter.symbol) }, textStyle = AmountStyles.row,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(details, { details = it.take(120) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.account_details_hint)) },
                singleLine = true)
            Spacer(Modifier.height(Spacing.xs))
            Button(onClick = { onSave(name, details, AmountParser.parse(opening) ?: Money.ZERO) }, enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.save)) }
        }
    }
}

