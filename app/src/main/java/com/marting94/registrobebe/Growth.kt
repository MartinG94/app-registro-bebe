package com.marting94.registrobebe

import java.time.LocalDate
import java.time.Period
import java.util.Locale
import kotlin.math.abs
import kotlinx.serialization.Serializable

enum class GrowthTable(val label: String, val file: String) { GIRLS("Niña", "girls"), BOYS("Niño", "boys") }
enum class Posture(val label: String) { LYING("Acostado"), STANDING("De pie") }

// A check is identified by its local calendar day, independent of travel and time zone changes.
@Serializable
data class GrowthCheck(
    val day: Long,
    val grams: Int? = null,
    val heightMm: Int? = null,
    val headMm: Int? = null,
    val posture: Posture? = null
) {
    val date get() = LocalDate.ofEpochDay(day)

    internal fun error(): String? = when {
        day !in 0L..LocalDate.of(9999, 12, 31).toEpochDay() -> "Revisá la fecha del control."
        grams == null && heightMm == null && headMm == null -> "Ingresá al menos una medida."
        grams != null && grams !in 1..999999 -> "Ingresá el peso en gramos enteros, por ejemplo 3250."
        heightMm != null && heightMm !in 1..9999 -> "Revisá la talla en centímetros."
        headMm != null && headMm !in 1..9999 -> "Revisá el perímetro en centímetros."
        heightMm == null && posture != null -> "Falta la talla medida."
        else -> null
    }

    internal fun summary() = GrowthMetric.entries.mapNotNull { metric ->
        metric.value(this)?.let {
            if (metric == GrowthMetric.WEIGHT) metric.format(it) else "${metric.short} ${metric.format(it)}"
        }
    }.joinToString(" · ")
}

internal fun kilos(grams: Int) = String.format(Locale.ROOT, "%d,%03d kg", grams / 1000, grams % 1000)
internal fun cmInput(mm: Int) = if (mm % 10 == 0) "${mm / 10}" else "${mm / 10},${mm % 10}"
internal fun parseGrams(input: String): Int? =
    input.trim().takeIf { it.matches(Regex("[0-9]{1,6}")) }?.toInt()?.takeIf { it > 0 }

internal fun parseMm(input: String): Int? {
    val value = input.trim().replace(',', '.')
    if (!value.matches(Regex("[0-9]{1,3}([.][0-9])?"))) return null
    val mm = value.substringBefore('.').toInt() * 10 + value.substringAfter('.', "0").toInt()
    return mm.takeIf { it > 0 }
}

internal enum class GrowthMetric(val short: String, val title: String, val code: String, val scale: Int) {
    WEIGHT("Peso", "Peso", "wfa", 1000),
    HEIGHT("Talla", "Talla", "lhfa", 10),
    HEAD("Perímetro", "Perímetro cefálico", "hcfa", 10);

    fun value(check: GrowthCheck) = when (this) {
        WEIGHT -> check.grams
        HEIGHT -> check.heightMm
        HEAD -> check.headMm
    }

    fun format(value: Int) = if (this == WEIGHT) "$value g" else "${cmInput(value)} cm"
    fun variation(delta: Int) = (when { delta > 0 -> "+"; delta < 0 -> "−"; else -> "" }) + format(abs(delta))
}

internal val Profile.birthDate: LocalDate? get() = birth.takeIf { it.isNotEmpty() }?.let(LocalDate::parse)

internal fun Journal.growthError(): String? {
    val born = profile.birthDate
    if (profile.growthTable != null && born == null) return "Elegí la fecha de nacimiento para usar las curvas."
    val days = mutableSetOf<Long>()
    for (check in growth) {
        check.error()?.let { return it }
        if (born != null && check.date < born) return "Hay un control del ${check.date.format(reportDate)} anterior al nacimiento. Revisá las fechas."
        if (!days.add(check.day)) return "Ya hay un control en esa fecha. Editalo desde el historial para agregar medidas."
    }
    return null
}

internal fun Journal.withCheck(check: GrowthCheck, editDay: Long?, atBirth: Boolean): Journal {
    val updated = if (atBirth && profile.birth.isEmpty()) profile.copy(birth = check.date.toString()) else profile
    return copy(profile = updated, growth = (growth.filterNot { it.day == editDay } + check).sortedBy { it.day })
}

internal fun GrowthCheck.ageLabel(profile: Profile): String? {
    val birth = profile.birthDate ?: return null
    val age = Period.between(birth, date)
    return when {
        age.isZero -> "Al nacer"
        age.years > 0 -> listOfNotNull(if (age.years == 1) "1 año" else "${age.years} años",
            if (age.months > 0) "${age.months} m" else null).joinToString(" ")
        age.months > 0 -> listOfNotNull(if (age.months == 1) "1 mes" else "${age.months} meses",
            if (age.days > 0) "${age.days} d" else null).joinToString(" ")
        age.days == 1 -> "1 día"
        else -> "${age.days} días"
    }
}

internal data class GrowthPoint(val check: GrowthCheck, val value: Int, val delta: Int?)

internal fun List<GrowthCheck>.series(metric: GrowthMetric): List<GrowthPoint> {
    var previous: Int? = null
    return sortedBy { it.day }.mapNotNull { check ->
        val value = metric.value(check) ?: return@mapNotNull null
        val point = GrowthPoint(check, value, previous?.let { value - it })
        previous = value
        point
    }
}
