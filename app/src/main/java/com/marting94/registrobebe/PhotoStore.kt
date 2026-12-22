package com.marting94.registrobebe

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.InputStream
import java.util.UUID

class CaptureProvider : FileProvider()

internal fun ByteArray.isPdf() = size >= 5 && String(this, 0, 5, Charsets.US_ASCII) == "%PDF-"

internal fun sampleSize(width: Int, height: Int, maxEdge: Int): Int {
    require(width > 0 && height > 0 && maxEdge > 0)
    var sample = 1
    while (maxOf(width, height) / sample > maxEdge) sample *= 2
    return sample
}

/** Only temporary camera output is shared. The journal keeps opaque IDs, never external URIs. */
class PhotoStore(private val context: Context) {
    private val captures = File(context.cacheDir, "camera")
    private val photos = File(context.noBackupFilesDir, "photos")

    private fun image(dir: File, id: String) = File(dir, "${UUID.fromString(id)}.jpg")
    private fun pdf(id: String) = File(photos, "${UUID.fromString(id)}.pdf")

    fun cameraUri(id: String): Uri {
        captures.mkdirs()
        val output = image(captures, id)
        check(output.createNewFile())
        return FileProvider.getUriForFile(context, "${context.packageName}.captures", output)
    }

    fun discardCapture(id: String) { image(captures, id).delete() }
    fun discardPhoto(id: String) {
        image(photos, id).delete()
        pdf(id).delete()
    }

    // Other windows can own unfinished imports. Only remove files detached by this commit.
    internal fun discardDetached(before: Journal, after: Journal) {
        if (before.events === after.events && before.vaccineCard === after.vaccineCard &&
            before.appointments === after.appointments) return
        (before.attachmentIds() - after.attachmentIds()).forEach(::discardPhoto)
    }

    // A process can end between taking a photo and closing the form.
    fun recover(journal: Journal, draft: Sheet.Images?) {
        val keep = journal.attachmentIds()
        draft?.let { keep.addAll(it.attachments) }
        photos.listFiles()?.filter { it.nameWithoutExtension !in keep }?.forEach { it.delete() }
        captures.listFiles()?.filter { it.nameWithoutExtension != draft?.captureId }?.forEach { it.delete() }
    }

    fun read(id: String, maxEdge: Int): Bitmap = decode(maxEdge) { image(photos, id).inputStream() }

    internal fun backupBytes(id: String): ByteArray {
        val document = pdf(id)
        if (document.exists()) {
            if (document.length() > MAX_PHOTO_BYTES) throw BackupTooLarge()
            checkPdf(id)
            return document.readBytes()
        }
        val file = image(photos, id)
        if (file.length() > MAX_PHOTO_BYTES) throw BackupTooLarge()
        return file.readBytes().also(::checkPhoto)
    }

    private fun checkPhoto(bytes: ByteArray) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        // JPEG subsampling can round an odd edge up by one pixel.
        require(bounds.outMimeType == "image/jpeg" && bounds.outWidth in 1..2049 && bounds.outHeight in 1..2049)
        require(bytes[bytes.lastIndex - 1] == 0xff.toByte() && bytes.last() == 0xd9.toByte())
        decode(256) { bytes.inputStream() }.recycle()
    }

    // Never overwrite a photo referenced by the current database, even when importing its own copy.
    internal fun stageAttachment(bytes: ByteArray): String {
        val document = bytes.isPdf()
        if (!document) checkPhoto(bytes)
        photos.mkdirs()
        val id = UUID.randomUUID().toString()
        val target = if (document) pdf(id) else image(photos, id)
        check(target.createNewFile())
        try {
            target.outputStream().use { stream ->
                stream.write(bytes)
                stream.fd.sync()
            }
            if (document) checkPdf(id)
            return id
        } catch (e: Exception) {
            target.delete()
            throw e
        }
    }

    internal fun importPdf(uri: Uri): MedicalPdf {
        require(uri.scheme == "content")
        val resolver = context.contentResolver
        val name = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull().orEmpty().filterNot { it.isISOControl() }.trim().take(160).ifBlank { "Documento.pdf" }
        val bytes = requireNotNull(resolver.openInputStream(uri)).use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= MAX_PHOTO_BYTES)
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        require(bytes.isPdf())
        return MedicalPdf(stageAttachment(bytes), name)
    }

    private fun <T> withPdf(id: String, block: (PdfRenderer) -> T): T =
        ParcelFileDescriptor.open(pdf(id), ParcelFileDescriptor.MODE_READ_ONLY).use {
            PdfRenderer(it).use(block)
        }

    private fun checkPdf(id: String) = withPdf(id) { renderer ->
        require(renderer.pageCount > 0)
        renderer.openPage(0).use { require(it.width > 0 && it.height > 0) }
    }

    internal fun pdfPage(id: String, index: Int): Pair<Bitmap, Int> = withPdf(id) { renderer ->
        renderer.openPage(index).use { page ->
            val scale = 2048f / maxOf(page.width, page.height)
            val bitmap = createBitmap((page.width * scale).toInt().coerceAtLeast(1),
                (page.height * scale).toInt().coerceAtLeast(1))
            bitmap.eraseColor(android.graphics.Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap to renderer.pageCount
        }
    }

    fun importBatch(captureId: String?, selected: List<Uri>): List<String> {
        val imported = mutableListOf<String>()
        try {
            if (captureId != null) imported.add(importPhoto(captureId, null))
            else selected.distinct().forEach { imported.add(importPhoto(null, it)) }
            return imported
        } catch (e: Exception) {
            imported.forEach(::discardPhoto)
            throw e
        }
    }

    private fun importPhoto(captureId: String?, selected: Uri?): String {
        val input = {
            if (selected != null) {
                require(selected.scheme == "content")
                requireNotNull(context.contentResolver.openInputStream(selected))
            } else image(captures, requireNotNull(captureId)).inputStream()
        }
        val orientation = runCatching {
            input().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
        }.getOrDefault(1)
        val bitmap = decode(2048, input)
        val id = UUID.randomUUID().toString()
        photos.mkdirs()
        val target = image(photos, id)
        try {
            val upright = orient(bitmap, orientation)
            try {
                // Re-encoding drops camera metadata, including any location tags.
                target.outputStream().use { check(upright.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
            } finally {
                if (upright !== bitmap) upright.recycle()
            }
            return id
        } catch (e: Exception) {
            target.delete()
            throw e
        } finally {
            bitmap.recycle()
        }
    }

    private fun decode(maxEdge: Int, open: () -> InputStream): Bitmap {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, options) }
        options.inSampleSize = sampleSize(options.outWidth, options.outHeight, maxEdge)
        options.inJustDecodeBounds = false
        return requireNotNull(open().use { BitmapFactory.decodeStream(it, null, options) })
    }

    private fun orient(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(270f); matrix.postScale(-1f, 1f) }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
