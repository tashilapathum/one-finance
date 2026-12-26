package com.tantalum.onefinance.feature.activity

import com.tantalum.onefinance.core.designsystem.SwipeDeleteBackground
import com.tantalum.onefinance.feature.common.AppScaffold
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.AmountText
import com.tantalum.onefinance.core.designsystem.CategoryDot
import com.tantalum.onefinance.core.designsystem.EmptyState
import com.tantalum.onefinance.core.designsystem.FinanceTheme
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.time.Formats
import com.tantalum.onefinance.domain.model.Transaction
import com.tantalum.onefinance.feature.common.TabTopBar
import com.tantalum.onefinance.feature.common.TransactionListItem
import com.tantalum.onefinance.feature.entry.EntryRequest
import com.tantalum.onefinance.feature.entry.TransactionSheet
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate
import com.tantalum.onefinance.data.ads.AdPlacement
import com.tantalum.onefinance.feature.ads.NativeAdCard
import com.tantalum.onefinance.feature.ads.rememberNativeAd
import com.tantalum.onefinance.data.ads.AdsPolicy
import com.tantalum.onefinance.feature.ads.rememberEntersOffScreen
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import androidx.compose.foundation.lazy.rememberLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(vm: ActivityViewModel = koinViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var entry by remember { mutableStateOf<EntryRequest?>(null) }
    var filtersOpen by remember { mutableStateOf(false) }
    val deleted = stringResource(R.string.entry_deleted)
    val undo = stringResource(R.string.undo)

    val list = rememberLazyListState()
    val ad = rememberNativeAd(AdPlacement.ACTIVITY)
    val showTotals = state.filters.type != TypeFilter.TRANSFER && (state.totalIn.isPositive || state.totalOut.isPositive)
    val adAfter = AdsPolicy.ACTIVITY_AFTER_DAY_GROUPS
    val adAllowed = AdsPolicy.activityCardAllowed(state.sections.size, state.sections.sumOf { it.items.size },
        narrowed = state.filters.active || state.filters.query.isNotBlank())
    // Search field, type chips, totals, then the day groups (a header plus its rows) above the ad.
    val adIndex = if (adAllowed) 2 + (if (showTotals) 1 else 0) + state.sections.take(adAfter).sumOf { it.items.size + 1 } else null
    val showAd = rememberEntersOffScreen(ad, list, adIndex)

    AppScaffold(
        topBar = {
            TabTopBar(stringResource(R.string.tab_activity)) {
                IconButton(onClick = { filtersOpen = true }) {
                    BadgedBox(badge = { if (state.filters.active) Badge() }) { Icon(Icons.Rounded.FilterList, stringResource(R.string.filters)) }
                }
            }
        },
    ) { padding ->
        LazyColumn(state = list, contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp)) {
            item(key = "search") {
                SearchField(state.filters.query, vm::setQuery, Modifier.padding(horizontal = Spacing.gutter, vertical = Spacing.sm))
            }
            item(key = "types") {
                LazyRow(contentPadding = PaddingValues(horizontal = Spacing.gutter), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    items(TypeFilter.entries) { t ->
                        FilterChip(selected = state.filters.type == t, onClick = { vm.setType(t) }, label = { Text(stringResource(t.label())) })
                    }
                }
            }
            if (showTotals) {
                item(key = "totals") {
                    Row(Modifier.padding(horizontal = Spacing.gutter, vertical = Spacing.md)) {
                        Text(stringResource(R.string.income) + "  ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AmountText(state.totalIn, style = AmountStyles.small, color = FinanceTheme.colors.income)
                        Spacer(Modifier.width(Spacing.lg))
                        Text(stringResource(R.string.spent) + "  ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AmountText(state.totalOut, style = AmountStyles.small, color = FinanceTheme.colors.expense)
                    }
                }
            }

            val nothing = state.sections.isEmpty() && state.flat.isEmpty()
            if (nothing && !state.loading) {
                item(key = "empty") {
                    if (state.hasAny) EmptyState(Icons.Rounded.SearchOff, stringResource(R.string.no_matches), stringResource(R.string.no_matches_body),
                        actionLabel = stringResource(R.string.clear_filters), onAction = { vm.clearFilters(); vm.setQuery("") })
                    else EmptyState(Icons.AutoMirrored.Rounded.ReceiptLong, stringResource(R.string.no_activity), stringResource(R.string.no_activity_body))
                }
            }

            state.sections.forEachIndexed { index, section ->
                if (index == adAfter && showAd && ad != null) item(key = "ad") { ActivityAd(ad) }
                item(key = "d" + section.date) { DayHeader(section.date, section.net) }
                items(section.items, key = { it.id }) { tx ->
                    SwipeRow(tx, onDelete = { vm.delete(tx, deleted, undo) }, modifier = Modifier.animateItem()) {
                        TransactionListItem(tx, onClick = { entry = EntryRequest(edit = tx) })
                    }
                }
            }
            if (state.sections.size == adAfter && showAd && ad != null) item(key = "ad") { ActivityAd(ad) }
            items(state.flat, key = { "f" + it.id }) { tx ->
                SwipeRow(tx, onDelete = { vm.delete(tx, deleted, undo) }, modifier = Modifier.animateItem()) {
                    TransactionListItem(tx, showDate = true, onClick = { entry = EntryRequest(edit = tx) })
                }
            }
        }
    }

    entry?.let { TransactionSheet(it) { entry = null } }
    if (filtersOpen) FiltersSheet(state, vm) { filtersOpen = false }
}

@Composable
private fun ActivityAd(ad: NativeAd) {
    NativeAdCard(ad, Modifier.padding(horizontal = Spacing.gutter, vertical = Spacing.adGap))
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    TextField(
        value = query, onValueChange = onQuery, modifier = modifier.fillMaxWidth(), singleLine = true,
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) { Icon(Icons.Rounded.Close, stringResource(R.string.clear)) } },
        shape = RoundedCornerShape(28.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    )
}

@Composable
private fun DayHeader(date: LocalDate, net: com.tantalum.onefinance.core.money.Money) {
    val today = LocalDate.now()
    val label = when (date) {
        today -> stringResource(R.string.today)
        today.minusDays(1) -> stringResource(R.string.yesterday)
        else -> Formats.formatDate(date)
    }
    Row(
        Modifier.fillMaxWidth()
            .padding(start = Spacing.gutter, end = Spacing.gutter, top = Spacing.lg, bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        AmountText(net, style = AmountStyles.small, signed = true, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeRow(@Suppress("UNUSED_PARAMETER") tx: Transaction, onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val dismiss = com.tantalum.onefinance.core.designsystem.rememberFreshSwipeState()
    SwipeToDismissBox(
        state = dismiss, modifier = modifier, enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onDelete() },
        backgroundContent = { SwipeDeleteBackground(dismiss) },
    ) { content() }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FiltersSheet(state: ActivityUiState, vm: ActivityViewModel, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        androidx.compose.foundation.layout.Column(Modifier.padding(horizontal = Spacing.gutter).navigationBarsPadding().padding(bottom = Spacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.filters), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                AnimatedVisibility(state.filters.active) { TextButton(onClick = vm::clearFilters) { Text(stringResource(R.string.clear_filters)) } }
            }
            Group(stringResource(R.string.date)) {
                DateFilter.entries.forEach { d -> FilterChip(state.filters.date == d, { vm.setDate(d) }, { Text(stringResource(d.label())) }) }
            }
            if (state.categories.isNotEmpty()) Group(stringResource(R.string.category)) {
                state.categories.forEach { c ->
                    FilterChip(c.id in state.filters.categoryIds, { vm.toggleCategory(c.id) }, { Text(c.name) }, leadingIcon = { CategoryDot(Color(c.color)) })
                }
            }
            Group(stringResource(R.string.sort)) {
                SortOrder.entries.forEach { s -> FilterChip(state.filters.sort == s, { vm.setSort(s) }, { Text(stringResource(s.label())) }) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.lg, bottom = Spacing.sm))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { content() }
}

private fun TypeFilter.label() = when (this) {
    TypeFilter.ALL -> R.string.all
    TypeFilter.EXPENSE -> R.string.expenses
    TypeFilter.INCOME -> R.string.incomes
    TypeFilter.TRANSFER -> R.string.transfers
}

private fun DateFilter.label() = when (this) {
    DateFilter.ALL -> R.string.any_time
    DateFilter.TODAY -> R.string.today
    DateFilter.YESTERDAY -> R.string.yesterday
    DateFilter.THIS_WEEK -> R.string.this_week
    DateFilter.LAST_WEEK -> R.string.last_week
    DateFilter.THIS_MONTH -> R.string.this_month
    DateFilter.LAST_MONTH -> R.string.last_month
}

private fun SortOrder.label() = when (this) {
    SortOrder.NEWEST -> R.string.newest_first
    SortOrder.OLDEST -> R.string.oldest_first
    SortOrder.LARGEST -> R.string.largest_first
}
