package com.tantalum.onefinance.data.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.tantalum.onefinance.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** The consent and ads SDK calls [AdsManager] needs, behind an interface so its rules can be tested. */
interface AdsGateway {
    /** Refreshes consent and shows the form if the user's region needs it. True when ads may be requested. */
    suspend fun gatherConsent(activity: Activity): Boolean
    suspend fun initialize()
    /** Lets the user change their choice. True when ads may still be requested. */
    suspend fun showPrivacyOptions(activity: Activity): Boolean
    /** True when the law where the user lives requires a way to change the choice. */
    val privacyOptionsRequired: Boolean
}

class GoogleAdsGateway(private val context: Context) : AdsGateway {
    private val consent by lazy { UserMessagingPlatform.getConsentInformation(context) }

    override val privacyOptionsRequired: Boolean
        get() = consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    override suspend fun gatherConsent(activity: Activity): Boolean = withContext(Dispatchers.Main) {
        val updated = suspendCancellableCoroutine { cont ->
            consent.requestConsentInfoUpdate(
                activity, ConsentRequestParameters.Builder().build(),
                { if (cont.isActive) cont.resume(true) },
                { error -> Log.w(TAG, "Consent update failed: ${error.message}"); if (cont.isActive) cont.resume(false) },
            )
        }
        if (updated) suspendCancellableCoroutine { cont ->
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                if (error != null) Log.w(TAG, "Consent form failed: ${error.message}")
                if (cont.isActive) cont.resume(Unit)
            }
        }
        // Offline, this falls back to the choice made in an earlier session.
        consent.canRequestAds()
    }

    override suspend fun initialize() = withContext(Dispatchers.IO) {
        // The validator covers test ads with popups that swallow taps. The card passes it (2026-12-26);
        // remove this line to check again after changing native_ad_card.xml.
        val config = InitializationConfig.Builder(BuildConfig.ADMOB_APP_ID).setNativeValidatorDisabled().build()
        MobileAds.initialize(context, config)
    }

    override suspend fun showPrivacyOptions(activity: Activity): Boolean = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
                if (error != null) Log.w(TAG, "Privacy options failed: ${error.message}")
                if (cont.isActive) cont.resume(Unit)
            }
        }
        consent.canRequestAds()
    }

    private companion object { const val TAG = "Ads" }
}
