package com.marting94.registrobebe

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun HomeSettingsScreen(data: Journal, model: JournalModel, sheet: Sheet.CustomizeHome, back: () -> Unit) {
    var draft by sheet.draft
    var favorites by sheet.editingFavorites
    val scope = rememberCoroutineScope()
    val sectionsScroll = rememberScrollState()
    val favoritesScroll = rememberScrollState()
    val enabled = !model.busy
    fun close() { if (enabled) back() }
    BackHandler { close() }
    Column(Modifier.fillMaxSize()) {
        PageHeader("Personalizar inicio", ::close)
        Column(Modifier.padding(horizontal = 18.dp)) {
            Options(listOf("Apartados", "Favoritos"), if (favorites) "Favoritos" else "Apartados") {
                favorites = it == "Favoritos"
            }
        }
        Column(Modifier.weight(1f).verticalScroll(if (favorites) favoritesScroll else sectionsScroll)
            .padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (favorites) {
                FavoriteEditor(draft, data.features, enabled) { next ->
                    if (next.favorites.any { it !in draft.favorites }) {
                        scope.launch { favoritesScroll.animateScrollTo(0) }
                    }
                    draft = next
                }
            } else {
                Hint("Usá las flechas para ordenar. Desmarcá lo que quieras ocultar solo en Hoy.")
                SectionEditor(draft, data.features, enabled) { draft = it }
                Hint("Los cronómetros en curso siempre aparecen arriba. Tus registros y avisos se mantienen.")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            TextButton(enabled = enabled && draft != HomeLayout(), onClick = {
                draft = HomeLayout()
                scope.launch { (if (favorites) favoritesScroll else sectionsScroll).animateScrollTo(0) }
            }) {
                Symbol(Glyph.RESTORE, 18)
                Spacer(Modifier.width(6.dp))
                Text("Restablecer diseño original")
            }
            Primary("Guardar inicio", enabled = enabled && draft != data.profile.home) {
                model.save(data.withHome(draft), "Inicio actualizado")
            }
        }
    }
}

private fun HomeSection.label(features: Features) = when (this) {
    HomeSection.FEEDING -> if (features.plan) "Próxima y última toma" else "Última toma"
    HomeSection.REGISTER -> "Registrar y favoritos"
    HomeSection.SLEEP -> HomeAction.SLEEP.title
    HomeSection.AGENDA -> HomeAction.AGENDA.title
    HomeSection.HEALTH -> HomeAction.HEALTH.title
    HomeSection.MEDICINE -> "Medicamentos y suplementos"
    HomeSection.VACCINE -> HomeAction.VACCINE.title
    HomeSection.MILK_BANK -> HomeAction.MILK_BANK.title
    HomeSection.CONSULTATION -> HomeAction.CONSULTATION.title
    HomeSection.GROWTH -> HomeAction.GROWTH.title
    HomeSection.REPORT -> HomeAction.REPORT.title
    HomeSection.SUMMARY -> "Resumen de hoy"
    HomeSection.RECENT -> "Últimos registros"
}

@Composable
private fun SectionEditor(layout: HomeLayout, features: Features, enabled: Boolean, update: (HomeLayout) -> Unit) {
    val sections = layout.sections(features)
    Surface(shape = RoundedCornerShape(20.dp)) {
        Column {
            sections.forEachIndexed { index, item ->
                key(item) {
                    val label = item.label(features)
                    val shown = item !in layout.hidden
                    if (index > 0) DividerInset()
                    Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).heightIn(min = 60.dp)
                            .toggleable(shown, enabled, Role.Checkbox) { checked ->
                                update(layout.copy(hidden = if (checked) layout.hidden - item else layout.hidden + item))
                            }.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(shown, onCheckedChange = null, enabled = enabled)
                            Text(label, fontWeight = FontWeight.Medium, color = if (shown)
                                MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        MoveButtons(label, index, sections.lastIndex, enabled) {
                            update(layout.swapSections(item, sections[it]))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteEditor(layout: HomeLayout, features: Features, enabled: Boolean, update: (HomeLayout) -> Unit) {
    val favorites = layout.shortcuts(features)
    val available = HomeAction.entries.filter { it.available(features) && it !in favorites }
    val full = favorites.size == MAX_FAVORITES
    Hint(if (full) "Ya elegiste $MAX_FAVORITES favoritos. Quitá uno para agregar otro."
        else "Elegí hasta $MAX_FAVORITES favoritos. El resto estará en Más opciones.")
    if (HomeSection.REGISTER in layout.hidden) {
        FilledTonalButton(onClick = { update(layout.copy(hidden = layout.hidden - HomeSection.REGISTER)) },
            enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Mostrar Registrar y favoritos en Hoy")
        }
    }
    if (favorites.isNotEmpty()) Surface(shape = RoundedCornerShape(20.dp)) {
        Column {
            favorites.forEachIndexed { index, item ->
                key(item) {
                    if (index > 0) DividerInset()
                    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        ShortcutLabel(item, Modifier.weight(1f))
                        MoveButtons(item.title, index, favorites.lastIndex, enabled) {
                            update(layout.swapFavorites(item, favorites[it]))
                        }
                        IconButton(enabled = enabled, onClick = { update(layout.copy(favorites = layout.favorites - item)) },
                            modifier = Modifier.semantics { contentDescription = "Quitar ${item.title} de favoritos" }) {
                            Symbol(Glyph.CLOSE, 20)
                        }
                    }
                }
            }
        }
    }
    if (available.isNotEmpty()) {
        Heading("Más opciones")
        Surface(shape = RoundedCornerShape(20.dp)) {
            Column {
                available.forEachIndexed { index, item ->
                    if (index > 0) DividerInset()
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = enabled && !full,
                        role = Role.Button, onClickLabel = "Agregar a favoritos") { update(layout.addFavorite(item, features)) }
                        .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ShortcutLabel(item, Modifier.weight(1f))
                        if (!full) Symbol(Glyph.PLUS, 20, MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveButtons(label: String, index: Int, last: Int, enabled: Boolean, move: (Int) -> Unit) {
    IconButton(enabled = enabled && index > 0, onClick = { move(index - 1) },
        modifier = Modifier.semantics { contentDescription = "Subir $label" }) {
        Symbol(Glyph.UP, 22)
    }
    IconButton(enabled = enabled && index < last, onClick = { move(index + 1) },
        modifier = Modifier.semantics { contentDescription = "Bajar $label" }) {
        Symbol(Glyph.DOWN, 22)
    }
}

@Composable
private fun DividerInset() {
    HorizontalDivider(Modifier.padding(start = 48.dp), color = MaterialTheme.colorScheme.outlineVariant)
}
