package com.marting94.registrobebe

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

private val HomeAction.glyph get() = when (this) {
    HomeAction.AGENDA -> Glyph.AGENDA
    HomeAction.GROWTH -> Glyph.GROWTH
    HomeAction.MILK_BANK -> Glyph.MILK
    HomeAction.CONSULTATION -> Glyph.QUESTION
    HomeAction.HANDS_FREE -> Glyph.VOICE
    HomeAction.PLAN -> Glyph.CLOCK
    HomeAction.HISTORY -> Glyph.BOOK
    HomeAction.CALENDAR -> Glyph.CALENDAR
    HomeAction.STATISTICS -> Glyph.CHART
    HomeAction.REPORT -> Glyph.DOCUMENT
    else -> requireNotNull(kind).glyph
}

private val HomeAction.shortTitle get() = when (this) {
    HomeAction.AGENDA -> "Agenda"
    HomeAction.GROWTH -> "Crecimiento"
    HomeAction.HEALTH -> "Salud"
    HomeAction.CONSULTATION -> "Pediatría"
    HomeAction.VACCINE -> "Vacunas"
    else -> title
}

@Composable
internal fun ShortcutLabel(item: HomeAction, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Symbol(item.glyph, 22, MaterialTheme.colorScheme.primary)
        Text(item.title, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun HomeFavorites(items: List<HomeAction>, handsFree: Boolean, enabled: Boolean,
                           open: (HomeAction) -> Unit, more: () -> Unit) {
    if (items.isEmpty()) {
        MoreButton(enabled, more)
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val space = maxWidth.value / LocalDensity.current.fontScale
        val columns = if (space < 320) 2 else 4
        val compact = space < 350
        val heading = if (items.all { it.kind in listOf(Kind.BREAST, Kind.BOTTLE, Kind.PUMP, Kind.DIAPER) })
            "Registrar" else "Favoritos"
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Heading(heading, Modifier.weight(1f))
                if (handsFree && HomeAction.HANDS_FREE !in items) {
                    if (compact) {
                        IconButton(onClick = { open(HomeAction.HANDS_FREE) }, enabled = enabled,
                            modifier = Modifier.semantics { contentDescription = "Manos libres" }) {
                            Symbol(Glyph.VOICE, 22, MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        TextButton(onClick = { open(HomeAction.HANDS_FREE) }, enabled = enabled) {
                            Symbol(Glyph.VOICE, 18)
                            Spacer(Modifier.width(6.dp))
                            Text("Manos libres")
                        }
                    }
                }
                TextButton(onClick = more, enabled = enabled, modifier = if (compact)
                    Modifier.semantics { contentDescription = "Más opciones" } else Modifier) {
                    Symbol(Glyph.GRID, 17)
                    Spacer(Modifier.width(6.dp))
                    Text(if (compact) "Más" else "Más opciones")
                }
            }
            items.chunked(columns).forEach { group ->
                Row(Modifier.fillMaxWidth()) {
                    group.forEach { item ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                            .clickable(enabled = enabled, role = Role.Button) { open(item) }
                            .semantics { contentDescription = item.title }.padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            if (item.kind != null) KindBadge(item.kind, true)
                            else Surface(shape = RoundedCornerShape(21.dp),
                                color = MaterialTheme.colorScheme.primaryContainer) {
                                Box(Modifier.padding(15.dp)) {
                                    Symbol(item.glyph, 29, MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                            Spacer(Modifier.height(7.dp))
                            Text(item.shortTitle, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                                textAlign = TextAlign.Center, lineHeight = 17.sp, letterSpacing = (-0.25).sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MoreButton(enabled: Boolean, more: () -> Unit) {
    FilledTonalButton(onClick = more, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Symbol(Glyph.GRID, 18)
        Spacer(Modifier.width(8.dp))
        Text("Más opciones")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoreHomeOptions(actions: List<HomeAction>, dismiss: () -> Unit,
                             customize: () -> Unit, open: (HomeAction) -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = MaterialTheme.colorScheme.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Heading("Más opciones")
            FilledTonalButton(onClick = customize, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Symbol(Glyph.CUSTOMIZE, 19)
                Spacer(Modifier.width(8.dp))
                Text("Personalizar inicio")
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (maxWidth.value / LocalDensity.current.fontScale < 335) 1 else 2
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.chunked(columns).forEach { group ->
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.forEach { item ->
                                Surface(onClick = { open(item) }, modifier = Modifier.weight(1f)
                                    .fillMaxHeight().heightIn(min = 60.dp), shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant) {
                                    ShortcutLabel(item, Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                }
                            }
                            if (group.size < columns) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
