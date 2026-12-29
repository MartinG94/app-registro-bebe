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
import android.os.Bundle
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val CHANNEL = "turnos"
private const val ALARM = "com.marting94.registrobebe.REMINDER"
private const val SNOOZE = "com.marting94.registrobebe.SNOOZE"
private const val NOTICE_ID = 1
private const val SLEEP_ID = 3
private const val SLEEP_CHANNEL = "sleep"
private const val NURSING_ID = 7
internal const val NURSING_CHANNEL = "nursing"
private const val SLOT_ID = "slot_id"

fun Context.canNotify(): Boolean =
    (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED) &&
        getSystemService(NotificationManager::class.java).areNotificationsEnabled()

// Serialize app saves, alarm delivery and widget refreshes, even after a cold start.
internal val updateDispatcher = Dispatchers.IO.limitedParallelism(1)

internal fun BroadcastReceiver.refreshAsync(context: Context, intent: Intent? = null) {
    val result = goAsync()
    val app = context.applicationContext
    CoroutineScope(updateDispatcher).launch {
        try {
            val journal = JournalStore(app).use { it.read() }
            app.refreshCare(journal, intent)
        } catch (e: Exception) {
            Log.e("Registro", "No se pudo actualizar el diario", e)
        } finally {
            result.finish()
        }
    }
}

internal fun Context.refreshCare(journal: Journal, trigger: Intent? = null): String? {
    val plan = journal.plan()
    val alarms = runCatching { scheduleReminders(journal, plan, trigger) }
    val medication = runCatching { scheduleMedication(journal, trigger) }
    val vaccines = runCatching { scheduleVaccines(journal) }
    val agenda = runCatching { scheduleAppointments(journal) }
    val nursing = runCatching {
        updateTimerNotice(NURSING_ID, NURSING_CHANNEL, "Cronómetro de pecho", journal.timer) {
            nursingNotice(it, System.currentTimeMillis())
        }
    }
    val sleep = runCatching {
        val running = journal.sleep?.takeIf { journal.profile.sleepNotice && it.savedAt == null }
        updateTimerNotice(SLEEP_ID, SLEEP_CHANNEL, "Sueño en curso", running, ::sleepNotice)
    }
    val backup = runCatching { scheduleBackupReminder(journal.profile.backupDays) }
    val widgets = runCatching { updateCareWidgets(journal, plan) }
    alarms.exceptionOrNull()?.let { Log.e("Registro", "Error de avisos", it) }
    widgets.exceptionOrNull()?.let { Log.e("Registro", "Error de widget", it) }
    return when {
        alarms.isFailure -> "No se pudo programar el aviso. Tu diario se conservó."
        medication.isFailure -> "No se pudieron actualizar los avisos de medicación. Revisá los tratamientos."
        vaccines.isFailure -> "No se pudieron actualizar los avisos de vacunación. Revisá las fechas."
        agenda.isFailure -> "No se pudieron actualizar los avisos de la agenda médica."
        nursing.isFailure -> "No se pudo actualizar el aviso de pecho."
        sleep.isFailure -> "No se pudo actualizar el aviso de sueño."
        backup.isFailure -> "No se pudo programar el recordatorio de copia."
        widgets.isFailure -> "No se pudo actualizar el widget. Tu diario se conservó."
        else -> null
    }
}

private fun <T : Any> Context.updateTimerNotice(id: Int, channel: String, name: String, timer: T?,
                                               build: (T) -> Notification) {
    val manager = getSystemService(NotificationManager::class.java)
    if (timer == null || !canNotify()) {
        manager.cancel(id)
        return
    }
    manager.createNotificationChannel(NotificationChannel(channel, name,
        NotificationManager.IMPORTANCE_DEFAULT).apply {
        setSound(null, null)
        enableVibration(false)
        setShowBadge(false)
    })
    if (Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
        manager.notify(id, build(timer))
    }
}

private fun Context.timerNotice(channel: String, origin: Long?, open: PendingIntent) =
    Notification.Builder(this, channel)
        .setSmallIcon(R.drawable.ic_notice)
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setUsesChronometer(origin != null)
        .setShowWhen(origin != null)
        .setContentIntent(open)
        .apply {
            if (origin != null) setWhen(origin)
            if (Build.VERSION.SDK_INT >= 36 && Build.VERSION.SDK_INT_FULL >= Build.VERSION_CODES_FULL.BAKLAVA_1) {
                setRequestPromotedOngoing(true)
            }
        }

internal fun Context.nursingNotice(timer: NursingTimer, now: Long): Notification {
    // Let Android advance the clock from the effective start, excluding all pauses.
    val origin = timer.runningSince?.let { now - timer.activeTime(now).coerceAtLeast(0) }
    return timerNotice(NURSING_CHANNEL, origin, openApp(Shortcut.HOME))
        .setContentTitle("Pecho · ${timer.side}")
        .setContentText(if (origin != null) "Toma en curso" else "En pausa · ${timer.clock(now)}")
        .build()
}

internal fun Context.sleepNotice(timer: SleepTimer): Notification {
    val open = openApp(Shortcut.SLEEP)
    return timerNotice(SLEEP_CHANNEL, timer.start, open)
        .setContentTitle("${timer.type} en curso")
        .setContentText("Se durmió a las ${timer.start.time()}")
        .addAction(Notification.Action.Builder(null, "Ver sueño", open).build())
        .build()
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ALARM, BACKUP_ALARM, SNOOZE, MEDICATION_ALARM, POSTPONE_DOSE, VACCINE_ALARM, AGENDA_ALARM,
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED -> refreshAsync(context, intent)
        }
    }
}

internal fun Context.clearPreviousReminders() {
    clearMedicationAlerts()
    clearVaccineAlerts()
    clearAppointmentAlerts()
    getSharedPreferences("avisos", Context.MODE_PRIVATE).edit { clear() }
    getSystemService(NotificationManager::class.java).cancel(NOTICE_ID)
}

private fun Context.scheduleReminders(journal: Journal, plan: Plan, trigger: Intent?) {
    val manager = getSystemService(NotificationManager::class.java)
    val alarms = getSystemService(AlarmManager::class.java)
    val alarm = PendingIntent.getBroadcast(this, 0,
        Intent(this, ReminderReceiver::class.java).setAction(ALARM), IMMUTABLE)
    val prefs = getSharedPreferences("avisos", Context.MODE_PRIVATE)
    if (!journal.profile.reminders || !canNotify()) {
        alarms.cancel(alarm)
        manager.cancel(NOTICE_ID)
        prefs.edit { clear() }
        return
    }

    val now = System.currentTimeMillis()
    val reminders = journal.reminders(plan)
    val active = manager.activeNotifications.find { it.id == NOTICE_ID }?.notification
    val visible = active?.extras?.getString(SLOT_ID)
    val current = reminders.find { it.slot.token == visible }
    var later = prefs.getString("later", null)?.let { Wakeup(it, prefs.getLong("until", 0)) }
    if (active != null && current == null) {
        manager.cancel(NOTICE_ID)
    } else if (current != null && trigger?.action == SNOOZE && trigger.data?.lastPathSegment == visible) {
        later = Wakeup(current.slot.token, now + 10 * MINUTE)
        manager.cancel(NOTICE_ID)
    } else if (current != null && active?.extras?.getCharSequence(Notification.EXTRA_TITLE) != current.title) {
        // A combined notice keeps just the remaining action, without sounding again.
        showReminder(current, silent = true)
    }

    val queue = reminders.queue(now, prefs.getString("scheduled", null), later)
    val next = queue.next
    if (next == null) alarms.cancel(alarm)
    else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, alarm)
    prefs.edit {
        putString("scheduled", next?.token)
        putString("later", queue.snoozed?.token)
        putLong("until", queue.snoozed?.at ?: 0L)
    }
    queue.due?.let { showReminder(it) }
}

private fun Context.showReminder(reminder: Reminder, silent: Boolean = false) {
    val manager = getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(CHANNEL, "Turnos del día",
        NotificationManager.IMPORTANCE_DEFAULT))
    val slot = reminder.slot
    val snooze = PendingIntent.getBroadcast(this, 0,
        Intent(this, ReminderReceiver::class.java).setAction(SNOOZE).forSlot(slot), IMMUTABLE)
    val builder = Notification.Builder(this, CHANNEL)
        .setContentTitle(reminder.title)
        .setContentText("Horario orientativo · ${slot.window}")
        .setSmallIcon(R.drawable.ic_notice)
        .setCategory(Notification.CATEGORY_REMINDER)
        .setOnlyAlertOnce(silent)
        .setContentIntent(openApp(if (reminder.feed) Shortcut.FEED else Shortcut.PUMP, slot))
        .setVisibility(Notification.VISIBILITY_PRIVATE)
        .addExtras(Bundle().apply { putString(SLOT_ID, slot.token) })
        .setAutoCancel(!reminder.feed || !reminder.pump)
    fun action(label: String, intent: PendingIntent) {
        builder.addAction(Notification.Action.Builder(null, label, intent).build())
    }
    if (reminder.feed) {
        action(if (reminder.pump) "Toma" else "Registrar", openApp(Shortcut.FEED, slot))
    }
    if (reminder.pump) {
        action(if (reminder.feed) "Extracción" else "Registrar", openApp(Shortcut.PUMP, slot))
    } else {
        action("Cronómetro", openApp(Shortcut.TIMER, slot))
    }
    action("En 10 min", snooze)
    if (Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
        manager.notify(NOTICE_ID, builder.build())
    }
}
