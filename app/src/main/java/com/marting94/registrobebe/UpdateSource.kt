package com.marting94.registrobebe

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import javax.net.ssl.HttpsURLConnection

private const val MAX_RESPONSE = 512 * 1024

internal object UpdateSource {
    fun latest(): AppRelease = get(RELEASE_API, false) { stream ->
        val data = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val length = stream.read(buffer)
            if (length < 0) break
            if (data.size() + length > MAX_RESPONSE) throw UpdateFailure("La respuesta de GitHub no es válida.")
            data.write(buffer, 0, length)
        }
        parseRelease(data.toString("UTF-8"))
    }

    fun download(release: AppRelease, receive: (InputStream) -> Unit) = get(release.url, true, receive)

    private fun <T> get(address: String, asset: Boolean, receive: (InputStream) -> T): T {
        var uri = URI(address)
        repeat(5) {
            if (asset && !allowedAssetUrl(uri)) invalidUpdate()
            val connection = uri.toURL().openConnection() as HttpsURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 12_000
                connection.readTimeout = 20_000
                connection.useCaches = false
                connection.setRequestProperty("User-Agent", "RegistroBebe-Android")
                connection.setRequestProperty("Accept", if (asset) "application/octet-stream" else "application/vnd.github+json")
                if (asset) connection.setRequestProperty("Accept-Encoding", "identity")
                when (val status = connection.responseCode) {
                    200 -> return connection.inputStream.use(receive)
                    301, 302, 303, 307, 308 -> {
                        if (!asset) throw UpdateFailure("No se pudo verificar el origen de la publicación.")
                        val next = connection.getHeaderField("Location") ?: invalidUpdate()
                        uri = uri.resolve(next)
                    }
                    403, 429 -> throw UpdateFailure("GitHub limitó las solicitudes. Volvé a intentar más tarde.")
                    404 -> throw UpdateFailure("No se encontró la publicación. Revisá que el repositorio siga disponible.")
                    else -> throw IOException("GitHub HTTP $status")
                }
            } finally {
                connection.disconnect()
            }
        }
        invalidUpdate()
    }
}
