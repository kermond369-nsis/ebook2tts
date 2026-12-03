package com.kermond.ebook2tts.engine

import android.content.Context
import android.content.SharedPreferences
import com.kermond.ebook2tts.core.OnlineSettings
import com.kermond.ebook2tts.core.SystemTtsSelector
import com.kermond.ebook2tts.core.TtsProviderKind
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

enum class OnlineUiState { READY, NO_KEY, ERROR, OFF }

/**
 * 单进程配置与状态持久化存储（基于 Android 标准 SharedPreferences，零 MMKV / 零 .so 依赖）。
 */
object ConfigStore {
    private const val PREF_NAME = "ebook2tts_prefs"
    private const val TAG = "ConfigStore"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val memoryFallback = ConcurrentHashMap<String, Any>()
    private val listeners = CopyOnWriteArraySet<(String) -> Unit>()

    fun init(context: Context) {
        if (prefs == null) {
            synchronized(this) {
                if (prefs == null) {
                    prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                }
            }
        }
    }

    fun addListener(listener: (String) -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: (String) -> Unit) {
        listeners.remove(listener)
    }

    fun notifyChanged(reason: String = "config") {
        RuntimeLog.i(TAG, "config_changed reason=$reason")
        for (l in listeners) {
            runCatching { l(reason) }
        }
    }

    fun notifyUiOnly(reason: String) {
        for (l in listeners) {
            runCatching { l(reason) }
        }
    }

    private fun getBool(key: String, def: Boolean): Boolean =
        prefs?.getBoolean(key, def) ?: (memoryFallback[key] as? Boolean ?: def)

    private fun putBool(key: String, v: Boolean) {
        val p = prefs
        if (p != null) p.edit().putBoolean(key, v).apply() else memoryFallback[key] = v
    }

    private fun getInt(key: String, def: Int): Int =
        prefs?.getInt(key, def) ?: (memoryFallback[key] as? Int ?: def)

    private fun putInt(key: String, v: Int) {
        val p = prefs
        if (p != null) p.edit().putInt(key, v).apply() else memoryFallback[key] = v
    }

    private fun getLong(key: String, def: Long): Long =
        prefs?.getLong(key, def) ?: (memoryFallback[key] as? Long ?: def)

    private fun putLong(key: String, v: Long) {
        val p = prefs
        if (p != null) p.edit().putLong(key, v).apply() else memoryFallback[key] = v
    }

    private fun getFloat(key: String, def: Float): Float =
        prefs?.getFloat(key, def) ?: (memoryFallback[key] as? Float ?: def)

    private fun putFloat(key: String, v: Float) {
        val p = prefs
        if (p != null) p.edit().putFloat(key, v).apply() else memoryFallback[key] = v
    }

    private fun getString(key: String, def: String): String =
        prefs?.getString(key, def) ?: (memoryFallback[key] as? String ?: def)

    private fun putString(key: String, v: String) {
        val p = prefs
        if (p != null) p.edit().putString(key, v).apply() else memoryFallback[key] = v
    }

    // ---- 语速与网络 ----

    fun speedMode(): String = getString("speed.mode", "readerFirst")
    fun setSpeedMode(mode: String) = putString("speed.mode", mode)

    /** 语速倍数（0.5–2.0） */
    fun speedValue(): Float = getFloat("speed.value", 1.0f)
    fun setSpeedValue(v: Float) = putFloat("speed.value", v.coerceIn(0.5f, 2.0f))

    /** 允许使用数据流量（默认关：蜂窝下直接回退系统 TTS） */
    fun netAllowMobileData(): Boolean = getBool("net.allowMobileData", false)
    fun setNetAllowMobileData(v: Boolean) = putBool("net.allowMobileData", v)

    // ---- 在线朗读配置 ----

    /** 在线朗读总开关（默认关；关闭时走系统自带 TTS，零网络请求） */
    fun onlineEnabled(): Boolean = getBool("online.enabled", false)
    fun setOnlineEnabled(v: Boolean) = putBool("online.enabled", v)

    /** 密钥类型：billing=按量计费（sk-）/ plan=Token Plan（tp-） */
    fun onlineKeyKind(): String = getString("online.keyKind", OnlineSettings.KIND_BILLING)
    fun setOnlineKeyKind(kind: String) = putString("online.keyKind", OnlineSettings.normalizeKind(kind))

    fun onlineApiKey(): String = getString("online.apiKey", "")
    fun setOnlineApiKey(key: String) = putString("online.apiKey", key.trim())

    fun apiKeyMasked(): String {
        val key = onlineApiKey()
        if (key.isBlank()) return ""
        return if (key.length <= 8) "••••••••" else "${key.take(5)}••••••••${key.takeLast(4)}"
    }

    /** 自定义 Base URL（空 = 按密钥类型自动解析默认域名） */
    fun onlineBaseUrl(): String = getString("online.baseUrl", "")
    fun setOnlineBaseUrl(url: String) = putString("online.baseUrl", url.trim())

    fun resolvedBaseUrlForUi(): String {
        val kind = onlineProviderKind()
        val raw = onlineBaseUrl()
        return if (kind == TtsProviderKind.MIMO) {
            OnlineSettings.resolveBaseUrl(onlineKeyKind(), raw)
        } else {
            raw
        }
    }

    /** 在线最近错误摘要 */
    fun onlineLastError(): String = getString("online.lastError", "")
    fun setOnlineLastError(msg: String) = putString("online.lastError", msg.trim())

    fun onlineVoice(): String = getString("online.voice", OnlineSettings.DEFAULT_VOICE)
    fun setOnlineVoice(voice: String) = putString("online.voice", voice.trim())

    fun onlineModel(): String = getString("online.model", OnlineSettings.DEFAULT_MODEL)
    fun setOnlineModel(model: String) = putString("online.model", model.trim())

    /** Token Plan 风险确认已通过 */
    fun onlineTokenPlanAccepted(): Boolean = getBool("online.tokenPlanAccepted", false)
    fun setOnlineTokenPlanAccepted(v: Boolean) = putBool("online.tokenPlanAccepted", v)

    /** 通用在线引擎类型（mimo / openai / custom_http） */
    fun onlineProviderKind(): TtsProviderKind =
        TtsProviderKind.parse(getString("online.providerKind", TtsProviderKind.DEFAULT.id))

    fun setOnlineProviderKind(kind: TtsProviderKind) = putString("online.providerKind", kind.id)

    /** 期待响应音频格式（pcm / wav / mp3 / auto） */
    fun onlineResponseFormat(): String = getString("online.responseFormat", "pcm")
    fun setOnlineResponseFormat(fmt: String) =
        putString("online.responseFormat", fmt.trim().lowercase().ifEmpty { "pcm" })

    /** PCM 无头流采样率（默认 24000Hz） */
    fun onlineSampleRate(): Int = getInt("online.sampleRate", OnlineSettings.SAMPLE_RATE)
    fun setOnlineSampleRate(sr: Int) =
        putInt("online.sampleRate", if (sr > 0) sr else OnlineSettings.SAMPLE_RATE)

    /** 自定义 HTTP 请求头（每行 Key: Value） */
    fun onlineCustomHeaders(): String = getString("online.customHeaders", "")
    fun setOnlineCustomHeaders(h: String) = putString("online.customHeaders", h.trim())

    /** 自定义 HTTP JSON 请求体模板 */
    fun onlineCustomBodyTemplate(): String = getString("online.customBodyTemplate", "")
    fun setOnlineCustomBodyTemplate(tpl: String) = putString("online.customBodyTemplate", tpl.trim())

    /** 弱网首包超时阈值（毫秒，默认 6000ms） */
    fun onlineTimeoutMs(): Int =
        OnlineSettings.clampTimeoutMs(getInt("online.timeoutMs", OnlineSettings.DEFAULT_ONLINE_TIMEOUT_MS))

    fun setOnlineTimeoutMs(ms: Int) = putInt("online.timeoutMs", OnlineSettings.clampTimeoutMs(ms))

    fun resolvedOnlineUiState(): OnlineUiState {
        if (!onlineEnabled()) return OnlineUiState.OFF
        val kind = onlineProviderKind()
        val ok = OnlineSelector.isOnlineConfigured(
            onlineEnabled = true,
            apiKey = onlineApiKey(),
            keyKind = onlineKeyKind(),
            tokenPlanAccepted = onlineTokenPlanAccepted(),
            providerKind = kind,
            baseUrl = onlineBaseUrl(),
        )
        return when {
            !ok && kind == TtsProviderKind.MIMO && onlineApiKey().isBlank() -> OnlineUiState.NO_KEY
            !ok -> OnlineUiState.ERROR
            onlineLastError().isNotBlank() -> OnlineUiState.ERROR
            else -> OnlineUiState.READY
        }
    }

    // ---- 系统自带 TTS 兜底配置与回退状态 ----

    /** 用户指定的兜底系统 TTS 包名（空串 = 自动选优） */
    fun fallbackTtsEngine(): String = getString("fallback.ttsEngine", SystemTtsSelector.AUTO_ENGINE)
    fun setFallbackTtsEngine(pkg: String) = putString("fallback.ttsEngine", pkg.trim())

    fun lastFallbackEngine(): String = getString("fallback.lastEngine", "")
    fun lastFallbackReason(): String = getString("fallback.lastReason", "")
    fun lastFallbackAt(): Long = getLong("fallback.lastAt", 0L)

    fun recordFallback(engineLabel: String, reason: String) {
        putString("fallback.lastEngine", engineLabel.trim())
        putString("fallback.lastReason", reason.trim())
        putLong("fallback.lastAt", System.currentTimeMillis())
        notifyUiOnly("fallback")
    }

    fun clearFallback() {
        putString("fallback.lastEngine", "")
        putString("fallback.lastReason", "")
        putLong("fallback.lastAt", 0L)
    }

    // ---- 性能与清理标记 ----

    fun resetPerfCounters() {
        putInt("status.dropUnit", 0)
        putLong("perf.at", 0L)
        clearFallback()
        notifyUiOnly("perf_cleared")
    }

    fun recordLastPerf(firstChunkMs: Long, totalMs: Long, droppedChunks: Int, backend: String) {
        putLong("perf.firstChunkMs", firstChunkMs)
        putLong("perf.totalMs", totalMs)
        putInt("perf.droppedChunks", droppedChunks)
        putString("perf.backend", backend)
        putLong("perf.at", System.currentTimeMillis())
        notifyUiOnly("perf")
    }

    data class PerfSnapshot(
        val firstChunkMs: Long,
        val totalMs: Long,
        val droppedChunks: Int,
        val backend: String,
        val perfAt: Long,
    )

    fun lastPerf(): PerfSnapshot? {
        val at = getLong("perf.at", 0L)
        if (at <= 0L) return null
        return PerfSnapshot(
            firstChunkMs = getLong("perf.firstChunkMs", -1L),
            totalMs = getLong("perf.totalMs", 0L),
            droppedChunks = getInt("perf.droppedChunks", 0),
            backend = getString("perf.backend", ""),
            perfAt = at,
        )
    }

    fun dropUnitCount(): Int = getInt("status.dropUnit", 0)
    fun bumpDropUnit() = putInt("status.dropUnit", dropUnitCount() + 1)

    /** 一次性旧版（v1.x）离线模型残留目录清理标记 */
    fun legacyCleanupDone(): Boolean = getBool("cleanup.v2.modelsDone", false)
    fun setLegacyCleanupDone(v: Boolean) = putBool("cleanup.v2.modelsDone", v)
}
