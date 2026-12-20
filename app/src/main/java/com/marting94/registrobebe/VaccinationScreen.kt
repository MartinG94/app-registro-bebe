package com.marting94.registrobebe

import android.content.Intent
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
import androidx.core.net.toUri
import java.time.LocalDate

@Composable
internal fun VaccinationShortcut(data: Journal, today: LocalDate, open: () -> Unit) {
    val next = data.vaccinePlans.firstOrNull { it.date >= today } ?: data.vaccinePlans.lastOrNull()
    Surface(onClick = open, shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Symbol(Glyph.VACCINE, 23, MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text("Vacunación", fontWeight = FontWeight.SemiBold)
                Hint(when {
                    next == null -> "Dosis, carnet y calendario argentino"
                    next.date < today -> "Sin confirmar · ${next.date.dayLabel(today)}"
                    else -> "${next.date.dayLabel(today)} · ${next.title}"
                })
            }
            Symbol(Glyph.NEXT, 18, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun VaccinationScreen(data: Journal, model: JournalModel, today: LocalDate, back: () -> Unit) {
    val tabs = listOf("Dosis", "Carnet", "Guía argentina")
    var tab by rememberSaveable { mutableStateOf(tabs.first()) }
    val applied = remember(data.events) {
        data.events.filter { it.vaccine != null }.sortedByDescending { it.vaccine!!.day }
    }
    Column {
        PageHeader("Vacunación", back)
        Box(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 10.dp)) {
            Options(tabs, tab) { tab = it }
        }
        key(tab) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (tab) {
                    "Carnet" -> item { VaccineAlbum(data, model) }
                    "Guía argentina" -> {
                        item { VaccineGuideHeader(today, model) }
                        items(argentina2026) { (stage, text) ->
                            Surface(shape = RoundedCornerShape(18.dp)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(stage, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text(text)
                                }
                            }
                        }
                    }
                    else -> {
                        item {
                            Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFF164951), contentColor = Color.White) {
                                Column(Modifier.fillMaxWidth().background(Brush.horizontalGradient(
                                    listOf(Color(0xFF164951), Color(0xFF216D72)))).padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Symbol(Glyph.VACCINE, 26)
                                        Heading("Mis vacunas")
                                    }
                                    Text("Usá las fechas del carnet o las que te indiquen en el vacunatorio.")
                                    Button(onClick = { model.openEntry(Kind.VACCINE) },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF164951))) {
                                        Symbol(Glyph.PLUS, 19)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Registrar vacuna aplicada", fontWeight = FontWeight.SemiBold)
                                    }
                                    TextButton(onClick = { model.sheet = Sheet.VaccinePlanning() },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) {
                                        Symbol(Glyph.CALENDAR, 19)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Programar una dosis")
                                    }
                                }
                            }
                        }
                        if (data.vaccinePlans.isNotEmpty()) {
                            item { Heading("Programadas") }
                            items(data.vaccinePlans, key = { it.id }) { plan -> VaccinePlanCard(plan, model, today) }
                        }
                        item { Heading("Aplicadas") }
                        if (applied.isEmpty()) item { Hint("Cuando registres una vacuna, vas a verla acá y en el diario.") }
                        items(applied, key = { it.id }) { event ->
                            Surface(shape = RoundedCornerShape(18.dp)) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 10.dp)) {
                                    Hint(event.recordStamp())
                                    EventRow(event, model)
                                    if (event.photoIds.isNotEmpty()) PhotoStrip(model.photos, event.photoIds)
                                    TextButton(onClick = { model.sheet = Sheet.VaccinePlanning(name = event.vaccine!!.name) }) {
                                        Text("Programar otra dosis")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun VaccinePlanCard(plan: VaccinePlan, model: JournalModel, today: LocalDate, readOnly: Boolean = false) {
    val context = LocalContext.current
    Surface(shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val status = when {
                plan.date < today -> "Sin confirmar"
                plan.date == today -> "Hoy"
                else -> "Programada"
            }
            Text("$status · ${plan.date.format(reportDate)}", color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold)
            Heading(plan.title)
            if (plan.place.isNotBlank()) Text(plan.place)
            if (plan.note.isNotBlank()) Hint(plan.note)
            plan.alert?.let {
                Hint("Aviso · ${LocalDate.ofEpochDay(it.day).format(reportDate)} · ${it.minute.minuteLabel()}")
                if (!context.canRemindVaccine() && it.at() > System.currentTimeMillis()) {
                    Text("Las notificaciones están desactivadas en Android.", color = MaterialTheme.colorScheme.error)
                }
            }
            if (!readOnly) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { model.sheet = Sheet.Entry(Kind.VACCINE, vaccinePlan = plan) }) {
                    Text("Registrar aplicación")
                }
                TextButton(onClick = { model.sheet = Sheet.VaccinePlanning(plan) }) { Text("Editar") }
            }
        }
    }
}

@Composable
private fun VaccineAlbum(data: Journal, model: JournalModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading("Carnet de vacunación")
        Hint("Guardá las páginas completas acá. Las fotos de cada dosis quedan junto a su registro.")
        if (data.vaccineCard.isNotEmpty()) PhotoStrip(model.photos, data.vaccineCard)
        Primary(if (data.vaccineCard.isEmpty()) "Agregar fotos" else "Editar álbum") {
            model.sheet = Sheet.Entry(Kind.VACCINE, album = true).withPhotos(data.vaccineCard)
        }
    }
}

@Composable
private fun VaccineGuideHeader(today: LocalDate, model: JournalModel) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading("Calendario nacional 2026")
        Hint("Argentina · Resumen hasta los 11 años. Revisado el 20/12/2026 con información del Ministerio de Salud.")
        if (today.year > 2026) Text("Esta guía es de 2026. Verificá el calendario vigente.", fontWeight = FontWeight.Bold)
        Text("Es una referencia general. Consultá al pediatra o al vacunatorio sobre la situación de tu bebé, " +
            "dosis pendientes y límites de edad. La guía no programa turnos.")
        OutlinedButton(onClick = {
            val url = "https://www.argentina.gob.ar/salud/vacunas"
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }.onFailure {
                model.error = "No se pudo abrir el navegador. Consultá $url"
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Ver calendario oficial en la web") }
    }
}

// Summary only. Keep in sync with the dated sources and transition rule in docs/alcance-y-dominio.md.
private val argentina2026 = listOf(
    "Al nacer" to "Hepatitis B en las primeras 12 horas y BCG antes del alta.",
    "2 meses" to "Primera dosis de neumococo conjugada, polio (IPV), quíntuple y rotavirus.",
    "3 meses" to "Meningococo, primera dosis.",
    "4 meses" to "Segunda dosis de neumococo conjugada, polio (IPV), quíntuple y rotavirus. " +
        "Rotavirus tiene límites de edad para su aplicación.",
    "5 meses" to "Meningococo, segunda dosis.",
    "6 meses" to "Tercera dosis de polio (IPV) y quíntuple.",
    "Desde los 6 hasta los 23 meses" to "Antigripal de temporada. Consultá cuántas dosis corresponden según las anteriores.",
    "12 meses" to "Refuerzo de neumococo conjugada, hepatitis A y primera dosis de triple viral.",
    "15 meses" to "Refuerzo de meningococo y primera dosis de varicela.",
    "15 a 18 meses" to "Refuerzo de quíntuple. Segunda dosis de triple viral para quienes nacieron a partir del 01/07/2024.",
    "18 meses" to "Fiebre amarilla para residentes en zonas de riesgo.",
    "Año en que cumple 5" to "Refuerzos de polio (IPV) y triple bacteriana celular. Segunda dosis de varicela. " +
        "Para nacidos del 01/01/2021 al 30/06/2024 inclusive, segunda dosis de triple viral.",
    "Año en que cumple 11" to "VPH, meningococo y triple bacteriana acelular. " +
        "Refuerzo de fiebre amarilla para residentes en zonas de riesgo."
)
