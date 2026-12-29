package de.calwidget.app.domain.usecase

import de.calwidget.app.domain.model.CalendarEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class DeduplicateEventsUseCaseTest {

    private val useCase = DeduplicateEventsUseCase()
    private val berlinZone: ZoneId = ZoneId.of("Europe/Berlin")

    private fun timedEvent(
        id: Long,
        calendarId: Long,
        calendarName: String,
        color: Int,
        title: String,
        startHour: Int = 9,
        endHour: Int = 10,
        location: String? = null
    ): CalendarEvent {
        val date = LocalDate.of(2026, 12, 30)
        return CalendarEvent(
            id = id,
            calendarId = calendarId,
            calendarName = calendarName,
            calendarColorArgb = color,
            title = title,
            startMillis = date.atTime(startHour, 0).atZone(berlinZone).toInstant().toEpochMilli(),
            endMillis = date.atTime(endHour, 0).atZone(berlinZone).toInstant().toEpochMilli(),
            isAllDay = false,
            location = location
        )
    }

    @Test
    fun `merges identical events across calendars ignoring case whitespace and location`() {
        val personal = timedEvent(
            id = 10L,
            calendarId = 1L,
            calendarName = "Hauptkalender",
            color = 0xFF1D4ED8.toInt(),
            title = "  Zahnarzt   Termin ",
            location = null
        )
        val family = timedEvent(
            id = 20L,
            calendarId = 2L,
            calendarName = "Familie",
            color = 0xFF10B981.toInt(),
            title = "zahnarzt termin",
            location = "Praxis Mitte"
        )

        val result = useCase(listOf(personal, family))

        assertEquals(1, result.size)
        val merged = result.first()
        assertEquals(20L, merged.id)
        assertEquals("Praxis Mitte", merged.location)
        assertEquals(listOf("Familie", "Hauptkalender"), merged.mergedSources.map { it.calendarName })
    }

    @Test
    fun `keeps identical events within the same calendar separate`() {
        val first = timedEvent(
            id = 1L,
            calendarId = 2L,
            calendarName = "Familie",
            color = 0xFF10B981.toInt(),
            title = "Abholen"
        )
        val second = timedEvent(
            id = 2L,
            calendarId = 2L,
            calendarName = "Familie",
            color = 0xFF10B981.toInt(),
            title = "Abholen"
        )

        val result = useCase(listOf(first, second))

        assertEquals(2, result.size)
        assertEquals(listOf(1L, 2L), result.map { it.id })
    }

    @Test
    fun `pairs duplicates one to one across calendars when counts differ`() {
        val familyFirst = timedEvent(1L, 2L, "Familie", 0xFF10B981.toInt(), "Sport")
        val familySecond = timedEvent(2L, 2L, "Familie", 0xFF10B981.toInt(), "Sport")
        val personal = timedEvent(3L, 1L, "Hauptkalender", 0xFF1D4ED8.toInt(), "Sport")

        val result = useCase(listOf(familyFirst, familySecond, personal))

        assertEquals(2, result.size)
        assertEquals(listOf("Familie", "Hauptkalender"), result[0].mergedSources.map { it.calendarName })
        assertEquals(listOf("Familie"), result[1].mergedSources.map { it.calendarName })
    }

    @Test
    fun `does not merge all day event with timed event`() {
        val startUtc = LocalDate.of(2026, 12, 30).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val endUtc = LocalDate.of(2026, 12, 31).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val allDay = CalendarEvent(
            id = 1L,
            calendarId = 1L,
            calendarName = "Hauptkalender",
            calendarColorArgb = 0xFF1D4ED8.toInt(),
            title = "Feier",
            startMillis = startUtc,
            endMillis = endUtc,
            isAllDay = true,
            location = null
        )
        val timed = allDay.copy(
            id = 2L,
            calendarId = 2L,
            calendarName = "Familie",
            isAllDay = false
        )

        val result = useCase(listOf(allDay, timed))

        assertEquals(2, result.size)
    }

    @Test
    fun `merges all day events across calendars using normalized UTC dates`() {
        val startUtc = LocalDate.of(2026, 12, 30).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val endUtc = LocalDate.of(2026, 12, 31).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val calA = CalendarEvent(
            id = 1L,
            calendarId = 1L,
            calendarName = "Hauptkalender",
            calendarColorArgb = 0xFF1D4ED8.toInt(),
            title = "Urlaub",
            startMillis = startUtc,
            endMillis = endUtc,
            isAllDay = true,
            location = null
        )
        val calB = calA.copy(
            id = 2L,
            calendarId = 2L,
            calendarName = "Familie",
            calendarColorArgb = 0xFF10B981.toInt()
        )

        val result = useCase(listOf(calA, calB))

        assertEquals(1, result.size)
        assertEquals(2, result.first().mergedSources.size)
    }
}
