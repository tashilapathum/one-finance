package com.tantalum.onefinance.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.data.billing.ProRepository
import com.tantalum.onefinance.data.legacy.ImportResult
import com.tantalum.onefinance.data.legacy.LegacyImporter
import com.tantalum.onefinance.data.prefs.AppSettings
import com.tantalum.onefinance.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import com.tantalum.onefinance.data.ads.AdsManager

sealed interface StartupState {
    data object Loading : StartupState
    data object Migrating : StartupState
    data class MigrationFailed(val message: String, val backup: File?) : StartupState
    data object Ready : StartupState
}

class RootViewModel(
    private val settingsRepository: SettingsRepository,
    private val importer: LegacyImporter,
    pro: ProRepository,
    private val ads: AdsManager,
    private val reminders: com.tantalum.onefinance.notifications.ReminderScheduler,
) : ViewModel() {

    val settings: StateFlow<AppSettings?> = settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _startup = MutableStateFlow<StartupState>(StartupState.Loading)
    val startup: StateFlow<StartupState> = _startup.asStateFlow()

    /** Locked until the PIN (or biometric) is accepted; re-locks when the app goes to background. */
    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    init {
        pro.connect()
        start()
    }

    fun start() {
        viewModelScope.launch {
            if (importer.needsImport()) {
                _startup.value = StartupState.Migrating
                when (val result = importer.run()) {
                    is ImportResult.Failure -> {
                        _startup.value = StartupState.MigrationFailed(result.error.message ?: result.error.javaClass.simpleName, result.backupDir)
                        return@launch
                    }
                    else -> Unit
                }
            }
            // (Re)schedule reminders on every start: covers fresh imports and app updates.
            settingsRepository.current().takeIf { it.onboardingDone }?.let { reminders.apply(it.dailyReminder, it.reminderMinuteOfDay, it.billReminders) }
            ads.recordFirstLaunch()
            _startup.value = StartupState.Ready
        }
    }

    private val _pendingEntry = MutableStateFlow<com.tantalum.onefinance.feature.entry.EntryKind?>(null)
    /** An entry sheet requested from outside the app (home-screen widget). */
    val pendingEntry: StateFlow<com.tantalum.onefinance.feature.entry.EntryKind?> = _pendingEntry.asStateFlow()
    fun requestEntry(kind: com.tantalum.onefinance.feature.entry.EntryKind) { _pendingEntry.value = kind }
    fun consumeEntry() { _pendingEntry.value = null }

    fun unlock() { _unlocked.value = true }
    fun lock() { _unlocked.value = false }

    fun latestBackup(): File? = importer.latestBackup()
}
