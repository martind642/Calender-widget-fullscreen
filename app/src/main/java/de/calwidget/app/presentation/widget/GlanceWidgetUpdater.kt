package de.calwidget.app.presentation.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import de.calwidget.app.domain.widget.WidgetUpdater
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GlanceWidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context
) : WidgetUpdater {
    override suspend fun updateAll() {
        AgendaWidget().updateAll(context)
    }
}
