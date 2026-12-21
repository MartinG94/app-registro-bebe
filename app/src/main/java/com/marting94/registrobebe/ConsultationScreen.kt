package com.marting94.registrobebe

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
    val pending = remember(data.events) { data.consultations(true) }
    var prepare by rememberSaveable { mutableStateOf(initialStart != null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var start by rememberSaveable { mutableStateOf(initialStart?.let(LocalDate::ofEpochDay) ?: today.minusDays(6)) }
    var end by rememberSaveable { mutableStateOf(initialEnd?.let(LocalDate::ofEpochDay) ?: today) }
    var mode by rememberSaveable { mutableStateOf(ReportDetail.MARKED) }
    var identity by rememberSaveable { mutableStateOf(false) }
    var includeGrowth by rememberSaveable { mutableStateOf(false) }
    var includeSleep by rememberSaveable { mutableStateOf(false) }
    var includeMedication by rememberSaveable { mutableStateOf(false) }
    var includeVaccines by rememberSaveable { mutableStateOf(false) }
    var includeHealth by rememberSaveable { mutableStateOf(false) }
    var includePediatric by rememberSaveable { mutableStateOf(false) }
    var includeAnswers by rememberSaveable { mutableStateOf(false) }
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
            PendingList(pending, data, model) {
                // A new report must not inherit consent for an older set of notes, answers or photos.
                start = minOf(pending.minOfOrNull { it.recordDate() } ?: today, today.minusDays(6))
                end = today
                mode = ReportDetail.MARKED
                identity = false
                includePediatric = false
                includeAnswers = false
                includeGrowth = false
                includeSleep = false
                includeMedication = false
                includeVaccines = false
                includeHealth = false
                selected = emptyList()
                prepare = true
            }
            return@Column
        }
        val zone = ZoneId.systemDefault()
        val period = remember(data.events, start, end, zone) { data.carePeriod(start, end, zone) }
        val photos = remember(period, data.vaccineCard) { period.photoOptions(data.vaccineCard) }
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
                includeSleep = false
                includeMedication = false
                includeVaccines = false
                includeHealth = false
                includePediatric = false
                includeAnswers = false
                selected = emptyList()
                start = from
                end = to
            }
        }
        val count = period.records.size
        val controls = remember(data.growth, start, end) { data.growth.filter { it.date in start..end } }
        val hasSleep = period.sleepSummary.days.isNotEmpty()
        val hasMedication = period.medication.isNotEmpty()
        val hasVaccines = period.vaccinations.isNotEmpty()
        val hasHealth = period.health.isNotEmpty()
        val extraData = hasSleep || hasMedication || hasVaccines || hasHealth ||
            period.pediatric.isNotEmpty() || data.vaccineCard.isNotEmpty()
        val canPreview = count > 0 || (includeGrowth && controls.isNotEmpty()) || (includeSleep && hasSleep) ||
            (includeMedication && hasMedication) || (includeVaccines && hasVaccines) ||
            (includeHealth && hasHealth) ||
            (includePediatric && period.pediatric.isNotEmpty()) || selected.isNotEmpty()
        val hasAnswers = (includePediatric && period.pediatric.any { it.answer != null }) ||
            (includeMedication && period.medication.any { it.answer != null }) ||
            (includeVaccines && period.vaccinations.any { it.answer != null }) ||
            (includeHealth && period.health.any { it.answer != null }) ||
            (includeSleep && period.sleeps.any { mode.includes(it) && it.answer != null }) ||
            period.records.any { mode.includes(it) && it.answer != null }
        val marked = period.records.count { it.consult } + if (includeSleep) period.sleeps.count { it.consult } else 0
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
                        0 -> if (extraData) "Hay datos para incluir" else "Sin cuidados en estas fechas"
                        1 -> "1 registro en el resumen"
                        else -> "$count registros en el resumen"
                    }, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    Text(if (count > 0) "Incluye los totales y el resumen diario de tomas, extracciones y pañales."
                        else if (extraData) "Elegí qué incluir en el informe."
                        else if (controls.isNotEmpty()) "Podés preparar un informe solo de crecimiento."
                        else "Elegí otro período.",
                        fontSize = 14.sp, lineHeight = 19.sp)
                }
            }
            if (hasHealth) {
                ReportCheck("Incluir temperatura y síntomas", includeHealth,
                    "Controles, notas y gráfico desde dos mediciones. Los vínculos solo aparecen si también incluís la dosis o vacuna.") {
                    includeHealth = it
                    includeAnswers = false
                }
            }
            if (hasVaccines) {
                ReportCheck("Incluir vacunación", includeVaccines,
                    "Vacunas aplicadas en el período, con dosis, lote, lugar y notas. Las fotos se eligen aparte.") {
                    includeVaccines = it
                    includeAnswers = false
                }
            }
            if (hasMedication) {
                ReportCheck("Incluir medicamentos y suplementos", includeMedication,
                    "Todas las dosis registradas y las omisiones del período, con sus notas. Las fotos se eligen aparte.") {
                    includeMedication = it
                    includeAnswers = false
                }
            }
            if (hasSleep) {
                ReportCheck("Incluir sueño", includeSleep,
                    "Totales por día, siestas y despertares. El detalle usa la fecha de inicio de cada sueño.") {
                    includeSleep = it
                    includeAnswers = false
                }
            }
            if (period.pediatric.isNotEmpty()) {
                ReportCheck("Incluir preguntas y observaciones", includePediatric,
                    "Todas las del período (${period.pediatric.size}), con sus notas. Las fotos se eligen aparte.") {
                    includePediatric = it
                    includeAnswers = false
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
            if (count > 0 || (includeSleep && period.sleeps.isNotEmpty())) {
                Heading("Detalle de cuidados")
                Hint(if (includeSleep) "Tomas, extracciones, pañales y tramos de sueño."
                    else "Tomas, extracciones y pañales.")
                Options(ReportDetail.entries.map { it.title }, mode.title) { title ->
                    mode = ReportDetail.entries.first { it.title == title }
                    includeAnswers = false
                }
                Hint(when (mode) {
                    ReportDetail.NONE -> "Se omiten las notas y los detalles de los cuidados."
                    ReportDetail.ALL -> "Se incluirán los cuidados elegidos con sus notas."
                    ReportDetail.MARKED -> when (marked) {
                        0 -> "No hay registros marcados en estas categorías. Se incluirán solo sus totales."
                        1 -> "Se incluirá el registro marcado con su nota."
                        else -> "Se incluirán los $marked registros marcados con sus notas."
                    }
                })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            if (hasAnswers) {
                ReportCheck("Incluir respuestas", includeAnswers,
                    "Se agregan las respuestas guardadas de los registros elegidos, aunque sean posteriores.") {
                    includeAnswers = it
                }
            }
            if (count > 0 || controls.isNotEmpty() || extraData) {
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
                    if (data.vaccineCard.isNotEmpty()) Hint("El álbum del carnet está disponible para cualquier período.")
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
                            val report = period.report(mode, profile, selected.toSet(), checks,
                                includePediatric, includeAnswers && hasAnswers, includeSleep, includeMedication,
                                includeVaccines, data.vaccineCard, includeHealth)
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
private fun ReportCheck(title: String, checked: Boolean, hint: String, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onCheckedChange = null)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold)
            Hint(hint)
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
    var history by rememberSaveable { mutableStateOf(false) }
    val entries = if (history) remember(data.events) { data.consultations(false) } else pending
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(color = pine, contentColor = Color.White, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Para la próxima consulta", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(Kind.OBSERVATION, Kind.QUESTION).forEach { kind ->
                            Button(onClick = { history = false; model.openEntry(kind) }, enabled = !model.busy,
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp), contentPadding = PaddingValues(6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = pine)) {
                                Symbol(kind.glyph, 18)
                                Spacer(Modifier.width(5.dp))
                                Text(kind.title)
                            }
                        }
                    }
                }
            }
        }
        if (data.features.report) item {
            OutlinedButton(onClick = create, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Symbol(Glyph.DOCUMENT, 19)
                Spacer(Modifier.width(8.dp))
                Text("Preparar informe PDF")
            }
        }
        item {
            val labels = listOf("Pendientes · ${pending.size}", "Historial")
            Options(labels, if (history) labels.last() else labels.first()) { history = it == labels.last() }
        }
        if (entries.isEmpty()) item {
            Surface(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (history) "Todavía no hay consultas guardadas" else "Sin consultas pendientes",
                        fontWeight = FontWeight.SemiBold)
                    Hint(if (history) "Acá vas a encontrar las respuestas y las preguntas y observaciones ya consultadas."
                        else "Anotá una pregunta, guardá una observación con fotos o activá «Consultar al pediatra» en un cuidado.")
                }
            }
        }
        items(entries, key = { it.id }) { event -> ConsultationCard(event, data, model) }
    }
}

@Composable
private fun ConsultationCard(event: Care, data: Journal, model: JournalModel) {
    Surface(shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxWidth().clickable(enabled = !model.busy, onClickLabel = "Editar registro") {
                model.sheet = Sheet.Entry(event.kind, edit = event)
            }.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KindBadge(event.kind)
                    Column(Modifier.weight(1f)) {
                        Text(event.kind.title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        Hint(event.recordStamp())
                    }
                    Symbol(Glyph.NEXT, 18, MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!event.kind.isPediatric) Hint(event.consultationDescription())
                if (event.note.isNotBlank()) Text(event.note, lineHeight = 22.sp)
            }
            if (event.photoId != null) PhotoStrip(model.photos, event.photoIds)
            event.answer?.let { AnswerText(it) }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(enabled = !model.busy, onClick = { model.sheet = Sheet.Answer(event) },
                    contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Text(if (event.answer == null) "Anotar respuesta" else "Editar respuesta")
                }
                TextButton(enabled = !model.busy, onClick = {
                    if (event.consult) model.save(data.unmark(event), "Consultado · El registro sigue en el diario")
                    else model.save(data.updateConsultation(event.copy(consult = true)), "Volvió a pendientes")
                }) { Text(if (event.consult) "Ya lo consulté" else "Volver a consultar") }
            }
        }
    }
}

@Composable
internal fun PhotoStrip(store: PhotoStore, photos: List<String>) {
    if (photos.size == 1) PhotoThumbnail(store, photos.first(), Modifier.fillMaxWidth().height(145.dp))
    else LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(photos, key = { it }) { id -> PhotoThumbnail(store, id, Modifier.size(114.dp)) }
    }
}

@Composable
private fun ColumnScope.PhotoChoices(items: List<ReportPhoto>, selected: List<String>, store: PhotoStore,
                                     toggle: (String) -> Unit, done: () -> Unit) {
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Hint("Tocá una foto para ampliarla. Solo las que marques irán en el PDF, con los datos que ves acá.") }
        items(items, key = { it.id }) { event ->
            val id = event.id
            val checked = id in selected
            Surface(shape = RoundedCornerShape(16.dp), color = if (checked) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    PhotoThumbnail(store, id, Modifier.size(82.dp))
                    Row(Modifier.weight(1f).heightIn(min = 82.dp)
                        .toggleable(checked, role = Role.Checkbox) { toggle(id) },
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(event.title, fontWeight = FontWeight.SemiBold)
                            Hint(event.moment)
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
internal fun PhotoThumbnail(store: PhotoStore, id: String, modifier: Modifier) {
    var expanded by remember(id) { mutableStateOf(false) }
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
        .clickable(onClickLabel = "Ampliar foto") { expanded = true }, contentAlignment = Alignment.Center) {
        PhotoImage(store, id, 480, Modifier.fillMaxSize())
    }
    if (expanded) PhotoDialog(store, id) { expanded = false }
}
