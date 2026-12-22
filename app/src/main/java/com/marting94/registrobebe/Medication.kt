package com.marting94.registrobebe

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.serialization.Serializable

// The amount and unit are transcribed together. The diary never calculates or converts a dose.
@Serializable
data class Treatment(
    val name: String,
    val type: String,
    val dose: String,
    val startDay: Long,
    val minutes: List<Int>,
    val endDay: Long? = null,
    val everyHours: Int? = null,
    val fromActual: Boolean = false,
    val alerts: Boolean = false,
    val alertsFrom: Long = 0,
    val instructions: String = "",
    val finished: Boolean = false,
    val id: String = UUID.randomUUID().toString(),
    val zone: String = ZoneId.systemDefault().id,
    val revision: Int = 0
) {
    val firstDate get() = LocalDate.ofEpochDay(startDay)
    val lastDate get() = endDay?.let(LocalDate::ofEpochDay)
    val zoneId get() = ZoneId.of(zone)
    val interval get() = everyHours?.toLong()?.times(60 * MINUTE)

    fun error(): String? = when {
        name.isBlank() || dose.isBlank() -> "Completá el nombre y la dosis indicada con su unidad."
        type !in Kind.MEDICINE.options -> "Elegí medicamento o suplemento."
        minutes.isEmpty() || minutes.any { it !in 0..1439 } -> "Elegí un horario."
        minutes != minutes.distinct().sorted() -> "Revisá los horarios repetidos."
        everyHours != null && (everyHours < 1 || minutes.size != 1) -> "Ingresá el intervalo en horas enteras."
        everyHours == null && fromActual -> "Revisá la frecuencia."
        startDay !in 0..MAX_DAY || (endDay != null && endDay !in startDay..MAX_DAY) ->
            "La fecha final debe ser igual o posterior al inicio."
        !runCatching { UUID.fromString(id).toString() == id && zoneId.id.isNotBlank() }.getOrDefault(false) ||
            revision < 0 || alertsFrom < 0 -> "Revisá los datos del tratamiento."
        else -> null
    }

    fun ended(now: Long) = finished || (endDay != null && localDay(now) > endDay)
    internal fun localDay(time: Long) = Instant.ofEpochMilli(time).atZone(zoneId).toLocalDate().toEpochDay()
    internal fun at(day: Long, minute: Int) = LocalDate.ofEpochDay(day).atTime(minute / 60, minute % 60)
        .atZone(zoneId).toInstant().toEpochMilli()
    internal val first get() = at(startDay, minutes.first())
    internal fun inRange(time: Long) = time >= first && localDay(time) <= (endDay ?: MAX_DAY)
}

private val MAX_DAY = LocalDate.of(9999, 12, 31).toEpochDay()

// A snapshot protects history when the caregiver later changes the prescription.
@Serializable
data class Dose(
    val name: String,
    val amount: String,
    val treatmentId: String? = null,
    val scheduled: Long? = null,
    val indicated: String? = null,
    val skipped: Boolean = false
) {
    fun valid(): Boolean {
        if (name.isBlank() || amount.isBlank()) return false
        if (treatmentId == null) return scheduled == null && indicated == null && !skipped
        return scheduled != null && scheduled >= 0 && !indicated.isNullOrBlank() && (!skipped || amount == indicated)
    }

    fun description(zone: ZoneId = ZoneId.systemDefault()) = buildList {
        add(if (skipped) "Omitida · $amount" else "Administrado · $amount")
        if (indicated != null && amount != indicated) add("Indicación · $indicated")
        scheduled?.let {
            val time = Instant.ofEpochMilli(it).atZone(zone)
            add("Prevista el ${time.format(reportDate)} a las ${time.toLocalTime().withSecond(0).withNano(0)}")
        }
    }.joinToString(" · ")
}

@Serializable
data class DoseSlot(val treatment: Treatment, val at: Long) {
    val token get() = "${treatment.id}_${treatment.revision}_$at"
    fun snapshot(amount: String, skipped: Boolean) = Dose(treatment.name, if (skipped) treatment.dose else amount,
        treatment.id, at, treatment.dose, skipped)
}

internal data class MedicationWindow(
    val treatment: Treatment,
    val pending: DoseSlot?,
    val next: DoseSlot?,
    val previous: Care?
) {
    val visible get() = pending ?: next
}

// Fixed schedules advance with the clock, without fabricating omitted or administered doses.
// Only the most recent unresolved time is actionable. Older alerts become stale.
internal fun Treatment.window(now: Long, previous: Care?): MedicationWindow {
    val last = previous?.dose?.scheduled
    fun result(pending: Long? = null, next: Long? = null): MedicationWindow {
        fun slot(time: Long?) = time?.takeIf { (last == null || it > last) && inRange(it) }?.let { DoseSlot(this, it) }
        return MedicationWindow(this, slot(pending), slot(next), previous)
    }
    if (ended(now)) return result()
    val period = interval
    if (period != null) {
        if (fromActual) {
            val due = when {
                previous == null || last == null || last < first -> first
                previous.dose?.skipped == true -> last + ((previous.start - last).coerceAtLeast(0) / period + 1) * period
                else -> previous.start + period
            }
            return if (due > now) result(next = due) else result(pending = due)
        }
        val cursor = maxOf(now, last ?: 0L)
        if (cursor < first) return result(next = first)
        val recent = first + (cursor - first) / period * period
        return result(recent, recent + period)
    }
    val cursor = maxOf(now, last ?: 0L)
    val day = maxOf(startDay, localDay(cursor))
    // Recreate wall times on each date so a clock change does not shift later days.
    val candidates = (maxOf(startDay, day - 1)..day + 1)
        .flatMap { date -> minutes.map { minute -> at(date, minute) } }.distinct().sorted()
    return result(candidates.lastOrNull { it <= cursor }, candidates.firstOrNull { it > cursor })
}

internal fun Journal.medicationWindows(now: Long): List<MedicationWindow> {
    if (treatments.isEmpty()) return emptyList()
    val previous = mutableMapOf<String, Care>()
    for (event in events) {
        val id = event.dose?.treatmentId ?: continue
        val prior = previous[id]
        if (prior == null || event.dose.scheduled!! > prior.dose!!.scheduled!!) previous[id] = event
    }
    return treatments.map { plan ->
        plan.window(now, previous[plan.id])
    }.sortedBy { it.visible?.at ?: Long.MAX_VALUE }
}

internal fun Journal.medicineError(now: Long = Long.MAX_VALUE): String? {
    val plans = treatments.associateBy { it.id }
    if (plans.size != treatments.size) return "Hay tratamientos repetidos."
    for (plan in treatments) plan.error()?.let { return it }
    val schedules = treatments.filterNot { it.finished }.map {
        it.copy(id = "", name = it.name.trim().lowercase(), alerts = false, alertsFrom = 0,
            revision = 0, instructions = "")
    }
    if (schedules.toSet().size != schedules.size) return "Ya hay un tratamiento igual. Revisá los horarios."
    val used = mutableSetOf<Pair<String, Long>>()
    val actual = mutableSetOf<Pair<String, Long>>()
    for (event in events) {
        if (event.kind != Kind.MEDICINE && event.dose == null) continue
        event.error(now)?.let { return it }
        val dose = checkNotNull(event.dose)
        if (!dose.skipped && !actual.add(dose.name.trim().lowercase() to event.start / MINUTE)) {
            return "Ya hay una administración con ese nombre y hora. Revisá el historial."
        }
        val id = dose.treatmentId ?: continue
        if (id !in plans) return "Falta el tratamiento de esta dosis."
        val scheduled = checkNotNull(dose.scheduled)
        if (!used.add(id to scheduled)) return "Ese horario ya está registrado. Revisá el historial."
        if (scheduled > MAX_DAY * 1440 * MINUTE || event.start > MAX_DAY * 1440 * MINUTE)
            return "Revisá la fecha de la medicación."
    }
    for ((id, entries) in events.filter { it.dose?.treatmentId != null }.groupBy { it.dose!!.treatmentId }) {
        val plan = plans.getValue(checkNotNull(id))
        val sorted = entries.sortedBy { it.dose!!.scheduled }
        if (sorted.zipWithNext().any { (a, b) -> a.start > b.start })
            return "La fecha real cambia el orden de las dosis. Revisá el historial del tratamiento."
        val latest = sorted.last()
        val due = latest.dose!!.scheduled!!
        if (plan.fromActual && !plan.finished && !latest.dose.skipped && due >= plan.first &&
            latest.start + plan.interval!! <= due)
            return "La hora real corresponde a otro intervalo. Revisá las fechas y la frecuencia."
    }
    return null
}

internal fun Journal.treatmentChange(value: Treatment): Journal =
    copy(treatments = treatments.filterNot { it.id == value.id } + value)

internal fun Journal.doseError(entry: Care, slot: DoseSlot?, now: Long): String? {
    entry.error(now)?.let { return it }
    if (slot != null) {
        val current = medicationWindows(now).find { it.treatment.id == slot.treatment.id }
        if (current?.visible != slot || entry.dose?.treatmentId != slot.treatment.id || entry.dose.scheduled != slot.at)
            return "Este horario cambió o ya se registró. Volvé a abrir el tratamiento."
    }
    return record(entry).medicineError()
}

internal data class MedicationQueue(
    val show: List<DoseSlot>,
    val delivered: Set<String>,
    val later: Map<String, Long>,
    val nextAlarm: Long?
)

// One alarm wakes all treatments due at the same time. A snooze changes only that notification.
internal fun List<MedicationWindow>.medicationQueue(
    now: Long, delivered: Set<String> = emptySet(), later: Map<String, Long> = emptyMap(),
    postpone: String? = null, restoredAt: Long = 0
): MedicationQueue {
    val show = mutableListOf<DoseSlot>()
    val keep = mutableSetOf<String>()
    val snoozed = mutableMapOf<String, Long>()
    val upcoming = mutableListOf<Long>()
    for (window in this) {
        val plan = window.treatment
        if (!plan.alerts) continue
        window.next?.let { upcoming.add(it.at) }
        val due = window.pending ?: continue
        if (due.at < maxOf(plan.alertsFrom, restoredAt)) continue
        val token = due.token
        val delay = if (token == postpone) now + 10 * MINUTE else later[token]
        val expires = plan.lastDate?.plusDays(1)?.midnight(plan.zoneId)
        if (expires != null && expires > now) upcoming.add(expires)
        if (delay != null && delay > now) {
            snoozed[token] = delay
            upcoming.add(delay)
        } else {
            keep.add(token)
            if (token !in delivered) show.add(due)
        }
    }
    return MedicationQueue(show, keep, snoozed, upcoming.minOrNull())
}
