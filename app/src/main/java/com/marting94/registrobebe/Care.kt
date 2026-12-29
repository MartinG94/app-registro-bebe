package com.marting94.registrobebe

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.Serializable

enum class Kind(val title: String, val options: List<String>) {
    BREAST("Pecho", listOf("Izquierdo", "Derecho")),
    BOTTLE("Mamadera", listOf("Materna", "Fórmula")),
    PUMP("Extracción", listOf("Izquierdo", "Derecho", "Ambos")),
    DIAPER("Pañal", listOf("Pis", "Caca", "Ambos")),
    SLEEP("Sueño", listOf(NAP, NIGHT)),
    HEALTH("Temperatura y síntomas", emptyList()),
    MEDICINE("Medicación", listOf("Medicamento", "Suplemento")),
    VACCINE("Vacunación", emptyList()),
    OBSERVATION("Observación", emptyList()),
    QUESTION("Pregunta", emptyList());

    val isFeed get() = this == BREAST || this == BOTTLE
    val hasVolume get() = this == BOTTLE || this == PUMP
    val isPediatric get() = this == OBSERVATION || this == QUESTION
    val multiplePhotos get() = this == OBSERVATION || this == VACCINE || this == HEALTH
}

const val MINUTE = 60_000L
fun Long.local() = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())
fun Long.time() = local().format(DateTimeFormatter.ofPattern("HH:mm"))
fun Long.date() = local().toLocalDate()
fun Long.dayLabel(today: LocalDate) = date().dayLabel(today)
fun LocalDate.dayLabel(today: LocalDate) = when (val date = this) {
    today -> "Hoy"
    today.minusDays(1) -> "Ayer"
    today.plusDays(1) -> "Mañana"
    else -> date.format(DateTimeFormatter.ofPattern(if (date.year == today.year) "dd/MM" else "dd/MM/uuuu"))
}

fun elapsed(ms: Long): String {
    val minutes = ms.coerceAtLeast(0) / MINUTE
    return when {
        minutes == 0L -> "menos de 1 min"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0L -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

@Serializable
data class Segment(val side: String, val start: Long, val end: Long) {
    val duration get() = end - start
}

@Serializable
data class Care(
    val kind: Kind,
    val start: Long,
    val end: Long = start,
    val detail: String = "",
    val ml: Int? = null,
    val note: String = "",
    val color: String = "",
    val consistency: String = "",
    val segments: List<Segment> = emptyList(),
    val slot: Long? = null,
    val plannedFrom: Long? = null,
    val plannedTo: Long? = null,
    val id: String = UUID.randomUUID().toString(),
    val photoId: String? = null,
    val consult: Boolean = false,
    val milkStorage: MilkStorage? = null,
    val milkUsed: Map<String, Int> = emptyMap(),
    val additionalPhotos: List<String> = emptyList(),
    val answer: PediatricAnswer? = null,
    val dose: Dose? = null,
    val vaccine: Vaccination? = null,
    val health: HealthReading? = null
) {
    // The first photo keeps its original key so existing diary rows need no migration.
    val photoIds get() = if (additionalPhotos.isEmpty()) listOfNotNull(photoId) else listOfNotNull(photoId) + additionalPhotos
    fun withPhotos(ids: List<String>) = copy(photoId = ids.firstOrNull(), additionalPhotos = ids.drop(1))

    val duration get() = if (segments.isEmpty()) end - start else segments.sumOf { it.duration }
    val lastSide get() = segments.lastOrNull()?.side ?: detail

    fun error(now: Long): String? = when {
        end < start -> "El fin debe ser igual o posterior al inicio."
        end > now -> "Elegí una hora real que ya haya pasado."
        (kind == Kind.HEALTH) != (health != null) -> "Revisá el registro de temperatura y síntomas."
        health != null && (start < 0 || end != start || detail.isNotEmpty() ||
            slot != null || plannedFrom != null || plannedTo != null || ml != null || segments.isNotEmpty() ||
            milkStorage != null || milkUsed.isNotEmpty() || color.isNotEmpty() || consistency.isNotEmpty()) ->
            "Revisá los datos del control."
        (kind == Kind.VACCINE) != (vaccine != null) -> "Revisá el registro de vacunación."
        vaccine != null && (!vaccine.valid(start) || end != start || detail.isNotEmpty() ||
            slot != null || plannedFrom != null || plannedTo != null || ml != null || segments.isNotEmpty() ||
            milkStorage != null || milkUsed.isNotEmpty() || color.isNotEmpty() || consistency.isNotEmpty()) ->
            "Revisá el nombre y la fecha de la vacuna."
        (kind == Kind.MEDICINE) != (dose != null) -> "Revisá el registro de medicación."
        dose != null && (start < 0 || end != start || slot != null || plannedFrom != null || plannedTo != null ||
            ml != null || milkStorage != null || milkUsed.isNotEmpty() || segments.isNotEmpty() ||
            !dose.valid()) -> "Revisá el nombre, la dosis y el horario de la medicación."
        kind == Kind.SLEEP && end == start -> "El despertar tiene que ser posterior al inicio."
        kind == Kind.SLEEP && (start < 0 || slot != null || plannedFrom != null || plannedTo != null ||
            ml != null || milkStorage != null || milkUsed.isNotEmpty() || segments.isNotEmpty()) ->
            "Revisá los datos del sueño."
        answer != null && (answer.text.isBlank() || answer.at < start || answer.at > now) ->
            "Revisá el texto y la fecha de la respuesta."
        additionalPhotos.isNotEmpty() && (!kind.multiplePhotos || photoId == null ||
            photoIds.distinct().size != photoIds.size) -> "Revisá las fotos del registro."
        kind.isPediatric && (end != start || slot != null || ml != null || detail.isNotEmpty() ||
            segments.isNotEmpty() || milkStorage != null || milkUsed.isNotEmpty()) -> "Revisá los datos de la consulta."
        kind == Kind.OBSERVATION && note.isBlank() && photoId == null -> "Escribí una nota o agregá una foto."
        kind == Kind.QUESTION && note.isBlank() -> "Escribí la pregunta para el pediatra."
        kind == Kind.QUESTION && photoId != null -> "Para adjuntar una foto, creá una observación."
        health != null -> health.error()
        kind.options.isNotEmpty() && detail !in kind.options -> "Elegí una de las opciones para continuar."
        kind == Kind.BOTTLE && (ml == null || ml <= 0) -> "Ingresá la cantidad de leche en ml, mayor que cero."
        kind == Kind.PUMP && (ml == null || ml < 0) -> "Ingresá el volumen total extraído en ml."
        kind == Kind.BREAST && (segments.isEmpty() || segments.any {
            it.start < start || it.end > end || it.start > it.end || it.side !in kind.options
        } || segments.zipWithNext().any { (a, b) -> a.end > b.start }) ->
            "Revisá los tramos de pecho. Los horarios no pueden superponerse."
        else -> null
    }
}

@Serializable
data class NursingTimer(
    val start: Long,
    val side: String,
    val runningSince: Long? = start,
    val segments: List<Segment> = emptyList(),
    val slot: Slot? = null
) {
    fun activeTime(now: Long) = segments.sumOf { it.duration } + (runningSince?.let { now - it } ?: 0L)
    fun clock(now: Long): String {
        val seconds = activeTime(now).coerceAtLeast(0) / 1000
        return "%02d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60)
    }
    fun pause(now: Long): NursingTimer {
        val since = runningSince ?: return this
        return copy(runningSince = null, segments = segments + Segment(side, since, now.coerceAtLeast(since)))
    }
    fun resume(now: Long) = if (runningSince == null) copy(runningSince = now) else this
    fun change(now: Long) = pause(now).copy(
        side = Kind.BREAST.options.first { it != side }, runningSince = now
    )
    fun finish(now: Long): Care {
        val closed = pause(now).segments
        return Care(Kind.BREAST, start, closed.last().end, closed.last().side, segments = closed,
            slot = slot?.key, plannedFrom = slot?.from, plannedTo = slot?.to)
    }
}

@Serializable
data class Profile(
    val name: String = "",
    val birth: String = "",
    val minMinutes: Int = 150,
    val maxMinutes: Int = 180,
    val reminders: Boolean = false,
    val backupDays: Int = 0,
    val growthTable: GrowthTable? = null,
    val sleepNotice: Boolean = false,
    val features: Features = Features(),
    val home: HomeLayout = HomeLayout()
)

@Serializable
data class Journal(
    val firstSlot: Long,
    val events: List<Care> = emptyList(),
    val choices: Map<Long, Choice> = emptyMap(),
    val profile: Profile = Profile(),
    val timer: NursingTimer? = null,
    val existingMilk: List<ExistingMilk> = emptyList(),
    val growth: List<GrowthCheck> = emptyList(),
    val sleep: SleepTimer? = null,
    val treatments: List<Treatment> = emptyList(),
    val vaccinePlans: List<VaccinePlan> = emptyList(),
    val vaccineCard: List<String> = emptyList(),
    val professionals: List<Professional> = emptyList(),
    val appointments: List<Appointment> = emptyList()
) {
    // A journal snapshot never changes. copy() creates new lookups after an edit or deletion.
    val lastFeed: Care? by lazy { events.asSequence().filter { it.kind.isFeed }.maxByOrNull { it.end } }
    val lastBreast: Care? by lazy { events.asSequence().filter { it.kind == Kind.BREAST }.maxByOrNull { it.end } }

    fun today(date: LocalDate) = onDay(date, ZoneId.systemDefault())

    internal fun onDay(date: LocalDate, zone: ZoneId): List<Care> {
        val from = date.midnight(zone)
        val limit = date.plusDays(1).midnight(zone)
        val day = date.toEpochDay()
        return events.filter { event -> event.vaccine?.let { it.day == day } ?: (event.start in from until limit) }
    }

    fun byDay(zone: ZoneId = ZoneId.systemDefault()): Map<LocalDate, List<Care>> {
        // Nearby entries usually share a day. Reuse its real bounds, even across clock changes.
        var current: LocalDate? = null
        var from = 0L
        var limit = 0L
        return events.groupBy { event ->
            event.vaccine?.date ?: current?.takeIf { event.start in from until limit }
                ?: event.recordDate(zone).also { day ->
                    current = day
                    from = day.midnight(zone)
                    limit = day.plusDays(1).midnight(zone)
                }
        }
    }

    fun photoIds(): MutableSet<String> {
        val ids = vaccineCard.toMutableSet()
        for (event in events) {
            event.photoId?.let(ids::add)
            if (event.additionalPhotos.isNotEmpty()) ids.addAll(event.additionalPhotos)
        }
        return appointments.flatMapTo(ids) { it.photos }
    }
    fun attachmentIds() = appointments.flatMapTo(photoIds()) { visit -> visit.documents.map { it.id } }
    fun detachedPhotos(updated: Journal): Set<String> = photoIds() - updated.photoIds()
}
