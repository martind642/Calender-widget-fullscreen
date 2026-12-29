package de.calwidget.app.presentation.widget

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dagger.hilt.android.EntryPointAccessors
import de.calwidget.app.R
import de.calwidget.app.domain.model.CalendarEvent
import de.calwidget.app.domain.model.CalendarFilterPreferences
import de.calwidget.app.domain.model.EventSource
import de.calwidget.app.presentation.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

private sealed interface WidgetListRow {
    val stableId: Long

    data class DayHeader(val date: LocalDate) : WidgetListRow {
        // Garantiert nicht-negativ & gerade (kollisionsfrei mit EventItem und außerhalb der Glance-Reserved-IDs)
        override val stableId: Long = ((date.toEpochDay() and 0x3FFF_FFFF_FFFF_FFFFL) shl 1)
    }

    data class EventItem(val date: LocalDate, val event: CalendarEvent) : WidgetListRow {
        // Garantiert positiv & ungerade (kollisionsfrei mit DayHeader und außerhalb der Glance-Reserved-IDs)
        override val stableId: Long = run {
            val rawHash = 31L * (31L * date.toEpochDay() + event.id) + event.startMillis
            ((rawHash and 0x3FFF_FFFF_FFFF_FFFFL) shl 1) or 1L
        }
    }
}

private val SurfaceWhite = Color(0xFFFFFFFF)
private val HeaderBackground = Color(0xFFEFF6FF)
private val DividerSlate = Color(0xFFE2E8F0)
private val PrimaryBlue = Color(0xFF1D4ED8)
private val TextPrimary = Color(0xFF0F172A)
private val TextSecondary = Color(0xFF475569)
private const val MAX_VISIBLE_COLOR_BARS = 3

private fun fixedColor(color: Color) = ColorProvider(day = color, night = color)

class AgendaWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now(zoneId)

        val state = loadWidgetState(context, today, zoneId)

        provideContent {
            AgendaWidgetContent(
                state = state,
                today = today,
                zoneId = zoneId
            )
        }
    }

    private suspend fun loadWidgetState(
        context: Context,
        today: LocalDate,
        zoneId: ZoneId
    ): WidgetAgendaState {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            AgendaWidgetEntryPoint::class.java
        )

        val prefs = try {
            entryPoint.calendarRepository().observePreferences().first()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            CalendarFilterPreferences(selectedCalendarIds = null)
        }

        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            return WidgetAgendaState.PermissionMissing(
                backgroundOpacityPercent = prefs.backgroundOpacityPercent
            )
        }

        return try {
            val calendars = entryPoint.calendarRepository().getAvailableCalendars()
            val selectedIds = prefs.selectedCalendarIds
            val hasSelectedCalendar = calendars.any { selectedIds == null || it.id in selectedIds }

            when {
                calendars.isEmpty() -> WidgetAgendaState.Empty(
                    daysAhead = prefs.daysAhead,
                    noCalendarsAvailable = true,
                    backgroundOpacityPercent = prefs.backgroundOpacityPercent
                )

                !hasSelectedCalendar -> WidgetAgendaState.NoCalendarsSelected(
                    backgroundOpacityPercent = prefs.backgroundOpacityPercent
                )

                else -> {
                    val groups = entryPoint.getUpcomingEventsUseCase().loadSnapshot(
                        preferences = prefs,
                        availableCalendarIds = calendars.map { it.id }.toSet(),
                        today = today,
                        zoneId = zoneId
                    )

                    if (groups.isEmpty()) {
                        WidgetAgendaState.Empty(
                            daysAhead = prefs.daysAhead,
                            noCalendarsAvailable = false,
                            backgroundOpacityPercent = prefs.backgroundOpacityPercent
                        )
                    } else {
                        WidgetAgendaState.Content(
                            daysAhead = prefs.daysAhead,
                            groups = groups,
                            backgroundOpacityPercent = prefs.backgroundOpacityPercent
                        )
                    }
                }
            }
        } catch (_: SecurityException) {
            WidgetAgendaState.PermissionMissing(
                backgroundOpacityPercent = prefs.backgroundOpacityPercent
            )
        }
    }
}

@Composable
private fun AgendaWidgetContent(
    state: WidgetAgendaState,
    today: LocalDate,
    zoneId: ZoneId
) {
    val context = LocalContext.current
    val bgAlpha = (state.backgroundOpacityPercent / 100f).coerceIn(0f, 1f)
    val headerAlpha = (bgAlpha * 0.92f).coerceIn(0f, 1f)
    val dividerAlpha = bgAlpha

    val subtitle = when (state) {
        is WidgetAgendaState.Content -> "Nächste ${state.daysAhead} Tage"
        is WidgetAgendaState.Empty -> "Nächste ${state.daysAhead} Tage"
        is WidgetAgendaState.PermissionMissing,
        is WidgetAgendaState.NoCalendarsSelected -> "Konfiguration erforderlich"
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(fixedColor(SurfaceWhite.copy(alpha = bgAlpha)))
            .cornerRadius(16.dp)
    ) {
        WidgetHeader(
            context = context,
            subtitle = subtitle,
            headerAlpha = headerAlpha
        )
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(1.dp)
                .background(fixedColor(DividerSlate.copy(alpha = dividerAlpha)))
        ) {}

        when (state) {
            is WidgetAgendaState.PermissionMissing -> MessageState(
                message = context.getString(R.string.widget_permission_needed),
                actionLabel = context.getString(R.string.widget_open_app),
                context = context
            )

            is WidgetAgendaState.NoCalendarsSelected -> MessageState(
                message = context.getString(R.string.widget_no_calendars_selected),
                actionLabel = context.getString(R.string.widget_action_settings),
                context = context
            )

            is WidgetAgendaState.Empty -> {
                val text = if (state.noCalendarsAvailable) {
                    context.getString(R.string.widget_no_calendars_available)
                } else {
                    context.getString(R.string.widget_empty_events, state.daysAhead)
                }
                MessageState(
                    message = text,
                    actionLabel = context.getString(R.string.widget_action_settings),
                    context = context
                )
            }

            is WidgetAgendaState.Content -> {
                val rows = buildList {
                    state.groups.forEach { group ->
                        add(WidgetListRow.DayHeader(group.date))
                        group.events.forEach { event ->
                            add(WidgetListRow.EventItem(group.date, event))
                        }
                    }
                }
                val allDayLabel = context.getString(R.string.widget_all_day)

                LazyColumn(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    items(items = rows, itemId = { it.stableId }) { row ->
                        when (row) {
                            is WidgetListRow.DayHeader -> DayHeaderRow(
                                date = row.date,
                                today = today
                            )

                            is WidgetListRow.EventItem -> EventRow(
                                event = row.event,
                                zoneId = zoneId,
                                allDayLabel = allDayLabel
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetHeader(
    context: Context,
    subtitle: String,
    headerAlpha: Float
) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(fixedColor(HeaderBackground.copy(alpha = headerAlpha)))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(actionStartActivity(openAppIntent(context)))
        ) {
            Text(
                text = context.getString(R.string.widget_header_title),
                style = TextStyle(
                    color = fixedColor(TextPrimary),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = TextStyle(
                    color = fixedColor(TextSecondary),
                    fontSize = 11.sp
                ),
                maxLines = 1
            )
        }

        HeaderIconButton(
            resId = R.drawable.ic_add,
            contentDescription = context.getString(R.string.widget_action_add),
            tint = PrimaryBlue,
            modifier = GlanceModifier.clickable(actionStartActivity(newEventIntent()))
        )
        Spacer(modifier = GlanceModifier.width(4.dp))
        HeaderIconButton(
            resId = R.drawable.ic_refresh,
            contentDescription = context.getString(R.string.widget_action_refresh),
            tint = TextSecondary,
            modifier = GlanceModifier.clickable(actionRunCallback<RefreshWidgetAction>())
        )
        Spacer(modifier = GlanceModifier.width(4.dp))
        HeaderIconButton(
            resId = R.drawable.ic_settings,
            contentDescription = context.getString(R.string.widget_action_settings),
            tint = TextSecondary,
            modifier = GlanceModifier.clickable(actionStartActivity(openAppIntent(context)))
        )
    }
}

@Composable
private fun HeaderIconButton(
    resId: Int,
    contentDescription: String,
    tint: Color,
    modifier: GlanceModifier
) {
    Box(
        modifier = modifier
            .size(30.dp)
            .cornerRadius(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(resId),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(fixedColor(tint)),
            modifier = GlanceModifier.size(18.dp)
        )
    }
}

@Composable
private fun DayHeaderRow(date: LocalDate, today: LocalDate) {
    val labelColor = if (date == today) PrimaryBlue else TextSecondary
    Text(
        text = AgendaDateFormatter.formatDayHeader(date, today),
        style = TextStyle(
            color = fixedColor(labelColor),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        ),
        maxLines = 1,
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 3.dp)
    )
}

@Composable
private fun EventRow(
    event: CalendarEvent,
    zoneId: ZoneId,
    allDayLabel: String
) {
    val sources = event.mergedSources.ifEmpty {
        listOf(
            EventSource(
                calendarId = event.calendarId,
                calendarName = event.calendarName,
                colorArgb = event.calendarColorArgb
            )
        )
    }
    val timeText = AgendaDateFormatter.formatEventTime(event, zoneId, allDayLabel)
    val sourceNames = sources.joinToString(", ") { it.calendarName }
    val metaText = "$timeText · $sourceNames"

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clickable(actionStartActivity(openEventIntent(event))),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        EventColorBars(sources = sources)
        Spacer(modifier = GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = event.title,
                style = TextStyle(
                    color = fixedColor(TextPrimary),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
            Text(
                text = metaText,
                style = TextStyle(
                    color = fixedColor(TextSecondary),
                    fontSize = 11.sp
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EventColorBars(sources: List<EventSource>) {
    val visibleSources = sources.take(MAX_VISIBLE_COLOR_BARS)
    val segmentHeight = when (visibleSources.size) {
        1 -> 30.dp
        2 -> 14.dp
        else -> 9.dp
    }

    Column(
        modifier = GlanceModifier.width(4.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        visibleSources.forEachIndexed { index, source ->
            if (index > 0) {
                Spacer(modifier = GlanceModifier.height(2.dp))
            }
            Box(
                modifier = GlanceModifier
                    .width(4.dp)
                    .height(segmentHeight)
                    .background(fixedColor(Color(source.colorArgb)))
                    .cornerRadius(2.dp)
            ) {}
        }
    }
}

@Composable
private fun MessageState(
    message: String,
    actionLabel: String,
    context: Context
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .padding(16.dp)
            .clickable(actionStartActivity(openAppIntent(context))),
        verticalAlignment = Alignment.Vertical.CenterVertically,
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally
    ) {
        Text(
            text = message,
            style = TextStyle(
                color = fixedColor(TextSecondary),
                fontSize = 13.sp
            )
        )
        Spacer(modifier = GlanceModifier.height(8.dp))
        Text(
            text = actionLabel,
            style = TextStyle(
                color = fixedColor(PrimaryBlue),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

private fun openAppIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

private fun newEventIntent(): Intent =
    Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }

private fun openEventIntent(event: CalendarEvent): Intent =
    Intent(Intent.ACTION_VIEW).apply {
        data = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id)
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startMillis)
        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endMillis)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
