package de.calwidget.app.presentation.widget

import de.calwidget.app.domain.model.AgendaDayGroup
import de.calwidget.app.domain.model.CalendarFilterPreferences

sealed interface WidgetAgendaState {
    val backgroundOpacityPercent: Int

    data class PermissionMissing(
        override val backgroundOpacityPercent: Int = CalendarFilterPreferences.DEFAULT_BACKGROUND_OPACITY_PERCENT
    ) : WidgetAgendaState

    data class NoCalendarsSelected(
        override val backgroundOpacityPercent: Int = CalendarFilterPreferences.DEFAULT_BACKGROUND_OPACITY_PERCENT
    ) : WidgetAgendaState

    data class Empty(
        val daysAhead: Int,
        val noCalendarsAvailable: Boolean,
        override val backgroundOpacityPercent: Int = CalendarFilterPreferences.DEFAULT_BACKGROUND_OPACITY_PERCENT
    ) : WidgetAgendaState

    data class Content(
        val daysAhead: Int,
        val groups: List<AgendaDayGroup>,
        override val backgroundOpacityPercent: Int = CalendarFilterPreferences.DEFAULT_BACKGROUND_OPACITY_PERCENT
    ) : WidgetAgendaState
}
