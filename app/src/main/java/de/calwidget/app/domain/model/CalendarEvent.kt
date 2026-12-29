package de.calwidget.app.domain.model

data class EventSource(
    val calendarId: Long,
    val calendarName: String,
    val colorArgb: Int
)

data class CalendarEvent(
    val id: Long,
    val calendarId: Long,
    val calendarName: String,
    val calendarColorArgb: Int,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val isAllDay: Boolean,
    val location: String?,
    val mergedSources: List<EventSource> = listOf(
        EventSource(
            calendarId = calendarId,
            calendarName = calendarName,
            colorArgb = calendarColorArgb
        )
    )
)
