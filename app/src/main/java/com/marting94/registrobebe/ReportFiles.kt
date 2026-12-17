package com.marting94.registrobebe

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import java.io.File
import java.util.UUID

class ReportProvider : FileProvider()

class ReportFiles(private val app: Context) {
    private val directory = File(app.cacheDir, "reports")

    private fun file(id: String) = File(directory, "${UUID.fromString(id)}.pdf")

    fun removeExpired() {
        val cutoff = System.currentTimeMillis() - 24 * 60 * MINUTE
        directory.listFiles()?.filter { it.extension == "pdf" && it.lastModified() < cutoff }
            ?.forEach { it.delete() }
    }

    fun generate(report: ConsultationReport, photos: PhotoStore): Pair<String, Int> {
        directory.mkdirs()
        removeExpired()
        val id = UUID.randomUUID().toString()
        val target = file(id)
        var complete = false
        try {
            val pages = target.outputStream().buffered().use { report.writePdf(it, photos) }
            complete = true
            return id to pages
        } finally {
            if (!complete) target.delete()
        }
    }

    fun discard(id: String) { file(id).delete() }

    fun page(id: String, index: Int): Bitmap {
        val descriptor = ParcelFileDescriptor.open(file(id), ParcelFileDescriptor.MODE_READ_ONLY)
        descriptor.use {
            PdfRenderer(it).use { renderer ->
                renderer.openPage(index).use { page ->
                    val bitmap = createBitmap(page.width * 2, page.height * 2)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return bitmap
                }
            }
        }
    }

    fun save(id: String, destination: Uri) {
        require(destination.scheme == "content" && destination.authority != "${app.packageName}.reports")
        file(id).inputStream().use { input ->
            requireNotNull(app.contentResolver.openOutputStream(destination, "w")).use { output ->
                input.copyTo(output)
            }
        }
    }

    fun shareIntent(id: String, filename: String): Intent {
        val pdf = file(id)
        check(pdf.isFile)
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.reports", pdf, filename)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(app.contentResolver, filename, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, "Compartir informe PDF")
    }
}
