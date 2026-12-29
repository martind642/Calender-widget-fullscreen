package de.calwidget.app.domain.model

data class CalendarFilterPreferences(
    /**
     * `null` bedeutet: noch keine explizite Auswahl gespeichert -> alle verfügbaren Kalender aktiv.
     * Ein leeres Set bedeutet: der Nutzer hat bewusst alle Kalender abgewählt.
     */
    val selectedCalendarIds: Set<Long>?,
    val daysAhead: Int = DEFAULT_DAYS_AHEAD,
    val deduplicateEvents: Boolean = DEFAULT_DEDUPLICATE_EVENTS,
    val backgroundOpacityPercent: Int = DEFAULT_BACKGROUND_OPACITY_PERCENT
) {
    companion object {
        const val DEFAULT_DAYS_AHEAD = 14
        const val DEFAULT_DEDUPLICATE_EVENTS = true
        const val DEFAULT_BACKGROUND_OPACITY_PERCENT = 100
        const val MIN_BACKGROUND_OPACITY_PERCENT = 0
        const val MAX_BACKGROUND_OPACITY_PERCENT = 100
    }
}
