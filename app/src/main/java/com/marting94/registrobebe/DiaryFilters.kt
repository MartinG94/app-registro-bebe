package com.marting94.registrobebe

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

private val periods = mapOf("Hoy" to 1, "7 días" to 7, "15 días" to 15, "30 días" to 30)

private fun DiaryQuery.period(today: LocalDate) =
    periods.entries.firstOrNull { recent(it.value, today) == this }?.key

private fun DiaryQuery.dateLabel(today: LocalDate): String? {
    period(today)?.let { return if (it == "Hoy") it else "Últimos $it" }
    val start = from?.let { LocalDate.ofEpochDay(it).format(reportDate) }
    val end = to?.let { LocalDate.ofEpochDay(it).format(reportDate) }
    return when {
        start == end -> start
        start == null -> "Hasta $end"
        end == null -> "Desde $start"
        else -> "$start – $end"
    }
}

@Composable
internal fun DiaryFilters(query: DiaryQuery, types: List<String>, today: LocalDate, count: Int?,
                          change: (DiaryQuery) -> Unit) {
    val focus = LocalFocusManager.current
    var editing by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = query.text, onValueChange = { change(query.copy(text = it)) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        singleLine = true, shape = RoundedCornerShape(18.dp),
        placeholder = { Text("Buscar en el diario") },
        leadingIcon = { Symbol(Glyph.SEARCH, 22) },
        trailingIcon = if (query.text.isEmpty()) null else ({
            IconButton(onClick = { change(query.copy(text = "")) },
                modifier = Modifier.semantics { contentDescription = "Borrar texto" }) { Symbol(Glyph.CLOSE, 20) }
        }),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() })
    )
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
        itemVerticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(onClick = { focus.clearFocus(); editing = true }) {
            Symbol(Glyph.CUSTOMIZE, 18)
            Spacer(Modifier.width(8.dp))
            Text("Filtros")
        }
        Hint(remember(count) {
            when (count) {
                null -> "Buscando…"
                1 -> "1 resultado"
                else -> NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-AR")).format(count) + " resultados"
            }
        })
        if (query.active) TextButton(onClick = { focus.clearFocus(); change(DiaryQuery()) }) {
            Text("Limpiar")
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (query.type != ALL_HISTORY) AppliedFilter(query.type) { change(query.select(ALL_HISTORY)) }
        query.detail?.let { AppliedFilter(it) { change(query.copy(detail = null)) } }
        query.dateLabel(today)?.let { AppliedFilter(it) { change(query.copy(from = null, to = null)) } }
        if (query.photos) AppliedFilter("Con fotos") { change(query.copy(photos = false)) }
        if (query.consultationOnly) AppliedFilter(query.consultation.label) {
            change(query.copy(consultation = ConsultationFilter.ALL))
        }
    }
    if (editing) FilterSheet(query, types, today, { editing = false }) {
        change(it)
        editing = false
    }
}

@Composable
private fun AppliedFilter(label: String, remove: () -> Unit) {
    InputChip(selected = true, onClick = remove, label = { Text(label) }, trailingIcon = { Symbol(Glyph.CLOSE, 16) },
        modifier = Modifier.semantics { contentDescription = "Quitar filtro $label" })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(query: DiaryQuery, types: List<String>, today: LocalDate, close: () -> Unit,
                        apply: (DiaryQuery) -> Unit) {
    var draft by rememberSaveable { mutableStateOf(query) }
    ModalBottomSheet(onDismissRequest = close, containerColor = MaterialTheme.colorScheme.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.widthIn(max = 620.dp).fillMaxWidth().align(Alignment.CenterHorizontally)
            .padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Heading("Filtros del diario")
                TextButton(onClick = { draft = DiaryQuery(text = query.text) }) { Text("Restablecer") }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Hint("Tipo de registro")
                TypeMenu(types, draft.type) { draft = draft.select(it) }
                if (draft.details.isNotEmpty()) {
                    Options(listOf(ALL_HISTORY) + draft.details, draft.detail ?: ALL_HISTORY) { choice ->
                        draft = draft.copy(detail = choice.takeUnless { it == ALL_HISTORY })
                    }
                }
                if (draft.type == TREATMENT_HISTORY) Hint("En tratamientos se filtra por fecha de inicio.")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Hint("Período")
                    TextButton(onClick = { draft = draft.copy(from = null, to = null) },
                        enabled = draft.from != null || draft.to != null) { Text("Quitar fechas") }
                }
                Options(periods.keys.toList(), draft.period(today)) {
                    draft = draft.recent(periods.getValue(it), today)
                }
                PlannedDate(draft.from, "Desde", draft.to ?: today.toEpochDay()) { draft = draft.copy(from = it) }
                PlannedDate(draft.to, "Hasta", draft.from ?: today.toEpochDay()) { draft = draft.copy(to = it) }
                if (!draft.validDates) Text("La fecha final debe ser igual o posterior al inicio.",
                    color = MaterialTheme.colorScheme.error)
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(draft.photos, role = Role.Checkbox) { draft = draft.copy(photos = it) },
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(draft.photos, onCheckedChange = null)
                    Spacer(Modifier.width(12.dp))
                    Text("Solo registros con fotos")
                }
                Hint("Consulta pediátrica")
                Options(ConsultationFilter.entries.map { it.label }, draft.consultation.label) { label ->
                    draft = draft.copy(consultation = ConsultationFilter.entries.first { it.label == label })
                }
            }
            Primary("Aplicar filtros", Modifier.padding(vertical = 14.dp), enabled = draft.validDates) { apply(draft) }
        }
    }
}

@Composable
private fun TypeMenu(types: List<String>, selected: String, select: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(if (selected == ALL_HISTORY) "Todos los tipos" else selected, Modifier.weight(1f))
            Symbol(Glyph.DOWN, 18)
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }, modifier = Modifier.widthIn(min = 232.dp),
            containerColor = MaterialTheme.colorScheme.surface) {
            types.forEach { type ->
                DropdownMenuItem(text = { Text(type) }, onClick = {
                    select(type)
                    expanded = false
                }, trailingIcon = { RadioButton(selected = type == selected, onClick = null) })
            }
        }
    }
}
