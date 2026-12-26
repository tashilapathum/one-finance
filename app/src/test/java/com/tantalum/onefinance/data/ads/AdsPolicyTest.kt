package com.tantalum.onefinance.data.ads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class AdsPolicyTest {
    private val start = 1_800_000_000_000L
    private fun at(offset: kotlin.time.Duration) = start + offset.inWholeMilliseconds

    @Test fun `grace period ends after exactly seven days`() {
        assertFalse(AdsPolicy.graceOver(start, at(7.days - 1.milliseconds), 7.days))
        assertTrue(AdsPolicy.graceOver(start, at(7.days), 7.days))
    }

    @Test fun `an unset grace start never allows ads`() {
        assertFalse(AdsPolicy.graceOver(0, at(100.days), 7.days))
    }

    @Test fun `interstitial needs twenty seconds in reports`() {
        assertFalse(AdsPolicy.interstitialAllowed(0, start, 19.seconds))
        assertTrue(AdsPolicy.interstitialAllowed(0, start, 20.seconds))
    }

    @Test fun `interstitial shows at most once in 24 hours`() {
        assertFalse(AdsPolicy.interstitialAllowed(start, at(24.hours - 1.milliseconds), 60.seconds))
        assertTrue(AdsPolicy.interstitialAllowed(start, at(24.hours), 60.seconds))
    }

    @Test fun `a clock set back does not unlock another interstitial`() {
        assertFalse(AdsPolicy.interstitialAllowed(start, at((-2).days), 60.seconds))
    }

    @Test fun `activity card needs enough plain history`() {
        assertTrue(AdsPolicy.activityCardAllowed(dayGroups = 3, entries = 10, narrowed = false))
        assertFalse(AdsPolicy.activityCardAllowed(dayGroups = 2, entries = 10, narrowed = false))
        assertFalse(AdsPolicy.activityCardAllowed(dayGroups = 3, entries = 9, narrowed = false))
        assertFalse(AdsPolicy.activityCardAllowed(dayGroups = 3, entries = 10, narrowed = true))
    }

    @Test fun `a card only enters below the visible area`() {
        assertTrue(AdsPolicy.belowVisibleArea(slotIndex = 8, lastVisibleIndex = 6))
        // The slot's neighbour is on screen, so the card would pop into view.
        assertFalse(AdsPolicy.belowVisibleArea(slotIndex = 8, lastVisibleIndex = 7))
        assertFalse(AdsPolicy.belowVisibleArea(slotIndex = 8, lastVisibleIndex = 12))
        // Not laid out yet.
        assertFalse(AdsPolicy.belowVisibleArea(slotIndex = 8, lastVisibleIndex = null))
    }
}
