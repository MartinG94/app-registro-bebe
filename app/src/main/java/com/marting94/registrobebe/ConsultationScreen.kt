package com.marting94.registrobebe

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ConsultationScreen(data: Journal, model: JournalModel, today: LocalDate,
                       initialStart: Long?, initialEnd: Long?, exit: () -> Unit) {
    val pending = remember(data.events) { data.events.filter { it.consult } }
    var prepare by rememberSaveable { mutableStateOf(initialStart != null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var start by rememberSaveable {
        val first = pending.minOfOrNull { it.start }?.date() ?: today
        mutableStateOf(initialStart?.let(LocalDate::ofEpochDay) ?: minOf(first, today.minusDays(6)))
    }
    var end by rememberSaveable { mutableStateOf(initialEnd?.let(LocalDate::ofEpochDay) ?: today) }
    var mode by rememberSaveable { mutableStateOf(ReportDetail.MARKED) }
    var identity by rememberSaveable { mutableStateOf(false) }
    var includeGrowth by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var generating by remember { mutableStateOf(false) }
    var preview by rememberSaveable { mutableStateOf<String?>(null) }
    var pages by rememberSaveable { mutableIntStateOf(0) }
    var filename by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun back() {
        when {
            generating -> Unit
            picking -> picking = false
            prepare && initialStart == null -> prepare = false
            else -> exit()
        }
    }

    preview?.let { id ->
        ReportPreview(model, id, filename, pages) { preview = null }
        return
    }
    BackHandler(model.sheet == null) { back() }
    Column(Modifier.fillMaxSize()) {
        if (!prepare) {
            PageHeader("Consulta pediátrica", ::back)
            PendingList(pending, data, model) { prepare = true }
            return@Column
        }
        val zone = ZoneId.systemDefault()
        val period = remember(data.events, start, end, zone) { data.carePeriod(start, end, zone) }
        val photos = remember(period) { period.records.filter { it.photoId != null }.reversed() }
        if (picking) {
            PageHeader("Elegir fotos", ::back)
            PhotoChoices(photos, selected, model.photos, { id ->
                selected = if (id in selected) selected - id else selected + id
            }) { picking = false }
            return@Column
        }

        PageHeader("Informe PDF", ::back)
        if (generating) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Hint("Preparando el informe…", Modifier.padding(top = 12.dp))
                }
            }
            return@Column
        }

        fun changeDates(from: LocalDate, to: LocalDate) {
            if (from != start || to != end) {
                includeGrowth = false
                selected = emptyList()
                start = from
                end = to
            }
        }
        val count = period.records.size
        val controls = remember(data.growth, start, end) { data.growth.filter { it.date in start..end } }
        val canPreview = count > 0 || (includeGrowth && controls.isNotEmpty())
        val marked = period.records.count { it.consult }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Heading("Período")
            Options(periodLengths.map { "$it días" }, if (end == today) "${end.toEpochDay() - start.toEpochDay() + 1} días" else null) {
                changeDates(today.minusDays(it.substringBefore(" ").toLong() - 1), today)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DateField("Desde", start, today, Modifier.weight(1f)) { changeDates(it, maxOf(it, end)) }
                DateField("Hasta", end, today, Modifier.weight(1f)) { changeDates(minOf(start, it), it) }
            }
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(when (count) {
                        0 -> "Sin cuidados en estas fechas"
                        1 -> "1 registro en el resumen"
                        else -> "$count registros en el resumen"
                    }, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    Text(if (count > 0) "Incluye los totales y el resumen por día de todos los cuidados."
                        else if (controls.isNotEmpty()) "Podés preparar un informe solo de crecimiento."
                        else "Elegí otro período.",
                        fontSize = 14.sp, lineHeight = 19.sp)
                }
            }
            if (controls.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(includeGrowth, role = Role.Checkbox) { includeGrowth = it },
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = includeGrowth, onCheckedChange = null)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Incluir crecimiento", fontWeight = FontWeight.SemiBold)
                        val label = if (controls.size == 1) "1 control" else "${controls.size} controles"
                        Hint("$label · Medidas y variaciones dentro del período.")
                    }
                }
            } else if (data.growth.isNotEmpty()) Hint("No hay controles de crecimiento en este período.")
            if (count > 0) {
                Heading("Detalle con notas")
                Options(ReportDetail.entries.map { it.title }, mode.title) { title ->
                    mode = ReportDetail.entries.first { it.title == title }
                }
                Hint(when (mode) {
                    ReportDetail.NONE -> "El PDF no incluirá notas ni detalles individuales."
                    ReportDetail.ALL -> "Se incluirán todos los registros del período con sus notas."
                    ReportDetail.MARKED -> when (marked) {
                        0 -> "No hay registros marcados en estas fechas. El resumen se incluirá sin notas."
                        1 -> "Se incluirá el registro marcado con su nota."
                        else -> "Se incluirán los $marked registros marcados con sus notas."
                    }
                })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            if (count > 0 || controls.isNotEmpty()) {
                if (data.profile.name.isNotBlank() || data.profile.birth.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .toggleable(identity, role = Role.Checkbox) { identity = it },
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = identity, onCheckedChange = null)
                        Spacer(Modifier.width(12.dp))
                        Text("Incluir nombre y fecha de nacimiento del perfil")
                    }
                }
                if (photos.isNotEmpty()) {
                    OutlinedButton(onClick = { picking = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Symbol(Glyph.PHOTO, 19)
                        Spacer(Modifier.width(8.dp))
                        Text("Elegir fotos · ${selected.size} de ${photos.size}")
                    }
                    Hint("Solo se adjuntan las fotos que elijas. Al cambiar las fechas se borra la selección.")
                } else if (count > 0) Hint("No hay fotos en este período.")
            }
            Spacer(Modifier.height(4.dp))
        }
        Box(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Primary("Vista previa", enabled = canPreview && !model.busy) {
                generating = true
                val checks = if (includeGrowth) controls else emptyList()
                scope.launch {
                    val profile = data.profile.takeIf { identity }
                    runCatching {
                        withContext(Dispatchers.IO) {
                            val report = period.report(mode, profile, selected.toSet(), checks)
                            val result = model.reports.generate(report, model.photos)
                            Triple(result.first, result.second, report.filename)
                        }
                    }.onSuccess { (id, total, name) ->
                        pages = total
                        filename = name
                        preview = id
                    }.onFailure {
                        model.error = if (selected.isNotEmpty()) "No se pudo preparar el PDF. Revisá las fotos seleccionadas y el espacio disponible."
                            else "No se pudo preparar el PDF. Revisá el espacio disponible y volvé a intentar."
                    }
                    generating = false
                }
            }
        }
    }
}

@Composable
private fun DateField(label: String, date: LocalDate, today: LocalDate, modifier: Modifier, change: (LocalDate) -> Unit) {
    val context = LocalContext.current
    Column(modifier) {
        Hint(label)
        OutlinedButton(onClick = {
            DatePickerDialog(context, { _, year, month, day -> change(LocalDate.of(year, month + 1, day)) },
                date.year, date.monthValue - 1, date.dayOfMonth).apply {
                datePicker.maxDate = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
            }.show()
        }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(6.dp)) {
            Text(date.format(reportDate))
        }
    }
}

@Composable
private fun PendingList(pending: List<Care>, data: Journal, model: JournalModel, create: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(color = pine, contentColor = Color.White, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(when (pending.size) {
                        0 -> "Sin consultas pendientes"
                        1 -> "1 registro pendiente"
                        else -> "${pending.size} registros pendientes"
                    }, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                    Text("Al crear o editar un registro, activá «Consultar al pediatra» para verlo acá.",
                        fontSize = 15.sp, lineHeight = 21.sp, color = Color(0xFFD4F0E6))
                    Button(onClick = create, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = pine)) {
                        Symbol(Glyph.DOCUMENT, 19)
                        Spacer(Modifier.width(8.dp))
                        Text("Preparar informe PDF")
                    }
                }
            }
        }
        items(pending, key = { it.id }) { event ->
            Surface(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Column(Modifier.fillMaxWidth().clickable(enabled = !model.busy, onClickLabel = "Editar registro") {
                        model.sheet = Sheet.Entry(event.kind, edit = event)
                    }.padding(top = 6.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KindBadge(event.kind)
                            Column(Modifier.weight(1f)) {
                                Text(event.kind.title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                                Hint("${event.start.date().format(reportDate)} · ${event.start.time()}")
                            }
                            Symbol(Glyph.NEXT, 18, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Hint(event.consultationDescription())
                        if (event.note.isNotBlank()) Text(event.note, lineHeight = 22.sp)
                    }
                    event.photoId?.let { PhotoThumbnail(model.photos, it, Modifier.fillMaxWidth().height(145.dp)) }
                    TextButton(enabled = !model.busy, onClick = {
                        model.save(data.unmark(event), "Se quitó la marca. El registro sigue en el diario.")
                    }, modifier = Modifier.align(Alignment.End)) { Text("Ya lo consulté") }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PhotoChoices(items: List<Care>, selected: List<String>, store: PhotoStore,
                                     toggle: (String) -> Unit, done: () -> Unit) {
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Hint("Tocá una foto para ampliarla. Cada foto que marques irá en el PDF con su fecha, hora y tipo de cuidado.") }
        items(items, key = { it.id }) { event ->
            val id = checkNotNull(event.photoId)
            val checked = id in selected
            Surface(shape = RoundedCornerShape(16.dp), color = if (checked) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    PhotoThumbnail(store, id, Modifier.size(82.dp))
                    Row(Modifier.weight(1f).heightIn(min = 82.dp)
                        .toggleable(checked, role = Role.Checkbox) { toggle(id) },
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(event.kind.title, fontWeight = FontWeight.SemiBold)
                            Hint("${event.start.date().format(reportDate)} · ${event.start.time()}")
                        }
                        Checkbox(checked, onCheckedChange = null)
                    }
                }
            }
        }
    }
    Box(Modifier.padding(16.dp)) { Primary("Listo · ${selected.size}") { done() } }
}

@Composable
private fun PhotoThumbnail(store: PhotoStore, id: String, modifier: Modifier) {
    var expanded by remember(id) { mutableStateOf(false) }
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
        .clickable(onClickLabel = "Ampliar foto") { expanded = true }, contentAlignment = Alignment.Center) {
        PhotoImage(store, id, 480, Modifier.fillMaxSize())
    }
    if (expanded) PhotoDialog(store, id) { expanded = false }
}
