package com.voltix.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.voltix.app.MainActivity
import com.voltix.app.R
import com.voltix.app.VoltixApp
import com.voltix.app.data.BatteryReader
import com.voltix.app.service.LiveState
import com.voltix.app.util.fmt
import com.voltix.app.util.formatMinutes

class BatteryWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as VoltixApp
        var state = app.container.monitor.state.value
        if (state.snapshot == null) {
            // Monitoring hasn't started yet: show at least the level with a quick read.
            state = LiveState(snapshot = BatteryReader(context).read())
        }
        render(context, manager, ids, state)
    }

    companion object {
        fun updateAll(context: Context, state: LiveState) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, BatteryWidget::class.java))
            if (ids.isNotEmpty()) render(context, manager, ids, state)
        }

        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray, state: LiveState) {
            val snap = state.snapshot
            val views = RemoteViews(context.packageName, R.layout.widget_battery)
            if (snap == null) {
                views.setTextViewText(R.id.widget_level, "--")
                views.setTextViewText(R.id.widget_status, "Voltix")
                views.setTextViewText(R.id.widget_detail, "")
            } else {
                views.setTextViewText(R.id.widget_level, "%${snap.levelPercent}")
                views.setTextViewText(
                    R.id.widget_status,
                    when {
                        snap.isPlugged && snap.levelPercent >= 100 -> "Dolu"
                        snap.isPlugged -> "⚡ Şarj oluyor"
                        else -> "Deşarj"
                    }
                )
                val detail = buildString {
                    state.smoothedCurrentMa?.let { append("${fmt(it, 0)} mA • ") }
                    append("${fmt(snap.temperatureC, 1)} °C")
                    state.minutesRemaining?.let { append("\n").append(formatMinutes(it)) }
                }
                views.setTextViewText(R.id.widget_detail, detail)
            }
            val open = PendingIntent.getActivity(
                context, 1, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            manager.updateAppWidget(ids, views)
        }
    }
}
