package de.calwidget.app.data.datasource

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import de.calwidget.app.domain.model.CalendarFilterPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.calendarPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "calendar_widget_prefs"
)

@Singleton
class CalendarPreferencesDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val preferencesFlow: Flow<CalendarFilterPreferences> =
        context.calendarPreferencesDataStore.data.map { prefs ->
            val hasConfigured = prefs[KEY_HAS_CONFIGURED] ?: false
            val selectedIds = if (!hasConfigured) {
                null
            } else {
                prefs[KEY_SELECTED_CALENDAR_IDS]
                    ?.mapNotNull { it.toLongOrNull() }
                    ?.toSet()
                    ?: emptySet()
            }
            val daysAhead = (prefs[KEY_DAYS_AHEAD] ?: CalendarFilterPreferences.DEFAULT_DAYS_AHEAD)
                .coerceIn(MIN_DAYS_AHEAD, MAX_DAYS_AHEAD)
            val deduplicateEvents = prefs[KEY_DEDUPLICATE_EVENTS]
                ?: CalendarFilterPreferences.DEFAULT_DEDUPLICATE_EVENTS
            val backgroundOpacityPercent = (
                prefs[KEY_BACKGROUND_OPACITY_PERCENT]
                    ?: CalendarFilterPreferences.DEFAULT_BACKGROUND_OPACITY_PERCENT
                ).coerceIn(
                CalendarFilterPreferences.MIN_BACKGROUND_OPACITY_PERCENT,
                CalendarFilterPreferences.MAX_BACKGROUND_OPACITY_PERCENT
            )

            CalendarFilterPreferences(
                selectedCalendarIds = selectedIds,
                daysAhead = daysAhead,
                deduplicateEvents = deduplicateEvents,
                backgroundOpacityPercent = backgroundOpacityPercent
            )
        }

    suspend fun setSelectedCalendarIds(ids: Set<Long>) {
        context.calendarPreferencesDataStore.edit { prefs ->
            prefs[KEY_HAS_CONFIGURED] = true
            prefs[KEY_SELECTED_CALENDAR_IDS] = ids.map { it.toString() }.toSet()
        }
    }

    suspend fun setDaysAhead(days: Int) {
        val safeDays = days.coerceIn(MIN_DAYS_AHEAD, MAX_DAYS_AHEAD)
        context.calendarPreferencesDataStore.edit { prefs ->
            prefs[KEY_DAYS_AHEAD] = safeDays
        }
    }

    suspend fun setDeduplicateEvents(enabled: Boolean) {
        context.calendarPreferencesDataStore.edit { prefs ->
            prefs[KEY_DEDUPLICATE_EVENTS] = enabled
        }
    }

    suspend fun setBackgroundOpacityPercent(percent: Int) {
        val safeOpacity = percent.coerceIn(
            CalendarFilterPreferences.MIN_BACKGROUND_OPACITY_PERCENT,
            CalendarFilterPreferences.MAX_BACKGROUND_OPACITY_PERCENT
        )
        context.calendarPreferencesDataStore.edit { prefs ->
            prefs[KEY_BACKGROUND_OPACITY_PERCENT] = safeOpacity
        }
    }

    companion object {
        private val KEY_HAS_CONFIGURED = booleanPreferencesKey("has_configured_calendars")
        private val KEY_SELECTED_CALENDAR_IDS = stringSetPreferencesKey("selected_calendar_ids")
        private val KEY_DAYS_AHEAD = intPreferencesKey("days_ahead")
        private val KEY_DEDUPLICATE_EVENTS = booleanPreferencesKey("deduplicate_events")
        private val KEY_BACKGROUND_OPACITY_PERCENT = intPreferencesKey("background_opacity_percent")
        private const val MIN_DAYS_AHEAD = 1
        private const val MAX_DAYS_AHEAD = 90
    }
}
