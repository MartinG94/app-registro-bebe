package com.marting94.registrobebe

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlinx.serialization.Serializable

// Stable position in the printed schedule. Moving the window never changes its companions.
private val referenceMinutes = listOf(150, 300, 480, 630, 780, 960, 1110, 1260, 1410)
private val Long.position get() = Math.floorMod(this, referenceMinutes.size.toLong()).toInt()

@Serializable
data class Slot(val key: Long, val from: Long, val to: Long) {
    val withPump get() = key.position in listOf(0, 1, 3)
    val pumpDuration get() = if (key.position == 3) "10–15 min" else "15–20 min"
    val window get() = if (from == to) from.time() else "${from.time()} – ${to.time()}"
}

fun reference(key: Long): Slot {
    val day = LocalDate.ofEpochDay(Math.floorDiv(key, referenceMinutes.size.toLong()))
    val minute = referenceMinutes[key.position]
    val from = day.atTime(minute / 60, minute % 60).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return Slot(key, from, from + if (key.position in listOf(1, 4, 6)) 30 * MINUTE else 0)
}

fun nearest(time: Long): Slot {
    val first = time.date().toEpochDay() * referenceMinutes.size
    return (first - 1..first + referenceMinutes.size).map(::reference).minBy { abs(it.from - time) }
}

@Serializable
data class Choice(
    val feed: Kind? = null,
    val skippedFeed: Slot? = null,
    val skippedPump: Slot? = null
)

data class Plan(val feeds: List<Slot>, val pumps: List<Slot>) {
    val next get() = feeds.first()
}

fun Journal.plan(): Plan {
    val last = lastFeed
    val completedPumps = mutableSetOf<Long>()
    val completedFeeds = mutableSetOf<Long>()
    for (event in events) {
        val key = event.slot ?: continue
        if (event.kind == Kind.PUMP) completedPumps.add(key)
        if (event.kind.isFeed) completedFeeds.add(key)
    }
    val openPumps = mutableMapOf<Long, Slot>()
    fun includePump(slot: Slot) {
        if (slot.withPump && slot.key !in completedPumps && choices[slot.key]?.skippedPump == null) {
            openPumps[slot.key] = slot
        }
    }
    // Feeding and pumping can be confirmed in either order.
    for (event in events) {
        val key = event.slot ?: continue
        if (event.kind.isFeed && key !in completedPumps) {
            includePump(Slot(key, event.plannedFrom ?: event.start, event.plannedTo ?: event.start))
        }
    }
    for (choice in choices.values) choice.skippedFeed?.let(::includePump)

    var key = if (last == null) firstSlot else (last.slot ?: nearest(last.start).key) + 1
    var earliest = last?.let { it.end + profile.minMinutes * MINUTE }
    val feeds = mutableListOf<Slot>()
    while (feeds.size < referenceMinutes.size) {
        val slot = earliest?.let { Slot(key, it, it + (profile.maxMinutes - profile.minMinutes) * MINUTE) }
            ?: reference(key)
        if (choices[key]?.skippedFeed == null && key !in completedFeeds) {
            feeds.add(slot)
            includePump(slot)
        }
        // Beyond the first window, no real end is known yet. Use the lower bound as a provisional anchor.
        earliest = earliest?.plus(profile.minMinutes * MINUTE)
        key++
    }
    return Plan(feeds, openPumps.values.sortedBy { it.from })
}

fun Journal.record(event: Care, closeTimer: Boolean = false): Journal {
    val updated = events.filterNot { it.id == event.id } + event
    val key = event.slot
    val fixed = if (key == null) choices else {
        val choice = choices[key] ?: Choice()
        choices + (key to if (event.kind.isFeed) choice.copy(feed = event.kind, skippedFeed = null)
            else choice.copy(skippedPump = null))
    }
    return copy(events = updated.sortedByDescending { it.start }, choices = fixed,
        timer = if (closeTimer) null else timer)
}

fun Journal.skip(slot: Slot, pump: Boolean, undo: Boolean = false): Journal {
    val choice = choices[slot.key] ?: Choice()
    val skipped = if (undo) null else slot
    val changed = if (pump) choice.copy(skippedPump = skipped) else choice.copy(skippedFeed = skipped)
    return copy(choices = choices + (slot.key to changed))
}
