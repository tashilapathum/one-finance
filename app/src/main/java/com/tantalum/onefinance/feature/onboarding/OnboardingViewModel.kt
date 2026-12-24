package com.tantalum.onefinance.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.prefs.SettingsRepository
import com.tantalum.onefinance.data.prefs.ThemeMode
import com.tantalum.onefinance.data.repository.AccountRepository
import com.tantalum.onefinance.data.repository.CategoryRepository
import com.tantalum.onefinance.data.repository.TransactionRepository
import com.tantalum.onefinance.notifications.ReminderScheduler
import kotlinx.coroutines.launch

data class SetupChoices(
    val currency: String,
    val walletBalance: Money,
    val monthlyBudget: Money,
    val theme: ThemeMode,
    val dailyReminder: Boolean,
)

class OnboardingViewModel(
    private val settings: SettingsRepository,
    private val accounts: AccountRepository,
    private val categories: CategoryRepository,
    private val transactions: TransactionRepository,
    private val reminders: ReminderScheduler,
) : ViewModel() {

    /** Applies the theme as soon as it is picked, so the setup page previews it. */
    fun previewTheme(theme: ThemeMode) = viewModelScope.launch { settings.update { it.copy(themeMode = theme) } }

    fun finish(choices: SetupChoices, walletName: String, startingNote: String, defaultCategories: List<Pair<String, Int>>) = viewModelScope.launch {
        val wallet = accounts.walletId(walletName)
        categories.seedIfEmpty(defaultCategories)
        if (!choices.walletBalance.isZero) transactions.setBalance(wallet, choices.walletBalance, startingNote)
        settings.update {
            it.copy(currencySymbol = choices.currency.trim(), monthlyBudget = choices.monthlyBudget.abs().minor, themeMode = choices.theme,
                dailyReminder = choices.dailyReminder, onboardingDone = true, lastWhatsNewVersion = WHATS_NEW_VERSION)
        }
        reminders.apply(choices.dailyReminder, settings.current().reminderMinuteOfDay, true)
    }

    companion object {
        /** Bump when the What's New sheet has something new to say. */
        const val WHATS_NEW_VERSION = 26
    }
}
