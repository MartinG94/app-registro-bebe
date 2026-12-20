package com.marting94.registrobebe

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import java.util.Locale

class CareWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        refreshAsync(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager,
                                           id: Int, options: Bundle) = refreshAsync(context)
}

internal fun Context.updateCareWidgets(journal: Journal, plan: Plan) {
    val manager = getSystemService(AppWidgetManager::class.java)
    val ids = manager.getAppWidgetIds(ComponentName(this, CareWidget::class.java))
    if (ids.isEmpty()) return
    val now = System.currentTimeMillis()
    val today = now.date()
    val next = plan.next
    val features = journal.features
    val timer = journal.timer
    val running = timer?.runningSince != null
    val title = if (timer == null && !features.plan) {
        "Registro Bebé"
    } else if (timer == null) {
        val label = when {
            journal.lastFeed == null -> "Toma de referencia"
            next.to < now -> "Toma pendiente"
            else -> "Próxima toma"
        }
        if (next.from.date() == today) label else "$label · ${next.from.dayLabel(today)}"
    } else {
        if (running) "Pecho · ${timer.side}" else "En pausa · ${timer.side}"
    }
    val (feed, diaper) = journal.widgetTimes(today)
    val views = RemoteViews(packageName, R.layout.care_widget).apply {
        setTextViewText(R.id.widget_heading, title)
        setTextViewText(R.id.widget_last, feed)
        setTextViewText(R.id.widget_change, diaper)
        fun show(id: Int, visible: Boolean) = setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)
        show(R.id.widget_last, features.feeds)
        show(R.id.widget_change, Feature.DIAPER in features)
        show(R.id.widget_breast, Feature.BREAST in features)
        show(R.id.widget_bottle, Feature.BOTTLE in features)
        show(R.id.widget_diaper, Feature.DIAPER in features)
        show(R.id.widget_sleep, Feature.SLEEP in features || journal.sleep != null)
        show(R.id.widget_stats, features.feeds || Feature.DIAPER in features)
        show(R.id.widget_actions, features.feeds || Feature.DIAPER in features)
        setViewVisibility(R.id.widget_window, if (running) View.GONE else View.VISIBLE)
        setViewVisibility(R.id.widget_clock, if (running) View.VISIBLE else View.GONE)
        val duration = timer?.activeTime(now)?.coerceAtLeast(0) ?: 0L
        // The launcher ticks a running Chronometer. A paused timer stays fixed on reinflation.
        setChronometer(R.id.widget_clock, SystemClock.elapsedRealtime() - duration, null, running)
        val sleep = journal.sleep?.takeIf { it.savedAt == null }
        setViewVisibility(R.id.widget_sun, if (sleep == null) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_sleep_clock, if (sleep == null) View.GONE else View.VISIBLE)
        setChronometer(R.id.widget_sleep_clock, SystemClock.elapsedRealtime() - (sleep?.duration(now) ?: 0L),
            null, sleep != null)
        setOnClickPendingIntent(R.id.widget_sleep, openApp(Shortcut.SLEEP))
        setTextViewText(R.id.widget_window, when {
            timer != null -> "%02d:%02d".format(Locale.ROOT, duration / MINUTE, duration / 1000 % 60)
            features.plan -> next.window
            else -> "Abrir Hoy"
        })
        setOnClickPendingIntent(android.R.id.background, openApp(Shortcut.HOME))
        setOnClickPendingIntent(R.id.widget_breast, openApp(Shortcut.BREAST))
        setOnClickPendingIntent(R.id.widget_bottle, openApp(Shortcut.BOTTLE))
        setOnClickPendingIntent(R.id.widget_diaper, openApp(Shortcut.DIAPER))
    }
    manager.updateAppWidget(ids, views)
}
