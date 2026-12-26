package com.tantalum.onefinance.feature

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.money.MoneyFormatter
import com.tantalum.onefinance.data.db.LoanDirection
import com.tantalum.onefinance.domain.model.Bill
import com.tantalum.onefinance.domain.model.Loan
import com.tantalum.onefinance.feature.common.CalendarEvent
import com.tantalum.onefinance.feature.common.monthlyRule
import com.tantalum.onefinance.feature.common.toCalendarEvent
import com.tantalum.onefinance.feature.common.toIntent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class CalendarExportTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val formatter = MoneyFormatter("$", Locale.US)
    private val originalZone = TimeZone.getDefault()
    private val today = LocalDate.of(2027, 1, 10)

    @After fun tearDown() = TimeZone.setDefault(originalZone)

    private fun bill(monthly: Boolean = false, paid: Boolean = false, due: LocalDate? = today, title: String = "Rent") =
        Bill(1, title, Money(12_050), paid, if (paid) today else null, due, monthly, if (paid) 202701 else null, "Flat 2", true)

    private fun loan(direction: LoanDirection, settled: Boolean = false, due: LocalDate? = today) =
        Loan(1, direction, "Kamal", Money(5_000), today, due, settled, null, "")

    @Test fun allDayEventKeepsItsDateInEveryTimeZone() {
        for (zone in listOf("Asia/Colombo", "America/Los_Angeles")) {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            val intent = CalendarEvent("Pay Rent", today, "x", monthly = false).toIntent()
            val begin = intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0)
            val end = intent.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, 0)
            assertEquals(today.atStartOfDay(), Instant.ofEpochMilli(begin).atOffset(ZoneOffset.UTC).toLocalDateTime())
            assertEquals(today.atStartOfDay(), Instant.ofEpochMilli(end).atOffset(ZoneOffset.UTC).toLocalDateTime())
            assertTrue(intent.getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false))
            assertEquals(Intent.ACTION_INSERT, intent.action)
        }
    }

    @Test fun monthlyRuleFallsBackToTheLastDayOfShortMonths() {
        assertEquals("FREQ=MONTHLY", monthlyRule(LocalDate.of(2027, 1, 15)))
        assertEquals("FREQ=MONTHLY", monthlyRule(LocalDate.of(2027, 1, 28)))
        assertEquals("FREQ=MONTHLY;BYMONTHDAY=28,29;BYSETPOS=-1", monthlyRule(LocalDate.of(2027, 1, 29)))
        assertEquals("FREQ=MONTHLY;BYMONTHDAY=28,29,30;BYSETPOS=-1", monthlyRule(LocalDate.of(2027, 1, 30)))
        assertEquals("FREQ=MONTHLY;BYMONTHDAY=28,29,30,31;BYSETPOS=-1", monthlyRule(LocalDate.of(2027, 1, 31)))
    }

    @Test fun onlyMonthlyBillsRepeat() {
        val once = bill().toCalendarEvent(context, formatter, today)!!
        assertEquals("Pay Rent", once.title)
        assertEquals("$120.50\nFlat 2", once.description)
        assertFalse(once.toIntent().hasExtra(CalendarContract.Events.RRULE))
        val monthly = bill(monthly = true).toCalendarEvent(context, formatter, today)!!
        assertEquals("FREQ=MONTHLY", monthly.toIntent().getStringExtra(CalendarContract.Events.RRULE))
    }

    @Test fun nothingToAddWithoutADateOrNameOrWhenDone() {
        assertNull(bill(due = null).toCalendarEvent(context, formatter, today))
        assertNull(bill(title = " ").toCalendarEvent(context, formatter, today))
        assertNull(bill(paid = true).toCalendarEvent(context, formatter, today))
        assertNull(loan(LoanDirection.LENT, settled = true).toCalendarEvent(context, formatter))
        assertNull(loan(LoanDirection.LENT, due = null).toCalendarEvent(context, formatter))
        // A paid monthly bill still has a next date.
        assertEquals(today, bill(monthly = true, paid = true).toCalendarEvent(context, formatter, today)?.date)
    }

    @Test fun loanTitlesSayWhoPays() {
        assertEquals("Kamal pays you back", loan(LoanDirection.LENT).toCalendarEvent(context, formatter)?.title)
        assertEquals("Pay back Kamal", loan(LoanDirection.BORROWED).toCalendarEvent(context, formatter)?.title)
    }
}
