package com.tantalum.onefinance.data.billing

import android.app.Activity
import com.tantalum.onefinance.data.prefs.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/** Debug builds (package `.debug`) can't reach Play Billing; this unlocks Pro locally instead. */
class FakeProRepository(
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) : ProRepository {
    override val isPro: Flow<Boolean> = settings.settings.map { it.proCached }
    override val price = MutableStateFlow<String?>("$2.99 (debug)")
    override val purchaseState = MutableStateFlow<PurchaseState>(PurchaseState.Idle)
    override fun connect() = Unit
    override fun launchPurchase(activity: Activity) {
        scope.launch {
            purchaseState.value = PurchaseState.Pending
            delay(600.milliseconds)
            settings.update { it.copy(proCached = true) }
            purchaseState.value = PurchaseState.Purchased
        }
    }
    override fun restore() = Unit
}
