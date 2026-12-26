package com.tantalum.onefinance.data.prefs

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class HomeTab { WALLET, ACCOUNTS, ACTIVITY, INVESTMENTS, TOOLS }

enum class LegacyMigrationState { NOT_NEEDED, PENDING, DONE, FAILED }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val currencySymbol: String = "",
    val monthlyBudget: Long = 0,
    val allowNegativeBalance: Boolean = false,
    val confirmExit: Boolean = false,
    val homeTab: HomeTab = HomeTab.WALLET,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val biometricUnlock: Boolean = false,
    val onboardingDone: Boolean = false,
    val lastWhatsNewVersion: Int = 0,
    val proCached: Boolean = false,
    val legacyMigration: LegacyMigrationState = LegacyMigrationState.NOT_NEEDED,
    val legacyMigrationSummary: String? = null,
    val quickListHintDismissed: Boolean = false,
    val dailyReminder: Boolean = false,
    val reminderMinuteOfDay: Int = 20 * 60,
    val billReminders: Boolean = true,
    /** First 2.0 launch: ads start a few days after this. 0 until recorded. */
    val adsGraceStart: Long = 0,
    val lastInterstitialAt: Long = 0,
) {
    val pinEnabled: Boolean get() = pinHash != null
}
