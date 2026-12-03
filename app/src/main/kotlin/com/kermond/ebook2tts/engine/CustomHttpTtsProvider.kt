package com.kermond.ebook2tts.engine

import com.kermond.ebook2tts.core.CustomHttpTemplate
import com.kermond.ebook2tts.core.TtsProviderKind
import java.util.concurrent.ExecutorService

/**
 * 自定义 HTTP 模板 TTS 适配器：支持任意 JSON POST 转接端点。
 */
class CustomHttpTtsProvider(
    private val defaultReadTimeoutMs: Int,
    private val io: ExecutorService,
) : TtsProvider {

    override val kind: TtsProviderKind = TtsProviderKind.CUSTOM_HTTP

    override fun synthesize(
        request: OnlineRequest,
        text: String,
        speed: Float,
        onChunk: (TtsAudioChunk) -> Boolean,
        isCancelled: () -> Boolean,
    ): OnlineOutcome {
        val url = request.baseUrl.trim()
        if (!EndpointUrlPolicy.isAllowed(url)) {
            return OnlineOutcome.Failed(OnlineFailureKind.HTTP, "invalid_url", "自定义接口地址必须以 https:// 开头")
        }
        val defaultSr = if (request.sampleRate > 0) request.sampleRate else kind.defaultSampleRate
        return OnlineCallRunner.streamAudioHttp(
            io = io,
            baseReadTimeoutMs = defaultReadTimeoutMs,
            request = request,
            specBuilder = { connectMs, readMs -> buildHttpSpec(url, request, text, speed, connectMs, readMs) },
            defaultSampleRate = defaultSr,
            onChunk = onChunk,
            isCancelled = isCancelled,
        )
    }

    override fun validate(request: OnlineRequest): String? {
        val url = request.baseUrl.trim()
        if (!EndpointUrlPolicy.isAllowed(url)) return "自定义接口地址必须以 https:// 开头"
        return OnlineCallRunner.executeValidation(io) {
            val spec = buildHttpSpec(url, request, "测试", 1.0f, 5_000, 15_000)
            UrlConnectionHttpTransport.execute(spec).use { resp ->
                if (!resp.isSuccessful) {
                    return@executeValidation ErrorSanitizer.sanitize("HTTP ${resp.code}: ${resp.readTextAndClose()}")
                }
                val stream = resp.bodyStream ?: return@executeValidation "响应无内容"
                val defaultSr = if (request.sampleRate > 0) request.sampleRate else kind.defaultSampleRate
                val res = stream.use { s ->
                    AudioStreamDecoder.decodeStream(
                        input = s,
                        formatHint = request.responseFormat,
                        contentType = resp.contentType,
                        defaultSampleRate = defaultSr,
                        onChunk = { false },
                        isCancelled = { false },
                    )
                }
                when {
                    res.bytes > 0 -> null
                    res.error != null -> ErrorSanitizer.sanitize(res.error)
                    else -> "未收到可解码的音频数据"
                }
            }
        }
    }

    private fun buildHttpSpec(
        url: String,
        request: OnlineRequest,
        text: String,
        speed: Float,
        connectMs: Int,
        readMs: Int,
    ): HttpRequestSpec {
        val bodyStr = CustomHttpTemplate.renderBody(
            template = request.customBodyTemplate,
            text = text,
            voice = request.voice,
            model = request.model,
            speed = speed,
            apiKey = request.apiKey,
        )
        val headers = CustomHttpTemplate.parseHeaders(request.customHeaders, request.apiKey).toMutableList()
        val hasAuth = headers.any { it.first.equals("Authorization", ignoreCase = true) }
        if (!hasAuth && request.apiKey.isNotBlank() && !request.customHeaders.contains("{{apiKey}}")) {
            headers += "Authorization" to "Bearer ${request.apiKey}"
        }
        return HttpRequestSpec(
            url = url,
            method = "POST",
            headers = headers,
            body = bodyStr.toByteArray(Charsets.UTF_8),
            connectTimeoutMs = connectMs,
            readTimeoutMs = readMs,
        )
    }
}
