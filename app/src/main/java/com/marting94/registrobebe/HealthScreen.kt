package com.marting94.registrobebe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.ZoneId

@Composable
internal fun HealthShortcut(data: Journal, model: JournalModel, today: LocalDate, open: () -> Unit) {
    val last = remember(data.events) { data.events.firstOrNull { it.health != null } }
    Surface(onClick = open, shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Symbol(Glyph.HEALTH, 24, MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(Kind.HEALTH.title, fontWeight = FontWeight.SemiBold)
                Hint(if (last == null) "Controles y evolución"
                    else "${last.health!!.title} · ${last.start.dayLabel(today)} · ${last.start.time()}")
            }
            FilledTonalIconButton(onClick = { model.openEntry(Kind.HEALTH) },
                modifier = Modifier.semantics { contentDescription = "Registrar temperatura o síntomas" }) {
                Symbol(Glyph.PLUS, 20)
            }
        }
    }
}

private val ranges = linkedMapOf("Hoy" to 1, "7 días" to 7, "30 días" to 30, "Todo" to null)

@Composable
internal fun HealthScreen(data: Journal, model: JournalModel, today: LocalDate, back: () -> Unit) {
    var range by rememberSaveable { mutableStateOf("7 días") }
    var context by rememberSaveable { mutableStateOf(true) }
    val zone = ZoneId.systemDefault()
    val period = remember(data.events, today, range, context, zone) {
        val from = ranges[range]?.let { today.minusDays(it.toLong() - 1) }
        data.healthPeriod(from, today, context, zone)
    }
    val hasTargets = remember(data.events) { data.events.any { it.healthTarget } }
    Column {
        PageHeader(Kind.HEALTH.title, back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (Feature.HEALTH in data.features) item {
                Primary("Registrar control") { model.openEntry(Kind.HEALTH) }
            }
            item { Options(ranges.keys.toList(), range) { range = it } }
            item {
                if (period.temperatures.isNotEmpty()) {
                    TemperatureCard(period.temperatures)
                } else {
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Symbol(Glyph.HEALTH, 28)
                            Heading(if (period.readings.isEmpty()) "Sin controles en este período" else "Síntomas sin temperatura")
                            Text("Podés anotar síntomas aunque no tengas una medición. Con dos temperaturas vas a ver el gráfico.")
                        }
                    }
                }
            }
            item {
                Heading("Cronología", Modifier.padding(top = 6.dp))
                if (hasTargets) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .toggleable(context, role = Role.Switch) { context = it },
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("Mostrar medicación y vacunas", Modifier.weight(1f))
                        Switch(checked = context, onCheckedChange = null)
                    }
                    if (context) Hint("Solo las dosis administradas y las vacunas aplicadas. Los vínculos se eligen a mano.")
                }
            }
            period.timeline.forEach { (date, events) ->
                item { Text(date.dayLabel(today), color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp)) }
                items(events, key = { it.id }) { event ->
                    Surface(shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                            EventRow(event, model)
                            if (event.health != null && event.photoIds.isNotEmpty()) {
                                PhotoStrip(model.photos, event.photoIds)
                                Spacer(Modifier.height(14.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemperatureCard(events: List<Care>) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val sample = events.firstOrNull { it.id == chosen } ?: events.last()
    val reading = checkNotNull(sample.health)
    val mint = Color(0xFFA6F1D4)
    Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFF16483E), contentColor = Color.White) {
        Column(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF17483F), Color(0xFF21675F))))
            .padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (sample == events.last()) "Última temperatura" else "Medición seleccionada",
                fontWeight = FontWeight.Medium, color = mint)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(reading.temperatureLabel.orEmpty(), fontSize = 30.sp, fontWeight = FontWeight.Bold)
                if (reading.site.isNotBlank()) Text(reading.site)
            }
            Text(sample.recordStamp(), fontSize = 14.sp)
            if (events.size == 1) {
                Text("Con otra medición vas a poder ver la evolución.", fontSize = 14.sp)
            } else {
                TemperaturePlot(events, sample, mint) { chosen = it.id }
                Text("Tocá un punto para ver la medición.", fontSize = 13.sp, color = mint)
            }
        }
    }
}

@Composable
private fun TemperaturePlot(events: List<Care>, selected: Care, mint: Color, choose: (Care) -> Unit) {
    val scale = remember(events) { TemperatureScale(events.mapNotNull { it.temperatureSample() }) }
    val min = scale.min
    val max = scale.max
    val first = events.first()
    val last = events.last()
    val sameDay = first.recordDate() == last.recordDate()
    fun label(event: Care) = if (sameDay) event.start.time() else event.recordDate().format(reportDate)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.height(108.dp), verticalArrangement = if (min == max) Arrangement.Center else Arrangement.SpaceBetween) {
            Text(temperatureText(max), color = mint, fontSize = 13.sp)
            if (max != min) Text(temperatureText(min), color = mint, fontSize = 13.sp)
        }
        Column(Modifier.weight(1f)) {
            Canvas(Modifier.fillMaxWidth().height(108.dp).padding(vertical = 11.dp, horizontal = 7.dp)
                .semantics {
                    contentDescription = "${events.size} mediciones. Mínima ${temperatureText(min)} °C. Máxima ${temperatureText(max)} °C."
                }.pointerInput(events) {
                    detectTapGestures { tap ->
                        val index = events.indices.minBy { i ->
                            val dx = scale.x(i) * size.width - tap.x
                            val dy = scale.y(i) * size.height - tap.y
                            dx * dx + dy * dy
                        }
                        choose(events[index])
                    }
                }) {
                fun point(i: Int) = Offset(scale.x(i) * size.width, scale.y(i) * size.height)
                for (i in 0..2) {
                    val at = size.height * i / 2
                    drawLine(Color.White.copy(alpha = 0.22f), Offset(0f, at), Offset(size.width, at), 1.dp.toPx())
                }
                val path = Path().apply {
                    moveTo(point(0).x, point(0).y)
                    for (i in 1..events.lastIndex) lineTo(point(i).x, point(i).y)
                }
                drawPath(path, mint, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                events.indices.forEach { drawCircle(mint, 3.dp.toPx(), point(it)) }
                val focus = point(events.indexOf(selected))
                drawCircle(Color.White, 6.dp.toPx(), focus)
                drawCircle(pine, 3.dp.toPx(), focus)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label(first), fontSize = 12.sp)
                if (scale.duration != 0L) Text(label(last), fontSize = 12.sp)
            }
        }
    }
}
