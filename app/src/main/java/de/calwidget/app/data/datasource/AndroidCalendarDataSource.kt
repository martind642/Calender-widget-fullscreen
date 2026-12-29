package de.calwidget.app.data.datasource

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.provider.CalendarContract
import dagger.hilt.android.qualifiers.ApplicationContext
import de.calwidget.app.di.IoDispatcher
import de.calwidget.app.domain.model.CalendarAccount
import de.calwidget.app.domain.model.CalendarEvent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidCalendarDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend fun getCalendars(): List<CalendarAccount> = withContext(ioDispatcher) {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_COLOR
        )
        val selection = "(${CalendarContract.Calendars.DELETED} = 0 OR ${CalendarContract.Calendars.DELETED} IS NULL)"
        val sortOrder = "${CalendarContract.Calendars.ACCOUNT_NAME} ASC, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC"

        try {
            val result = mutableListOf<CalendarAccount>()
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CalendarContract.Calendars._ID)
                val nameIdx = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val accountIdx = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_NAME)
                val colorIdx = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_COLOR)

                while (cursor.moveToNext()) {
                    val id = cursor.getLongOrDefault(idIdx, -1L)
                    if (id < 0L) continue
                    val displayName = cursor.getStringOrEmpty(nameIdx).ifBlank { "Kalender" }
                    val accountName = cursor.getStringOrEmpty(accountIdx)
                    val rawColor = cursor.getIntOrDefault(colorIdx, DEFAULT_CALENDAR_COLOR)

                    result.add(
                        CalendarAccount(
                            id = id,
                            displayName = displayName,
                            accountName = accountName,
                            colorArgb = ensureOpaqueColor(rawColor)
                        )
                    )
                }
            }
            result
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    suspend fun getEventsForRange(
        calendarIds: Set<Long>,
        startMillis: Long,
        endMillis: Long
    ): List<CalendarEvent> = withContext(ioDispatcher) {
        if (calendarIds.isEmpty()) return@withContext emptyList()

        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, startMillis)
        ContentUris.appendId(uriBuilder, endMillis)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION
        )

        val placeholders = calendarIds.joinToString(",") { "?" }
        val selection = "${CalendarContract.Instances.CALENDAR_ID} IN ($placeholders) AND " +
            "(${CalendarContract.Instances.STATUS} IS NULL OR " +
            "${CalendarContract.Instances.STATUS} != ${CalendarContract.Events.STATUS_CANCELED})"
        val selectionArgs = calendarIds.map { it.toString() }.toTypedArray()
        val sortOrder = "${CalendarContract.Instances.BEGIN} ASC"

        try {
            val events = mutableListOf<CalendarEvent>()
            context.contentResolver.query(
                uriBuilder.build(),
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val eventIdIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val calendarIdIdx = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_ID)
                val calNameIdx = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)
                val colorIdx = cursor.getColumnIndex(CalendarContract.Instances.DISPLAY_COLOR)
                val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndex(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                val locationIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)

                while (cursor.moveToNext()) {
                    val eventId = cursor.getLongOrDefault(eventIdIdx, -1L)
                    if (eventId < 0L) continue
                    val begin = cursor.getLongOrDefault(beginIdx, 0L)
                    val end = maxOf(begin, cursor.getLongOrDefault(endIdx, begin))
                    val rawColor = cursor.getIntOrDefault(colorIdx, DEFAULT_CALENDAR_COLOR)

                    events.add(
                        CalendarEvent(
                            id = eventId,
                            calendarId = cursor.getLongOrDefault(calendarIdIdx, -1L),
                            calendarName = cursor.getStringOrEmpty(calNameIdx).ifBlank { "Kalender" },
                            calendarColorArgb = ensureOpaqueColor(rawColor),
                            title = cursor.getStringOrEmpty(titleIdx).ifBlank { "(Ohne Titel)" },
                            startMillis = begin,
                            endMillis = end,
                            isAllDay = cursor.getIntOrDefault(allDayIdx, 0) == 1,
                            location = cursor.getStringOrEmpty(locationIdx).takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
            events
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    private fun ensureOpaqueColor(color: Int): Int {
        return if (color == 0) DEFAULT_CALENDAR_COLOR else (color or OPAQUE_ALPHA_MASK)
    }

    private fun Cursor.getLongOrDefault(index: Int, default: Long): Long {
        return if (index >= 0 && !isNull(index)) getLong(index) else default
    }

    private fun Cursor.getIntOrDefault(index: Int, default: Int): Int {
        return if (index >= 0 && !isNull(index)) getInt(index) else default
    }

    private fun Cursor.getStringOrEmpty(index: Int): String {
        return if (index >= 0 && !isNull(index)) getString(index).orEmpty() else ""
    }

    companion object {
        private const val DEFAULT_CALENDAR_COLOR = 0xFF2563EB.toInt()
        private const val OPAQUE_ALPHA_MASK = 0xFF000000.toInt()
    }
}
