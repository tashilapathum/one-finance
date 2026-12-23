package com.tantalum.onefinance.core.time

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

object Formats {
    val date: DateTimeFormatter get() = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    val shortDate: DateTimeFormatter get() = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
    val time: DateTimeFormatter get() = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    val dateTime: DateTimeFormatter get() = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    val monthYear: DateTimeFormatter get() = DateTimeFormatter.ofPattern("LLLL yyyy")
    val dayMonth: DateTimeFormatter get() = DateTimeFormatter.ofPattern("d MMM")

    fun formatDate(millis: Long): String = date.format(millis.toLocalDate())
    fun formatDateTime(millis: Long): String = dateTime.format(millis.toLocalDateTime())
    fun formatTime(millis: Long): String = time.format(millis.toLocalDateTime())
    fun formatDate(date: LocalDate): String = this.date.format(date)
}
