package com.marting94.registrobebe

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.format.DateTimeFormatter

private fun Long.backupDate() = local().format(DateTimeFormatter.ofPattern("dd/MM/uuuu · HH:mm"))

private fun Journal.countLabel(): String {
    val count = events.size
    val photos = photoIds().size
    val documents = appointments.sumOf { it.documents.size }
    val agenda = buildString {
        if (appointments.isNotEmpty()) append(if (appointments.size == 1) " · 1 turno" else " · ${appointments.size} turnos")
        if (professionals.isNotEmpty()) append(if (professionals.size == 1) " · 1 profesional" else " · ${professionals.size} profesionales")
        if (documents > 0) append(" · $documents PDF")
    }
    val records = if (count == 1) "1 registro" else "$count registros"
    val bank = milkBank()
    val stock = if (bank.containers.isEmpty()) "" else " · ${bank.total} ml en el banco"
    val checks = when (growth.size) {
        0 -> ""
        1 -> " · 1 control de crecimiento"
        else -> " · ${growth.size} controles de crecimiento"
    }
    val plans = when (treatments.size) {
        0 -> ""
        1 -> " · 1 tratamiento"
        else -> " · ${treatments.size} tratamientos"
    }
    val vaccines = when (vaccinePlans.size) {
        0 -> ""
        1 -> " · 1 vacuna programada"
        else -> " · ${vaccinePlans.size} vacunas programadas"
    }
    return records + (if (photos == 1) " · 1 foto" else " · $photos fotos") + stock + checks + plans + vaccines + agenda
}

@Composable
internal fun BackupScreen(data: Journal, model: JournalModel) {
    val flow = model.backups
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
        if (it != null) flow.export(it)
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) flow.select(it)
    }
    fun chooseDestination() {
        val file = flow.saved ?: return
        runCatching { save.launch(file.name) }.onFailure { model.error = "No se pudo abrir el selector de archivos." }
    }
    fun chooseSource() {
        runCatching { open.launch(arrayOf("*/*")) }.onFailure { model.error = "No se pudo abrir el selector de archivos." }
    }
    BackHandler { flow.back() }
    Column(Modifier.fillMaxSize().imePadding()) {
        val title = when (flow.page) {
            BackupPage.CREATE, BackupPage.READY -> "Crear copia"
            BackupPage.UNLOCK, BackupPage.REVIEW -> "Restaurar copia"
            else -> "Copias de seguridad"
        }
        PageHeader(title, flow::back)
        flow.operation?.let { message ->
            Column(Modifier.fillMaxWidth().weight(1f).padding(28.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(18.dp))
                Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Hint("Mantené la app abierta hasta que termine.", Modifier.padding(top = 10.dp))
            }
            return@Column
        }
        key(flow.page) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (flow.page) {
                    BackupPage.CLOSED -> Unit
                    BackupPage.HOME -> BackupHome(data, model, ::chooseSource)
                    BackupPage.CREATE -> PasswordForm(true, flow::prepare)
                    BackupPage.UNLOCK -> {
                        PasswordForm(false, flow::unlock)
                        TextButton(onClick = ::chooseSource) { Text("Elegir otro archivo") }
                    }
                    BackupPage.READY -> {
                        val file = flow.saved ?: return@Column
                        BackupCard("Copia cifrada", data.countLabel(), file.name)
                        Hint("Falta guardarla. Elegí una carpeta del celular o Google Drive si aparece entre las ubicaciones.")
                        Primary("Elegir dónde guardar", action = ::chooseDestination)
                        TextButton(onClick = flow::back) { Text("Descartar copia") }
                    }
                    BackupPage.REVIEW -> flow.preview?.let { ReviewBackup(it, data, flow) }
                }
            }
        }
    }
}

@Composable
private fun BackupCard(title: String, detail: String, caption: String) {
    Surface(shape = RoundedCornerShape(24.dp), color = pine, contentColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Symbol(Glyph.BACKUP, 21)
                Text(title, fontWeight = FontWeight.Medium, fontSize = 16.sp)
            }
            Text(detail, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 27.sp)
            Text(caption, color = Color(0xFFD4F0E6), fontSize = 15.sp, lineHeight = 21.sp)
        }
    }
}

@Composable
private fun BackupHome(data: Journal, model: JournalModel, restore: () -> Unit) {
    val context = LocalContext.current
    val status = when {
        context.lastBackup > 0 -> "Última copia guardada el ${context.lastBackup.backupDate()}"
        context.lastRestore > 0 -> "Restauraste la copia del ${context.lastRestore.backupDate()}"
        else -> "Todavía no guardaste una copia en este celular."
    }
    BackupCard("Tu diario", data.countLabel(), status)
        Hint("La copia incluye el perfil, los ajustes, los registros, los tratamientos, el banco de leche, la vacunación, la agenda médica y todas las fotos y PDF adjuntos. Podés abrirla en otro celular con tu contraseña.")
    if (data.sleep != null) Hint("Al restaurar vas a poder revisar el fin del sueño pendiente antes de guardarlo.")
    Primary("Crear copia", enabled = !model.busy, action = model.backups::create)
    OutlinedButton(onClick = restore, enabled = !model.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Symbol(Glyph.RESTORE, 20)
        Spacer(Modifier.width(8.dp))
        Text("Restaurar una copia")
    }
    Hint("Para restaurar, elegí un archivo .rbb. Podés revisar su contenido antes de confirmar.")
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Heading("Recordatorio de copia")
    BackupFrequency(data, model)
}

@Composable
private fun BackupFrequency(data: Journal, model: JournalModel) {
    val context = LocalContext.current
    val days = data.profile.backupDays
    var requested by rememberSaveable { mutableIntStateOf(0) }
    var allowed by remember { mutableStateOf(context.canRemindBackup()) }
    var denied by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        allowed = context.canRemindBackup()
        onPauseOrDispose { }
    }
    fun update(value: Int) {
        if (value != days) model.save(data.copy(profile = data.profile.copy(backupDays = value)),
            if (value == 0) "Recordatorio desactivado" else "Recordatorio cada $value días")
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted && context.canRemindBackup()
        denied = !allowed
        if (allowed) update(requested)
    }
    val choices = mapOf("No" to 0, "7 días" to 7, "30 días" to 30)
    Options(choices.keys.toList(), choices.entries.firstOrNull { it.value == days }?.key) { label ->
        val selected = choices.getValue(label)
        if (!model.busy) {
            when {
                selected == 0 || context.canRemindBackup() -> {
                    denied = false
                    update(selected)
                }
                Build.VERSION.SDK_INT >= 33 && !context.canNotify() -> {
                    requested = selected
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                else -> denied = true
            }
        }
    }
    Hint("Te avisamos para que hagas una copia. El guardado es manual y los avisos de tomas se configuran aparte.")
    if (!allowed && (denied || days != 0)) {
        Hint("Activá las notificaciones en Android y elegí la frecuencia.")
        TextButton(onClick = {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }.onFailure { model.error = "Abrí las notificaciones de Registro Bebé desde los ajustes de Android." }
        }) { Text("Abrir ajustes de Android") }
    }
}

@Composable
private fun PasswordForm(creating: Boolean, confirm: (CharArray) -> Unit) {
    // Keep passwords out of saved instance state, screenshots and the recents preview.
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val window = LocalActivity.current?.window
    DisposableEffect(window) {
        val flag = WindowManager.LayoutParams.FLAG_SECURE
        val protected = window != null && window.attributes.flags and flag != 0
        window?.addFlags(flag)
        onDispose { if (!protected) window?.clearFlags(flag) }
    }
    Heading(if (creating) "Protegé tu copia" else "Abrí tu copia")
    Hint(if (creating) "Usá al menos $MIN_BACKUP_PASSWORD caracteres. Guardá la contraseña en un lugar seguro. Si la olvidás, no podrás abrir esta copia."
        else "Ingresá la contraseña que elegiste al crear el archivo. Primero vamos a verificar la copia.")
    @Composable
    fun field(label: String, value: String, next: Boolean, change: (String) -> Unit) {
        OutlinedTextField(value = value, onValueChange = change, singleLine = true,
            modifier = Modifier.fillMaxWidth(), label = { Text(label) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false,
                imeAction = if (next) ImeAction.Next else ImeAction.Done))
    }
    field("Contraseña", password, creating) { password = it }
    if (creating) {
        field("Repetir contraseña", repeat, false) { repeat = it }
        if (repeat.isNotEmpty() && password != repeat) {
            Text("Las contraseñas no coinciden.", color = MaterialTheme.colorScheme.error)
        }
    }
    val valid = password.isNotBlank() && (!creating || password.length >= MIN_BACKUP_PASSWORD && password == repeat)
    Primary(if (creating) "Preparar copia" else "Verificar copia", enabled = valid) {
        val secret = password.toCharArray()
        password = ""
        repeat = ""
        confirm(secret)
    }
    if (creating) Hint("Después vas a poder elegir el celular o Google Drive, si está disponible en Android.")
}

@Composable
private fun ReviewBackup(content: BackupContent, current: Journal, flow: BackupController) {
    val data = content.journal
    var confirm by remember { mutableStateOf(false) }
    BackupCard("Copia verificada", data.countLabel(), "Creada el ${content.createdAt.backupDate()}")
    if (data.profile.name.isNotBlank()) Text(data.profile.name, fontWeight = FontWeight.SemiBold)
    if (data.timer != null) Hint("La copia contiene una toma en pausa. Podés retomarla desde Hoy.")
    if (data.sleep != null) Hint("Hay un sueño pendiente. Revisá el horario del despertar en Hoy → Sueño.")
    if (data.treatments.isNotEmpty()) Hint("Revisá las dosis y los avisos de los tratamientos después de restaurar. La copia puede no incluir las últimas administraciones.")
    if (data.vaccinePlans.isNotEmpty()) Hint("Revisá las fechas de vacunación. Solo se reprograman los avisos futuros.")
    if (data.appointments.isNotEmpty()) Hint("Revisá los turnos de la agenda. Solo se reprograman los avisos futuros.")
    Heading("En este celular")
    Text(current.countLabel())
    if (current.timer != null || current.sleep != null) Hint("También se reemplazarán los cronómetros actuales.")
    Hint("Se reemplazarán el diario, la agenda médica, los controles de crecimiento, el banco de leche, los adjuntos, el perfil y los ajustes actuales. Los registros de los dos diarios no se combinan.")
    Hint("Si querés conservar los datos actuales, cancelá y guardá una copia primero.")
    Primary("Restaurar esta copia") { confirm = true }
    OutlinedButton(onClick = flow::back, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Cancelar") }
    if (confirm) Confirm("¿Reemplazar el diario?", "Los datos actuales se reemplazarán por los de la copia del ${content.createdAt.backupDate()}. Esta acción no se puede deshacer.",
        "Reemplazar", { confirm = false }) {
        confirm = false
        flow.restore()
    }
}
