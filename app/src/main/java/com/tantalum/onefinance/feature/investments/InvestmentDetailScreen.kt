package com.tantalum.onefinance.feature.investments

import com.tantalum.onefinance.feature.common.AppScaffold
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tantalum.onefinance.R
import com.tantalum.onefinance.app.LocalNavigator
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.AmountText
import com.tantalum.onefinance.core.designsystem.AppCard
import com.tantalum.onefinance.core.designsystem.FinanceTheme
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.designsystem.enterOnce
import com.tantalum.onefinance.core.time.Formats
import com.tantalum.onefinance.data.db.InvestmentEventKind
import com.tantalum.onefinance.domain.model.InvestmentEvent
import com.tantalum.onefinance.feature.common.AmountDialog
import com.tantalum.onefinance.feature.common.BackTopBar
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvestmentDetailScreen(id: Long, vm: InvestmentDetailViewModel = koinViewModel(key = "inv$id") { parametersOf(id) }) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = LocalNavigator.current
    val inv = state.investment
    var dialog by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf(false) }

    LaunchedEffect(state.loading, inv) { if (!state.loading && inv == null) nav.back() }
    if (inv == null) return

    AppScaffold(topBar = {
        BackTopBar(inv.title) {
            IconButton(onClick = { editing = true }) { Icon(Icons.Rounded.Edit, stringResource(R.string.edit)) }
            IconButton(onClick = { dialog = "delete" }) { Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.delete)) }
        }
    }) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 32.dp, start = Spacing.gutter, end = Spacing.gutter),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            item(key = "stats") {
                AppCard(Modifier.fillMaxWidth().enterOnce(0)) {
                    if (inv.tag.isNotBlank() || inv.description.isNotBlank()) {
                        Text(listOfNotNull(inv.tag.takeIf { it.isNotBlank() }?.let { "#$it" }, inv.description.takeIf { it.isNotBlank() }).joinToString("  "),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(Spacing.md))
                    }
                    Text(stringResource(R.string.current_value), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AmountText(inv.value, style = AmountStyles.hero, autoSize = true)
                    Spacer(Modifier.height(Spacing.md))
                    Row {
                        Column(Modifier.weight(1f).padding(end = Spacing.sm)) {
                            Text(stringResource(R.string.invested), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(inv.invested, style = AmountStyles.row, autoSize = true)
                        }
                        Column(Modifier.weight(1f).padding(end = Spacing.sm)) {
                            Text(stringResource(R.string.profit), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (inv.hasReturn) {
                                AmountText(inv.profit, style = AmountStyles.row, signed = true, colorize = true, autoSize = true)
                                Text(String.format(com.tantalum.onefinance.core.designsystem.currentLocale(), "%+.1f%%", inv.profitPercent), style = AmountStyles.small,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else Text(stringResource(R.string.no_return_yet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(Modifier.weight(0.8f)) {
                            Text(stringResource(R.string.held), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(durationLabel(inv.startedAt), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            item(key = "actions") {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.enterOnce(1)) {
                    StackedAction(stringResource(R.string.add_funds), Icons.Rounded.Add, Modifier.weight(1f)) { dialog = "funds" }
                    StackedAction(stringResource(R.string.add_return), Icons.Rounded.TrendingUp, Modifier.weight(1f)) { dialog = "return" }
                    StackedAction(stringResource(R.string.note), Icons.Rounded.NoteAdd, Modifier.weight(1f)) { dialog = "note" }
                }
            }
            item(key = "h") { Text(stringResource(R.string.history), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = Spacing.sm)) }
            itemsIndexed(state.events, key = { _, e -> e.id }) { i, e -> TimelineRow(e, first = i == 0, last = i == state.events.lastIndex) }
        }
    }

    when (dialog) {
        "funds" -> AmountDialog(stringResource(R.string.add_funds), null, { dialog = null }, { vm.addFunds(it); dialog = null },
            message = stringResource(R.string.add_funds_body), confirmLabel = stringResource(R.string.add))
        "return" -> AmountDialog(stringResource(R.string.add_return), null, { dialog = null }, { vm.addReturn(it); dialog = null },
            message = stringResource(R.string.add_return_body), confirmLabel = stringResource(R.string.add))
        "note" -> NoteDialog({ dialog = null }) { vm.addNote(it); dialog = null }
        "delete" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.delete_investment_q)) },
            text = { Text(stringResource(R.string.delete_investment_body)) },
            confirmButton = { TextButton({ dialog = null; vm.delete() }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ dialog = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
    if (editing) InvestmentSheet(inv, { editing = false }) { t, d, m, at, tag ->
        vm.edit(inv.copy(title = t, description = d, invested = m, startedAt = at, tag = tag)); editing = false
    }
}

@Composable
private fun TimelineRow(e: InvestmentEvent, first: Boolean, last: Boolean) {
    val formatter = LocalMoneyFormatter.current
    val line = MaterialTheme.colorScheme.outlineVariant
    val dot = when (e.kind) {
        InvestmentEventKind.RETURN_ADDED -> FinanceTheme.colors.income
        InvestmentEventKind.FUNDS_ADDED, InvestmentEventKind.CREATED -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
    val text = when (e.kind) {
        InvestmentEventKind.CREATED -> stringResource(R.string.ev_created) + (e.amount?.let { " · " + formatter.format(com.tantalum.onefinance.core.money.Money(it.minor)) } ?: "")
        InvestmentEventKind.FUNDS_ADDED -> stringResource(R.string.ev_funds, formatter.format(e.amount ?: com.tantalum.onefinance.core.money.Money.ZERO))
        InvestmentEventKind.RETURN_ADDED -> stringResource(R.string.ev_return, formatter.format(e.amount ?: com.tantalum.onefinance.core.money.Money.ZERO))
        InvestmentEventKind.EDITED -> stringResource(R.string.ev_edited)
        InvestmentEventKind.NOTE, InvestmentEventKind.LEGACY -> e.note
    }
    Row(Modifier.height(IntrinsicSize.Min)) {
        Box(Modifier.width(24.dp).fillMaxHeight()) {
            Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
                val x = size.width / 2
                if (!first) drawLine(line, Offset(x, 0f), Offset(x, 14.dp.toPx()), 2.dp.toPx())
                if (!last) drawLine(line, Offset(x, 14.dp.toPx()), Offset(x, size.height), 2.dp.toPx())
                drawCircle(dot, 5.dp.toPx(), Offset(x, 14.dp.toPx()))
            }
        }
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.padding(vertical = 4.dp).padding(bottom = Spacing.md)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            Text(Formats.formatDateTime(e.timestamp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NoteDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(stringResource(R.string.add_note)) },
        text = { OutlinedTextField(text, { text = it.take(200) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.note)) }) },
        confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { onSave(text) }) { Text(stringResource(R.string.add)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun StackedAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick, modifier.height(64.dp), shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(4.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
