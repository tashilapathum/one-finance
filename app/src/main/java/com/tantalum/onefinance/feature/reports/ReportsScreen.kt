package com.tantalum.onefinance.feature.reports

import com.tantalum.onefinance.feature.common.AppScaffold
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.AmountText
import com.tantalum.onefinance.core.designsystem.AppCard
import com.tantalum.onefinance.core.designsystem.CategoryDot
import com.tantalum.onefinance.core.designsystem.EmptyState
import com.tantalum.onefinance.core.designsystem.FinanceTheme
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.DateRanges
import com.tantalum.onefinance.core.time.Formats
import com.tantalum.onefinance.core.time.PeriodKind
import com.tantalum.onefinance.core.time.toLocalDate
import com.tantalum.onefinance.domain.PeriodSummary
import com.tantalum.onefinance.feature.common.BackTopBar
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import com.tantalum.onefinance.data.ads.AdPlacement
import com.tantalum.onefinance.feature.ads.NativeAdCard
import com.tantalum.onefinance.feature.ads.rememberNativeAd
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(initialKind: PeriodKind, vm: ReportsViewModel = koinViewModel { parametersOf(initialKind) }) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ad = rememberNativeAd(AdPlacement.REPORTS)
    AppScaffold(topBar = { BackTopBar(stringResource(R.string.reports)) }) { padding ->
        LazyColumn(contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            item(key = "kind") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    PeriodKind.entries.forEachIndexed { i, k ->
                        SegmentedButton(state.kind == k, { vm.setKind(k) }, SegmentedButtonDefaults.itemShape(i, 3)) {
                            Text(stringResource(when (k) { PeriodKind.DAY -> R.string.daily; PeriodKind.WEEK -> R.string.weekly; PeriodKind.MONTH -> R.string.monthly }))
                        }
                    }
                }
            }
            item(key = "nav") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(vm::previous) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.previous)) }
                    AnimatedContent(state.kind to state.date, Modifier.weight(1f), label = "period", transitionSpec = {
                        val forward = targetState.second > initialState.second
                        (slideInHorizontally(Motion.enter()) { if (forward) it / 4 else -it / 4 } + fadeIn(Motion.enter()))
                            .togetherWith(slideOutHorizontally(Motion.exit()) { if (forward) -it / 4 else it / 4 } + fadeOut(Motion.exit()))
                    }) { (k, d) ->
                        Text(periodLabel(k, d), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                    IconButton(vm::next, enabled = state.canGoForward) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.next)) }
                }
            }
            val s = state.summary ?: return@LazyColumn
            item(key = "compare") { CompareCard(s) }
            item(key = "chart") { SpendingChart(s) }
            item(key = "cats") { CategoryCard(s) }
            if (ad != null && s.byCategory.isNotEmpty()) item(key = "ad") {
                NativeAdCard(ad, Modifier.animateItem().padding(top = Spacing.adGap - Spacing.md))
            }
        }
    }
}

@Composable
private fun periodLabel(kind: PeriodKind, date: LocalDate): String {
    val today = LocalDate.now()
    return when (kind) {
        PeriodKind.DAY -> when (date) { today -> stringResource(R.string.today); today.minusDays(1) -> stringResource(R.string.yesterday); else -> Formats.formatDate(date) }
        PeriodKind.WEEK -> {
            val r = DateRanges.week(date)
            val start = r.startMillis.toLocalDate(); val end = (r.endMillis - 1).toLocalDate()
            if (r.contains(System.currentTimeMillis())) stringResource(R.string.this_week) else "${Formats.dayMonth.format(start)} – ${Formats.dayMonth.format(end)}"
        }
        PeriodKind.MONTH -> if (date.month == today.month && date.year == today.year) stringResource(R.string.this_month) else Formats.monthYear.format(date)
    }
}

@Composable
private fun CompareCard(s: PeriodSummary) {
    AppCard(Modifier.fillMaxWidth()) {
        Row {
            Delta(stringResource(R.string.income), s.income, s.previousIncome, goodWhenUp = true, Modifier.weight(1f))
            Delta(stringResource(R.string.spent), s.expense, s.previousExpense, goodWhenUp = false, Modifier.weight(1f))
        }
        Spacer(Modifier.height(Spacing.md))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.net), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            AmountText(s.net, style = AmountStyles.row, signed = true, colorize = true)
        }
        s.budget?.let { b ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.budget), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                AmountText(s.budgetLeft ?: Money.ZERO, style = AmountStyles.row, colorize = s.budgetLeft?.isNegative == true)
                Text(" / ", style = AmountStyles.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(b, style = AmountStyles.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Delta(label: String, now: Money, before: Money, goodWhenUp: Boolean, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AmountText(now, style = AmountStyles.large, autoSize = true, modifier = Modifier.padding(end = Spacing.sm))
        val change = now - before
        if (!before.isZero || !now.isZero) {
            val up = change.isPositive
            val good = if (goodWhenUp) up else !up
            val pct = if (before.isZero) null else change.minor * 100.0 / before.minor
            val text = when {
                change.isZero -> stringResource(R.string.same_as_before)
                pct == null -> stringResource(R.string.new_this_period)
                else -> String.format(com.tantalum.onefinance.core.designsystem.currentLocale(), "%+.0f%% ", pct) + stringResource(R.string.vs_before)
            }
            Text(text, style = MaterialTheme.typography.bodySmall,
                color = if (change.isZero) MaterialTheme.colorScheme.onSurfaceVariant else if (good) FinanceTheme.colors.income else FinanceTheme.colors.expense)
        }
    }
}

@Composable
private fun SpendingChart(s: PeriodSummary) {
    AppCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.spending), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Spacing.md))
        val today = LocalDate.now()
        val highlight = when (s.kind) {
            PeriodKind.DAY -> if (s.date == today) java.time.LocalTime.now().hour else null
            else -> s.range.startMillis.toLocalDate().let { start -> java.time.temporal.ChronoUnit.DAYS.between(start, today).toInt().takeIf { it in s.series.indices } }
        }
        BarChart(s.series, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), MaterialTheme.colorScheme.surfaceContainerHighest, highlight,
            MaterialTheme.colorScheme.primary, stringResource(R.string.spending))
        Spacer(Modifier.height(Spacing.sm))
        Row {
            val labels = when (s.kind) {
                PeriodKind.DAY -> listOf("0:00", "6:00", "12:00", "18:00", "23:00")
                PeriodKind.WEEK -> (0 until 7).map { s.range.startMillis.toLocalDate().plusDays(it.toLong()).dayOfWeek.getDisplayName(TextStyle.NARROW, com.tantalum.onefinance.core.designsystem.currentLocale()) }
                PeriodKind.MONTH -> listOf("1", "8", "15", "22", s.series.size.toString())
            }
            labels.forEachIndexed { i, l ->
                Text(l, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                    textAlign = when { s.kind == PeriodKind.WEEK -> TextAlign.Center; i == 0 -> TextAlign.Start; i == labels.lastIndex -> TextAlign.End; else -> TextAlign.Center })
            }
        }
    }
}

@Composable
private fun CategoryCard(s: PeriodSummary) {
    AppCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.by_category), style = MaterialTheme.typography.titleMedium)
        if (s.byCategory.isEmpty()) {
            EmptyState(Icons.Rounded.PieChart, stringResource(R.string.no_spending), stringResource(R.string.no_spending_body))
            return@AppCard
        }
        Spacer(Modifier.height(Spacing.lg))
        val other = FinanceTheme.colors.transfer
        val colors = s.byCategory.map { it.category?.let { c -> Color(c.color) } ?: other }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Donut(s.byCategory.mapIndexed { i, c -> DonutSlice(c.fraction, colors[i]) }, MaterialTheme.colorScheme.surfaceContainerHighest)
            Spacer(Modifier.width(Spacing.lg))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.spent), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(s.expense, style = AmountStyles.large, autoSize = true)
            }
        }
        Spacer(Modifier.height(Spacing.md))
        s.byCategory.forEachIndexed { i, share ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                CategoryDot(colors[i])
                Spacer(Modifier.width(Spacing.sm))
                Text(share.category?.name ?: stringResource(R.string.uncategorized), style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(String.format(com.tantalum.onefinance.core.designsystem.currentLocale(), "%.0f%%  ", share.fraction * 100), style = AmountStyles.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(share.total, style = AmountStyles.row)
            }
        }
    }
}
