package com.marting94.registrobebe

import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.serialization.Serializable

@Serializable
data class Professional(
    val name: String,
    val specialty: String = "",
    val place: String = "",
    val phone: String = "",
    val id: String = UUID.randomUUID().toString()
) {
    val label get() = listOf(name, specialty).filter { it.isNotBlank() }.joinToString(" · ")
    internal fun valid() = id.isAgendaId() && name.isNotBlank()
}

@Serializable
data class MedicalPdf(val id: String, val name: String)

@Serializable
data class VisitFiles(
    val note: String = "",
    val photoIds: List<String> = emptyList(),
    val pdfs: List<MedicalPdf> = emptyList()
) {
    val empty get() = note.isBlank() && photoIds.isEmpty() && pdfs.isEmpty()
}

enum class AppointmentType(val label: String) { CONSULTATION("Consulta"), STUDY("Estudio") }
enum class AppointmentStatus(val label: String) {
    PLANNED("Programado"), DONE("Realizado"), CANCELLED("Cancelado")
}

@Serializable
data class Appointment(
    val title: String,
    val day: Long,
    val minute: Int,
    val type: AppointmentType = AppointmentType.CONSULTATION,
    // A visit keeps the contact as it was when booked, even after a directory edit.
    val professional: Professional? = null,
    val place: String = "",
    val note: String = "",
    val alert: LocalAlert? = null,
    val status: AppointmentStatus = AppointmentStatus.PLANNED,
    val linkedIds: List<String> = emptyList(),
    val order: VisitFiles = VisitFiles(),
    val result: VisitFiles = VisitFiles(),
    val id: String = UUID.randomUUID().toString()
) {
    val date get() = LocalDate.ofEpochDay(day)
    val time get() = LocalAlert(day, minute)
    val planned get() = status == AppointmentStatus.PLANNED
    val token get() = "$id.$day.$minute.${alert?.day}.${alert?.minute}"
    val photos get() = order.photoIds + result.photoIds
    val documents get() = order.pdfs + result.pdfs
    fun stateLabel(now: Long) = if (planned && time.at() < now) "Por confirmar" else status.label
    fun finish(done: Boolean) = copy(alert = null,
        status = if (done) AppointmentStatus.DONE else AppointmentStatus.CANCELLED)

    internal fun error(): String? = when {
        title.isBlank() -> "Escribí el motivo del turno."
        !time.valid() || alert?.valid() == false -> "Revisá la fecha y la hora del turno."
        alert != null && (!planned || alert.day > day || alert.day == day && alert.minute > minute) ->
            "El aviso debe ser anterior al turno o coincidir con él."
        !id.isAgendaId() || professional?.valid() == false -> "Revisá los datos del turno."
        documents.any { !it.id.isAgendaId() || it.name.isBlank() || it.name.length > 160 } ||
            photos.any { !it.isAgendaId() } -> "Revisá los adjuntos del turno."
        else -> null
    }

    internal fun schedulingError(now: Long, previous: Appointment? = null,
                                 zone: ZoneId = ZoneId.systemDefault()): String? {
        error()?.let { return it }
        return when {
            status == AppointmentStatus.DONE && time.at(zone) > now ->
                "Todavía no llegó la hora del turno."
            alert != null && alert.at(zone) <= now && previous?.token != token ->
                "Elegí un aviso futuro o desactivalo para guardar el turno."
            else -> null
        }
    }
}

private fun String.isAgendaId() = runCatching { UUID.fromString(this).toString() == this }.getOrDefault(false)

internal fun Journal.agendaError(): String? {
    if (professionals.any { !it.valid() } || professionals.distinctBy { it.id }.size != professionals.size) {
        return "Revisá los datos de los profesionales."
    }
    if (appointments.isEmpty()) return null
    val ids = mutableSetOf<String>()
    val records = events.mapTo(mutableSetOf()) { it.id }
    val files = events.flatMapTo(vaccineCard.toMutableSet()) { it.photoIds }
    for (visit in appointments) {
        visit.error()?.let { return it }
        if (!ids.add(visit.id)) return "El turno ya existe."
        if (visit.linkedIds.distinct().size != visit.linkedIds.size || !records.containsAll(visit.linkedIds)) {
            return "Revisá los registros vinculados al turno."
        }
        if (visit.photos.any { !files.add(it) } || visit.documents.any { !files.add(it.id) }) {
            return "Hay adjuntos repetidos en la agenda."
        }
    }
    return null
}

internal fun Journal.withAppointment(visit: Appointment) = copy(appointments =
    if (appointments.any { it.id == visit.id }) appointments.map { if (it.id == visit.id) visit else it }
    else appointments + visit)

// Only an explicit deletion breaks a link. Answering or unmarking a question retains its history.
internal fun Journal.withoutRemovedLinks(before: Journal): Journal {
    if (appointments.none { it.linkedIds.isNotEmpty() } || events === before.events) return this
    val removed = before.events.mapTo(mutableSetOf()) { it.id } - events.mapTo(mutableSetOf()) { it.id }
    if (removed.isEmpty()) return this
    return copy(appointments = appointments.map { it.copy(linkedIds = it.linkedIds - removed) })
}

internal fun Journal.appointmentForNotice(token: String?) =
    appointments.firstOrNull { it.alert != null && it.planned && it.token == token }
