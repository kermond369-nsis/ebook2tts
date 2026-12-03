package com.kermond.ebook2tts.engine

import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import com.kermond.ebook2tts.core.OnlineVoiceCatalog
import com.kermond.ebook2tts.core.TtsProviderKind
import java.util.Locale

/**
 * 系统 TTS 服务入口：保留类名以确保覆盖升级后无需在系统设置重新选取。
 */
class LocalTextToSpeechService : TextToSpeechService() {

    companion object {
        private const val TAG = "LocalTtsService"
    }

    private lateinit var coordinator: SynthesisCoordinator

    override fun onCreate() {
        super.onCreate()
        RuntimeLog.init(this)
        ConfigStore.init(this)
        coordinator = CoordinatorHolder.getOrCreate(this)
        RuntimeLog.i(TAG, "service created")
    }

    override fun onDestroy() {
        coordinator.requestStop()
        RuntimeLog.i(TAG, "service destroyed")
        super.onDestroy()
    }

    private fun isServiceAvailable(): Boolean = EngineAvailability.isAvailable(this)

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        val available = isServiceAvailable()
        val l = lang.orEmpty().trim()
        val c = country.orEmpty().trim()
        return when {
            l.equals("zho", true) || l.equals("chi", true) || l.equals("zh", true) -> {
                if (!available) TextToSpeech.LANG_MISSING_DATA
                else if (c.isEmpty()) TextToSpeech.LANG_AVAILABLE
                else if (c.equals("CN", true) || c.equals("CHN", true) || c.equals("Hans", true)) {
                    TextToSpeech.LANG_COUNTRY_AVAILABLE
                } else {
                    TextToSpeech.LANG_AVAILABLE
                }
            }
            l.equals("eng", true) || l.equals("en", true) -> {
                if (!available) TextToSpeech.LANG_MISSING_DATA
                else if (c.isEmpty()) TextToSpeech.LANG_AVAILABLE
                else if (c.equals("US", true) || c.equals("USA", true)) TextToSpeech.LANG_COUNTRY_AVAILABLE
                else TextToSpeech.LANG_AVAILABLE
            }
            else -> TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int =
        onIsLanguageAvailable(lang, country, variant)

    override fun onGetLanguage(): Array<String> = arrayOf("zho", "CHN", "")

    override fun onStop() {
        coordinator.requestStop()
    }

    override fun onGetVoices(): List<Voice> {
        if (!isServiceAvailable()) return emptyList()
        val kind = ConfigStore.onlineProviderKind()
        if (kind == TtsProviderKind.MIMO) {
            return OnlineVoiceCatalog.MIMO_PRESETS.map { preset ->
                val locale = if (preset.lang == "en") Locale.US else Locale.SIMPLIFIED_CHINESE
                Voice(
                    preset.id,
                    locale,
                    Voice.QUALITY_HIGH,
                    Voice.LATENCY_NORMAL,
                    true,
                    emptySet(),
                )
            }
        }
        val voiceName = ConfigStore.onlineVoice().trim().ifEmpty { kind.defaultVoice }.ifEmpty { "默认在线音色" }
        return listOf(
            Voice(
                voiceName,
                Locale.SIMPLIFIED_CHINESE,
                Voice.QUALITY_HIGH,
                Voice.LATENCY_NORMAL,
                true,
                emptySet(),
            ),
        )
    }

    override fun onIsValidVoiceName(voiceName: String?): Int {
        if (!isServiceAvailable()) return TextToSpeech.ERROR
        if (voiceName.isNullOrBlank()) return TextToSpeech.ERROR
        return TextToSpeech.SUCCESS
    }

    override fun onLoadVoice(voiceName: String?): Int = onIsValidVoiceName(voiceName)

    override fun onGetDefaultVoiceNameFor(
        lang: String?,
        country: String?,
        variant: String?,
    ): String? {
        if (!isServiceAvailable()) return null
        val kind = ConfigStore.onlineProviderKind()
        return if (kind == TtsProviderKind.MIMO) {
            OnlineVoiceCatalog.resolveMimoVoice(null, ConfigStore.onlineVoice())
        } else {
            ConfigStore.onlineVoice().trim().ifEmpty { kind.defaultVoice }.ifEmpty { "默认在线音色" }
        }
    }

    override fun onSynthesizeText(request: SynthesisRequest, callback: SynthesisCallback) {
        @Suppress("DEPRECATION")
        val raw = request.charSequenceText?.toString() ?: request.text ?: ""
        val rate = request.speechRate
        val voice = request.voiceName
        val result = coordinator.synthesize(raw, rate, voice, callback)
        RuntimeLog.i(
            TAG,
            "synth finished started=${result.started} err=${result.error} abort=${result.aborted} sr=${result.sampleRate}",
        )
    }
}
