package com.marting94.registrobebe

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

private val spanish = Locale.forLanguageTag("es-AR")
private val monthTitle = DateTimeFormatter.ofPattern("MMMM uuuu", spanish)
private val fullDate = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", spanish)

internal fun monthWeeks(month: YearMonth): List<List<LocalDate?>> {
    val offset = month.atDay(1).dayOfWeek.value - 1
    val weeks = (offset + month.lengthOfMonth() + 6) / 7
    return List(weeks * 7) { cell ->
        val number = cell - offset + 1
        if (number in 1..month.lengthOfMonth()) month.atDay(number) else null
    }.chunked(7)
}

private fun recordCount(count: Int) = when (count) {
    0 -> "Sin registros"
    1 -> "1 registro"
    else -> "$count registros"
}

@Composable
fun CalendarScreen(data: Journal, today: LocalDate, selection: Long?, model: JournalModel,
                   sleep: (LocalDate) -> Unit, select: (Long?) -> Unit) {
    val selected = selection?.let(LocalDate::ofEpochDay) ?: today
    val month = YearMonth.from(selected)
    val weeks = remember(month) { monthWeeks(month) }
    val zone = ZoneId.systemDefault()
    val grouped = remember(data.events, zone, month) { data.calendarMonth(month, zone) }
    val entries = grouped[selected].orEmpty()
    val checks = remember(data.growth) { data.growth.associateBy { it.date } }
    val plans = remember(data.vaccinePlans) { data.vaccinePlans.groupBy { it.date } }
    val visits = remember(data.appointments) {
        data.appointments.filter { it.status != AppointmentStatus.CANCELLED }.sortedBy { it.minute }.groupBy { it.date }
    }
    fun count(day: LocalDate) = grouped[day].orEmpty().size + if (day in checks) 1 else 0
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    fun showDay(day: LocalDate) {
        select(if (day == today) null else day.toEpochDay())
        scope.launch {
            // Once the selected day recomposes, reveal its heading and first entry on short screens.
            withFrameNanos { }
            val layout = list.layoutInfo
            val grid = layout.visibleItemsInfo.firstOrNull { it.index == 0 } ?: return@launch
            val detail = with(density) { (if (count(day) == 0 && day !in plans && day !in visits) 100.dp else 180.dp).toPx() }
            val overflow = grid.offset + grid.size + detail - layout.viewportEndOffset
            if (overflow > 0) list.animateScrollBy(overflow)
        }
    }

    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween) {
                PageTitle("Calendario")
                TextButton(onClick = { select(null) }, enabled = selected != today) { Text("Hoy") }
            }
            Spacer(Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { select(selected.minusMonths(1).toEpochDay()) },
                            modifier = Modifier.semantics { contentDescription = "Mes anterior" }) {
                            Symbol(Glyph.PREVIOUS)
                        }
                        Text(month.format(monthTitle).replaceFirstChar { it.uppercase() },
                            Modifier.weight(1f).semantics { heading() }, textAlign = TextAlign.Center,
                            fontWeight = FontWeight.SemiBold, fontSize = 19.sp)
                        IconButton(onClick = { select(selected.plusMonths(1).toEpochDay()) },
                            modifier = Modifier.semantics { contentDescription = "Mes siguiente" }) {
                            Symbol(Glyph.NEXT)
                        }
                    }
                    Row(Modifier.padding(vertical = 6.dp).clearAndSetSemantics {}) {
                        listOf("L", "M", "X", "J", "V", "S", "D").forEach {
                            Text(it, Modifier.weight(1f), textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        }
                    }
                    weeks.forEach { week ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            week.forEach { day ->
                                if (day == null) Spacer(Modifier.weight(1f))
                                else DayCell(day, day == selected, day == today, count(day), day in plans, day in visits,
                                    Modifier.weight(1f)) { showDay(day) }
                            }
                        }
                    }
                    Row(Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                        Spacer(Modifier.width(7.dp))
                        Hint("Día con registros")
                    }
                    if (visits.keys.any { YearMonth.from(it) == month }) {
                        Row(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).background(MaterialTheme.colorScheme.primary))
                            Spacer(Modifier.width(7.dp))
                            Hint("Turno médico")
                        }
                    }
                    if (plans.keys.any { YearMonth.from(it) == month }) {
                        Row(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape))
                            Spacer(Modifier.width(7.dp))
                            Hint("Vacuna programada")
                        }
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(20.dp))
            Heading(selected.format(fullDate).replaceFirstChar { it.uppercase() },
                Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Hint(if (selected in visits) "Agenda médica · " + recordCount(count(selected))
                else if (selected in plans) "Vacunación programada · " + recordCount(count(selected))
                else if (count(selected) == 0) "No hay registros para este día." else recordCount(count(selected)),
                Modifier.padding(top = 4.dp, bottom = 6.dp))
        }
        items(visits[selected].orEmpty()) {
            AppointmentCard(it, model, System.currentTimeMillis())
            Spacer(Modifier.height(10.dp))
        }
        if (Feature.AGENDA in data.features) item {
            TextButton(onClick = { model.sheet = Sheet.Booking(day = selected.toEpochDay()) }) {
                Symbol(Glyph.AGENDA, 18)
                Spacer(Modifier.width(6.dp))
                Text("Agregar turno este día")
            }
        }
        items(plans[selected].orEmpty()) {
            VaccinePlanCard(it, model, today, readOnly = Feature.VACCINE !in data.features)
            Spacer(Modifier.height(10.dp))
        }
        checks[selected]?.let { check ->
            item { GrowthRow(check, data.profile) { model.sheet = Sheet.Measurement(editDay = check.day) } }
        }
        if (entries.any { it.kind == Kind.SLEEP }) item {
            val total = remember(entries, selected, zone) { entries.sleepSummary(selected, selected, zone).total }
            OutlinedButton(onClick = { sleep(selected) }, modifier = Modifier.fillMaxWidth()) {
                Symbol(Glyph.SLEEP, 19)
                Spacer(Modifier.width(8.dp))
                Text("Sueño del día · ${elapsed(total)}")
            }
        }
        items(entries, key = { it.id }) { EventRow(it, model) }
    }
}

@Composable
private fun DayCell(day: LocalDate, selected: Boolean, today: Boolean, count: Int, planned: Boolean, visit: Boolean,
                    modifier: Modifier, choose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(15.dp)
    val label = (if (today) "Hoy, " else "") + day.format(fullDate) + " de ${day.year}, " + recordCount(count)
    Box(modifier.heightIn(min = 48.dp).clip(shape)
        .selectable(selected = selected, role = Role.Button, onClick = choose)
        .semantics { contentDescription = label + (if (planned) ", vacuna programada" else "") +
            (if (visit) ", turno médico" else "") },
        contentAlignment = Alignment.Center) {
        Column(Modifier.padding(2.dp).widthIn(max = 50.dp).fillMaxWidth()
            .then(if (today && !selected) Modifier.border(1.dp, colors.primary, shape) else Modifier)
            .background(if (selected) colors.primary else Color.Transparent, shape)
            .padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(day.dayOfMonth.toString(), Modifier.clearAndSetSemantics {}, fontSize = 16.sp,
                lineHeight = 23.sp, fontWeight = if (selected || count > 0) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) colors.onPrimary else colors.onSurface)
            Spacer(Modifier.height(3.dp))
            val dot = if (selected) colors.onPrimary else colors.primary
            Row(Modifier.height(7.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (count > 0) Box(Modifier.size(6.dp).background(dot, CircleShape))
                if (planned) Box(Modifier.size(7.dp).border(1.5.dp, dot, CircleShape))
                if (visit) Box(Modifier.size(6.dp).background(dot))
            }
        }
    }
}
