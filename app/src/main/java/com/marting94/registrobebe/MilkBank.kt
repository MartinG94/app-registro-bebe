package com.marting94.registrobebe

import java.util.UUID
import kotlinx.serialization.Serializable

enum class MilkPlace(val title: String) {
    FRIDGE("Heladera"), FREEZER("Freezer");
    val other get() = if (this == FRIDGE) FREEZER else FRIDGE
}

// A container belongs to exactly one extraction or one manual opening balance.
@Serializable
data class MilkStorage(
    val initial: MilkPlace,
    val label: String = "",
    val changes: List<MilkChange> = emptyList()
) {
    val place get() = changes.lastOrNull { it.to != null }?.to ?: initial
}

@Serializable
data class MilkChange(val at: Long, val to: MilkPlace? = null, val discarded: Int = 0, val note: String = "")

@Serializable
data class ExistingMilk(val extractedAt: Long, val ml: Int, val storage: MilkStorage,
                        val id: String = UUID.randomUUID().toString())

internal data class MilkUse(val bottle: Care, val ml: Int)

internal data class MilkContainer(
    val id: String, val extractedAt: Long, val ml: Int, val storage: MilkStorage,
    val pump: Care?, val uses: List<MilkUse>
) {
    val used = uses.sumOf { it.ml.toLong() }
    val discarded = storage.changes.sumOf { it.discarded.toLong() }
    val remaining = ml - used - discarded
    val name get() = storage.label.ifBlank { "Recipiente · ${id.take(4).uppercase()}" }
    val place get() = storage.place
    val movedOrDiscarded get() = storage.changes.isNotEmpty()
    val removable get() = !movedOrDiscarded && uses.isEmpty()

    fun error(): String? {
        if (id.isBlank() || ml <= 0) return "Para guardar leche, ingresá una cantidad mayor que cero."
        if (uses.any { it.bottle.start < extractedAt }) {
            return "La extracción tiene que terminar antes de usar esa leche en una mamadera."
        }
        if (remaining < 0) return "Ya se usaron o descartaron ${used + discarded} ml de $name. Revisá la cantidad."
        var since = extractedAt
        var location = storage.initial
        for (change in storage.changes) {
            if (change.at < since) return "Hay movimientos anteriores a la fecha de extracción. Revisá las fechas."
            if (change.to != null) {
                if (change.to == location || change.discarded != 0) return "Revisá los cambios de ubicación."
                location = change.to
            } else if (change.discarded <= 0) return "Ingresá cuántos ml querés descartar."
            since = change.at
        }
        return null
    }
}

internal class MilkBank(val containers: List<MilkContainer>) {
    val available = containers.filter { it.remaining > 0 }
    val total = available.sumOf { it.remaining }
    fun totalAt(place: MilkPlace) = available.filter { it.place == place }.sumOf { it.remaining }
    fun find(id: String) = containers.firstOrNull { it.id == id }
}

internal data class MilkMovement(val at: Long, val item: MilkContainer, val title: String, val delta: Int,
                                 val bottle: Care? = null, val note: String = "")

internal fun MilkBank.movements(): List<MilkMovement> = buildList {
    val sources = containers.associateBy { it.id }
    val listed = mutableSetOf<String>()
    for (item in containers) {
        val origin = if (item.pump == null) "Reserva" else "Extracción"
        add(MilkMovement(item.extractedAt, item, "$origin · ${item.storage.initial.title}", item.ml))
        for (use in item.uses) {
            val bottle = use.bottle
            if (!listed.add(bottle.id)) continue
            val detail = if (bottle.milkUsed.size == 1) "" else {
                bottle.milkUsed.entries.joinToString("\n") { (id, ml) -> "${sources.getValue(id).name} · $ml ml" }
            }
            add(MilkMovement(bottle.start, item, "Mamadera", -checkNotNull(bottle.ml), bottle, detail))
        }
        for (change in item.storage.changes) {
            val title = change.to?.let { "Traslado a ${it.title.lowercase()}" } ?: "Descarte"
            add(MilkMovement(change.at, item, title, -change.discarded, note = change.note))
        }
    }
}.asReversed().sortedByDescending { it.at }

// Editing a bottle releases only its own allocations in the draft, even for empty containers.
// Balances are always derived from saved events. No stock counter can get out of sync.
internal fun Journal.milkBank(excludeBottle: String? = null): MilkBank {
    val uses = mutableMapOf<String, MutableList<MilkUse>>()
    for (bottle in events) {
        if (bottle.id == excludeBottle) continue
        for ((id, ml) in bottle.milkUsed) uses.getOrPut(id) { mutableListOf() }.add(MilkUse(bottle, ml))
    }
    val items = buildList {
        for (event in events) {
            val storage = event.milkStorage ?: continue
            add(MilkContainer(event.id, event.end, event.ml ?: 0, storage, event, uses[event.id].orEmpty()))
        }
        for (entry in existingMilk) {
            add(MilkContainer(entry.id, entry.extractedAt, entry.ml, entry.storage, null, uses[entry.id].orEmpty()))
        }
    }
    return MilkBank(items.sortedWith(compareBy(MilkContainer::extractedAt, MilkContainer::id)))
}

internal fun Journal.milkError(): String? {
    if (existingMilk.isEmpty() && events.none { it.milkStorage != null || it.milkUsed.isNotEmpty() }) return null
    val ids = mutableSetOf<String>()
    for (event in events) {
        if (!ids.add(event.id)) return "Hay registros repetidos."
        if (event.milkStorage != null && event.kind != Kind.PUMP) return "Solo se puede guardar leche de una extracción."
        if (event.milkUsed.isNotEmpty()) {
            if (event.kind != Kind.BOTTLE || event.detail != "Materna") return "Solo una mamadera de leche materna puede usar el banco."
            if (event.milkUsed.values.any { it <= 0 } || event.milkUsed.values.sumOf { it.toLong() } != event.ml?.toLong()) {
                return "El total de los recipientes debe coincidir con los ml de la mamadera."
            }
        }
    }
    if (existingMilk.any { !ids.add(it.id) }) return "Hay recipientes repetidos."
    val bank = milkBank()
    val stored = bank.containers.mapTo(mutableSetOf()) { it.id }
    if (events.any { !stored.containsAll(it.milkUsed.keys) }) {
        return "Hay mamaderas que usan este recipiente. Corregí esas mamaderas antes de quitarlo."
    }
    return bank.containers.firstNotNullOfOrNull { it.error() }
}

internal fun Journal.changeStorage(id: String, storage: MilkStorage): Journal = copy(
    events = events.map { if (it.id == id) it.copy(milkStorage = storage) else it },
    existingMilk = existingMilk.map { if (it.id == id) it.copy(storage = storage) else it }
)

internal fun Journal.applyChange(item: MilkContainer, change: MilkChange): Journal =
    changeStorage(item.id, item.storage.copy(changes = item.storage.changes + change))

// Only the selected containers participate. Explicit amounts take precedence over suggested ones.
internal fun MilkBank.portions(requested: Int, selected: Map<String, String>): Map<String, Int> {
    var left = requested.toLong() - selected.values.sumOf { it.toIntOrNull()?.toLong() ?: 0L }
    return selected.mapValues { (id, value) ->
        if (value.isNotBlank()) value.toIntOrNull() ?: 0
        else minOf(left.coerceAtLeast(0L), find(id)?.remaining ?: 0L).also { left -= it }.toInt()
    }
}

internal fun Journal.milkChangeError(previous: Journal): String? {
    if (previous.existingMilk !== existingMilk && previous.existingMilk.any { it.storage.changes.isNotEmpty() }) {
        val next = existingMilk.associateBy { it.id }
        if (previous.existingMilk.any { it.storage.changes.isNotEmpty() && it.storage.initial != next[it.id]?.storage?.initial }) {
            return "Esta reserva tiene movimientos. Revisalos en el banco antes de quitarla o cambiar el destino original."
        }
    }
    val protected = previous.events.filter { it.milkStorage?.changes?.isNotEmpty() == true }
    if (protected.isNotEmpty()) {
        val next = events.associateBy { it.id }
        if (protected.any { it.milkStorage?.initial != next[it.id]?.milkStorage?.initial }) {
            return "Esta extracción tiene movimientos. Revisalos en el banco antes de quitarla o cambiar el destino original."
        }
    }
    return milkError()
}

internal fun Care.bankLabel(): String? = when {
    milkStorage != null -> listOf("Banco", milkStorage.place.title, milkStorage.label)
        .filter { it.isNotBlank() }.joinToString(" · ")
    milkUsed.isNotEmpty() -> "Del banco"
    else -> null
}
