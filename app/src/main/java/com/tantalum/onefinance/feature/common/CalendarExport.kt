package com.tantalum.onefinance.feature.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.money.MoneyFormatter
import com.tantalum.onefinance.core.time.startMillis
import com.tantalum.onefinance.data.db.LoanDirection
import com.tantalum.onefinance.domain.model.Bill
import com.tantalum.onefinance.domain.model.Loan
import java.time.LocalDate
import java.time.ZoneOffset

/** An all-day event handed to the user's calendar app, which shows it for them to save. */
data class CalendarEvent(val title: String, val date: LocalDate, val description: String, val monthly: Boolean)

/** Null when there is nothing to schedule: no name or date, or a one-off bill that's already paid. */
fun Bill.toCalendarEvent(context: Context, formatter: MoneyFormatter, today: LocalDate = LocalDate.now()): CalendarEvent? {
    if (title.isBlank() || dueDate == null || !(isMonthly || isDue(today))) return null
    return CalendarEvent(context.getString(R.string.calendar_pay_bill, title), dueDate, describe(formatter, amount, remarks), isMonthly)
}

/** Null when there is nothing to schedule: no person or pay-back date, or already settled. */
fun Loan.toCalendarEvent(context: Context, formatter: MoneyFormatter): CalendarEvent? {
    if (person.isBlank() || dueDate == null || settled) return null
    val title = if (direction == LoanDirection.LENT) R.string.calendar_loan_lent else R.string.calendar_loan_borrowed
    return CalendarEvent(context.getString(title, person), dueDate, describe(formatter, amount, details), monthly = false)
}

private fun describe(formatter: MoneyFormatter, amount: Money, notes: String) =
    listOf(if (amount.isZero) "" else formatter.format(amount), notes).filter { it.isNotBlank() }.joinToString("\n")

fun CalendarEvent.toIntent(): Intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
    .putExtra(CalendarContract.Events.TITLE, title)
    .putExtra(CalendarContract.Events.DESCRIPTION, description)
    .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
    // Calendars read all-day times as UTC dates. The end is the same day: Google Calendar counts it in the event.
    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, date.startMillis(ZoneOffset.UTC))
    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, date.startMillis(ZoneOffset.UTC))
    .apply { if (monthly) putExtra(CalendarContract.Events.RRULE, monthlyRule(date)) }

/** Plain monthly rules skip months that don't have the day; from the 29th on, use the month's last fitting day. */
fun monthlyRule(date: LocalDate): String =
    if (date.dayOfMonth <= 28) "FREQ=MONTHLY"
    else "FREQ=MONTHLY;BYMONTHDAY=${(28..date.dayOfMonth).joinToString(",")};BYSETPOS=-1"

fun Context.addToCalendar(event: CalendarEvent) {
    try {
        startActivity(event.toIntent())
    } catch (_: ActivityNotFoundException) {
        // A toast, because the snackbar would be hidden behind the open sheet.
        Toast.makeText(this, R.string.no_calendar_app, Toast.LENGTH_LONG).show()
    }
}
