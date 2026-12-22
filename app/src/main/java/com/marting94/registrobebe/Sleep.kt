package com.marting94.registrobebe

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import kotlinx.serialization.Serializable

const val NAP = "Siesta"
const val NIGHT = "Noche"

private fun Long.inZone(zone: ZoneId) = Instant.ofEpochMilli(this).atZone(zone)
internal fun LocalDate.midnight(zone: ZoneId) = atStartOfDay(zone).toInstant().toEpochMilli()
internal fun sleepSuggestion(start: Long, zone: ZoneId = ZoneId.systemDefault()) =
    if (start.inZone(zone).hour in 7..18) NAP else NIGHT

@Serializable
data class SleepTimer(val start: Long, val type: String, val savedAt: Long? = null) {
    fun duration(now: Long) = ((savedAt ?: now) - start).coerceAtLeast(0)
    fun clock(now: Long): String {
        val seconds = duration(now) / 1000
        return "%02d:%02d:%02d".format(Locale.ROOT, seconds / 3600, seconds / 60 % 60, seconds % 60)
    }

    // A transfer leaves the end unconfirmed. Never count time spent in a backup as sleep.
    fun snapshot(now: Long) = if (savedAt != null) this else copy(savedAt = now)
}

internal fun Journal.startSleep(at: Long, type: String = sleepSuggestion(at)): Journal {
    require(sleep == null && type in Kind.SLEEP.options)
    return copy(sleep = SleepTimer(at, type))
}

internal fun Journal.finishSleep(at: Long): Journal {
    val current = checkNotNull(sleep)
    require(current.savedAt == null && current.start < at)
    return copy(sleep = null).record(Care(Kind.SLEEP, current.start, at, current.type))
}

internal fun Journal.sleepError(now: Long = Long.MAX_VALUE): String? {
    val timer = sleep
    if (timer != null) {
        if (timer.type !in Kind.SLEEP.options || timer.start !in 0..now ||
            (timer.savedAt != null && timer.savedAt !in timer.start..now)) return "Revisá el inicio del sueño."
    }
    var previousEnd = 0L
    for (item in events.filter { it.kind == Kind.SLEEP }.sortedBy { it.start }) {
        item.error(now)?.let { return it }
        if (item.start < previousEnd) return "Ya hay otro sueño en ese horario. Revisá el inicio y el fin."
        if (timer != null && item.end > timer.start && item.start < (timer.savedAt ?: Long.MAX_VALUE)) {
            return "Ese horario coincide con el sueño pendiente. Corregilo o finalizalo primero."
        }
        previousEnd = item.end
    }
    return null
}

data class SleepDay(val date: LocalDate, val nap: Long = 0, val night: Long = 0,
                    val naps: Int = 0, val wakes: Int = 0) {
    val total get() = nap + night
}

data class SleepSummary(val days: List<SleepDay>, val longest: Long) {
    val total = days.sumOf { it.total }
    val recorded = days.count { it.total > 0 }
    val average = if (recorded == 0) null else total / recorded
    val wakes = days.sumOf { it.wakes }
    val naps = days.sumOf { it.naps }
}

// Group consecutive night intervals from local noon to the following noon. Only a return to
// sleep confirms a night waking. Neither a final morning wake nor a nap creates one.
internal fun Long.nightDate(zone: ZoneId): LocalDate {
    val local = inZone(zone)
    return if (local.hour < 12) local.toLocalDate().minusDays(1) else local.toLocalDate()
}

private fun Care.continuesNight(before: Care?, zone: ZoneId) =
    detail == NIGHT && before?.detail == NIGHT && before.start.nightDate(zone) == start.nightDate(zone)

internal data class SleepGroup(val entries: List<Care>) {
    val duration = entries.sumOf { it.duration }
    val wakes = entries.zipWithNext().count { (a, b) -> a.end < b.start }
}

// Include the whole night when either side of midnight is selected, even if a wake spans midnight.
internal fun List<Care>.sleepGroups(day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<SleepGroup> {
    val from = day.midnight(zone)
    val limit = day.plusDays(1).midnight(zone)
    val groups = mutableListOf<MutableList<Care>>()
    for (event in filter { it.kind == Kind.SLEEP }.sortedBy { it.start }) {
        val group = groups.lastOrNull()
        if (group != null && event.continuesNight(group.last(), zone)) group.add(event)
        else groups.add(mutableListOf(event))
    }
    return groups.filter { it.first().start < limit && it.last().end > from }.map(::SleepGroup)
}

internal fun List<Care>.sleepSummary(first: LocalDate, last: LocalDate,
                                    zone: ZoneId = ZoneId.systemDefault()): SleepSummary {
    require(first <= last)
    val from = first.midnight(zone)
    val limit = last.plusDays(1).midnight(zone)
    val days = sortedMapOf<LocalDate, SleepDay>()
    var longest = 0L
    var previous: Care? = null
    // Keep an end exactly at midnight and the following span for the wake count.
    for (sleep in filter { it.kind == Kind.SLEEP && it.end >= from }.sortedBy { it.start }) {
        val before = previous
        previous = sleep
        if (before != null && before.end in from until limit && before.end < sleep.start &&
            sleep.continuesNight(before, zone)) {
            val date = before.end.inZone(zone).toLocalDate()
            val day = days[date] ?: SleepDay(date)
            days[date] = day.copy(wakes = day.wakes + 1)
        }
        if (sleep.start >= limit) break
        var cursor = maxOf(from, sleep.start)
        val end = minOf(limit, sleep.end)
        if (cursor >= end) continue
        longest = maxOf(longest, end - cursor)
        while (cursor < end) {
            val date = cursor.inZone(zone).toLocalDate()
            val edge = minOf(end, date.plusDays(1).midnight(zone))
            val day = days[date] ?: SleepDay(date)
            days[date] = if (sleep.detail == NAP) day.copy(nap = day.nap + (edge - cursor),
                naps = day.naps + if (cursor == sleep.start) 1 else 0)
            else day.copy(night = day.night + (edge - cursor))
            cursor = edge
        }
    }
    return SleepSummary(days.values.toList(), longest)
}

// Bound expansion to the visible month. The diary still contains one editable record.
internal fun Journal.calendarMonth(month: YearMonth, zone: ZoneId): Map<LocalDate, List<Care>> {
    val days = mutableMapOf<LocalDate, MutableList<Care>>()
    val first = month.atDay(1)
    val last = month.atEndOfMonth()
    val from = first.midnight(zone)
    val limit = last.plusDays(1).midnight(zone)
    for (item in events) {
        // Vaccine dates are civil dates. Other events can be excluded before converting timestamps.
        if (item.vaccine == null && (item.start >= limit ||
            (item.start < from && (item.kind != Kind.SLEEP || item.end <= from)))) continue
        val start = item.recordDate(zone)
        val through = if (item.kind == Kind.SLEEP) (item.end - 1).inZone(zone).toLocalDate() else start
        var day = maxOf(first, start)
        while (day <= through && day <= last) {
            days.getOrPut(day) { mutableListOf() }.add(item)
            day = day.plusDays(1)
        }
    }
    return days
}

internal data class DayMark(val kind: Kind, val start: Long, val end: Long, val label: String)

internal fun Journal.timeline(date: LocalDate, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<DayMark> {
    val from = date.midnight(zone)
    val limit = date.plusDays(1).midnight(zone)
    val marks = mutableListOf<DayMark>()
    fun add(kind: Kind, start: Long, end: Long, label: String) {
        if (start >= limit || (start < from && end <= from)) return
        marks.add(DayMark(kind, maxOf(start, from), minOf(end, limit), label))
    }
    for (event in events) {
        if (event.kind == Kind.SLEEP || event.kind.isFeed || event.kind == Kind.DIAPER) {
            add(event.kind, event.start, event.end, if (event.kind == Kind.SLEEP) event.detail else event.kind.title)
        }
    }
    sleep?.takeIf { it.savedAt == null && it.start <= now }?.let {
        add(Kind.SLEEP, it.start, now, "En curso")
    }
    return marks.sortedBy { it.start }
}
