package com.marting94.registrobebe

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.edit

internal const val BACKUP_ALARM = "com.marting94.registrobebe.BACKUP"
private const val CHANNEL = "copias"
private const val NOTICE = 2
private const val DAY = 1440 * MINUTE
private val Context.backupPrefs get() = getSharedPreferences("copias", Context.MODE_PRIVATE)

internal data class BackupAlarm(val at: Long, val due: Boolean)

internal fun backupAlarm(days: Int, now: Long, previousDays: Int, previousAt: Long): BackupAlarm? {
    if (days != 7 && days != 30) return null
    if (previousDays != days || previousAt <= 0) return BackupAlarm(now + days * DAY, false)
    if (previousAt <= now) return BackupAlarm(now + days * DAY, true)
    return BackupAlarm(previousAt, false)
}

internal val Context.lastBackup get() = backupPrefs.getLong("created", 0L)
internal val Context.lastRestore get() = backupPrefs.getLong("restored", 0L)

internal fun Context.recordBackup(createdAt: Long, restored: Boolean) {
    backupPrefs.edit {
        remove(if (restored) "created" else "restored")
        putLong(if (restored) "restored" else "created", createdAt)
        remove("next")
    }
}

internal fun Context.canRemindBackup() = canNotify() &&
    getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

internal fun Context.scheduleBackupReminder(days: Int) {
    val manager = getSystemService(NotificationManager::class.java)
    val alarms = getSystemService(AlarmManager::class.java)
    val intent = PendingIntent.getBroadcast(this, NOTICE,
        Intent(this, ReminderReceiver::class.java).setAction(BACKUP_ALARM), IMMUTABLE)
    val prefs = backupPrefs
    val previous = prefs.getInt("days", 0)
    val at = prefs.getLong("next", 0)
    val next = backupAlarm(days, System.currentTimeMillis(), previous, at)
    if (next == null || days != previous || at == 0L) manager.cancel(NOTICE)
    if (next == null) {
        alarms.cancel(intent)
        prefs.edit { remove("days"); remove("next") }
        return
    }
    alarms.set(AlarmManager.RTC, next.at, intent)
    prefs.edit { putInt("days", days); putLong("next", next.at) }
    if (!next.due || !canRemindBackup()) return
    manager.createNotificationChannel(NotificationChannel(CHANNEL, "Copias de seguridad", NotificationManager.IMPORTANCE_DEFAULT))
    val notification = Notification.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_notice)
        .setContentTitle("Copia de seguridad")
        .setContentText("Tocá para guardar una copia actualizada del diario.")
        .setVisibility(Notification.VISIBILITY_PRIVATE)
        .setContentIntent(openApp(Shortcut.BACKUP))
        .setAutoCancel(true)
        .build()
    if (Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
        manager.notify(NOTICE, notification)
    }
}
