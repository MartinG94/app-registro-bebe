package com.marting94.registrobebe

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime

@Composable
private fun TimeButton(label: String, minute: Int?, change: (Int) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(onClick = {
        val time = minute?.let { LocalTime.of(it / 60, it % 60) } ?: LocalTime.now()
        TimePickerDialog(context, { _, h, m -> change(h * 60 + m) }, time.hour, time.minute, true).show()
    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Symbol(Glyph.CLOCK, 18)
        Spacer(Modifier.width(8.dp))
        Text(minute?.let { "$label · ${it.minuteLabel()}" } ?: "Elegir ${label.lowercase()}")
    }
}

@Composable
internal fun OneTimeAlert(channel: String, allowed: () -> Boolean, base: Long, notify: Boolean,
                          day: Long?, minute: Int?, enable: (Boolean) -> Unit,
                          changeDay: (Long) -> Unit, changeMinute: (Int) -> Unit) {
    var denied by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        denied = !it || !allowed()
        enable(!denied)
    }
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(notify, role = Role.Switch) { enabled ->
        denied = false
        when {
            !enabled -> enable(false)
            allowed() -> enable(true)
            Build.VERSION.SDK_INT >= 33 && !context.canNotify() -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> denied = true
        }
    }, verticalAlignment = Alignment.CenterVertically) {
        Text("Recibir un aviso", Modifier.weight(1f))
        Switch(checked = notify, onCheckedChange = null)
    }
    if (denied || notify && !allowed()) {
        Hint("Habilitá las notificaciones de $channel en Android o guardá la fecha sin aviso.")
    }
    if (notify) {
        PlannedDate(day, "Día del aviso", base, changeDay)
        TimeButton("Hora del aviso", minute, changeMinute)
        Hint("Se enviará una sola vez, según la hora local. Android puede demorar el aviso.")
    }
}

@Composable
internal fun ContactForm(edit: Professional?, data: Journal, model: JournalModel) {
    var name by rememberSaveable { mutableStateOf(edit?.name.orEmpty()) }
    var specialty by rememberSaveable { mutableStateOf(edit?.specialty.orEmpty()) }
    var place by rememberSaveable { mutableStateOf(edit?.place.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(edit?.phone.orEmpty()) }
    var deleting by remember { mutableStateOf(false) }
    Heading(if (edit == null) "Agregar profesional" else "Editar profesional")
    Field("Nombre", name) { name = it }
    Field("Especialidad (opcional)", specialty) { specialty = it }
    Field("Lugar o dirección (opcional)", place) { place = it }
    Field("Teléfono (opcional)", phone) { phone = it }
    if (edit != null) Hint("Los turnos ya guardados conservan sus datos originales.")
    Primary("Guardar profesional", enabled = name.isNotBlank() && !model.busy) {
        val contact = (edit ?: Professional(name)).copy(name = name.trim(), specialty = specialty.trim(),
            place = place.trim(), phone = phone.trim())
        val contacts = if (edit == null) data.professionals + contact
            else data.professionals.map { if (it == edit) contact else it }
        model.save(data.copy(professionals = contacts), "Profesional guardado")
    }
    if (edit != null) {
        TextButton(onClick = { deleting = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Quitar del listado", color = MaterialTheme.colorScheme.error)
        }
        if (deleting) Confirm("¿Quitar profesional?", "Los turnos guardados y sus adjuntos se conservan.",
            "Quitar", { deleting = false }) {
            deleting = false
            model.save(data.copy(professionals = data.professionals - edit), "Profesional eliminado del listado")
        }
    }
}

@Composable
internal fun BookingForm(sheet: Sheet.Booking, data: Journal, model: JournalModel) {
    val edit = sheet.edit
    val context = LocalContext.current
    val today = LocalDate.now().toEpochDay()
    var type by rememberSaveable { mutableStateOf(edit?.type ?: AppointmentType.CONSULTATION) }
    var title by rememberSaveable { mutableStateOf(edit?.title.orEmpty()) }
    var day by rememberSaveable { mutableStateOf(edit?.day ?: sheet.day) }
    var minute by rememberSaveable { mutableStateOf(edit?.minute) }
    var contactKey by rememberSaveable { mutableStateOf(if (edit?.professional != null) "original" else "") }
    val contact = if (contactKey == "original") edit?.professional else data.professionals.find { it.id == contactKey }
    var choose by remember { mutableStateOf(false) }
    var place by rememberSaveable { mutableStateOf(edit?.place.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(edit?.note.orEmpty()) }
    var notify by rememberSaveable { mutableStateOf(edit?.alert != null) }
    var alertDay by rememberSaveable { mutableStateOf(edit?.alert?.day) }
    var alertMinute by rememberSaveable { mutableStateOf(edit?.alert?.minute) }
    val rebook = edit?.status == AppointmentStatus.CANCELLED
    val done = edit?.status == AppointmentStatus.DONE

    Heading(if (edit == null) "Nuevo turno" else if (rebook) "Reprogramar turno" else "Editar turno")
    Options(AppointmentType.entries.map { it.label }, type.label) { label ->
        type = AppointmentType.entries.first { it.label == label }
    }
    Field(if (type == AppointmentType.STUDY) "Nombre del estudio" else "Motivo de la consulta", title) { title = it }
    PlannedDate(day, "Día del turno", today) { day = it }
    TimeButton("Hora del turno", minute) { minute = it }
    if (data.professionals.isNotEmpty() || contact != null) {
        OutlinedButton(onClick = { choose = true }, modifier = Modifier.fillMaxWidth()) {
            Text(contact?.label ?: "Elegir profesional (opcional)")
        }
        contact?.phone?.takeIf(String::isNotBlank)?.let { Hint("Tel. $it") }
    } else Hint("Para reutilizar datos de contacto, agregalos en Profesionales. También podés hacerlo después.")
    if (choose) AlertDialog(onDismissRequest = { choose = false }, title = { Text("Profesional") },
        text = {
            LazyColumn {
                item {
                    TextButton(onClick = {
                        if (place == contact?.place) place = ""
                        contactKey = ""
                        choose = false
                    }) { Text("Sin profesional") }
                }
                items(data.professionals.sortedBy { it.name.lowercase() }) { person ->
                    TextButton(onClick = {
                        contactKey = person.id
                        place = person.place
                        choose = false
                    }) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(person.label)
                            if (person.place.isNotBlank()) Hint(person.place)
                            if (person.phone.isNotBlank()) Hint(person.phone)
                        }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { choose = false }) { Text("Cerrar") } })
    Field("Lugar o dirección (opcional)", place) { place = it }
    NoteField("Nota (opcional)", note) { note = it }
    if (!done) OneTimeAlert(AGENDA_HISTORY, context::canRemindAppointment, day ?: today, notify, alertDay, alertMinute,
        { notify = it }, { alertDay = it }, { alertMinute = it })
    Primary(if (edit == null) "Guardar turno" else if (rebook) "Reprogramar" else "Guardar cambios", enabled = !model.busy) {
        val date = day
        val at = minute
        val reminder = alertDay
        val hour = alertMinute
        when {
            title.isBlank() -> model.error = "Escribí el motivo del turno."
            date == null || at == null -> model.error = "Elegí la fecha y la hora del turno."
            notify && (reminder == null || hour == null) -> model.error = "Elegí el día y la hora del aviso."
            notify && !context.canRemindAppointment() -> model.error = "Habilitá las notificaciones o desactivá el aviso."
            else -> {
                val alert = if (notify && reminder != null && hour != null) LocalAlert(reminder, hour) else null
                val visit = (edit ?: Appointment(title, date, at)).copy(title = title.trim(), type = type,
                    day = date, minute = at, professional = contact, place = place.trim(), note = note.trim(),
                    alert = alert, status = if (done) AppointmentStatus.DONE else AppointmentStatus.PLANNED)
                val error = visit.schedulingError(System.currentTimeMillis(), edit)
                if (error != null) model.error = error
                else model.save(data.withAppointment(visit), "Turno guardado", visitId = visit.id)
            }
        }
    }
}

@Composable
internal fun PrepareForm(visit: Appointment, data: Journal, model: JournalModel) {
    var selected by rememberSaveable { mutableStateOf(visit.linkedIds) }
    val choices = remember(data.events, visit.linkedIds) {
        data.events.filter { it.consult || it.id in visit.linkedIds }
    }
    Heading("Preparar el turno")
    Hint(if (choices.isEmpty()) "Creá una pregunta u observación en Consulta pediátrica o marcá un registro del diario."
        else "Elegí los temas para llevar. Quitar un vínculo conserva el registro y su respuesta.")
    choices.forEach { event ->
        val checked = event.id in selected
        Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) {
            selected = if (it) selected + event.id else selected - event.id
        }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Checkbox(checked, onCheckedChange = null)
            Column(Modifier.weight(1f)) {
                RecordSummary(event)
                if (event.photoIds.isNotEmpty()) PhotoStrip(model.photos, event.photoIds)
                if (event.answer != null) Hint("Con respuesta")
            }
        }
    }
    Primary(if (choices.isEmpty()) "Cerrar" else "Guardar selección", enabled = !model.busy) {
        if (selected == visit.linkedIds) model.sheet = null
        else model.save(data.withAppointment(visit.copy(linkedIds = selected)), "Selección guardada")
    }
}
