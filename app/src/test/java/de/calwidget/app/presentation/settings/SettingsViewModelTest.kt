package de.calwidget.app.presentation.settings

import app.cash.turbine.test
import de.calwidget.app.domain.model.CalendarAccount
import de.calwidget.app.domain.model.CalendarFilterPreferences
import de.calwidget.app.domain.repository.CalendarRepository
import de.calwidget.app.domain.usecase.GetAvailableCalendarsUseCase
import de.calwidget.app.domain.widget.WidgetUpdater
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val getAvailableCalendarsUseCase: GetAvailableCalendarsUseCase = mockk()
    private val repository: CalendarRepository = mockk()
    private val widgetUpdater: WidgetUpdater = mockk()

    private val sampleCalendars = listOf(
        CalendarAccount(1L, "Hauptkalender", "me@example.com", 0xFF1D4ED8.toInt(), isSelected = true),
        CalendarAccount(2L, "Familie", "family@example.com", 0xFF10B981.toInt(), isSelected = true),
        CalendarAccount(3L, "Ehefrau", "wife@example.com", 0xFFEC4899.toInt(), isSelected = false)
    )

    private lateinit var preferencesFlow: MutableStateFlow<CalendarFilterPreferences>

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        preferencesFlow = MutableStateFlow(
            CalendarFilterPreferences(
                selectedCalendarIds = setOf(1L, 2L),
                daysAhead = 14,
                deduplicateEvents = true,
                backgroundOpacityPercent = 100
            )
        )
        coJustRun { widgetUpdater.updateAll() }
        coJustRun { repository.setSelectedCalendarIds(any()) }
        coJustRun { repository.setDaysAhead(any()) }
        coJustRun { repository.setDeduplicateEvents(any()) }
        coJustRun { repository.setBackgroundOpacityPercent(any()) }
        every { getAvailableCalendarsUseCase() } returns flowOf(sampleCalendars)
        every { repository.observePreferences() } returns preferencesFlow
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `missing permission shows empty state without error`() = runTest {
        val viewModel = SettingsViewModel(getAvailableCalendarsUseCase, repository, widgetUpdater)

        viewModel.onPermissionChanged(false)

        viewModel.uiState.test {
            val state = awaitItem()
            assertFalse(state.hasPermission)
            assertFalse(state.isLoading)
            assertTrue(state.calendars.isEmpty())
        }
    }

    @Test
    fun `granting permission loads calendars and updates widget`() = runTest {
        val viewModel = SettingsViewModel(getAvailableCalendarsUseCase, repository, widgetUpdater)

        viewModel.onPermissionChanged(true)

        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.hasPermission)
            assertFalse(state.isLoading)
            assertEquals(3, state.calendars.size)
            assertEquals(2, state.selectedCount)
            assertEquals(14, state.daysAhead)
            assertTrue(state.deduplicateEvents)
            assertEquals(100, state.backgroundOpacityPercent)
        }
        coVerify(exactly = 1) { widgetUpdater.updateAll() }
    }

    @Test
    fun `toggleCalendar persists updated set and refreshes widget`() = runTest {
        val viewModel = SettingsViewModel(getAvailableCalendarsUseCase, repository, widgetUpdater)
        viewModel.onPermissionChanged(true)

        viewModel.toggleCalendar(2L)

        coVerify(exactly = 1) { repository.setSelectedCalendarIds(setOf(1L)) }
        coVerify(exactly = 2) { widgetUpdater.updateAll() }
    }

    @Test
    fun `updateDaysAhead persists value and refreshes widget`() = runTest {
        val viewModel = SettingsViewModel(getAvailableCalendarsUseCase, repository, widgetUpdater)
        viewModel.onPermissionChanged(true)

        viewModel.updateDaysAhead(7)

        coVerify(exactly = 1) { repository.setDaysAhead(7) }
        coVerify(exactly = 2) { widgetUpdater.updateAll() }
    }

    @Test
    fun `selectAllCalendars persists every available id`() = runTest {
        val viewModel = SettingsViewModel(getAvailableCalendarsUseCase, repository, widgetUpdater)
        viewModel.onPermissionChanged(true)

        viewModel.selectAllCalendars()

        coVerify(exactly = 1) { repository.setSelectedCalendarIds(setOf(1L, 2L, 3L)) }
    }

    @Test
    fun `toggleDeduplicateEvents persists toggled boolean and updates widget`() = runTest {
        val viewModel = SettingsViewModel(getAvailableCalendarsUseCase, repository, widgetUpdater)
        viewModel.onPermissionChanged(true)

        viewModel.toggleDeduplicateEvents()

        coVerify(exactly = 1) { repository.setDeduplicateEvents(false) }
        coVerify(exactly = 2) { widgetUpdater.updateAll() }
    }

    @Test
    fun `onOpacityPreviewChanged updates uiState without persisting or refreshing widget`() = runTest {
        val viewModel = SettingsViewModel(getAvailableCalendarsUseCase, repository, widgetUpdater)
        viewModel.onPermissionChanged(true)

        viewModel.onOpacityPreviewChanged(45)

        assertEquals(45, viewModel.uiState.value.backgroundOpacityPercent)
        coVerify(exactly = 0) { repository.setBackgroundOpacityPercent(any()) }
        coVerify(exactly = 1) { widgetUpdater.updateAll() }
    }

    @Test
    fun `commitOpacity persists previewed value and refreshes widget once`() = runTest {
        val viewModel = SettingsViewModel(getAvailableCalendarsUseCase, repository, widgetUpdater)
        viewModel.onPermissionChanged(true)

        viewModel.onOpacityPreviewChanged(60)
        viewModel.commitOpacity()

        coVerify(exactly = 1) { repository.setBackgroundOpacityPercent(60) }
        coVerify(exactly = 2) { widgetUpdater.updateAll() }
    }

    @Test
    fun `commitOpacity without preview change is a no-op`() = runTest {
        val viewModel = SettingsViewModel(getAvailableCalendarsUseCase, repository, widgetUpdater)
        viewModel.onPermissionChanged(true)

        viewModel.commitOpacity()

        coVerify(exactly = 0) { repository.setBackgroundOpacityPercent(any()) }
        coVerify(exactly = 1) { widgetUpdater.updateAll() }
    }

    @Test
    fun `opacity preview is preserved when preference flow emits stale value during drag`() = runTest {
        val viewModel = SettingsViewModel(getAvailableCalendarsUseCase, repository, widgetUpdater)
        viewModel.onPermissionChanged(true)

        viewModel.onOpacityPreviewChanged(35)
        preferencesFlow.value = preferencesFlow.value.copy(daysAhead = 30, backgroundOpacityPercent = 100)

        assertEquals(35, viewModel.uiState.value.backgroundOpacityPercent)
        assertEquals(30, viewModel.uiState.value.daysAhead)
    }

    @Test
    fun `commitOpacity restores persisted value and sets error when save fails`() = runTest {
        coEvery { repository.setBackgroundOpacityPercent(any()) } throws IOException("Disk full")
        val viewModel = SettingsViewModel(getAvailableCalendarsUseCase, repository, widgetUpdater)
        viewModel.onPermissionChanged(true)

        viewModel.onOpacityPreviewChanged(40)
        viewModel.commitOpacity()

        assertEquals(100, viewModel.uiState.value.backgroundOpacityPercent)
        assertEquals("Disk full", viewModel.uiState.value.errorMessage)
    }
}
