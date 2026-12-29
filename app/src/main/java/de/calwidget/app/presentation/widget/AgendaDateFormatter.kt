package de.calwidget.app.presentation.widget

import de.calwidget.app.domain.model.CalendarEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object AgendaDateFormatter {
    private val germanLocale: Locale = Locale.GERMAN
    private val headerDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EE, d. MMM", germanLocale)
    private val fullWeekdayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEEE, d. MMM", germanLocale)
    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", germanLocale)

    fun formatDayHeader(date: LocalDate, today: LocalDate): String {
        return when (date) {
            today -> "Heute · ${date.format(headerDateFormatter)}"
            today.plusDays(1) -> "Morgen · ${date.format(headerDateFormatter)}"
            else -> date.format(fullWeekdayFormatter)
        }
    }

    fun formatEventTime(
        event: CalendarEvent,
        zoneId: ZoneId,
        allDayLabel: String = "Ganztägig"
    ): String {
        if (event.isAllDay) return allDayLabel

        val startTime = Instant.ofEpochMilli(event.startMillis).atZone(zoneId).toLocalTime()
        val endTime = Instant.ofEpochMilli(maxOf(event.startMillis, event.endMillis))
            .atZone(zoneId)
            .toLocalTime()

        return if (event.endMillis > event.startMillis) {
            "${startTime.format(timeFormatter)}–${endTime.format(timeFormatter)}"
        } else {
            startTime.format(timeFormatter)
        }
    }
}
