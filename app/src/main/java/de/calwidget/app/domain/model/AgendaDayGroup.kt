package de.calwidget.app.domain.model

import java.time.LocalDate

data class AgendaDayGroup(
    val date: LocalDate,
    val events: List<CalendarEvent>
)
