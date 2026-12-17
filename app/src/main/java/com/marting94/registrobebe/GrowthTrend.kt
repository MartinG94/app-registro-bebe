package com.marting94.registrobebe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
internal fun GrowthTrend(points: List<GrowthPoint>, metric: GrowthMetric, profile: Profile) {
    var index by rememberSaveable(points, metric) { mutableIntStateOf(points.lastIndex) }
    val active = index.coerceIn(points.indices)
    val point = points[active]
    val table by produceState<Result<GrowthReference?>?>(null, profile.birth, profile.growthTable, metric) {
        value = withContext(Dispatchers.IO) { runCatching { GrowthReference.load(profile, metric) } }
    }
    val reference = table?.getOrNull()
    val percentile = reference?.percentile(point.check)
    val curves = remember(points, reference) {
        reference?.takeIf { ref -> points.all { ref.unavailable(it.check) == null } }
    }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Evolución", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                if (curves != null) Hint("OMS · ${curves.table.label}")
            }
            if (points.size > 1 || curves != null) {
                TrendChart(points, metric, active, curves) { index = it }
                if (curves != null) ChartKey()
                else if (reference != null) Hint("Se muestra solo la evolución personal porque hay controles sin referencia.")
            } else if (profile.growthTable == null) {
                Hint("Cuando agregues otra medida vas a ver la evolución en el gráfico.")
                return@Column
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (points.size > 1) IconButton({ index = active - 1 }, enabled = active > 0,
                    modifier = Modifier.semantics { contentDescription = "Medición anterior" }) { Symbol(Glyph.PREVIOUS, 20) }
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    val label = listOfNotNull(point.check.date.format(reportDate), point.check.ageLabel(profile))
                    Hint(label.joinToString(" · "))
                    Text(listOfNotNull(metric.format(point.value), point.delta?.let(metric::variation),
                        percentile?.let { "OMS $it" }).joinToString(" · "), fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                }
                if (points.size > 1) IconButton({ index = active + 1 }, enabled = active < points.lastIndex,
                    modifier = Modifier.semantics { contentDescription = "Medición siguiente" }) { Symbol(Glyph.NEXT, 20) }
            }
            if (table?.isFailure == true) Hint("No se pudo abrir la tabla de la OMS. Las medidas siguen disponibles.")
            reference?.unavailable(point.check)?.let { Hint(it) }
            if (curves != null && metric == GrowthMetric.HEIGHT &&
                points.first().check.day < curves.birthDay + FIRST_STANDING_DAY &&
                points.last().check.day >= curves.birthDay + FIRST_STANDING_DAY) {
                Hint("La referencia cambia de longitud acostado a talla de pie a los 731 días.")
            }
        }
    }
}

@Composable
private fun TrendChart(points: List<GrowthPoint>, metric: GrowthMetric, active: Int, ref: GrowthReference?,
                       select: (Int) -> Unit) {
    val first = points.first().check.day
    val last = points.last().check.day
    val start = if (first == last && ref != null) maxOf(ref.birthDay, first - 14) else first
    val end = if (first == last && ref != null) minOf(ref.birthDay + LAST_WHO_DAY, last + 14) else last
    val span = (end - start).coerceAtLeast(1L)
    val rows = remember(start, end, ref) {
        if (ref == null) emptyList() else (start..end).map { day -> checkNotNull(ref.row(day)) }
    }
    val low = minOf(points.minOf { it.value }.toDouble(), rows.minOfOrNull { it.low * metric.scale } ?: Double.MAX_VALUE)
    val high = maxOf(points.maxOf { it.value }.toDouble(), rows.maxOfOrNull { it.high * metric.scale } ?: 0.0)
    val padding = maxOf((high - low) * 0.1, if (metric == GrowthMetric.WEIGHT) 10.0 else 1.0)
    val target = maxOf(1.0, (high - low + 2 * padding) / 5.0)
    val base = 10.0.pow(floor(log10(target)))
    val step = base * when {
        target < base * 1.5 -> 1
        target < base * 3.5 -> 2
        else -> 5
    }
    val bottom = (maxOf(0.0, floor((low - padding) / step)) * step).roundToInt()
    val top = (ceil((high + padding) / step) * step).roundToInt()
    val primary = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val paper = MaterialTheme.colorScheme.surface
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.height(157.dp), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.End) {
            for (value in listOf(top, (top + bottom) / 2, bottom)) {
                Text(metric.format(value).replace(" ", "\u00a0"), fontSize = 12.sp, lineHeight = 17.sp, color = neutral)
            }
        }
        Column(Modifier.weight(1f)) {
            Canvas(Modifier.fillMaxWidth().height(157.dp).padding(vertical = 10.dp, horizontal = 8.dp)
                .semantics { contentDescription = "Evolución de ${metric.title.lowercase()} en ${points.size} controles" }
                .pointerInput(points, start, end) {
                    detectTapGestures { touch ->
                        val day = start + touch.x.toDouble() / size.width.coerceAtLeast(1) * span
                        select(points.indices.minBy { abs(points[it].check.day - day) })
                    }
                }) {
                fun position(day: Long, value: Double) = Offset(
                    size.width * (day - start).toFloat() / span,
                    size.height * ((top - value) / (top - bottom)).toFloat())
                listOf(0f, 0.5f, 1f).forEach {
                    drawLine(grid, Offset(0f, it * size.height), Offset(size.width, it * size.height), 1.dp.toPx())
                }
                if (ref != null) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                    fun guide(dashed: Boolean, value: (Lms) -> Double) {
                        val path = Path()
                        rows.forEachIndexed { i, lms ->
                            val day = start + i
                            val p = position(day, value(lms) * metric.scale)
                            if (i == 0 || (metric == GrowthMetric.HEIGHT && day == ref.birthDay + FIRST_STANDING_DAY))
                                path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                        }
                        drawPath(path, neutral.copy(alpha = 0.72f), style = Stroke(1.25.dp.toPx(),
                            pathEffect = if (dashed) dash else null))
                    }
                    guide(true) { it.low }
                    guide(false) { it.median }
                    guide(true) { it.high }
                }
                val dots = points.map { position(it.check.day, it.value.toDouble()) }
                val selected = dots[active]
                drawLine(primary.copy(alpha = 0.35f), selected, Offset(selected.x, size.height), 1.5.dp.toPx())
                dots.zipWithNext { a, b -> drawLine(primary, a, b, 2.75.dp.toPx()) }
                dots.forEach { drawCircle(primary, 3.5.dp.toPx(), it) }
                drawCircle(primary, 6.5.dp.toPx(), selected)
                drawCircle(paper, 3.dp.toPx(), selected)
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (day in listOf(start, end)) {
                    Text(LocalDate.ofEpochDay(day).format(reportDate), fontSize = 12.sp, color = neutral)
                }
            }
        }
    }
}

@Composable
private fun ChartKey() {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf("Medidas", "P50", "P3 y P97").forEachIndexed { index, title ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val color = if (index == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Canvas(Modifier.size(20.dp, 10.dp)) {
                    val dash = if (index == 2) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null
                    drawLine(color, Offset(0f, center.y), Offset(size.width, center.y),
                        if (index == 0) 2.75.dp.toPx() else 1.25.dp.toPx(), pathEffect = dash)
                    if (index == 0) drawCircle(color, 3.dp.toPx())
                }
                Text(title, fontSize = 13.sp, color = color)
            }
        }
    }
}
