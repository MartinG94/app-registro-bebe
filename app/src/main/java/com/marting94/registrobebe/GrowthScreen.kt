package com.marting94.registrobebe

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun GrowthShortcut(data: Journal, open: () -> Unit) {
    val last = remember(data.growth) { data.growth.filter { it.grams != null }.maxByOrNull { it.day } }
    Surface(onClick = open, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Symbol(Glyph.GROWTH, 22)
            Text("Peso y crecimiento", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            last?.grams?.let { Text(kilos(it), fontWeight = FontWeight.Medium) }
            Symbol(Glyph.NEXT, 17)
        }
    }
}

@Composable
internal fun GrowthScreen(data: Journal, model: JournalModel, back: () -> Unit) {
    val checks = remember(data.growth) { data.growth.sortedByDescending { it.day } }
    val profile = data.profile
    val birth = profile.birthDate
    val hasBirth = checks.any { it.date == birth }
    var metric by rememberSaveable(checks.isEmpty()) {
        mutableStateOf(GrowthMetric.entries.firstOrNull { kind -> checks.any { kind.value(it) != null } }
            ?: GrowthMetric.WEIGHT)
    }
    val points = remember(checks, metric) { checks.series(metric) }
    val open: (Long) -> Unit = { model.sheet = Sheet.Measurement(editDay = it) }
    Column(Modifier.fillMaxSize()) {
        PageHeader("Peso y crecimiento", back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (checks.isEmpty()) {
                item {
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = pine, contentColor = Color.White) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Symbol(Glyph.GROWTH, 32)
                            Heading("Primer control")
                            Text("Anotá el peso, la talla o el perímetro cefálico. Con el próximo control vas a ver cuánto cambió cada medida.",
                                color = Color(0xFFD4F0E6), lineHeight = 22.sp)
                        }
                    }
                }
            } else {
                item { Options(GrowthMetric.entries.map { it.short }, metric.short) { label ->
                    metric = GrowthMetric.entries.first { it.short == label }
                } }
                item {
                    if (points.isEmpty()) Hint("Todavía no hay medidas de ${metric.title.lowercase()}.")
                    else GrowthSummary(metric, points, profile)
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Primary("+ Nuevo control", modifier = Modifier.weight(1.3f), enabled = !model.busy) {
                        model.sheet = Sheet.Measurement()
                    }
                    if (!hasBirth) {
                        OutlinedButton(onClick = { model.sheet = Sheet.Measurement(atBirth = true) }, enabled = !model.busy,
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(8.dp)) { Text("Al nacer") }
                    }
                }
            }
            if (points.isNotEmpty()) item {
                key(metric, profile.growthTable, profile.birth) {
                    GrowthTrend(points, metric, profile)
                }
            }
            item {
                Surface(onClick = { model.sheet = Sheet.GrowthSettings }, shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Symbol(Glyph.CHART, 20)
                        Column(Modifier.weight(1f)) {
                            Text("Curvas de la OMS", fontWeight = FontWeight.SemiBold)
                            Hint(profile.growthTable?.let { "${it.label} · Nacimiento ${birth?.format(reportDate)}" }
                                ?: "Opcionales · Configurar percentiles")
                        }
                        Symbol(Glyph.NEXT, 17)
                    }
                }
            }
            if (checks.isNotEmpty()) {
                item { Heading("Historial de controles", Modifier.padding(top = 4.dp)) }
                items(checks, key = { it.day }) { check ->
                    GrowthRow(check, profile) { open(check.day) }
                }
            }
        }
    }
}

@Composable
private fun GrowthSummary(metric: GrowthMetric, points: List<GrowthPoint>, profile: Profile) {
    val last = points.last()
    val atBirth = points.first().takeIf { it.check.date == profile.birthDate }
    Surface(shape = RoundedCornerShape(24.dp), color = pine, contentColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val title = if (last == atBirth) "${metric.title} al nacer" else metric.title
            Text("$title · ${last.check.date.format(reportDate)}", color = Color(0xFFD4F0E6))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(metric.format(last.value), fontWeight = FontWeight.Bold, fontSize = 31.sp, lineHeight = 38.sp)
                if (metric == GrowthMetric.WEIGHT) Text(kilos(last.value), fontSize = 17.sp)
            }
            if (last.delta != null) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.24f))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(26.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (atBirth != null) SummaryField("Al nacer", metric.format(atBirth.value))
                    SummaryField("Desde el anterior", if (last.delta == 0) "Sin cambio" else metric.variation(last.delta))
                }
            }
        }
    }
}

@Composable
private fun SummaryField(label: String, value: String) {
    Column {
        Text(label, fontSize = 14.sp, color = Color(0xFFD4F0E6))
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun GrowthRow(check: GrowthCheck, profile: Profile, edit: () -> Unit) {
    Surface(onClick = edit, shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Symbol(Glyph.GROWTH, 20, MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(listOfNotNull(check.date.format(reportDate), check.ageLabel(profile)).joinToString(" · "),
                    fontWeight = FontWeight.SemiBold)
                Hint(check.summary().replace(" cm", "\u00a0cm").replace(" g", "\u00a0g"))
            }
            Symbol(Glyph.NEXT, 17)
        }
    }
}
