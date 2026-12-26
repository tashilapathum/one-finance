package com.tantalum.onefinance.data.ads

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** When ads may appear. Pure rules: times are passed in, nothing here touches the SDK. */
object AdsPolicy {
    /** An interstitial only follows a real visit to Reports, not a quick look. */
    val MIN_REPORTS_VISIT = 20.seconds
    val INTERSTITIAL_INTERVAL = 24.hours

    const val ACTIVITY_AFTER_DAY_GROUPS = 3
    const val ACTIVITY_MIN_ENTRIES = 10
    const val WALLET_MIN_RECENT = 5

    fun graceOver(graceStart: Long, now: Long, grace: Duration): Boolean =
        graceStart > 0 && (now - graceStart).milliseconds >= grace

    fun interstitialCapOpen(lastShownAt: Long, now: Long): Boolean =
        lastShownAt == 0L || (now - lastShownAt).milliseconds >= INTERSTITIAL_INTERVAL

    fun interstitialAllowed(lastShownAt: Long, now: Long, visit: Duration): Boolean =
        visit >= MIN_REPORTS_VISIT && interstitialCapOpen(lastShownAt, now)

    /** [narrowed]: the user is searching, filtering or sorting, so they are looking for something. */
    fun activityCardAllowed(dayGroups: Int, entries: Int, narrowed: Boolean): Boolean =
        !narrowed && dayGroups >= ACTIVITY_AFTER_DAY_GROUPS && entries >= ACTIVITY_MIN_ENTRIES

    /** True when inserting an item at [slotIndex] can't move or cover anything on screen. */
    fun belowVisibleArea(slotIndex: Int, lastVisibleIndex: Int?): Boolean =
        lastVisibleIndex != null && lastVisibleIndex < slotIndex - 1
}
