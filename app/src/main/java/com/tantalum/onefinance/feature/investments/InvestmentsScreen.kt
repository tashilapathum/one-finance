package com.tantalum.onefinance.feature.investments

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import com.tantalum.onefinance.core.designsystem.FinanceTheme
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.core.designsystem.PrimaryFab
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.designsystem.enterOnce
import com.tantalum.onefinance.core.money.AmountParser
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.atTimeOf
import com.tantalum.onefinance.core.time.toLocalDate
import com.tantalum.onefinance.domain.model.Investment
import com.tantalum.onefinance.feature.common.TabTopBar
import com.tantalum.onefinance.feature.entry.DateChip
import com.tantalum.onefinance.navigation.InvestmentDetailRoute
import com.tantalum.onefinance.navigation.ProRoute
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvestmentsScreen(vm: InvestmentsViewModel = koinViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = LocalNavigator.current
    var adding by remember { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { TabTopBar(stringResource(R.string.investments), scroll) },
        floatingActionButton = {
            PrimaryFab(stringResource(R.string.new_investment), if (state.canAdd) Icons.Rounded.Add else Icons.Rounded.Lock,
                onClick = { if (state.canAdd) adding = true else nav.open(ProRoute) })
        },
    ) { padding ->
        val list = rememberLazyListState()
        // The filter row pins under the top bar; once pinned it takes the bar's scrolled colour so the two read as one.
        val pinned by remember { derivedStateOf { list.firstVisibleItemIndex >= 1 } }
        val pinnedColor by animateColorAsState(
            if (pinned) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.background,
            Motion.standard(), label = "filters-bg")
        LazyColumn(
            state = list,
            modifier = Modifier.padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (state.items.isNotEmpty() || state.tag != null) {
                item(key = "totals") {
                    AppCard(Modifier.padding(horizontal = Spacing.gutter).fillMaxWidth().enterOnce(0)) {
                        Text(stringResource(R.string.current_value), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AmountText(state.value, style = AmountStyles.hero, autoSize = true)
                        Spacer(Modifier.height(Spacing.sm))
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.invested), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                AmountText(state.invested, style = AmountStyles.row, autoSize = true)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.profit), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                AmountText(state.profit, style = AmountStyles.row, signed = true, colorize = true, autoSize = true)
                            }
                        }
                    }
                }
                stickyHeader(key = "sort") {
                    LazyRow(Modifier.fillMaxWidth().background(pinnedColor).padding(vertical = Spacing.xs),
                        contentPadding = PaddingValues(horizontal = Spacing.gutter), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        items(InvestmentSort.entries) { s ->
                            FilterChip(state.sort == s, { vm.setSort(s) }, { Text(stringResource(s.label())) })
                        }
                        items(state.tags) { t -> FilterChip(state.tag.equals(t, true), { vm.setTag(t) }, { Text("#$t") }) }
                    }
                }
            }
            itemsIndexed(state.items, key = { _, it -> it.id }) { i, inv ->
                InvestmentCard(inv, Modifier.padding(horizontal = Spacing.gutter).animateItem().enterOnce(i + 1)) { nav.open(InvestmentDetailRoute(inv.id)) }
            }
            if (state.items.isEmpty() && !state.loading && state.tag == null) item(key = "empty") {
                EmptyState(Icons.Rounded.ShowChart, stringResource(R.string.no_investments), stringResource(R.string.no_investments_body),
                    actionLabel = stringResource(R.string.new_investment), onAction = { adding = true })
            }
        }
    }

    if (adding) InvestmentSheet(null, onDismiss = { adding = false }) { t, d, m, at, tag -> vm.create(t, d, m, at, tag); adding = false }
}

@Composable
private fun InvestmentCard(inv: Investment, modifier: Modifier = Modifier, onClick: () -> Unit) {
    AppCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(inv.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(inv.tag.takeIf { it.isNotBlank() }?.let { "#$it" }, durationLabel(inv.startedAt)).joinToString(" · ")
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                AmountText(inv.value, style = AmountStyles.row)
                if (inv.hasReturn) {
                    val pct = String.format(com.tantalum.onefinance.core.designsystem.currentLocale(), "%+.1f%%", inv.profitPercent)
                    Text(pct, style = AmountStyles.small, color = if (inv.profit.isNegative) FinanceTheme.colors.expense else FinanceTheme.colors.income)
                } else Text(stringResource(R.string.no_return_yet), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun durationLabel(startedAt: Long): String {
    val days = ChronoUnit.DAYS.between(startedAt.toLocalDate(), LocalDate.now()).coerceAtLeast(0)
    return when {
        days < 31 -> androidx.compose.ui.res.pluralStringResource(R.plurals.days, days.toInt(), days)
        days < 365 -> androidx.compose.ui.res.pluralStringResource(R.plurals.months, (days / 30).toInt(), days / 30)
        else -> androidx.compose.ui.res.pluralStringResource(R.plurals.years, (days / 365).toInt(), days / 365)
    }
}

private fun InvestmentSort.label() = when (this) {
    InvestmentSort.RECENT -> R.string.recently_added
    InvestmentSort.PROFITABLE -> R.string.most_profitable
    InvestmentSort.RETURN -> R.string.highest_value
    InvestmentSort.LONGEST -> R.string.longest_held
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvestmentSheet(
    existing: Investment?,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, invested: Money, startedAt: Long, tag: String) -> Unit,
) {
    val formatter = LocalMoneyFormatter.current
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var amount by remember { mutableStateOf(existing?.invested?.let { formatter.formatForInput(it) }.orEmpty()) }
    var tag by remember { mutableStateOf(existing?.tag.orEmpty()) }
    var date by remember { mutableStateOf(existing?.startedAt?.toLocalDate() ?: LocalDate.now()) }
    val parsed = AmountParser.parse(amount)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.gutter).imePadding().navigationBarsPadding()
            .padding(bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(stringResource(if (existing == null) R.string.new_investment else R.string.edit_investment), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(title, { title = it.take(60) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.title)) },
                singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' } }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.amount_invested)) }, singleLine = true, prefix = { Text(formatter.symbol) },
                textStyle = AmountStyles.row, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(tag, { tag = it.take(24).replace(" ", "") }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.tag)) },
                singleLine = true, prefix = { Text("#") })
            OutlinedTextField(description, { description = it.take(200) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.notes)) })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.started_on), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                DateChip(date) { date = it }
            }
            Button(onClick = { onSave(title, description, parsed ?: Money.ZERO, date.atTimeOf(System.currentTimeMillis()), tag) },
                enabled = title.isNotBlank() && parsed != null, modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.save)) }
        }
    }
}
