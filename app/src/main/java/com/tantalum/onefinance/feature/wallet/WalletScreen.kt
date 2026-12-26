package com.tantalum.onefinance.feature.wallet

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.tantalum.onefinance.domain.model.QuickItem
import com.tantalum.onefinance.feature.common.AppScaffold
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tantalum.onefinance.R
import com.tantalum.onefinance.app.LocalNavigator
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.AmountText
import com.tantalum.onefinance.core.designsystem.AppCard
import com.tantalum.onefinance.core.designsystem.CategoryDot
import com.tantalum.onefinance.core.designsystem.FinanceTheme
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.core.designsystem.RollingAmount
import com.tantalum.onefinance.core.designsystem.Scrim
import com.tantalum.onefinance.core.designsystem.SectionHeader
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.designsystem.SpeedDial
import com.tantalum.onefinance.core.designsystem.SpeedDialAction
import com.tantalum.onefinance.core.designsystem.enterOnce
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.PeriodKind
import com.tantalum.onefinance.domain.PeriodSummary
import com.tantalum.onefinance.feature.common.AmountDialog
import com.tantalum.onefinance.feature.common.TabTopBar
import com.tantalum.onefinance.feature.common.TransactionListItem
import com.tantalum.onefinance.feature.common.title
import com.tantalum.onefinance.feature.entry.EntryKind
import com.tantalum.onefinance.feature.entry.EntryRequest
import com.tantalum.onefinance.feature.entry.TransactionSheet
import com.tantalum.onefinance.feature.quicklist.QuickItemEditor
import com.tantalum.onefinance.navigation.ActivityRoute
import com.tantalum.onefinance.navigation.ProRoute
import com.tantalum.onefinance.navigation.QuickListRoute
import com.tantalum.onefinance.navigation.ReportsRoute
import org.koin.compose.viewmodel.koinViewModel
import com.tantalum.onefinance.data.ads.AdPlacement
import com.tantalum.onefinance.feature.ads.NativeAdCard
import com.tantalum.onefinance.feature.ads.rememberNativeAd
import com.tantalum.onefinance.data.ads.AdsPolicy
import com.tantalum.onefinance.feature.ads.rememberEntersOffScreen
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(vm: WalletViewModel = koinViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = LocalNavigator.current
    var fabOpen by rememberSaveable { mutableStateOf(false) }
    var entry by remember { mutableStateOf<EntryRequest?>(null) }
    var editBalance by remember { mutableStateOf(false) }
    var editingQuickItem by remember { mutableStateOf<QuickItem?>(null) }
    val haptic = LocalHapticFeedback.current
    val addedText = stringResource(R.string.quick_added)
    val undoText = stringResource(R.string.undo)
    val adjustNote = stringResource(R.string.balance_adjusted)

    val list = rememberLazyListState()
    val ad = rememberNativeAd(AdPlacement.WALLET)
    // Balance, quick list, summary, section header, then the recent entries above the ad.
    val adIndex = if (state.recent.size >= AdsPolicy.WALLET_MIN_RECENT) 3 + (if (state.summary != null) 1 else 0) + state.recent.size else null
    val showAd = rememberEntersOffScreen(ad, list, adIndex)
    val fabCoversAd = rememberFabCoversAd(list)

    Box(Modifier.fillMaxSize()) {
        AppScaffold(
            topBar = {
                TabTopBar(stringResource(R.string.tab_wallet)) {
                    if (state.showProBadge) ProBadge { nav.open(ProRoute) }
                }
            },
        ) { padding ->
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 120.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                item(key = "balance") {
                    BalanceCard(
                        balance = state.wallet?.balance ?: Money.ZERO,
                        netWorth = state.netWorth.takeIf { state.hasBanks },
                        onEdit = { editBalance = true },
                        modifier = Modifier.padding(horizontal = Spacing.gutter).enterOnce(0),
                    )
                }
                item(key = "quick") {
                    QuickRow(
                        state = state,
                        onLog = { item -> haptic.performHapticFeedback(HapticFeedbackType.Confirm); vm.logQuickItem(item, addedText.format(item.name), undoText) },
                        onEdit = { editingQuickItem = it },
                        onManage = { nav.open(QuickListRoute) },
                        onDismissHint = vm::dismissQuickHint,
                        modifier = Modifier.enterOnce(1),
                    )
                }
                state.summary?.let { summary ->
                    item(key = "summary") {
                        SummaryCard(summary, state.period, vm::setPeriod, onOpenReports = { nav.open(ReportsRoute(state.period.name)) },
                            modifier = Modifier.padding(horizontal = Spacing.gutter).enterOnce(2))
                    }
                }
                if (state.recent.isNotEmpty()) {
                    item(key = "recent-h") {
                        SectionHeader(stringResource(R.string.recent_activity), Modifier.padding(horizontal = Spacing.gutter),
                            action = stringResource(R.string.see_all), onAction = { nav.tab(ActivityRoute) })
                    }
                    items(state.recent, key = { "r" + it.id }) { tx ->
                        TransactionListItem(tx, Modifier.animateItem(), showDate = true, onClick = { entry = EntryRequest(edit = tx) })
                    }
                    if (showAd && ad != null) item(key = AD_KEY) {
                        NativeAdCard(ad, Modifier.padding(start = Spacing.gutter, end = Spacing.gutter, top = Spacing.adGap - Spacing.lg))
                    }
                } else if (!state.loading) {
                    item(key = "first") {
                        FirstEntryHint(Modifier.padding(horizontal = Spacing.gutter).enterOnce(3)) { fabOpen = true }
                    }
                }
            }
        }

        Scrim(fabOpen) { fabOpen = false }
        AnimatedVisibility(
            visible = !fabCoversAd || fabOpen, modifier = Modifier.align(Alignment.BottomEnd),
            enter = fadeIn(Motion.enter()) + scaleIn(Motion.enter(), initialScale = 0.8f),
            exit = fadeOut(Motion.exit()) + scaleOut(Motion.exit(), targetScale = 0.8f),
        ) { SpeedDial(
            expanded = fabOpen, onExpandedChange = { fabOpen = it },
            contentDescription = stringResource(R.string.add_entry),
            actions = buildList {
                if (state.hasBanks) add(SpeedDialAction(stringResource(R.string.transfer), Icons.Rounded.SwapHoriz, MaterialTheme.colorScheme.primary) {
                    entry = EntryRequest(EntryKind.TRANSFER, accountId = state.wallet?.id)
                })
                add(SpeedDialAction(stringResource(R.string.income), Icons.Rounded.ArrowDownward, FinanceTheme.colors.income) {
                    entry = EntryRequest(EntryKind.INCOME, accountId = state.wallet?.id)
                })
                add(SpeedDialAction(stringResource(R.string.expense), Icons.Rounded.ArrowUpward, FinanceTheme.colors.expense) {
                    entry = EntryRequest(EntryKind.EXPENSE, accountId = state.wallet?.id)
                })
            },
            modifier = Modifier.padding(Spacing.gutter),
        ) }
    }

    entry?.let { TransactionSheet(it) { entry = null } }
    editingQuickItem?.let { QuickItemEditor(it, onDismiss = { editingQuickItem = null }) }
    if (editBalance) {
        AmountDialog(
            title = stringResource(R.string.set_wallet_balance),
            message = stringResource(R.string.set_wallet_balance_body),
            initial = state.wallet?.balance, allowZero = true,
            onDismiss = { editBalance = false },
            onConfirm = { vm.setWalletBalance(it, adjustNote); editBalance = false },
        )
    }
}

private const val AD_KEY = "ad"
private val FabHeight = 56.dp

/** True while scrolling moves the ad under the add button. App controls must never cover an ad. */
@Composable
private fun rememberFabCoversAd(list: LazyListState): Boolean {
    val density = LocalDensity.current
    val covers by remember(list, density) {
        derivedStateOf {
            val layout = list.layoutInfo
            val ad = layout.visibleItemsInfo.firstOrNull { it.key == AD_KEY } ?: return@derivedStateOf false
            val fabBottom = layout.viewportEndOffset - with(density) { Spacing.gutter.roundToPx() }
            val fabTop = fabBottom - with(density) { (FabHeight + Spacing.sm).roundToPx() }
            ad.offset < fabBottom && ad.offset + ad.size > fabTop
        }
    }
    return covers
}

@Composable
private fun BalanceCard(balance: Money, netWorth: Money?, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    // Light: solid brand blue. Dark: the deeper container tone, so the card doesn't glare at night.
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val container = if (dark) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary
    val content = if (dark) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary
    Surface(
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onEdit),
        shape = MaterialTheme.shapes.large, color = container, contentColor = content,
    ) {
        Column(Modifier.padding(Spacing.xl)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.in_your_wallet), style = MaterialTheme.typography.labelLarge,
                    color = content.copy(alpha = 0.8f), modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.Edit, stringResource(R.string.set_wallet_balance), tint = content.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(Spacing.sm))
            RollingAmount(balance, color = content)
            if (netWorth != null) {
                Spacer(Modifier.height(Spacing.md))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.all_accounts), style = MaterialTheme.typography.bodyMedium,
                        color = content.copy(alpha = 0.8f))
                    Spacer(Modifier.width(Spacing.sm))
                    AmountText(netWorth, style = AmountStyles.small, color = content)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickRow(
    state: WalletUiState,
    onLog: (QuickItem) -> Unit,
    onEdit: (QuickItem) -> Unit,
    onManage: () -> Unit,
    onDismissHint: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatter = LocalMoneyFormatter.current
    Column(modifier) {
        if (state.quickItems.isNotEmpty()) {
            LazyRow(contentPadding = PaddingValues(horizontal = Spacing.gutter), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(state.quickItems, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.clip(RoundedCornerShape(50)).combinedClickable(
                            onLongClickLabel = stringResource(R.string.edit_item), onLongClick = { onEdit(item) }, onClick = { onLog(item) },
                        ),
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            item.category?.let { CategoryDot(Color(it.color)); Spacer(Modifier.width(8.dp)) }
                            Text(item.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            Spacer(Modifier.width(6.dp))
                            Text(formatter.format(item.price), style = AmountStyles.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item(key = "manage") {
                    AssistChip(onClick = onManage, label = { Text(stringResource(R.string.edit)) },
                        leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(AssistChipDefaults.IconSize)) },
                        modifier = Modifier.height(40.dp))
                }
            }
        } else if (state.showQuickHint) {
            AppCard(Modifier.padding(horizontal = Spacing.gutter).fillMaxWidth(), onClick = onManage,
                color = MaterialTheme.colorScheme.secondaryContainer) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bolt, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.quick_hint_title), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.quick_hint_body), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
                    }
                    IconButton(onClick = onDismissHint) { Icon(Icons.Rounded.Close, stringResource(R.string.dismiss)) }
                }
            }
        }
    }
}

@Composable
fun SummaryCard(
    summary: PeriodSummary,
    period: PeriodKind,
    onPeriod: (PeriodKind) -> Unit,
    onOpenReports: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier.fillMaxWidth().animateContentSize(Motion.standard()),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.lg, bottom = Spacing.xs)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val kinds = PeriodKind.entries
            kinds.forEachIndexed { i, k ->
                SegmentedButton(selected = period == k, onClick = { onPeriod(k) }, shape = SegmentedButtonDefaults.itemShape(i, kinds.size)) {
                    Text(stringResource(when (k) { PeriodKind.DAY -> R.string.today; PeriodKind.WEEK -> R.string.seg_week; PeriodKind.MONTH -> R.string.seg_month }), maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(Spacing.lg))
        Row {
            Stat(stringResource(R.string.income), summary.income, FinanceTheme.colors.income, Modifier.weight(1f))
            Stat(stringResource(R.string.spent), summary.expense, FinanceTheme.colors.expense, Modifier.weight(1f))
        }
        summary.budget?.let { budget ->
            Spacer(Modifier.height(Spacing.lg))
            val used by animateFloatAsState(summary.budgetUsed.coerceAtMost(1f), Motion.standard(Motion.SLOW), label = "budget")
            val over = summary.budgetLeft?.isNegative == true
            Text(stringResource(R.string.budget_left), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.Bottom) {
                AmountText(summary.budgetLeft ?: Money.ZERO, style = AmountStyles.row,
                    color = if (over) FinanceTheme.colors.expense else MaterialTheme.colorScheme.onSurface)
                Text(" / ", style = AmountStyles.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(budget, style = AmountStyles.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(Spacing.sm))
            LinearProgressIndicator(
                progress = { used }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = if (over) FinanceTheme.colors.expense else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {},
            )
        }
        summary.highestExpense?.let { top ->
            Spacer(Modifier.height(Spacing.lg))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenReports)) {
                Text(stringResource(R.string.biggest_expense), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(Spacing.sm))
                Text(top.title(), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                AmountText(top.amount.abs(), style = AmountStyles.small)
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onOpenReports).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.see_full_report), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Leads free users to the Pro screen from the top bar. */
@Composable
private fun ProBadge(onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
        Row(Modifier.padding(start = 10.dp, end = Spacing.md, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WorkspacePremium, stringResource(R.string.get_pro), Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.xs))
            Text(stringResource(R.string.pro_badge), style = MaterialTheme.typography.labelLarge, modifier = Modifier.clearAndSetSemantics {})
        }
    }
}

@Composable
private fun Stat(label: String, money: Money, color: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(color))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        AmountText(money, style = AmountStyles.large, autoSize = true, modifier = Modifier.padding(end = Spacing.sm))
    }
}

@Composable
private fun FirstEntryHint(modifier: Modifier = Modifier, onAdd: () -> Unit) {
    AppCard(modifier.fillMaxWidth(), onClick = onAdd, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(Spacing.md))
            Column {
                Text(stringResource(R.string.first_entry_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.first_entry_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

