package com.tantalum.onefinance.core.time

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/** A half-open time range [startMillis, endMillis). */
data class TimeRange(val startMillis: Long, val endMillis: Long) {
    operator fun contains(millis: Long) = millis in startMillis until endMillis
}

enum class PeriodKind { DAY, WEEK, MONTH }

object DateRanges {
    val zone: ZoneId get() = ZoneId.systemDefault()

    fun firstDayOfWeek(locale: Locale = Locale.getDefault()): DayOfWeek = WeekFields.of(locale).firstDayOfWeek

    fun day(date: LocalDate): TimeRange = TimeRange(date.startMillis(), date.plusDays(1).startMillis())

    fun week(date: LocalDate, locale: Locale = Locale.getDefault()): TimeRange {
        val start = date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek(locale)))
        return TimeRange(start.startMillis(), start.plusWeeks(1).startMillis())
    }

    fun month(date: LocalDate): TimeRange {
        val ym = YearMonth.from(date)
        return TimeRange(ym.atDay(1).startMillis(), ym.plusMonths(1).atDay(1).startMillis())
    }

    fun of(kind: PeriodKind, date: LocalDate): TimeRange = when (kind) {
        PeriodKind.DAY -> day(date)
        PeriodKind.WEEK -> week(date)
        PeriodKind.MONTH -> month(date)
    }

    fun previous(kind: PeriodKind, date: LocalDate): LocalDate = when (kind) {
        PeriodKind.DAY -> date.minusDays(1)
        PeriodKind.WEEK -> date.minusWeeks(1)
        PeriodKind.MONTH -> date.minusMonths(1)
    }

    fun next(kind: PeriodKind, date: LocalDate): LocalDate = when (kind) {
        PeriodKind.DAY -> date.plusDays(1)
        PeriodKind.WEEK -> date.plusWeeks(1)
        PeriodKind.MONTH -> date.plusMonths(1)
    }
}

fun LocalDate.startMillis(zone: ZoneId = ZoneId.systemDefault()): Long = atStartOfDay(zone).toInstant().toEpochMilli()

fun Long.toLocalDate(zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

fun Long.toLocalDateTime(zone: ZoneId = ZoneId.systemDefault()): LocalDateTime = Instant.ofEpochMilli(this).atZone(zone).toLocalDateTime()

fun LocalDateTime.toMillis(zone: ZoneId = ZoneId.systemDefault()): Long = atZone(zone).toInstant().toEpochMilli()

/** Combine a picked date with the time-of-day of [timeSource] (used when back-dating entries). */
fun LocalDate.atTimeOf(timeSource: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    atTime(timeSource.toLocalDateTime(zone).toLocalTime()).toMillis(zone)
