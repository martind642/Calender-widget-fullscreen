package de.calwidget.app.presentation.widget

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import de.calwidget.app.domain.repository.CalendarRepository
import de.calwidget.app.domain.usecase.GetAvailableCalendarsUseCase
import de.calwidget.app.domain.usecase.GetUpcomingEventsUseCase

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AgendaWidgetEntryPoint {
    fun calendarRepository(): CalendarRepository
    fun getAvailableCalendarsUseCase(): GetAvailableCalendarsUseCase
    fun getUpcomingEventsUseCase(): GetUpcomingEventsUseCase
}
