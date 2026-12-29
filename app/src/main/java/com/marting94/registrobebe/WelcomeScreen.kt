package com.marting94.registrobebe

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.format.DateTimeFormatter

@Composable
internal fun WelcomeScreen(sheet: Sheet.Welcome, data: Journal, model: JournalModel) {
    val draft = sheet.draft
    val context = LocalContext.current
    val ready = !model.busy
    fun back() { if (ready) sheet.draft = draft.back() }
    BackHandler(enabled = draft.step != WelcomeStep.INTRO || !ready) { back() }
    if (draft.step == WelcomeStep.INTRO) {
        val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            if (it != null && model.sheet === sheet && !model.busy) model.backups.select(it)
        }
        WelcomeIntro(ready, start = { sheet.draft = draft.copy(step = WelcomeStep.PROFILE) }, restore = {
            runCatching { open.launch(arrayOf("*/*")) }
                .onFailure { model.error = "No se pudo abrir el selector de archivos." }
        }, skip = { model.save(data) })
        return
    }
    val last = draft.step == WelcomeStep.REMINDERS
    val valid = ready && (!last || draft.validInterval)
    fun finish(guide: Boolean) {
        val configured = draft.applyTo(data, context.canNotify(), context.canRemindBackup())
        model.save(configured, showGuide = guide)
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 22.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = ::back, enabled = ready,
                modifier = Modifier.semantics { contentDescription = "Volver" }) { Symbol(Glyph.PREVIOUS) }
            Text("Configuración inicial", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Hint("Paso ${draft.step.ordinal} de 3")
        }
        StepProgress(draft.step.ordinal, 3)
        key(draft.step) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)) {
                when (draft.step) {
                    WelcomeStep.INTRO -> Unit
                    WelcomeStep.PROFILE -> WelcomeProfile(draft) { sheet.draft = it }
                    WelcomeStep.FEATURES -> {
                        WelcomeHeading("¿Qué querés usar?", "Desactivá las funciones que no necesites. Podés volver a mostrarlas desde Perfil y ajustes.")
                        FeatureChoices(data, draft.features, ready) { sheet.draft = draft.copy(features = it) }
                    }
                    WelcomeStep.REMINDERS -> WelcomeReminders(draft, ready) { sheet.draft = it }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            if (last) {
                Primary("Guardar y ver guía", enabled = valid) { finish(true) }
                TextButton(onClick = { finish(false) }, enabled = valid, modifier = Modifier.fillMaxWidth()) {
                    Text("Guardar e ir a Hoy")
                }
            } else {
                Primary("Continuar", enabled = ready) {
                    val next = if (draft.step == WelcomeStep.PROFILE) WelcomeStep.FEATURES else WelcomeStep.REMINDERS
                    sheet.draft = draft.copy(step = next)
                }
            }
        }
    }
}

@Composable
private fun WelcomeIntro(enabled: Boolean, start: () -> Unit, restore: () -> Unit, skip: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val space = maxWidth.value / LocalDensity.current.fontScale
        val art = when {
            space >= 390 -> 136.dp
            space >= 325 -> 100.dp
            else -> 0.dp
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
            .padding(horizontal = 22.dp, vertical = 20.dp)) {
            Spacer(Modifier.weight(0.5f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.ic_nest), null, Modifier.size(46.dp))
                Text("Registro Bebé", fontWeight = FontWeight.Bold, fontSize = 26.sp,
                    lineHeight = 32.sp, letterSpacing = (-0.7).sp)
            }
            Spacer(Modifier.height(26.dp))
            Surface(shape = RoundedCornerShape(28.dp), color = pine, contentColor = Color.White) {
                Box(Modifier.fillMaxWidth().heightIn(min = 170.dp).background(Brush.horizontalGradient(
                    listOf(Color(0xFF194F47), Color(0xFF28695D))))) {
                    if (art > 0.dp) Box(Modifier.align(Alignment.BottomEnd)) { SleepingSun(art) }
                    Text("El día a día\nde tu bebé", Modifier.align(Alignment.CenterStart)
                        .padding(start = 22.dp, end = art.coerceAtLeast(22.dp), top = 26.dp, bottom = 26.dp).semantics { heading() },
                        fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.8).sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(28.dp))
            WelcomeTip(Glyph.BOOK, "Un diario a tu medida",
                "Elegí qué registrar, desde las tomas y el sueño hasta los controles de salud.")
            Spacer(Modifier.height(20.dp))
            WelcomeTip(Glyph.BACKUP, "Sin cuenta y sin conexión",
                "Los datos quedan en este celular. Para traer tu diario de otro teléfono, usá una copia .rbb.")
            Spacer(Modifier.height(32.dp))
            Spacer(Modifier.weight(1f))
            Primary("Empezar de cero", enabled = enabled, action = start)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = restore, enabled = enabled, shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Symbol(Glyph.RESTORE, 20)
                Spacer(Modifier.width(9.dp))
                Text("Restaurar una copia", fontSize = 16.sp)
            }
            TextButton(onClick = skip, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text("Ir directo a Hoy")
            }
        }
    }
}

@Composable
internal fun StepProgress(current: Int, total: Int) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
        .progressSemantics(current.toFloat(), 0f..total.toFloat()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) {
            Spacer(Modifier.weight(1f).height(4.dp).background(
                if (it < current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(4.dp)))
        }
    }
}

@Composable
internal fun WelcomeHeading(title: String, detail: String) {
    Text(title, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 26.sp,
        lineHeight = 32.sp, letterSpacing = (-0.6).sp)
    Hint(detail, Modifier.padding(top = 8.dp, bottom = 12.dp))
}

@Composable
internal fun WelcomeTip(icon: Glyph, title: String, detail: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(15.dp)) {
            Box(Modifier.padding(11.dp)) { Symbol(icon, 22, MaterialTheme.colorScheme.onPrimaryContainer) }
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Hint(detail, Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
private fun WelcomeProfile(draft: WelcomeDraft, update: (WelcomeDraft) -> Unit) {
    WelcomeHeading("El perfil de tu bebé", "Los dos datos son opcionales. Podés completarlos o cambiarlos más adelante en Perfil y ajustes.")
    Spacer(Modifier.height(8.dp))
    Field("Nombre o apodo", draft.name) { update(draft.copy(name = it)) }
    Spacer(Modifier.height(22.dp))
    Text("Fecha de nacimiento", fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        DayButton(draft.birth, draft.birth?.format(DateTimeFormatter.ofPattern("dd/MM/uuuu")) ?: "Elegir fecha",
            Modifier.weight(1f).heightIn(min = 50.dp)) { update(draft.copy(birth = it)) }
        if (draft.birth != null) IconButton(onClick = { update(draft.copy(birth = null)) },
            modifier = Modifier.semantics { contentDescription = "Quitar fecha" }) { Symbol(Glyph.CLOSE, 20) }
    }
    Spacer(Modifier.height(22.dp))
    WelcomeTip(Glyph.GROWTH, "Peso y crecimiento", "La fecha de nacimiento permite mostrar la edad del bebé en cada control.")
}

private enum class NoticeChoice { FEED, SLEEP, WEEKLY, MONTHLY }

@Composable
private fun WelcomeReminders(draft: WelcomeDraft, enabled: Boolean, change: (WelcomeDraft) -> Unit) {
    val context = LocalContext.current
    var request by rememberSaveable { mutableStateOf<NoticeChoice?>(null) }
    var denied by rememberSaveable { mutableStateOf(false) }
    fun enable(choice: NoticeChoice) {
        val backup = choice == NoticeChoice.WEEKLY || choice == NoticeChoice.MONTHLY
        denied = !context.canNotify() || (backup && !context.canRemindBackup())
        if (!denied) change(when (choice) {
            NoticeChoice.FEED -> draft.copy(reminders = true)
            NoticeChoice.SLEEP -> draft.copy(sleepNotice = true)
            NoticeChoice.WEEKLY -> draft.copy(backupDays = 7)
            NoticeChoice.MONTHLY -> draft.copy(backupDays = 30)
        })
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) request?.let(::enable) else denied = true
        request = null
    }
    fun ask(choice: NoticeChoice) {
        if (Build.VERSION.SDK_INT >= 33 && !context.canNotify()) {
            request = choice
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else enable(choice)
    }
    WelcomeHeading("Avisos y horarios", "Los avisos son opcionales. Android puede demorarlos para ahorrar batería.")
    if (denied) Hint("Para recibir avisos, habilitá las notificaciones de Registro Bebé en Android. Podés continuar sin ellas.",
        Modifier.padding(bottom = 14.dp).semantics { liveRegion = LiveRegionMode.Polite })
    if (draft.features.plan) {
        WelcomeNotice("Tomas y extracciones", "Avisame al empezar cada ventana del plan.", draft.reminders, enabled) {
            if (it) ask(NoticeChoice.FEED) else change(draft.copy(reminders = false))
        }
        Text("Intervalo entre tomas", Modifier.padding(top = 14.dp), fontWeight = FontWeight.SemiBold)
        Hint("Se cuenta desde el fin real de la última toma.", Modifier.padding(vertical = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field("Mínimo (min)", draft.minimum, Modifier.weight(1f), true) { change(draft.copy(minimum = it)) }
            Field("Máximo (min)", draft.maximum, Modifier.weight(1f), true) { change(draft.copy(maximum = it)) }
        }
        if (draft.validInterval) {
            Hint("Entre ${elapsed(draft.minimum.toLong() * MINUTE)} y ${elapsed(draft.maximum.toLong() * MINUTE)}",
                Modifier.padding(top = 6.dp))
        } else Text("Ingresá entre 1 y 1440 minutos, con el mínimo primero.", color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(16.dp))
    }
    if (Feature.SLEEP in draft.features) {
        WelcomeNotice("Sueño en curso", "Mostrá el tiempo en la pantalla de bloqueo con un aviso silencioso.", draft.sleepNotice, enabled) {
            if (it) ask(NoticeChoice.SLEEP) else change(draft.copy(sleepNotice = false))
        }
        Spacer(Modifier.height(18.dp))
    }
    Text("Recordatorio de copia", fontWeight = FontWeight.SemiBold)
    Hint("Elegí cada cuánto querés que te avisemos para guardar una copia de seguridad.", Modifier.padding(vertical = 6.dp))
    val options = mapOf("No" to 0, "7 días" to 7, "30 días" to 30)
    Options(options.keys.toList(), options.entries.first { it.value == draft.backupDays }.key) {
        if (enabled) when (options.getValue(it)) {
            0 -> change(draft.copy(backupDays = 0))
            7 -> ask(NoticeChoice.WEEKLY)
            30 -> ask(NoticeChoice.MONTHLY)
        }
    }
}

@Composable
private fun WelcomeNotice(title: String, detail: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().toggleable(checked, enabled, Role.Switch, onValueChange = change).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Hint(detail)
            }
            Switch(checked, onCheckedChange = null, enabled = enabled)
        }
    }
}
