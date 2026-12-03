package com.kermond.ebook2tts.engine

import com.kermond.ebook2tts.core.TtsProviderKind
import org.json.JSONObject
import java.util.concurrent.ExecutorService

/**
 * OpenAI `/v1/audio/speech` 兼容在线 TTS 适配器。
 */
class OpenAiCompatTtsProvider(
    private val defaultReadTimeoutMs: Int,
    private val io: ExecutorService,
) : TtsProvider {

    override val kind: TtsProviderKind = TtsProviderKind.OPENAI_COMPAT

    override fun synthesize(
        request: OnlineRequest,
        text: String,
        speed: Float,
        onChunk: (TtsAudioChunk) -> Boolean,
        isCancelled: () -> Boolean,
    ): OnlineOutcome {
        val base = request.baseUrl.trim().trimEnd('/')
        if (!EndpointUrlPolicy.isAllowed(base)) {
            return OnlineOutcome.Failed(OnlineFailureKind.HTTP, "invalid_url", "接口地址必须以 https:// 开头")
        }
        val defaultSr = if (request.sampleRate > 0) request.sampleRate else kind.defaultSampleRate
        return OnlineCallRunner.streamAudioHttp(
            io = io,
            baseReadTimeoutMs = defaultReadTimeoutMs,
            request = request,
            specBuilder = { connectMs, readMs -> buildSpeechSpec(base, request, text, speed, connectMs, readMs) },
            defaultSampleRate = defaultSr,
            onChunk = onChunk,
            isCancelled = isCancelled,
        )
    }

    override fun validate(request: OnlineRequest): String? {
        val base = request.baseUrl.trim().trimEnd('/')
        if (!EndpointUrlPolicy.isAllowed(base)) return "接口地址必须以 https:// 开头"
        return OnlineCallRunner.executeValidation(io) {
            val modelsHeaders = if (request.apiKey.isNotBlank()) {
                listOf("Authorization" to "Bearer ${request.apiKey}")
            } else {
                emptyList()
            }
            val modelsSpec = HttpRequestSpec(
                url = "$base/models",
                method = "GET",
                headers = modelsHeaders,
                connectTimeoutMs = 5_000,
                readTimeoutMs = 15_000,
            )
            UrlConnectionHttpTransport.execute(modelsSpec).use { resp ->
                if (resp.isSuccessful) return@executeValidation null
                if (resp.code == 401 || resp.code == 403) {
                    return@executeValidation ErrorSanitizer.sanitize("HTTP ${resp.code}: ${resp.readTextAndClose()}")
                }
                if (resp.code != 404 && resp.code != 405 && resp.code != 501) {
                    return@executeValidation ErrorSanitizer.sanitize("HTTP ${resp.code}: ${resp.readTextAndClose()}")
                }
            }
            val speechSpec = buildSpeechSpec(base, request, "测试", 1.0f, 5_000, 15_000)
            UrlConnectionHttpTransport.execute(speechSpec).use { resp ->
                if (!resp.isSuccessful) {
                    return@executeValidation ErrorSanitizer.sanitize("HTTP ${resp.code}: ${resp.readTextAndClose()}")
                }
                val stream = resp.bodyStream ?: return@executeValidation "服务端返回空音频"
                val buf = ByteArray(1024)
                val firstRead = stream.read(buf)
                if (firstRead <= 0) "服务端返回空音频" else null
            }
        }
    }

    private fun buildSpeechSpec(
        base: String,
        request: OnlineRequest,
        text: String,
        speed: Float,
        connectMs: Int,
        readMs: Int,
    ): HttpRequestSpec {
        val fmt = request.responseFormat.trim().lowercase().ifEmpty { "pcm" }
        val payload = JSONObject()
            .put("model", request.model.ifBlank { kind.defaultModel })
            .put("input", text)
            .put("voice", request.voice.ifBlank { kind.defaultVoice })
            .put("speed", kotlin.math.round(speed.coerceIn(0.25f, 4.0f) * 100.0) / 100.0)
        if (fmt != "auto") {
            payload.put("response_format", fmt)
        }
        val headers = if (request.apiKey.isNotBlank()) {
            listOf("Authorization" to "Bearer ${request.apiKey}")
        } else {
            emptyList()
        }
        return HttpRequestSpec(
            url = "$base/audio/speech",
            method = "POST",
            headers = headers,
            body = payload.toString().toByteArray(Charsets.UTF_8),
            connectTimeoutMs = connectMs,
            readTimeoutMs = readMs,
        )
    }
}
