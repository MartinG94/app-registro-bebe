package com.marting94.registrobebe

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthDay = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es-AR"))
private val shortDate = DateTimeFormatter.ofPattern("d/M")

private fun StatsPeriod.range(compact: Boolean = false): String {
    val dates = when {
        start.month == end.month -> "${start.dayOfMonth} – ${end.format(monthDay)}"
        compact -> "${start.format(shortDate)}–${end.format(shortDate)}"
        start.year != end.year -> "${start.format(monthDay)} ${start.year} – ${end.format(monthDay)}"
        else -> "${start.format(monthDay)} – ${end.format(monthDay)}"
    }
    return if (compact) dates else "$dates ${end.year}"
}

@Composable
fun StatisticsScreen(data: Journal, today: LocalDate, report: (LocalDate, LocalDate) -> Unit,
                     openGrowth: () -> Unit, openSleep: (LocalDate, Int) -> Unit, openDay: (LocalDate) -> Unit) {
    var length by rememberSaveable { mutableIntStateOf(7) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var help by rememberSaveable { mutableStateOf(false) }
    val end = today.minusDays(offset.toLong())
    val zone = ZoneId.systemDefault()
    val stats = remember(data.events, end, length, zone) { data.statistics(end, length, zone) }
    val current = stats.current
    val previous = stats.previous
    val metrics = remember(data) { data.historyMetrics() }
    val showSleep = remember(data) { Feature.SLEEP in data.features || data.events.any { it.kind == Kind.SLEEP } }
    var selected by rememberSaveable {
        mutableStateOf(when {
            current.totals.feeds > 0 -> Metric.FEEDS
            current.totals.diapers > 0 -> Metric.DIAPERS
            current.totals.pumps > 0 -> Metric.PUMPS
            else -> Metric.FEEDS
        })
    }
    val metric = selected.takeIf { it in metrics } ?: metrics.firstOrNull()
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(16.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { PageTitle("Estadísticas") }
                if (data.features.report) {
                    if (LocalDensity.current.fontScale <= 1.15f) {
                        TextButton(onClick = { report(current.start, current.end) }) {
                            Symbol(Glyph.DOCUMENT, 18)
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                    } else {
                        IconButton(onClick = { report(current.start, current.end) },
                            modifier = Modifier.semantics { contentDescription = "Preparar informe PDF" }) {
                            Symbol(Glyph.DOCUMENT, 22, MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                IconButton(onClick = { help = true }, modifier = Modifier.semantics {
                    contentDescription = "Cómo se calculan las estadísticas"
                }) { Symbol(Glyph.INFO, 24, MaterialTheme.colorScheme.primary) }
            }
            Spacer(Modifier.height(10.dp))
            if (Feature.GROWTH in data.features) {
                GrowthShortcut(data, openGrowth)
                Spacer(Modifier.height(10.dp))
            }
            if (showSleep) {
                SleepStatsShortcut(data, current.start, current.end) { openSleep(current.end, length) }
                Spacer(Modifier.height(10.dp))
            }
            PeriodPicker(length) { length = it; offset = 0 }
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { offset += length }, modifier = Modifier.semantics {
                    contentDescription = "Período anterior"
                }) { Symbol(Glyph.PREVIOUS, 21) }
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = offset > 0) { offset = 0 }.padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(current.range(), fontSize = 16.sp, fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    if (offset > 0) Text("Volver a hoy", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                }
                IconButton(onClick = { offset -= length }, enabled = offset > 0,
                    modifier = Modifier.semantics { contentDescription = "Período siguiente" }) {
                    Symbol(Glyph.NEXT, 21)
                }
            }
        }
        if (metric == null) {
            if (!showSleep) item { Hint("Todavía no hay datos para comparar en este período.") }
        } else if (current.recordedDays == 0 && previous.recordedDays == 0) {
            item {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                            .padding(16.dp)) {
                            Symbol(Glyph.CHART, 30, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        val noCare = data.events.none { it.kind.isFeed || it.kind == Kind.PUMP || it.kind == Kind.DIAPER }
                        Heading(if (noCare) "Evolución diaria" else "Sin registros en estas fechas")
                        Text(if (noCare) "Cuando guardes los primeros cuidados, vas a ver acá la evolución por día."
                            else "Probá con otras fechas o elegí un período más largo.",
                            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            item {
                DailyChart(stats, metric, metrics, today, { selected = it }, openDay.takeIf { data.features.calendar })
                val note = when (metric) {
                    Metric.DRUNK -> "Solo se suman los ml registrados en mamaderas."
                    Metric.GAP -> "Si faltan tomas en el diario, el intervalo medio puede parecer más largo."
                    Metric.DIAPERS -> "Un pañal con pis y caca cuenta como un solo cambio."
                    Metric.WET, Metric.DIRTY -> "Incluye los pañales registrados como «Ambos»."
                    else -> null
                }
                if (note != null) Hint(note, Modifier.padding(horizontal = 5.dp, vertical = 6.dp))
                Spacer(Modifier.height(20.dp))
                Heading("Comparación")
                Hint(if (offset == 0) "Incluye hoy, que todavía está en curso." else "Con los $length días anteriores.",
                    Modifier.padding(top = 3.dp, bottom = 12.dp))
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val compact = maxWidth.value / LocalDensity.current.fontScale < 320
                    ComparisonTable(current, previous, metric, metrics, compact) {
                        selected = it
                        scope.launch { list.animateScrollToItem(0) }
                    }
                }
                Hint("Tocá una fila para ver su gráfico. El guion indica que faltan datos.",
                    Modifier.padding(horizontal = 4.dp, vertical = 12.dp))
            }
        }
    }
    if (help) StatisticsHelp { help = false }
}

@Composable
private fun PeriodPicker(length: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().selectableGroup()
        .background(colors.surfaceVariant, RoundedCornerShape(18.dp)).padding(4.dp)) {
        periodLengths.forEach { days ->
            val active = days == length
            val shape = RoundedCornerShape(14.dp)
            Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(shape)
                .then(if (active) Modifier.background(colors.primary) else Modifier)
                .selectable(active, role = Role.RadioButton) { onSelect(days) },
                contentAlignment = Alignment.Center) {
                Text("$days días", fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    color = if (active) colors.onPrimary else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun ComparisonTable(current: StatsPeriod, previous: StatsPeriod, selected: Metric, metrics: List<Metric>,
                            compact: Boolean, select: (Metric) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            ComparisonRow("Período", current.range(true), previous.range(true), compact, header = true)
            ComparisonRow("Días con datos", "${current.recordedDays}/${current.days.size}",
                "${previous.recordedDays}/${previous.days.size}", compact)
            metrics.forEach { metric ->
                val main = metric in listOf(Metric.FEEDS, Metric.PUMPS, Metric.DIAPERS)
                if (main) HorizontalDivider(color = colors.outlineVariant)
                val active = metric == selected
                val left = metric.format(current.totals[metric])
                val right = metric.format(previous.totals[metric])
                ComparisonRow(metric.title, left, right, compact, main = main, modifier = Modifier
                    .then(if (active) Modifier.background(colors.primaryContainer) else Modifier)
                    .selectable(active, role = Role.Button) { select(metric) }
                    .semantics {
                        contentDescription = "${metric.title}, período elegido ${if (left == "—") "sin datos" else left}, " +
                            "anterior ${if (right == "—") "sin datos" else right}. Ver gráfico"
                    })
            }
        }
    }
}

@Composable
private fun ComparisonRow(label: String, current: String, previous: String, compact: Boolean, modifier: Modifier = Modifier,
                          main: Boolean = false, header: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val content = modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 9.dp)
    val size = if (header) 13.sp else 15.sp
    val weight = if (main || header) FontWeight.SemiBold else FontWeight.Normal
    if (compact) {
        Column(content, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, fontSize = size, fontWeight = weight)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                Text(current, Modifier.padding(end = 8.dp), fontSize = size, fontWeight = FontWeight.SemiBold,
                    color = colors.primary)
                Text("Antes $previous", fontSize = 13.sp, color = colors.onSurfaceVariant)
            }
        }
        return
    }
    Row(content,
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, Modifier.weight(1.48f), fontWeight = weight, fontSize = size, lineHeight = 19.sp)
        Text(current, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = size,
            lineHeight = 19.sp, textAlign = TextAlign.End, color = colors.primary)
        Text(previous, Modifier.weight(1f), fontWeight = weight, fontSize = size,
            lineHeight = 19.sp, textAlign = TextAlign.End, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun StatisticsHelp(close: () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text("Cómo se calcula") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Cada cuidado cuenta en el día en que empezó. Solo se incluyen registros guardados.")
            Text("Medimos desde el fin de una toma hasta el comienzo de la siguiente. El intervalo se asigna al día de la segunda. Si las tomas se superponen, ese par se excluye del promedio.")
            Text("La leche tomada suma los ml de las mamaderas. La leche extraída se cuenta por separado.")
            Text("Un pañal con ambos contenidos cuenta como un solo cambio y aparece tanto en «Con pis» como en «Con caca».")
            Text("Se comparan dos períodos seguidos de igual duración. Si faltan registros, los totales pueden ser menores y los intervalos más largos.")
        }
    }, confirmButton = { TextButton(onClick = close) { Text("Entendido") } })
}
