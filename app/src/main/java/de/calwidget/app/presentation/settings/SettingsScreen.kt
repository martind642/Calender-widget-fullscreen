package de.calwidget.app.presentation.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.calwidget.app.R
import de.calwidget.app.domain.model.CalendarAccount
import de.calwidget.app.domain.model.CalendarFilterPreferences
import kotlin.math.roundToInt

private val DAY_OPTIONS = listOf(7, 14, 30)
private const val LOW_OPACITY_WARNING_THRESHOLD = 25

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onRequestPermission: () -> Unit,
    onToggleCalendar: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onDaysAheadChange: (Int) -> Unit,
    onToggleDeduplicate: () -> Unit,
    onOpacityPreviewChanged: (Int) -> Unit,
    onOpacityCommit: () -> Unit,
    onRefresh: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Kalender-Widget",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                actions = {
                    if (uiState.hasPermission) {
                        IconButton(onClick = onRefresh) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_refresh),
                                contentDescription = "Aktualisieren",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when {
            !uiState.hasPermission -> {
                PermissionContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    onRequestPermission = onRequestPermission
                )
            }

            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            else -> {
                CalendarSelectionContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    uiState = uiState,
                    onToggleCalendar = onToggleCalendar,
                    onSelectAll = onSelectAll,
                    onDaysAheadChange = onDaysAheadChange,
                    onToggleDeduplicate = onToggleDeduplicate,
                    onOpacityPreviewChanged = onOpacityPreviewChanged,
                    onOpacityCommit = onOpacityCommit
                )
            }
        }
    }
}

@Composable
private fun PermissionContent(
    modifier: Modifier,
    onRequestPermission: () -> Unit
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Kalender-Zugriff benötigt",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Damit das Widget deinen Hauptkalender sowie geteilte Google-Kalender (z. B. Familie und Ehefrau) anzeigen kann, wird Leseberechtigung benötigt. Es werden keine Daten nach außen gesendet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onRequestPermission) {
                    Text(text = "Berechtigung erteilen")
                }
            }
        }
    }
}

@Composable
private fun CalendarSelectionContent(
    modifier: Modifier,
    uiState: SettingsUiState,
    onToggleCalendar: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onDaysAheadChange: (Int) -> Unit,
    onToggleDeduplicate: () -> Unit,
    onOpacityPreviewChanged: (Int) -> Unit,
    onOpacityCommit: () -> Unit
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (uiState.errorMessage != null) {
            item(key = "error_banner") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFFEE2E2)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = uiState.errorMessage,
                        color = Color(0xFF991B1B),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        item(key = "days_ahead") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Zeitraum im Widget",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DAY_OPTIONS.forEach { days ->
                            FilterChip(
                                selected = uiState.daysAhead == days,
                                onClick = { onDaysAheadChange(days) },
                                label = { Text(text = "$days Tage") }
                            )
                        }
                    }
                }
            }
        }

        item(key = "deduplicate") {
            DeduplicationCard(
                enabled = uiState.deduplicateEvents,
                onToggle = onToggleDeduplicate
            )
        }

        item(key = "opacity") {
            OpacitySettingsCard(
                opacityPercent = uiState.backgroundOpacityPercent,
                daysAhead = uiState.daysAhead,
                onOpacityPreviewChanged = onOpacityPreviewChanged,
                onOpacityCommit = onOpacityCommit
            )
        }

        item(key = "calendar_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Kalender (${uiState.selectedCount}/${uiState.calendars.size} aktiv)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (uiState.calendars.isNotEmpty() && uiState.selectedCount < uiState.calendars.size) {
                    TextButton(onClick = onSelectAll) {
                        Text(text = "Alle wählen")
                    }
                }
            }
        }

        if (uiState.calendars.isEmpty()) {
            item(key = "empty_calendars") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "Keine synchronisierten Kalender auf dem Gerät gefunden. Prüfe in den Android-Kontoeinstellungen, ob Google Kalender synchronisiert wird.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(items = uiState.calendars, key = { it.id }) { calendar ->
                CalendarRowCard(
                    calendar = calendar,
                    onToggle = { onToggleCalendar(calendar.id) }
                )
            }
        }

        item(key = "hint") {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tipp: Halte auf dem Homescreen eine freie Stelle gedrückt und füge unter „Widgets“ die „Familien-Agenda“ hinzu. Änderungen werden sofort übernommen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun DeduplicationCard(
    enabled: Boolean,
    onToggle: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Duplikate zusammenführen",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Identische Termine aus verschiedenen Kalendern (z. B. Hauptkalender & Familie) werden als ein Eintrag mit beiden Farben angezeigt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = enabled,
                onCheckedChange = { onToggle() }
            )
        }
    }
}

@Composable
private fun OpacitySettingsCard(
    opacityPercent: Int,
    daysAhead: Int,
    onOpacityPreviewChanged: (Int) -> Unit,
    onOpacityCommit: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hintergrund-Deckkraft",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$opacityPercent %",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Slider(
                value = opacityPercent.toFloat(),
                onValueChange = { onOpacityPreviewChanged(it.roundToInt()) },
                valueRange = CalendarFilterPreferences.MIN_BACKGROUND_OPACITY_PERCENT.toFloat()..
                    CalendarFilterPreferences.MAX_BACKGROUND_OPACITY_PERCENT.toFloat(),
                onValueChangeFinished = onOpacityCommit,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OpacityPreviewCard(
                opacityPercent = opacityPercent,
                daysAhead = daysAhead
            )
            if (opacityPercent < LOW_OPACITY_WARNING_THRESHOLD) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Hinweis: Bei niedriger Deckkraft kann dunkle Schrift auf hellen oder unruhigen Hintergrundbildern schwerer lesbar sein.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF92400E)
                )
            }
        }
    }
}

@Composable
private fun OpacityPreviewCard(
    opacityPercent: Int,
    daysAhead: Int
) {
    val alpha = (opacityPercent / 100f).coerceIn(0f, 1f)
    val headerAlpha = (alpha * 0.92f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF93C5FD),
                        Color(0xFFA7F3D0),
                        Color(0xFFFDE68A)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            )
            drawCircle(
                color = Color(0x553B82F6),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.18f, size.height * 0.25f)
            )
            drawCircle(
                color = Color(0x440F766E),
                radius = size.minDimension * 0.45f,
                center = Offset(size.width * 0.85f, size.height * 0.82f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = alpha))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFEFF6FF).copy(alpha = headerAlpha))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Termine",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Nächste $daysAhead Tage",
                        fontSize = 10.sp,
                        color = Color(0xFF475569)
                    )
                }
                Text(
                    text = "Vorschau",
                    fontSize = 10.sp,
                    color = Color(0xFF1D4ED8),
                    fontWeight = FontWeight.SemiBold
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFFE2E8F0).copy(alpha = alpha))
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Heute",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1D4ED8)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(13.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFF1D4ED8))
                        )
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(13.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFF10B981))
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Familienausflug",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF0F172A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "10:00–13:00 · Familie, Hauptkalender",
                            fontSize = 10.sp,
                            color = Color(0xFF475569),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarRowCard(
    calendar: CalendarAccount,
    onToggle: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(calendar.colorArgb))
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = calendar.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (calendar.accountName.isNotBlank()) {
                    Text(
                        text = calendar.accountName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = calendar.isSelected,
                onCheckedChange = { onToggle() }
            )
        }
    }
}
