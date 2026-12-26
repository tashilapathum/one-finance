package com.tantalum.onefinance.feature.onboarding

import androidx.compose.ui.graphics.Color
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.money.AmountParser
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.prefs.ThemeMode
import com.tantalum.onefinance.feature.settings.CurrencyChips
import com.tantalum.onefinance.feature.settings.label
import com.tantalum.onefinance.feature.tools.ToggleRow
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.absoluteValue

private data class Page(val title: Int, val body: Int, val scene: @Composable (Boolean, Float) -> Unit)

private val pages = listOf(
    Page(R.string.ob1_title, R.string.ob1_body) { a, s -> WalletScene(a, s) },
    Page(R.string.ob2_title, R.string.ob2_body) { a, s -> TwoTapScene(a, s) },
    Page(R.string.ob3_title, R.string.ob3_body) { a, s -> QuickScene(a, s) },
    Page(R.string.ob4_title, R.string.ob4_body) { a, s -> ReportsScene(a, s) },
    Page(R.string.ob5_title, R.string.ob5_body) { a, s -> ToolsScene(a, s) },
)

@Composable
fun OnboardingScreen(vm: OnboardingViewModel = koinViewModel()) {
    val total = pages.size + 1
    val pager = rememberPagerState { total }
    val scope = rememberCoroutineScope()
    val onSetup = pager.currentPage == pages.size

    Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
        Column(Modifier.systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = Spacing.md).weight(1f))
                if (!onSetup) TextButton({ scope.launch { pager.animateScrollToPage(pages.size) } }) { Text(stringResource(R.string.skip)) }
            }
            HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1) { index ->
                val offset = (pager.currentPage - index) + pager.currentPageOffsetFraction
                if (index < pages.size) {
                    val page = pages[index]
                    Column(Modifier.fillMaxSize().padding(horizontal = Spacing.xxl), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { page.scene(pager.currentPage == index, offset) }
                        Text(stringResource(page.title), style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center, minLines = 2,
                            modifier = Modifier.graphicsLayer { translationX = offset * 80f; alpha = 1f - offset.absoluteValue.coerceAtMost(1f) })
                        Spacer(Modifier.height(Spacing.md))
                        Text(stringResource(page.body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, minLines = 3,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.graphicsLayer { translationX = offset * 140f; alpha = 1f - offset.absoluteValue.coerceAtMost(1f) })
                        Spacer(Modifier.height(Spacing.xxl))
                    }
                } else SetupPage(vm)
            }
            if (!onSetup) Row(Modifier.fillMaxWidth().padding(Spacing.xl), verticalAlignment = Alignment.CenterVertically) {
                Indicator(total, pager.currentPage, Modifier.weight(1f))
                Button({ scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }, shape = MaterialTheme.shapes.medium, modifier = Modifier.height(52.dp)) {
                    AnimatedContent(pager.currentPage == pages.size - 1, label = "next", transitionSpec = { Motion.fadeThrough() }) { last ->
                        Text(stringResource(if (last) R.string.set_up else R.string.next))
                    }
                }
            }
        }
    }
}

/** Active dot stretches into a pill; neighbours shrink (indicator morph). */
@Composable
internal fun Indicator(count: Int, current: Int, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val w by animateDpAsState(if (i == current) 24.dp else 8.dp, Motion.pressSpring(), label = "w")
            val c by animateColorAsState(if (i == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label = "c")
            Box(Modifier.width(w).height(8.dp).clip(RoundedCornerShape(4.dp)).background(c))
        }
    }
}

@Composable
private fun SetupPage(vm: OnboardingViewModel) {
    var currency by rememberSaveable { mutableStateOf("") }
    var balance by rememberSaveable { mutableStateOf("") }
    var budget by rememberSaveable { mutableStateOf("") }
    var theme by rememberSaveable { mutableStateOf(ThemeMode.SYSTEM) }
    var reminder by rememberSaveable { mutableStateOf(true) }
    val walletName = stringResource(R.string.wallet)
    val startNote = stringResource(R.string.starting_balance)
    val defaults = listOf(
        R.string.ill_food to 0xFF2E9E6B, R.string.ill_transport to 0xFF2F6FDE, R.string.cat_shopping to 0xFFC2569B,
        R.string.cat_bills to 0xFFE0A030, R.string.cat_health to 0xFFD1453B, R.string.cat_other to 0xFF8A8F98,
    ).map { (id, color) -> stringResource(id) to color.toInt() }
    val lang = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun finish() {
        if (reminder && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        vm.finish(SetupChoices(currency, AmountParser.parse(balance) ?: Money.ZERO, AmountParser.parse(budget) ?: Money.ZERO, theme, reminder),
            walletName, startNote, defaults)
    }

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.gutter),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineLarge)
        Text(stringResource(R.string.setup_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Label(stringResource(R.string.language))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            FilterChip(lang != "si", { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en")) }, { Text("English") })
            FilterChip(lang == "si", { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("si")) }, { Text("සිංහල") })
        }

        Label(stringResource(R.string.currency))
        CurrencyChips(currency) { currency = it }
        OutlinedTextField(currency, { currency = it.take(6) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.currency_symbol)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))

        OutlinedTextField(balance, { balance = it.filter { c -> c.isDigit() || c == '.' || c == ',' } }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(stringResource(R.string.cash_in_wallet)) }, supportingText = { Text(stringResource(R.string.cash_in_wallet_help)) },
            prefix = { Text(currency) }, textStyle = AmountStyles.row,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next))
        OutlinedTextField(budget, { budget = it.filter { c -> c.isDigit() || c == '.' || c == ',' } }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(stringResource(R.string.monthly_budget_optional)) }, prefix = { Text(currency) }, textStyle = AmountStyles.row,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done))

        Label(stringResource(R.string.theme))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { i, t ->
                SegmentedButton(theme == t, { theme = t; vm.previewTheme(t) }, SegmentedButtonDefaults.itemShape(i, 3)) {
                    Text(stringResource(if (t == ThemeMode.SYSTEM) R.string.system_short else t.label()), maxLines = 1)
                }
            }
        }
        ToggleRow(stringResource(R.string.remind_daily), reminder) { reminder = it }

        Button(::finish, Modifier.fillMaxWidth().height(56.dp), shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.start)) }
        Spacer(Modifier.size(Spacing.xl))
    }
}

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
