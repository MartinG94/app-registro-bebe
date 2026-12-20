package com.marting94.registrobebe

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

// Android Voice Access activates the same labeled buttons as touch. No microphone or custom service.
@Composable
internal fun HandsFreeScreen(data: Journal, plan: Plan, now: Long, model: JournalModel, back: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val timer = data.timer
    var started by rememberSaveable { mutableStateOf(timer != null) }
    DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }
    LaunchedEffect(timer != null) {
        if (timer != null) started = true else if (started) back()
    }
    BackHandler(model.sheet == null) { back() }
    Column(Modifier.fillMaxSize()) {
        PageHeader("Manos libres", back)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (timer == null) {
                Heading("Iniciar toma a pecho")
                val info = listOfNotNull("Turno de ${plan.next.window}".takeIf { data.features.plan },
                    data.lastBreast?.let { "Último pecho ${it.lastSide.lowercase()}" })
                if (info.isNotEmpty()) Hint(info.joinToString(" · "))
                Kind.BREAST.options.forEach { side ->
                    Primary("Pecho ${side.lowercase()}", enabled = !model.busy) {
                        val start = System.currentTimeMillis()
                        model.save(data.copy(timer = NursingTimer(start, side, slot = data.slotFor(Kind.BREAST, plan, start))))
                    }
                }
            } else TimerCard(timer, data, model, now)
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Heading("Acceso por voz de Android")
                    Text(when {
                        timer == null -> "Con Acceso por voz activo, decí «Presionar pecho izquierdo» o «Presionar pecho derecho»."
                        timer.runningSince == null -> "Decí «Presionar reanudar» para continuar o «Presionar finalizar y guardar» para cerrar la toma."
                        else -> "Decí «Presionar pausar», «Presionar cambiar lado» o «Presionar finalizar y guardar»."
                    })
                }
            }
            Hint("La pantalla se mantiene encendida mientras estés acá. Podés volver a Hoy sin detener la toma.")
            Hint("Si es la primera vez, instalá y activá Acceso por voz de Google en Accesibilidad. Registro Bebé no escucha ni graba audio.")
            OutlinedButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    .onFailure { model.error = "Abrí Ajustes de Android y buscá Acceso por voz en Accesibilidad." }
            }, modifier = Modifier.fillMaxWidth()) { Text("Abrir accesibilidad") }
        }
    }
}
