package com.marting94.registrobebe

import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.security.MessageDigest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val RELEASE_API = "https://api.github.com/repos/MartinG94/app-registro-bebe/releases/latest"
private const val DOWNLOADS = "https://github.com/MartinG94/app-registro-bebe/releases/download"
internal const val OFFICIAL_PACKAGE = "com.marting94.registrobebe"
internal const val RELEASE_SIGNER = "16c9ce74a71c2c9f1f210f2b3a1252cbc7221bc174d9e0216dcdd5d0aebd387d"
private const val APK_NAME = "RegistroBebe.apk"
private const val MAX_APK = 100L * 1024 * 1024
private val tagPattern = Regex("v0[.]1[.]([1-9][0-9]*)")
private val shaPattern = Regex("sha256:[0-9a-fA-F]{64}")
private val releaseJson = Json { ignoreUnknownKeys = true }

internal class UpdateFailure(val explanation: String) : Exception(explanation)
internal fun invalidUpdate(): Nothing = throw UpdateFailure(
    "La actualización no pasó la verificación. Se descartó el archivo y se conservó la versión instalada."
)

@Serializable
private data class ReleaseResponse(
    @SerialName("tag_name") val tag: String,
    val draft: Boolean,
    val prerelease: Boolean,
    val assets: List<Asset>
)

@Serializable
private data class Asset(
    val name: String,
    val state: String,
    val size: Long,
    val digest: String? = null,
    @SerialName("browser_download_url") val downloadUrl: String
)

@Serializable
internal data class AppRelease(val code: Int, val size: Long, val sha256: String) {
    val version: String get() = "0.1.$code"
    val url: String get() = "$DOWNLOADS/v$version/$APK_NAME"
    fun newerThan(currentCode: Long) = code.toLong() > currentCode
}

// The release workflow uses v0.1.N and versionCode=N. Refuse any other mapping.
internal fun parseRelease(body: String): AppRelease {
    val info = try {
        releaseJson.decodeFromString<ReleaseResponse>(body)
    } catch (_: IllegalArgumentException) { null }
    val fail = { throw UpdateFailure("GitHub no devolvió una versión estable con una APK verificable. Probá de nuevo más tarde.") }
    if (info == null || info.draft || info.prerelease) fail()
    val code = tagPattern.matchEntire(info.tag)?.groupValues?.get(1)?.toIntOrNull() ?: fail()
    val apk = info.assets.singleOrNull { it.name == APK_NAME } ?: fail()
    val digest = apk.digest ?: fail()
    if (apk.state != "uploaded" || apk.size !in 1..MAX_APK || !shaPattern.matches(digest)) fail()
    val release = AppRelease(code, apk.size, digest.substringAfter(':').lowercase())
    if (apk.downloadUrl != release.url) fail()
    return release
}

private val assetHosts = setOf("github.com", "release-assets.githubusercontent.com",
    "objects.githubusercontent.com", "github-releases.githubusercontent.com")

internal fun allowedAssetUrl(uri: URI) = uri.scheme == "https" && uri.host in assetHosts &&
    uri.userInfo == null && uri.port in listOf(-1, 443) && uri.fragment == null

internal fun ByteArray.hexDigest() = joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }

// Stream to a private staging file or verify it again before handing it to Android.
internal fun AppRelease.checkBytes(input: InputStream, output: OutputStream? = null, progress: (Int) -> Unit = {}) {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(32 * 1024)
    var total = 0L
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        total += n
        if (total > size) invalidUpdate()
        digest.update(buffer, 0, n)
        output?.write(buffer, 0, n)
        progress((total * 100 / size).toInt())
    }
    if (total != size || digest.digest().hexDigest() != sha256) invalidUpdate()
}

internal data class AppIdentity(val id: String, val code: Long, val version: String, val signer: String) {
    fun requireOfficial() {
        if (id != OFFICIAL_PACKAGE || signer != RELEASE_SIGNER)
            throw UpdateFailure("Para actualizar desde GitHub necesitás la aplicación con la firma oficial de Registro Bebé.")
    }
}

internal fun AppRelease.verifyIdentity(installed: AppIdentity, apk: AppIdentity) {
    installed.requireOfficial()
    if (apk.id != installed.id || apk.signer != installed.signer ||
        apk.code != code.toLong() || apk.version != version || !newerThan(installed.code)) invalidUpdate()
}
