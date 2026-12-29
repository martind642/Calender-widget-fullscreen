package de.calwidget.app.domain.model

data class CalendarAccount(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val colorArgb: Int,
    val isSelected: Boolean = true
)
