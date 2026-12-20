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

internal const val VACCINE_ALARM = "com.marting94.registrobebe.VACCINE"
private const val CHANNEL = "vacunacion"
private const val NOTICE = 5
private val Context.vaccinePrefs get() = getSharedPreferences(CHANNEL, Context.MODE_PRIVATE)

internal fun Context.canRemindVaccine() = canNotify() &&
    getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

private fun Context.vaccineAlarm() = PendingIntent.getBroadcast(this, NOTICE,
    Intent(this, ReminderReceiver::class.java).setAction(VACCINE_ALARM), IMMUTABLE)

internal fun Context.clearVaccineAlerts() {
    getSystemService(AlarmManager::class.java).cancel(vaccineAlarm())
    val manager = getSystemService(NotificationManager::class.java)
    manager.activeNotifications.filter { it.id == NOTICE }.forEach { manager.cancel(it.tag, NOTICE) }
    vaccinePrefs.edit { clear() }
}

internal fun Context.scheduleVaccines(data: Journal) {
    val prefs = vaccinePrefs
    if (data.vaccinePlans.none { it.alert != null } && !prefs.contains("armed")) return
    val manager = getSystemService(NotificationManager::class.java)
    val alarms = getSystemService(AlarmManager::class.java)
    val plans = if (canRemindVaccine()) data.vaccinePlans else emptyList()
    val queue = plans.vaccineQueue(System.currentTimeMillis(), prefs.getStringSet("armed", null).orEmpty(),
        prefs.getStringSet("delivered", null).orEmpty())
    manager.activeNotifications.filter { it.id == NOTICE && it.tag !in queue.delivered }
        .forEach { manager.cancel(it.tag, NOTICE) }
    val alarm = vaccineAlarm()
    if (queue.next == null) alarms.cancel(alarm)
    else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, queue.next, alarm)
    if (plans.isNotEmpty()) {
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Vacunación", NotificationManager.IMPORTANCE_DEFAULT))
        for (plan in queue.due) showVaccine(plan)
    }
    prefs.edit {
        clear()
        if (plans.isNotEmpty()) {
            putStringSet("armed", queue.armed)
            putStringSet("delivered", queue.delivered)
        }
    }
}

private fun Context.showVaccine(plan: VaccinePlan) {
    val edit = openApp(Shortcut.EDIT_VACCINE, vaccineId = plan.id)
    val record = openApp(Shortcut.VACCINE, vaccineId = plan.id)
    val notice = Notification.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_notice)
        .setCategory(Notification.CATEGORY_REMINDER)
        .setVisibility(Notification.VISIBILITY_PRIVATE)
        .setContentTitle("Vacunación · ${plan.date.format(reportDate)}")
        .setContentText(plan.title)
        .setContentIntent(edit)
        .setOnlyAlertOnce(true)
        .addAction(Notification.Action.Builder(null, "Ver fecha", edit).build())
        .addAction(Notification.Action.Builder(null, "Registrar aplicación", record).build())
        .build()
    if (Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
        getSystemService(NotificationManager::class.java).notify(plan.id, NOTICE, notice)
    }
}
