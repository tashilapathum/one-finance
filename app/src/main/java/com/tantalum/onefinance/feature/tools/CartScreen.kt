package com.tantalum.onefinance.feature.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.tantalum.onefinance.core.designsystem.EmptyState
import com.tantalum.onefinance.core.designsystem.FinanceTheme
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.designsystem.PrimaryFab
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.money.AmountParser
import com.tantalum.onefinance.domain.model.CartItem
import com.tantalum.onefinance.feature.common.BackTopBar
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(vm: CartViewModel = koinViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<CartItem?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val f = LocalMoneyFormatter.current
    val removed = stringResource(R.string.item_removed)
    val cleared = stringResource(R.string.list_cleared)
    val undo = stringResource(R.string.undo)
    val shopping = stringResource(R.string.shopping)
    val logged = stringResource(R.string.logged_expense)

    Scaffold(
        topBar = {
            BackTopBar(stringResource(R.string.shopping_cart)) {
                if (state.items.isNotEmpty()) IconButton({ confirmClear = true }) { Icon(Icons.Rounded.DeleteSweep, stringResource(R.string.clear_list)) }
            }
        },
        floatingActionButton = {
            PrimaryFab(stringResource(R.string.add_item), Icons.Rounded.Add, { editing = CartItem(0, "", com.tantalum.onefinance.core.money.Money.ZERO, 1, false) },
                Modifier.padding(bottom = if (state.items.isNotEmpty()) 96.dp else 0.dp))
        },
        bottomBar = {
            if (state.items.isNotEmpty()) Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.gutter, vertical = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.total), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AmountText(state.total, style = AmountStyles.large)
                        if (state.checkedTotal.isPositive) Text(stringResource(R.string.in_cart_x, f.format(state.checkedTotal)),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = { vm.checkout(shopping, logged) }, enabled = state.checkedTotal.isPositive) { Text(stringResource(R.string.log_ticked)) }
                }
            }
        },
    ) { padding ->
        if (state.items.isEmpty()) {
            Box(Modifier.padding(padding)) {
                EmptyState(Icons.Rounded.ShoppingCart, stringResource(R.string.cart_empty), stringResource(R.string.cart_empty_body))
            }
        }
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp)) {
            items(state.items, key = { it.id }) { item ->
                val swipe = com.tantalum.onefinance.core.designsystem.rememberFreshSwipeState()
                SwipeToDismissBox(
                    swipe, modifier = Modifier.animateItem(), enableDismissFromStartToEnd = false,
                    onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) vm.delete(item, removed, undo) },
                    backgroundContent = {
                        Box(Modifier.fillMaxSize().background(FinanceTheme.colors.expenseContainer).padding(horizontal = Spacing.gutter), contentAlignment = Alignment.CenterEnd) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = FinanceTheme.colors.expense)
                        }
                    },
                ) {
                    Row(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).clickable { editing = item }
                            .padding(start = Spacing.sm, end = Spacing.gutter, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(item.checked, { vm.toggle(item) })
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.bodyLarge,
                                textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                                color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                            Text("${f.format(item.unitPrice)} × ${item.quantity}", style = AmountStyles.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        AmountText(item.total, style = AmountStyles.row)
                    }
                }
            }
        }
    }

    editing?.let { item -> CartItemDialog(item, { editing = null }) { vm.save(it); editing = null } }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false }, title = { Text(stringResource(R.string.clear_list_q)) },
        confirmButton = { TextButton({ confirmClear = false; vm.clear(cleared, undo) }) { Text(stringResource(R.string.clear)) } },
        dismissButton = { TextButton({ confirmClear = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun CartItemDialog(item: CartItem, onDismiss: () -> Unit, onSave: (CartItem) -> Unit) {
    val f = LocalMoneyFormatter.current
    var name by remember { mutableStateOf(item.name) }
    var price by remember { mutableStateOf(if (item.unitPrice.isZero) "" else f.formatForInput(item.unitPrice)) }
    var qty by remember { mutableIntStateOf(item.quantity) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (item.id == 0L) R.string.add_item else R.string.edit_item)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.item)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                OutlinedTextField(price, { price = it.filter { c -> c.isDigit() || c == '.' || c == ',' } }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.price)) }, singleLine = true, prefix = { Text(f.symbol) }, textStyle = AmountStyles.row,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.quantity), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    IconButton({ if (qty > 1) qty-- }) { Icon(Icons.Rounded.Remove, stringResource(R.string.less)) }
                    Text("$qty", style = AmountStyles.large, modifier = Modifier.width(48.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    IconButton({ if (qty < 999) qty++ }) { Icon(Icons.Rounded.Add, stringResource(R.string.more_qty)) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                onSave(item.copy(name = name.trim(), unitPrice = AmountParser.parse(price) ?: com.tantalum.onefinance.core.money.Money.ZERO, quantity = qty))
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
