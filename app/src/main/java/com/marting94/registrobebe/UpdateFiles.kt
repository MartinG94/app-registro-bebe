package com.marting94.registrobebe

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.storage.StorageManager
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.security.MessageDigest

class UpdateProvider : FileProvider()

@Suppress("DEPRECATION")
private val signingFlags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
    else PackageManager.GET_SIGNATURES

@Suppress("DEPRECATION")
private fun PackageInfo.identity(): AppIdentity {
    val certificates = if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures
    val certificate = certificates?.singleOrNull() ?: invalidUpdate()
    val signer = MessageDigest.getInstance("SHA-256").digest(certificate.toByteArray()).hexDigest()
    return AppIdentity(packageName, PackageInfoCompat.getLongVersionCode(this), versionName ?: invalidUpdate(), signer)
}

internal class UpdateFiles(private val app: Context) {
    private val directory = File(app.cacheDir, "updates")
    private val verified = File(directory, "verified")
    private fun archive(release: AppRelease) = File(verified, "RegistroBebe-${release.code}-${release.sha256}.apk")

    @Suppress("DEPRECATION")
    private val current by lazy {
        runCatching { app.packageManager.getPackageInfo(app.packageName, signingFlags).identity() }.getOrNull()
    }
    val version get() = current?.version ?: "No disponible"
    val installed get() = current ?: throw UpdateFailure("Android no pudo identificar la versión instalada.")

    // Only APKs that passed all checks are reachable through the read-only provider.
    fun clean() {
        directory.listFiles()?.filter { it.isFile && it.name.startsWith("pending-") }?.forEach { it.delete() }
        val cutoff = System.currentTimeMillis() - 24 * 60 * MINUTE
        verified.listFiles()?.forEach { file ->
            val code = file.name.split('-').getOrNull(1)?.toLongOrNull()
            if (code == null || code <= installed.code || file.lastModified() < cutoff) file.delete()
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyPackage(release: AppRelease, file: File) {
        val apk = app.packageManager.getPackageArchiveInfo(file.absolutePath, signingFlags) ?: invalidUpdate()
        release.verifyIdentity(installed, apk.identity())
        if ((apk.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE) > Build.VERSION.SDK_INT)
            throw UpdateFailure("Esta versión necesita una versión más reciente de Android.")
    }

    fun hasDownload(release: AppRelease) = archive(release).isFile

    fun download(release: AppRelease, progress: (Int) -> Unit) {
        installed.requireOfficial()
        if (!release.newerThan(installed.code)) invalidUpdate()
        verified.mkdirs()
        val storage = app.getSystemService(StorageManager::class.java)
        val space = runCatching { storage.getAllocatableBytes(storage.getUuidForPath(directory)) }.getOrNull()
        if (space != null && space < release.size)
            throw UpdateFailure("No hay espacio para la descarga. Liberá espacio y volvé a intentar.")
        val temp = File.createTempFile("pending-", ".apk", directory)
        try {
            UpdateSource.download(release) { source ->
                temp.outputStream().buffered().use { dest -> release.checkBytes(source, dest, progress) }
            }
            verifyPackage(release, temp)
            progress(100)
            val target = archive(release)
            if (!temp.renameTo(target)) throw UpdateFailure("No se pudo guardar la actualización. Revisá el espacio disponible.")
            verified.listFiles()?.filter { it != target }?.forEach { it.delete() }
        } finally {
            temp.delete()
        }
    }

    fun verifyCached(release: AppRelease) {
        val file = archive(release)
        if (!file.isFile) throw UpdateFailure("Android liberó el espacio de la descarga. Buscá la actualización otra vez.")
        try {
            file.inputStream().use { release.checkBytes(it) }
            verifyPackage(release, file)
        } catch (failure: Exception) {
            file.delete()
            throw failure
        }
    }

    fun installer(release: AppRelease): Intent {
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.updates", archive(release))
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri("Registro Bebé", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
