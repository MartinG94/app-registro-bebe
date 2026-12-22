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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun PageTitle(text: String) {
    Text(text, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-1).sp, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
}

@Composable
fun History(data: Journal, now: Long, model: JournalModel, health: () -> Unit, agenda: () -> Unit, consultation: () -> Unit) {
    val today = now.date()
    val zone = ZoneId.systemDefault()
    val types = remember(data) { data.historyFilters }
    val pending = remember(data) { data.events.count { it.consult } }
    var selected by rememberSaveable { mutableStateOf(DiaryQuery()) }
    val query = if (selected.type in types) selected else selected.select(ALL_HISTORY)
    val search = remember(data, zone) { DiarySearch(data, zone) }
    val list = rememberLazyListState()
    var result by remember(search) { mutableStateOf<DiaryResults?>(null) }
    LaunchedEffect(search, query) {
        result = withContext(Dispatchers.Default) { search.find(query) }
    }
    val matches = result
    if (matches == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(20.dp))
        return
    }
    val windows = remember(data, matches.treatments, now / MINUTE) {
        val ids = matches.treatments.mapTo(mutableSetOf()) { it.id }
        if (ids.isEmpty()) emptyList() else data.medicationWindows(now).filter { it.treatment.id in ids }
    }
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(20.dp)) {
        item {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                PageTitle("Diario")
                if (Feature.CONSULTATION in data.features) FilledTonalButton(onClick = consultation) {
                    Symbol(Glyph.BOOKMARK, 18)
                    Spacer(Modifier.width(6.dp))
                    Text(if (pending > 0) "Consulta · $pending" else "Consulta")
                }
            }
            DiaryFilters(query, types, today, matches.count) {
                selected = it
                list.requestScrollToItem(0)
            }
            if (query.type == Kind.HEALTH.title && matches.days.isNotEmpty()) {
                OutlinedButton(onClick = health, modifier = Modifier.fillMaxWidth()) {
                    Symbol(Glyph.CHART, 18)
                    Spacer(Modifier.width(8.dp))
                    Text("Ver evolución y cronología")
                }
            }
            if (query.type == AGENDA_HISTORY) {
                OutlinedButton(onClick = agenda, modifier = Modifier.fillMaxWidth()) {
                    Text("Ver agenda y profesionales")
                }
            }
        }
        if (matches.count == 0) item {
            Hint(when {
                !query.active -> "Todavía no hay registros para mostrar."
                query == DiaryQuery(type = AGENDA_HISTORY) -> "Todavía no hay turnos."
                else -> "No encontramos registros. Probá con otra palabra o quitá algún filtro."
            }, Modifier.padding(vertical = 16.dp))
        }
        matches.days.forEach { (date, events) ->
            item { Heading(date.dayLabel(today), Modifier.padding(vertical = 12.dp)) }
            items(events, key = { it.id }) { EventRow(it, model) }
        }
        if (matches.visits.isNotEmpty()) {
            item { Heading(AGENDA_HISTORY, Modifier.padding(vertical = 12.dp)) }
            items(matches.visits) {
                AppointmentCard(it, model, now)
                Spacer(Modifier.height(10.dp))
            }
        }
        if (matches.plans.isNotEmpty()) {
            item { Heading("Vacunas programadas", Modifier.padding(vertical = 12.dp)) }
            items(matches.plans) { VaccinePlanCard(it, model, today, readOnly = true) }
        }
        if (matches.card.isNotEmpty()) item {
            Heading("Carnet de vacunación", Modifier.padding(vertical = 12.dp))
            PhotoStrip(model.photos, matches.card)
        }
        if (matches.growth.isNotEmpty()) {
            item { Heading(GROWTH_HISTORY, Modifier.padding(vertical = 12.dp)) }
            items(matches.growth) { check ->
                GrowthRow(check, data.profile) { model.sheet = Sheet.Measurement(editDay = check.day) }
            }
        }
        if (windows.isNotEmpty()) {
            item { Heading(TREATMENT_HISTORY, Modifier.padding(vertical = 12.dp)) }
            items(windows) { window ->
                TreatmentCard(window, model, now, readOnly = true)
                Spacer(Modifier.height(10.dp))
            }
        }
        if (matches.movements.isNotEmpty()) {
            item { Heading(MILK_HISTORY, Modifier.padding(vertical = 12.dp)) }
            items(matches.movements) { move ->
                MovementCard(move)
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
fun EventRow(event: Care, model: JournalModel, today: LocalDate? = null) {
    val detail = event.health?.detail ?: event.vaccine?.description()?.ifBlank { "Aplicada" }
        ?: event.dose?.description() ?: buildList {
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
                Text(event.health?.title ?: event.vaccine?.name ?: event.dose?.name ?: event.kind.title,
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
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
            } else if (detail.isNotEmpty()) Hint(detail)
            if (today == null) {
                event.health?.linkedId?.let { target ->
                    val linked = remember(model.journal, target) {
                        model.journal?.events?.find { it.id == target && it.healthTarget }
                    }
                    if (linked != null) Hint("Vínculo · ${linked.healthTargetLabel()}")
                }
                val extra = listOf(event.color, event.consistency, event.note).filter { it.isNotBlank() }
                if (extra.isNotEmpty()) Hint(extra.joinToString(" · "))
                event.answer?.let { Hint("Respuesta · ${it.text}") }
                event.plannedFrom?.let { Hint("Turno previsto · ${it.dayLabel(LocalDate.now())} ${it.time()}") }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            if (today != null && event.recordDate() != today) Hint(event.recordDate().dayLabel(today))
            if (event.vaccine == null) Text(event.start.time(), fontWeight = FontWeight.Medium)
            else if (event.photoIds.size > 1) Hint("${event.photoIds.size} fotos")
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
    val pumps = Feature.PUMP in data.features
    val upcoming = (plan.feeds + if (pumps) plan.pumps else emptyList()).distinctBy { it.key }.sortedBy { it.from }
    val omitted = data.choices.values.flatMap { c ->
        listOfNotNull(c.skippedFeed?.let { it to false }, c.skippedPump?.takeIf { pumps }?.let { it to true })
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
            val pump = pumps && slot in plan.pumps
            val type = data.features.feedChoice(data.choices[slot.key]?.feed)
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
fun PickFeed(sheet: Sheet.Pick, data: Journal, model: JournalModel) {
    val slot = sheet.slot
    val choice = data.choices[slot.key] ?: Choice()
    val features = if (sheet.fromNotice) Features() else data.features
    val types = features.actions.filter { it.isFeed }
    var kind by remember { mutableStateOf(features.feedChoice(choice.feed)) }
    Heading("Toma · ${slot.window}")
    if (types.size > 1) {
        Hint("Elegí el tipo de toma. Podés cambiarlo cuando quieras.")
        Options(types.map { it.title }, kind?.title) { title -> kind = types.first { it.title == title } }
    } else kind?.let { Text(it.title) }
    Primary("Registrar ahora", enabled = kind != null) { model.openEntry(kind!!, slot) }
    OutlinedButton(onClick = {
        model.save(data.copy(choices = data.choices + (slot.key to choice.copy(feed = kind))), "Turno actualizado")
    }, enabled = kind != null, modifier = Modifier.fillMaxWidth()) { Text("Guardar en el plan") }
    TextButton(onClick = { model.save(data.skip(slot, false), "Toma omitida") },
        modifier = Modifier.fillMaxWidth()) { Text("No se hizo") }
}
