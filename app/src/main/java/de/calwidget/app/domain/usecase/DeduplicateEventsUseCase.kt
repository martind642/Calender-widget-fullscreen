package de.calwidget.app.domain.usecase

import de.calwidget.app.domain.model.CalendarEvent
import de.calwidget.app.domain.model.EventSource
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import javax.inject.Inject

class DeduplicateEventsUseCase @Inject constructor() {

    operator fun invoke(events: List<CalendarEvent>): List<CalendarEvent> {
        if (events.size <= 1) {
            return events.map { it.copy(mergedSources = resolveSources(it)) }
        }

        val groupedByKey = linkedMapOf<DeduplicationKey, MutableList<CalendarEvent>>()
        for (event in events) {
            groupedByKey.getOrPut(event.toDeduplicationKey()) { mutableListOf() }.add(event)
        }

        val result = mutableListOf<CalendarEvent>()
        for (bucket in groupedByKey.values) {
            if (bucket.size == 1) {
                val single = bucket.first()
                result.add(single.copy(mergedSources = resolveSources(single)))
                continue
            }

            val perCalendarBuckets = bucket
                .groupBy { it.calendarId }
                .entries
                .sortedWith(
                    compareBy<Map.Entry<Long, List<CalendarEvent>>> { entry ->
                        entry.value.first().calendarName.lowercase(Locale.ROOT)
                    }.thenBy { entry -> entry.key }
                )
                .map { entry ->
                    entry.value.sortedWith(
                        compareBy<CalendarEvent> { it.id }
                            .thenBy { it.location.orEmpty() }
                    )
                }

            val slotCount = perCalendarBuckets.maxOf { it.size }
            for (slotIndex in 0 until slotCount) {
                val slotEvents = perCalendarBuckets.mapNotNull { it.getOrNull(slotIndex) }
                result.add(mergeSlot(slotEvents))
            }
        }

        return result
    }

    private fun mergeSlot(slotEvents: List<CalendarEvent>): CalendarEvent {
        val primary = slotEvents.first()
        if (slotEvents.size == 1) {
            return primary.copy(mergedSources = resolveSources(primary))
        }

        val mergedSources = slotEvents
            .flatMap(::resolveSources)
            .distinctBy { it.calendarId }
            .sortedWith(
                compareBy<EventSource> { it.calendarName.lowercase(Locale.ROOT) }
                    .thenBy { it.calendarId }
            )

        val resolvedLocation = primary.location ?: slotEvents.firstNotNullOfOrNull { it.location }

        return primary.copy(
            location = resolvedLocation,
            mergedSources = mergedSources
        )
    }

    private fun resolveSources(event: CalendarEvent): List<EventSource> {
        return event.mergedSources.ifEmpty {
            listOf(
                EventSource(
                    calendarId = event.calendarId,
                    calendarName = event.calendarName,
                    colorArgb = event.calendarColorArgb
                )
            )
        }
    }

    private fun CalendarEvent.toDeduplicationKey(): DeduplicationKey {
        val normalizedTitle = title
            .trim()
            .replace(MULTIPLE_WHITESPACE_REGEX, " ")
            .lowercase(Locale.ROOT)

        val safeEndMillis = maxOf(startMillis, endMillis)

        return if (isAllDay) {
            val startDate = Instant.ofEpochMilli(startMillis).atZone(ZoneOffset.UTC).toLocalDate()
            val endDateExclusive = Instant.ofEpochMilli(safeEndMillis).atZone(ZoneOffset.UTC).toLocalDate()
            val inclusiveEnd = if (endDateExclusive.isAfter(startDate)) {
                endDateExclusive.minusDays(1)
            } else {
                startDate
            }
            DeduplicationKey(
                normalizedTitle = normalizedTitle,
                isAllDay = true,
                startKey = startDate.toEpochDay(),
                endKey = inclusiveEnd.toEpochDay()
            )
        } else {
            DeduplicationKey(
                normalizedTitle = normalizedTitle,
                isAllDay = false,
                startKey = startMillis,
                endKey = safeEndMillis
            )
        }
    }

    private data class DeduplicationKey(
        val normalizedTitle: String,
        val isAllDay: Boolean,
        val startKey: Long,
        val endKey: Long
    )

    companion object {
        private val MULTIPLE_WHITESPACE_REGEX = Regex("\\s+")
    }
}
