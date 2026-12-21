package com.marting94.registrobebe

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable

@Serializable
data class PediatricAnswer(val text: String, val at: Long)

internal fun Care.answered(text: String, at: Long) =
    copy(consult = false, answer = PediatricAnswer(text.trim(), at))

internal fun Journal.consultations(pending: Boolean): List<Care> =
    if (pending) events.filter { it.consult }
    else events.filter { !it.consult && (it.kind.isPediatric || it.answer != null) }
        .sortedByDescending { it.answer?.at ?: it.start }

enum class ReportDetail(val title: String) { MARKED("Marcados"), ALL("Todos"), NONE("Sin detalle") }

data class ReportEntry(val date: LocalDate, val time: String, val kind: Kind, val marked: Boolean,
                       val description: String, val note: String, val answer: String? = null,
                       val temperature: TemperatureSample? = null)

data class ReportPhoto(val id: String, val title: String, val moment: String) {
    val caption get() = "$title   ·   $moment"
}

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
    val growth: List<ReportGrowth> = emptyList(),
    val sleep: SleepSummary? = null
) {
    val totals = days.fold(CareTotals()) { sum, day -> sum + day.totals }
    val dayCount = end.toEpochDay() - start.toEpochDay() + 1
    val filename = "RegistroBebe-$start-$end.pdf"
}

internal val reportDate = DateTimeFormatter.ofPattern("dd/MM/uuuu")
private val clock = DateTimeFormatter.ofPattern("HH:mm")

// Changing a question or answer must not reapply a feeding choice or undo a skipped slot.
internal fun Journal.updateConsultation(event: Care): Journal =
    copy(events = events.map { if (it.id == event.id) it.copy(consult = event.consult, answer = event.answer) else it })

fun Journal.unmark(event: Care): Journal = updateConsultation(event.copy(consult = false))

internal fun Care.consultationDescription(separator: String = " · ", zone: ZoneId = ZoneId.systemDefault()) = vaccine?.let {
    listOf(it.name, it.description(separator)).filter(String::isNotBlank).joinToString(separator)
} ?: health?.description(separator) ?: dose?.let {
    "$detail · ${it.name} · ${it.description(zone)}"
} ?: buildList {
    if (kind == Kind.BREAST && segments.isNotEmpty()) {
        add(segments.map { it.side }.distinct().joinToString(" y "))
    } else add(detail)
    if (kind.hasVolume) ml?.let { add("$it ml") }
    if (duration > 0) add(elapsed(duration))
    if (color.isNotBlank()) add("Color $color")
    if (consistency.isNotBlank()) add("Consistencia $consistency")
}.joinToString(separator)

internal fun CarePeriod.photoOptions(card: List<String> = emptyList()): List<ReportPhoto> =
    (records + pediatric + sleeps + medication + vaccinations + health).filter { it.photoId != null }.sortedByDescending { it.start }.flatMap { event ->
        val start = Instant.ofEpochMilli(event.start).atZone(zone)
        val ids = event.photoIds
        ids.mapIndexed { index, id ->
            val number = if (ids.size > 1) " (${index + 1}/${ids.size})" else ""
            ReportPhoto(id, "${event.kind.title}$number", event.vaccine?.date?.format(reportDate)
                ?: "${start.format(reportDate)} · ${start.format(clock)}")
        }
    } + card.mapIndexed { index, id -> ReportPhoto(id, "Carnet de vacunación", "Foto ${index + 1} del álbum") }

fun CarePeriod.report(mode: ReportDetail, profile: Profile?, selected: Set<String>,
                      checks: List<GrowthCheck> = emptyList(), includePediatric: Boolean = false,
                      includeAnswers: Boolean = false, includeSleep: Boolean = false,
                      includeMedication: Boolean = false, includeVaccines: Boolean = false,
                      vaccineCard: List<String> = emptyList(), includeHealth: Boolean = false): ConsultationReport {
    val growth = growthRows(checks)
    val notes = if (includePediatric) pediatric else emptyList()
    val photos = photoOptions(vaccineCard).filter { it.id in selected }
    val sleep = sleepSummary.takeIf { includeSleep && it.days.isNotEmpty() }
    val doses = if (includeMedication) medication else emptyList()
    val vaccines = if (includeVaccines) vaccinations else emptyList()
    val controls = if (includeHealth) health else emptyList()
    // A link must not reveal a medication or vaccination excluded from this report.
    val targets = (doses + vaccines).filter { it.healthTarget }.associateBy { it.id }
    require(records.isNotEmpty() || growth.isNotEmpty() || notes.isNotEmpty() || photos.isNotEmpty() ||
        sleep != null || doses.isNotEmpty() || vaccines.isNotEmpty() || controls.isNotEmpty())
    val identity = profile?.let {
        listOfNotNull(it.name.trim().takeIf(String::isNotEmpty), it.birth.takeIf(String::isNotEmpty)?.let { birth ->
            "Nacimiento " + LocalDate.parse(birth).format(reportDate)
        }).joinToString("   ·   ").ifBlank { null }
    }
    val details = mutableListOf<ReportEntry>()
    val careDetails = (records + (if (includeSleep) sleeps else emptyList())).filter { mode.includes(it) }
    for (event in careDetails + notes + doses + vaccines + controls) {
        val start = Instant.ofEpochMilli(event.start).atZone(zone)
        val end = Instant.ofEpochMilli(event.end).atZone(zone)
        val date = event.recordDate(zone)
        val time = start.format(clock)
        val span = when {
            event.vaccine != null -> "Aplicada"
            event.end == event.start -> time
            date == end.toLocalDate() -> "$time - ${end.format(clock)}"
            else -> "$time - ${end.format(reportDate)} ${end.format(clock)}"
        }
        val answer = event.answer?.takeIf { includeAnswers }?.let {
            val answered = Instant.ofEpochMilli(it.at).atZone(zone)
            "Respuesta del ${answered.format(reportDate)} · ${answered.format(clock)}\n${it.text}"
        }
        val description = if (!event.kind.isPediatric) event.consultationDescription("   ·   ", zone) else buildList {
            add(if (event.consult) "Pendiente" else "Consultada")
            val count = event.photoIds.count { it in selected }
            if (count > 0) add(if (count == 1) "1 foto adjunta" else "$count fotos adjuntas")
        }.joinToString(" · ")
        val linked = event.health?.linkedId?.let(targets::get)
        val detail = if (linked == null) description else "$description\nVínculo · ${linked.healthTargetLabel(zone)}"
        details.add(ReportEntry(date, span, event.kind, event.consult, detail, event.note, answer, event.temperatureSample()))
    }
    return ConsultationReport(start, end, identity, byDay.map { DailyCare(it.key, it.value) },
        records.size, mode, details, photos, growth, sleep)
}

internal fun ReportDetail.includes(care: Care) = this == ReportDetail.ALL ||
    (this == ReportDetail.MARKED && care.consult)
