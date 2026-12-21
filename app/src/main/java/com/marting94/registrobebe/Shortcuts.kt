package com.marting94.registrobebe

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

internal const val IMMUTABLE = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
private const val PREFIX = "com.marting94.registrobebe.OPEN."

internal fun Intent.forSlot(slot: Slot) = setData("registrobebe://turno/${slot.token}".toUri())

fun Context.openApp(shortcut: Shortcut, slot: Slot? = null, doseToken: String? = null,
                    vaccineId: String? = null, visitToken: String? = null): PendingIntent {
    val intent = Intent(this, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        .setAction(PREFIX + shortcut.name)
    if (slot != null) intent.forSlot(slot)
    if (doseToken != null) intent.data = "registrobebe://medicacion/$doseToken".toUri()
    if (vaccineId != null) intent.data = "registrobebe://vacunacion/$vaccineId".toUri()
    if (visitToken != null) intent.data = "registrobebe://agenda/$visitToken".toUri()
    return PendingIntent.getActivity(this, 0, intent, IMMUTABLE)
}

fun Intent.quickRequest(): QuickRequest? {
    if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    val shortcut = Shortcut.entries.firstOrNull { action == PREFIX + it.name } ?: return null
    return QuickRequest(shortcut, data?.lastPathSegment)
}

fun JournalModel.handleShortcut(request: QuickRequest) {
    val data = journal ?: return
    val plan = data.plan()
    val target = request.token?.let { id -> data.reminders(plan).find { it.slot.token == id } }
    val expired = "Ese turno cambió. Revisá el plan antes de registrar."
    when (request.shortcut) {
        Shortcut.APPOINTMENT -> {
            appointmentId = data.appointmentForNotice(request.token)?.id
            if (appointmentId == null) notice = "Este turno cambió o el aviso ya no está vigente."
        }
        Shortcut.HOME, Shortcut.SLEEP -> Unit // Navigation only. A shortcut never records an event.
        Shortcut.VACCINE, Shortcut.EDIT_VACCINE -> {
            val appointment = data.vaccinePlans.find { it.id == request.token && it.alert != null }
            if (appointment == null) notice = "Esta fecha cambió o ya se registró la aplicación."
            else sheet = if (request.shortcut == Shortcut.VACCINE) Sheet.Entry(Kind.VACCINE, vaccinePlan = appointment)
                else Sheet.VaccinePlanning(appointment)
        }
        Shortcut.MEDICINE, Shortcut.OMIT_DOSE -> if (request.token != null) {
            val due = data.medicationWindows(System.currentTimeMillis()).mapNotNull { it.pending }
                .find { it.token == request.token && it.treatment.alerts }
            if (due == null) notice = "Este aviso ya no está vigente. Revisá el historial."
            else sheet = Sheet.Entry(Kind.MEDICINE, doseSlot = due, omit = request.shortcut == Shortcut.OMIT_DOSE)
        }
        Shortcut.BACKUP -> openBackups()
        Shortcut.BREAST, Shortcut.BOTTLE, Shortcut.DIAPER -> {
            val kind = Kind.valueOf(request.shortcut.name)
            if (kind != Kind.BREAST || data.timer == null) {
                openEntry(kind, data.slotFor(kind, plan, System.currentTimeMillis()))
            }
        }
        Shortcut.FEED -> if (target?.feed == true) sheet = Sheet.Pick(target.slot, fromNotice = true) else notice = expired
        Shortcut.PUMP -> if (target?.pump == true) openEntry(Kind.PUMP, target.slot) else notice = expired
        Shortcut.TIMER -> when {
            data.timer != null -> Unit // Hoy already has the controls for the running timer.
            target?.feed == true -> sheet = Sheet.Start(target.slot)
            else -> notice = expired
        }
    }
}
