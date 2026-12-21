package com.marting94.registrobebe

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
internal fun HealthForm(sheet: Sheet.Entry, data: Journal, model: JournalModel) {
    val edit = sheet.edit
    val saved = edit?.health
    var time by rememberSaveable { mutableLongStateOf(edit?.start ?: System.currentTimeMillis() / MINUTE * MINUTE) }
    var temperature by rememberSaveable { mutableStateOf(saved?.hundredths?.let(::temperatureText).orEmpty()) }
    var site by rememberSaveable { mutableStateOf(saved?.site.orEmpty()) }
    var symptoms by rememberSaveable { mutableStateOf(saved?.symptoms.orEmpty()) }
    var other by rememberSaveable { mutableStateOf(saved?.otherSymptoms.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(edit?.note.orEmpty()) }
    var consult by rememberSaveable { mutableStateOf(edit?.consult ?: false) }
    var linkedId by rememberSaveable { mutableStateOf(saved?.linkedId) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val targets = remember(data.events) { data.events.filter { it.healthTarget } }
    val selected = targets.find { it.id == linkedId }
    val value = parseTemperature(temperature)
    val invalid = temperature.isNotBlank() && value == null

    Heading(if (edit == null) "Temperatura y síntomas" else "Editar control")
    Hint("Anotá la temperatura, los síntomas o ambos.")
    Moment("Fecha y hora del control", time) { time = it }
    OutlinedTextField(value = temperature, onValueChange = { temperature = it },
        label = { Text("Temperatura") }, placeholder = { Text("Ej. 37,2") }, suffix = { Text("°C") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true,
        isError = invalid && temperature.trim().length >= 3 && !temperature.endsWith(',') && !temperature.endsWith('.'),
        modifier = Modifier.fillMaxWidth())
    if (temperature.isNotBlank()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Hint("¿Dónde la mediste? (opcional)")
            Options(measurementSites, site) { site = if (site == it) "" else it }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Síntomas", fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            commonSymptoms.forEach { label ->
                val checked = label in symptoms
                FilterChip(selected = checked, onClick = {
                    symptoms = if (checked) symptoms - label else symptoms + label
                }, label = { Text(label) }, shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        OutlinedTextField(value = other, onValueChange = { other = it },
            label = { Text("Otros síntomas") }, maxLines = 4, modifier = Modifier.fillMaxWidth())
    }
    if (selected != null) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text("Vínculo manual", fontWeight = FontWeight.SemiBold)
                Text(selected.healthTargetLabel())
                Row {
                    TextButton(onClick = { choosing = true }) { Text("Cambiar") }
                    TextButton(onClick = { linkedId = null }) { Text("Quitar vínculo") }
                }
            }
        }
    } else if (targets.isNotEmpty()) {
        OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Symbol(Glyph.PLUS, 18)
            Spacer(Modifier.width(6.dp))
            Text("Vincular dosis o vacuna")
        }
    } else {
        Hint("Si registrás una dosis o vacuna, después podés vincularla al editar este control.")
    }
    if (choosing) HealthLinkPicker(targets, { choosing = false }) {
        linkedId = it
        choosing = false
    }
    NoteField("Nota (opcional)", note) { note = it }
    PhotoField(sheet, model)
    edit?.answer?.let { AnswerText(it) }
    if (Feature.CONSULTATION in data.features || edit?.consult == true) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(consult, role = Role.Checkbox) { consult = it },
            verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = consult, onCheckedChange = null)
            Text("Consultar al pediatra", Modifier.padding(start = 10.dp))
        }
    }
    Primary(if (edit == null) "Guardar control" else "Guardar cambios",
        enabled = !model.busy && sheet.captureId == null) {
        if (invalid) {
            model.error = "Ingresá dos cifras y hasta dos decimales en °C, por ejemplo 37,2. También podés dejar la temperatura vacía."
            return@Primary
        }
        val reading = HealthReading(value, if (value != null) site else "", symptoms, other.trim(), linkedId)
        val event = (edit ?: Care(Kind.HEALTH, time)).copy(start = time, end = time, health = reading,
            note = note.trim(), consult = consult).withPhotos(sheet.photoIds)
        val error = event.error(System.currentTimeMillis())
        if (error != null) model.error = error
        else model.save(data.record(event), if (edit == null) "Control guardado" else "Cambios guardados")
    }
    if (edit != null) {
        TextButton(onClick = { deleting = true }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) {
            Text("Eliminar control", color = MaterialTheme.colorScheme.error)
        }
        if (deleting) Confirm("¿Eliminar este control?",
            "Se quitará del diario con sus fotos y su respuesta. Se conservarán los registros de medicamentos y vacunas.",
            "Eliminar", { deleting = false }) {
            deleting = false
            model.save(data.copy(events = data.events - edit), "Control eliminado")
        }
    }
}

@Composable
private fun HealthLinkPicker(targets: List<Care>, dismiss: () -> Unit, choose: (String) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    val labels = remember(targets) { targets.map { it to it.healthTargetLabel() } }
    val matches = remember(labels, search) {
        labels.filter { (_, label) -> label.contains(search.trim(), ignoreCase = true) }
    }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Vincular un registro") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Hint("Elegí una dosis administrada o una vacuna aplicada. El vínculo no indica la causa de los síntomas.")
            Field("Buscar por nombre o fecha", search) { search = it }
            if (matches.isEmpty()) Hint("No hay coincidencias.")
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                items(matches, key = { it.first.id }) { (event, label) ->
                    Row(Modifier.fillMaxWidth().clickable { choose(event.id) }.heightIn(min = 60.dp)
                        .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Symbol(event.kind.glyph, 22, MaterialTheme.colorScheme.primary)
                        Text(label, Modifier.weight(1f))
                    }
                    HorizontalDivider()
                }
            }
        }
    }, confirmButton = { TextButton(onClick = dismiss) { Text("Cancelar") } })
}

internal fun unlinkNotice(readings: List<Care>) = if (readings.isEmpty()) ""
    else " Se conservarán los controles de temperatura y síntomas sin el vínculo."

@Composable
internal fun LinkedReadings(readings: List<Care>, skipping: Boolean = false) {
    if (readings.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("Controles vinculados", fontWeight = FontWeight.SemiBold)
        readings.forEach { Hint("${it.recordStamp()} · ${it.health!!.description()}") }
        if (skipping) Hint("Al marcar la dosis como omitida se quitarán los vínculos. Los controles se conservan.")
    }
}
