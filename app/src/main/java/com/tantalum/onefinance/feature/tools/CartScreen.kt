package com.tantalum.onefinance.feature.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.AmountText
import com.tantalum.onefinance.core.designsystem.AppCard
import com.tantalum.onefinance.core.designsystem.EmptyState
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.designsystem.PrimaryFab
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.designsystem.SwipeDeleteBackground
import com.tantalum.onefinance.core.designsystem.rememberFreshSwipeState
import com.tantalum.onefinance.core.money.AmountParser
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.domain.model.CartItem
import com.tantalum.onefinance.feature.common.AppScaffold
import com.tantalum.onefinance.feature.common.BackTopBar
import org.koin.compose.viewmodel.koinViewModel
import com.tantalum.onefinance.feature.common.FormSheet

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

    AppScaffold(
        topBar = {
            BackTopBar(stringResource(R.string.shopping_cart)) {
                if (state.items.isNotEmpty()) IconButton({ confirmClear = true }) { Icon(Icons.Rounded.DeleteSweep, stringResource(R.string.clear_list)) }
            }
        },
        floatingActionButton = {
            PrimaryFab(stringResource(R.string.add_item), Icons.Rounded.Add, { editing = CartItem(0, "", Money.ZERO, 1, false) },
                Modifier.padding(end = Spacing.gutter - 16.dp)) // Scaffold insets it 16dp; line it up with the cards
        },
        bottomBar = {
            if (state.items.isNotEmpty()) TotalPanel(state.total, state.checkedTotal) { vm.checkout(shopping, logged) }
        },
    ) { padding ->
        if (state.items.isEmpty()) {
            Box(Modifier.padding(padding)) {
                EmptyState(Icons.Rounded.ShoppingCart, stringResource(R.string.cart_empty), stringResource(R.string.cart_empty_body))
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, top = padding.calculateTopPadding() + Spacing.sm,
                bottom = padding.calculateBottomPadding() + 96.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            val row: @Composable LazyItemScope.(CartItem) -> Unit = { item ->
                CartRow(item, Modifier.animateItem(), onClick = { editing = item }, onToggle = { vm.toggle(item) }, onDelete = { vm.delete(item, removed, undo) })
            }
            items(state.toBuy, key = { it.id }) { row(it) }
            if (state.inBasket.isNotEmpty()) item(key = "basket") {
                Text(stringResource(R.string.in_the_basket) + if (state.checkedTotal.isPositive) " · " + f.format(state.checkedTotal) else "", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.animateItem().padding(top = Spacing.md, bottom = Spacing.xs))
            }
            items(state.inBasket, key = { it.id }) { row(it) }
        }
    }

    editing?.let { item ->
        CartItemSheet(item, onDismiss = { editing = null },
            onDelete = if (item.id != 0L) ({ vm.delete(item, removed, undo); editing = null }) else null) { vm.save(it); editing = null }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false }, title = { Text(stringResource(R.string.clear_list_q)) },
        confirmButton = { TextButton({ confirmClear = false; vm.clear(cleared, undo) }) { Text(stringResource(R.string.clear)) } },
        dismissButton = { TextButton({ confirmClear = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartRow(item: CartItem, modifier: Modifier, onClick: () -> Unit, onToggle: () -> Unit, onDelete: () -> Unit) {
    val f = LocalMoneyFormatter.current
    val swipe = rememberFreshSwipeState()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SwipeToDismissBox(
        swipe, modifier = modifier.clip(MaterialTheme.shapes.medium), enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onDelete() },
        backgroundContent = { SwipeDeleteBackground(swipe) },
    ) {
        AppCard(Modifier.fillMaxWidth(), onClick = onClick,
            contentPadding = PaddingValues(start = Spacing.xs, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.sm)) {
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(item.checked, { onToggle() })
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                        color = if (item.checked) muted else MaterialTheme.colorScheme.onSurface)
                    if (item.quantity > 1) Text(
                        if (item.unitPrice.isZero) "× ${item.quantity}" else "${item.quantity} × ${f.format(item.unitPrice)}",
                        style = AmountStyles.small, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!item.total.isZero) {
                    Spacer(Modifier.width(Spacing.md))
                    AmountText(item.total, style = AmountStyles.row, color = if (item.checked) muted else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/** Docked under the list: what everything costs, and logging the ticked part as one expense. One row when wide, to leave landscape room for the list. */
@Composable
private fun TotalPanel(total: Money, ticked: Money, onLog: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding()) {
            if (maxWidth >= 600.dp) {
                Row(Modifier.padding(horizontal = Spacing.gutter, vertical = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    TotalRow(total, Modifier.weight(1f))
                    Spacer(Modifier.width(Spacing.xxl))
                    LogButton(ticked, Modifier.weight(1f), onLog)
                }
            } else {
                Column(Modifier.padding(horizontal = Spacing.gutter, vertical = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    TotalRow(total)
                    LogButton(ticked, Modifier.fillMaxWidth(), onLog)
                }
            }
        }
    }
}

@Composable
private fun LogButton(ticked: Money, modifier: Modifier, onLog: () -> Unit) {
    val f = LocalMoneyFormatter.current
    Button(onLog, modifier.heightIn(min = 52.dp), enabled = ticked.isPositive, shape = MaterialTheme.shapes.medium) {
        Text(if (ticked.isPositive) stringResource(R.string.log_ticked_x, f.format(ticked)) else stringResource(R.string.tick_to_log),
            textAlign = TextAlign.Center)
    }
}

@Composable
private fun TotalRow(total: Money, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.total), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(Spacing.md))
        Spacer(Modifier.weight(1f))
        AmountText(total, style = AmountStyles.large)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartItemSheet(item: CartItem, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (CartItem) -> Unit) {
    val f = LocalMoneyFormatter.current
    var name by remember { mutableStateOf(item.name) }
    var price by remember { mutableStateOf(if (item.unitPrice.isZero) "" else f.formatForInput(item.unitPrice)) }
    var qty by remember { mutableIntStateOf(item.quantity) }
    val quantity = stringResource(R.string.quantity)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (item.id == 0L) focus.requestFocus() }
    fun draft() = item.copy(name = name.trim(), unitPrice = AmountParser.parse(price) ?: Money.ZERO, quantity = qty)
    fun save() { if (name.isNotBlank()) onSave(draft()) }

    FormSheet(onDismiss) {
        Text(stringResource(if (item.id == 0L) R.string.add_item else R.string.edit_item), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth().focusRequester(focus), label = { Text(stringResource(R.string.item)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(price, { price = it.filter { c -> c.isDigit() || c == '.' || c == ',' } }, Modifier.weight(1f),
                label = { Text(stringResource(R.string.price)) }, singleLine = true, prefix = { Text(f.symbol) }, textStyle = AmountStyles.row,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }))
            Spacer(Modifier.width(Spacing.md))
            // The field's label sits 8dp above its box, so nudge the stepper down to line up with the box.
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton({ qty-- }, enabled = qty > 1) { Icon(Icons.Rounded.Remove, stringResource(R.string.less)) }
                Text("$qty", style = AmountStyles.row, textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 40.dp).semantics { contentDescription = "$quantity: $qty" })
                FilledTonalIconButton({ qty++ }, enabled = qty < 999) { Icon(Icons.Rounded.Add, stringResource(R.string.more_qty)) }
            }
        }
        TotalRow(draft().total)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (onDelete != null) OutlinedButton(onDelete, Modifier.height(52.dp), shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            Button(onClick = { save() }, enabled = name.isNotBlank(), modifier = Modifier.weight(1f).height(52.dp), shape = MaterialTheme.shapes.medium) {
                Text(stringResource(R.string.save))
            }
        }
    }
}
