package com.marting94.registrobebe

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun DeviceSetup() {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    Hint("Primero configurá un PIN, patrón o contraseña para la pantalla del celular.")
    OutlinedButton(onClick = {
        failed = runCatching { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }.isFailure
    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Abrir ajustes de Android") }
    if (failed) Hint("Buscá «Bloqueo de pantalla» en los ajustes del celular.")
}

@Composable
internal fun LockedDiary(access: AccessModel, unlock: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 400.dp).fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Box(Modifier.padding(22.dp)) { Symbol(Glyph.LOCK, 38) }
                }
                Text("Diario bloqueado", fontWeight = FontWeight.Bold, fontSize = 28.sp, textAlign = TextAlign.Center)
                if (access.secureDevice) {
                    Text("Verificá tu identidad con Android para abrir Registro Bebé.",
                        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    access.message?.let { Hint(it) }
                    Primary("Desbloquear", enabled = access.pending == null && !access.saving, action = unlock)
                } else DeviceSetup()
            }
        }
    }
}

@Composable
internal fun SecurityScreen(access: AccessModel, verify: (Verification) -> Unit, close: () -> Unit) {
    val saved = access.session.delay
    var enabled by rememberSaveable(saved) { mutableStateOf(saved != null) }
    var delay by rememberSaveable(saved) { mutableStateOf(saved ?: LockDelay.IMMEDIATE) }
    val chosen = delay.takeIf { enabled }
    val busy = access.saving || access.pending != null
    fun back() {
        if (!busy) {
            access.clearMessage()
            close()
        }
    }
    BackHandler { back() }
    Column(Modifier.fillMaxSize()) {
        PageHeader("Seguridad y privacidad", ::back)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.fillMaxWidth().toggleable(enabled, enabled = !busy, role = Role.Switch) {
                    access.clearMessage()
                    enabled = it
                }.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Symbol(Glyph.LOCK, 24, MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text("Bloqueo de la app", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        Hint(when {
                            chosen != saved -> "Pendiente de confirmar"
                            saved == null -> "Desactivado"
                            else -> "Activo · ${saved.label}"
                        })
                    }
                    Switch(checked = enabled, onCheckedChange = null, enabled = !busy)
                }
            }
            Text("Usá la huella, otra biometría compatible o la clave de pantalla del celular. Android verifica tu identidad.")
            if (enabled) {
                if (!access.secureDevice) DeviceSetup()
                Heading("Al salir de la app")
                Options(LockDelay.entries.map { it.label }, delay.label) { label ->
                    if (!busy) {
                        access.clearMessage()
                        delay = LockDelay.entries.first { it.label == label }
                    }
                }
                Hint("Al apagar la pantalla o iniciar la app desde cero, siempre se pide desbloquear. Los cronómetros siguen funcionando.")
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Hint("El widget y los avisos siguen mostrando sus detalles. Al abrir el diario desde ellos se respeta el mismo bloqueo.")
            Hint("El bloqueo se aplica solo en este celular. Las copias de seguridad conservan su propia contraseña.")
            if (Build.VERSION.SDK_INT < 33 && enabled) Hint("En esta versión de Android, el bloqueo también impide capturas de pantalla.")
            access.message?.let { Text(it, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium) }
        }
        if (chosen != saved) {
            val action = when {
                chosen == null -> "Desactivar bloqueo"
                saved == null -> "Activar bloqueo"
                else -> "Guardar cambios"
            }
            Primary(action, Modifier.padding(20.dp), enabled = !busy && access.secureDevice) {
                verify(Verification.Change(chosen))
            }
        } else if (saved != null) {
            Primary("Bloquear ahora", Modifier.padding(20.dp), enabled = !busy) { access.lock() }
        }
    }
}
