package com.marting94.registrobebe

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ContainerForm(id: String, data: Journal, model: JournalModel) {
    val item = remember(data, id) { data.milkBank().find(id) } ?: return
    val storage = item.storage
    val last = storage.changes.lastOrNull()
    var moving by remember { mutableStateOf(false) }
    var undoing by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PlaceBadge(item.place)
        Column(Modifier.weight(1f)) {
            Heading(item.name)
            Hint("${item.place.title} · ${item.extractedAt.milkDate()}")
        }
    }
    Text("${item.remaining} ml disponibles", fontWeight = FontWeight.SemiBold, fontSize = 22.sp,
        color = MaterialTheme.colorScheme.primary)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Hint("Inicial ${item.ml} ml")
        Hint("Usados ${item.used} ml")
        Hint("Descartados ${item.discarded} ml")
    }
    if (item.remaining > 0) {
        if (Feature.BOTTLE in data.features) Primary("Usar en mamadera", enabled = !model.busy) {
            val slot = data.slotFor(Kind.BOTTLE, data.plan(), System.currentTimeMillis())
            model.sheet = Sheet.Entry(Kind.BOTTLE, slot = slot, fromMilk = id)
        }
        OutlinedButton(onClick = { moving = true }, enabled = !model.busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Symbol(Glyph.MOVE, 18)
            Spacer(Modifier.width(8.dp))
            Text("Mover a ${item.place.other.title.lowercase()}")
        }
        OutlinedButton(onClick = { model.sheet = Sheet.Discard(id) }, enabled = !model.busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Symbol(Glyph.DISCARD, 18)
            Spacer(Modifier.width(8.dp))
            Text("Descartar leche")
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    TextButton(onClick = {
        model.sheet = item.pump?.let { Sheet.Entry(Kind.PUMP, edit = it) } ?: Sheet.Reserve(id)
    }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) {
        Text(if (item.pump == null) "Editar reserva" else "Editar extracción")
    }
    if (last != null) {
        val name = if (last.to != null) "traslado" else "descarte de ${last.discarded} ml"
        TextButton(onClick = { undoing = true }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) {
            Text("Deshacer último $name")
        }
        if (undoing) Confirm("¿Deshacer el $name?", "Se quitará el movimiento del ${last.at.milkDate()}. Las mamaderas se conservan.",
            "Deshacer", { undoing = false }) {
            undoing = false
            model.save(data.changeStorage(id, storage.copy(changes = storage.changes.dropLast(1))), "Movimiento deshecho")
        }
    }
    if (moving) Confirm("¿Mover el recipiente?", "Los ${item.remaining} ml de ${item.name} pasarán a ${item.place.other.title.lowercase()}. Se conserva la fecha de extracción.",
        "Mover", { moving = false }) {
        moving = false
        model.save(data.applyChange(item, MilkChange(System.currentTimeMillis(), to = item.place.other)), "Recipiente trasladado")
    }
}

@Composable
internal fun DiscardForm(id: String, data: Journal, model: JournalModel) {
    val item = remember(data, id) { data.milkBank().find(id) } ?: return
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var confirming by remember { mutableStateOf(false) }
    val ml = amount.toIntOrNull() ?: 0
    val valid = ml > 0 && ml <= item.remaining
    Heading("Descartar leche")
    Hint("${item.name} · ${item.remaining} ml disponibles")
    Field("Cantidad a descartar (ml)", amount, numeric = true) { amount = it }
    TextButton(onClick = { amount = item.remaining.toString() }) { Text("Todo el contenido · ${item.remaining} ml") }
    Field("Motivo (opcional)", note) { note = it.take(160) }
    if (valid) Hint("Quedarán ${item.remaining - ml} ml en el recipiente.")
    else if (amount.isNotEmpty()) Text("Ingresá entre 1 y ${item.remaining} ml.", color = MaterialTheme.colorScheme.error)
    Primary("Registrar descarte", enabled = valid && !model.busy) { confirming = true }
    if (confirming) Confirm("¿Descartar $ml ml?", "Se descontarán de ${item.name} y quedarán en Movimientos.",
        "Descartar", { confirming = false }) {
        confirming = false
        val change = MilkChange(System.currentTimeMillis(), discarded = ml, note = note.trim())
        model.save(data.applyChange(item, change), "Se descartaron $ml ml")
    }
}

@Composable
internal fun ReserveForm(id: String?, data: Journal, model: JournalModel) {
    val original = id?.let { key -> data.existingMilk.find { it.id == key } ?: return }
    var date by rememberSaveable { mutableLongStateOf(original?.extractedAt ?: System.currentTimeMillis() / MINUTE * MINUTE) }
    var amount by rememberSaveable { mutableStateOf(original?.ml?.toString().orEmpty()) }
    var label by rememberSaveable { mutableStateOf(original?.storage?.label.orEmpty()) }
    var place by rememberSaveable { mutableStateOf(original?.storage?.initial ?: MilkPlace.FRIDGE) }
    var deleting by remember { mutableStateOf(false) }
    var error by remember(amount, date, place) { mutableStateOf<String?>(null) }
    Heading(if (original == null) "Cargar reserva" else "Editar reserva")
    Hint("Para leche que ya tenés guardada. No suma una extracción al diario ni modifica el plan.")
    Field("Cantidad inicial (ml)", amount, numeric = true) { amount = it }
    Moment("Fecha y hora de extracción", date) { date = it }
    val changes = original?.storage?.changes.orEmpty()
    if (changes.isEmpty()) {
        Options(MilkPlace.entries.map { it.title }, place.title) { text -> place = MilkPlace.entries.first { it.title == text } }
    } else Hint("Ubicación inicial · ${place.title}. Podés mover el recipiente desde el banco.")
    Field("Etiqueta (opcional)", label) { label = it.take(40) }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Primary(if (original == null) "Guardar reserva" else "Guardar cambios", enabled = !model.busy) {
        val quantity = amount.toIntOrNull() ?: 0
        val storage = MilkStorage(place, label.trim(), changes)
        val entry = original?.copy(extractedAt = date, ml = quantity, storage = storage)
            ?: ExistingMilk(date, quantity, storage)
        val next = data.copy(existingMilk = data.existingMilk.filterNot { it.id == id } + entry)
        error = if (date > System.currentTimeMillis()) "La fecha de extracción no puede ser futura."
            else next.milkError()
        if (error == null) model.save(next, "Reserva guardada")
    }
    if (original != null) {
        val item = remember(data, id) { data.milkBank().find(original.id) }
        if (item?.removable == true) {
            TextButton(onClick = { deleting = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Eliminar reserva", color = MaterialTheme.colorScheme.error)
            }
            if (deleting) Confirm("¿Eliminar reserva?", "Se quitarán ${item.remaining} ml del banco.", "Eliminar", { deleting = false }) {
                deleting = false
                model.save(data.copy(existingMilk = data.existingMilk - original), "Reserva eliminada")
            }
        } else Hint("Para eliminar esta reserva, primero corregí las mamaderas o deshacé sus movimientos.")
    }
}
