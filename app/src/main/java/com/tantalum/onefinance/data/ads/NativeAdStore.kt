package com.tantalum.onefinance.data.ads

import android.os.SystemClock
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.tantalum.onefinance.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

enum class AdPlacement(val unitId: String) {
    ACTIVITY(BuildConfig.AD_UNIT_ACTIVITY),
    REPORTS(BuildConfig.AD_UNIT_REPORTS),
    TOOLS(BuildConfig.AD_UNIT_TOOLS),
    WALLET(BuildConfig.AD_UNIT_WALLET),
}

/**
 * Holds at most one native ad per placement, so scrolling or switching tabs reuses the ad instead
 * of requesting another. Requests carry only the ad unit: never anything about the user's money.
 * All state is touched on the main thread only.
 */
class NativeAdStore(private val ads: AdsManager, private val scope: CoroutineScope) {
    private class Slot {
        val ad = MutableStateFlow<NativeAd?>(null)
        var loadedAt = 0L
        var requestedAt = 0L
        var loading = false
    }

    private val slots = AdPlacement.entries.associateWith { Slot() }

    init {
        scope.launch(Dispatchers.Main) {
            ads.adsEnabled.collect { enabled -> if (!enabled) slots.values.forEach { replace(it, null) } }
        }
    }

    fun ad(placement: AdPlacement): StateFlow<NativeAd?> = slots.getValue(placement).ad.asStateFlow()

    /** Call when a screen with this placement opens. */
    fun load(placement: AdPlacement) {
        scope.launch(Dispatchers.Main) {
            val slot = slots.getValue(placement)
            val now = SystemClock.elapsedRealtime()
            if (!ads.adsEnabled.value || placement.unitId.isBlank() || slot.loading) return@launch
            if (slot.ad.value != null) {
                if ((now - slot.loadedAt).milliseconds < MAX_AGE) return@launch
                replace(slot, null)
            }
            if (slot.requestedAt != 0L && (now - slot.requestedAt).milliseconds < RETRY_AFTER) return@launch
            slot.loading = true
            slot.requestedAt = now
            val request = NativeAdRequest.Builder(placement.unitId, listOf(NativeAd.NativeAdType.NATIVE)).build()
            // The SDK calls back on a background thread.
            NativeAdLoader.load(request, object : NativeAdLoaderCallback {
                override fun onNativeAdLoaded(nativeAd: NativeAd) {
                    scope.launch(Dispatchers.Main) {
                        slot.loading = false
                        if (!ads.adsEnabled.value) { nativeAd.destroy(); return@launch }
                        slot.loadedAt = SystemClock.elapsedRealtime()
                        replace(slot, nativeAd)
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.d("Ads", "No ad for $placement: ${adError.message}")
                    scope.launch(Dispatchers.Main) { slot.loading = false }
                }
            })
        }
    }

    private fun replace(slot: Slot, ad: NativeAd?) {
        val old = slot.ad.value
        slot.ad.value = ad
        old?.destroy()
    }

    private companion object {
        /** Google's limit for keeping a loaded native ad. */
        val MAX_AGE = 1.hours
        val RETRY_AFTER = 30.seconds
    }
}
