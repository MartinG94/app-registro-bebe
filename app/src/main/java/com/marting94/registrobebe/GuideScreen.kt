package com.marting94.registrobebe

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable
internal fun GuideScreen(tabs: List<Tab>, fromSettings: Boolean, close: () -> Unit, open: (Tab) -> Unit) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val current = tabs[index]
    val last = index == tabs.lastIndex
    fun previous() {
        if (index > 0) index-- else close()
    }
    BackHandler { previous() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 14.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = ::previous, modifier = Modifier.semantics { contentDescription = "Volver" }) {
                Symbol(Glyph.PREVIOUS)
            }
            Heading("Guía rápida", Modifier.weight(1f))
            TextButton(onClick = close) { Text(if (fromSettings) "Cerrar" else "Omitir") }
        }
        StepProgress(index + 1, tabs.size)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
            Hint("Tocá una sección para conocerla.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tabs.forEachIndexed { position, tab ->
                    FilterChip(selected = current == tab, onClick = { index = position },
                        label = { Text(tab.title) }, leadingIcon = { Symbol(tab.glyph, 17) },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            Spacer(Modifier.height(18.dp))
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(22.dp)) {
                Surface(shape = RoundedCornerShape(24.dp), color = pine, contentColor = Color.White) {
                    Row(Modifier.fillMaxWidth().padding(22.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Symbol(current.glyph, 34)
                        Text(when (current) {
                            Tab.HOME -> "Tu pantalla de inicio"
                            Tab.PLAN -> "Las próximas tomas"
                            Tab.HISTORY -> "Todo en el Diario"
                            Tab.CALENDAR -> "El historial por día"
                            Tab.STATS -> "Compará períodos"
                        }, Modifier.semantics { heading() }, fontSize = 24.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold)
                    }
                }
                when (current) {
                    Tab.HOME -> {
                        WelcomeTip(Glyph.GRID, "Anotá un cuidado",
                            "Tocá un favorito o buscá en Más opciones. Podés elegir hasta cuatro favoritos en Personalizar inicio.")
                        WelcomeTip(Glyph.PERSON, "Perfil y ajustes",
                            "Tocá el ícono de perfil para cambiar tus funciones, guardar una copia o volver a ver esta guía.")
                    }
                    Tab.PLAN -> {
                        WelcomeTip(Glyph.CLOCK, "Revisá la próxima ventana",
                            "El intervalo se cuenta desde el fin de la última toma. Podés ajustarlo en Perfil y ajustes.")
                        WelcomeTip(Glyph.BREAST, "Elegí el tipo de toma",
                            "Tocá el turno para registrar la toma. Si usás «No se hizo», el plan avanza sin agregar un registro.")
                    }
                    Tab.HISTORY -> {
                        WelcomeTip(Glyph.SEARCH, "Encontrá un registro",
                            "Escribí una palabra o abrí Filtros para buscar por fecha, tipo o fotos.")
                        WelcomeTip(Glyph.OBSERVATION, "Consultá los detalles",
                            "Tocá un registro para revisarlo. Si ocultás una función, lo que anotaste sigue en el Diario.")
                    }
                    Tab.CALENDAR -> {
                        WelcomeTip(Glyph.CALENDAR, "Buscá los días con registros",
                            "Las flechas cambian de mes. Los días marcados con un punto tienen actividad.")
                        WelcomeTip(Glyph.BOOK, "Revisá lo que pasó",
                            "Elegí una fecha para ver los cuidados de ese día. Tocá Hoy para volver a la fecha actual.")
                    }
                    Tab.STATS -> {
                        WelcomeTip(Glyph.CHART, "Explorá los datos",
                            "Elegí qué querés ver y cambiá el período para comparar los últimos 7, 15 o 30 días.")
                        WelcomeTip(Glyph.BOOK, "Revisá los registros",
                            "Si querés entender un cambio en el gráfico, buscá esos días en el Diario.")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = { open(current) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Abrir ${current.title}")
                Spacer(Modifier.width(6.dp))
                Symbol(Glyph.NEXT, 18)
            }
        }
        Primary(when {
            !last -> "Siguiente"
            fromSettings -> "Volver a ajustes"
            else -> "Ir a Hoy"
        }, Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            if (last) close() else index++
        }
    }
}
