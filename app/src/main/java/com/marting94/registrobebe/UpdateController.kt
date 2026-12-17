package com.marting94.registrobebe

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.*
import java.io.IOException
import kotlinx.coroutines.*

internal enum class UpdateStep { CLOSED, LOOKING, CURRENT, OFFER, DOWNLOADING, CHECKING, READY, ERROR }

internal class UpdateController(private val scope: CoroutineScope, context: Context) {
    private val files = UpdateFiles(context)
    val version get() = files.version
    var step by mutableStateOf(UpdateStep.CLOSED)
        private set
    var release by mutableStateOf<AppRelease?>(null)
        private set
    var percent by mutableIntStateOf(0)
        private set
    var message by mutableStateOf("")
        private set
    private var task: Job? = null

    fun clean() = files.clean()

    fun close() {
        task?.cancel()
        task = null
        step = UpdateStep.CLOSED
        release = null
        message = ""
    }

    private fun run(initial: UpdateStep, action: suspend () -> Unit) {
        task?.cancel()
        message = ""
        step = initial
        task = scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                message = when {
                    e is UpdateFailure -> e.explanation
                    initial == UpdateStep.LOOKING -> "No se pudo consultar GitHub. Revisá tu conexión y volvé a intentar."
                    initial == UpdateStep.DOWNLOADING && e is IOException ->
                        "No se pudo completar la descarga. Revisá la conexión y el espacio disponible."
                    else -> "No se pudo verificar la APK. Buscá la actualización otra vez."
                }
                step = UpdateStep.ERROR
            }
        }
    }

    // No startup, lifecycle or scheduled job calls this. Checking requires an explicit tap.
    fun search() = run(UpdateStep.LOOKING) {
        files.installed.requireOfficial()
        val next = withContext(Dispatchers.IO) { UpdateSource.latest() }
        release = next
        if (!next.newerThan(files.installed.code)) {
            step = UpdateStep.CURRENT
        } else if (withContext(Dispatchers.IO) { files.hasDownload(next) }) {
            step = UpdateStep.CHECKING
            withContext(Dispatchers.IO) { files.verifyCached(next) }
            step = UpdateStep.READY
        } else {
            step = UpdateStep.OFFER
        }
    }

    fun download() {
        val next = release ?: return
        if (step != UpdateStep.OFFER) return
        percent = 0
        run(UpdateStep.DOWNLOADING) {
            withContext(Dispatchers.IO) {
                val operation = currentCoroutineContext()
                var previous = 0
                files.download(next) { amount ->
                    operation.ensureActive()
                    if (amount != previous) {
                        previous = amount
                        scope.launch {
                            if (operation.isActive && step == UpdateStep.DOWNLOADING) percent = amount
                        }
                    }
                }
            }
            step = UpdateStep.READY
        }
    }

    suspend fun prepareInstall(): Intent? {
        val next = release ?: return null
        if (step != UpdateStep.READY) return null
        step = UpdateStep.CHECKING
        return try {
            withContext(Dispatchers.IO) {
                files.verifyCached(next)
                files.installer(next)
            }.takeIf { step == UpdateStep.CHECKING && release == next }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (step == UpdateStep.CHECKING && release == next) {
                message = (e as? UpdateFailure)?.explanation ?: "No se pudo leer la APK. Buscá la actualización otra vez."
                step = UpdateStep.ERROR
            }
            null
        } finally {
            if (step == UpdateStep.CHECKING && release == next) step = UpdateStep.READY
        }
    }
}
