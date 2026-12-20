package com.marting94.registrobebe

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val nightInk = Color(0xFF313864)
private val sleepDate = DateTimeFormatter.ofPattern("dd/MM")
private val SleepTimer?.action get() = when {
    this == null -> "Se durmió"
    savedAt != null -> "Revisar"
    else -> "Se despertó"
}

private fun JournalModel.toggleSleep(data: Journal, type: String? = null) {
    if (busy || journal !== data) return
    val now = System.currentTimeMillis()
    val timer = data.sleep
    when {
        timer == null -> save(data.startSleep(now, type ?: sleepSuggestion(now)), "Cronómetro de sueño iniciado")
        timer.savedAt != null || timer.start >= now -> sheet = Sheet.SleepTiming
        else -> save(data.finishSleep(now), "Sueño guardado · ${elapsed(now - timer.start)}")
    }
}

@Composable
internal fun SleepShortcut(data: Journal, model: JournalModel, now: Long, open: () -> Unit) {
    val timer = data.sleep
    val last = remember(data.events) { data.events.filter { it.kind == Kind.SLEEP }.maxOfOrNull { it.end } }
    Surface(onClick = open, shape = RoundedCornerShape(18.dp), color = Kind.SLEEP.colors.first,
        contentColor = nightInk) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Symbol(Glyph.SLEEP, 24)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Sueño", fontWeight = FontWeight.SemiBold)
                    Symbol(Glyph.NEXT, 17)
                }
                Text(when {
                    timer?.savedAt != null -> "Fin pendiente"
                    timer != null -> "${timer.type} · ${timer.clock(now)}"
                    last != null -> "Despertó ${last.dayLabel(now.date()).lowercase()} ${last.time()}"
                    else -> "Ver rutina"
                }, fontSize = 13.sp, lineHeight = 17.sp)
            }
            Button(onClick = { model.toggleSleep(data) }, enabled = !model.busy,
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = nightInk, contentColor = Color.White)) {
                Text(timer.action)
            }
        }
    }
}

@Composable
internal fun SleepScreen(data: Journal, model: JournalModel, now: Long, day: LocalDate, initialLength: Int,
                         choose: (LocalDate) -> Unit, back: () -> Unit) {
    val today = now.date()
    val zone = ZoneId.systemDefault()
    val groups = remember(data.events, day, zone) { data.events.sleepGroups(day, zone) }
    Column {
        PageHeader("Sueño", back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (Feature.SLEEP in data.features || data.sleep != null) item { SleepControls(data, model, now) }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { choose(day.minusDays(1)) },
                        modifier = Modifier.semantics { contentDescription = "Día anterior" }) { Symbol(Glyph.PREVIOUS) }
                    val label = when (day) {
                        today -> "Hoy · ${day.format(sleepDate)}"
                        today.minusDays(1) -> "Ayer · ${day.format(sleepDate)}"
                        else -> day.format(reportDate)
                    }
                    DayButton(day, label, Modifier.weight(1f), choose)
                    IconButton(onClick = { choose(day.plusDays(1)) }, enabled = day < today,
                        modifier = Modifier.semantics { contentDescription = "Día siguiente" }) { Symbol(Glyph.NEXT) }
                    if (day != today) TextButton(onClick = { choose(today) }) { Text("Hoy") }
                }
                SleepTimeline(data, day, now, zone)
            }
            item {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    Heading("Tramos de sueño")
                    if (Feature.SLEEP in data.features) TextButton(onClick = {
                        model.sheet = Sheet.Entry(Kind.SLEEP, sleepDay = day.toEpochDay())
                    },
                        enabled = !model.busy) {
                        Symbol(Glyph.PLUS, 18)
                        Spacer(Modifier.width(4.dp))
                        Text("Carga manual")
                    }
                }
                if (groups.isEmpty()) Hint("Todavía no hay tramos guardados para este día.")
            }
            for (group in groups) {
                item {
                    Surface(shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                            val first = group.entries.first()
                            if (first.detail == NIGHT) {
                                val date = first.start.nightDate(zone).format(sleepDate)
                                Text("Noche del $date · ${elapsed(group.duration)}",
                                    Modifier.padding(top = 12.dp), fontWeight = FontWeight.SemiBold)
                                Hint(when (group.wakes) {
                                    0 -> "Sin despertares intermedios"
                                    1 -> "1 despertar intermedio"
                                    else -> "${group.wakes} despertares intermedios"
                                })
                            }
                            group.entries.forEachIndexed { index, entry ->
                                if (index > 0) {
                                    val gap = entry.start - group.entries[index - 1].end
                                    if (gap > 0) Hint("Tiempo despierto · ${elapsed(gap)}")
                                }
                                EventRow(entry, model)
                            }
                        }
                    }
                }
            }
            item { SleepTrends(data, day, zone, initialLength) }
            if (Feature.SLEEP in data.features) item { SleepNotice(data, model) }
        }
    }
}

@Composable
private fun SleepControls(data: Journal, model: JournalModel, now: Long) {
    val timer = data.sleep
    var type by rememberSaveable(timer?.start) { mutableStateOf<String?>(null) }
    val suggestion = sleepSuggestion(now)
    Surface(shape = RoundedCornerShape(24.dp), contentColor = Color.White, color = nightInk) {
        Column(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(nightInk, Color(0xFF535C99))))
            .padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    if (timer == null) {
                        Text("Registrar ahora", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                        Text("Sugerencia según la hora · $suggestion", fontSize = 14.sp, color = Kind.SLEEP.colors.first)
                    } else {
                        Text(if (timer.savedAt == null) "${timer.type} en curso" else "Confirmá cuándo despertó")
                        Text(timer.clock(now), style = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"))
                        Text("Desde ${timer.start.dayLabel(now.date()).lowercase()} a las ${timer.start.time()}",
                            fontSize = 14.sp, color = Kind.SLEEP.colors.first)
                    }
                }
                Symbol(Glyph.SLEEP, 40, Color(0xFFFFE4A0))
            }
            if (timer == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Kind.SLEEP.options.forEach { label ->
                        val selected = (type ?: suggestion) == label
                        FilterChip(selected, { type = label }, label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(labelColor = Color.White,
                                selectedContainerColor = Kind.SLEEP.colors.first, selectedLabelColor = nightInk))
                    }
                }
            }
            Button(onClick = { model.toggleSleep(data, type) }, enabled = !model.busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = nightInk)) {
                Text(timer.action, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            if (timer != null && timer.savedAt == null) {
                TextButton(onClick = { model.sheet = Sheet.SleepTiming }, modifier = Modifier.fillMaxWidth()) {
                    Text("Corregir horario o tipo", color = Color.White)
                }
            }
        }
    }
}

@Composable
internal fun SleepTimingForm(data: Journal, model: JournalModel) {
    val timer = data.sleep ?: return
    val restored = timer.savedAt != null
    var start by rememberSaveable { mutableLongStateOf(timer.start) }
    var end by rememberSaveable { mutableLongStateOf(timer.savedAt ?: System.currentTimeMillis()) }
    var type by rememberSaveable { mutableStateOf(timer.type) }
    var close by rememberSaveable { mutableStateOf(restored) }
    var discard by remember { mutableStateOf(false) }
    Heading(if (restored) "Revisar sueño de la copia" else "Corregir sueño")
    if (restored) Hint("La copia se hizo mientras dormía. Confirmá la hora real en que se despertó.")
    Options(Kind.SLEEP.options, type) { type = it }
    Moment("Se durmió", start) { start = it }
    if (!restored) {
        Row(Modifier.fillMaxWidth().toggleable(close, role = Role.Checkbox) { close = it },
            verticalAlignment = Alignment.CenterVertically) {
            Checkbox(close, null)
            Text("Ya se despertó", Modifier.padding(start = 10.dp))
        }
    }
    if (close) {
        Moment("Se despertó", end) { end = it }
        if (end > start) Hint("Duración · ${elapsed(end - start)}")
    }
    Primary(if (close) "Guardar sueño" else "Guardar cambios", enabled = !model.busy) {
        val next = if (close) data.copy(sleep = null).record(Care(Kind.SLEEP, start, end, type))
            else data.copy(sleep = SleepTimer(start, type))
        val error = next.sleepError(System.currentTimeMillis())
        if (error != null) model.error = error else model.save(next, if (close) "Sueño guardado" else "Sueño actualizado")
    }
    TextButton(onClick = { discard = true }, modifier = Modifier.fillMaxWidth()) {
        Text("Descartar cronómetro", color = MaterialTheme.colorScheme.error)
    }
    if (discard) Confirm("¿Descartar este sueño?", "Se perderá el tiempo de este tramo.", "Descartar",
        { discard = false }) { model.save(data.copy(sleep = null), "Cronómetro descartado") }
}

@Composable
private fun SleepNotice(data: Journal, model: JournalModel) {
    val context = LocalContext.current
    val enabled = data.profile.sleepNotice && context.canNotify()
    val noticePermission = "Para ver el cronómetro, habilitá las notificaciones de Registro Bebé en Android."
    fun change(value: Boolean) {
        val current = model.journal ?: return
        if (value && !context.canNotify()) {
            model.error = noticePermission
        } else model.save(current.copy(profile = current.profile.copy(sleepNotice = value)))
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) change(true)
        else model.error = noticePermission
    }
    Row(Modifier.fillMaxWidth().toggleable(enabled, !model.busy, Role.Switch) {
        if (it && Build.VERSION.SDK_INT >= 33 && !context.canNotify()) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else change(it)
    }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Aviso de sueño", fontWeight = FontWeight.SemiBold)
            Hint("Mostrá el cronómetro en una notificación silenciosa mientras duerme.")
        }
        Switch(enabled, onCheckedChange = null)
    }
}
