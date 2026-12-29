package de.calwidget.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import de.calwidget.app.presentation.widget.WidgetRefreshScheduler

@HiltAndroidApp
class CalendarWidgetApp : Application() {
    override fun onCreate() {
        super.onCreate()
        WidgetRefreshScheduler.schedulePeriodic(this)
    }
}
