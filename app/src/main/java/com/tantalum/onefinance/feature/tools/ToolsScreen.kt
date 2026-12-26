package com.tantalum.onefinance.feature.tools

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import com.tantalum.onefinance.feature.common.AppScaffold
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tantalum.onefinance.R
import com.tantalum.onefinance.app.LocalNavigator
import com.tantalum.onefinance.core.designsystem.AppCard
import com.tantalum.onefinance.core.designsystem.FinanceTheme
import com.tantalum.onefinance.core.designsystem.IconBadge
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.designsystem.enterOnce
import com.tantalum.onefinance.core.time.Formats
import com.tantalum.onefinance.feature.common.TabTopBar
import com.tantalum.onefinance.navigation.BillsRoute
import com.tantalum.onefinance.navigation.CalculatorRoute
import com.tantalum.onefinance.navigation.CartRoute
import com.tantalum.onefinance.navigation.CategoriesRoute
import com.tantalum.onefinance.navigation.LoansRoute
import com.tantalum.onefinance.navigation.QuickListRoute
import com.tantalum.onefinance.navigation.ReportsRoute
import org.koin.compose.viewmodel.koinViewModel
import com.tantalum.onefinance.data.ads.AdPlacement
import com.tantalum.onefinance.feature.ads.NativeAdCard
import com.tantalum.onefinance.feature.ads.rememberNativeAd
import androidx.compose.foundation.layout.padding

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(vm: ToolsViewModel = koinViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = LocalNavigator.current
    val f = LocalMoneyFormatter.current
    val ad = rememberNativeAd(AdPlacement.TOOLS)
    AppScaffold(topBar = { TabTopBar(stringResource(R.string.tab_tools)) }) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, top = padding.calculateTopPadding() + Spacing.sm, bottom = padding.calculateBottomPadding() + 32.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ReportsCard(stringResource(R.string.spent_this_month, f.format(state.monthSpent))) { nav.open(ReportsRoute()) }
            }
            item {
                Tool(stringResource(R.string.bills), Icons.Rounded.ReceiptLong, MaterialTheme.colorScheme.primary, 1,
                    when {
                        state.overdue > 0 -> stringResource(R.string.bills_overdue, state.overdue)
                        state.nextBill?.dueDate != null -> stringResource(R.string.next_due, state.nextBill!!.title, Formats.dayMonth.format(state.nextBill!!.dueDate))
                        state.billsDue > 0 -> stringResource(R.string.bills_due_n, state.billsDue)
                        else -> stringResource(R.string.all_paid)
                    }, warn = state.overdue > 0) { nav.open(BillsRoute) }
            }
            item {
                Tool(stringResource(R.string.shopping_cart), Icons.Rounded.ShoppingCart, FinanceTheme.colors.income, 2,
                    if (state.cartCount == 0) stringResource(R.string.list_empty)
                    else androidx.compose.ui.res.pluralStringResource(R.plurals.items, state.cartCount, state.cartCount) + " · " + f.format(state.cartTotal)) { nav.open(CartRoute) }
            }
            item {
                Tool(stringResource(R.string.loans), Icons.Rounded.Handshake, Color(0xFFE0A030), 3,
                    if (state.lentOut.isZero && state.borrowed.isZero) stringResource(R.string.no_open_loans)
                    else stringResource(R.string.loans_summary, f.format(state.lentOut), f.format(state.borrowed))) { nav.open(LoansRoute) }
            }
            item {
                Tool(stringResource(R.string.calculator), Icons.Rounded.Calculate, FinanceTheme.colors.transfer, 4,
                    stringResource(R.string.calculator_sub)) { nav.open(CalculatorRoute) }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(R.string.organize), style = MaterialTheme.typography.titleMedium, modifier = Modifier.enterOnce(5))
            }
            item {
                Tool(stringResource(R.string.quick_list), Icons.Rounded.Bolt, MaterialTheme.colorScheme.primary, 6,
                    stringResource(R.string.quick_list_sub)) { nav.open(QuickListRoute) }
            }
            item {
                Tool(stringResource(R.string.categories), Icons.Rounded.Category, FinanceTheme.colors.expense, 7,
                    stringResource(R.string.categories_sub)) { nav.open(CategoriesRoute) }
            }
            if (ad != null) item(key = "ad", span = { GridItemSpan(maxLineSpan) }) {
                NativeAdCard(ad, Modifier.animateItem().padding(top = Spacing.adGap - Spacing.md))
            }
        }
    }
}

@Composable
private fun ReportsCard(summary: String, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth().enterOnce(0), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.BarChart, MaterialTheme.colorScheme.primary, size = 44.dp)
            Spacer(Modifier.width(Spacing.lg))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.reports), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Tool(title: String, icon: ImageVector, tint: Color, index: Int, summary: String, warn: Boolean = false, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth().aspectRatio(1.1f).enterOnce(index), onClick = onClick) {
        IconBadge(icon, tint, size = 44.dp)
        Spacer(Modifier.weight(1f))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(2.dp))
        Text(summary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = if (warn) FinanceTheme.colors.expense else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
