package com.marting94.registrobebe

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun Home(data: Journal, plan: Plan, now: Long, model: JournalModel, openMilk: () -> Unit,
         consultation: () -> Unit, openSleep: () -> Unit, medication: () -> Unit,
         vaccination: () -> Unit, health: () -> Unit, agenda: () -> Unit, growth: () -> Unit, report: () -> Unit, go: (Tab) -> Unit) {
    val features = data.features
    val actions = features.actions
    val events = data.events
    var handsFree by rememberSaveable { mutableStateOf(false) }
    if (handsFree && features.handsFree) {
        HandsFreeScreen(data, plan, now, model) { handsFree = false }
        return
    }
    val date = now.date()
    val today = remember(data, date) { data.today(date) }
    val next = plan.next
    val pump = plan.pumps.firstOrNull()?.takeIf { features.plan && Feature.PUMP in features }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(Modifier.padding(top = 16.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Hint(date.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es-AR")))
                    .replaceFirstChar { it.uppercase() })
                Text(data.profile.name.ifEmpty { "Hoy" }, fontSize = 32.sp, lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
            }
            FilledTonalIconButton(onClick = { model.sheet = Sheet.Settings },
                modifier = Modifier.semantics { contentDescription = "Perfil y ajustes" }) {
                Symbol(Glyph.PERSON)
            }
        }
        val timer = data.timer
        if (timer != null) TimerCard(timer, data, model, now)
        else if (features.plan) {
            Surface(onClick = { model.sheet = Sheet.Pick(next) }, color = pine,
                contentColor = Color.White, shape = RoundedCornerShape(26.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth().background(Brush.horizontalGradient(
                    listOf(Color(0xFF194F47), Color(0xFF28695D))))) {
                    val space = maxWidth.value / LocalDensity.current.fontScale
                    val art = when {
                        space >= 310 -> 116.dp
                        space >= 245 -> 82.dp
                        else -> 0.dp
                    }
                    if (art > 0.dp) Box(Modifier.align(Alignment.BottomEnd)) { SleepingSun(art) }
                    Column(Modifier.padding(start = 20.dp, top = 20.dp, bottom = 20.dp,
                        end = art.coerceAtLeast(20.dp))) {
                        val whenLabel = when {
                            data.lastFeed == null -> "Toma de referencia"
                            next.to < now -> "Toma pendiente"
                            else -> "Próxima toma"
                        }
                        Text(whenLabel, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFFD4F0E6))
                        if (next.from.date() != date) Text(next.from.dayLabel(date), fontSize = 14.sp)
                        Text(next.window, style = TextStyle(fontSize = if (space < 310) 27.sp else 30.sp, fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.9).sp, fontFeatureSettings = "tnum"), modifier = Modifier.padding(vertical = 6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(features.feedChoice(data.choices[next.key]?.feed)?.title ?: "Elegir tipo de toma", fontSize = 14.sp)
                            Symbol(Glyph.NEXT, 17)
                        }
                    }
                }
            }
        }
        if (features.feeds) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("Última toma", data.lastFeed?.let { "Hace ${elapsed(now - it.end)}" } ?: "Sin registro", Modifier.weight(1f))
                if (Feature.BREAST in features) Stat("Último pecho", data.lastBreast?.lastSide ?: "Sin registro", Modifier.weight(1f))
            }
        }
        if (pump != null) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { go(Tab.PLAN) }
                .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Symbol(Glyph.PUMP, 19, MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(7.dp))
                val day = if (pump.from.date() == date) "" else pump.from.dayLabel(date) + " "
                Hint("Extracción · $day${pump.window}", Modifier.weight(1f))
                Symbol(Glyph.NEXT, 18)
            }
        }
        if (features.feeds) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (actions.isNotEmpty()) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                Heading("Registrar")
                if (features.handsFree) TextButton(onClick = { handsFree = true }, enabled = !model.busy) {
                    Symbol(Glyph.VOICE, 18)
                    Spacer(Modifier.width(6.dp))
                    Text("Manos libres")
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (maxWidth.value / LocalDensity.current.fontScale < 316) 2 else 4
                Column {
                    actions.chunked(columns).forEach { group ->
                        Row(Modifier.fillMaxWidth()) {
                            group.forEach { kind ->
                                Action(kind, Modifier.weight(1f)) {
                                    model.openEntry(kind, data.slotFor(kind, plan, now))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (Feature.SLEEP in features || data.sleep != null) {
            SleepShortcut(data, model, now, openSleep)
            Spacer(Modifier.height(10.dp))
        }
        if (Feature.AGENDA in features) {
            AgendaShortcut(data, now, agenda)
            Spacer(Modifier.height(10.dp))
        }
        if (Feature.HEALTH in features) {
            HealthShortcut(data, model, date, health)
            Spacer(Modifier.height(10.dp))
        }
        if (Feature.MEDICINE in features) {
            MedicationShortcut(data, now, medication)
            Spacer(Modifier.height(10.dp))
        }
        if (Feature.VACCINE in features) {
            VaccinationShortcut(data, now.date(), vaccination)
            Spacer(Modifier.height(10.dp))
        }
        if (Feature.MILK_BANK in features) {
            MilkShortcut(remember(data) { data.milkBank().total }, openMilk)
            Spacer(Modifier.height(10.dp))
        }
        if (Feature.CONSULTATION in features) {
            Surface(onClick = consultation, shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Symbol(Glyph.QUESTION, 23, MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text("Consulta pediátrica", fontWeight = FontWeight.SemiBold)
                        val pending = remember(events) { events.count { it.consult } }
                        Hint(when (pending) {
                            0 -> "Observaciones, fotos y preguntas"
                            1 -> "1 pendiente"
                            else -> "$pending pendientes"
                        })
                    }
                    Symbol(Glyph.NEXT, 18, MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (Feature.GROWTH in features && !features.statistics) {
            GrowthShortcut(data, growth)
            Spacer(Modifier.height(10.dp))
        }
        if (features.report && Feature.CONSULTATION !in features && !features.statistics) {
            OutlinedButton(onClick = report, modifier = Modifier.fillMaxWidth()) {
                Symbol(Glyph.DOCUMENT, 18)
                Spacer(Modifier.width(6.dp))
                Text("Preparar informe PDF")
            }
        }
        if (!features.hasEvents && Feature.MILK_BANK !in features && Feature.GROWTH !in features) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Heading("Elegí qué querés registrar")
                    Hint("Tus registros se conservan. Volvé a mostrar las funciones que necesites.")
                    Primary("Personalizar funciones") { model.sheet = Sheet.Customize }
                }
            }
        }
        if (actions.isNotEmpty()) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                Heading("Resumen de hoy")
                if (features.statistics) TextButton(onClick = { go(Tab.STATS) }) {
                    Symbol(Glyph.CHART, 18)
                    Spacer(Modifier.width(5.dp))
                    Text("Estadísticas")
                }
            }
            Spacer(Modifier.height(4.dp))
            val counts = buildList {
                if (features.feeds) add(today.count { it.kind.isFeed }.toString() to "Tomas")
                if (Feature.PUMP in features) {
                    val total = today.filter { it.kind == Kind.PUMP }.sumOf { it.ml ?: 0 }
                    add("$total ml" to "Extraídos")
                }
                if (Feature.DIAPER in features) add(today.count { it.kind == Kind.DIAPER }.toString() to "Pañales")
            }
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    counts.forEachIndexed { index, (value, label) ->
                        if (index > 0) VerticalDivider(Modifier.height(34.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        Count(value, label, Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (features.recent && (events.isNotEmpty() || features.hasEvents)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading("Últimos registros", Modifier.weight(1f))
                TextButton(onClick = { go(Tab.HISTORY) }) { Text("Ver diario") }
            }
            if (events.isEmpty()) Hint("Tus registros van a aparecer acá.")
            events.take(3).forEach { EventRow(it, model, date) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable private fun Action(kind: Kind, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        KindBadge(kind, true)
        Spacer(Modifier.height(7.dp))
        Text(kind.title, fontWeight = FontWeight.Medium, fontSize = 13.sp,
            textAlign = TextAlign.Center, lineHeight = 17.sp, letterSpacing = (-0.25).sp)
    }
}

@Composable private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Hint(label)
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable private fun Count(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Hint(label)
    }
}

@Composable
private fun SleepingSun(art: Dp) {
    Canvas(Modifier.size(art)) {
        scale(size.width / 116f, pivot = Offset.Zero) {
            val sun = Color(0xFFFFD4A1)
            drawCircle(sun, 34f, Offset(66f, 63f))
            for (eye in listOf(47f, 67f)) {
                drawPath(Path().apply { moveTo(eye, 60f); quadraticTo(eye+4f,66f,eye+8f,60f) },
                    Color(0xFF614838), style = Stroke(2f, cap = StrokeCap.Round))
            }
            drawCircle(Color(0xFFEB9E7D), 4f, Offset(43f, 68f))
            drawCircle(Color(0xFFEB9E7D), 4f, Offset(78f, 68f))
            for ((x,y) in listOf(26f to 27f, 94f to 15f, 13f to 66f)) {
                drawPath(Path().apply {
                    moveTo(x,y-6); quadraticTo(x,y,x+5,y); quadraticTo(x,y,x,y+6)
                    quadraticTo(x,y,x-5,y); quadraticTo(x,y,x,y-6)
                }, Color(0xFFFFEABF))
            }
            drawPath(Path().apply {
                moveTo(0f,116f); cubicTo(18f,77f,45f,58f,116f,100f); lineTo(116f,116f)
            }, Color(0xFF508C7B))
            drawPath(Path().apply {
                moveTo(32f,116f); quadraticTo(59f,79f,116f,72f); lineTo(116f,116f)
            }, Color(0xFF90C1A7))
        }
    }
}

@Composable internal fun TimerCard(timer: NursingTimer, data: Journal, model: JournalModel, now: Long) {
    var discard by remember { mutableStateOf(false) }
    val seconds = timer.activeTime(now).coerceAtLeast(0) / 1000
    val paused = timer.runningSince == null
    Surface(shape = RoundedCornerShape(24.dp), color = pine, contentColor = Color.White) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pecho · ${timer.side}" + if (paused) " · En pausa" else "", Modifier.weight(1f))
                TextButton(onClick = { discard = true }) { Text("Descartar", color = Color.White) }
            }
            Text("%02d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60),
                style = TextStyle(fontFeatureSettings = "tnum", fontSize = 38.sp, fontWeight = FontWeight.Medium))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    val time = System.currentTimeMillis()
                    model.save(data.copy(timer = if (paused) timer.resume(time) else timer.pause(time)))
                }, enabled = !model.busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(6.dp)) {
                    Text(if (paused) "Reanudar" else "Pausar")
                }
                FilledTonalButton(onClick = {
                    model.save(data.copy(timer = timer.change(System.currentTimeMillis())))
                }, enabled = !model.busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(6.dp)) { Text("Cambiar lado") }
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                val event = timer.finish(System.currentTimeMillis())
                val error = event.error(System.currentTimeMillis())
                if (error != null) model.error = error
                else model.save(data.record(event, closeTimer = true), "Toma guardada")
            }, enabled = !model.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), colors = ButtonDefaults.buttonColors(
                containerColor = Color.White, contentColor = pine)) { Text("Finalizar y guardar") }
        }
    }
    if (discard) Confirm("¿Descartar esta toma?", "Se perderá el tiempo registrado.", "Descartar",
        { discard = false }) { model.save(data.copy(timer = null)) }
}
