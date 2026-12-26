package com.tantalum.onefinance.feature.settings

import com.tantalum.onefinance.feature.common.AppScaffold
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tantalum.onefinance.R
import com.tantalum.onefinance.app.LocalNavigator
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.prefs.HomeTab
import com.tantalum.onefinance.data.prefs.ThemeMode
import com.tantalum.onefinance.feature.common.AmountDialog
import com.tantalum.onefinance.feature.common.BackTopBar
import com.tantalum.onefinance.feature.lock.PIN_LENGTH
import com.tantalum.onefinance.feature.lock.PinDots
import com.tantalum.onefinance.feature.lock.PinPad
import com.tantalum.onefinance.feature.lock.biometricAvailable
import com.tantalum.onefinance.navigation.AboutRoute
import com.tantalum.onefinance.navigation.CategoriesRoute
import com.tantalum.onefinance.navigation.ProRoute
import com.tantalum.onefinance.navigation.QuickListRoute
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate
import java.time.LocalTime
import androidx.activity.compose.LocalActivity
import androidx.compose.material.icons.rounded.PrivacyTip

val CurrencySuggestions = listOf("Rs.", "රු", "$", "€", "£", "₹", "¥", "₩", "৳", "₨", "zł", "R$", "AED", "SGD")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: SettingsViewModel = koinViewModel()) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val s = ui.settings
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val activity = LocalActivity.current
    var dialog by remember { mutableStateOf<String?>(null) }
    val formatter = LocalMoneyFormatter.current
    val saved = stringResource(R.string.backup_saved)
    val failed = stringResource(R.string.something_went_wrong)
    val restored = stringResource(R.string.restored)

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { vm.exportBackup(it, saved, failed) } }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let { vm.exportCsv(it, saved, failed) } }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.restore(it, restored, failed) } }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) vm.setDailyReminder(true) }

    val currentLang = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-').ifEmpty { "system" }

    AppScaffold(topBar = { BackTopBar(stringResource(R.string.settings)) }) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 40.dp)) {
            item {
                if (!ui.isPro) Row(Modifier.padding(horizontal = Spacing.gutter, vertical = Spacing.sm)) {
                    com.tantalum.onefinance.core.designsystem.AppCard(Modifier.fillMaxWidth(), onClick = { nav.open(ProRoute) },
                        color = MaterialTheme.colorScheme.primaryContainer) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WorkspacePremium, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(Modifier.width(Spacing.md))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.get_pro), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(stringResource(R.string.get_pro_short), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
            }
            item { Header(stringResource(R.string.money)) }
            item { Item(Icons.Rounded.CurrencyExchange, stringResource(R.string.currency), s.currencySymbol.ifEmpty { stringResource(R.string.none) }) { dialog = "currency" } }
            item { Item(Icons.Rounded.Savings, stringResource(R.string.monthly_budget),
                if (s.monthlyBudget > 0) formatter.format(Money(s.monthlyBudget)) else stringResource(R.string.not_set)) { dialog = "budget" } }
            item { Switch(Icons.Rounded.RemoveCircleOutline, stringResource(R.string.allow_negative), stringResource(R.string.allow_negative_sub), s.allowNegativeBalance, vm::setAllowNegative) }
            item { Item(Icons.Rounded.Category, stringResource(R.string.categories), null) { nav.open(CategoriesRoute) } }
            item { Item(Icons.Rounded.Bolt, stringResource(R.string.quick_list), null) { nav.open(QuickListRoute) } }

            item { Header(stringResource(R.string.appearance)) }
            item { Item(Icons.Rounded.DarkMode, stringResource(R.string.theme), stringResource(s.themeMode.label())) { dialog = "theme" } }
            if (Build.VERSION.SDK_INT >= 31) item {
                Switch(Icons.Rounded.Palette, stringResource(R.string.dynamic_colour), stringResource(R.string.dynamic_colour_sub), s.dynamicColor, vm::setDynamic)
            }
            item { Item(Icons.Rounded.Language, stringResource(R.string.language), when (currentLang) { "si" -> "සිංහල"; "en" -> "English"; else -> stringResource(R.string.system_default) }) { dialog = "language" } }
            item { Item(Icons.Rounded.Home, stringResource(R.string.start_screen), stringResource(s.homeTab.label())) { dialog = "home" } }

            item { Header(stringResource(R.string.security)) }
            item { Item(Icons.Rounded.Lock, stringResource(R.string.app_lock), stringResource(if (s.pinEnabled) R.string.pin_on else R.string.off)) { dialog = if (s.pinEnabled) "pin-manage" else "pin-set" } }
            if (s.pinEnabled && biometricAvailable(context)) item {
                Switch(Icons.Rounded.Fingerprint, stringResource(R.string.biometric_unlock), null, s.biometricUnlock, vm::setBiometric)
            }
            item { Switch(Icons.Rounded.ExitToApp, stringResource(R.string.confirm_exit), null, s.confirmExit, vm::setConfirmExit) }

            item { Header(stringResource(R.string.reminders)) }
            item {
                Switch(Icons.Rounded.Notifications, stringResource(R.string.daily_reminder),
                    LocalTime.of(s.reminderMinuteOfDay / 60, s.reminderMinuteOfDay % 60).format(com.tantalum.onefinance.core.time.Formats.time), s.dailyReminder,
                    onChange = { on ->
                        if (on && Build.VERSION.SDK_INT >= 33 && !com.tantalum.onefinance.notifications.Channels.canPost(context)) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else vm.setDailyReminder(on)
                    }, onClick = { dialog = "time" })
            }
            item { Switch(Icons.Rounded.ReceiptLong, stringResource(R.string.bill_reminders), stringResource(R.string.bill_reminders_sub), s.billReminders, vm::setBillReminders) }

            item { Header(stringResource(R.string.your_data)) }
            item { Item(Icons.Rounded.Backup, stringResource(R.string.backup_now), stringResource(R.string.backup_sub)) { backupLauncher.launch("one-finance-${LocalDate.now()}.json") } }
            item { Item(Icons.Rounded.Restore, stringResource(R.string.restore_backup), stringResource(R.string.restore_sub)) { dialog = "restore" } }
            item { Item(Icons.Rounded.TableChart, stringResource(R.string.export_csv), stringResource(R.string.export_csv_sub)) { csvLauncher.launch("one-finance-${LocalDate.now()}.csv") } }

            item { Header(stringResource(R.string.about)) }
            item { Item(Icons.Rounded.Info, stringResource(R.string.about_app), null) { nav.open(AboutRoute) } }
            if (ui.adPrivacyOptions) item {
                Item(Icons.Rounded.PrivacyTip, stringResource(R.string.ad_privacy), stringResource(R.string.ad_privacy_sub)) { activity?.let(vm::changeAdPrivacy) }
            }
            s.legacyMigrationSummary?.let { summary -> item { Item(Icons.Rounded.Restore, stringResource(R.string.upgrade_summary), summary, maxLines = 3) {} } }
        }
    }

    when (dialog) {
        "currency" -> CurrencyDialog(s.currencySymbol, { dialog = null }) { vm.setCurrency(it); dialog = null }
        "budget" -> AmountDialog(stringResource(R.string.monthly_budget), Money(s.monthlyBudget).takeIf { it.isPositive }, { dialog = null },
            { vm.setBudget(it); dialog = null }, message = stringResource(R.string.budget_body), allowZero = true)
        "theme" -> ChoiceDialog(stringResource(R.string.theme), ThemeMode.entries, s.themeMode, { stringResource(it.label()) }, { dialog = null }) { vm.setTheme(it); dialog = null }
        "home" -> ChoiceDialog(stringResource(R.string.start_screen), HomeTab.entries, s.homeTab, { stringResource(it.label()) }, { dialog = null }) { vm.setHome(it); dialog = null }
        "language" -> ChoiceDialog(stringResource(R.string.language), listOf("system", "en", "si"), currentLang, {
            when (it) { "si" -> "සිංහල"; "en" -> "English"; else -> stringResource(R.string.system_default) }
        }, { dialog = null }) {
            dialog = null
            AppCompatDelegate.setApplicationLocales(if (it == "system") LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(it))
        }
        "pin-set" -> PinSetupDialog({ dialog = null }) { vm.setPin(it); dialog = null }
        "pin-manage" -> AlertDialog(
            onDismissRequest = { dialog = null }, title = { Text(stringResource(R.string.app_lock)) },
            text = { Text(stringResource(R.string.pin_manage_body)) },
            confirmButton = { TextButton({ dialog = "pin-set" }) { Text(stringResource(R.string.change_pin)) } },
            dismissButton = { TextButton({ vm.removePin(); dialog = null }) { Text(stringResource(R.string.turn_off), color = MaterialTheme.colorScheme.error) } },
        )
        "time" -> TimeDialog(s.reminderMinuteOfDay, { dialog = null }) { vm.setDailyReminder(true, it); dialog = null }
        "restore" -> AlertDialog(
            onDismissRequest = { dialog = null }, title = { Text(stringResource(R.string.restore_backup_q)) },
            text = { Text(stringResource(R.string.restore_body)) },
            confirmButton = { TextButton({ dialog = null; restoreLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*")) }) { Text(stringResource(R.string.choose_file)) } },
            dismissButton = { TextButton({ dialog = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}

@Composable
private fun Header(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = Spacing.gutter, top = Spacing.xl, bottom = Spacing.xs))
}

@Composable
private fun Item(icon: ImageVector, title: String, subtitle: String?, maxLines: Int = 1, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Spacing.gutter, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(Spacing.lg))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = maxLines, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun Switch(icon: ImageVector, title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().clickable { if (onClick != null && checked) onClick() else onChange(!checked) }
        .padding(horizontal = Spacing.gutter, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(Spacing.lg))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange)
    }
}

@Composable
private fun <T> ChoiceDialog(title: String, options: List<T>, selected: T, label: @Composable (T) -> String, onDismiss: () -> Unit, onPick: (T) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column {
                options.forEach { o ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(o) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(o == selected, { onPick(o) }); Text(label(o), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {}, dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CurrencyDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(stringResource(R.string.currency)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedTextField(text, { text = it.take(6) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.currency_symbol)) })
                CurrencyChips(text) { text = it }
            }
        },
        confirmButton = { TextButton({ onSave(text) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CurrencyChips(selected: String, onPick: (String) -> Unit) {
    val local = remember { runCatching { java.util.Currency.getInstance(java.util.Locale.getDefault()).symbol }.getOrNull() }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        (listOfNotNull(local) + CurrencySuggestions).distinct().forEach { c -> FilterChip(selected == c, { onPick(c) }, { Text(c) }) }
    }
}

@Composable
fun PinSetupDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var errors by remember { mutableIntStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (first == null) R.string.choose_pin else R.string.confirm_pin)) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                PinDots(pin.length, errors)
                Spacer(Modifier.height(24.dp))
                PinPad(onDigit = { d ->
                    if (pin.length >= PIN_LENGTH) return@PinPad
                    pin += d
                    if (pin.length == PIN_LENGTH) {
                        val f = first
                        when {
                            f == null -> { first = pin; pin = "" }
                            f == pin -> onSave(pin)
                            else -> { errors++; first = null; pin = "" }
                        }
                    }
                }, onDelete = { pin = pin.dropLast(1) })
            }
        },
        confirmButton = {}, dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(minute: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val state = rememberTimePickerState(minute / 60, minute % 60)
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(stringResource(R.string.reminder_time)) },
        text = { TimePicker(state) },
        confirmButton = { TextButton({ onSave(state.hour * 60 + state.minute) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

fun ThemeMode.label() = when (this) { ThemeMode.SYSTEM -> R.string.system_default; ThemeMode.LIGHT -> R.string.light; ThemeMode.DARK -> R.string.dark }
fun HomeTab.label() = when (this) {
    HomeTab.WALLET -> R.string.tab_wallet; HomeTab.ACCOUNTS -> R.string.tab_accounts; HomeTab.ACTIVITY -> R.string.tab_activity
    HomeTab.INVESTMENTS -> R.string.tab_invest; HomeTab.TOOLS -> R.string.tab_tools
}
