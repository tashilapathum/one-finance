package com.tantalum.onefinance.data.legacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class LegacyDatesTest {
    @Test fun usShort() = assertEquals(LocalDate.of(2026, 12, 24), LegacyDates.parse("12/24/26", Locale.US))
    @Test fun iso() = assertEquals(LocalDate.of(2026, 12, 24), LegacyDates.parse("2026-12-24", Locale.US))
    @Test fun ukShort() = assertEquals(LocalDate.of(2026, 12, 24), LegacyDates.parse("24/12/2026", Locale.UK))
    @Test fun notAvailable() { assertNull(LegacyDates.parse("N/A")); assertNull(LegacyDates.parse(null)); assertNull(LegacyDates.parse("soon")) }
    @Test fun timeOfDay() {
        assertEquals(20 * 60, LegacyDates.parseTimeOfDay("8:00 PM", Locale.US))
        assertEquals(20 * 60 + 30, LegacyDates.parseTimeOfDay("8:30\u202FPM", Locale.US))
        assertEquals(7 * 60 + 5, LegacyDates.parseTimeOfDay("07:05", Locale.UK))
    }
}
