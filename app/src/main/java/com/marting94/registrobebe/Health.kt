package com.marting94.registrobebe

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable

internal val measurementSites = listOf("Axila", "Frente", "Oído", "Boca", "Recto", "Otro")
internal val commonSymptoms = listOf("Tos", "Mocos", "Vómitos", "Diarrea", "Sarpullido", "Decaimiento", "Irritabilidad")

// Store hundredths of a degree so editing or exporting never rounds a thermometer reading.
private val temperatureInput = Regex("""([1-9][0-9])(?:[.,]([0-9]{1,2}))?""")

internal fun parseTemperature(text: String): Int? {
    val match = temperatureInput.matchEntire(text.trim()) ?: return null
    return match.groupValues[1].toInt() * 100 + match.groupValues[2].padEnd(2, '0').toInt()
}

internal fun temperatureText(hundredths: Int): String {
    val decimal = (hundredths % 100).toString().padStart(2, '0').removeSuffix("0")
    return "${hundredths / 100},$decimal"
}

data class TemperatureSample(val time: Long, val hundredths: Int)

internal fun Care.temperatureSample(): TemperatureSample? =
    health?.hundredths?.let { TemperatureSample(start, it) }

// Screen and PDF share the same time scale. Repeated times and equal values stay aligned.
internal class TemperatureScale(private val samples: List<TemperatureSample>) {
    val min = samples.minOf { it.hundredths }
    val max = samples.maxOf { it.hundredths }
    private val start = samples.first().time
    val duration = samples.last().time - start

    fun x(i: Int) = if (duration == 0L) 0.5f else (samples[i].time - start).toFloat() / duration
    fun y(i: Int) = if (max == min) 0.5f else (max - samples[i].hundredths).toFloat() / (max - min)
}

@Serializable
data class HealthReading(
    val hundredths: Int? = null,
    val site: String = "",
    val symptoms: List<String> = emptyList(),
    val otherSymptoms: String = "",
    val linkedId: String? = null
) {
    val temperatureLabel get() = hundredths?.let { "${temperatureText(it)} °C" }
    val symptomLabel get() = (symptoms + otherSymptoms.trim()).filter { it.isNotBlank() }.joinToString(", ")
    val title get() = temperatureLabel ?: "Síntomas"
    val detail get() = listOf(site, symptomLabel).filter { it.isNotBlank() }.joinToString(" · ")

    fun description(separator: String = " · ") = listOfNotNull(temperatureLabel, site, symptomLabel)
        .filter { it.isNotBlank() }.joinToString(separator)

    internal fun error(): String? = when {
        hundredths == null && symptoms.isEmpty() && otherSymptoms.isBlank() ->
            "Ingresá la temperatura o anotá al menos un síntoma."
        hundredths != null && hundredths !in 1000..9999 -> "Revisá la temperatura en °C."
        site.isNotEmpty() && (hundredths == null || site !in measurementSites) -> "Revisá el lugar de medición."
        symptoms.any { it !in commonSymptoms } || symptoms.distinct().size != symptoms.size -> "Revisá los síntomas."
        linkedId != null && linkedId.isBlank() -> "Revisá el vínculo con la dosis o vacuna."
        else -> null
    }
}

// A planned vaccine or a skipped dose cannot be selected as an actual administration.
internal val Care.healthTarget get() = (kind == Kind.MEDICINE && dose?.skipped == false) ||
    (kind == Kind.VACCINE && vaccine != null)

internal fun Care.healthTargetLabel(zone: ZoneId = ZoneId.systemDefault()): String {
    val date = recordDate(zone).format(reportDate)
    return when {
        vaccine != null -> listOf("Vacuna", vaccine.name, vaccine.dose, date)
            .filter { it.isNotBlank() }.joinToString(" · ")
        dose != null && !dose.skipped -> {
            val hour = Instant.ofEpochMilli(start).atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"))
            "${dose.name} · ${dose.amount} · $date · $hour"
        }
        else -> error("Se necesita una dosis administrada o una vacuna aplicada.")
    }
}

internal fun Journal.healthError(now: Long = Long.MAX_VALUE): String? {
    val targets by lazy { events.filter { it.healthTarget }.mapTo(hashSetOf()) { it.id } }
    for (event in events) {
        if (event.health == null && event.kind != Kind.HEALTH) continue
        event.error(now)?.let { return it }
        val id = event.health?.linkedId ?: continue
        if (id !in targets) return "La dosis o vacuna vinculada ya no está disponible. Revisá el vínculo."
    }
    return null
}

internal fun Journal.linkedReadings(id: String) = events.filter { it.health?.linkedId == id }

// Apply the unlink and the change to its target in one journal transaction.
internal fun Journal.unlinkReadings(id: String) = copy(events = events.map { event ->
    if (event.health?.linkedId == id) event.copy(health = event.health.copy(linkedId = null)) else event
})

internal fun Journal.removeHealthTarget(event: Care) = copy(events = events - event).unlinkReadings(event.id)

internal fun Journal.recordDose(event: Care): Journal {
    val next = record(event)
    return if (event.dose?.skipped == true) next.unlinkReadings(event.id) else next
}

internal data class HealthPeriod(
    val timeline: Map<LocalDate, List<Care>>,
    val readings: List<Care>
) {
    val temperatures = readings.filter { it.health?.hundredths != null }.sortedBy { it.start }
}

internal fun Journal.healthPeriod(
    from: LocalDate?, through: LocalDate, showContext: Boolean, zone: ZoneId = ZoneId.systemDefault()
): HealthPeriod {
    val days = events.asSequence().filter { it.health != null || (showContext && it.healthTarget) }
        .groupBy { it.recordDate(zone) }
        .filterKeys { (from == null || it >= from) && it <= through }
        .toSortedMap(reverseOrder())
        .mapValues { (_, values) ->
            // The card gives the date, not a precise time. Show those entries after the timed rows.
            values.sortedWith(compareBy<Care> { it.vaccine != null }.thenByDescending { it.start })
        }
    return HealthPeriod(days, days.values.flatten().filter { it.health != null })
}
