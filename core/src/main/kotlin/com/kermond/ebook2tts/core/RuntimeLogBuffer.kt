package com.kermond.ebook2tts.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 线程安全的有界运行日志缓冲区（纯 Kotlin，零 Android 依赖）。
 *
 * 设计约束：
 * - 自动脱敏所有 Bearer Token 与 `sk-` / `tp-` 密钥，确保密钥绝不落盘或展示；
 * - 控制最大条数 [maxLines]，超过时丢弃最旧条目，防止长期运行内存或日志文件膨胀。
 */
class RuntimeLogBuffer(
    private val maxLines: Int = 300,
) {
    private val ring = ArrayDeque<String>(maxLines.coerceAtLeast(16))

    @Synchronized
    fun append(
        level: String,
        tag: String,
        message: String,
        timestampMs: Long = System.currentTimeMillis(),
    ): String {
        val cleanLevel = level.trim().uppercase(Locale.ROOT).ifEmpty { "I" }
        val cleanTag = tag.trim().ifEmpty { "App" }
        val sanitized = sanitizeMessage(message)
        val ts = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.ROOT).format(Date(timestampMs))
        val line = "$ts [$cleanLevel/$cleanTag] $sanitized"
        addLineLocked(line)
        return line
    }

    @Synchronized
    fun loadPersistedLines(lines: Iterable<String>) {
        ring.clear()
        for (raw in lines) {
            val t = raw.trim()
            if (t.isNotEmpty()) {
                addLineLocked(sanitizeSecrets(t))
            }
        }
    }

    @Synchronized
    fun snapshot(): List<String> = ring.toList()

    @Synchronized
    fun clear() {
        ring.clear()
    }

    private fun addLineLocked(line: String) {
        ring.addLast(line)
        val cap = maxLines.coerceAtLeast(1)
        while (ring.size > cap) {
            ring.removeFirst()
        }
    }

    companion object {
        private val SENSITIVE_BEARER = Regex("""(?i)Bearer\s+[A-Za-z0-9._-]+""")
        private val SENSITIVE_KEY = Regex("""\b(?:sk|tp)-[A-Za-z0-9_-]{4,}""")

        fun sanitizeSecrets(raw: String): String = raw
            .replace(SENSITIVE_BEARER, "Bearer ***")
            .replace(SENSITIVE_KEY, "***")

        fun sanitizeMessage(raw: String, maxLen: Int = 400): String {
            val singleLine = raw
                .replace('\r', ' ')
                .replace('\n', ' ')
                .trim()
            return sanitizeSecrets(singleLine).take(maxLen)
        }
    }
}
