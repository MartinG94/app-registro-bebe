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
internal const val AGENDA_ALARM = "com.marting94.registrobebe.AGENDA"

private data class AlertChannel(val id: String, val name: String, val notice: Int, val action: String)
private val vaccineChannel = AlertChannel("vacunacion", "Vacunación", 5, VACCINE_ALARM)
private val agendaChannel = AlertChannel("agenda", AGENDA_HISTORY, 6, AGENDA_ALARM)

private fun Context.enabled(channel: AlertChannel) = canNotify() &&
    getSystemService(NotificationManager::class.java).getNotificationChannel(channel.id)?.importance != NotificationManager.IMPORTANCE_NONE

internal fun Context.canRemindVaccine() = enabled(vaccineChannel)
internal fun Context.canRemindAppointment() = enabled(agendaChannel)

private fun Context.alarmFor(channel: AlertChannel) = PendingIntent.getBroadcast(this, channel.notice,
    Intent(this, ReminderReceiver::class.java).setAction(channel.action), IMMUTABLE)

internal fun Context.clearVaccineAlerts() = clearAlerts(vaccineChannel)
internal fun Context.clearAppointmentAlerts() = clearAlerts(agendaChannel)

private fun Context.clearAlerts(channel: AlertChannel) {
    getSystemService(AlarmManager::class.java).cancel(alarmFor(channel))
    val manager = getSystemService(NotificationManager::class.java)
    manager.activeNotifications.filter { it.id == channel.notice }.forEach { manager.cancel(it.tag, channel.notice) }
    getSharedPreferences(channel.id, Context.MODE_PRIVATE).edit { clear() }
}

internal fun Context.scheduleVaccines(data: Journal) =
    scheduleAlerts(vaccineChannel, data.vaccinePlans.any { it.alert != null }, ::showVaccine) { now, armed, delivered ->
        data.vaccinePlans.vaccineQueue(now, armed, delivered)
    }

internal fun Context.scheduleAppointments(data: Journal) =
    scheduleAlerts(agendaChannel, data.appointments.any { it.alert != null }, ::showAppointment) { now, armed, delivered ->
        data.appointments.appointmentQueue(now, armed, delivered)
    }

private fun <T> Context.scheduleAlerts(channel: AlertChannel, active: Boolean, show: (T) -> Unit,
                                       build: (Long, Set<String>, Set<String>) -> AlertQueue<T>) {
    val prefs = getSharedPreferences(channel.id, Context.MODE_PRIVATE)
    if (!active && !prefs.contains("armed")) return
    if (!active || !enabled(channel)) {
        clearAlerts(channel)
        return
    }
    val manager = getSystemService(NotificationManager::class.java)
    val alarms = getSystemService(AlarmManager::class.java)
    val queue = build(System.currentTimeMillis(), prefs.getStringSet("armed", null).orEmpty(),
        prefs.getStringSet("delivered", null).orEmpty())
    manager.activeNotifications.filter { it.id == channel.notice && it.tag !in queue.delivered }
        .forEach { manager.cancel(it.tag, channel.notice) }
    val alarm = alarmFor(channel)
    if (queue.next == null) alarms.cancel(alarm)
    else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, queue.next, alarm)
    manager.createNotificationChannel(NotificationChannel(channel.id, channel.name, NotificationManager.IMPORTANCE_DEFAULT))
    queue.due.forEach(show)
    prefs.edit {
        putStringSet("armed", queue.armed)
        putStringSet("delivered", queue.delivered)
    }
}

private fun Context.showAppointment(visit: Appointment) {
    val open = openApp(Shortcut.APPOINTMENT, visitToken = visit.token)
    val notice = Notification.Builder(this, agendaChannel.id)
        .setSmallIcon(R.drawable.ic_notice)
        .setCategory(Notification.CATEGORY_REMINDER)
        .setVisibility(Notification.VISIBILITY_PRIVATE)
        .setContentTitle("${visit.type.label} · ${visit.date.format(reportDate)} · ${visit.minute.minuteLabel()}")
        .setContentText(visit.title)
        .setContentIntent(open)
        .setOnlyAlertOnce(true)
        .setAutoCancel(true)
        .addAction(Notification.Action.Builder(null, "Ver turno", open).build())
        .build()
    postAlert(agendaChannel, visit.token, notice)
}

private fun Context.showVaccine(plan: VaccinePlan) {
    val edit = openApp(Shortcut.EDIT_VACCINE, vaccineId = plan.id)
    val record = openApp(Shortcut.VACCINE, vaccineId = plan.id)
    val notice = Notification.Builder(this, vaccineChannel.id)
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
    postAlert(vaccineChannel, plan.id, notice)
}

private fun Context.postAlert(channel: AlertChannel, token: String, notice: Notification) {
    if (Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
        getSystemService(NotificationManager::class.java).notify(token, channel.notice, notice)
    }
}
