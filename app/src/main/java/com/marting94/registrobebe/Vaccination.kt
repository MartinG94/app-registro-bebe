package com.marting94.registrobebe

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.serialization.Serializable

// The date printed on the card stays the same even when the family changes time zones.
@Serializable
data class Vaccination(
    val name: String,
    val day: Long,
    val dose: String = "",
    val lot: String = "",
    val place: String = ""
) {
    val date get() = LocalDate.ofEpochDay(day)

    fun description(separator: String = " · ") = listOfNotNull(
        dose.takeIf { it.isNotBlank() },
        lot.takeIf { it.isNotBlank() }?.let { "Lote $it" },
        place.takeIf { it.isNotBlank() }
    ).joinToString(separator)

    internal fun valid(start: Long): Boolean {
        if (name.isBlank() || day !in vaccineDays) return false
        // Local midnight is stored for ordering, never displayed as an administration time.
        val offset = day * 1440 * MINUTE - start
        return offset in -18 * 60 * MINUTE..18 * 60 * MINUTE
    }
}

private val vaccineDays = 0L..LocalDate.of(9999, 12, 31).toEpochDay()

internal fun Care.recordDate(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    vaccine?.date ?: Instant.ofEpochMilli(start).atZone(zone).toLocalDate()

internal fun Care.recordStamp() = recordDate().format(reportDate) +
    if (vaccine == null) " · ${start.time()}" else ""

@Serializable
data class VaccineAlert(val day: Long, val minute: Int) {
    fun at(zone: ZoneId = ZoneId.systemDefault()) = LocalDate.ofEpochDay(day)
        .atTime(minute / 60, minute % 60).atZone(zone).toInstant().toEpochMilli()

    internal fun valid() = day in vaccineDays && minute in 0..1439
}

// A plan is not a care event. Its id identifies this particular revision of the reminder.
@Serializable
data class VaccinePlan(
    val name: String,
    val day: Long,
    val dose: String = "",
    val place: String = "",
    val note: String = "",
    val alert: VaccineAlert? = null,
    val id: String = UUID.randomUUID().toString()
) {
    val date get() = LocalDate.ofEpochDay(day)
    val title get() = listOf(name, dose).filter { it.isNotBlank() }.joinToString(" · ")

    // Editing or opening an old diary must never invalidate previously saved dates.
    internal fun schedulingError(now: Long, previous: VaccinePlan? = null,
                                 zone: ZoneId = ZoneId.systemDefault()): String? {
        error()?.let { return it }
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when {
            day != previous?.day && date < today -> "Elegí hoy o una fecha futura para programar la dosis."
            alert != null && alert.at(zone) <= now -> "Elegí un día y una hora futuros para el aviso."
            else -> null
        }
    }

    internal fun error(): String? = when {
        name.isBlank() -> "Ingresá el nombre de la vacuna."
        day !in vaccineDays || alert?.valid() == false -> "Revisá la fecha y el aviso."
        !runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false) -> "Revisá la vacuna programada."
        else -> null
    }
}

private fun vaccineKey(name: String, dose: String, day: Long) =
    Triple(name.trim().lowercase(), dose.trim().lowercase(), day)

internal fun Journal.matchingPlan(vaccine: Vaccination): VaccinePlan? {
    val key = vaccineKey(vaccine.name, vaccine.dose, vaccine.day)
    return vaccinePlans.singleOrNull { vaccineKey(it.name, it.dose, it.day) == key }
}

internal fun Journal.vaccineError(now: Long = Long.MAX_VALUE): String? {
    val ids = mutableSetOf<String>()
    val pending = mutableSetOf<Triple<String, String, Long>>()
    for (plan in vaccinePlans) {
        plan.error()?.let { return it }
        if (!ids.add(plan.id) || !pending.add(vaccineKey(plan.name, plan.dose, plan.day))) {
            return "Ya hay una fecha programada para esa vacuna y dosis en ese día."
        }
    }
    val given = mutableSetOf<Triple<String, String, Long>>()
    for (event in events) {
        if (event.kind != Kind.VACCINE && event.vaccine == null) continue
        event.error(now)?.let { return it }
        val vaccine = event.vaccine ?: return "Revisá los datos de vacunación."
        val key = vaccineKey(vaccine.name, vaccine.dose, vaccine.day)
        if (!given.add(key)) return "Ya registraste esa vacuna y dosis el mismo día. Revisá el historial."
        if (key in pending) return "Ya hay una dosis igual en esa fecha. Revisá las vacunas programadas y las aplicadas."
    }
    return null
}

internal fun Journal.changeVaccinePlan(previous: VaccinePlan?, replacement: VaccinePlan?): Journal {
    require(previous == null || previous in vaccinePlans)
    return copy(vaccinePlans = (vaccinePlans - listOfNotNull(previous).toSet() + listOfNotNull(replacement))
        .sortedBy { it.day })
}

internal fun Journal.recordVaccine(event: Care, planned: VaccinePlan?): Journal {
    require(event.kind == Kind.VACCINE && event.vaccine != null)
    val updated = if (planned == null) this else changeVaccinePlan(planned, null)
    return updated.record(event)
}

internal data class VaccineQueue(
    val due: List<VaccinePlan>,
    val armed: Set<String>,
    val delivered: Set<String>,
    val next: Long?
)

// Only previously armed alerts can become due. Restoring a diary cannot replay old alerts.
internal fun List<VaccinePlan>.vaccineQueue(
    now: Long, armed: Set<String>, delivered: Set<String>, zone: ZoneId = ZoneId.systemDefault()
): VaccineQueue {
    val due = mutableListOf<VaccinePlan>()
    val waiting = mutableSetOf<String>()
    val shown = mutableSetOf<String>()
    var next: Long? = null
    for (plan in this) {
        val at = plan.alert?.at(zone) ?: continue
        when {
            plan.id in delivered -> shown.add(plan.id)
            at > now -> {
                waiting.add(plan.id)
                next = minOf(next ?: at, at)
            }
            plan.id in armed -> {
                due.add(plan)
                shown.add(plan.id)
            }
        }
    }
    return VaccineQueue(due, waiting, shown, next)
}
