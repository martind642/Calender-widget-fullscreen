package de.calwidget.app.data.repository

import de.calwidget.app.data.datasource.AndroidCalendarDataSource
import de.calwidget.app.data.datasource.CalendarPreferencesDataSource
import de.calwidget.app.domain.model.CalendarAccount
import de.calwidget.app.domain.model.CalendarEvent
import de.calwidget.app.domain.model.CalendarFilterPreferences
import de.calwidget.app.domain.repository.CalendarRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CalendarRepositoryImpl @Inject constructor(
    private val calendarDataSource: AndroidCalendarDataSource,
    private val preferencesDataSource: CalendarPreferencesDataSource
) : CalendarRepository {

    override fun observePreferences(): Flow<CalendarFilterPreferences> =
        preferencesDataSource.preferencesFlow

    override suspend fun getAvailableCalendars(): List<CalendarAccount> =
        calendarDataSource.getCalendars()

    override suspend fun getEventsForRange(
        calendarIds: Set<Long>,
        startMillis: Long,
        endMillis: Long
    ): List<CalendarEvent> = calendarDataSource.getEventsForRange(
        calendarIds = calendarIds,
        startMillis = startMillis,
        endMillis = endMillis
    )

    override suspend fun setSelectedCalendarIds(ids: Set<Long>) {
        preferencesDataSource.setSelectedCalendarIds(ids)
    }

    override suspend fun setDaysAhead(days: Int) {
        preferencesDataSource.setDaysAhead(days)
    }

    override suspend fun setDeduplicateEvents(enabled: Boolean) {
        preferencesDataSource.setDeduplicateEvents(enabled)
    }

    override suspend fun setBackgroundOpacityPercent(percent: Int) {
        preferencesDataSource.setBackgroundOpacityPercent(percent)
    }
}
