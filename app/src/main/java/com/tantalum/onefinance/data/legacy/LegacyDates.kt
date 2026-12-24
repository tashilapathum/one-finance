package com.tantalum.onefinance.data.legacy

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.time.temporal.ChronoField
import java.util.Locale

/** 1.x stored bill/loan dates as localized strings ("12/24/26", "2026-12-24", "N/A"). */
object LegacyDates {
    private val LOCALES = listOf(Locale.US, Locale.forLanguageTag("si-LK"), Locale.UK)

    fun parse(raw: String?, locale: Locale = Locale.getDefault()): LocalDate? {
        val text = raw?.trim()
        if (text.isNullOrEmpty() || text.equals("N/A", ignoreCase = true)) return null
        for (f in formatters(locale)) {
            runCatching { return LocalDate.parse(text, f) }
        }
        return null
    }

    private fun formatters(locale: Locale): List<DateTimeFormatter> = buildList {
        (listOf(locale) + LOCALES).distinct().forEach { l ->
            FormatStyle.entries.forEach { style -> add(DateTimeFormatter.ofLocalizedDate(style).withLocale(l)) }
        }
        add(DateTimeFormatter.ISO_LOCAL_DATE)
        listOf("M/d/yy", "M/d/yyyy", "d/M/yy", "d/M/yyyy", "dd.MM.yy", "dd.MM.yyyy", "yyyy/MM/dd", "d MMM yyyy", "MMM d, yyyy")
            .forEach { add(twoDigitYear(it, locale)) }
    }

    private fun twoDigitYear(pattern: String, locale: Locale): DateTimeFormatter =
        if (pattern.endsWith("yy") && !pattern.endsWith("yyyy")) {
            DateTimeFormatterBuilder()
                .appendPattern(pattern.removeSuffix("yy"))
                .appendValueReduced(ChronoField.YEAR, 2, 2, 2000)
                .toFormatter(locale)
        } else DateTimeFormatter.ofPattern(pattern, locale)

    /** "8:00 PM" / "20:00" → minutes since midnight. */
    fun parseTimeOfDay(raw: String, locale: Locale = Locale.getDefault()): Int? {
        val text = raw.trim().replace('\u202F', ' ').replace('\u00A0', ' ')
        val formats = (listOf(locale, Locale.US)).distinct().flatMap { l ->
            listOf(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(l), DateTimeFormatter.ofPattern("h:mm a", l))
        } + DateTimeFormatter.ofPattern("H:mm")
        for (f in formats) runCatching { return LocalTime.parse(text, f).let { it.hour * 60 + it.minute } }
        return null
    }
}
