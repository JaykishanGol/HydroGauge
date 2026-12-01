package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

class AcControlWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = AcControlWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        AcWidgetRefreshWorker.schedulePeriodicSync(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // Idempotent KEEP policy ensures periodic sync is always armed even after app updates
        AcWidgetRefreshWorker.schedulePeriodicSync(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        AcWidgetRefreshWorker.cancelPeriodicSync(context)
        AcLiveSyncService.stop(context)
    }
}
