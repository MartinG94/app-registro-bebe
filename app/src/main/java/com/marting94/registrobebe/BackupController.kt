package com.marting94.registrobebe

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.viewModelScope
import java.io.EOFException
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class BackupPage { CLOSED, HOME, CREATE, READY, UNLOCK, REVIEW }

internal class BackupController(
    private val model: JournalModel, private val store: JournalStore, private val files: BackupFiles
) {
    private val app = model.getApplication<Application>()
    var page by mutableStateOf(BackupPage.CLOSED)
        private set
    val open get() = page != BackupPage.CLOSED
    var operation by mutableStateOf<String?>(null)
        private set
    var saved by mutableStateOf<SavedBackup?>(null)
        private set
    private var source: Uri? = null
    private var staged by mutableStateOf<StagedBackup?>(null)
    val preview get() = staged?.content

    private fun run(label: String, failure: String, task: suspend () -> Unit) {
        if (operation != null || model.busy) return
        operation = label
        model.viewModelScope.launch {
            try {
                task()
            } catch (_: JournalChanged) {
                model.reloadAfterConflict()
            } catch (e: Exception) {
                model.error = when (e) {
                    is UnknownBackupVersion -> "Esta versión de la copia no es compatible. Revisá si hay una actualización de la app."
                    is InvalidBackupFile -> "Elegí una copia .rbb creada con Registro Bebé."
                    is BackupTooLarge -> "El diario supera el tamaño admitido para una copia. Conservá los datos de este celular."
                    is GeneralSecurityException, is EOFException, is IllegalArgumentException ->
                        if (page == BackupPage.UNLOCK) "La contraseña es incorrecta o la copia está dañada. El diario no cambió." else failure
                    is IOException, is SecurityException -> if (page == BackupPage.UNLOCK)
                        "No se pudo abrir la copia. Revisá el archivo, su ubicación y el espacio disponible." else failure
                    else -> failure
                }
            } finally {
                operation = null
            }
        }
    }

    fun show() { page = BackupPage.HOME }
    fun create() { page = BackupPage.CREATE }
    fun select(uri: Uri) {
        source = uri
        page = BackupPage.UNLOCK
    }

    fun back() {
        if (operation != null || model.busy) return
        val leave = page == BackupPage.HOME || model.sheet is Sheet.Welcome
        val pending = staged
        val file = saved
        if (pending != null || file != null) {
            run("Cerrando…", "No se pudo cerrar la copia.") {
                withContext(Dispatchers.IO) {
                    pending?.cancel()
                    file?.file?.delete()
                }
                staged = null
                saved = null
                page = if (leave) BackupPage.CLOSED else BackupPage.HOME
            }
        } else {
            source = null
            page = if (leave) BackupPage.CLOSED else BackupPage.HOME
        }
    }

    fun prepare(password: CharArray) {
        val data = checkNotNull(model.journal)
        run("Cifrando registros y adjuntos…", "No se pudo crear la copia. Revisá los adjuntos y el espacio disponible.") {
            try {
                saved = withContext(Dispatchers.IO) { files.prepare(data, password) }
                page = BackupPage.READY
            } finally {
                password.fill(0.toChar())
            }
        }
    }

    fun export(uri: Uri) {
        val backup = saved ?: return
        run("Guardando la copia…", "No se completó el guardado. Elegí otro destino o revisá el espacio disponible.") {
            withContext(Dispatchers.IO) {
                files.export(backup, uri)
                backup.file.delete()
            }
            saved = null
            runCatching { app.recordBackup(backup.createdAt, restored = false) }
            show()
            model.notice = "Copia de seguridad guardada"
            withContext(updateDispatcher) {
                runCatching { app.scheduleBackupReminder(checkNotNull(model.journal).profile.backupDays) }
            }.onFailure { model.error = "Se guardó la copia, pero no se pudo reprogramar el recordatorio." }
        }
    }

    fun unlock(password: CharArray) {
        val uri = checkNotNull(source)
        run("Verificando la copia y los adjuntos…", "No se pudo verificar la copia. Tu diario se conservó.") {
            try {
                staged = withContext(Dispatchers.IO) { files.open(uri, password) }
                source = null
                page = BackupPage.REVIEW
            } finally {
                password.fill(0.toChar())
            }
        }
    }

    fun restore() {
        val current = checkNotNull(model.journal)
        val pending = staged ?: return
        val welcome = model.sheet is Sheet.Welcome
        val content = pending.content
        run("Restaurando el diario…", "No se pudo restaurar. Se conservó el diario anterior.") {
            try {
                withContext(updateDispatcher) {
                    pending.commit { store.replace(current, it) }
                    // A failure cleaning up after COMMIT must never remove the new photos.
                    runCatching { model.photos.discardDetached(current, content.journal) }
                    runCatching { app.clearPreviousReminders() }
                }
                runCatching { app.recordBackup(content.createdAt, restored = true) }
                model.restored(content.journal)
            } finally {
                staged = null
                page = if (welcome) BackupPage.CLOSED else BackupPage.HOME
            }
        }
    }
}
