package com.tantalum.onefinance.data.ads

import android.app.Activity
import com.tantalum.onefinance.data.billing.ProRepository
import com.tantalum.onefinance.data.prefs.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration

/**
 * Decides whether this user gets ads at all. Pro users and new users never reach the consent form
 * or the ads SDK, so nothing is collected for them.
 */
class AdsManager(
    private val settings: SettingsRepository,
    private val pro: ProRepository,
    private val gateway: AdsGateway,
    scope: CoroutineScope,
    private val grace: Duration,
    /** False while the build has no ad unit IDs: then there is nothing to ask consent for. */
    private val hasAdUnits: Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private var initialized = false
    private val allowed = MutableStateFlow(false)

    /** Ads may be requested and shown right now. Turns false the moment Pro is bought. */
    val adsEnabled: StateFlow<Boolean> = combine(allowed, pro.isPro) { a, isPro -> a && !isPro }
        .stateIn(scope, SharingStarted.Eagerly, false)

    private val optionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = combine(optionsRequired, pro.isPro) { r, isPro -> r && !isPro }
        .stateIn(scope, SharingStarted.Eagerly, false)

    /** Starts the ad-free period on the first 2.0 launch (new installs and 1.x upgrades alike). */
    suspend fun recordFirstLaunch() {
        if (settings.current().adsGraceStart == 0L) settings.update { it.copy(adsGraceStart = clock()) }
    }

    /** Call when the main screen is up. Does nothing if ads are already running this session. */
    suspend fun start(activity: Activity) = mutex.withLock {
        if (!hasAdUnits || allowed.value || pro.isPro.first()) return@withLock
        if (!AdsPolicy.graceOver(settings.current().adsGraceStart, clock(), grace)) return@withLock
        apply(gateway.gatherConsent(activity))
    }

    suspend fun changePrivacyOptions(activity: Activity) = mutex.withLock { apply(gateway.showPrivacyOptions(activity)) }

    private suspend fun apply(canRequestAds: Boolean) {
        optionsRequired.value = gateway.privacyOptionsRequired
        if (canRequestAds && !initialized) {
            gateway.initialize()
            initialized = true
        }
        allowed.value = canRequestAds
    }
}
