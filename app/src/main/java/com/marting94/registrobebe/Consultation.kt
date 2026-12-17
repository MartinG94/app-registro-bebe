package com.marting94.registrobebe

import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class ReportDetail(val title: String) { MARKED("Marcados"), ALL("Todos"), NONE("Sin detalle") }

data class ReportEntry(val date: LocalDate, val time: String, val kind: Kind, val marked: Boolean,
                       val description: String, val note: String)

data class ReportPhoto(val id: String, val caption: String)

data class ReportGrowth(val check: GrowthCheck, val gramsChange: Int?, val heightChange: Int?, val headChange: Int?)

internal fun CarePeriod.growthRows(checks: List<GrowthCheck>): List<ReportGrowth> {
    fun change(value: Int?, previous: Int?) = if (previous != null && value != null) value - previous else null
    var weight: Int? = null
    var height: Int? = null
    var head: Int? = null
    return checks.filter { it.date in start..end }.sortedBy { it.day }.map { item ->
        val row = ReportGrowth(item, change(item.grams, weight), change(item.heightMm, height), change(item.headMm, head))
        weight = item.grams ?: weight
        height = item.heightMm ?: height
        head = item.headMm ?: head
        row
    }
}

// Only approved details, profile fields and photo references reach the PDF writer.
data class ConsultationReport(
    val start: LocalDate,
    val end: LocalDate,
    val profileLine: String?,
    val days: List<DailyCare>,
    val recordCount: Int,
    val mode: ReportDetail,
    val entries: List<ReportEntry>,
    val photos: List<ReportPhoto>,
    val growth: List<ReportGrowth> = emptyList()
) {
    val totals = days.fold(CareTotals()) { sum, day -> sum + day.totals }
    val dayCount = end.toEpochDay() - start.toEpochDay() + 1
    val filename = "RegistroBebe-$start-$end.pdf"
}

internal val reportDate = DateTimeFormatter.ofPattern("dd/MM/uuuu")
private val clock = DateTimeFormatter.ofPattern("HH:mm")

fun Journal.unmark(event: Care): Journal =
    copy(events = events.map { if (it.id == event.id) it.copy(consult = false) else it })

internal fun Care.consultationDescription(separator: String = " · ") = buildList {
    if (kind == Kind.BREAST && segments.isNotEmpty()) {
        add(segments.map { it.side }.distinct().joinToString(" y "))
    } else add(detail)
    if (kind.hasVolume) ml?.let { add("$it ml") }
    if (duration > 0) add(elapsed(duration))
    if (color.isNotBlank()) add("Color $color")
    if (consistency.isNotBlank()) add("Consistencia $consistency")
}.joinToString(separator)

fun CarePeriod.report(mode: ReportDetail, profile: Profile?, selected: Set<String>,
                      checks: List<GrowthCheck> = emptyList()): ConsultationReport {
    val growth = growthRows(checks)
    require(records.isNotEmpty() || growth.isNotEmpty())
    val identity = profile?.let {
        listOfNotNull(it.name.trim().takeIf(String::isNotEmpty), it.birth.takeIf(String::isNotEmpty)?.let { birth ->
            "Nacimiento " + LocalDate.parse(birth).format(reportDate)
        }).joinToString("   ·   ").ifBlank { null }
    }
    val details = mutableListOf<ReportEntry>()
    val photos = mutableListOf<ReportPhoto>()
    for (event in records) {
        val start = Instant.ofEpochMilli(event.start).atZone(zone)
        val end = Instant.ofEpochMilli(event.end).atZone(zone)
        val date = start.toLocalDate()
        val time = start.format(clock)
        event.photoId?.takeIf { it in selected }?.let {
            photos.add(ReportPhoto(it, "${event.kind.title}   ·   ${date.format(reportDate)}   ·   $time"))
        }
        if (mode == ReportDetail.NONE || (mode == ReportDetail.MARKED && !event.consult)) continue
        val span = when {
            event.end == event.start -> time
            date == end.toLocalDate() -> "$time - ${end.format(clock)}"
            else -> "$time - ${end.format(reportDate)} ${end.format(clock)}"
        }
        details.add(ReportEntry(date, span, event.kind, event.consult,
            event.consultationDescription("   ·   "), event.note))
    }
    return ConsultationReport(start, end, identity, byDay.map { DailyCare(it.key, it.value) },
        records.size, mode, details, photos, growth)
}
