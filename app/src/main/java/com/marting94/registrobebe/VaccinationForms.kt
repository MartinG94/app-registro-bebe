package com.marting94.registrobebe

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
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
import java.time.ZoneId

@Composable
internal fun VaccineAlbumForm(sheet: Sheet.Entry, data: Journal, model: JournalModel) {
    var removing by remember { mutableStateOf(false) }
    fun save() = model.save(data.copy(vaccineCard = sheet.photoIds), "Carnet guardado")
    Heading("Fotos del carnet")
    Hint("Podés guardar varias páginas. Los cambios se aplican al guardar el álbum.")
    PhotoField(sheet, model)
    Primary("Guardar álbum", enabled = !model.busy && sheet.captureId == null && data.vaccineCard != sheet.photoIds) {
        if (data.vaccineCard.any { it !in sheet.photoIds }) removing = true else save()
    }
    if (removing) Confirm("¿Guardar los cambios?", "Se eliminarán del álbum las fotos que quitaste. " +
        "Las fotos de las dosis se conservarán.", "Guardar", { removing = false }) {
        removing = false
        save()
    }
}

@Composable
internal fun VaccineForm(sheet: Sheet.Entry, data: Journal, model: JournalModel) {
    val edit = sheet.edit
    val vaccine = edit?.vaccine
    val linked = remember(data.events, edit) { edit?.let { data.linkedReadings(it.id) }.orEmpty() }
    val plan = sheet.vaccinePlan
    var name by rememberSaveable { mutableStateOf(vaccine?.name ?: plan?.name.orEmpty()) }
    var dose by rememberSaveable { mutableStateOf(vaccine?.dose ?: plan?.dose.orEmpty()) }
    var day by rememberSaveable { mutableLongStateOf(vaccine?.day ?: LocalDate.now().toEpochDay()) }
    var place by rememberSaveable { mutableStateOf(vaccine?.place ?: plan?.place.orEmpty()) }
    var lot by rememberSaveable { mutableStateOf(vaccine?.lot.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(edit?.note ?: plan?.note.orEmpty()) }
    var consult by rememberSaveable { mutableStateOf(edit?.consult ?: false) }
    var deleting by remember { mutableStateOf(false) }
    var match by remember { mutableStateOf<Pair<Care, VaccinePlan>?>(null) }
    val date = LocalDate.ofEpochDay(day)
    Heading(if (edit == null) "Registrar vacuna aplicada" else "Editar vacuna aplicada")
    if (plan != null) {
        Hint("Programada para el ${plan.date.format(reportDate)}. Confirmá la fecha real de aplicación. " +
            "Al guardar se quitarán el turno y su aviso.")
    }
    Field("Vacuna", name) { name = it }
    Field("Dosis o refuerzo (opcional)", dose) { dose = it }
    DayButton(date, "Fecha de aplicación · ${date.format(reportDate)}", Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        day = it.toEpochDay()
    }
    Field("Lote (opcional)", lot) { lot = it }
    Field("Lugar (opcional)", place) { place = it }
    NoteField("Nota (opcional)", note) { note = it }
    Hint("Fotos de esta dosis")
    PhotoField(sheet, model)
    LinkedReadings(linked)
    edit?.answer?.let { AnswerText(it) }
    if (Feature.CONSULTATION in data.features || edit?.consult == true) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(consult, role = Role.Checkbox) { consult = it },
            verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = consult, onCheckedChange = null)
            Text("Consultar al pediatra", Modifier.padding(start = 10.dp))
        }
    }
    Primary(if (edit == null) "Guardar aplicación" else "Guardar cambios",
        enabled = !model.busy && sheet.captureId == null && name.isNotBlank()) {
        val time = if (edit != null && vaccine?.day == day) edit.start else date.midnight(ZoneId.systemDefault())
        val value = (edit ?: Care(Kind.VACCINE, time)).copy(start = time, end = time,
            vaccine = Vaccination(name.trim(), day, dose.trim(), lot.trim(), place.trim()),
            note = note.trim(), consult = consult).withPhotos(sheet.photoIds)
        val error = value.error(System.currentTimeMillis())
        val pending = if (edit == null && plan == null) data.matchingPlan(value.vaccine!!) else null
        when {
            plan != null && plan !in data.vaccinePlans -> model.error = "El turno cambió. Volvé a abrirlo."
            error != null -> model.error = error
            pending != null -> match = value to pending
            else -> model.save(data.recordVaccine(value, plan), if (edit == null) "Vacuna registrada" else "Cambios guardados")
        }
    }
    match?.let { (event, pending) ->
        Confirm("¿Completar la dosis programada?",
            "Ya programaste ${pending.title} para el ${pending.date.format(reportDate)}. " +
                "Se guardarán los datos de este formulario y se quitarán esa fecha y su aviso.",
            "Registrar aplicación", { match = null }) {
            match = null
            if (pending in data.vaccinePlans) model.save(data.recordVaccine(event, pending), "Vacuna registrada")
            else model.error = "El turno cambió. Revisá la fecha."
        }
    }
    if (edit != null) {
        TextButton(onClick = { deleting = true }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) {
            Text("Eliminar aplicación", color = MaterialTheme.colorScheme.error)
        }
        if (deleting) Confirm("¿Eliminar esta aplicación?",
            "Se quitarán el registro, sus fotos y cualquier respuesta del pediatra. El álbum del carnet se conservará." +
                unlinkNotice(linked),
            "Eliminar", { deleting = false }) {
            deleting = false
            model.save(data.removeHealthTarget(edit), "Aplicación eliminada")
        }
    }
}

@Composable
internal fun VaccinePlanForm(sheet: Sheet.VaccinePlanning, data: Journal, model: JournalModel) {
    val edit = sheet.edit
    val context = LocalContext.current
    val today = LocalDate.now().toEpochDay()
    val initial = remember { edit?.alert?.takeIf { it.at() > System.currentTimeMillis() } }
    var name by rememberSaveable { mutableStateOf(edit?.name ?: sheet.name) }
    var dose by rememberSaveable { mutableStateOf(edit?.dose.orEmpty()) }
    var day by rememberSaveable { mutableStateOf(edit?.day) }
    var place by rememberSaveable { mutableStateOf(edit?.place.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(edit?.note.orEmpty()) }
    var notify by rememberSaveable { mutableStateOf(initial != null) }
    var alertDay by rememberSaveable { mutableStateOf(initial?.day) }
    var minute by rememberSaveable { mutableStateOf(initial?.minute) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notify = it && context.canRemindVaccine()
        denied = !notify
    }

    Heading(if (edit == null) "Programar una dosis" else "Editar vacuna programada")
    Hint("Esta fecha va a quedar pendiente hasta que registres la aplicación.")
    Field("Vacuna", name) { name = it }
    Field("Dosis o refuerzo (opcional)", dose) { dose = it }
    PlannedDate(day, "Fecha prevista", today) { day = it }
    Field("Lugar (opcional)", place) { place = it }
    NoteField("Nota (opcional)", note) { note = it }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(notify, role = Role.Switch) { enabled ->
        denied = false
        when {
            !enabled -> notify = false
            context.canRemindVaccine() -> notify = true
            Build.VERSION.SDK_INT >= 33 && !context.canNotify() -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> denied = true
        }
    }, verticalAlignment = Alignment.CenterVertically) {
        Text("Recibir un aviso", Modifier.weight(1f))
        Switch(checked = notify, onCheckedChange = null)
    }
    if (denied || notify && !context.canRemindVaccine()) {
        Hint("Habilitá las notificaciones de Vacunación en Android o guardá la fecha sin aviso.")
    }
    if (notify) {
        PlannedDate(alertDay, "Día del aviso", day ?: today) { alertDay = it }
        OutlinedButton(onClick = {
            val time = minute?.let { LocalTime.of(it / 60, it % 60) } ?: LocalTime.now()
            TimePickerDialog(context, { _, h, m -> minute = h * 60 + m }, time.hour, time.minute, true).show()
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Symbol(Glyph.CLOCK, 18)
            Spacer(Modifier.width(8.dp))
            Text(minute?.let { "Hora del aviso · ${it.minuteLabel()}" } ?: "Elegir hora del aviso")
        }
        Hint("Se enviará una sola vez, según la hora local. Android puede demorar el aviso.")
    }
    Primary(if (edit == null) "Guardar fecha" else "Guardar cambios", enabled = !model.busy) {
        val planned = day
        val reminder = alertDay
        val at = minute
        when {
            edit != null && edit !in data.vaccinePlans -> model.error = "La fecha cambió. Volvé a abrirla."
            name.isBlank() -> model.error = "Ingresá el nombre de la vacuna."
            planned == null -> model.error = "Elegí la fecha prevista."
            notify && (reminder == null || at == null) -> model.error = "Elegí el día y la hora del aviso."
            notify && !context.canRemindVaccine() -> model.error = "Habilitá las notificaciones o desactivá el aviso."
            else -> {
                val alert = if (notify && reminder != null && at != null) VaccineAlert(reminder, at) else null
                val next = VaccinePlan(name.trim(), planned, dose.trim(), place.trim(), note.trim(), alert)
                val error = next.schedulingError(System.currentTimeMillis(), edit)
                if (error != null) model.error = error
                else model.save(data.changeVaccinePlan(edit, next), "Fecha guardada")
            }
        }
    }
    if (edit != null) {
        TextButton(onClick = { deleting = true }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) {
            Text("Eliminar fecha", color = MaterialTheme.colorScheme.error)
        }
        if (deleting) Confirm("¿Eliminar esta fecha?", "Se quitará la fecha prevista y se cancelará su aviso.",
            "Eliminar", { deleting = false }) {
            deleting = false
            if (edit in data.vaccinePlans) model.save(data.changeVaccinePlan(edit, null), "Fecha eliminada")
        }
    }
}
