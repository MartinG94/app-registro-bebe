package com.marting94.registrobebe

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlin.concurrent.thread

private const val CHANNEL = "turnos"
private const val ALARM = "com.marting94.registrobebe.REMINDER"
private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

fun Context.canNotify(): Boolean =
    (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED) &&
        getSystemService(NotificationManager::class.java).areNotificationsEnabled()

fun Context.scheduleReminders(journal: Journal) {
    val manager = getSystemService(AlarmManager::class.java)
    val plan = journal.plan()
    val now = System.currentTimeMillis()
    val upcoming = if (journal.profile.reminders && canNotify()) {
        (plan.feeds + plan.pumps).map { it.from }.distinct().sorted().firstOrNull { it > now }
    } else null
    val intent = Intent(this, ReminderReceiver::class.java).setAction(ALARM)
        .putExtra("time", upcoming ?: 0L)
    val alarm = PendingIntent.getBroadcast(this, 0, intent, FLAGS)
    manager.cancel(alarm)
    if (upcoming != null) {
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, upcoming, alarm)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        thread {
            try {
                val journal = JournalStore(context).use { it.read() }
                if (intent.action == ALARM && journal.profile.reminders && context.canNotify()) {
                    context.showReminder(journal, intent.getLongExtra("time", 0))
                }
                context.scheduleReminders(journal)
            } finally {
                pending.finish()
            }
        }
    }

    private fun Context.showReminder(journal: Journal, time: Long) {
        val plan = journal.plan()
        val feed = plan.feeds.find { it.from == time && it.key != journal.timer?.slot?.key }
        val pump = plan.pumps.find { it.from == time }
        val slot = feed ?: pump ?: return
        val title = when {
            feed != null && pump != null -> "Toma y extracción"
            feed != null -> "Próxima toma"
            else -> "Extracción"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Turnos del día",
            NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), FLAGS)
        val notification = Notification.Builder(this, CHANNEL)
            .setContentTitle(title)
            .setContentText("Horario orientativo · ${slot.window}")
            .setSmallIcon(R.drawable.ic_notice)
            .setContentIntent(open)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .build()
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED ||
            Build.VERSION.SDK_INT < 33) manager.notify(1, notification)
    }
}
