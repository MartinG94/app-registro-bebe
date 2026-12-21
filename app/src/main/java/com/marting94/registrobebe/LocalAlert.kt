package com.marting94.registrobebe

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable

internal val localDays = 0L..LocalDate.of(9999, 12, 31).toEpochDay()

@Serializable
data class LocalAlert(val day: Long, val minute: Int) {
    fun at(zone: ZoneId = ZoneId.systemDefault()) = LocalDate.ofEpochDay(day)
        .atTime(minute / 60, minute % 60).atZone(zone).toInstant().toEpochMilli()

    internal fun valid() = day in localDays && minute in 0..1439
}

internal data class AlertQueue<T>(
    val due: List<T>,
    val armed: Set<String>,
    val delivered: Set<String>,
    val next: Long?
)

internal fun List<VaccinePlan>.vaccineQueue(
    now: Long, armed: Set<String>, delivered: Set<String>, zone: ZoneId = ZoneId.systemDefault()
): AlertQueue<VaccinePlan> = alertQueue(now, armed, delivered, zone, { it.id }, { it.alert })

internal fun List<Appointment>.appointmentQueue(
    now: Long, armed: Set<String>, delivered: Set<String>, zone: ZoneId = ZoneId.systemDefault()
): AlertQueue<Appointment> = alertQueue(now, armed, delivered, zone, { it.token }, { if (it.planned) it.alert else null })

// Only previously armed alerts can become due. Restoring a diary cannot replay old alerts.
private fun <T> List<T>.alertQueue(
    now: Long, armed: Set<String>, delivered: Set<String>, zone: ZoneId,
    token: (T) -> String, alert: (T) -> LocalAlert?
): AlertQueue<T> {
    val due = mutableListOf<T>()
    val waiting = mutableSetOf<String>()
    val shown = mutableSetOf<String>()
    var next: Long? = null
    for (plan in this) {
        val at = alert(plan)?.at(zone) ?: continue
        val id = token(plan)
        when {
            id in delivered -> shown.add(id)
            at > now -> {
                waiting.add(id)
                next = minOf(next ?: at, at)
            }
            id in armed -> {
                due.add(plan)
                shown.add(id)
            }
        }
    }
    return AlertQueue(due, waiting, shown, next)
}
