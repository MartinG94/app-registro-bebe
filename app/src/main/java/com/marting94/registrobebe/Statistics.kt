package com.marting94.registrobebe

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToLong

enum class Metric(val title: String) {
    FEEDS("Tomas"), BREAST("Pecho"), BOTTLES("Mamaderas"), DRUNK("Leche tomada"),
    GAP("Intervalo medio"), PUMPS("Extracciones"), EXPRESSED("Leche extraída"),
    DIAPERS("Pañales"), WET("Con pis"), DIRTY("Con caca");

    fun format(value: Long?): String = when {
        value == null -> "—"
        this == DRUNK || this == EXPRESSED -> "$value ml"
        this != GAP -> value.toString()
        value == 0L -> "0 min"
        value < MINUTE -> "<1 min"
        else -> elapsed((value.toDouble() / MINUTE).roundToLong() * MINUTE)
    }

    fun comparison(current: Long?, previous: Long?): String {
        if (previous == null) return "Sin datos del período anterior"
        if (current == null) return "Período anterior · ${format(previous)}"
        // Subtract the same rounded minutes that appear in the table.
        fun displayed(value: Long) = if (this == GAP) (value.toDouble() / MINUTE).roundToLong() else value
        val delta = displayed(current) - displayed(previous)
        val change = when {
            this == GAP && minOf(current, previous) < MINUTE && current != previous -> return "Antes ${format(previous)}"
            delta == 0L -> "Sin cambios"
            else -> (if (delta > 0) "+" else "−") + format(abs(delta) * if (this == GAP) MINUTE else 1L)
        }
        return "Antes ${format(previous)}   ·   $change"
    }
}

data class CareTotals(
    val breast: Int = 0,
    val bottles: Int = 0,
    val drunkMl: Long = 0,
    val gapMs: Long = 0,
    val gaps: Int = 0,
    val pumps: Int = 0,
    val expressedMl: Long = 0,
    val diapers: Int = 0,
    val wet: Int = 0,
    val dirty: Int = 0
) {
    val feeds get() = breast + bottles
    val hasRecords get() = feeds + pumps + diapers > 0

    // A missing category is different from a measured zero (for example a 0 ml extraction).
    operator fun get(metric: Metric): Long? = when (metric) {
        Metric.FEEDS -> feeds.toLong().takeIf { feeds > 0 }
        Metric.BREAST -> breast.toLong().takeIf { feeds > 0 }
        Metric.BOTTLES -> bottles.toLong().takeIf { feeds > 0 }
        Metric.DRUNK -> drunkMl.takeIf { bottles > 0 }
        Metric.GAP -> if (gaps > 0) gapMs / gaps else null
        Metric.PUMPS -> pumps.toLong().takeIf { pumps > 0 }
        Metric.EXPRESSED -> expressedMl.takeIf { pumps > 0 }
        Metric.DIAPERS -> diapers.toLong().takeIf { diapers > 0 }
        Metric.WET -> wet.toLong().takeIf { diapers > 0 }
        Metric.DIRTY -> dirty.toLong().takeIf { diapers > 0 }
    }

    operator fun plus(other: CareTotals) = CareTotals(
        breast + other.breast, bottles + other.bottles, drunkMl + other.drunkMl,
        gapMs + other.gapMs, gaps + other.gaps, pumps + other.pumps,
        expressedMl + other.expressedMl, diapers + other.diapers, wet + other.wet, dirty + other.dirty
    )
}

data class DailyCare(val date: LocalDate, val totals: CareTotals)

class StatsPeriod(val days: List<DailyCare>) {
    val start = days.first().date
    val end = days.last().date
    val recordedDays = days.count { it.totals.hasRecords }
    val totals = days.fold(CareTotals()) { sum, day -> sum + day.totals }
}

data class Statistics(val current: StatsPeriod, val previous: StatsPeriod)

val periodLengths = listOf(7, 15, 30)

fun Journal.statistics(end: LocalDate, days: Int, zone: ZoneId = ZoneId.systemDefault()): Statistics {
    require(days in periodLengths)
    val start = end.plusDays(1L - days * 2L)
    val byDay = collectPeriod(start, end, zone, includeReport = false).byDay
    val series = List(days * 2) { index ->
        val date = start.plusDays(index.toLong())
        DailyCare(date, byDay[date] ?: CareTotals())
    }
    return Statistics(StatsPeriod(series.takeLast(days)), StatsPeriod(series.take(days)))
}

// Reports and statistics share the same day boundaries and interval calculation.
data class CarePeriod(val start: LocalDate, val end: LocalDate, val records: List<Care>,
                      val byDay: Map<LocalDate, CareTotals>, val zone: ZoneId,
                      val pediatric: List<Care> = emptyList(),
                      val sleeps: List<Care> = emptyList(),
                      val sleepSummary: SleepSummary = SleepSummary(emptyList(), 0),
                      val medication: List<Care> = emptyList(),
                      val vaccinations: List<Care> = emptyList(),
                      val health: List<Care> = emptyList())

fun Journal.carePeriod(start: LocalDate, end: LocalDate, zone: ZoneId = ZoneId.systemDefault()) =
    collectPeriod(start, end, zone, includeReport = true)

private fun Journal.collectPeriod(start: LocalDate, end: LocalDate, zone: ZoneId, includeReport: Boolean): CarePeriod {
    require(!start.isAfter(end))
    val from = start.atStartOfDay(zone).toInstant().toEpochMilli()
    val endExclusive = end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val totals = linkedMapOf<LocalDate, CareTotals>()
    // The first gap can start before the visible range. Attribute it to the second feed.
    var lastEnd = events.asSequence().filter { it.kind.isFeed && it.start < from }.maxOfOrNull { it.end }
    val (pediatric, care) = events.filter {
        it.kind != Kind.SLEEP && it.kind != Kind.VACCINE && it.start in from until endExclusive
    }
        .sortedWith(compareBy(Care::start, Care::end)).partition { it.kind.isPediatric }
    val (medication, other) = care.partition { it.kind == Kind.MEDICINE }
    val (health, period) = other.partition { it.kind == Kind.HEALTH }
    for (care in period) {
        val date = Instant.ofEpochMilli(care.start).atZone(zone).toLocalDate()
        val contribution = when (care.kind) {
            Kind.BREAST, Kind.BOTTLE -> {
                val gap = lastEnd?.let { care.start - it }?.takeIf { it >= 0 }
                lastEnd = maxOf(lastEnd ?: care.end, care.end)
                CareTotals(
                    breast = if (care.kind == Kind.BREAST) 1 else 0,
                    bottles = if (care.kind == Kind.BOTTLE) 1 else 0,
                    drunkMl = if (care.kind == Kind.BOTTLE) care.ml?.toLong() ?: 0L else 0L,
                    gapMs = gap ?: 0L, gaps = if (gap != null) 1 else 0
                )
            }
            Kind.PUMP -> CareTotals(pumps = 1, expressedMl = care.ml?.toLong() ?: 0L)
            Kind.OBSERVATION, Kind.QUESTION, Kind.SLEEP, Kind.MEDICINE, Kind.VACCINE, Kind.HEALTH -> continue
            Kind.DIAPER -> CareTotals(
                diapers = 1,
                wet = if (care.detail == "Pis" || care.detail == "Ambos") 1 else 0,
                dirty = if (care.detail == "Caca" || care.detail == "Ambos") 1 else 0
            )
        }
        totals[date] = (totals[date] ?: CareTotals()) + contribution
    }
    if (!includeReport) return CarePeriod(start, end, period, totals, zone)
    val vaccinations = events.filter { it.vaccine?.date?.let { date -> date in start..end } == true }
        .sortedBy { it.vaccine!!.day }
    val sleeps = events.filter { it.kind == Kind.SLEEP && it.start in from until endExclusive }
        .sortedBy { it.start }
    return CarePeriod(start, end, period, totals, zone, pediatric, sleeps, events.sleepSummary(start, end, zone),
        medication, vaccinations, health)
}
