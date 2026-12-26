package com.tantalum.onefinance.feature.quicklist

import com.tantalum.onefinance.feature.common.AppScaffold
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.R
import com.tantalum.onefinance.app.LocalNavigator
import com.tantalum.onefinance.app.UndoBus
import com.tantalum.onefinance.app.UndoMessage
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.AmountText
import com.tantalum.onefinance.core.designsystem.CategoryDot
import com.tantalum.onefinance.core.designsystem.EmptyState
import com.tantalum.onefinance.core.designsystem.IconBadge
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.designsystem.PrimaryFab
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.designsystem.readable
import com.tantalum.onefinance.core.money.AmountParser
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.billing.ProLimits
import com.tantalum.onefinance.data.billing.ProRepository
import com.tantalum.onefinance.data.repository.AccountRepository
import com.tantalum.onefinance.data.repository.CategoryRepository
import com.tantalum.onefinance.data.repository.QuickItemRepository
import com.tantalum.onefinance.domain.model.Account
import com.tantalum.onefinance.domain.model.Category
import com.tantalum.onefinance.domain.model.QuickItem
import com.tantalum.onefinance.feature.common.BackTopBar
import com.tantalum.onefinance.navigation.ProRoute
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

data class QuickListUiState(
    val items: List<QuickItem> = emptyList(),
    val categories: List<Category> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val canAdd: Boolean = true,
)

class QuickListViewModel(private val repo: QuickItemRepository, categories: CategoryRepository, accounts: AccountRepository,
                         pro: ProRepository, private val undoBus: UndoBus) : ViewModel() {
    val state: StateFlow<QuickListUiState> = combine(repo.items, categories.categories, accounts.accounts, pro.isPro) { items, cats, accs, isPro ->
        QuickListUiState(items, cats, accs, isPro || items.size < ProLimits.QUICK_ITEMS)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuickListUiState())

    fun save(item: QuickItem) = viewModelScope.launch { repo.save(item) }
    fun delete(item: QuickItem, text: String, undo: String) = viewModelScope.launch {
        repo.delete(item); undoBus.post(UndoMessage(text, undo) { repo.save(item) })
    }
}

@Composable
fun QuickListScreen(vm: QuickListViewModel = koinViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = LocalNavigator.current
    var editing by remember { mutableStateOf<QuickItem?>(null) }
    AppScaffold(
        topBar = { BackTopBar(stringResource(R.string.quick_list)) },
        floatingActionButton = {
            PrimaryFab(stringResource(R.string.add_item), if (state.canAdd) Icons.Rounded.Add else Icons.Rounded.Lock, {
                if (state.canAdd) editing = QuickItem(0, "", Money.ZERO, null, null, state.items.size) else nav.open(ProRoute)
            })
        },
    ) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 120.dp)) {
            item { Text(stringResource(R.string.quick_list_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.gutter, vertical = Spacing.sm)) }
            if (state.items.isEmpty()) item { EmptyState(Icons.Rounded.Bolt, stringResource(R.string.quick_hint_title), stringResource(R.string.quick_hint_body)) }
            items(state.items, key = { it.id }) { item ->
                Row(Modifier.animateItem().fillMaxWidth().clickable { editing = item }.padding(horizontal = Spacing.gutter, vertical = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.Bolt, item.category?.let { Color(it.color).readable() } ?: MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.bodyLarge)
                        val acc = state.accounts.firstOrNull { it.id == item.accountId }?.name ?: stringResource(R.string.wallet)
                        Text(listOfNotNull(item.category?.name, acc).joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AmountText(item.price, style = AmountStyles.row)
                }
            }
        }
    }
    editing?.let { item -> QuickItemEditor(item, onDismiss = { editing = null }, vm = vm) }
}

/** Adds ([QuickItem.id] = 0) or edits one quick item, from the list or straight from its chip on the Wallet screen. */
@Composable
fun QuickItemEditor(item: QuickItem, onDismiss: () -> Unit, vm: QuickListViewModel = koinViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val removed = stringResource(R.string.item_removed)
    val undo = stringResource(R.string.undo)
    QuickItemDialog(
        item, state, onDismiss,
        onDelete = if (item.id != 0L) ({ vm.delete(item, removed, undo); onDismiss() }) else null,
        onSave = { vm.save(it); onDismiss() },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickItemDialog(item: QuickItem, state: QuickListUiState, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (QuickItem) -> Unit) {
    val f = LocalMoneyFormatter.current
    var name by remember { mutableStateOf(item.name) }
    var price by remember { mutableStateOf(if (item.price.isZero) "" else f.formatForInput(item.price)) }
    var category by remember { mutableStateOf(item.category) }
    var accountId by remember { mutableStateOf(item.accountId) }
    val parsed = AmountParser.parse(price)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (item.id == 0L) R.string.add_item else R.string.edit_item)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.item)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                OutlinedTextField(price, { price = it.filter { c -> c.isDigit() || c == '.' || c == ',' } }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.price)) }, singleLine = true, prefix = { Text(f.symbol) }, textStyle = AmountStyles.row,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                if (state.categories.isNotEmpty()) {
                    Text(stringResource(R.string.category), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        state.categories.forEach { c ->
                            FilterChip(category?.id == c.id, { category = if (category?.id == c.id) null else c }, { Text(c.name) },
                                leadingIcon = { CategoryDot(Color(c.color)) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(c.color).copy(alpha = 0.22f)))
                        }
                    }
                }
                if (state.accounts.size > 1) {
                    Text(stringResource(R.string.pay_from), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        state.accounts.forEach { a ->
                            val selected = (accountId ?: state.accounts.first { it.isWallet }.id) == a.id
                            FilterChip(selected, { accountId = if (a.isWallet) null else a.id }, { Text(a.name) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && parsed != null && parsed.isPositive, onClick = {
                onSave(item.copy(name = name.trim(), price = parsed!!.abs(), category = category, accountId = accountId))
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onDelete) { Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error) }
                TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) }
            }
        },
    )
}
