package com.marting94.registrobebe

import java.time.LocalDate
import kotlin.math.abs

// Use the same links when registering from Hoy or from the launcher.
fun Journal.slotFor(kind: Kind, plan: Plan, now: Long): Slot? = when {
    !features.plan || !features.shows(kind) -> null
    kind.isFeed -> plan.next.takeUnless { it.key == timer?.slot?.key }
    kind == Kind.PUMP -> plan.pumps.firstOrNull()?.takeIf { abs(it.from - now) <= 60 * MINUTE }
    else -> null
}

enum class Shortcut {
    HOME, BREAST, BOTTLE, DIAPER, FEED, PUMP, TIMER, BACKUP, SLEEP, MEDICINE, OMIT_DOSE, VACCINE, EDIT_VACCINE, APPOINTMENT;

    val isVaccine get() = this == VACCINE || this == EDIT_VACCINE
}

data class QuickRequest(val shortcut: Shortcut, val token: String? = null)

// Old widget buttons can outlive a settings change. Notification actions keep their
// normal slot validation even when the matching registration shortcut is hidden.
fun Journal.accepts(request: QuickRequest) = when (request.shortcut) {
    Shortcut.BREAST -> Feature.BREAST in features
    Shortcut.BOTTLE -> Feature.BOTTLE in features
    Shortcut.DIAPER -> Feature.DIAPER in features
    Shortcut.SLEEP -> Feature.SLEEP in features || sleep != null
    Shortcut.MEDICINE, Shortcut.OMIT_DOSE -> Feature.MEDICINE in features || request.token != null
    Shortcut.VACCINE, Shortcut.EDIT_VACCINE -> request.token != null
    Shortcut.APPOINTMENT -> request.token != null
    Shortcut.BACKUP, Shortcut.HOME, Shortcut.FEED, Shortcut.TIMER, Shortcut.PUMP -> true
}

// A corrected time invalidates shortcuts and snoozes for the old window.
val Slot.token get() = "${key}_${from}_$to"

data class Reminder(val slot: Slot, val feed: Boolean, val pump: Boolean) {
    val title get() = when {
        feed && pump -> "Toma y extracción"
        feed -> "Próxima toma"
        else -> "Extracción"
    }
}

fun Journal.reminders(plan: Plan = plan()): List<Reminder> {
    val feeds = plan.feeds.filterNot { it.key == timer?.slot?.key }.toSet()
    val pumps = plan.pumps.toSet()
    return (feeds + pumps).sortedBy { it.from }.map { Reminder(it, it in feeds, it in pumps) }
}

data class Wakeup(val token: String, val at: Long)
data class ReminderQueue(val due: Reminder?, val next: Wakeup?, val snoozed: Wakeup?)

// Keep the alarm already scheduled by Android eligible even if delivery was delayed.
// A snooze can coexist with an earlier alarm for a different turn.
fun List<Reminder>.queue(now: Long, scheduled: String?, later: Wakeup?): ReminderQueue {
    val snoozed = later?.takeIf { wake -> any { it.slot.token == wake.token } }
    val candidates = mapNotNull { reminder ->
        val slot = reminder.slot
        val alarm = when {
            slot.token == snoozed?.token -> snoozed
            slot.from > now || slot.token == scheduled -> Wakeup(slot.token, slot.from)
            else -> null
        }
        alarm?.let { it to reminder }
    }
    val due = candidates.filter { it.first.at <= now }.maxByOrNull { it.first.at }?.second
    val next = candidates.map { it.first }.filter { it.at > now }.minByOrNull { it.at }
    return ReminderQueue(due, next, snoozed?.takeIf { it.at > now })
}

fun Journal.widgetTimes(today: LocalDate): Pair<String, String> {
    // Keep the hour visible even on a narrow widget with a large system font.
    fun Long?.label(long: String, short: String) = when {
        this == null -> "$long · —"
        date() == today -> "$long · ${time()}"
        else -> "$short ${time()} · ${dayLabel(today)}"
    }
    val diaper = events.filter { it.kind == Kind.DIAPER }.maxOfOrNull { it.start }
    return lastFeed?.end.label("Última toma", "Toma") to diaper.label("Último pañal", "Pañal")
}
