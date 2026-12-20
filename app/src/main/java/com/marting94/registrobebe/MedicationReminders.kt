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
import androidx.core.net.toUri

internal const val MEDICATION_ALARM = "com.marting94.registrobebe.MEDICATION"
internal const val POSTPONE_DOSE = "com.marting94.registrobebe.POSTPONE_DOSE"
private const val CHANNEL = "medicacion"
private const val NOTICE = 4
private const val LATER = "later_"
private val Context.dosePrefs get() = getSharedPreferences(CHANNEL, Context.MODE_PRIVATE)

internal fun Context.canRemindMedication() = canNotify() &&
    getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

private fun Context.medicationAlarm() = PendingIntent.getBroadcast(this, NOTICE,
    Intent(this, ReminderReceiver::class.java).setAction(MEDICATION_ALARM), IMMUTABLE)

internal fun Context.clearMedicationAlerts() {
    getSystemService(AlarmManager::class.java).cancel(medicationAlarm())
    val manager = getSystemService(NotificationManager::class.java)
    manager.activeNotifications.filter { it.id == NOTICE }.forEach { manager.cancel(it.tag, NOTICE) }
    dosePrefs.edit { clear(); putLong("restored", System.currentTimeMillis()) }
}

internal fun Context.postponeIntent(token: String): Intent =
    Intent(this, ReminderReceiver::class.java).setAction(POSTPONE_DOSE)
        .setData("registrobebe://medicacion/$token".toUri())

internal fun Context.postponedUntil(token: String) = dosePrefs.getLong(LATER + token, 0L)

internal fun Context.canPostponeDose(slot: DoseSlot): Boolean =
    slot.treatment.alerts && slot.at >= maxOf(slot.treatment.alertsFrom, dosePrefs.getLong("restored", 0L)) &&
        canRemindMedication()

internal fun Context.scheduleMedication(data: Journal, trigger: Intent?) {
    val alarms = getSystemService(AlarmManager::class.java)
    val manager = getSystemService(NotificationManager::class.java)
    val prefs = dosePrefs
    val now = System.currentTimeMillis()
    val restored = prefs.getLong("restored", 0L)
    val windows = if (data.treatments.any { it.alerts } && canRemindMedication())
        data.medicationWindows(now) else emptyList()
    val later = windows.mapNotNull { it.pending?.token }.associateWith { postponedUntil(it) }
    val postpone = trigger?.takeIf { it.action == POSTPONE_DOSE }?.data?.lastPathSegment
    val queue = windows.medicationQueue(now, prefs.getStringSet("shown", null).orEmpty(), later, postpone, restored)
    manager.activeNotifications.filter { it.id == NOTICE && it.tag !in queue.delivered }
        .forEach { manager.cancel(it.tag, NOTICE) }
    val alarm = medicationAlarm()
    if (queue.nextAlarm == null) alarms.cancel(alarm)
    else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, queue.nextAlarm, alarm)
    if (queue.show.isNotEmpty()) {
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Medicamentos y suplementos",
            NotificationManager.IMPORTANCE_DEFAULT))
        for (slot in queue.show) showDose(slot)
    }
    prefs.edit {
        clear()
        putLong("restored", restored)
        putStringSet("shown", queue.delivered)
        queue.later.forEach { (token, at) -> putLong(LATER + token, at) }
    }
}

private fun Context.showDose(slot: DoseSlot) {
    val manager = getSystemService(NotificationManager::class.java)
    val token = slot.token
    val confirm = openApp(Shortcut.MEDICINE, doseToken = token)
    val omit = openApp(Shortcut.OMIT_DOSE, doseToken = token)
    val postpone = PendingIntent.getBroadcast(this, NOTICE, postponeIntent(token), IMMUTABLE)
    val notice = Notification.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_notice)
        .setCategory(Notification.CATEGORY_REMINDER)
        .setVisibility(Notification.VISIBILITY_PRIVATE)
        .setContentTitle(slot.treatment.name)
        .setContentText("Horario registrado · ${slot.at.time()} · Revisá antes de confirmar")
        .setWhen(slot.at)
        .setContentIntent(confirm)
        .addAction(Notification.Action.Builder(null, "Administrado", confirm).build())
        .addAction(Notification.Action.Builder(null, "Posponer 10 min", postpone).build())
        .addAction(Notification.Action.Builder(null, "Omitir", omit).build())
        .build()
    if (Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
        manager.notify(token, NOTICE, notice)
    }
}
