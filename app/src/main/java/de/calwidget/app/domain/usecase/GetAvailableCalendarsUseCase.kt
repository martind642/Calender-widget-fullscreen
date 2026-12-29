package de.calwidget.app.domain.usecase

import de.calwidget.app.domain.model.CalendarAccount
import de.calwidget.app.domain.repository.CalendarRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class GetAvailableCalendarsUseCase @Inject constructor(
    private val calendarRepository: CalendarRepository
) {
    operator fun invoke(): Flow<List<CalendarAccount>> {
        return calendarRepository.observePreferences().map { prefs ->
            val calendars = calendarRepository.getAvailableCalendars()
            val selectedIds = prefs.selectedCalendarIds
            calendars.map { account ->
                account.copy(
                    isSelected = selectedIds == null || account.id in selectedIds
                )
            }
        }
    }
}
