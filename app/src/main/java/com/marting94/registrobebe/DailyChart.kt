package com.marting94.registrobebe

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es-AR"))
private val mint = Color(0xFFA6DCC6)
private val peach = Color(0xFFFFD4A1)
private val softWhite = Color(0xFFD4F0E6)

@Composable
fun DailyChart(stats: Statistics, metric: Metric, metrics: List<Metric>, today: LocalDate,
               changeMetric: (Metric) -> Unit, openDay: ((LocalDate) -> Unit)?) {
    val period = stats.current
    val days = period.days
    val current = period.totals[metric]
    val previous = stats.previous.totals[metric]
    var selection by rememberSaveable(period.end, days.size, metric) {
        val last = days.indexOfLast { it.totals[metric] != null }
        mutableIntStateOf(if (last >= 0) last else days.lastIndex)
    }
    val day = days[selection]
    val value = day.totals[metric]
    Surface(color = pine, contentColor = Color.White, shape = RoundedCornerShape(26.dp)) {
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 5.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                MetricMenu(metric, metrics, changeMetric)
                Text(metric.format(current), Modifier.padding(horizontal = 5.dp),
                    fontSize = if (metric == Metric.GAP) 24.sp else 32.sp,
                    fontWeight = FontWeight.SemiBold, letterSpacing = (-0.6).sp)
            }
            Text(metric.comparison(current, previous), Modifier.padding(start = 6.dp, top = 5.dp, bottom = 10.dp),
                color = softWhite, fontSize = 14.sp)
            if (current == null) {
                val empty = when {
                    !period.totals.hasRecords -> "No hay registros en este período."
                    metric == Metric.GAP -> "Se necesitan dos tomas para calcular un intervalo."
                    metric == Metric.DRUNK -> "No hay mamaderas registradas en este período."
                    else -> "No hay datos de este tipo en el período."
                }
                Text(empty, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 26.dp),
                    textAlign = TextAlign.Center, lineHeight = 22.sp)
            } else {
                Bars(days, metric, selection) { selection = it }
            }
            HorizontalDivider(Modifier.padding(top = 10.dp), color = Color.White.copy(alpha = 0.2f))
            val date = if (day.date == today) "Hoy" else day.date.format(dayFormat)
            val label = "$date · ${if (value == null) "Sin datos" else metric.format(value)}"
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DayStep(true, selection > 0) { selection-- }
                Row(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
                    .then(if (openDay == null) Modifier else Modifier.clickable(
                        role = Role.Button, onClickLabel = "Abrir en calendario") { openDay(day.date) })
                    .semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    if (openDay != null) {
                        Symbol(Glyph.CALENDAR, 17, peach)
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(label, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                }
                DayStep(false, selection < days.lastIndex) { selection++ }
            }
        }
    }
}

@Composable
private fun MetricMenu(metric: Metric, metrics: List<Metric>, change: (Metric) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(role = Role.Button, onClickLabel = "Cambiar gráfico") { expanded = true }
            .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(metric.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            Symbol(Glyph.DOWN, 18)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(20.dp), containerColor = MaterialTheme.colorScheme.surface) {
            metrics.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.title, fontWeight = if (metric == item) FontWeight.Bold else FontWeight.Normal) },
                    onClick = { change(item); expanded = false },
                    modifier = Modifier.semantics { selected = item == metric }
                )
            }
        }
    }
}

@Composable
private fun DayStep(back: Boolean, enabled: Boolean, click: () -> Unit) {
    IconButton(onClick = click, enabled = enabled,
        modifier = Modifier.semantics { contentDescription = if (back) "Día anterior" else "Día siguiente" },
        colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White,
            disabledContentColor = Color.White.copy(alpha = 0.35f))) {
        Symbol(if (back) Glyph.PREVIOUS else Glyph.NEXT, 20)
    }
}

@Composable
private fun Bars(days: List<DailyCare>, metric: Metric, selected: Int, select: (Int) -> Unit) {
    val values = days.map { it.totals[metric] }
    val maximum = values.filterNotNull().maxOrNull()?.coerceAtLeast(1) ?: 1
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val chartWidth = maxWidth
        val cell = chartWidth / days.size
        val scale = LocalDensity.current.fontScale
        val showValues = days.size == 7 && metric != Metric.GAP && cell.value / scale > 10 * maximum.toString().length
        Column {
            Row(Modifier.fillMaxWidth().pointerInput(days.size, days.last().date, metric) {
                detectHorizontalDragGestures { change, _ ->
                    select((change.position.x / size.width * days.size).toInt().coerceIn(days.indices))
                }
            }) {
                days.forEachIndexed { index, day ->
                    val value = values[index]
                    val active = index == selected
                    val color = if (active) peach else mint
                    val height = if (value == null || value == 0L) 0.dp
                        else (82f * value / maximum).dp.coerceAtLeast(5.dp)
                    val description = day.date.format(dayFormat) + ", " + metric.title + ", " +
                        if (value == null) "sin datos" else metric.format(value)
                    Column(Modifier.weight(1f).height((if (showValues) 90 + 23 * scale else 96f).dp)
                        .clip(RoundedCornerShape(10.dp))
                        .then(if (active) Modifier.background(Color.White.copy(alpha = 0.10f)) else Modifier)
                        .selectable(active, role = Role.Button) { select(index) }
                        .semantics { contentDescription = description },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        if (showValues && value != null) {
                            Text(value.toString(), Modifier.clearAndSetSemantics {}, color = if (active) peach else Color.White,
                                fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(4.dp))
                        }
                        when {
                            value == null -> Box(Modifier.fillMaxWidth(0.5f).height(2.dp).background(softWhite.copy(alpha = 0.5f)))
                            value == 0L -> Box(Modifier.size(6.dp).border(1.dp, color, CircleShape))
                            else -> Box(Modifier.widthIn(max = 34.dp).fillMaxWidth(0.62f).height(height)
                                .background(color, RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp)))
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
            // Keep the first and last days visible even when thirty bars share a narrow screen.
            val count = (chartWidth.value / (32 * scale)).toInt().coerceIn(3, 7)
            val width = 22.dp * scale
            Box(Modifier.fillMaxWidth().padding(top = 3.dp).clearAndSetSemantics {}) {
                repeat(count) { tick ->
                    val index = tick * days.lastIndex / (count - 1)
                    val left = (cell * (index + 0.5f) - width / 2).coerceIn(0.dp, (chartWidth - width).coerceAtLeast(0.dp))
                    Text(days[index].date.dayOfMonth.toString(), Modifier.offset(x = left).width(width),
                        color = if (index == selected) peach else softWhite, textAlign = TextAlign.Center,
                        fontSize = 13.sp, lineHeight = 17.sp, fontWeight = if (index == selected) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}
