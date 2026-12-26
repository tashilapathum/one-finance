package com.tantalum.onefinance.data.ads

import android.app.Activity
import android.os.SystemClock
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdPreloader
import com.tantalum.onefinance.BuildConfig
import com.tantalum.onefinance.data.prefs.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * The one full-screen ad: after a real visit to Reports, at most once a day, and only if it is
 * already loaded. If it isn't, the user just goes back; nothing ever waits for an ad.
 */
class InterstitialController(
    private val ads: AdsManager,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private val unitId = BuildConfig.AD_UNIT_INTERSTITIAL
    private var openedAt = 0L
    private var preloading = false

    fun onReportsOpened() {
        openedAt = SystemClock.elapsedRealtime()
        if (unitId.isBlank()) return
        scope.launch(Dispatchers.Main) {
            if (preloading || !ads.adsEnabled.value) return@launch
            if (!AdsPolicy.interstitialCapOpen(settings.current().lastInterstitialAt, System.currentTimeMillis())) return@launch
            preloading = InterstitialAdPreloader.start(unitId, PreloadConfiguration(AdRequest.Builder(unitId).build(), 1))
        }
    }

    fun onReportsLeft(activity: Activity) {
        val visit = (SystemClock.elapsedRealtime() - openedAt).milliseconds
        scope.launch(Dispatchers.Main) {
            if (!preloading) return@launch
            val now = System.currentTimeMillis()
            if (ads.adsEnabled.value && !activity.isFinishing && AdsPolicy.interstitialAllowed(settings.current().lastInterstitialAt, now, visit)) {
                InterstitialAdPreloader.pollAd(unitId)?.let { ad ->
                    settings.update { it.copy(lastInterstitialAt = now) }
                    ad.show(activity)
                }
            }
            InterstitialAdPreloader.destroy(unitId)
            preloading = false
        }
    }
}
