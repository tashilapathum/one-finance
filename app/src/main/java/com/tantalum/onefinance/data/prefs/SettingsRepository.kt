package com.tantalum.onefinance.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class SettingsRepository(private val store: DataStore<Preferences>) {

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val currency = stringPreferencesKey("currency_symbol")
        val budget = longPreferencesKey("monthly_budget")
        val allowNegative = booleanPreferencesKey("allow_negative")
        val confirmExit = booleanPreferencesKey("confirm_exit")
        val homeTab = stringPreferencesKey("home_tab")
        val pinHash = stringPreferencesKey("pin_hash")
        val pinSalt = stringPreferencesKey("pin_salt")
        val biometric = booleanPreferencesKey("biometric")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val whatsNew = intPreferencesKey("whats_new_version")
        val pro = booleanPreferencesKey("pro_cached")
        val legacy = stringPreferencesKey("legacy_migration")
        val legacySummary = stringPreferencesKey("legacy_migration_summary")
        val quickHint = booleanPreferencesKey("quick_list_hint_dismissed")
        val dailyReminder = booleanPreferencesKey("daily_reminder")
        val reminderMinute = intPreferencesKey("reminder_minute")
        val billReminders = booleanPreferencesKey("bill_reminders")
        val adsGraceStart = longPreferencesKey("ads_grace_start")
        val lastInterstitial = longPreferencesKey("last_interstitial_at")
    }

    val settings: Flow<AppSettings> = store.data.map(::read)

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { p -> write(p, transform(read(p))) }
    }

    private fun read(p: Preferences): AppSettings = AppSettings(
        themeMode = p[Keys.theme].toEnum(ThemeMode.SYSTEM),
        dynamicColor = p[Keys.dynamicColor] ?: false,
        currencySymbol = p[Keys.currency] ?: "",
        monthlyBudget = p[Keys.budget] ?: 0,
        allowNegativeBalance = p[Keys.allowNegative] ?: false,
        confirmExit = p[Keys.confirmExit] ?: false,
        homeTab = p[Keys.homeTab].toEnum(HomeTab.WALLET),
        pinHash = p[Keys.pinHash],
        pinSalt = p[Keys.pinSalt],
        biometricUnlock = p[Keys.biometric] ?: false,
        onboardingDone = p[Keys.onboardingDone] ?: false,
        lastWhatsNewVersion = p[Keys.whatsNew] ?: 0,
        proCached = p[Keys.pro] ?: false,
        legacyMigration = p[Keys.legacy].toEnum(LegacyMigrationState.NOT_NEEDED),
        legacyMigrationSummary = p[Keys.legacySummary],
        quickListHintDismissed = p[Keys.quickHint] ?: false,
        dailyReminder = p[Keys.dailyReminder] ?: false,
        reminderMinuteOfDay = p[Keys.reminderMinute] ?: (20 * 60),
        billReminders = p[Keys.billReminders] ?: true,
        adsGraceStart = p[Keys.adsGraceStart] ?: 0,
        lastInterstitialAt = p[Keys.lastInterstitial] ?: 0,
    )

    private fun write(p: MutablePreferences, s: AppSettings) {
        p[Keys.theme] = s.themeMode.name
        p[Keys.dynamicColor] = s.dynamicColor
        p[Keys.currency] = s.currencySymbol
        p[Keys.budget] = s.monthlyBudget
        p[Keys.allowNegative] = s.allowNegativeBalance
        p[Keys.confirmExit] = s.confirmExit
        p[Keys.homeTab] = s.homeTab.name
        if (s.pinHash != null) p[Keys.pinHash] = s.pinHash else p.remove(Keys.pinHash)
        if (s.pinSalt != null) p[Keys.pinSalt] = s.pinSalt else p.remove(Keys.pinSalt)
        p[Keys.biometric] = s.biometricUnlock
        p[Keys.onboardingDone] = s.onboardingDone
        p[Keys.whatsNew] = s.lastWhatsNewVersion
        p[Keys.pro] = s.proCached
        p[Keys.legacy] = s.legacyMigration.name
        if (s.legacyMigrationSummary != null) p[Keys.legacySummary] = s.legacyMigrationSummary else p.remove(Keys.legacySummary)
        p[Keys.quickHint] = s.quickListHintDismissed
        p[Keys.dailyReminder] = s.dailyReminder
        p[Keys.reminderMinute] = s.reminderMinuteOfDay
        p[Keys.billReminders] = s.billReminders
        p[Keys.adsGraceStart] = s.adsGraceStart
        p[Keys.lastInterstitial] = s.lastInterstitialAt
    }

    private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
        this?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default
}
