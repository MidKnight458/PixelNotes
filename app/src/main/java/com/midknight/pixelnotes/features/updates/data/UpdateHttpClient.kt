package com.midknight.pixelnotes.features.updates.data

import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.atomic.AtomicReference

interface UpdateHttpResponse : Closeable {
    val statusCode: Int
    val contentLength: Long
    val headers: Map<String, List<String>>
    val bodyStream: InputStream

    fun header(name: String): String? {
        return headers.entries.firstOrNull { (key, _) ->
            key.equals(name, ignoreCase = true)
        }?.value?.firstOrNull()
    }
}

interface UpdateHttpClient : Closeable {
    fun get(
        url: URI,
        headers: Map<String, String>,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): UpdateHttpResponse

    fun forceClose()
}

class JavaNetUpdateHttpClient : UpdateHttpClient {
    private val activeConnection = AtomicReference<HttpURLConnection?>(null)

    override fun get(
        url: URI,
        headers: Map<String, String>,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): UpdateHttpResponse {
        val connection = (url.toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            useCaches = false
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            headers.forEach { (key, value) -> setRequestProperty(key, value) }
        }
        activeConnection.set(connection)
        connection.connect()
        val code = connection.responseCode
        val rawStream = if (code in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream ?: ByteArrayInputStream(ByteArray(0))
        }
        val normalizedHeaders = connection.headerFields
            .filterKeys { it != null }
            .mapKeys { it.key!! }
        val declaredLength = connection.contentLengthLong
        return object : UpdateHttpResponse {
            override val statusCode: Int = code
            override val contentLength: Long = declaredLength
            override val headers: Map<String, List<String>> = normalizedHeaders
            override val bodyStream: InputStream = rawStream

            override fun close() {
                try {
                    rawStream.close()
                } catch (_: Exception) {
                }
                if (activeConnection.compareAndSet(connection, null)) {
                    connection.disconnect()
                }
            }
        }
    }

    override fun forceClose() {
        val connection = activeConnection.getAndSet(null)
        try {
            connection?.disconnect()
        } catch (_: Exception) {
        }
    }

    override fun close() {
        forceClose()
    }
}
