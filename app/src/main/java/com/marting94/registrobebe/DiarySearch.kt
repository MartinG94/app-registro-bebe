package com.marting94.registrobebe

import java.io.Serializable
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

private const val GIVEN = "Administrada"
private const val SKIPPED = "Omitida"
private const val WET = "Con pis"
private const val DIRTY = "Con caca"
private const val APPLIED = "Aplicada"
private const val PLANNED = "Programada"

internal enum class ConsultationFilter(val label: String) {
    ALL("Todos"), PENDING("Pendientes"), ANSWERED("Con respuesta")
}

internal data class DiaryQuery(
    val text: String = "",
    val type: String = ALL_HISTORY,
    val detail: String? = null,
    val from: Long? = null,
    val to: Long? = null,
    val photos: Boolean = false,
    val consultation: ConsultationFilter = ConsultationFilter.ALL
) : Serializable {
    val consultationOnly get() = consultation != ConsultationFilter.ALL
    val active get() = text.isNotBlank() || type != ALL_HISTORY || from != null || to != null || photos || consultationOnly
    val validDates get() = from == null || to == null || from <= to
    val details get() = when (type) {
        Kind.DIAPER.title -> listOf(WET, DIRTY, "Ambos")
        Kind.MEDICINE.title -> listOf(GIVEN, SKIPPED)
        Kind.VACCINE.title -> listOf(APPLIED, PLANNED)
        PEDIATRIC_HISTORY -> listOf(Kind.OBSERVATION.title, Kind.QUESTION.title)
        AGENDA_HISTORY -> AppointmentType.entries.map { it.label }
        else -> Kind.entries.find { it.title == type }?.options.orEmpty()
    }

    fun select(label: String) = if (type == label) this else copy(type = label, detail = null)
    fun recent(days: Int, today: LocalDate) = copy(from = today.toEpochDay() - days + 1, to = today.toEpochDay())
    fun includes(day: Long) = (from == null || day >= from) && (to == null || day <= to)
    fun includes(label: String) = type == ALL_HISTORY || type == label

    fun matches(event: Care): Boolean {
        if (!includes(if (event.kind.isPediatric) PEDIATRIC_HISTORY else event.kind.title)) return false
        if (consultation == ConsultationFilter.PENDING && !event.consult) return false
        if (consultation == ConsultationFilter.ANSWERED && event.answer == null) return false
        if (photos && event.photoId == null && event.additionalPhotos.isEmpty()) return false
        if (detail == null) return true
        return when (event.kind) {
            Kind.OBSERVATION, Kind.QUESTION -> event.kind.title == detail
            Kind.MEDICINE -> event.dose?.skipped == (detail == SKIPPED)
            Kind.VACCINE -> detail == APPLIED
            Kind.BREAST -> event.segments.any { it.side == detail } ||
                (event.segments.isEmpty() && event.detail == detail)
            Kind.DIAPER -> when (detail) {
                WET -> event.detail == "Pis" || event.detail == "Ambos"
                DIRTY -> event.detail == "Caca" || event.detail == "Ambos"
                else -> event.detail == detail
            }
            else -> event.detail == detail
        }
    }
}

internal data class DiaryResults(
    val days: Map<LocalDate, List<Care>>,
    val visits: List<Appointment> = emptyList(),
    val growth: List<GrowthCheck> = emptyList(),
    val treatments: List<Treatment> = emptyList(),
    val movements: List<MilkMovement> = emptyList(),
    val plans: List<VaccinePlan> = emptyList(),
    val card: List<String> = emptyList()
) {
    val count = days.values.sumOf { it.size } + visits.size + growth.size + treatments.size +
        movements.size + plans.size + if (card.isEmpty()) 0 else 1
}

private val marks = Regex("\\p{M}+")
private val spaces = Regex("\\s+")

private fun String.searchText() = Normalizer.normalize(lowercase(Locale.ROOT), Normalizer.Form.NFD)
    .replace(marks, "").replace(',', '.')

private fun Care.searchText(zone: ZoneId) = listOfNotNull(
    kind.title, consultationDescription(zone = zone), bankLabel(), note, answer?.text,
    if (kind == Kind.DIAPER && detail == "Ambos") "pis caca" else null
).joinToString(" ").searchText()

// One in-memory index per journal snapshot. Opening the diary never reads photos or documents.
internal class DiarySearch(private val data: Journal, private val zone: ZoneId = ZoneId.systemDefault()) {
    private val allDays by lazy { data.byDay(zone) }
    private val text by lazy { data.events.associate { it.id to it.searchText(zone) } }
    private val movements by lazy { data.milkBank().movements() }

    private fun matchingDays(query: DiaryQuery, words: Array<String>): Map<LocalDate, List<Care>> {
        val days = linkedMapOf<LocalDate, MutableList<Care>>()
        for ((day, entries) in allDays) {
            if (!query.includes(day.toEpochDay())) continue
            for (event in entries) {
                if (!query.matches(event)) continue
                if (words.isNotEmpty()) {
                    val value = text.getValue(event.id)
                    if (!words.all(value::contains)) continue
                }
                days.getOrPut(day) { mutableListOf() }.add(event)
            }
        }
        return days
    }

    fun find(query: DiaryQuery): DiaryResults {
        if (!query.active) return DiaryResults(allDays)
        val words = query.text.searchText().split(spaces).filter(String::isNotEmpty).toTypedArray()
        fun matches(raw: String): Boolean {
            if (words.isEmpty()) return true
            val value = raw.searchText()
            return words.all(value::contains)
        }
        val days = matchingDays(query, words)
        if (query.consultationOnly) return DiaryResults(days)

        val visits = if (!query.includes(AGENDA_HISTORY)) emptyList() else data.appointments.filter { visit ->
            query.includes(visit.day) && (!query.photos || visit.photos.isNotEmpty()) &&
                (query.detail == null || query.detail == visit.type.label) &&
                matches(with(visit) {
                    listOfNotNull(AGENDA_HISTORY, title, type.label, status.label, professional?.label,
                        professional?.place, professional?.phone, place, note, order.note, result.note,
                        documents.joinToString(" ") { it.name }).joinToString(" ")
                })
        }.sortedWith(compareByDescending<Appointment> { it.day }.thenByDescending { it.minute })
        val vaccines = query.includes(Kind.VACCINE.title)
        val card = if (vaccines && query.detail == null && query.from == null && query.to == null &&
            matches("Carnet de vacunación")) data.vaccineCard else emptyList()
        if (query.photos) return DiaryResults(days, visits, card = card)

        val plans = if (!vaccines || query.detail == APPLIED) emptyList() else data.vaccinePlans.filter {
            query.includes(it.day) && matches("Vacunación programada ${it.title} ${it.place} ${it.note}")
        }.sortedBy { it.day }
        val growth = if (!query.includes(GROWTH_HISTORY)) emptyList() else data.growth.filter {
            query.includes(it.day) && matches(listOfNotNull(GROWTH_HISTORY, it.summary(),
                it.grams?.let { grams -> "Peso ${kilos(grams)}" }, it.posture?.label).joinToString(" "))
        }.sortedByDescending { it.day }
        val treatments = if (!query.includes(TREATMENT_HISTORY)) emptyList() else data.treatments.filter {
            query.includes(it.startDay) && matches("Tratamiento ${it.type} ${it.name} ${it.dose} ${it.instructions}")
        }
        val milk = if (!query.includes(MILK_HISTORY) || movements.isEmpty()) emptyList() else {
            // A bottle or extraction already present in the results counts only once in All.
            val shown = days.values.asSequence().flatten().map { it.id }.toHashSet()
            movements.filter { move ->
                val source = move.bottle ?: move.item.pump?.takeIf { move.delta > 0 }
                val day = Instant.ofEpochMilli(move.at).atZone(zone).toLocalDate()
                source?.id !in shown && query.includes(day.toEpochDay()) &&
                    matches("Banco de leche ${move.title} ${move.item.name} ${move.delta} ml ${move.note}")
            }
        }
        return DiaryResults(days, visits, growth, treatments, milk, plans, card)
    }
}
