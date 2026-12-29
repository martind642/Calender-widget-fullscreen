package de.calwidget.app.domain.repository

import de.calwidget.app.domain.model.CalendarAccount
import de.calwidget.app.domain.model.CalendarEvent
import de.calwidget.app.domain.model.CalendarFilterPreferences
import kotlinx.coroutines.flow.Flow

interface CalendarRepository {
    fun observePreferences(): Flow<CalendarFilterPreferences>
    suspend fun getAvailableCalendars(): List<CalendarAccount>
    suspend fun getEventsForRange(
        calendarIds: Set<Long>,
        startMillis: Long,
        endMillis: Long
    ): List<CalendarEvent>
    suspend fun setSelectedCalendarIds(ids: Set<Long>)
    suspend fun setDaysAhead(days: Int)
    suspend fun setDeduplicateEvents(enabled: Boolean)
    suspend fun setBackgroundOpacityPercent(percent: Int)
}
