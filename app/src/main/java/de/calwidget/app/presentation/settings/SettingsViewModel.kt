package de.calwidget.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.calwidget.app.domain.model.CalendarFilterPreferences
import de.calwidget.app.domain.repository.CalendarRepository
import de.calwidget.app.domain.usecase.GetAvailableCalendarsUseCase
import de.calwidget.app.domain.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val getAvailableCalendarsUseCase: GetAvailableCalendarsUseCase,
    private val calendarRepository: CalendarRepository,
    private val widgetUpdater: WidgetUpdater
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private var observationJob: Job? = null
    private var pendingOpacityPercent: Int? = null
    private var lastPersistedOpacityPercent: Int? = null

    fun onPermissionChanged(granted: Boolean) {
        val wasGranted = _uiState.value.hasPermission
        _uiState.update {
            it.copy(
                hasPermission = granted,
                isLoading = granted && !wasGranted,
                errorMessage = null
            )
        }

        if (granted) {
            if (observationJob == null || observationJob?.isActive != true) {
                observeData()
            }
            if (!wasGranted) {
                viewModelScope.launch {
                    widgetUpdater.updateAll()
                }
            }
        } else {
            observationJob?.cancel()
            observationJob = null
            _uiState.update { it.copy(isLoading = false, calendars = emptyList()) }
        }
    }

    fun toggleCalendar(calendarId: Long) {
        val currentCalendars = _uiState.value.calendars
        if (currentCalendars.none { it.id == calendarId }) return

        val currentSelected = currentCalendars.filter { it.isSelected }.map { it.id }.toSet()
        val updatedSelected = if (calendarId in currentSelected) {
            currentSelected - calendarId
        } else {
            currentSelected + calendarId
        }

        viewModelScope.launch {
            runCatchingAndReport {
                calendarRepository.setSelectedCalendarIds(updatedSelected)
                widgetUpdater.updateAll()
            }
        }
    }

    fun selectAllCalendars() {
        val allIds = _uiState.value.calendars.map { it.id }.toSet()
        if (allIds.isEmpty()) return

        viewModelScope.launch {
            runCatchingAndReport {
                calendarRepository.setSelectedCalendarIds(allIds)
                widgetUpdater.updateAll()
            }
        }
    }

    fun updateDaysAhead(days: Int) {
        viewModelScope.launch {
            runCatchingAndReport {
                calendarRepository.setDaysAhead(days)
                widgetUpdater.updateAll()
            }
        }
    }

    fun toggleDeduplicateEvents() {
        val updated = !_uiState.value.deduplicateEvents
        viewModelScope.launch {
            runCatchingAndReport {
                calendarRepository.setDeduplicateEvents(updated)
                widgetUpdater.updateAll()
            }
        }
    }

    fun onOpacityPreviewChanged(percent: Int) {
        val clamped = percent.coerceIn(
            CalendarFilterPreferences.MIN_BACKGROUND_OPACITY_PERCENT,
            CalendarFilterPreferences.MAX_BACKGROUND_OPACITY_PERCENT
        )
        pendingOpacityPercent = clamped
        _uiState.update { it.copy(backgroundOpacityPercent = clamped) }
    }

    fun commitOpacity() {
        val targetOpacity = pendingOpacityPercent ?: return
        val previousPersisted = lastPersistedOpacityPercent

        viewModelScope.launch {
            try {
                calendarRepository.setBackgroundOpacityPercent(targetOpacity)
                lastPersistedOpacityPercent = targetOpacity
                widgetUpdater.updateAll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        backgroundOpacityPercent = previousPersisted ?: it.backgroundOpacityPercent,
                        errorMessage = e.message ?: "Änderung konnte nicht gespeichert werden."
                    )
                }
            } finally {
                if (pendingOpacityPercent == targetOpacity) {
                    pendingOpacityPercent = null
                }
            }
        }
    }

    fun refresh() {
        if (!_uiState.value.hasPermission) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            observationJob?.cancel()
            observeData()
            runCatchingAndReport {
                widgetUpdater.updateAll()
            }
        }
    }

    private fun observeData() {
        observationJob = viewModelScope.launch {
            combine(
                getAvailableCalendarsUseCase(),
                calendarRepository.observePreferences()
            ) { calendars, prefs ->
                calendars to prefs
            }
                .catch { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Fehler beim Laden der Kalender."
                        )
                    }
                }
                .collect { (calendars, prefs) ->
                    lastPersistedOpacityPercent = prefs.backgroundOpacityPercent
                    val displayedOpacity = pendingOpacityPercent ?: prefs.backgroundOpacityPercent
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            calendars = calendars,
                            daysAhead = prefs.daysAhead,
                            deduplicateEvents = prefs.deduplicateEvents,
                            backgroundOpacityPercent = displayedOpacity,
                            errorMessage = null
                        )
                    }
                }
        }
    }

    private suspend fun runCatchingAndReport(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.update {
                it.copy(errorMessage = e.message ?: "Änderung konnte nicht gespeichert werden.")
            }
        }
    }
}
