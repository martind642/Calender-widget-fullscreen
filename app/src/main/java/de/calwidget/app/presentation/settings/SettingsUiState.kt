package de.calwidget.app.presentation.settings

import de.calwidget.app.domain.model.CalendarAccount
import de.calwidget.app.domain.model.CalendarFilterPreferences

data class SettingsUiState(
    val hasPermission: Boolean = false,
    val isLoading: Boolean = true,
    val calendars: List<CalendarAccount> = emptyList(),
    val daysAhead: Int = CalendarFilterPreferences.DEFAULT_DAYS_AHEAD,
    val deduplicateEvents: Boolean = CalendarFilterPreferences.DEFAULT_DEDUPLICATE_EVENTS,
    val backgroundOpacityPercent: Int = CalendarFilterPreferences.DEFAULT_BACKGROUND_OPACITY_PERCENT,
    val errorMessage: String? = null
) {
    val selectedCount: Int get() = calendars.count { it.isSelected }
}
