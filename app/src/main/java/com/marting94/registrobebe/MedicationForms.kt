package com.marting94.registrobebe

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

@Composable
internal fun PlannedDate(day: Long?, label: String, base: Long, change: (Long) -> Unit) {
    val date = LocalDate.ofEpochDay(day ?: base)
    val context = LocalContext.current
    OutlinedButton(onClick = {
        DatePickerDialog(context, { _, y, m, d -> change(LocalDate.of(y, m + 1, d).toEpochDay()) },
            date.year, date.monthValue - 1, date.dayOfMonth).show()
    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Symbol(Glyph.CALENDAR, 18)
        Spacer(Modifier.width(8.dp))
        Text(if (day == null) label else "$label · ${date.format(reportDate)}")
    }
}

@Composable
private fun ScheduleTimes(times: List<Int>, multiple: Boolean, change: (List<Int>) -> Unit) {
    val context = LocalContext.current
    fun choose(index: Int?) {
        val initial = index?.let { times[it] } ?: (LocalTime.now().toSecondOfDay() / 60)
        TimePickerDialog(context, { _, hour, minute ->
            val values = times.toMutableList()
            val time = hour * 60 + minute
            if (index == null) values.add(time) else values[index] = time
            change(values.sorted())
        }, initial / 60, initial % 60, true).show()
    }
    Column {
        Hint(if (multiple) "Horarios de cada día" else "Hora de inicio")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            times.forEachIndexed { i, time ->
                OutlinedButton(onClick = { choose(i) }, contentPadding = PaddingValues(12.dp)) {
                    Symbol(Glyph.CLOCK, 17)
                    Spacer(Modifier.width(6.dp))
                    Text(time.minuteLabel())
                }
                if (multiple && times.size > 1) {
                    TextButton(onClick = { change(times.filterIndexed { index, _ -> index != i }) }) {
                        Text("Quitar ${time.minuteLabel()}")
                    }
                }
            }
            if (multiple || times.isEmpty()) TextButton(onClick = { choose(null) }) {
                Text(if (times.isEmpty()) "Elegir hora" else "+ Agregar hora")
            }
        }
    }
}

@Composable
internal fun TreatmentForm(edit: Treatment?, data: Journal, model: JournalModel) {
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    var type by rememberSaveable { mutableStateOf(edit?.type ?: Kind.MEDICINE.options.first()) }
    var name by rememberSaveable { mutableStateOf(edit?.name.orEmpty()) }
    var dose by rememberSaveable { mutableStateOf(edit?.dose.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(edit?.instructions.orEmpty()) }
    var start by rememberSaveable { mutableLongStateOf(edit?.startDay ?: LocalDate.now().toEpochDay()) }
    var end by rememberSaveable { mutableStateOf(edit?.endDay) }
    var times by rememberSaveable { mutableStateOf(edit?.minutes.orEmpty()) }
    var interval by rememberSaveable { mutableStateOf(edit?.everyHours != null) }
    var hours by rememberSaveable { mutableStateOf(edit?.everyHours?.toString().orEmpty()) }
    var actual by rememberSaveable { mutableStateOf(edit?.fromActual ?: false) }
    var alerts by rememberSaveable { mutableStateOf(edit?.alerts ?: false) }
    var denied by remember { mutableStateOf(false) }
    var finish by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        alerts = it && context.canRemindMedication()
        denied = !alerts
    }
    val linked = edit != null && data.events.any { it.dose?.treatmentId == edit.id }
    val ended = edit?.ended(now) == true
    Heading(when {
        edit == null -> "Nuevo tratamiento"
        ended -> "Tratamiento finalizado"
        else -> "Editar tratamiento"
    })
    if (edit?.finished == true) {
        Text("${edit.type} · ${edit.name}", fontWeight = FontWeight.SemiBold)
        Hint("Dosis indicada · ${edit.dose}")
        Hint("Inicio · ${edit.firstDate.format(reportDate)}")
        if (edit.instructions.isNotBlank()) Text(edit.instructions)
    } else {
        Options(Kind.MEDICINE.options, type) { type = it }
        Field("Nombre", name) { name = it }
        Field("Dosis indicada y unidad", dose) { dose = it }
        Hint("Copiá la indicación del profesional, incluida la unidad. La app no calcula dosis.")
        if (edit != null && edit.zone != ZoneId.systemDefault().id) Hint("Los horarios de este tratamiento usan la zona ${edit.zone}.")
        Heading("Frecuencia")
        Options(listOf("Horarios diarios", "Por intervalo"), if (interval) "Por intervalo" else "Horarios diarios") {
            interval = it == "Por intervalo"
        }
        if (interval) {
            Field("Cada cuántas horas", hours, numeric = true) { hours = it }
            Hint("Contar desde")
            Options(listOf("Horario original", "Hora real"), if (actual) "Hora real" else "Horario original") {
                actual = it == "Hora real"
            }
            Hint(if (actual) "El intervalo se cuenta desde la hora real. Si el aviso queda pendiente, el siguiente espera tu confirmación."
                else "Los horarios se mantienen aunque registres una dosis más tarde.")
        }
        PlannedDate(start, "Inicio", start) { start = it }
        ScheduleTimes(if (interval) times.take(1) else times, !interval) { times = it }
        PlannedDate(end, if (end == null) "Último día (opcional)" else "Último día", start) { end = it }
        if (end == null) Hint("Sin fecha final. Podés finalizarlo cuando corresponda.")
        else TextButton(onClick = { end = null }) { Text("Quitar fecha final") }
        Field("Indicaciones o nota (opcional)", note) { note = it }
        Row(Modifier.fillMaxWidth().toggleable(alerts, role = Role.Switch) { enable ->
            denied = false
            when {
                !enable -> alerts = false
                context.canRemindMedication() -> alerts = true
                Build.VERSION.SDK_INT >= 33 -> launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> denied = true
            }
        }, verticalAlignment = Alignment.CenterVertically) {
            Text("Avisos de este tratamiento", Modifier.weight(1f))
            Switch(alerts, onCheckedChange = null)
        }
        Hint(if (denied || alerts && !context.canRemindMedication())
            "Habilitá las notificaciones de medicación en los ajustes de Android."
            else "Los avisos son opcionales. Android puede demorarlos. Posponer solo mueve el aviso.")
        if (linked) Hint("Los cambios conservan los registros anteriores con sus dosis originales.")
        Primary(if (edit == null) "Guardar tratamiento" else "Guardar cambios", enabled = !model.busy) {
            val at = System.currentTimeMillis()
            val plan = Treatment(name.trim(), type, dose.trim(), start,
                if (interval) times.take(1) else times, end, if (interval) hours.toIntOrNull() ?: 0 else null,
                fromActual = interval && actual, alerts = alerts,
                alertsFrom = if (edit?.alerts == true && alerts) edit.alertsFrom else at / MINUTE * MINUTE,
                instructions = note.trim(), id = edit?.id ?: UUID.randomUUID().toString(),
                zone = edit?.zone ?: ZoneId.systemDefault().id, revision = (edit?.revision ?: -1) + 1)
            val error = plan.error()
            if (error != null) model.error = error
            else model.save(data.treatmentChange(plan), "Tratamiento guardado")
        }
    }
    if (edit != null) {
        if (!ended) TextButton(onClick = { finish = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Finalizar tratamiento")
        }
        if (!linked) TextButton(onClick = { remove = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Eliminar tratamiento", color = MaterialTheme.colorScheme.error)
        }
        if (finish) Confirm("¿Finalizar ${edit.name}?", "Se cancelarán los avisos. El historial se conserva.",
            "Finalizar", { finish = false }) {
            model.save(data.treatmentChange(edit.copy(finished = true, alerts = false)), "Tratamiento finalizado")
        }
        if (remove) Confirm("¿Eliminar ${edit.name}?", "Se quitará este tratamiento y sus avisos.",
            "Eliminar", { remove = false }) {
            model.save(data.copy(treatments = data.treatments - edit), "Tratamiento eliminado")
        }
    }
}

@Composable
internal fun DoseForm(sheet: Sheet.Entry, data: Journal, model: JournalModel) {
    val edit = sheet.edit
    val previous = edit?.dose
    val slot = sheet.doseSlot
    val plan = slot?.treatment
    val linked = slot != null || previous?.treatmentId != null
    var name by rememberSaveable { mutableStateOf(previous?.name ?: plan?.name.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(edit?.detail ?: plan?.type ?: Kind.MEDICINE.options.first()) }
    var amount by rememberSaveable { mutableStateOf(previous?.amount ?: plan?.dose.orEmpty()) }
    var skipped by rememberSaveable { mutableStateOf(previous?.skipped ?: sheet.omit) }
    var at by rememberSaveable { mutableLongStateOf(edit?.start ?: System.currentTimeMillis() / MINUTE * MINUTE) }
    var note by rememberSaveable { mutableStateOf(edit?.note.orEmpty()) }
    var consult by rememberSaveable { mutableStateOf(edit?.consult ?: false) }
    var delete by remember { mutableStateOf(false) }
    val readings = remember(data.events, edit) { edit?.let { data.linkedReadings(it.id) }.orEmpty() }
    Heading(when {
        edit != null -> "Editar registro"
        skipped -> "Confirmar omisión"
        linked -> "Confirmar administración"
        else -> "Dosis puntual"
    })
    if (linked) {
        val scheduled = slot?.at ?: previous!!.scheduled!!
        val indicated = plan?.dose ?: previous!!.indicated!!
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("$type · $name", fontWeight = FontWeight.SemiBold)
                Text("Dosis indicada · $indicated")
                Hint("Horario previsto · ${scheduled.date().format(reportDate)} · ${scheduled.time()}")
                if (plan != null && plan.instructions.isNotBlank()) Hint(plan.instructions)
                if (scheduled > System.currentTimeMillis()) Hint("Este horario todavía no llegó. Revisá la fecha antes de guardar.")
            }
        }
        if (edit != null) Options(listOf("Administrado", "Omitida"), if (skipped) "Omitida" else "Administrado") {
            skipped = it == "Omitida"
        }
    } else {
        Options(Kind.MEDICINE.options, type) { type = it }
        Field("Nombre", name) { name = it }
        Hint("Este registro no modifica los horarios de un tratamiento.")
    }
    val last = remember(data.events, name, edit?.id) {
        data.events.firstOrNull { it.id != edit?.id && it.dose?.skipped == false &&
            it.dose.name.equals(name.trim(), ignoreCase = true) }
    }
    if (last != null) Hint("Última administración · ${last.start.doseTime(System.currentTimeMillis())} · ${last.dose!!.amount}")
    if (!skipped) Field("Dosis administrada y unidad", amount) { amount = it }
    else Hint("Esta dosis quedará como omitida. No se contará como administrada.")
    LinkedReadings(readings, skipped)
    Moment(if (skipped) "Fecha y hora de la omisión" else "Fecha y hora real", at) { at = it }
    Field(if (skipped) "Motivo (opcional)" else "Nota (opcional)", note) { note = it }
    PhotoField(sheet, model)
    edit?.answer?.let { AnswerText(it) }
    if (Feature.CONSULTATION in data.features || edit?.consult == true) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(consult, role = Role.Checkbox) { consult = it },
            verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = consult, onCheckedChange = null)
            Text("Consultar al pediatra", Modifier.padding(start = 10.dp))
        }
    }
    Primary(when {
        edit != null -> "Guardar cambios"
        skipped -> "Confirmar omisión"
        else -> "Guardar administración"
    }, enabled = !model.busy) {
        val dose = when {
            slot != null -> slot.snapshot(amount.trim(), skipped)
            previous?.treatmentId != null -> previous.copy(
                amount = if (skipped) previous.indicated!! else amount.trim(), skipped = skipped)
            else -> Dose(name.trim(), amount.trim())
        }
        val event = (edit ?: Care(Kind.MEDICINE, at)).copy(start = at, end = at, detail = type, dose = dose,
            note = note.trim(), consult = consult, photoId = sheet.photoId)
        val error = data.doseError(event, slot, System.currentTimeMillis())
        if (error != null) model.error = error
        else model.save(data.recordDose(event), if (skipped) "Omisión registrada" else "Administración guardada")
    }
    if (edit != null) {
        TextButton(onClick = { delete = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Eliminar registro", color = MaterialTheme.colorScheme.error)
        }
        if (delete) Confirm("¿Eliminar este registro?",
            "Se eliminará del historial junto con su foto y respuesta. Se volverán a calcular los avisos." +
                unlinkNotice(readings),
            "Eliminar", { delete = false }) {
            model.save(data.removeHealthTarget(edit), "Registro eliminado")
        }
    }
}
