package de.calwidget.app.domain.usecase

import app.cash.turbine.test
import de.calwidget.app.domain.model.CalendarAccount
import de.calwidget.app.domain.model.CalendarEvent
import de.calwidget.app.domain.model.CalendarFilterPreferences
import de.calwidget.app.domain.repository.CalendarRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class GetUpcomingEventsUseCaseTest {

    private val repository: CalendarRepository = mockk()
    private val deduplicateEventsUseCase = DeduplicateEventsUseCase()
    private val useCase = GetUpcomingEventsUseCase(repository, deduplicateEventsUseCase)

    private val berlinZone: ZoneId = ZoneId.of("Europe/Berlin")
    private val today: LocalDate = LocalDate.of(2026, 12, 29)

    private val calendars = listOf(
        CalendarAccount(1L, "Hauptkalender", "me@example.com", 0xFF1D4ED8.toInt()),
        CalendarAccount(2L, "Familie", "family@group.calendar.google.com", 0xFF10B981.toInt()),
        CalendarAccount(3L, "Ehefrau", "wife@example.com", 0xFFEC4899.toInt())
    )

    @Test
    fun `unconfigured selection queries all available calendars`() = runTest {
        every { repository.observePreferences() } returns flowOf(
            CalendarFilterPreferences(selectedCalendarIds = null, daysAhead = 7)
        )
        coEvery { repository.getAvailableCalendars() } returns calendars
        coEvery { repository.getEventsForRange(setOf(1L, 2L, 3L), any(), any()) } returns emptyList()

        useCase(today = today, zoneId = berlinZone).test {
            assertTrue(awaitItem().isEmpty())
            awaitComplete()
        }

        coVerify(exactly = 1) { repository.getEventsForRange(setOf(1L, 2L, 3L), any(), any()) }
    }

    @Test
    fun `filtered selection ignores stale calendar ids`() = runTest {
        every { repository.observePreferences() } returns flowOf(
            CalendarFilterPreferences(selectedCalendarIds = setOf(2L, 3L, 999L), daysAhead = 14)
        )
        coEvery { repository.getAvailableCalendars() } returns calendars
        coEvery { repository.getEventsForRange(setOf(2L, 3L), any(), any()) } returns emptyList()

        useCase(today = today, zoneId = berlinZone).test {
            assertTrue(awaitItem().isEmpty())
            awaitComplete()
        }

        coVerify(exactly = 1) { repository.getEventsForRange(setOf(2L, 3L), any(), any()) }
    }

    @Test
    fun `empty explicit selection skips event query`() = runTest {
        every { repository.observePreferences() } returns flowOf(
            CalendarFilterPreferences(selectedCalendarIds = emptySet(), daysAhead = 14)
        )
        coEvery { repository.getAvailableCalendars() } returns calendars

        useCase(today = today, zoneId = berlinZone).test {
            assertTrue(awaitItem().isEmpty())
            awaitComplete()
        }

        coVerify(exactly = 0) { repository.getEventsForRange(any(), any(), any()) }
    }

    @Test
    fun `all day UTC event stays on correct local date in Berlin timezone`() = runTest {
        val allDayStart = LocalDate.of(2026, 12, 30).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val allDayEnd = LocalDate.of(2026, 12, 31).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val birthday = CalendarEvent(
            id = 10L,
            calendarId = 2L,
            calendarName = "Familie",
            calendarColorArgb = 0xFF10B981.toInt(),
            title = "Geburtstag",
            startMillis = allDayStart,
            endMillis = allDayEnd,
            isAllDay = true,
            location = null
        )

        every { repository.observePreferences() } returns flowOf(
            CalendarFilterPreferences(selectedCalendarIds = setOf(2L), daysAhead = 7)
        )
        coEvery { repository.getAvailableCalendars() } returns calendars
        coEvery { repository.getEventsForRange(setOf(2L), any(), any()) } returns listOf(birthday)

        useCase(today = today, zoneId = berlinZone).test {
            val result = awaitItem()
            assertEquals(1, result.size)
            assertEquals(LocalDate.of(2026, 12, 30), result.first().date)
            assertEquals("Geburtstag", result.first().events.first().title)
            awaitComplete()
        }
    }

    @Test
    fun `multi day event spans clamped days and midnight ending event does not spill over`() = runTest {
        val tripStart = LocalDate.of(2026, 12, 28).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val tripEndExclusive = LocalDate.of(2026, 12, 31).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val eveningStart = LocalDate.of(2026, 12, 29).atTime(20, 0).atZone(berlinZone).toInstant().toEpochMilli()
        val eveningEndMidnight = LocalDate.of(2026, 12, 30).atStartOfDay(berlinZone).toInstant().toEpochMilli()

        val trip = CalendarEvent(
            id = 1L,
            calendarId = 2L,
            calendarName = "Familie",
            calendarColorArgb = 0xFF10B981.toInt(),
            title = "Winterurlaub",
            startMillis = tripStart,
            endMillis = tripEndExclusive,
            isAllDay = true,
            location = null
        )
        val evening = CalendarEvent(
            id = 2L,
            calendarId = 3L,
            calendarName = "Ehefrau",
            calendarColorArgb = 0xFFEC4899.toInt(),
            title = "Abendessen",
            startMillis = eveningStart,
            endMillis = eveningEndMidnight,
            isAllDay = false,
            location = null
        )

        every { repository.observePreferences() } returns flowOf(
            CalendarFilterPreferences(selectedCalendarIds = setOf(2L, 3L), daysAhead = 3)
        )
        coEvery { repository.getAvailableCalendars() } returns calendars
        coEvery { repository.getEventsForRange(setOf(2L, 3L), any(), any()) } returns listOf(evening, trip)

        useCase(today = today, zoneId = berlinZone).test {
            val groups = awaitItem()
            assertEquals(2, groups.size)

            assertEquals(LocalDate.of(2026, 12, 29), groups[0].date)
            assertEquals(listOf("Winterurlaub", "Abendessen"), groups[0].events.map { it.title })

            assertEquals(LocalDate.of(2026, 12, 30), groups[1].date)
            assertEquals(listOf("Winterurlaub"), groups[1].events.map { it.title })

            awaitComplete()
        }
    }

    @Test
    fun `deduplicateEvents enabled merges duplicate event across Hauptkalender and Familie`() = runTest {
        val start = LocalDate.of(2026, 12, 30).atTime(10, 0).atZone(berlinZone).toInstant().toEpochMilli()
        val end = LocalDate.of(2026, 12, 30).atTime(11, 0).atZone(berlinZone).toInstant().toEpochMilli()
        val personal = CalendarEvent(
            id = 1L,
            calendarId = 1L,
            calendarName = "Hauptkalender",
            calendarColorArgb = 0xFF1D4ED8.toInt(),
            title = "Kino",
            startMillis = start,
            endMillis = end,
            isAllDay = false,
            location = null
        )
        val family = personal.copy(
            id = 2L,
            calendarId = 2L,
            calendarName = "Familie",
            calendarColorArgb = 0xFF10B981.toInt()
        )

        every { repository.observePreferences() } returns flowOf(
            CalendarFilterPreferences(
                selectedCalendarIds = setOf(1L, 2L),
                daysAhead = 7,
                deduplicateEvents = true
            )
        )
        coEvery { repository.getAvailableCalendars() } returns calendars
        coEvery { repository.getEventsForRange(setOf(1L, 2L), any(), any()) } returns listOf(personal, family)

        useCase(today = today, zoneId = berlinZone).test {
            val groups = awaitItem()
            assertEquals(1, groups.size)
            assertEquals(1, groups.first().events.size)
            assertEquals(
                listOf("Familie", "Hauptkalender"),
                groups.first().events.first().mergedSources.map { it.calendarName }
            )
            awaitComplete()
        }
    }

    @Test
    fun `deduplicateEvents disabled keeps duplicate events separate`() = runTest {
        val start = LocalDate.of(2026, 12, 30).atTime(10, 0).atZone(berlinZone).toInstant().toEpochMilli()
        val end = LocalDate.of(2026, 12, 30).atTime(11, 0).atZone(berlinZone).toInstant().toEpochMilli()
        val personal = CalendarEvent(
            id = 1L,
            calendarId = 1L,
            calendarName = "Hauptkalender",
            calendarColorArgb = 0xFF1D4ED8.toInt(),
            title = "Kino",
            startMillis = start,
            endMillis = end,
            isAllDay = false,
            location = null
        )
        val family = personal.copy(
            id = 2L,
            calendarId = 2L,
            calendarName = "Familie",
            calendarColorArgb = 0xFF10B981.toInt()
        )

        every { repository.observePreferences() } returns flowOf(
            CalendarFilterPreferences(
                selectedCalendarIds = setOf(1L, 2L),
                daysAhead = 7,
                deduplicateEvents = false
            )
        )
        coEvery { repository.getAvailableCalendars() } returns calendars
        coEvery { repository.getEventsForRange(setOf(1L, 2L), any(), any()) } returns listOf(personal, family)

        useCase(today = today, zoneId = berlinZone).test {
            val groups = awaitItem()
            assertEquals(1, groups.size)
            assertEquals(2, groups.first().events.size)
            awaitComplete()
        }
    }

    @Test
    fun `loadSnapshot uses preloaded preferences without re-querying calendars or preferences`() = runTest {
        val start = LocalDate.of(2026, 12, 30).atTime(14, 0).atZone(berlinZone).toInstant().toEpochMilli()
        val end = LocalDate.of(2026, 12, 30).atTime(15, 0).atZone(berlinZone).toInstant().toEpochMilli()
        val event = CalendarEvent(
            id = 5L,
            calendarId = 2L,
            calendarName = "Familie",
            calendarColorArgb = 0xFF10B981.toInt(),
            title = "Treffen",
            startMillis = start,
            endMillis = end,
            isAllDay = false,
            location = null
        )
        coEvery { repository.getEventsForRange(setOf(2L), any(), any()) } returns listOf(event)

        val groups = useCase.loadSnapshot(
            preferences = CalendarFilterPreferences(
                selectedCalendarIds = setOf(2L),
                daysAhead = 7,
                deduplicateEvents = true
            ),
            availableCalendarIds = setOf(1L, 2L, 3L),
            today = today,
            zoneId = berlinZone
        )

        assertEquals(1, groups.size)
        assertEquals("Treffen", groups.first().events.first().title)
        coVerify(exactly = 0) { repository.getAvailableCalendars() }
    }
}
