package com.marting94.registrobebe

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalTime
import java.time.ZoneId

internal fun Int.minuteLabel(): String = LocalTime.of(this / 60, this % 60).toString()
internal fun Long.doseTime(now: Long) = "${dayLabel(now.date())} · ${time()}"

@Composable
internal fun MedicationShortcut(data: Journal, now: Long, open: () -> Unit) {
    val windows = remember(data, now / MINUTE) { data.medicationWindows(now) }
    val pending = windows.count { it.pending != null }
    val slot = windows.firstNotNullOfOrNull { it.visible }
    Surface(onClick = open, shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Symbol(Glyph.MEDICINE, 23, MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text("Medicamentos y suplementos", fontWeight = FontWeight.SemiBold)
                if (slot != null) Hint(when {
                    pending > 1 -> "$pending horarios sin confirmar"
                    pending == 1 -> "Sin confirmar · ${slot.at.doseTime(now)}"
                    else -> "Próximo horario · ${slot.at.doseTime(now)}"
                })
            }
            Symbol(Glyph.NEXT, 18, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun MedicationScreen(data: Journal, model: JournalModel, now: Long, back: () -> Unit) {
    var history by rememberSaveable { mutableStateOf(false) }
    val records = remember(data.events) { data.events.filter { it.dose != null } }
    val windows = remember(data, now / MINUTE) { data.medicationWindows(now) }
    val (current, closed) = windows.partition { !it.treatment.ended(now) }
    val context = LocalContext.current
    Column {
        PageHeader("Medicamentos y suplementos", back)
        LazyColumn(Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (current.isEmpty() && !history) item {
                Surface(shape = RoundedCornerShape(22.dp), contentColor = Color.White, color = Color(0xFF164951)) {
                    Column(Modifier.fillMaxWidth().background(Brush.horizontalGradient(
                        listOf(Color(0xFF164951), Color(0xFF216D72)))).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text("Registrar una dosis", fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
                                Text("Para una administración sin horario programado.", fontSize = 14.sp,
                                    color = Kind.MEDICINE.colors.first, lineHeight = 20.sp)
                            }
                            Symbol(Glyph.MEDICINE, 37, Kind.MEDICINE.colors.first)
                        }
                        Button(onClick = { model.openEntry(Kind.MEDICINE) }, enabled = !model.busy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White,
                                contentColor = Color(0xFF164951))) {
                            Symbol(Glyph.PLUS, 18)
                            Spacer(Modifier.width(6.dp))
                            Text("Dosis puntual", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            item {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    Options(listOf("Tratamientos", "Historial"), if (history) "Historial" else "Tratamientos") {
                        history = it == "Historial"
                    }
                    if (current.isNotEmpty() || history) TextButton(enabled = !model.busy,
                        onClick = { model.openEntry(Kind.MEDICINE) }) {
                        Symbol(Glyph.PLUS, 16)
                        Text("Dosis puntual")
                    }
                }
            }
            if (history) {
                if (records.isEmpty()) item { Hint("Acá vas a ver las dosis administradas y las omisiones que confirmes.") }
                items(records, key = { it.id }) { event ->
                    Surface(shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                            Hint(event.start.date().format(reportDate), Modifier.padding(top = 12.dp))
                            EventRow(event, model)
                        }
                    }
                }
            } else {
                item {
                    OutlinedButton(onClick = { model.sheet = Sheet.TreatmentForm() }, enabled = !model.busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Symbol(Glyph.PLUS, 19)
                        Spacer(Modifier.width(6.dp))
                        Text("Nuevo tratamiento")
                    }
                }
                if (current.isEmpty()) item {
                    Surface(shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Sin tratamientos activos", fontWeight = FontWeight.SemiBold)
                            Hint("Cargá la indicación del profesional para organizar horarios y activar avisos opcionales.")
                        }
                    }
                }
                items(current, key = { it.treatment.id }) { window ->
                    TreatmentCard(window, model, now)
                }
                if (current.any { it.treatment.alerts } && !context.canRemindMedication()) item {
                    Hint("Los avisos están bloqueados. Revisá las notificaciones de Registro Bebé en los ajustes de Android.")
                }
                if (closed.isNotEmpty()) {
                    item { Heading("Finalizados") }
                    items(closed, key = { it.treatment.id }) { TreatmentCard(it, model, now) }
                }
                item { Hint("Los horarios son los que cargaste. Revisá el historial y la indicación profesional ante una duda.") }
            }
        }
    }
}

private fun Treatment.scheduleLabel() = when {
    everyHours == null -> "Todos los días · " + minutes.joinToString(" · ") { it.minuteLabel() }
    fromActual -> "Cada $everyHours h desde la última administración"
    else -> "Cada $everyHours h desde el horario inicial"
}

@Composable
internal fun TreatmentCard(window: MedicationWindow, model: JournalModel, now: Long, readOnly: Boolean = false) {
    val plan = window.treatment
    val slot = window.visible
    val context = LocalContext.current
    val active = !plan.ended(now)
    val canPostpone = window.pending != null && context.canPostponeDose(window.pending)
    var pendingLater by remember(slot?.token) { mutableLongStateOf(0) }
    val later = if (canPostpone) maxOf(pendingLater, context.postponedUntil(slot!!.token)) else 0L
    Surface(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KindBadge(Kind.MEDICINE)
                Column(Modifier.weight(1f)) {
                    Hint(plan.type)
                    Text(plan.name, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                }
                if (readOnly) Hint(if (active) "En curso" else "Finalizado")
                else TextButton(onClick = { model.sheet = Sheet.TreatmentForm(plan) }, enabled = !model.busy) {
                    Text(if (active) "Editar" else "Ver")
                }
            }
            Text("Dosis indicada · ${plan.dose}", fontWeight = FontWeight.Medium)
            if (readOnly) Hint("Inicio · ${plan.firstDate.format(reportDate)}")
            Hint(plan.scheduleLabel())
            if (plan.zone != ZoneId.systemDefault().id) Hint("Horario de origen · ${plan.zone}")
            plan.lastDate?.let { Hint("Hasta el ${it.format(reportDate)} inclusive") }
            if (plan.instructions.isNotBlank()) Text(plan.instructions)
            window.previous?.let { event ->
                val status = if (event.dose!!.skipped) "Última omisión" else "Última administración"
                Hint("$status · ${event.start.doseTime(now)}")
            }
            if (active && slot != null) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Hint(if (window.pending != null) "Horario sin confirmar" else "Próximo horario")
                        Text(slot.at.doseTime(now), fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
                        if (later > now) Hint("Aviso pospuesto hasta las ${later.time()}")
                        else if (!plan.alerts) Hint("Avisos desactivados")
                        else if (context.canRemindMedication()) Hint("Avisos activos")
                        if (window.pending != null && window.next != null) Hint("Siguiente · ${window.next.at.doseTime(now)}")
                    }
                }
                if (!readOnly) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(enabled = !model.busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        onClick = { model.sheet = Sheet.Entry(Kind.MEDICINE, doseSlot = slot) }) {
                        Text(if (window.pending != null) "Administrado" else "Registrar una dosis ya dada")
                    }
                    if (window.pending != null) OutlinedButton(enabled = !model.busy,
                        onClick = { model.sheet = Sheet.Entry(Kind.MEDICINE, doseSlot = slot, omit = true) }) {
                        Text("Omitir")
                    }
                }
                if (!readOnly && canPostpone && later <= now) TextButton(onClick = {
                    context.sendBroadcast(context.postponeIntent(slot.token))
                    pendingLater = System.currentTimeMillis() + 10 * MINUTE
                }, modifier = Modifier.fillMaxWidth()) { Text("Posponer aviso 10 min") }
            } else if (active) Hint("Sin más horarios programados.")
        }
    }
}
