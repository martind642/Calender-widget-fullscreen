package de.calwidget.app.domain.usecase

import de.calwidget.app.domain.model.AgendaDayGroup
import de.calwidget.app.domain.model.CalendarEvent
import de.calwidget.app.domain.model.CalendarFilterPreferences
import de.calwidget.app.domain.repository.CalendarRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import javax.inject.Inject

class GetUpcomingEventsUseCase @Inject constructor(
    private val calendarRepository: CalendarRepository,
    private val deduplicateEventsUseCase: DeduplicateEventsUseCase
) {
    operator fun invoke(
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Flow<List<AgendaDayGroup>> {
        return calendarRepository.observePreferences().map { prefs ->
            val availableIds = calendarRepository.getAvailableCalendars().map { it.id }.toSet()
            loadSnapshot(
                preferences = prefs,
                availableCalendarIds = availableIds,
                today = today,
                zoneId = zoneId
            )
        }
    }

    suspend fun loadSnapshot(
        preferences: CalendarFilterPreferences,
        availableCalendarIds: Set<Long>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<AgendaDayGroup> {
        val activeIds = when (val configured = preferences.selectedCalendarIds) {
            null -> availableCalendarIds
            else -> configured.intersect(availableCalendarIds)
        }

        if (activeIds.isEmpty()) {
            return emptyList()
        }

        val windowDays = preferences.daysAhead.coerceAtLeast(1)
        val windowEndExclusive = today.plusDays(windowDays.toLong())

        // Puffer um ±1 Tag in UTC, damit ganztägige Termine (in UTC gespeichert) in keiner Zeitzone verloren gehen.
        val queryStartMillis = today.minusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val queryEndMillis = windowEndExclusive.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val rawEvents = calendarRepository.getEventsForRange(
            calendarIds = activeIds,
            startMillis = queryStartMillis,
            endMillis = queryEndMillis
        )

        val processedEvents = if (preferences.deduplicateEvents) {
            deduplicateEventsUseCase(rawEvents)
        } else {
            rawEvents
        }

        return groupEventsByDay(
            events = processedEvents,
            today = today,
            windowEndExclusive = windowEndExclusive,
            zoneId = zoneId
        )
    }

    private fun groupEventsByDay(
        events: List<CalendarEvent>,
        today: LocalDate,
        windowEndExclusive: LocalDate,
        zoneId: ZoneId
    ): List<AgendaDayGroup> {
        val windowEndInclusive = windowEndExclusive.minusDays(1)
        val grouped = sortedMapOf<LocalDate, MutableList<CalendarEvent>>()

        for (event in events) {
            val (eventStartDate, eventEndDateInclusive) = resolveEventDateSpan(event, zoneId)
            val clampedStart = if (eventStartDate.isBefore(today)) today else eventStartDate
            val clampedEnd = if (eventEndDateInclusive.isAfter(windowEndInclusive)) windowEndInclusive else eventEndDateInclusive

            if (!clampedStart.isAfter(clampedEnd)) {
                var day = clampedStart
                while (!day.isAfter(clampedEnd)) {
                    grouped.getOrPut(day) { mutableListOf() }.add(event)
                    day = day.plusDays(1)
                }
            }
        }

        val comparator = compareByDescending<CalendarEvent> { it.isAllDay }
            .thenBy { it.startMillis }
            .thenBy { it.title.lowercase(Locale.ROOT) }

        return grouped.entries.map { (date, dayEvents) ->
            AgendaDayGroup(
                date = date,
                events = dayEvents.sortedWith(comparator)
            )
        }
    }

    private fun resolveEventDateSpan(
        event: CalendarEvent,
        zoneId: ZoneId
    ): Pair<LocalDate, LocalDate> {
        val safeEndMillis = maxOf(event.startMillis, event.endMillis)

        if (event.isAllDay) {
            val startDate = Instant.ofEpochMilli(event.startMillis).atZone(ZoneOffset.UTC).toLocalDate()
            val endDateExclusive = Instant.ofEpochMilli(safeEndMillis).atZone(ZoneOffset.UTC).toLocalDate()
            val inclusiveEnd = if (endDateExclusive.isAfter(startDate)) {
                endDateExclusive.minusDays(1)
            } else {
                startDate
            }
            return startDate to inclusiveEnd
        }

        val startZoned = Instant.ofEpochMilli(event.startMillis).atZone(zoneId)
        val endZoned = Instant.ofEpochMilli(safeEndMillis).atZone(zoneId)
        val startDate = startZoned.toLocalDate()
        val endDate = endZoned.toLocalDate()

        val inclusiveEnd = when {
            safeEndMillis > event.startMillis &&
                endDate.isAfter(startDate) &&
                endZoned.toLocalTime() == LocalTime.MIDNIGHT -> endDate.minusDays(1)
            else -> endDate
        }

        return startDate to maxOf(startDate, inclusiveEnd)
    }
}
