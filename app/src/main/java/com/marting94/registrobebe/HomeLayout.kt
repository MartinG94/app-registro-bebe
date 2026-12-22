package com.marting94.registrobebe

import kotlinx.serialization.Serializable

enum class HomeAction(val title: String, val feature: Feature?, val kind: Kind? = null) {
    BREAST("Pecho", Feature.BREAST, Kind.BREAST),
    BOTTLE("Mamadera", Feature.BOTTLE, Kind.BOTTLE),
    PUMP("Extracción", Feature.PUMP, Kind.PUMP),
    DIAPER("Pañal", Feature.DIAPER, Kind.DIAPER),
    SLEEP("Sueño", Feature.SLEEP, Kind.SLEEP),
    HEALTH("Temperatura y síntomas", Feature.HEALTH, Kind.HEALTH),
    MEDICINE("Medicación", Feature.MEDICINE, Kind.MEDICINE),
    VACCINE("Vacunación", Feature.VACCINE, Kind.VACCINE),
    AGENDA("Agenda médica", Feature.AGENDA),
    GROWTH("Peso y crecimiento", Feature.GROWTH),
    MILK_BANK("Banco de leche", Feature.MILK_BANK),
    CONSULTATION("Consulta pediátrica", Feature.CONSULTATION),
    OBSERVATION("Observación", Feature.CONSULTATION, Kind.OBSERVATION),
    QUESTION("Pregunta", Feature.CONSULTATION, Kind.QUESTION),
    HANDS_FREE("Manos libres", Feature.HANDS_FREE),
    PLAN("Plan de tomas", Feature.PLAN),
    HISTORY("Diario", null),
    CALENDAR("Calendario", Feature.CALENDAR),
    STATISTICS("Estadísticas", Feature.STATISTICS),
    REPORT("Informe PDF", Feature.REPORT);

    fun available(features: Features) = when (feature) {
        Feature.PLAN -> features.plan
        Feature.HANDS_FREE -> features.handsFree
        null -> true
        else -> feature in features
    }
}

enum class HomeSection {
    FEEDING, REGISTER, SLEEP, AGENDA, HEALTH, MEDICINE, VACCINE, MILK_BANK, CONSULTATION,
    GROWTH, REPORT, SUMMARY, RECENT;

    fun available(features: Features) = when (this) {
        FEEDING -> features.feeds
        REGISTER -> true
        SLEEP -> Feature.SLEEP in features
        AGENDA -> Feature.AGENDA in features
        HEALTH -> Feature.HEALTH in features
        MEDICINE -> Feature.MEDICINE in features
        VACCINE -> Feature.VACCINE in features
        MILK_BANK -> Feature.MILK_BANK in features
        CONSULTATION -> Feature.CONSULTATION in features
        GROWTH -> Feature.GROWTH in features && !features.statistics
        REPORT -> features.report && Feature.CONSULTATION !in features && !features.statistics
        SUMMARY -> features.actions.isNotEmpty()
        RECENT -> features.recent
    }
}

internal const val MAX_FAVORITES = 4

@Serializable
data class HomeLayout(
    val order: List<HomeSection> = HomeSection.entries.toList(),
    val hidden: Set<HomeSection> = emptySet(),
    val favorites: List<HomeAction> = listOf(HomeAction.BREAST, HomeAction.BOTTLE, HomeAction.PUMP, HomeAction.DIAPER)
) {
    // Newly introduced sections follow the saved ones. Disabled features retain their position.
    private fun allSections() = (order + HomeSection.entries).distinct()

    fun sections(features: Features) = allSections().filter { it.available(features) }

    fun shortcuts(features: Features) = favorites.distinct().filter { it.available(features) }.take(MAX_FAVORITES)

    fun moreActions(features: Features): List<HomeAction> {
        val visible = if (HomeSection.REGISTER in hidden) emptyList() else shortcuts(features)
        return HomeAction.entries.filter { it.available(features) && it !in visible }
    }

    fun swapSections(first: HomeSection, second: HomeSection) = copy(order = allSections().swap(first, second))

    fun swapFavorites(first: HomeAction, second: HomeAction) = copy(favorites = favorites.swap(first, second))

    fun addFavorite(action: HomeAction, features: Features): HomeLayout {
        if (!action.available(features) || action in favorites || shortcuts(features).size >= MAX_FAVORITES) return this
        // Reuse a disabled slot only when the user needs it for another shortcut.
        val keep = if (favorites.size < MAX_FAVORITES) favorites else favorites - favorites.last { !it.available(features) }
        return copy(favorites = keep + action)
    }

    fun valid() = order.distinct().size == order.size && favorites.distinct().size == favorites.size &&
        favorites.size <= MAX_FAVORITES
}

private fun <T> List<T>.swap(first: T, second: T) = map {
    when (it) {
        first -> second
        second -> first
        else -> it
    }
}

internal fun Journal.homeSections() = profile.home.sections(features).filter {
    it !in profile.home.hidden && when (it) {
        HomeSection.SLEEP -> sleep == null
        HomeSection.RECENT -> events.isNotEmpty() || features.hasEvents
        else -> true
    }
}

internal fun Journal.withHome(layout: HomeLayout) = copy(profile = profile.copy(home = layout))
