package com.marting94.registrobebe

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun MilkDestination(place: MilkPlace?, choose: (MilkPlace?) -> Unit, label: String,
                             rename: (String) -> Unit, locked: MilkStorage? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Hint("Destino de la extracción")
        if (locked == null) {
            val immediate = "Uso inmediato"
            Options(listOf(immediate) + MilkPlace.entries.map { it.title }, place?.title ?: immediate) { value ->
                choose(MilkPlace.entries.find { it.title == value })
            }
        } else {
            Text("${locked.initial.title} · Ahora en ${locked.place.title.lowercase()}")
            Hint("Para mover el recipiente, abrí el banco de leche.")
        }
        if (place != null) {
            Hint("Se guarda todo el volumen en un solo recipiente.")
            Field("Etiqueta (opcional)", label) { rename(it.take(40)) }
        } else Hint("Esta extracción queda fuera del banco.")
    }
}

@Composable
internal fun MilkSource(bank: MilkBank, start: Long, requested: Int, enabled: Boolean, setEnabled: (Boolean) -> Unit,
                        selected: Map<String, String>, portions: Map<String, Int>, change: (Map<String, String>) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    val used = portions.values.sumOf { it.toLong() }
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(enabled, role = Role.Switch) {
                setEnabled(it)
                if (it && selected.isEmpty()) choosing = true
            }, verticalAlignment = Alignment.CenterVertically) {
                Text("Usar leche del banco", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Switch(enabled, onCheckedChange = null)
            }
            if (enabled) {
                selected.forEach { (id, value) ->
                    val item = bank.find(id) ?: return@forEach
                    val ml = portions[id] ?: 0
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(item.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            if (requested > 0) Text("$ml ml", fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary)
                        }
                        Hint("${item.place.title} · ${item.extractedAt.milkDate()}")
                        if (selected.size == 1) {
                            Hint(if (requested > 0) "Disponibles ${item.remaining} ml · Quedarán ${item.remaining - ml} ml"
                                else "Disponibles ${item.remaining} ml")
                        } else {
                            OutlinedTextField(value, { entered ->
                                if (entered.all(Char::isDigit) && entered.length <= 10) change(selected + (id to entered))
                            }, Modifier.fillMaxWidth(), singleLine = true,
                                label = { Text(if (value.isBlank()) "Sugerido · $ml de ${item.remaining} ml"
                                    else "Disponibles ${item.remaining} ml") },
                                suffix = { if (value.isNotEmpty()) Text("ml") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                isError = ml > item.remaining || (requested > 0 && ml <= 0))
                        }
                    }
                }
                if (selected.size > 1) Hint("Podés cambiar el reparto. Un campo vacío usa la cantidad sugerida.")
                val message = when {
                    selected.isEmpty() -> "Elegí los recipientes que usaste."
                    requested <= 0 -> "Ingresá la cantidad de la mamadera."
                    selected.any { (id, _) -> (bank.find(id)?.extractedAt ?: Long.MAX_VALUE) > start } ->
                        "Revisá la hora de la mamadera. Hay leche extraída después."
                    selected.any { (id, _) -> (portions[id] ?: 0) > (bank.find(id)?.remaining ?: 0L) } ->
                        "Una cantidad supera lo disponible en ese recipiente."
                    used < requested -> "Faltan ${requested - used} ml. Revisá el reparto o elegí otro recipiente."
                    used > requested -> "Sobran ${used - requested} ml. Revisá el reparto."
                    portions.values.any { it <= 0 } -> "Ajustá las cantidades o quitá los recipientes sin usar."
                    else -> null
                }
                if (message != null && (requested <= 0 || selected.isEmpty())) Hint(message)
                else if (message != null) Text(message, color = MaterialTheme.colorScheme.error, fontSize = 14.sp, lineHeight = 19.sp)
                else Text("Se descontarán $used ml al guardar.", color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (selected.isEmpty()) "Elegir recipientes" else "Cambiar recipientes")
                }
            }
        }
    }
    if (choosing) {
        ContainerPicker(bank, start, selected.keys, { choosing = false; if (selected.isEmpty()) setEnabled(false) }) { ids ->
            val keep = ids.size > 1 && selected.size > 1
            change(ids.associateWith { if (keep) selected[it].orEmpty() else "" })
            choosing = false
        }
    }
}

@Composable
private fun ContainerPicker(bank: MilkBank, start: Long, previous: Set<String>, dismiss: () -> Unit,
                            apply: (List<String>) -> Unit) {
    var ids by remember { mutableStateOf(previous.toList()) }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Elegí los recipientes") },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                item { Hint("Marcá uno o varios. Podés ajustar los ml antes de guardar la mamadera.") }
                items(bank.available, key = { it.id }) { item ->
                    val checked = item.id in ids
                    val eligible = item.extractedAt <= start
                    Row(Modifier.fillMaxWidth().toggleable(checked, enabled = eligible || checked, role = Role.Checkbox) {
                        ids = if (checked) ids - item.id else ids + item.id
                    }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.SemiBold)
                            Hint("${item.place.title} · ${item.remaining} ml")
                            Hint(item.extractedAt.milkDate())
                            if (!eligible) Hint("Posterior a esta toma")
                        }
                        Checkbox(checked, onCheckedChange = null, enabled = eligible || checked)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }, confirmButton = {
            TextButton(onClick = { apply(ids) }, enabled = ids.isNotEmpty()) { Text("Listo · ${ids.size}") }
        }, dismissButton = { TextButton(onClick = dismiss) { Text("Cancelar") } })
}
