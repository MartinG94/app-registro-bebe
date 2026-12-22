package com.marting94.registrobebe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.ZoneId

private fun Long.sleepTime() = if (this == 0L) "—" else elapsed(this)

@Composable
internal fun SleepStatsShortcut(data: Journal, start: LocalDate, end: LocalDate, open: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val summary = remember(data.events, start, end, zone) { data.events.sleepSummary(start, end, zone) }
    Surface(onClick = open, shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KindBadge(Kind.SLEEP)
            Column(Modifier.weight(1f)) {
                Text("Sueño", fontWeight = FontWeight.SemiBold)
                Hint(summary.average?.let { "Promedio diario · ${elapsed(it)}" } ?: "Ver la rutina diaria")
            }
            Symbol(Glyph.NEXT, 18)
        }
    }
}

@Composable
internal fun SleepTimeline(data: Journal, day: LocalDate, now: Long, zone: ZoneId) {
    val summary = remember(data.events, day, zone) { data.events.sleepSummary(day, day, zone) }
    val total = summary.days.firstOrNull() ?: SleepDay(day)
    val minute = if (data.sleep != null && data.sleep.savedAt == null) now / MINUTE else null
    val marks = remember(data, day, zone, minute) { data.timeline(day, now, zone) }
    val from = day.midnight(zone)
    val limit = day.plusDays(1).midnight(zone)
    val track = MaterialTheme.colorScheme.surfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    var detail by rememberSaveable(day.toEpochDay()) { mutableStateOf<Kind?>(null) }
    Surface(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (total.total > 0) "Durmió ${elapsed(total.total)}" else "Rutina del día",
                fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            if (total.total > 0) FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Hint("Siestas · ${total.nap.sleepTime()}")
                Hint("Noche · ${total.night.sleepTime()}")
            }
            val labelWidth = with(LocalDensity.current) { (13.sp.toDp() * 6.2f).coerceAtLeast(84.dp) }
            Row(Modifier.fillMaxWidth().padding(start = labelWidth - 6.dp, top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                for (hour in 0..24 step 6) {
                    Text(hour.toString().padStart(2, '0'), fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            for (kind in listOf(Kind.SLEEP, Kind.BREAST, Kind.BOTTLE, Kind.DIAPER)) {
                if (!data.features.shows(kind) && marks.none { it.kind == kind }) continue
                val rows = remember(marks, kind) { marks.filter { it.kind == kind } }
                val legend = remember(rows, limit, zone) {
                    rows.joinToString("   ·   ") {
                        val end = if (it.end == limit) "24:00" else it.end.time()
                        val type = if (kind == Kind.SLEEP) "${it.label} " else ""
                        type + it.start.time() + if (it.start == it.end) "" else " – $end"
                    }.ifEmpty { "Sin registros" }
                }
                val ink = when (kind) {
                    Kind.SLEEP -> Color(0xFF626CC2)
                    Kind.BREAST -> Color(0xFFC86648)
                    Kind.BOTTLE -> Color(0xFF9561A9)
                    else -> Color(0xFFBC821F)
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                    detail = if (detail == kind) null else kind
                }, verticalAlignment = Alignment.CenterVertically) {
                    Text(kind.title, Modifier.width(labelWidth), fontSize = 13.sp, lineHeight = 16.sp)
                    Canvas(Modifier.weight(1f).padding(end = 6.dp).height(20.dp)
                        .semantics { contentDescription = legend }) {
                        fun x(time: Long) = size.width * (time - from).toFloat() / (limit - from)
                        val radius = CornerRadius(5.dp.toPx())
                        drawRoundRect(track, cornerRadius = radius)
                        for (hour in 6..18 step 6) {
                            val at = x(day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli())
                            drawLine(grid, Offset(at, 0f), Offset(at, size.height), 1.dp.toPx())
                        }
                        for (mark in rows) {
                            val width = (x(mark.end) - x(mark.start)).coerceAtLeast(4.dp.toPx()).coerceAtMost(size.width)
                            val left = x(mark.start).coerceAtMost(size.width - width)
                            drawRoundRect(ink, Offset(left, 0f), Size(width, size.height), radius)
                        }
                    }
                }
                if (detail == kind) Hint(legend)
            }
            if (marks.any { it.label == "En curso" }) Hint("El sueño en curso se suma cuando lo guardás.")
            if (marks.isNotEmpty() && detail == null) Hint("Tocá una fila para ver los horarios.")
        }
    }
}

@Composable
internal fun SleepTrends(data: Journal, day: LocalDate, zone: ZoneId, initialLength: Int) {
    var length by rememberSaveable { mutableIntStateOf(initialLength) }
    val start = day.minusDays(length - 1L)
    val stats = remember(data.events, start, day, zone) { data.events.sleepSummary(start, day, zone) }
    Surface(shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading("Resumen de sueño")
            Hint("${start.format(reportDate)} – ${day.format(reportDate)}")
            Options(periodLengths.map { "$it días" }, "$length días") { length = it.substringBefore(' ').toInt() }
            if (stats.average == null) {
                Hint("Todavía no hay tramos completos en este período.")
            } else {
                for ((key, value) in listOf("Promedio diario" to elapsed(stats.average),
                    "Tramo más largo" to elapsed(stats.longest), "Siestas" to stats.naps.toString(),
                    "Despertares nocturnos" to stats.wakes.toString())) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(key, Modifier.weight(1f))
                        Text(value, fontWeight = FontWeight.SemiBold)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Hint("El promedio usa los días con sueño registrado (${stats.recorded} de $length). " +
                    "Cada día suma solo las horas que le corresponden.")
                Hint("Un despertar se cuenta cuando vuelve a dormir en la misma noche, de mediodía a mediodía.")
            }
        }
    }
}
