package com.marting94.registrobebe

import kotlinx.serialization.Serializable

enum class Feature {
    BREAST, BOTTLE, PUMP, DIAPER, SLEEP, HEALTH, MEDICINE, VACCINE, GROWTH, AGENDA,
    PLAN, HANDS_FREE, MILK_BANK, CONSULTATION, REPORT, RECENT, CALENDAR, STATISTICS
}

// Only exclusions are stored. An older diary and newly added features start visible.
@Serializable
data class Features(val hidden: Set<Feature> = emptySet()) {
    operator fun contains(feature: Feature) = feature !in hidden
    fun shows(kind: Kind) = when (kind) {
        Kind.BREAST -> Feature.BREAST in this
        Kind.BOTTLE -> Feature.BOTTLE in this
        Kind.PUMP -> Feature.PUMP in this
        Kind.DIAPER -> Feature.DIAPER in this
        Kind.SLEEP -> Feature.SLEEP in this
        Kind.HEALTH -> Feature.HEALTH in this
        Kind.MEDICINE -> Feature.MEDICINE in this
        Kind.VACCINE -> Feature.VACCINE in this
        Kind.QUESTION, Kind.OBSERVATION -> Feature.CONSULTATION in this
    }

    val feeds get() = Feature.BREAST in this || Feature.BOTTLE in this
    val plan get() = Feature.PLAN in this && feeds
    val handsFree get() = Feature.HANDS_FREE in this && Feature.BREAST in this
    val actions get() = listOf(Kind.BREAST, Kind.BOTTLE, Kind.PUMP, Kind.DIAPER).filter(::shows)
    val hasEvents get() = Kind.entries.any(::shows)
    val recent get() = Feature.RECENT in this
    val calendar get() = Feature.CALENDAR in this
    val statistics get() = Feature.STATISTICS in this
    val report get() = Feature.REPORT in this

    fun feedChoice(choice: Kind?): Kind? = when {
        !feeds -> null
        Feature.BREAST !in this -> Kind.BOTTLE
        Feature.BOTTLE !in this -> Kind.BREAST
        else -> choice
    }
}

val Journal.features get() = profile.features

// A hidden category stays searchable as long as it has records.
internal fun Journal.historyKinds(): Set<Kind> {
    val recorded = events.mapTo(mutableSetOf()) { it.kind }
    return Kind.entries.filterTo(mutableSetOf()) { features.shows(it) || it in recorded }
}

internal const val GROWTH_HISTORY = "Crecimiento"
internal const val AGENDA_HISTORY = "Agenda médica"
internal const val TREATMENT_HISTORY = "Tratamientos"
internal const val MILK_HISTORY = "Movimientos de leche"

val Journal.historyFilters: List<String> get() {
    val kinds = historyKinds()
    return buildList {
        add("Todos")
        addAll(kinds.filterNot { it.isPediatric }.map { it.title })
        if (kinds.any { it.isPediatric }) add("Pediatría")
        if (appointments.isNotEmpty() || professionals.isNotEmpty()) add(AGENDA_HISTORY)
        // These records live outside the event list. Keep a way to consult them without
        // re-enabling their creation screens.
        if (Feature.GROWTH !in features && growth.isNotEmpty()) add(GROWTH_HISTORY)
        if (Feature.MEDICINE !in features && treatments.isNotEmpty()) add(TREATMENT_HISTORY)
        if (Feature.VACCINE !in features && Kind.VACCINE !in kinds &&
            (vaccineCard.isNotEmpty() || vaccinePlans.isNotEmpty())) add(Kind.VACCINE.title)
        if (Feature.MILK_BANK !in features && (existingMilk.isNotEmpty() || events.any { it.milkStorage != null })) {
            add(MILK_HISTORY)
        }
    }
}

internal fun Journal.historyMetrics(): List<Metric> {
    val kinds = historyKinds()
    return Metric.entries.filter {
        when (it) {
            Metric.FEEDS, Metric.GAP -> kinds.any { kind -> kind.isFeed }
            Metric.BREAST -> Kind.BREAST in kinds
            Metric.BOTTLES, Metric.DRUNK -> Kind.BOTTLE in kinds
            Metric.PUMPS, Metric.EXPRESSED -> Kind.PUMP in kinds
            Metric.DIAPERS, Metric.WET, Metric.DIRTY -> Kind.DIAPER in kinds
        }
    }
}

fun Journal.withFeatures(features: Features) = copy(profile = profile.copy(features = features))
