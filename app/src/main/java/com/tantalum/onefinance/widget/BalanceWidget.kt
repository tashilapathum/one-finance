package com.tantalum.onefinance.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.tantalum.onefinance.MainActivity
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.money.MoneyFormatter
import com.tantalum.onefinance.data.prefs.SettingsRepository
import com.tantalum.onefinance.data.repository.AccountRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

const val EXTRA_ENTRY = "com.tantalum.onefinance.extra.ENTRY"

/** Home-screen widget: wallet balance and one-tap Expense / Income (replaces the 1.x "open app" widget). */
class BalanceWidget : GlanceAppWidget(), KoinComponent {
    private val accounts: AccountRepository by inject()
    private val settings: SettingsRepository by inject()

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val wallet = accounts.accounts.first().firstOrNull { it.isWallet }
        val s = settings.current()
        val text = MoneyFormatter(s.currencySymbol).format(wallet?.balance ?: Money.ZERO)
        val hidden = s.pinEnabled
        provideContent { GlanceTheme { Content(context, if (hidden) "••••" else text) } }
    }

    @Composable
    private fun Content(context: Context, balance: String) {
        val primary = ColorProvider(Color(0xFF1A4BE0))
        Column(GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).cornerRadius(24.dp).padding(16.dp)) {
            Text(context.getString(R.string.in_your_wallet), style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp))
            Text(balance, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 26.sp, fontWeight = FontWeight.Medium),
                modifier = GlanceModifier.clickable(actionStartActivity(Intent(context, MainActivity::class.java))))
            Spacer(GlanceModifier.height(12.dp))
            Row(GlanceModifier.fillMaxWidth()) {
                Button(context, context.getString(R.string.expense), "expense", primary, GlanceModifier.defaultWeight())
                Spacer(GlanceModifier.width(8.dp))
                Button(context, context.getString(R.string.income), "income", primary, GlanceModifier.defaultWeight())
            }
        }
    }

    @Composable
    private fun Button(context: Context, label: String, kind: String, color: ColorProvider, modifier: GlanceModifier) {
        val intent = Intent(context, MainActivity::class.java).putExtra(EXTRA_ENTRY, kind)
            .setAction("com.tantalum.onefinance.ENTRY_$kind").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        Box(modifier.height(44.dp).background(color).cornerRadius(14.dp).clickable(actionStartActivity(intent)), contentAlignment = Alignment.Center) {
            Text(label, style = TextStyle(color = ColorProvider(Color.White), fontWeight = FontWeight.Medium, fontSize = 14.sp))
        }
    }

    companion object {
        /** Keep every placed widget in step with the wallet balance. */
        @OptIn(FlowPreview::class)
        fun keepUpdated(context: Context, scope: CoroutineScope, accounts: AccountRepository, settings: SettingsRepository) = scope.launch {
            combine(accounts.accounts, settings.settings) { a, s -> Triple(a.firstOrNull { it.isWallet }?.balance, s.currencySymbol, s.pinEnabled) }
                .distinctUntilChanged().debounce(500).collect { runCatching { BalanceWidget().updateAll(context) } }
        }
    }
}

class BalanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BalanceWidget()
}
