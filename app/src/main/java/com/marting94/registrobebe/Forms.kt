package com.marting94.registrobebe

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/uuuu")

@Composable
fun Confirm(title: String, message: String, action: String, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = { Text(message) },
        confirmButton = {
            TextButton(onClick = confirm) { Text(action, color = MaterialTheme.colorScheme.error) }
        }, dismissButton = { TextButton(onClick = dismiss) { Text("Cancelar") } })
}

@Composable
private fun DayButton(date: LocalDate?, label: String, modifier: Modifier, change: (LocalDate) -> Unit) {
    val context = LocalContext.current
    val value = date ?: LocalDate.now()
    OutlinedButton(onClick = {
        DatePickerDialog(context, { _, y, m, d -> change(LocalDate.of(y, m + 1, d)) },
            value.year, value.monthValue - 1, value.dayOfMonth).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }.show()
    }, modifier = modifier, contentPadding = PaddingValues(5.dp)) { Text(label) }
}

@Composable
private fun Moment(label: String, time: Long, change: (Long) -> Unit) {
    val context = LocalContext.current
    val value = time.local()
    Column {
        Hint(label)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayButton(time.date(), value.format(dateFormat), Modifier.weight(1.3f)) {
                change(it.atTime(value.toLocalTime()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
            }
            OutlinedButton(onClick = {
                TimePickerDialog(context, { _, h, m ->
                    change(value.withHour(h).withMinute(m).withSecond(0).withNano(0).toInstant().toEpochMilli())
                }, value.hour, value.minute, true).show()
            }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(5.dp)) { Text(time.time()) }
        }
    }
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier = Modifier, numeric: Boolean = false,
                  change: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = {
        if (!numeric || it.all(Char::isDigit)) change(it)
    }, label = { Text(label) }, singleLine = true, modifier = modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text))
}

@Composable
fun StartTimer(slot: Slot, data: Journal, model: JournalModel) {
    Heading("Iniciar cronómetro")
    Hint("Elegí el lado para empezar la toma de las ${slot.from.time()}.")
    data.lastBreast?.let { Hint("Último pecho · ${it.lastSide}") }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Kind.BREAST.options.forEach { side ->
            Button(onClick = {
                model.save(data.copy(timer = NursingTimer(System.currentTimeMillis(), side, slot = slot)))
            }, enabled = !model.busy && data.timer == null,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp), contentPadding = PaddingValues(8.dp)) {
                Text(side)
            }
        }
    }
}

@Composable
fun EntryForm(sheet: Sheet.Entry, data: Journal, model: JournalModel) {
    val kind = sheet.kind
    val edit = sheet.edit
    val breast = kind == Kind.BREAST
    var manual by rememberSaveable { mutableStateOf(edit != null || !breast) }
    var detail by rememberSaveable { mutableStateOf(edit?.detail.orEmpty()) }
    var ml by rememberSaveable { mutableStateOf(edit?.ml?.toString().orEmpty()) }
    var note by rememberSaveable { mutableStateOf(edit?.note.orEmpty()) }
    var consult by rememberSaveable { mutableStateOf(edit?.consult ?: false) }
    var color by rememberSaveable { mutableStateOf(edit?.color.orEmpty()) }
    var consistency by rememberSaveable { mutableStateOf(edit?.consistency.orEmpty()) }
    var linked by rememberSaveable { mutableStateOf(sheet.slot != null) }
    var deleting by remember { mutableStateOf(false) }
    var start by rememberSaveable { mutableLongStateOf(edit?.start ?: (System.currentTimeMillis() / MINUTE * MINUTE)) }
    var end by rememberSaveable { mutableLongStateOf(edit?.end ?: start) }
    var split by rememberSaveable { mutableStateOf<Long?>(null) }
    val original = edit?.segments.orEmpty()
    val multiple = original.size > 1
    var resetSegments by rememberSaveable { mutableStateOf(false) }
    var error by remember(detail, ml, start, end, split, resetSegments) { mutableStateOf<String?>(null) }
    val preserve = multiple && !resetSegments
    val slot = sheet.slot?.takeIf { linked }

    Heading(if (edit == null) kind.title else "Editar · ${kind.title}")
    if (breast && edit == null) {
        Options(listOf("Cronómetro", "Carga manual"), if (manual) "Carga manual" else "Cronómetro") {
            manual = it == "Carga manual"
        }
        data.lastBreast?.let { Hint("Último pecho · ${it.lastSide}") }
    }
    if (preserve) {
        Hint("Tramos registrados")
        original.forEach { Text("${it.side} · ${it.start.time()} – ${it.end.time()}") }
        TextButton(onClick = { resetSegments = true }) { Text("Reemplazar tramos") }
    } else {
        Column {
            Hint(when (kind) {
                Kind.BREAST -> "Pecho inicial"
                Kind.BOTTLE -> "Tipo de leche"
                Kind.PUMP -> "Lado"
                Kind.DIAPER -> "Contenido"
            })
            Options(kind.options, detail) { detail = it }
        }
    }
    if (sheet.slot != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = linked, onCheckedChange = { linked = it })
            Hint("Vincular al turno de ${sheet.slot.from.dayLabel(LocalDate.now()).lowercase()} · ${sheet.slot.window}")
        }
    }
    if (!manual) {
        Primary("Iniciar toma", enabled = detail.isNotEmpty() && !model.busy) {
            model.save(data.copy(timer = NursingTimer(System.currentTimeMillis(), detail, slot = slot)))
        }
        return
    }
    if (kind.hasVolume) Field(if (kind == Kind.PUMP) "Total extraído (ml)" else "Cantidad (ml)", ml,
        numeric = true) { ml = it }
    Moment(if (kind == Kind.DIAPER) "Fecha y hora" else "Inicio", start) {
        val same = start == end
        start = it
        if (same && it > end) end = it
    }
    if (kind != Kind.DIAPER) {
        Moment("Fin", end) { end = it }
        if (end > start && !preserve) Hint("Duración · ${elapsed(end - start)}")
    }
    if (breast && !preserve) {
        if (split == null) {
            TextButton(onClick = { split = start + (end - start) / 2 }) { Text("+ Agregar el otro pecho") }
        } else {
            Moment("Cambio de lado", split!!) { split = it }
            TextButton(onClick = { split = null }) { Text("Quitar cambio de lado") }
        }
    }
    if (kind == Kind.DIAPER) {
        Field("Color (opcional)", color) { color = it }
        Field("Consistencia (opcional)", consistency) { consistency = it }
    }
    Field("Nota (opcional)", note) { note = it }
    PhotoField(sheet, model)
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .toggleable(consult, enabled = !model.busy, role = Role.Checkbox) { consult = it },
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = consult, onCheckedChange = null)
        Spacer(Modifier.width(12.dp))
        Text("Consultar al pediatra")
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Primary(if (edit == null) "Guardar" else "Guardar cambios", enabled = !model.busy) {
        val parts = when {
            !breast -> emptyList()
            preserve -> original.mapIndexed { index, segment ->
                segment.copy(start = if (index == 0) start else segment.start,
                    end = if (index == original.lastIndex) end else segment.end)
            }
            split == null -> listOf(Segment(detail, start, end))
            else -> listOf(Segment(detail, start, split!!),
                Segment(kind.options.first { it != detail }, split!!, end))
        }
        val value = (edit ?: Care(kind, start, slot = slot?.key, plannedFrom = slot?.from, plannedTo = slot?.to))
            .copy(start = start, end = if (kind == Kind.DIAPER) start else end, ml = ml.toIntOrNull(),
                detail = detail, note = note.trim(), color = color.trim(), consistency = consistency.trim(),
                segments = parts, photoId = sheet.photoId, consult = consult)
        error = value.error(System.currentTimeMillis())
        if (error == null) model.save(data.record(value), "Registro guardado")
    }
    if (edit != null) {
        TextButton(onClick = { deleting = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Eliminar registro", color = MaterialTheme.colorScheme.error)
        }
        if (deleting) Confirm("¿Eliminar registro?",
            if (edit.photoId != null) "También se eliminará la foto guardada en la app."
            else "Se quitará del diario y se actualizará el plan.",
            "Eliminar", { deleting = false }) {
            model.save(data.copy(events = data.events - edit), "Registro eliminado")
        }
    }
}

@Composable
fun SettingsForm(data: Journal, model: JournalModel) {
    val p = data.profile
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(p.name) }
    var birth by rememberSaveable { mutableStateOf(p.birth) }
    var min by rememberSaveable { mutableStateOf(p.minMinutes.toString()) }
    var max by rememberSaveable { mutableStateOf(p.maxMinutes.toString()) }
    var reminders by rememberSaveable { mutableStateOf(p.reminders && context.canNotify()) }
    var denied by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        reminders = it
        denied = !it
    }
    Heading("Perfil y ajustes")
    val edited = name != p.name || birth != p.birth || min != p.minMinutes.toString() ||
        max != p.maxMinutes.toString() || reminders != (p.reminders && context.canNotify())
    OutlinedButton(onClick = { model.openBackups() }, enabled = !edited && !model.busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Symbol(Glyph.BACKUP, 20)
        Spacer(Modifier.width(8.dp))
        Text("Copias de seguridad")
    }
    if (edited) Hint("Guardá los ajustes antes de abrir las copias de seguridad.")
    Field("Nombre o apodo", name) { name = it }
    val date = birth.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }
    Hint("Fecha de nacimiento")
    DayButton(date, date?.format(dateFormat) ?: "Elegir fecha", Modifier.fillMaxWidth()) { birth = it.toString() }
    Heading("Intervalo entre tomas")
    Hint("Se cuenta desde el fin real de la última toma.")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Field("Mínimo (min)", min, Modifier.weight(1f), true) { min = it }
        Field("Máximo (min)", max, Modifier.weight(1f), true) { max = it }
    }
    val lower = min.toIntOrNull() ?: 0
    val upper = max.toIntOrNull() ?: 0
    val valid = lower > 0 && upper >= lower && upper <= 1440
    if (valid) Hint("Entre ${elapsed(lower * MINUTE)} y ${elapsed(upper * MINUTE)}")
    else Text("Ingresá entre 1 y 1440 minutos, con el mínimo primero.", color = MaterialTheme.colorScheme.error)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Avisos de tomas y extracciones", Modifier.weight(1f))
        Switch(checked = reminders, onCheckedChange = {
            if (it && Build.VERSION.SDK_INT >= 33 && !context.canNotify()) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                reminders = it && context.canNotify()
                denied = it && !reminders
            }
        })
    }
    Hint(if (denied) "Podés habilitar las notificaciones en los ajustes de Android."
        else "Los avisos son orientativos. Android puede demorarlos para ahorrar batería.")
    val widgets = context.getSystemService(AppWidgetManager::class.java)
    if (widgets.isRequestPinAppWidgetSupported) {
        OutlinedButton(onClick = {
            widgets.requestPinAppWidget(ComponentName(context, CareWidget::class.java), null, null)
        }, modifier = Modifier.fillMaxWidth()) { Text("Agregar widget a la pantalla de inicio") }
    }
    Hint("El diario se guarda en este celular. Hacé una copia antes de desinstalar la app o cambiar de celular.")
    Primary("Guardar ajustes", enabled = valid && !model.busy) {
        model.save(data.copy(profile = p.copy(name = name.trim(), birth = birth, minMinutes = lower,
            maxMinutes = upper, reminders = reminders)), "Ajustes guardados")
    }
}
