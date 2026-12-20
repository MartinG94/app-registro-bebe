package com.marting94.registrobebe

import androidx.compose.foundation.clickable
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
import java.time.format.DateTimeFormatter

internal fun Long.milkDate() = local().format(DateTimeFormatter.ofPattern("dd/MM/uuuu · HH:mm"))

@Composable
internal fun MilkShortcut(total: Long, open: () -> Unit) {
    Surface(onClick = open, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Symbol(Glyph.MILK, 21)
            Text("Banco de leche", Modifier.weight(1f), fontWeight = FontWeight.Medium)
            if (total > 0) Text("$total ml", fontWeight = FontWeight.Bold)
            Symbol(Glyph.NEXT, 18)
        }
    }
}

@Composable
private fun MilkSummary(bank: MilkBank) {
    Surface(shape = RoundedCornerShape(24.dp), color = pine, contentColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text("Leche disponible", fontSize = 15.sp, color = Color(0xFFD4F0E6))
                Text("${bank.total} ml", fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.23f))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MilkPlace.entries.forEach { place ->
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Symbol(if (place == MilkPlace.FRIDGE) Glyph.FRIDGE else Glyph.SNOW, 17)
                            Text(place.title, fontSize = 14.sp, color = Color(0xFFD4F0E6))
                        }
                        Text("${bank.totalAt(place)} ml", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun MilkBankScreen(data: Journal, model: JournalModel, back: () -> Unit) {
    val bank = remember(data.events, data.existingMilk) { data.milkBank() }
    var history by rememberSaveable { mutableStateOf(false) }
    val movements = remember(bank, history) { if (history) bank.movements() else emptyList() }
    var filter by rememberSaveable { mutableStateOf<MilkPlace?>(null) }
    Column(Modifier.fillMaxSize()) {
        PageHeader("Banco de leche", back)
        key(history, filter) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { MilkSummary(bank) }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val button = Modifier.weight(1f).heightIn(min = 48.dp)
                        if (Feature.PUMP in data.features) Button(onClick = {
                            model.openEntry(Kind.PUMP, data.slotFor(Kind.PUMP, data.plan(), System.currentTimeMillis()))
                        },
                            modifier = button, enabled = !model.busy, contentPadding = PaddingValues(8.dp)) {
                            Symbol(Glyph.PLUS, 18)
                            Spacer(Modifier.width(4.dp))
                            Text("Extracción")
                        }
                        OutlinedButton(onClick = { model.sheet = Sheet.Reserve() }, modifier = button,
                            enabled = !model.busy, contentPadding = PaddingValues(8.dp)) { Text("Cargar reserva") }
                    }
                }
                item {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf("Recipientes", "Movimientos").forEachIndexed { index, name ->
                            SegmentedButton(history == (index == 1), { history = index == 1 },
                                SegmentedButtonDefaults.itemShape(index, 2), icon = {}) { Text(name) }
                        }
                    }
                }
                if (history) {
                    if (movements.isEmpty()) item { Hint("Acá vas a ver los ingresos, las mamaderas, los traslados y los descartes.") }
                    items(movements) { move ->
                        MovementCard(move) {
                            model.sheet = move.bottle?.let { Sheet.Entry(it.kind, edit = it) } ?: Sheet.Container(move.item.id)
                        }
                    }
                } else if (bank.available.isEmpty()) {
                    item {
                        Surface(shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Heading("Sin leche guardada")
                                if (Feature.PUMP in data.features) {
                                    Hint("En una extracción, elegí Heladera o Freezer para guardar todo el volumen.")
                                }
                                Hint("Si ya tenés leche guardada, usá «Cargar reserva».")
                            }
                        }
                    }
                } else {
                    item {
                        Options(listOf("Todos") + MilkPlace.entries.map { it.title }, filter?.title ?: "Todos") { name ->
                            filter = MilkPlace.entries.find { it.title == name }
                        }
                    }
                    val visible = bank.available.filter { filter == null || it.place == filter }
                    item { Hint(if (visible.isEmpty()) "No hay recipientes en esta ubicación."
                        else "Del más antiguo al más reciente. Tocá uno para usarlo o moverlo.") }
                    items(visible, key = { it.id }) { item ->
                        ContainerCard(item) { model.sheet = Sheet.Container(item.id) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlaceBadge(place: MilkPlace) {
    val fridge = place == MilkPlace.FRIDGE
    Surface(shape = RoundedCornerShape(15.dp), color = if (fridge) Color(0xFFD7EEE6) else Color(0xFFDFECFF)) {
        Box(Modifier.padding(10.dp)) {
            Symbol(if (fridge) Glyph.FRIDGE else Glyph.SNOW, 22, if (fridge) pine else Color(0xFF355B88))
        }
    }
}

@Composable
private fun ContainerCard(item: MilkContainer, open: () -> Unit) {
    Surface(onClick = open, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PlaceBadge(item.place)
                Column(Modifier.weight(1f)) {
                    Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Hint(item.place.title)
                }
                Text("${item.remaining} ml", fontWeight = FontWeight.Bold, fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary)
                Symbol(Glyph.NEXT, 16)
            }
            LinearProgressIndicator(progress = { item.remaining.toFloat() / item.ml }, modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant,
                drawStopIndicator = {})
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Hint(item.extractedAt.milkDate())
                Hint("Inicial ${item.ml} ml")
            }
        }
    }
}

@Composable
internal fun MovementCard(move: MilkMovement, open: (() -> Unit)? = null) {
    Surface(shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().then(if (open == null) Modifier else Modifier.clickable(onClick = open)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(move.title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                if (move.delta != 0) Text((if (move.delta > 0) "+" else "") + "${move.delta} ml",
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                if (open != null) Symbol(Glyph.NEXT, 16)
            }
            Hint(if ((move.bottle?.milkUsed?.size ?: 0) > 1) move.at.milkDate()
                else move.item.name + " · " + move.at.milkDate())
            if (move.note.isNotBlank()) Hint(move.note)
        }
    }
}
