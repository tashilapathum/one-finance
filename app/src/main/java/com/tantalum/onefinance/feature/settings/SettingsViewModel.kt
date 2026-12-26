package com.tantalum.onefinance.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.app.UndoBus
import com.tantalum.onefinance.app.UndoMessage
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.security.PinHasher
import com.tantalum.onefinance.data.backup.BackupManager
import com.tantalum.onefinance.data.billing.ProRepository
import com.tantalum.onefinance.data.prefs.AppSettings
import com.tantalum.onefinance.data.prefs.HomeTab
import com.tantalum.onefinance.data.prefs.SettingsRepository
import com.tantalum.onefinance.data.prefs.ThemeMode
import com.tantalum.onefinance.notifications.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import android.app.Activity
import com.tantalum.onefinance.data.ads.AdsManager

data class SettingsUiState(val settings: AppSettings = AppSettings(), val isPro: Boolean = false, val adPrivacyOptions: Boolean = false)

class SettingsViewModel(
    private val repo: SettingsRepository,
    pro: ProRepository,
    private val backup: BackupManager,
    private val reminders: ReminderScheduler,
    private val undoBus: UndoBus,
    private val ads: AdsManager,
) : ViewModel() {
    val state: StateFlow<SettingsUiState> = combine(repo.settings, pro.isPro, ads.privacyOptionsRequired) { s, p, a -> SettingsUiState(s, p, a) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState())

    private fun update(f: (AppSettings) -> AppSettings) = viewModelScope.launch { repo.update(f) }

    fun changeAdPrivacy(activity: Activity) = viewModelScope.launch { ads.changePrivacyOptions(activity) }

    fun setTheme(t: ThemeMode) = update { it.copy(themeMode = t) }
    fun setDynamic(on: Boolean) = update { it.copy(dynamicColor = on) }
    fun setCurrency(symbol: String) = update { it.copy(currencySymbol = symbol.trim().take(6)) }
    fun setBudget(m: Money) = update { it.copy(monthlyBudget = m.abs().minor) }
    fun setHome(t: HomeTab) = update { it.copy(homeTab = t) }
    fun setAllowNegative(on: Boolean) = update { it.copy(allowNegativeBalance = on) }
    fun setConfirmExit(on: Boolean) = update { it.copy(confirmExit = on) }
    fun setBiometric(on: Boolean) = update { it.copy(biometricUnlock = on) }
    fun setPin(pin: String) = update { val h = PinHasher.hash(pin); it.copy(pinHash = h.hash, pinSalt = h.salt) }
    fun removePin() = update { it.copy(pinHash = null, pinSalt = null, biometricUnlock = false) }

    fun setDailyReminder(on: Boolean, minute: Int = state.value.settings.reminderMinuteOfDay) = viewModelScope.launch {
        repo.update { it.copy(dailyReminder = on, reminderMinuteOfDay = minute) }
        val s = repo.current(); reminders.apply(s.dailyReminder, s.reminderMinuteOfDay, s.billReminders)
    }
    fun setBillReminders(on: Boolean) = viewModelScope.launch {
        repo.update { it.copy(billReminders = on) }
        val s = repo.current(); reminders.apply(s.dailyReminder, s.reminderMinuteOfDay, s.billReminders)
    }

    fun exportBackup(uri: Uri, done: String, failed: String) = viewModelScope.launch {
        runCatching { backup.export(uri) }.onSuccess { undoBus.post(UndoMessage(done)) }.onFailure { undoBus.post(UndoMessage(failed)) }
    }
    fun exportCsv(uri: Uri, done: String, failed: String) = viewModelScope.launch {
        runCatching { backup.exportCsv(uri) }.onSuccess { undoBus.post(UndoMessage(done)) }.onFailure { undoBus.post(UndoMessage(failed)) }
    }
    fun restore(uri: Uri, done: String, failed: String) = viewModelScope.launch {
        runCatching { backup.restore(uri) }.onSuccess { undoBus.post(UndoMessage(done)) }.onFailure { undoBus.post(UndoMessage(failed + " " + (it.message ?: ""))) }
    }
}
