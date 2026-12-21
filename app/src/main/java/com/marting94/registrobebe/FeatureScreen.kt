package com.marting94.registrobebe

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class FeatureItem(val feature: Feature, val label: String, val icon: Glyph)

private val groups = listOf(
    "Cuidados" to listOf(
        FeatureItem(Feature.DIAPER, "Pañales", Glyph.DIAPER),
        FeatureItem(Feature.SLEEP, "Sueño", Glyph.SLEEP),
        FeatureItem(Feature.HEALTH, Kind.HEALTH.title, Glyph.HEALTH),
        FeatureItem(Feature.MEDICINE, "Medicamentos y suplementos", Glyph.MEDICINE),
        FeatureItem(Feature.VACCINE, "Vacunación", Glyph.VACCINE),
        FeatureItem(Feature.AGENDA, AGENDA_HISTORY, Glyph.AGENDA),
        FeatureItem(Feature.GROWTH, "Peso y crecimiento", Glyph.GROWTH)
    ),
    "Alimentación" to listOf(
        FeatureItem(Feature.BREAST, "Pecho", Glyph.BREAST),
        FeatureItem(Feature.BOTTLE, "Mamadera", Glyph.BOTTLE),
        FeatureItem(Feature.PUMP, "Extracción", Glyph.PUMP),
        FeatureItem(Feature.MILK_BANK, "Banco de leche", Glyph.MILK),
        FeatureItem(Feature.PLAN, "Plan de tomas", Glyph.CLOCK),
        FeatureItem(Feature.HANDS_FREE, "Manos libres", Glyph.VOICE)
    ),
    "Seguimiento" to listOf(
        FeatureItem(Feature.RECENT, "Últimos registros en Hoy", Glyph.BOOK),
        FeatureItem(Feature.CALENDAR, "Calendario", Glyph.CALENDAR),
        FeatureItem(Feature.STATISTICS, "Estadísticas", Glyph.CHART),
        FeatureItem(Feature.CONSULTATION, "Consulta pediátrica", Glyph.QUESTION),
        FeatureItem(Feature.REPORT, "Informes PDF", Glyph.DOCUMENT)
    )
)

@Composable
internal fun FeatureScreen(data: Journal, model: JournalModel) {
    var hidden by rememberSaveable { mutableStateOf(data.features.hidden.toList()) }
    val selection = Features(hidden.toSet())
    fun back() { if (!model.busy) model.sheet = Sheet.Settings }
    BackHandler { back() }
    Column(Modifier.fillMaxSize()) {
        PageHeader("Personalizar funciones", ::back)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 6.dp)) {
            Hint("Elegí qué accesos querés ver. Siempre vas a poder consultar los registros y las fotos en el historial.")
            Hint("Los avisos programados siguen activos y podés responderlos desde la notificación.",
                Modifier.padding(top = 6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val total = Feature.entries.size
                Hint("${total - hidden.size} de $total seleccionadas", Modifier.weight(1f))
                TextButton(enabled = hidden.isNotEmpty() && !model.busy, onClick = { hidden = emptyList() }) {
                    Text("Mostrar todas")
                }
            }
            groups.forEach { (name, rows) ->
                Heading(name, Modifier.padding(top = 8.dp, bottom = 10.dp))
                Surface(shape = RoundedCornerShape(20.dp)) {
                    Column {
                        rows.forEachIndexed { index, item ->
                            if (index > 0) HorizontalDivider(Modifier.padding(start = 50.dp),
                                color = MaterialTheme.colorScheme.outlineVariant)
                            val on = item.feature in selection
                            val hint = when {
                                !on && (item.feature == Feature.BREAST && data.timer != null ||
                                    item.feature == Feature.SLEEP && data.sleep != null) ->
                                    "El cronómetro seguirá visible hasta que lo cierres"
                                item.feature == Feature.HANDS_FREE && Feature.BREAST !in selection -> "Necesita Pecho"
                                item.feature == Feature.PLAN && !selection.feeds -> "Necesita Pecho o Mamadera"
                                else -> null
                            }
                            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp)
                                .toggleable(on, enabled = !model.busy, role = Role.Switch) {
                                    hidden = if (it) hidden - item.feature else hidden + item.feature
                                }.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Symbol(item.icon, 22, if (on) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                                Column(Modifier.weight(1f)) {
                                    Text(item.label, fontWeight = FontWeight.Medium)
                                    if (hint != null) Hint(hint)
                                }
                                Switch(checked = on, onCheckedChange = null)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
        Primary("Guardar selección", Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            enabled = selection != data.features && !model.busy) {
            model.save(data.withFeatures(selection), "Funciones actualizadas")
        }
    }
}
