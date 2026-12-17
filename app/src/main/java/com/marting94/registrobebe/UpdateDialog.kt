package com.marting94.registrobebe

import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
internal fun UpdateButton(updates: UpdateController, enabled: Boolean) {
    Surface(onClick = updates::search, enabled = enabled, shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 15.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Symbol(Glyph.UPDATE, 22)
            Column(Modifier.weight(1f)) {
                Text("Buscar actualizaciones", fontWeight = FontWeight.SemiBold)
                Text("Versión instalada · ${updates.version}", fontSize = 14.sp)
            }
            Symbol(Glyph.NEXT, 18)
        }
    }
    if (updates.step != UpdateStep.CLOSED) UpdateDialog(updates)
}

@Composable
private fun UpdateDialog(updates: UpdateController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val step = updates.step
    val release = updates.release
    val busy = step == UpdateStep.LOOKING || step == UpdateStep.DOWNLOADING || step == UpdateStep.CHECKING
    val ready = step == UpdateStep.READY
    var canInstall by remember { mutableStateOf(false) }
    var warning by remember(step) { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        canInstall = context.packageManager.canRequestPackageInstalls()
        if (!canInstall) warning = "El permiso sigue desactivado. Podés volver a intentarlo o cerrar esta ventana."
    }
    val installer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        canInstall = context.packageManager.canRequestPackageInstalls()
    }
    LaunchedEffect(ready) {
        if (ready) canInstall = context.packageManager.canRequestPackageInstalls()
    }
    val title = when (step) {
        UpdateStep.LOOKING -> "Buscando actualizaciones"
        UpdateStep.CURRENT -> "Estás al día"
        UpdateStep.OFFER -> "Actualización disponible"
        UpdateStep.DOWNLOADING -> if (updates.percent == 100) "Verificando la APK" else "Descargando actualización"
        UpdateStep.CHECKING -> "Verificando la APK"
        UpdateStep.READY -> "Actualización verificada"
        UpdateStep.ERROR -> "No se pudo actualizar"
        UpdateStep.CLOSED -> return
    }
    AlertDialog(onDismissRequest = updates::close,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Symbol(if (ready || step == UpdateStep.CURRENT) Glyph.VERIFIED else Glyph.UPDATE, 30,
                MaterialTheme.colorScheme.primary)
        },
        title = { Text(title, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (step == UpdateStep.LOOKING || step == UpdateStep.CHECKING) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                when (step) {
                    UpdateStep.LOOKING -> Text("Consultando la última versión estable en GitHub…")
                    UpdateStep.CURRENT -> Text("Tenés la versión ${updates.version}. No hay una actualización más reciente en GitHub.")
                    UpdateStep.ERROR -> Text(updates.message)
                    else -> {
                        if (release == null) return@Column
                        val size = String.format(Locale.forLanguageTag("es-AR"), "%.1f MB", release.size / 1_000_000.0)
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Registro Bebé ${release.version}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                Text("${updates.version} → ${release.version}  ·  $size")
                            }
                        }
                        when (step) {
                            UpdateStep.OFFER -> Text("La APK se descarga de GitHub. La app comprobará el archivo y su firma antes de instalarlo.")
                            UpdateStep.DOWNLOADING -> {
                                LinearProgressIndicator({ updates.percent / 100f }, Modifier.fillMaxWidth())
                                Text("${updates.percent} % de $size")
                            }
                            UpdateStep.CHECKING -> Text("Comprobando la integridad, la versión y la firma…")
                            UpdateStep.READY -> {
                                Text("El archivo coincide con el publicado en GitHub y tiene la misma firma que tu app.")
                                Text(if (canInstall) "Android te pedirá confirmar la actualización. Tu diario se conserva."
                                    else "Para continuar, habilitá «Permitir desde esta fuente» para Registro Bebé y volvé acá. Android te pedirá confirmar la instalación.")
                                warning?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (step) {
                UpdateStep.OFFER -> Button(onClick = updates::download) { Text("Descargar") }
                UpdateStep.CURRENT -> Button(onClick = updates::close) { Text("Entendido") }
                UpdateStep.ERROR -> Button(onClick = updates::search) { Text("Volver a buscar") }
                UpdateStep.READY -> Button(onClick = {
                    warning = null
                    if (!context.packageManager.canRequestPackageInstalls()) {
                        canInstall = false
                        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
                        runCatching { permission.launch(intent) }.onFailure {
                            warning = "Revisá el permiso para instalar apps desconocidas en los ajustes de Android."
                        }
                    } else {
                        scope.launch {
                            val intent = updates.prepareInstall() ?: return@launch
                            runCatching { installer.launch(intent) }.onFailure {
                                warning = "Android no pudo abrir el instalador. Revisá los permisos del dispositivo."
                            }
                        }
                    }
                }) { Text(if (canInstall) "Instalar" else "Abrir ajustes") }
                else -> Unit
            }
        },
        dismissButton = {
            if (step != UpdateStep.CURRENT) TextButton(onClick = updates::close) {
                Text(if (busy) "Cancelar" else if (step == UpdateStep.ERROR) "Cerrar" else "Más tarde")
            }
        })
}
