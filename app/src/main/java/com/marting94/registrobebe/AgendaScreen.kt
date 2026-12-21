package com.marting94.registrobebe

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

private val cardShape = RoundedCornerShape(18.dp)
private val sectionPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp)

@Composable
internal fun AgendaShortcut(data: Journal, now: Long, open: () -> Unit) {
    val pending = data.appointments.filter { it.planned }
    val next = pending.filter { it.time.at() >= now }.minByOrNull { it.time.at() }
    Surface(onClick = open, shape = cardShape) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Symbol(Glyph.AGENDA, 23, MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(AGENDA_HISTORY, fontWeight = FontWeight.SemiBold)
                Hint(when {
                    next != null -> "${next.date.dayLabel(now.date())} · ${next.minute.minuteLabel()} · ${next.title}"
                    pending.isNotEmpty() -> "Tenés turnos por confirmar"
                    else -> "Consultas, estudios y profesionales"
                })
            }
            Symbol(Glyph.NEXT, 18, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun AgendaScreen(data: Journal, model: JournalModel, now: Long, back: () -> Unit) {
    val tabs = listOf("Turnos", "Historial", "Profesionales")
    var tab by rememberSaveable { mutableStateOf(tabs.first()) }
    val enabled = Feature.AGENDA in data.features
    val ordered = remember(data.appointments) { data.appointments.sortedBy { it.time.at() } }
    val (pending, history) = ordered.partition { it.planned }
    val (next, overdue) = pending.partition { it.time.at() >= now }
    Column {
        PageHeader(AGENDA_HISTORY, back)
        Box(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 10.dp)) {
            Options(tabs, tab) { tab = it }
        }
        key(tab) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = sectionPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (tab) {
                    "Profesionales" -> {
                        if (enabled) item {
                            Primary("Agregar profesional") { model.sheet = Sheet.Contact() }
                        }
                        if (data.professionals.isEmpty()) item {
                            Hint("Acá podés guardar los datos de contacto para usarlos al pedir un turno.")
                        }
                        items(data.professionals.sortedBy { it.name.lowercase() }, key = { it.id }) { contact ->
                            Surface(shape = cardShape) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(contact.label, fontWeight = FontWeight.SemiBold)
                                    if (contact.place.isNotBlank()) Text(contact.place)
                                    if (contact.phone.isNotBlank()) Text("Tel. ${contact.phone}")
                                    if (enabled) TextButton(onClick = { model.sheet = Sheet.Contact(contact) }) {
                                        Text("Editar profesional")
                                    }
                                }
                            }
                        }
                    }
                    "Historial" -> {
                        if (history.isEmpty()) item { Hint("Acá vas a encontrar los turnos realizados o cancelados.") }
                        items(history.asReversed(), key = { it.id }) { AppointmentCard(it, model, now) }
                    }
                    else -> {
                        if (enabled) item {
                            Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFF164951), contentColor = Color.White) {
                                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Symbol(Glyph.AGENDA, 25)
                                        Heading("Consultas y estudios")
                                    }
                                    Text("Guardá el turno para preparar preguntas, adjuntar una orden o anotar resultados.")
                                    Button(onClick = { model.sheet = Sheet.Booking() },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF164951))) {
                                        Symbol(Glyph.PLUS, 19)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Nuevo turno", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                        if (pending.isEmpty()) item { Hint("No hay turnos pendientes.") }
                        if (next.isNotEmpty()) item { Heading("Próximos turnos") }
                        items(next, key = { it.id }) { AppointmentCard(it, model, now) }
                        if (overdue.isNotEmpty()) item { Heading("Por confirmar") }
                        items(overdue.asReversed(), key = { it.id }) { AppointmentCard(it, model, now) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppointmentCard(visit: Appointment, model: JournalModel, now: Long) {
    Surface(onClick = { model.appointmentId = visit.id }, shape = cardShape) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${visit.date.dayLabel(now.date())} · ${visit.minute.minuteLabel()}",
                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text(visit.title, fontWeight = FontWeight.SemiBold)
                Hint("${visit.type.label} · ${visit.stateLabel(now)}")
                val where = listOf(visit.professional?.name.orEmpty(), visit.place).filter(String::isNotBlank)
                if (where.isNotEmpty()) Hint(where.joinToString(" · "))
            }
            Symbol(Glyph.NEXT, 18, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun VisitSection(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = cardShape) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content)
    }
}

@Composable
internal fun AppointmentDetail(visit: Appointment, data: Journal, model: JournalModel, now: Long,
                               editable: Boolean, back: () -> Unit) {
    val context = LocalContext.current
    val linked = remember(visit.linkedIds, data.events) { data.events.filter { it.id in visit.linkedIds } }
    var confirm by remember { mutableStateOf<String?>(null) }
    val study = visit.type == AppointmentType.STUDY
    Column {
        PageHeader("Detalle del turno", back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = sectionPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                VisitSection {
                    Text("${visit.type.label} · ${visit.stateLabel(now)}", color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold)
                    Heading(visit.title)
                    Text("${visit.date.format(reportDate)} · ${visit.minute.minuteLabel()}", fontWeight = FontWeight.Bold)
                    visit.professional?.let { Text(it.label) }
                    if (visit.place.isNotBlank()) Text(visit.place)
                    visit.professional?.phone?.takeIf(String::isNotBlank)?.let { Text("Tel. $it") }
                    if (visit.note.isNotBlank()) Text(visit.note)
                    visit.alert?.let {
                        Hint("Aviso · ${LocalDate.ofEpochDay(it.day).format(reportDate)} · ${it.minute.minuteLabel()}")
                        if (!context.canRemindAppointment() && it.at() > now) {
                            Hint("Habilitá las notificaciones de Agenda médica en Android para recibir el aviso.")
                        }
                    }
                    if (editable) {
                        OutlinedButton(onClick = { model.sheet = Sheet.Booking(visit) }, modifier = Modifier.fillMaxWidth()) {
                            Text(when (visit.status) {
                                AppointmentStatus.PLANNED -> "Editar o reprogramar"
                                AppointmentStatus.CANCELLED -> "Reprogramar turno"
                                AppointmentStatus.DONE -> "Editar turno"
                            })
                        }
                        if (visit.planned && visit.time.at() <= now) {
                            Primary("Marcar como realizado", enabled = !model.busy) { confirm = "Realizar" }
                        }
                    }
                }
            }
            if (editable || linked.isNotEmpty()) item {
                VisitSection {
                    Heading("Preguntas y observaciones")
                    if (linked.isEmpty()) Hint("Vinculá los pendientes de Consulta pediátrica que querés llevar a este turno.")
                    if (editable) OutlinedButton(onClick = { model.sheet = Sheet.Prepare(visit) },
                        modifier = Modifier.fillMaxWidth()) {
                        Text(if (linked.isEmpty()) "Vincular pendientes" else "Cambiar selección")
                    }
                }
            }
            items(linked, key = { it.id }) { event ->
                VisitSection {
                    RecordSummary(event)
                    if (event.photoIds.isNotEmpty()) PhotoStrip(model.photos, event.photoIds)
                    event.answer?.let { AnswerText(it) }
                    if (editable) TextButton(onClick = { model.sheet = Sheet.Answer(event) }) {
                        Text(if (event.answer == null) "Guardar respuesta" else "Editar respuesta")
                    }
                }
            }
            // Lead with the order for studies and with the instructions for consultations.
            for (result in listOf(!study, study)) {
                val files = if (result) visit.result else visit.order
                if (editable || !files.empty) item {
                    VisitSection {
                        Heading(visit.sectionName(result))
                        if (files.note.isNotBlank()) Text(files.note)
                        if (files.photoIds.isNotEmpty()) PhotoStrip(model.photos, files.photoIds)
                        files.pdfs.forEach { DocumentRow(it, model) }
                        if (editable) OutlinedButton(onClick = {
                            model.sheet = Sheet.Files(visit.id, result, files.photoIds, files.pdfs)
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (files.empty) "Agregar nota, fotos o PDF" else "Editar nota y adjuntos")
                        }
                    }
                }
            }
            if (editable) item {
                if (visit.planned) TextButton(onClick = { confirm = "Cancelar" }, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancelar turno")
                }
                TextButton(onClick = { confirm = "Eliminar" }, modifier = Modifier.fillMaxWidth()) {
                    Text("Eliminar turno", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    when (confirm) {
        "Realizar" -> Confirm("¿Se realizó el turno?", "Va a quedar en el historial. Podés seguir agregando notas y respuestas.",
            "Se realizó", { confirm = null }) {
            confirm = null
            model.save(data.withAppointment(visit.finish(true)), "Turno realizado")
        }
        "Cancelar" -> Confirm("¿Cancelar el turno?", "Se quitará el aviso y se conservarán los adjuntos en el historial.",
            "Cancelar turno", { confirm = null }) {
            confirm = null
            model.save(data.withAppointment(visit.finish(false)), "Turno cancelado")
        }
        "Eliminar" -> Confirm("¿Eliminar el turno?", "Se borrarán sus notas, fotos y PDF. Las preguntas y respuestas seguirán en el diario.",
            "Eliminar", { confirm = null }) {
            confirm = null
            model.save(data.copy(appointments = data.appointments - visit), "Turno eliminado")
        }
    }
}

internal fun Appointment.sectionName(result: Boolean) = when {
    !result -> "Orden y preparación"
    type == AppointmentType.STUDY -> "Resultados"
    else -> "Indicaciones de la visita"
}

@Composable
internal fun RecordSummary(event: Care) {
    Hint("${event.kind.title} · ${event.recordStamp()}")
    event.consultationDescription().takeIf(String::isNotBlank)?.let { Text(it) }
    if (event.note.isNotBlank()) Text(event.note)
}
