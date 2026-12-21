package com.marting94.registrobebe

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun NoteField(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = change, label = { Text(label) },
        minLines = 3, maxLines = 7, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun AnswerText(answer: PediatricAnswer) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Respuesta · ${answer.at.date().format(reportDate)} · ${answer.at.time()}",
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(answer.text, lineHeight = 22.sp)
        }
    }
}

@Composable
internal fun PediatricForm(sheet: Sheet.Entry, data: Journal, model: JournalModel) {
    val edit = sheet.edit
    val observation = sheet.kind == Kind.OBSERVATION
    var note by rememberSaveable { mutableStateOf(edit?.note.orEmpty()) }
    var time by rememberSaveable { mutableLongStateOf(edit?.start ?: System.currentTimeMillis() / MINUTE * MINUTE) }
    var deleting by remember { mutableStateOf(false) }
    var error by remember(time, note, sheet.photoIds) { mutableStateOf<String?>(null) }
    Heading(when {
        edit != null -> "Editar " + sheet.kind.title.lowercase()
        observation -> "Nueva observación"
        else -> "Nueva pregunta"
    })
    if (observation) {
        Hint("Agregá una nota, una o varias fotos, o ambas cosas.")
        NoteField("¿Qué te llamó la atención?", note) { note = it }
        PhotoField(sheet, model)
    } else {
        NoteField("¿Qué querés consultar?", note) { note = it }
    }
    Moment("Fecha y hora", time) { time = it }
    if (edit == null) Hint("Va a quedar en Pendientes hasta que la consultes.")
    edit?.answer?.let { AnswerText(it) }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Primary(if (edit != null) "Guardar cambios" else if (observation) "Guardar observación" else "Guardar pregunta",
        enabled = !model.busy && sheet.captureId == null) {
        val value = (edit ?: Care(sheet.kind, time, consult = true))
            .copy(start = time, end = time, note = note.trim()).withPhotos(sheet.photoIds)
        error = value.error(System.currentTimeMillis())
        if (error == null) model.save(data.record(value), if (edit == null) "Agregada a pendientes" else "Cambios guardados")
    }
    if (edit != null) {
        val name = edit.kind.title.lowercase()
        TextButton(onClick = { deleting = true }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) {
            Text("Eliminar $name", color = MaterialTheme.colorScheme.error)
        }
        if (deleting) Confirm("¿Eliminar esta $name?", buildString {
            append("Se quitará del diario y de la consulta.")
            if (edit.photoId != null) append(" Se eliminarán las fotos guardadas en la app.")
            if (edit.answer != null) append(" También se eliminará la respuesta.")
        }, "Eliminar", { deleting = false }) {
            deleting = false
            model.save(data.copy(events = data.events - edit), "${edit.kind.title} eliminada")
        }
    }
}

@Composable
internal fun AnswerForm(event: Care, data: Journal, model: JournalModel) {
    val saved = event.answer
    var text by rememberSaveable { mutableStateOf(saved?.text.orEmpty()) }
    var at by rememberSaveable {
        mutableLongStateOf(saved?.at ?: maxOf(event.start, System.currentTimeMillis() / MINUTE * MINUTE))
    }
    var error by remember(text, at) { mutableStateOf<String?>(null) }
    Heading(if (saved == null) "Anotar respuesta" else "Editar respuesta")
    Hint("${event.kind.title} · ${event.recordStamp()}")
    if (event.vaccine != null || event.health != null) Text(event.consultationDescription())
    if (event.note.isNotBlank()) Text(event.note)
    if (event.photoId != null) PhotoStrip(model.photos, event.photoIds)
    NoteField("¿Qué respondió el pediatra?", text) { text = it }
    Moment("Fecha de la respuesta", at) { at = it }
    if (event.consult) Hint("Al guardar, la consulta pasa al Historial.")
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Primary("Guardar respuesta", enabled = text.isNotBlank() && !model.busy) {
        val updated = event.answered(text, at)
        error = updated.error(System.currentTimeMillis())
        if (error == null) model.save(data.updateConsultation(updated), "Respuesta guardada en Historial")
    }
}
