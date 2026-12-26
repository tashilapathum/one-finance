package com.tantalum.onefinance.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.data.db.AppDatabase
import com.tantalum.onefinance.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What came over from 1.x, shown back to the user so they can see nothing was lost. */
data class CarriedOver(val entries: Int, val accounts: Int, val categories: Int, val pinEnabled: Boolean)

class WelcomeBackViewModel(
    private val db: AppDatabase,
    private val settings: SettingsRepository,
) : ViewModel() {

    val carriedOver: StateFlow<CarriedOver?> = flow {
        emit(
            CarriedOver(
                entries = db.transactionDao().visibleCount(),
                accounts = db.accountDao().observeWithBalances().first().size,
                categories = db.categoryDao().observeActive().first().size,
                pinEnabled = settings.current().pinEnabled,
            ),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun done() = viewModelScope.launch {
        settings.update { it.copy(lastWhatsNewVersion = OnboardingViewModel.WHATS_NEW_VERSION) }
    }
}
