package com.kermond.ebook2tts.engine

import java.io.Closeable
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

data class HttpRequestSpec(
    val url: String,
    val method: String = "GET",
    val headers: List<Pair<String, String>> = emptyList(),
    val body: ByteArray? = null,
    val contentType: String = "application/json; charset=utf-8",
    val connectTimeoutMs: Int,
    val readTimeoutMs: Int,
)

data class HttpResponseHandle(
    val code: Int,
    val contentType: String?,
    val bodyStream: InputStream?,
    private val closeFn: () -> Unit,
) : Closeable {
    val isSuccessful: Boolean get() = code in 200..299

    fun readTextAndClose(maxBytes: Int = 16 * 1024): String = use {
        val stream = bodyStream ?: return ""
        val buf = ByteArray(maxBytes)
        var total = 0
        while (total < maxBytes) {
            val n = stream.read(buf, total, maxBytes - total)
            if (n < 0) break
            total += n
        }
        String(buf, 0, total, Charsets.UTF_8)
    }

    override fun close() {
        runCatching { bodyStream?.close() }
        runCatching { closeFn() }
    }
}

/**
 * 基于 Android / JDK 标准库 [HttpURLConnection] 的零第三方依赖 HTTP 传输实现。
 *
 * 将底层 `conn.disconnect()` 句柄提前注册到 [registerCancel]，确保弱网首包看门狗与用户停止能立即中断在途 socket。
 */
object UrlConnectionHttpTransport {

    fun execute(
        spec: HttpRequestSpec,
        registerCancel: (() -> Unit) -> Unit = {},
    ): HttpResponseHandle {
        val conn = (URL(spec.url).openConnection() as HttpURLConnection)
        registerCancel { runCatching { conn.disconnect() } }
        try {
            conn.requestMethod = spec.method
            conn.connectTimeout = spec.connectTimeoutMs.coerceAtLeast(300)
            conn.readTimeout = spec.readTimeoutMs.coerceAtLeast(300)
            conn.useCaches = false
            conn.instanceFollowRedirects = false
            for ((k, v) in spec.headers) {
                conn.setRequestProperty(k, v)
            }
            val payload = spec.body
            if (payload != null) {
                if (spec.headers.none { it.first.equals("Content-Type", ignoreCase = true) }) {
                    conn.setRequestProperty("Content-Type", spec.contentType)
                }
                conn.doOutput = true
                conn.setFixedLengthStreamingMode(payload.size)
                conn.outputStream.use { it.write(payload) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) {
                runCatching { conn.inputStream }.getOrNull()
            } else {
                conn.errorStream ?: runCatching { conn.inputStream }.getOrNull()
            }
            return HttpResponseHandle(
                code = code,
                contentType = conn.contentType,
                bodyStream = stream,
                closeFn = { conn.disconnect() },
            )
        } catch (t: Throwable) {
            runCatching { conn.disconnect() }
            throw t
        }
    }
}
