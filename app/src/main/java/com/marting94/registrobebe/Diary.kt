package com.marting94.registrobebe

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate

@Composable
fun PageTitle(text: String) {
    Text(text, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-1).sp, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
}

@Composable
fun History(data: Journal, now: Long, model: JournalModel, consultation: () -> Unit) {
    var filter by rememberSaveable { mutableStateOf("Todos") }
    val groups = remember(data, filter, now.date()) {
        if (filter == "Todos") data.byDay()
        else data.events.filter {
            if (filter == "Pediatría") it.kind.isPediatric else it.kind.title == filter
        }.groupBy { it.start.date() }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
        item {
            val pending = data.events.count { it.consult }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                PageTitle("Diario")
                FilledTonalButton(onClick = consultation) {
                    Symbol(Glyph.BOOKMARK, 18)
                    Spacer(Modifier.width(6.dp))
                    Text(if (pending > 0) "Consulta · $pending" else "Consulta")
                }
            }
            Options(listOf("Todos") + Kind.entries.filterNot { it.isPediatric }.map { it.title } + "Pediatría",
                filter) { filter = it }
            Spacer(Modifier.height(12.dp))
        }
        if (groups.isEmpty()) item { Hint("Todavía no hay registros para mostrar.") }
        groups.forEach { (_, events) ->
            item {
                Heading(events.first().start.dayLabel(now.date()), Modifier.padding(vertical = 12.dp))
            }
            items(events, key = { it.id }) { EventRow(it, model) }
        }
    }
}

@Composable
fun EventRow(event: Care, model: JournalModel, today: LocalDate? = null) {
    val detail = event.dose?.description() ?: buildList {
        if (event.kind == Kind.BREAST) add(event.segments.map { it.side }.distinct().joinToString(" y "))
        else add(event.detail)
        event.ml?.let { add("$it ml") }
        event.bankLabel()?.let { add(it) }
        if (event.duration > 0) add(elapsed(event.duration))
    }.joinToString(" · ")
    Row(Modifier.fillMaxWidth().clickable { model.sheet = Sheet.Entry(event.kind, edit = event) }
        .padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        KindBadge(event.kind)
        Column(Modifier.weight(1f)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(event.dose?.name ?: event.kind.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (event.consult) {
                    Box(Modifier.semantics { contentDescription = "Consultar al pediatra" }) {
                        Symbol(Glyph.BOOKMARK, 18, MaterialTheme.colorScheme.primary)
                    }
                }
                if (event.photoId != null) {
                    Box(Modifier.semantics { contentDescription = "Foto adjunta" }) {
                        Symbol(Glyph.PHOTO, 18, MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (event.kind.isPediatric) {
                Hint(when {
                    event.consult -> "Para consultar"
                    event.answer != null -> "Con respuesta"
                    else -> "Consultada"
                } + if (event.photoIds.size > 1) " · ${event.photoIds.size} fotos" else "")
            } else Hint(detail)
            if (today == null) {
                val extra = listOf(event.color, event.consistency, event.note).filter { it.isNotBlank() }
                if (extra.isNotEmpty()) Hint(extra.joinToString(" · "))
                event.answer?.let { Hint("Respuesta · ${it.text}") }
                event.plannedFrom?.let { Hint("Turno previsto · ${it.dayLabel(LocalDate.now())} ${it.time()}") }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            if (today != null && event.start.date() != today) Hint(event.start.dayLabel(today))
            Text(event.start.time(), fontWeight = FontWeight.Medium)
            if (event.start != event.end) Hint("a ${event.end.time()}")
            if (event.kind == Kind.SLEEP && event.start.date() != event.end.date()) {
                Hint("${event.start.date().dayOfMonth}/${event.start.date().monthValue} – " +
                    "${event.end.date().dayOfMonth}/${event.end.date().monthValue}")
            }
        }
        Symbol(Glyph.NEXT, 16, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PlanScreen(data: Journal, plan: Plan, now: Long, model: JournalModel) {
    val upcoming = (plan.feeds + plan.pumps).distinctBy { it.key }.sortedBy { it.from }
    val omitted = data.choices.values.flatMap { c ->
        listOfNotNull(c.skippedFeed?.let { it to false }, c.skippedPump?.let { it to true })
    }.sortedByDescending { it.first.from }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            PageTitle("Plan")
            Hint(if (data.lastFeed == null) "Horarios orientativos de la ficha. Elegí el tipo de cada toma."
                else "La próxima toma se calcula desde el último fin real. Las siguientes son estimaciones y se ajustan al registrar.")
        }
        items(upcoming, key = { it.key }) { slot ->
            val feed = slot in plan.feeds
            val pump = slot in plan.pumps
            val type = data.choices[slot.key]?.feed
            Surface(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Hint(slot.from.dayLabel(now.date()) + if (slot.to < now) " · Pendiente" else "")
                    Heading(slot.window)
                    if (feed) {
                        if (data.timer?.slot?.key == slot.key) {
                            Hint("Pecho en curso · Volvé a Hoy para finalizar")
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilledTonalButton(onClick = { model.sheet = Sheet.Pick(slot) },
                                    modifier = Modifier.weight(1f)) { Text(type?.title ?: "Elegir toma") }
                                TextButton(onClick = { model.save(data.skip(slot, false), "Toma omitida") }) {
                                    Text("No se hizo")
                                }
                            }
                        }
                    }
                    if (pump) {
                        if (feed) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Hint("Extracción · ${slot.pumpDuration}")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { model.openEntry(Kind.PUMP, slot) },
                                modifier = Modifier.weight(1f)) { Text("Registrar") }
                            TextButton(onClick = { model.save(data.skip(slot, true), "Extracción omitida") }) {
                                Text("Omitir")
                            }
                        }
                    }
                }
            }
        }
        if (omitted.isNotEmpty()) item { Heading("Omisiones") }
        items(omitted) { (slot, pump) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (pump) "Extracción" else "Toma")
                    Hint("${slot.from.dayLabel(now.date())} · ${slot.window}")
                }
                if (pump || data.lastFeed == null || slot.key > (data.lastFeed?.slot ?: nearest(data.lastFeed!!.start).key)) {
                    TextButton(onClick = { model.save(data.skip(slot, pump, true), "Turno recuperado") }) {
                        Text("Recuperar")
                    }
                }
            }
        }
    }
}

@Composable
fun PickFeed(slot: Slot, data: Journal, model: JournalModel) {
    val choice = data.choices[slot.key] ?: Choice()
    var kind by remember { mutableStateOf(choice.feed) }
    Heading("Toma · ${slot.window}")
    Hint("Elegí el tipo de toma. Podés cambiarlo cuando quieras.")
    Options(listOf("Pecho", "Mamadera"), kind?.title) {
        kind = if (it == "Pecho") Kind.BREAST else Kind.BOTTLE
    }
    Primary("Registrar ahora", enabled = kind != null) { model.openEntry(kind!!, slot) }
    OutlinedButton(onClick = {
        model.save(data.copy(choices = data.choices + (slot.key to choice.copy(feed = kind))), "Turno actualizado")
    }, enabled = kind != null, modifier = Modifier.fillMaxWidth()) { Text("Guardar en el plan") }
    TextButton(onClick = { model.save(data.skip(slot, false), "Toma omitida") },
        modifier = Modifier.fillMaxWidth()) { Text("No se hizo") }
}
