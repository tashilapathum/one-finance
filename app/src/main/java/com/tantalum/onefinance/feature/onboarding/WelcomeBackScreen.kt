package com.tantalum.onefinance.feature.onboarding

import androidx.compose.ui.graphics.Color
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.IconBadge
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.designsystem.enterOnce
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.absoluteValue

/**
 * Shown once to users upgrading from 1.x, after unlock. Two calm pages:
 * 1. "Everything came with you": their own counts, so the upgrade feels safe.
 * 2. "What's changed": where the old side-menu items live now, and three new things.
 */
@Composable
fun WelcomeBackScreen(vm: WelcomeBackViewModel = koinViewModel()) {
    val carried by vm.carriedOver.collectAsStateWithLifecycle()
    val pager = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == 1

    Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
        Column(Modifier.systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = Spacing.md).weight(1f))
                if (!last) TextButton(vm::done) { Text(stringResource(R.string.skip)) }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { index ->
                val offset = (pager.currentPage - index) + pager.currentPageOffsetFraction
                if (index == 0) CarriedPage(carried, pager.currentPage == 0, offset)
                else ChangedPage(carried?.pinEnabled == true)
            }
            Row(Modifier.fillMaxWidth().padding(Spacing.xl), verticalAlignment = Alignment.CenterVertically) {
                Indicator(2, pager.currentPage, Modifier.weight(1f))
                Button(
                    { if (last) vm.done() else scope.launch { pager.animateScrollToPage(1) } },
                    shape = MaterialTheme.shapes.medium, modifier = Modifier.height(52.dp),
                ) {
                    AnimatedContent(last, label = "next", transitionSpec = { Motion.fadeThrough() }) { l ->
                        Text(stringResource(if (l) R.string.wb_start else R.string.next))
                    }
                }
            }
        }
    }
}

@Composable
private fun CarriedPage(carried: CarriedOver?, active: Boolean, offset: Float) {
    Column(Modifier.fillMaxSize().padding(horizontal = Spacing.xxl), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (carried != null) {
                val stats = listOf(
                    carried.entries.toString() to pluralStringResource(R.plurals.stat_entries, carried.entries),
                    carried.accounts.toString() to pluralStringResource(R.plurals.stat_accounts, carried.accounts),
                    carried.categories.toString() to pluralStringResource(R.plurals.stat_categories, carried.categories),
                )
                CarriedOverScene(active, offset, stats)
            }
        }
        val fade = Modifier.graphicsLayer { alpha = 1f - offset.absoluteValue.coerceAtMost(1f) }
        Text(stringResource(R.string.whats_new_title), style = MaterialTheme.typography.headlineLarge.copy(lineBreak = LineBreak.Heading), textAlign = TextAlign.Center,
            modifier = fade.graphicsLayer { translationX = offset * 80f })
        Spacer(Modifier.height(Spacing.md))
        Text(stringResource(R.string.whats_new_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = fade.graphicsLayer { translationX = offset * 140f })
        Spacer(Modifier.height(Spacing.xxl))
    }
}

@Composable
private fun ChangedPage(pinEnabled: Boolean) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.gutter),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        Text(stringResource(R.string.wb_changed_title), style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(top = Spacing.md).enterOnce(0))

        Section(R.string.wb_moved, Modifier.enterOnce(1))
        Item(Icons.Rounded.BarChart, stringResource(R.string.reports), R.string.wb_reports_body, Modifier.enterOnce(2))
        Item(Icons.Rounded.Dashboard, stringResource(R.string.wb_tools), R.string.wb_tools_body, Modifier.enterOnce(3))
        Item(Icons.Rounded.Settings, stringResource(R.string.settings), R.string.wb_settings_body, Modifier.enterOnce(4))

        Section(R.string.wb_new, Modifier.padding(top = Spacing.sm).enterOnce(5))
        Item(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.wn_undo), R.string.wn_undo_body, Modifier.enterOnce(6))
        Item(Icons.Rounded.Backup, stringResource(R.string.wn_backup), R.string.wn_backup_body, Modifier.enterOnce(7))
        // Fingerprint unlock only means something to PIN users; everyone else hears about the widget.
        if (pinEnabled) Item(Icons.Rounded.Fingerprint, stringResource(R.string.wn_bio), R.string.wn_bio_body, Modifier.enterOnce(8))
        else Item(Icons.Rounded.Widgets, stringResource(R.string.wn_widget), R.string.wn_widget_body, Modifier.enterOnce(8))
        Spacer(Modifier.height(Spacing.md))
    }
}

@Composable
private fun Section(@StringRes text: Int, modifier: Modifier) =
    Text(stringResource(text), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

@Composable
private fun Item(icon: ImageVector, title: String, @StringRes body: Int, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(Spacing.lg))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
