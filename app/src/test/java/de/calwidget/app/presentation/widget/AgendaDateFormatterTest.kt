package de.calwidget.app.presentation.widget

import de.calwidget.app.domain.model.CalendarEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

class AgendaDateFormatterTest {

    private val berlinZone: ZoneId = ZoneId.of("Europe/Berlin")
    private val today: LocalDate = LocalDate.of(2026, 12, 29)

    @Test
    fun `formatDayHeader labels today and tomorrow explicitly`() {
        assertTrue(AgendaDateFormatter.formatDayHeader(today, today).startsWith("Heute ·"))
        assertTrue(AgendaDateFormatter.formatDayHeader(today.plusDays(1), today).startsWith("Morgen ·"))
    }

    @Test
    fun `formatEventTime returns all day label for all day events`() {
        val event = CalendarEvent(
            id = 1L,
            calendarId = 1L,
            calendarName = "Familie",
            calendarColorArgb = 0xFF10B981.toInt(),
            title = "Feiertag",
            startMillis = 0L,
            endMillis = 0L,
            isAllDay = true,
            location = null
        )
        assertEquals("Ganztägig", AgendaDateFormatter.formatEventTime(event, berlinZone))
    }

    @Test
    fun `formatEventTime renders German 24h range for timed events`() {
        val start = today.atTime(9, 30).atZone(berlinZone).toInstant().toEpochMilli()
        val end = today.atTime(11, 0).atZone(berlinZone).toInstant().toEpochMilli()
        val event = CalendarEvent(
            id = 2L,
            calendarId = 2L,
            calendarName = "Ehefrau",
            calendarColorArgb = 0xFFEC4899.toInt(),
            title = "Termin",
            startMillis = start,
            endMillis = end,
            isAllDay = false,
            location = null
        )
        assertEquals("09:30–11:00", AgendaDateFormatter.formatEventTime(event, berlinZone))
    }
}
