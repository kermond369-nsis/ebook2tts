package com.kermond.ebook2tts.engine

import com.kermond.ebook2tts.core.OnlineSettings
import com.kermond.ebook2tts.core.TtsProviderKind
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** 在线合成结果（可读摘要一律截断 200 字） */
sealed class OnlineOutcome {
    data class Ok(val bytes: Int, val chunks: Int, val ttfbMs: Long) : OnlineOutcome()
    data class Failed(val kind: OnlineFailureKind, val reason: String, val summary: String) : OnlineOutcome()
    object Cancelled : OnlineOutcome()
}

/**
 * MiMo 与多引擎统一在线合成后端：
 * - 小米 MiMo SSE 流式 PCM16（24kHz 单声道）；
 * - OpenAI `/v1/audio/speech` 兼容接口；
 * - 自定义 HTTP JSON 模板；
 * - 内置弱网首包硬超时看门狗，超时立即断开底层 socket 以便上层毫秒级回退系统 TTS。
 */
class OnlineBackend(
    private val defaultReadTimeoutMs: Int = 60_000,
    io: ExecutorService? = null,
) {
    private val io: ExecutorService = io ?: Executors.newCachedThreadPool { r ->
        Thread(r, "tts-online").apply { isDaemon = true }
    }

    private val openAiProvider = OpenAiCompatTtsProvider(defaultReadTimeoutMs, this.io)
    private val customHttpProvider = CustomHttpTtsProvider(defaultReadTimeoutMs, this.io)

    fun synthesizeChunks(
        request: OnlineRequest,
        text: String,
        speed: Float = 1.0f,
        onChunk: (TtsAudioChunk) -> Boolean,
        isCancelled: () -> Boolean,
    ): OnlineOutcome = when (request.providerKind) {
        TtsProviderKind.MIMO -> {
            val sr = if (request.sampleRate > 0) request.sampleRate else OnlineSettings.SAMPLE_RATE
            synthesize(
                request = request,
                text = text,
                onPcm = { pcm -> onChunk(TtsAudioChunk(pcm, sr)) },
                isCancelled = isCancelled,
            )
        }
        TtsProviderKind.OPENAI_COMPAT ->
            openAiProvider.synthesize(request, text, speed, onChunk, isCancelled)
        TtsProviderKind.CUSTOM_HTTP ->
            customHttpProvider.synthesize(request, text, speed, onChunk, isCancelled)
    }

    fun validate(request: OnlineRequest): String? {
        RuntimeLog.i(TAG, "validate provider=${request.providerKind.id}")
        val err = when (request.providerKind) {
            TtsProviderKind.MIMO -> validateKey(request)
            TtsProviderKind.OPENAI_COMPAT -> openAiProvider.validate(request)
            TtsProviderKind.CUSTOM_HTTP -> customHttpProvider.validate(request)
        }
        if (err == null) {
            RuntimeLog.i(TAG, "validate ok provider=${request.providerKind.id}")
        } else {
            RuntimeLog.w(TAG, "validate failed provider=${request.providerKind.id}: $err")
        }
        return err
    }

    fun synthesize(
        request: OnlineRequest,
        text: String,
        onPcm: (ByteArray) -> Boolean,
        isCancelled: () -> Boolean,
    ): OnlineOutcome {
        val firstByteSeen = AtomicBoolean(false)
        return OnlineCallRunner.executeStream(
            io = io,
            timeoutMs = request.timeoutMs,
            firstByteSeen = firstByteSeen,
            isCancelled = isCancelled,
        ) { registerCancel, cancelledByCaller ->
            runMimoStream(request, text, onPcm, firstByteSeen, isCancelled, registerCancel, cancelledByCaller)
        }
    }

    fun validateKey(request: OnlineRequest): String? = OnlineCallRunner.executeValidation(io) {
        val url = request.baseUrl.trimEnd('/') + "/models"
        val spec = HttpRequestSpec(
            url = url,
            method = "GET",
            headers = listOf("Authorization" to "Bearer ${request.apiKey}"),
            connectTimeoutMs = 5_000,
            readTimeoutMs = 15_000,
        )
        UrlConnectionHttpTransport.execute(spec).use { resp ->
            if (resp.isSuccessful) null else {
                val body = resp.readTextAndClose()
                ErrorSanitizer.sanitize("HTTP ${resp.code}: $body")
            }
        }
    }

    private fun runMimoStream(
        request: OnlineRequest,
        text: String,
        onPcm: (ByteArray) -> Boolean,
        firstByteSeen: AtomicBoolean,
        isCancelled: () -> Boolean,
        registerCancel: (() -> Unit) -> Unit,
        cancelledByCaller: () -> Boolean,
    ): OnlineOutcome {
        val t0 = System.currentTimeMillis()
        val (connectMs, readMs) = OnlineCallRunner.timeoutsFor(defaultReadTimeoutMs, request.timeoutMs)
        return try {
            if (isCancelled()) return OnlineOutcome.Cancelled
            val url = request.baseUrl.trimEnd('/') + "/chat/completions"
            val spec = HttpRequestSpec(
                url = url,
                method = "POST",
                headers = listOf(
                    "Authorization" to "Bearer ${request.apiKey}",
                    "Accept" to "text/event-stream",
                ),
                body = buildTtsPayload(text, request).toByteArray(Charsets.UTF_8),
                connectTimeoutMs = connectMs,
                readTimeoutMs = readMs,
            )
            UrlConnectionHttpTransport.execute(spec, registerCancel).use { resp ->
                if (!resp.isSuccessful) {
                    val raw = resp.readTextAndClose()
                    return OnlineCallRunner.httpFailure(resp.code, raw)
                }
                val stream = resp.bodyStream
                    ?: return OnlineOutcome.Failed(OnlineFailureKind.NETWORK, "empty_body", "响应无内容")
                val reader = stream.bufferedReader(Charsets.UTF_8)
                var firstAtMs = 0L
                var bytes = 0
                var chunks = 0
                var carry: Byte? = null
                while (true) {
                    if (isCancelled()) return OnlineOutcome.Cancelled
                    val line = reader.readLine() ?: break
                    if (line.isEmpty() || !line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    var pcm = decodeChunk(data) ?: continue
                    if (pcm.isEmpty()) continue
                    val prev = carry
                    if (prev != null) {
                        pcm = byteArrayOf(prev, *pcm)
                        carry = null
                    }
                    if (pcm.size % 2 != 0) {
                        carry = pcm[pcm.size - 1]
                        pcm = pcm.copyOfRange(0, pcm.size - 1)
                    }
                    if (pcm.isEmpty()) continue
                    firstByteSeen.set(true)
                    if (firstAtMs == 0L) firstAtMs = System.currentTimeMillis()
                    bytes += pcm.size
                    chunks++
                    if (!onPcm(pcm)) return OnlineOutcome.Cancelled
                }
                if (bytes > 0) {
                    OnlineOutcome.Ok(bytes, chunks, if (firstAtMs > 0L) firstAtMs - t0 else -1L)
                } else {
                    OnlineOutcome.Failed(OnlineFailureKind.EMPTY, "empty", "流结束但未收到音频数据")
                }
            }
        } catch (t: Throwable) {
            OnlineCallRunner.throwableFailure(t, isCancelled, cancelledByCaller())
        }
    }

    private fun decodeChunk(data: String): ByteArray? = try {
        val b64 = JSONObject(data)
            .optJSONArray("choices")?.optJSONObject(0)
            ?.optJSONObject("delta")?.optJSONObject("audio")
            ?.optString("data")
        if (b64.isNullOrBlank()) null else Base64.getDecoder().decode(b64)
    } catch (_: Exception) {
        null
    }

    private fun buildTtsPayload(text: String, request: OnlineRequest): String {
        val messages = JSONArray()
        if (request.style.isNotBlank()) {
            messages.put(JSONObject().put("role", "user").put("content", request.style))
        }
        messages.put(JSONObject().put("role", "assistant").put("content", text))
        val audio = JSONObject().put("format", "pcm16")
        if (request.voice.isNotBlank()) {
            audio.put("voice", request.voice)
        }
        return JSONObject()
            .put("model", request.model)
            .put("messages", messages)
            .put("audio", audio)
            .put("stream", true)
            .toString()
    }

    companion object {
        private const val TAG = "OnlineBackend"
    }
}

object OnlineBackendHolder {
    @Volatile
    private var instance: OnlineBackend? = null

    fun get(): OnlineBackend {
        instance?.let { return it }
        synchronized(this) {
            instance?.let { return it }
            val created = OnlineBackend()
            instance = created
            return created
        }
    }
}
