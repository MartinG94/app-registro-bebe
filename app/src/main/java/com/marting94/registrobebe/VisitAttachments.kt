package com.marting94.registrobebe

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun VisitFilesForm(sheet: Sheet.Files, data: Journal, model: JournalModel) {
    val visit = data.appointments.find { it.id == sheet.visitId }
    if (visit == null) {
        Hint("El turno ya no está disponible.")
        return
    }
    val previous = if (sheet.result) visit.result else visit.order
    var note by rememberSaveable { mutableStateOf(previous.note) }
    val select = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let(model::attachPdf) }
    Heading(visit.sectionName(sheet.result))
    Hint(visit.title)
    NoteField("Nota (opcional)", note) { note = it }
    PhotoField(sheet, model)
    sheet.pdfs.forEach { pdf ->
        key(pdf.id) {
            DocumentRow(pdf, model) { model.sheet = sheet.copy(pdfs = sheet.pdfs - pdf) }
        }
    }
    OutlinedButton(onClick = {
        runCatching { select.launch(arrayOf("application/pdf")) }
            .onFailure { model.error = "No se pudo abrir el selector de archivos." }
    }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) { Text("Adjuntar PDF") }
    Hint("Se guarda una copia en este celular. Cada PDF debe pesar hasta 8 MB y abrirse sin contraseña.")
    Primary("Guardar cambios", enabled = !model.busy) {
        val files = VisitFiles(note.trim(), sheet.photoIds, sheet.pdfs)
        val updated = if (sheet.result) visit.copy(result = files) else visit.copy(order = files)
        model.save(data.withAppointment(updated), "Turno actualizado")
    }
}

@Composable
internal fun DocumentRow(document: MedicalPdf, model: JournalModel, remove: (() -> Unit)? = null) {
    var show by remember(document.id) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { show = true }, modifier = Modifier.weight(1f)) {
            Text("Ver PDF · ${document.name}", Modifier.fillMaxWidth())
        }
        if (remove != null) TextButton(onClick = remove, enabled = !model.busy) {
            Text("Quitar", color = MaterialTheme.colorScheme.error)
        }
    }
    if (show) {
        var page by remember { mutableIntStateOf(0) }
        key(page) {
            val result by produceState<Result<Pair<ImageBitmap, Int>>?>(null, document.id, page) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        val (bitmap, count) = model.photos.pdfPage(document.id, page)
                        bitmap.asImageBitmap() to count
                    }
                }
            }
            val rendered = result?.getOrNull()
            ZoomDialog({ show = false }, footer = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { page-- }, enabled = page > 0) {
                        Text("Anterior", color = if (page > 0) Color.White else Color.Gray)
                    }
                    Text("${page + 1} / ${rendered?.second ?: "…"}")
                    val next = page + 1 < (rendered?.second ?: 0)
                    TextButton(onClick = { page++ }, enabled = next) {
                        Text("Siguiente", color = if (next) Color.White else Color.Gray)
                    }
                }
            }) { modifier ->
                when {
                    result == null -> CircularProgressIndicator()
                    rendered == null -> Text("No se pudo abrir esta página.")
                    else -> Image(rendered.first, "${document.name} · Página ${page + 1}", modifier)
                }
            }
        }
    }
}
