package com.tantalum.onefinance.data.ads

import android.app.Activity
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.tantalum.onefinance.data.billing.ProRepository
import com.tantalum.onefinance.data.billing.PurchaseState
import com.tantalum.onefinance.data.prefs.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.time.Duration.Companion.days

@RunWith(RobolectricTestRunner::class)
class AdsManagerTest {
    private class FakePro(owned: Boolean) : ProRepository {
        override val isPro = MutableStateFlow(owned)
        override val price = MutableStateFlow<String?>(null)
        override val purchaseState = MutableStateFlow<PurchaseState>(PurchaseState.Idle)
        override fun connect() = Unit
        override fun launchPurchase(activity: Activity) = Unit
        override fun restore() = Unit
    }

    private class FakeGateway(var consent: Boolean = true, override val privacyOptionsRequired: Boolean = false) : AdsGateway {
        val calls = mutableListOf<String>()
        override suspend fun gatherConsent(activity: Activity): Boolean { calls += "consent"; return consent }
        override suspend fun initialize() { calls += "init" }
        override suspend fun showPrivacyOptions(activity: Activity): Boolean { calls += "options"; return consent }
    }

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val settings = SettingsRepository(PreferenceDataStoreFactory.create { File(context.filesDir, "ads-${System.nanoTime()}.preferences_pb") })
    private val activity = Robolectric.buildActivity(Activity::class.java).get()
    private var now = 1_800_000_000_000L

    @After fun tearDown() = scope.cancel()

    private fun manager(pro: ProRepository, gateway: AdsGateway, hasAdUnits: Boolean = true) =
        AdsManager(settings, pro, gateway, scope, 7.days, hasAdUnits) { now }

    @Test fun nothingRunsDuringTheGracePeriod() = runTest {
        val gateway = FakeGateway()
        val ads = manager(FakePro(false), gateway)
        ads.recordFirstLaunch()
        now += 6.days.inWholeMilliseconds
        ads.start(activity)
        assertEquals(emptyList<String>(), gateway.calls)
        assertFalse(ads.adsEnabled.value)
    }

    @Test fun consentComesBeforeTheSdkOnceGraceIsOver() = runTest {
        val gateway = FakeGateway()
        val ads = manager(FakePro(false), gateway)
        ads.recordFirstLaunch()
        now += 7.days.inWholeMilliseconds
        ads.start(activity)
        ads.start(activity)
        assertEquals(listOf("consent", "init"), gateway.calls)
        ads.adsEnabled.first { it }
    }

    @Test fun laterLaunchesDoNotRestartTheGracePeriod() = runTest {
        val ads = manager(FakePro(false), FakeGateway())
        val first = now
        ads.recordFirstLaunch()
        now += 3.days.inWholeMilliseconds
        ads.recordFirstLaunch()
        assertEquals(first, settings.current().adsGraceStart)
    }

    @Test fun proUsersNeverReachConsentOrTheSdk() = runTest {
        val gateway = FakeGateway(privacyOptionsRequired = true)
        val ads = manager(FakePro(true), gateway)
        settings.update { it.copy(adsGraceStart = 1) }
        ads.start(activity)
        assertEquals(emptyList<String>(), gateway.calls)
        assertFalse(ads.privacyOptionsRequired.value)
    }

    @Test fun refusedConsentMeansNoSdk() = runTest {
        val gateway = FakeGateway(consent = false)
        val ads = manager(FakePro(false), gateway)
        settings.update { it.copy(adsGraceStart = 1) }
        ads.start(activity)
        assertEquals(listOf("consent"), gateway.calls)
        assertFalse(ads.adsEnabled.value)
    }

    @Test fun aBuildWithoutAdUnitsNeverAsksForConsent() = runTest {
        val gateway = FakeGateway()
        val ads = manager(FakePro(false), gateway, hasAdUnits = false)
        settings.update { it.copy(adsGraceStart = 1) }
        ads.start(activity)
        assertEquals(emptyList<String>(), gateway.calls)
    }

    @Test fun buyingProTurnsAdsOffAtOnce() = runTest {
        val pro = FakePro(false)
        val ads = manager(pro, FakeGateway())
        settings.update { it.copy(adsGraceStart = 1) }
        ads.start(activity)
        ads.adsEnabled.first { it }
        pro.isPro.value = true
        ads.adsEnabled.first { !it }
    }

    @Test fun withdrawingConsentTurnsAdsOff() = runTest {
        val gateway = FakeGateway(privacyOptionsRequired = true)
        val ads = manager(FakePro(false), gateway)
        settings.update { it.copy(adsGraceStart = 1) }
        ads.start(activity)
        ads.adsEnabled.first { it }
        ads.privacyOptionsRequired.first { it }
        gateway.consent = false
        ads.changePrivacyOptions(activity)
        ads.adsEnabled.first { !it }
    }

    @Test fun adSettingsSurviveARoundTrip() = runTest {
        settings.update { it.copy(adsGraceStart = 11, lastInterstitialAt = 22) }
        settings.update { it.copy(confirmExit = true) }
        assertEquals(11L to 22L, settings.current().let { it.adsGraceStart to it.lastInterstitialAt })
    }
}
