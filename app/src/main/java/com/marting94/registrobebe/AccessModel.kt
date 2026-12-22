package com.marting94.registrobebe

import android.app.Application
import android.os.SystemClock
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.util.writeBytes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal sealed interface Verification {
    data object Open : Verification
    data class Change(val delay: LockDelay?) : Verification
}

internal class AccessModel(application: Application) : AndroidViewModel(application) {
    private val file = AtomicFile(File(application.noBackupFilesDir, "bloqueo"))
    var session by mutableStateOf(AppAccess(readDelay()))
        private set
    var pending by mutableStateOf<Verification?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var secureDevice by mutableStateOf(false)
        private set
    var offerUnlock = !session.unlocked
        private set
    private var foreground = false

    private fun readDelay(): LockDelay? = try {
        LockDelay.stored(file.readFully().decodeToString())
    } catch (_: FileNotFoundException) {
        if (file.baseFile.exists()) LockDelay.IMMEDIATE else null
    } catch (_: Exception) {
        LockDelay.IMMEDIATE
    }

    fun start(secure: Boolean) {
        foreground = true
        secureDevice = secure
        val delay = readDelay()
        val current = session
        session = when {
            delay != current.delay -> AppAccess(delay)
            !secure -> current.lock()
            else -> current.returnAt(SystemClock.elapsedRealtime())
        }
        if (!session.unlocked && current.unlocked) offerUnlock = true
    }

    fun stop() {
        foreground = false
        session = session.leave(SystemClock.elapsedRealtime())
        if (!session.unlocked && pending == null) offerUnlock = true
    }

    fun lock() {
        session = session.lock()
        pending = null
        message = null
        offerUnlock = session.protected
    }

    fun begin(request: Verification): Boolean {
        if (saving || pending != null || !foreground || !secureDevice) return false
        if (request is Verification.Change && !session.unlocked) return false
        pending = request
        offerUnlock = false
        message = null
        return true
    }

    fun failed(error: String?) {
        if (pending == null) return
        pending = null
        offerUnlock = false
        message = error
    }

    fun verified() {
        val request = pending ?: return
        pending = null
        offerUnlock = false
        session = session.verified()
        if (request !is Verification.Change) return
        saving = true
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) {
                runCatching {
                    file.writeBytes((request.delay?.minutes?.toString() ?: "off").encodeToByteArray())
                    check(readDelay() == request.delay)
                }.isSuccess
            }
            saving = false
            if (stored) {
                val unlocked = foreground && session.unlocked
                session = AppAccess(request.delay, unlocked || request.delay == null)
                offerUnlock = !session.unlocked
                message = if (request.delay == null) "Bloqueo desactivado." else "Bloqueo guardado."
            } else {
                session = AppAccess(readDelay())
                message = "No se pudo guardar el cambio. Revisá la configuración."
            }
        }
    }

    fun clearMessage() { message = null }
}
