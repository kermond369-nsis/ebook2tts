package com.kermond.ebook2tts.engine

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech

/** CHECK_TTS_DATA：当在线已就绪或存在系统 TTS 兜底引擎时通过 */
class CheckTtsDataActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RuntimeLog.init(this)
        ConfigStore.init(this)
        val available = EngineAvailability.isAvailable(this)
        val result = Intent()
        val voices = arrayListOf("zho-CHN", "eng-USA")
        if (available) {
            result.putStringArrayListExtra(TextToSpeech.Engine.EXTRA_AVAILABLE_VOICES, voices)
            setResult(TextToSpeech.Engine.CHECK_VOICE_DATA_PASS, result)
        } else {
            result.putStringArrayListExtra(TextToSpeech.Engine.EXTRA_UNAVAILABLE_VOICES, voices)
            setResult(TextToSpeech.Engine.CHECK_VOICE_DATA_FAIL, result)
        }
        RuntimeLog.i("Protocol", "CHECK_TTS_DATA available=$available")
        finish()
    }
}

/** GET_SAMPLE_TEXT：供系统「文字转语音」设置页点击试听/播放示例时拉取示例文本 */
class GetSampleTextActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RuntimeLog.init(this)
        val lang = intent?.getStringExtra("language").orEmpty().lowercase()
        val sample = if (lang == "eng" || lang == "en") {
            "Hello from Ebook2TTS. This is an example of speech synthesis in English."
        } else {
            "夜深了，台灯把书桌照成一小块温暖的岛。书声朗读测试，第十二章，风起。"
        }
        val result = Intent().apply {
            putExtra(TextToSpeech.Engine.EXTRA_SAMPLE_TEXT, sample)
        }
        RuntimeLog.i("Protocol", "GET_SAMPLE_TEXT lang=${lang.ifEmpty { "default" }}")
        setResult(Activity.RESULT_OK, result)
        finish()
    }
}

/** INSTALL_TTS_DATA：引导进入应用首页配置在线引擎 */
class InstallTtsDataActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RuntimeLog.init(this)
        RuntimeLog.i("Protocol", "INSTALL_TTS_DATA launch main")
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        launch?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (launch != null) startActivity(launch)
        finish()
    }
}

object EngineAvailability {
    fun isOnlineConfigured(): Boolean = OnlineSelector.isOnlineConfigured(
        onlineEnabled = ConfigStore.onlineEnabled(),
        apiKey = ConfigStore.onlineApiKey(),
        keyKind = ConfigStore.onlineKeyKind(),
        tokenPlanAccepted = ConfigStore.onlineTokenPlanAccepted(),
        providerKind = ConfigStore.onlineProviderKind(),
        baseUrl = ConfigStore.onlineBaseUrl(),
    )

    fun isAvailable(context: Context): Boolean =
        isOnlineConfigured() || SystemTtsDiscovery.hasFallbackEngine(context)
}
