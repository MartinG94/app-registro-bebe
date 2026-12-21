package com.marting94.registrobebe

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.time.format.DateTimeFormatter

internal data class SavedBackup(val file: File, val createdAt: Long) {
    val name get() = "RegistroBebe-${createdAt.local().format(DateTimeFormatter.ofPattern("uuuu-MM-dd-HHmmss"))}.rbb"
}

// No staged file is part of the live diary until the transaction completes. Startup recovery
// cleans any orphaned files left by process death on either side of that transaction.
internal class StagedBackup private constructor(
    val content: BackupContent,
    private val temporary: MutableList<String>,
    private val discard: (String) -> Unit
) {
    private var finished = false

    fun cancel() {
        finished = true
        temporary.forEach(discard)
        temporary.clear()
    }

    fun commit(replace: (Journal) -> Unit) {
        check(!finished)
        try {
            replace(content.journal)
            temporary.clear()
        } finally {
            cancel()
        }
    }

    companion object {
        fun read(input: InputStream, password: CharArray, stage: (ByteArray) -> String,
                 discard: (String) -> Unit): StagedBackup {
            val ids = mutableListOf<String>()
            var complete = false
            try {
                val content = input.buffered().use { stream ->
                    readBackup(stream, password) { _, bytes -> stage(bytes).also(ids::add) }
                }
                complete = true
                return StagedBackup(content, ids, discard)
            } finally {
                if (!complete) ids.forEach(discard)
            }
        }
    }
}

internal class BackupFiles(private val context: Context, private val photos: PhotoStore) {
    private val directory = File(context.cacheDir, "backups")

    fun clean() {
        directory.listFiles()?.forEach { it.delete() }
    }

    fun prepare(data: Journal, password: CharArray): SavedBackup {
        directory.mkdirs()
        val backup = SavedBackup(File.createTempFile("copy-", ".rbb", directory), System.currentTimeMillis())
        var complete = false
        try {
            backup.file.outputStream().buffered().use {
                data.writeBackup(it, password, backup.createdAt, photos::backupBytes)
            }
            complete = true
            return backup
        } finally {
            if (!complete) backup.file.delete()
        }
    }

    private fun checkDocument(uri: Uri) {
        require(uri.scheme == "content" && !uri.authority.isNullOrBlank())
        require(uri.authority != "${context.packageName}.reports" && uri.authority != "${context.packageName}.captures")
    }

    fun export(backup: SavedBackup, uri: Uri) {
        checkDocument(uri)
        backup.file.inputStream().use { input ->
            requireNotNull(context.contentResolver.openOutputStream(uri, "w")).use { out ->
                check(input.copyTo(out) == backup.file.length())
            }
        }
    }

    fun open(uri: Uri, password: CharArray): StagedBackup {
        checkDocument(uri)
        val input = requireNotNull(context.contentResolver.openInputStream(uri))
        return StagedBackup.read(input, password, photos::stageAttachment, photos::discardPhoto)
    }
}
