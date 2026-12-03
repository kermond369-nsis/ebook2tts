package com.kermond.ebook2tts.ui

import android.app.Activity
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.kermond.ebook2tts.R
import com.kermond.ebook2tts.core.OnlineSettings
import com.kermond.ebook2tts.core.OnlineVoiceCatalog
import com.kermond.ebook2tts.core.TtsProviderKind
import com.kermond.ebook2tts.engine.ConfigStore
import com.kermond.ebook2tts.engine.OnlineBackendHolder
import com.kermond.ebook2tts.engine.OnlineRequest
import com.kermond.ebook2tts.engine.OnlineUiState
import java.util.concurrent.Executors

/**
 * 在线引擎配置页：管理在线开关、三协议切换、鉴权与 MiMo 预置音色。
 */
class OnlineTab(
    private val activity: Activity,
) {
    private val scroll = ScrollView(activity).apply { setBackgroundColor(Palette.BG) }
    private val container = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(16.dp(activity), 10.dp(activity), 16.dp(activity), 28.dp(activity))
    }

    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "online-tab-validate").apply { isDaemon = true }
    }

    private var providerKind: TtsProviderKind = ConfigStore.onlineProviderKind()
    private var draftFormat: String = ConfigStore.onlineResponseFormat()
    private var draftSampleRate: Int = ConfigStore.onlineSampleRate()
    private var showAdvancedBase = false
    private var validating = false
    private var savingProvider = false
    private var probingProvider = false
    private var manualError: String? = null

    private var typedApiKey: String = ""
    private var draftMimoOverride: String = ""
    private var draftBaseUrl: String = if (providerKind == TtsProviderKind.MIMO) "" else ConfigStore.onlineBaseUrl()
    private var draftModel: String = ConfigStore.onlineModel()
    private var draftVoice: String = ConfigStore.onlineVoice()
    private var draftHeaders: String = ConfigStore.onlineCustomHeaders()
    private var draftBody: String = ConfigStore.onlineCustomBodyTemplate()

    init {
        scroll.addView(container)
    }

    fun rootView(): View = scroll

    fun refreshStatusOnly() {
        // 后台 TTS 运行引发的状态变化：仅在不打断用户输入时重绘
        if (activity.currentFocus is EditText) return
        render()
    }

    fun render() {
        container.removeAllViews()
        val uiState = ConfigStore.resolvedOnlineUiState()
        val onlineEnabled = ConfigStore.onlineEnabled()
        val keyKind = ConfigStore.onlineKeyKind()
        val isPlan = keyKind == OnlineSettings.KIND_PLAN
        val tokenPlanAccepted = ConfigStore.onlineTokenPlanAccepted()
        val isMimo = providerKind == TtsProviderKind.MIMO
        val isOpenAi = providerKind == TtsProviderKind.OPENAI_COMPAT
        val isCustom = providerKind == TtsProviderKind.CUSTOM_HTTP
        val canEditKey = !isMimo || !isPlan || tokenPlanAccepted

        val effectiveError = manualError ?: when {
            ConfigStore.onlineLastError().isNotEmpty() -> ConfigStore.onlineLastError()
            uiState == OnlineUiState.ERROR -> "当前在线配置尚未通过鉴权或接口不可达，朗读时将自动回退系统 TTS。"
            else -> null
        }

        val (statusText, statusColor) = when (uiState) {
            OnlineUiState.READY -> "已就绪" to Palette.ACCENT
            OnlineUiState.ERROR -> "异常" to Palette.DANGER
            OnlineUiState.NO_KEY -> "待填密钥" to Palette.HYBRID
            OnlineUiState.OFF -> "未开启" to Palette.TEXT_DIM
        }

        // ① 在线总开关 & 状态
        container.addView(
            sectionCard(
                activity,
                title = "在线合成开关",
                subtitle = "开启前需单独确认外发告知；未开启或弱网超时将自动改用系统自带 TTS。",
                trailing = statusChip(activity, statusText, statusColor),
            ) {
                val (row, _) = switchRow(activity, "启用在线朗读", onlineEnabled) { next ->
                    toggleOnline(next)
                }
                addView(row)
                if (effectiveError != null && onlineEnabled) {
                    addView(
                        infoBanner(
                            activity,
                            title = "在线调用提示",
                            body = effectiveError,
                            color = Palette.DANGER,
                            iconRes = R.drawable.ic_error,
                            bottomMarginDp = 0,
                            action = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL
                                if (isMimo) {
                                    addView(
                                        secondaryButton(
                                            activity,
                                            label = if (isPlan) "改用按量计费" else "切换 Token Plan",
                                            onClick = { switchKeyKind(if (isPlan) OnlineSettings.KIND_BILLING else OnlineSettings.KIND_PLAN) },
                                        ),
                                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                            marginEnd = 8.dp(activity)
                                        },
                                    )
                                }
                                addView(
                                    secondaryButton(
                                        activity,
                                        label = "暂时关闭在线",
                                        danger = true,
                                        onClick = { toggleOnline(false) },
                                    ),
                                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
                                )
                            },
                        ),
                        LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                        ).apply { topMargin = 12.dp(activity) },
                    )
                }
            },
        )

        // ② 协议切换
        container.addView(
            sectionCard(
                activity,
                title = "在线语音引擎",
                subtitle = "按你的服务方自由切换协议，配置保存后立即热生效。",
                trailing = statusChip(activity, providerKind.displayName.substringBefore("（"), Palette.CLOUD),
            ) {
                addView(
                    segmentedBar(
                        activity,
                        segments = listOf(
                            TtsProviderKind.MIMO.id to "小米 MiMo",
                            TtsProviderKind.OPENAI_COMPAT.id to "OpenAI 兼容",
                            TtsProviderKind.CUSTOM_HTTP.id to "自定义 HTTP",
                        ),
                        selectedId = providerKind.id,
                        onSelect = ::selectProviderKind,
                    ),
                )
                addView(
                    TextView(activity).apply {
                        text = when {
                            isMimo -> "SSE 流式 PCM（24kHz），内置 8 款中英文官方预置音色；支持按量计费（sk-）与 Token Plan（tp-）。"
                            isOpenAi -> "对接标准 /v1/audio/speech（OpenAI、硅基流动 CosyVoice2、Fish-Speech、Kokoro-FastAPI 等）。"
                            else -> "通过 JSON 模板变量对接任意自建或第三方 TTS HTTP 接口（支持 PCM / WAV / MP3 / AAC）。"
                        }
                        setTextColor(Palette.TEXT_DIM)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        setLineSpacing(3.dpF(activity), 1f)
                        setPadding(0, 10.dp(activity), 0, 0)
                    },
                )
            },
        )

        if (isMimo) {
            renderMimoCards(isPlan, tokenPlanAccepted, canEditKey)
        } else {
            renderGenericCard(isCustom)
        }
    }

    private fun renderMimoCards(
        isPlan: Boolean,
        tokenPlanAccepted: Boolean,
        canEditKey: Boolean,
    ) {
        val activeVoice = ConfigStore.onlineVoice().ifEmpty { OnlineSettings.DEFAULT_VOICE }
        container.addView(
            sectionCard(
                activity,
                title = "MiMo 默认音色",
                subtitle = "选择朗读使用的官方预置音色，保存后立即生效。",
                trailing = statusChip(activity, activeVoice, Palette.ACCENT),
            ) {
                val flow = WrapLayout(activity, 8, 8)
                for (preset in OnlineVoiceCatalog.MIMO_PRESETS) {
                    flow.addView(
                        chipButton(activity, preset.label, selected = activeVoice == preset.id) {
                            ConfigStore.setOnlineVoice(preset.id)
                            draftVoice = preset.id
                            ConfigStore.setOnlineLastError("")
                            ConfigStore.notifyChanged("voice")
                            toast(activity, "默认在线音色已设为：${preset.label}")
                            render()
                        },
                    )
                }
                addView(flow)
            },
        )

        container.addView(
            sectionCard(
                activity,
                title = "MiMo 密钥与域名",
                subtitle = "两类密钥对应不同接入域名：sk- 走按量计费，tp- 走 Token Plan 集群。",
            ) {
                addView(
                    radioOptionRow(
                        activity,
                        selected = !isPlan,
                        title = "按量计费 API Key（推荐）",
                        subtitle = "sk- 开头 · 按字符按量付费，无订阅规则限制",
                        onClick = { switchKeyKind(OnlineSettings.KIND_BILLING) },
                    ),
                )
                addView(
                    radioOptionRow(
                        activity,
                        selected = isPlan,
                        title = "Token Plan 套餐密钥",
                        subtitle = "tp- 开头 · 需先完成平台规则与风险确认",
                        danger = true,
                        onClick = { switchKeyKind(OnlineSettings.KIND_PLAN) },
                    ),
                )
                if (isPlan || tokenPlanAccepted) {
                    addView(
                        infoBanner(
                            activity,
                            title = "Token Plan 风险提示",
                            body = LegalTexts.tokenPlanResidentWarning,
                            color = Palette.DANGER,
                            iconRes = R.drawable.ic_warning,
                            action = smallTextButton(activity, "查看风险说明全文", Palette.ACCENT) {
                                showTokenPlanRiskDialog(activity) { agreed ->
                                    if (agreed) {
                                        ConfigStore.setOnlineTokenPlanAccepted(true)
                                        ConfigStore.notifyChanged("token_plan")
                                    }
                                }
                            },
                        ),
                    )
                }

                val mismatchHolder = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                fun updateMismatchBanner(currentText: String) {
                    mismatchHolder.removeAllViews()
                    val actual = OnlineSettings.kindOfKey(currentText)
                    val curKind = ConfigStore.onlineKeyKind()
                    if (actual != null && actual != curKind) {
                        mismatchHolder.addView(
                            infoBanner(
                                activity,
                                title = "检测到密钥前缀与当前模式不一致",
                                body = if (actual == OnlineSettings.KIND_PLAN) {
                                    "你输入的是 tp- 套餐密钥，当前却选择了「按量计费」。切到 Token Plan 并自动对齐域名可避免 401 鉴权失败。"
                                } else {
                                    "你输入的是 sk- 按量密钥，当前却选择了 Token Plan。切回「按量计费」即可匹配域名。"
                                },
                                color = Palette.HYBRID,
                                iconRes = R.drawable.ic_warning,
                                action = smallTextButton(
                                    activity,
                                    if (actual == OnlineSettings.KIND_PLAN) "切换为 Token Plan" else "切换为按量计费",
                                    Palette.HYBRID,
                                ) { switchKeyKind(actual) },
                            ),
                        )
                    }
                }

                val (keyBox, keyEdit) = labeledInput(
                    activity,
                    label = "API Key（密钥）",
                    hint = if (isPlan) "输入 tp- 开头的套餐密钥" else "输入 sk- 开头的按量计费密钥",
                    initialText = typedApiKey,
                    helperText = if (canEditKey) {
                        "仅存于本机私有存储，不上传、不转发；留空点「校验密钥」检测已保存密钥。"
                    } else {
                        "请先选择 Token Plan 并完成风险确认后再填写。"
                    },
                    password = true,
                    enabled = canEditKey,
                )
                keyEdit.addTextChangedListener(
                    object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                        override fun afterTextChanged(s: Editable?) {
                            typedApiKey = s?.toString().orEmpty()
                            updateMismatchBanner(typedApiKey)
                        }
                    },
                )
                addView(keyBox)
                updateMismatchBanner(typedApiKey)
                addView(mismatchHolder)

                addView(
                    LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                        ).apply { topMargin = 4.dp(activity); bottomMargin = 10.dp(activity) }
                        addView(
                            primaryButton(activity, "保存密钥", R.drawable.ic_check, enabled = canEditKey) {
                                saveMimoKey()
                            },
                            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                marginEnd = 10.dp(activity)
                            },
                        )
                        addView(
                            secondaryButton(
                                activity,
                                label = if (validating) "校验中…" else "校验密钥",
                                iconRes = R.drawable.ic_refresh,
                                enabled = canEditKey && !validating,
                            ) { validateMimoKey() },
                            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
                        )
                    },
                )

                val masked = ConfigStore.apiKeyMasked()
                addView(keyValueRow(activity, "已保存密钥", if (masked.isEmpty()) "未保存" else masked))
                addView(keyValueRow(activity, "生效地址", ConfigStore.resolvedBaseUrlForUi(), Palette.CLOUD))

                if (!showAdvancedBase) {
                    addView(
                        smallTextButton(activity, "高级：手动覆盖接口地址", Palette.ACCENT) {
                            showAdvancedBase = true
                            render()
                        },
                    )
                } else {
                    addView(dividerView(activity, 10))
                    val (ovBox, ovEdit) = labeledInput(
                        activity,
                        label = "覆盖 Base URL（HTTPS）",
                        hint = "https://api.xiaomimimo.com/v1",
                        initialText = draftMimoOverride,
                    )
                    ovEdit.addTextChangedListener(simpleWatcher { draftMimoOverride = it })
                    addView(ovBox)
                    addView(
                        LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            addView(
                                primaryButton(activity, "应用覆盖") {
                                    val url = draftMimoOverride.trim()
                                    if (url.isEmpty()) {
                                        toast(activity, "覆盖地址不能为空")
                                        return@primaryButton
                                    }
                                    ConfigStore.setOnlineBaseUrl(url)
                                    ConfigStore.setOnlineLastError("")
                                    manualError = null
                                    ConfigStore.notifyChanged("mimo_base")
                                    toast(activity, "已覆盖 MiMo 接口地址")
                                    render()
                                },
                                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                    marginEnd = 10.dp(activity)
                                },
                            )
                            addView(
                                secondaryButton(activity, "恢复自动") {
                                    draftMimoOverride = ""
                                    ConfigStore.setOnlineBaseUrl("")
                                    ConfigStore.setOnlineLastError("")
                                    manualError = null
                                    ConfigStore.notifyChanged("mimo_base_reset")
                                    toast(activity, "已恢复随密钥类型自动切换")
                                    render()
                                },
                                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
                            )
                        },
                    )
                }
            },
        )
    }

    private fun renderGenericCard(isCustom: Boolean) {
        val masked = ConfigStore.apiKeyMasked()
        container.addView(
            sectionCard(
                activity,
                title = if (isCustom) "自定义 HTTP 模板参数" else "OpenAI 兼容参数",
                subtitle = if (isCustom) {
                    "支持通过 {{text}}、{{voice}}、{{model}}、{{speed}}、{{apiKey}} 模板对接任意 TTS 服务。"
                } else {
                    "选择常见预设或手动填入兼容端点；自部署免鉴权服务可留空 API Key。"
                },
            ) {
                if (!isCustom) {
                    val presetWrap = WrapLayout(activity, 8, 6)
                    presetWrap.layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { bottomMargin = 10.dp(activity) }
                    presetWrap.addView(
                        chipButton(activity, "OpenAI 官方") {
                            applyOpenAiPreset("https://api.openai.com/v1", "gpt-4o-mini-tts", "alloy", "pcm")
                        },
                    )
                    presetWrap.addView(
                        chipButton(activity, "硅基流动 CosyVoice2") {
                            applyOpenAiPreset("https://api.siliconflow.cn/v1", "FunAudioLLM/CosyVoice2-0.5B", "FunAudioLLM/CosyVoice2-0.5B:alex", "pcm")
                        },
                    )
                    presetWrap.addView(
                        chipButton(activity, "自建兼容网关") {
                            applyOpenAiPreset("https://your-tts-gateway.example.com/v1", "tts-1", "alloy", "wav")
                        },
                    )
                    addView(presetWrap)
                }

                val (urlBox, urlEdit) = labeledInput(
                    activity,
                    label = if (isCustom) "完整合成 URL（HTTPS）" else "Base URL（含 /v1）",
                    hint = if (isCustom) "https://your-tts.example.com/tts" else "https://api.openai.com/v1",
                    initialText = draftBaseUrl,
                )
                urlEdit.addTextChangedListener(simpleWatcher { draftBaseUrl = it })
                addView(urlBox)

                val (modelBox, modelEdit) = labeledInput(activity, "模型（Model）", "tts-1", draftModel)
                modelEdit.addTextChangedListener(simpleWatcher { draftModel = it })
                addView(modelBox)

                val (voiceBox, voiceEdit) = labeledInput(activity, "音色（Voice）", "alloy", draftVoice)
                voiceEdit.addTextChangedListener(simpleWatcher { draftVoice = it })
                addView(voiceBox)

                addView(
                    TextView(activity).apply {
                        text = "响应音频格式"
                        setTextColor(Palette.TEXT_DIM)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setPadding(2.dp(activity), 2.dp(activity), 0, 6.dp(activity))
                    },
                )
                val fmtWrap = WrapLayout(activity, 8, 8)
                for (fmt in listOf("pcm", "wav", "mp3", "auto")) {
                    fmtWrap.addView(
                        chipButton(activity, fmt.uppercase(), selected = draftFormat == fmt) {
                            draftFormat = fmt
                            render()
                        },
                    )
                }
                addView(fmtWrap)

                if (draftFormat == "pcm") {
                    addView(
                        TextView(activity).apply {
                            text = "无头 PCM 默认采样率"
                            setTextColor(Palette.TEXT_DIM)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            setPadding(2.dp(activity), 10.dp(activity), 0, 6.dp(activity))
                        },
                    )
                    val srWrap = WrapLayout(activity, 8, 8)
                    for (sr in listOf(16000, 22050, 24000, 44100)) {
                        val label = if (sr % 1000 == 0) "${sr / 1000}k" else String.format(java.util.Locale.US, "%.2fk", sr / 1000.0)
                        srWrap.addView(
                            chipButton(activity, label, selected = draftSampleRate == sr) {
                                draftSampleRate = sr
                                render()
                            },
                        )
                    }
                    addView(srWrap)
                }

                if (isCustom) {
                    val (hdrBox, hdrEdit) = labeledInput(
                        activity,
                        label = "自定义请求头（每行 Key: Value，可选）",
                        hint = "X-Api-Key: {{apiKey}}",
                        initialText = draftHeaders,
                        minLines = 2,
                        maxLines = 4,
                    )
                    hdrEdit.addTextChangedListener(simpleWatcher { draftHeaders = it })
                    hdrBox.setPadding(0, 10.dp(activity), 0, 0)
                    addView(hdrBox)

                    val (bodyBox, bodyEdit) = labeledInput(
                        activity,
                        label = "JSON 请求体模板",
                        hint = """{"model":"{{model}}","input":"{{text}}","voice":"{{voice}}","speed":{{speed}}}""",
                        initialText = draftBody,
                        minLines = 3,
                        maxLines = 6,
                    )
                    bodyEdit.addTextChangedListener(simpleWatcher { draftBody = it })
                    addView(bodyBox)
                }

                val (keyBox, keyEdit) = labeledInput(
                    activity,
                    label = "Bearer API Key（可选）",
                    hint = if (masked.isEmpty()) "免鉴权自建服务可留空" else "已保存：$masked（留空则保持不变）",
                    initialText = typedApiKey,
                    password = true,
                )
                keyBox.setPadding(0, 8.dp(activity), 0, 0)
                keyEdit.addTextChangedListener(simpleWatcher { typedApiKey = it })
                addView(keyBox)

                addView(
                    LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        addView(
                            primaryButton(
                                activity,
                                label = if (savingProvider) "保存中…" else "保存配置",
                                iconRes = R.drawable.ic_check,
                                enabled = !savingProvider,
                            ) { saveGenericAll() },
                            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                marginEnd = 10.dp(activity)
                            },
                        )
                        addView(
                            secondaryButton(
                                activity,
                                label = if (probingProvider) "测试中…" else "测试连通性",
                                iconRes = R.drawable.ic_refresh,
                                enabled = !probingProvider,
                            ) { probeGeneric() },
                            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
                        )
                    },
                )
            },
        )
    }

    private fun toggleOnline(enable: Boolean) {
        if (enable) {
            showOnlineConsentDialog(activity) { agreed ->
                if (!agreed) {
                    toast(activity, "已取消开启，当前使用系统 TTS 兜底")
                    render()
                    return@showOnlineConsentDialog
                }
                ConfigStore.setOnlineEnabled(true)
                ConfigStore.setOnlineLastError("")
                manualError = null
                ConfigStore.notifyChanged("online_enabled")
                toast(activity, "在线朗读已开启")
                render()
            }
        } else {
            ConfigStore.setOnlineEnabled(false)
            ConfigStore.setOnlineLastError("")
            manualError = null
            ConfigStore.notifyChanged("online_disabled")
            toast(activity, "在线朗读已关闭，将使用系统 TTS")
            render()
        }
    }

    private fun selectProviderKind(id: String) {
        val next = TtsProviderKind.parse(id)
        if (next == providerKind) return
        providerKind = next
        manualError = null
        if (next == TtsProviderKind.OPENAI_COMPAT &&
            (draftBaseUrl.isBlank() || draftBaseUrl.contains("xiaomimimo.com"))
        ) {
            draftBaseUrl = "https://api.openai.com/v1"
            draftModel = "tts-1"
            draftVoice = "alloy"
        } else if (next == TtsProviderKind.MIMO) {
            draftModel = OnlineSettings.DEFAULT_MODEL
            if (draftVoice.isBlank() || draftVoice == "alloy") {
                draftVoice = OnlineSettings.DEFAULT_VOICE
            }
        }
        ConfigStore.setOnlineProviderKind(next)
        ConfigStore.setOnlineBaseUrl(if (next == TtsProviderKind.MIMO) "" else draftBaseUrl)
        ConfigStore.setOnlineModel(draftModel)
        ConfigStore.setOnlineVoice(draftVoice)
        ConfigStore.setOnlineResponseFormat(draftFormat)
        ConfigStore.setOnlineSampleRate(draftSampleRate)
        ConfigStore.setOnlineCustomHeaders(draftHeaders)
        ConfigStore.setOnlineCustomBodyTemplate(draftBody)
        ConfigStore.setOnlineLastError("")
        ConfigStore.notifyChanged("provider_${next.id}")
        render()
    }

    private fun applyOpenAiPreset(base: String, model: String, voice: String, format: String) {
        providerKind = TtsProviderKind.OPENAI_COMPAT
        draftBaseUrl = base
        draftModel = model
        draftVoice = voice
        draftFormat = format
        manualError = null
        render()
    }

    private fun switchKeyKind(kind: String) {
        if (kind == ConfigStore.onlineKeyKind()) return
        if (kind == OnlineSettings.KIND_PLAN && !ConfigStore.onlineTokenPlanAccepted()) {
            showTokenPlanRiskDialog(activity) { agreed ->
                if (!agreed) {
                    toast(activity, "已取消，仍保持「按量计费 API Key」")
                    render()
                    return@showTokenPlanRiskDialog
                }
                ConfigStore.setOnlineKeyKind(OnlineSettings.KIND_PLAN)
                ConfigStore.setOnlineTokenPlanAccepted(true)
                ConfigStore.setOnlineLastError("")
                manualError = null
                ConfigStore.notifyChanged("key_kind_plan")
                toast(activity, "已切换为 Token Plan")
                render()
            }
            return
        }
        ConfigStore.setOnlineKeyKind(kind)
        ConfigStore.setOnlineLastError("")
        manualError = null
        ConfigStore.notifyChanged("key_kind_$kind")
        toast(activity, if (kind == OnlineSettings.KIND_PLAN) "已切换为 Token Plan" else "已切换为按量计费 API Key")
        render()
    }

    private fun saveMimoKey() {
        val key = typedApiKey.trim()
        if (key.isEmpty()) {
            toast(activity, "请先填写密钥")
            return
        }
        if (key.startsWith("tp-") && ConfigStore.onlineKeyKind() != OnlineSettings.KIND_PLAN) {
            if (!ConfigStore.onlineTokenPlanAccepted()) {
                showTokenPlanRiskDialog(activity) { agreed ->
                    if (!agreed) return@showTokenPlanRiskDialog
                    ConfigStore.setOnlineKeyKind(OnlineSettings.KIND_PLAN)
                    ConfigStore.setOnlineTokenPlanAccepted(true)
                    ConfigStore.setOnlineApiKey(key)
                    ConfigStore.setOnlineLastError("")
                    typedApiKey = ""
                    manualError = null
                    ConfigStore.notifyChanged("save_key")
                    toast(activity, "密钥已保存到本机并完成域名匹配")
                    render()
                }
                return
            }
            ConfigStore.setOnlineKeyKind(OnlineSettings.KIND_PLAN)
        } else if (key.startsWith("sk-") && ConfigStore.onlineKeyKind() != OnlineSettings.KIND_BILLING) {
            ConfigStore.setOnlineKeyKind(OnlineSettings.KIND_BILLING)
        }
        ConfigStore.setOnlineApiKey(key)
        ConfigStore.setOnlineLastError("")
        typedApiKey = ""
        manualError = null
        ConfigStore.notifyChanged("save_key")
        toast(activity, "密钥已保存到本机并完成域名匹配")
        render()
    }

    private fun validateMimoKey() {
        val typed = typedApiKey.trim()
        val usingSaved = typed.isEmpty()
        val key = if (usingSaved) ConfigStore.onlineApiKey().trim() else typed
        if (key.isEmpty()) {
            toast(activity, "尚未保存密钥：请先填写并保存密钥")
            return
        }
        validating = true
        manualError = null
        render()

        val req = OnlineRequest(
            baseUrl = OnlineSettings.resolveBaseUrl(ConfigStore.onlineKeyKind(), ConfigStore.onlineBaseUrl()),
            apiKey = key,
            model = ConfigStore.onlineModel().ifBlank { TtsProviderKind.MIMO.defaultModel },
            voice = ConfigStore.onlineVoice().ifBlank { TtsProviderKind.MIMO.defaultVoice },
            providerKind = TtsProviderKind.MIMO,
            timeoutMs = ConfigStore.onlineTimeoutMs(),
        )
        ioExecutor.execute {
            val err = runCatching { OnlineBackendHolder.get().validate(req) }
                .getOrElse { it.message?.take(200) ?: "校验异常" }
            ConfigStore.setOnlineLastError(err.orEmpty())
            ConfigStore.notifyUiOnly("validate")
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                validating = false
                manualError = err
                if (err == null) {
                    toast(activity, if (usingSaved) "校验通过：已保存密钥可用" else "校验通过：输入密钥可用（请记得保存）")
                }
                render()
            }
        }
    }

    private fun saveGenericAll() {
        savingProvider = true
        manualError = null
        ConfigStore.setOnlineProviderKind(providerKind)
        ConfigStore.setOnlineBaseUrl(draftBaseUrl)
        ConfigStore.setOnlineModel(draftModel)
        ConfigStore.setOnlineVoice(draftVoice)
        ConfigStore.setOnlineResponseFormat(draftFormat)
        ConfigStore.setOnlineSampleRate(draftSampleRate)
        ConfigStore.setOnlineCustomHeaders(draftHeaders)
        ConfigStore.setOnlineCustomBodyTemplate(draftBody)
        val k = typedApiKey.trim()
        if (k.isNotEmpty()) {
            ConfigStore.setOnlineApiKey(k)
            typedApiKey = ""
        }
        ConfigStore.setOnlineLastError("")
        ConfigStore.notifyChanged("save_generic")
        savingProvider = false
        toast(activity, "在线引擎配置已保存并热生效")
        render()
    }

    private fun probeGeneric() {
        probingProvider = true
        manualError = null
        ConfigStore.setOnlineProviderKind(providerKind)
        ConfigStore.setOnlineBaseUrl(draftBaseUrl)
        ConfigStore.setOnlineModel(draftModel)
        ConfigStore.setOnlineVoice(draftVoice)
        ConfigStore.setOnlineResponseFormat(draftFormat)
        ConfigStore.setOnlineSampleRate(draftSampleRate)
        ConfigStore.setOnlineCustomHeaders(draftHeaders)
        ConfigStore.setOnlineCustomBodyTemplate(draftBody)
        render()

        val typed = typedApiKey.trim()
        val key = typed.ifEmpty { ConfigStore.onlineApiKey().trim() }
        val base = if (providerKind == TtsProviderKind.OPENAI_COMPAT) {
            draftBaseUrl.trim().ifEmpty { TtsProviderKind.OPENAI_COMPAT.defaultBaseUrl }
        } else {
            draftBaseUrl.trim()
        }
        val req = OnlineRequest(
            baseUrl = base,
            apiKey = key,
            model = draftModel.trim().ifEmpty { providerKind.defaultModel },
            voice = draftVoice.trim().ifEmpty { providerKind.defaultVoice },
            providerKind = providerKind,
            responseFormat = draftFormat,
            sampleRate = draftSampleRate,
            customHeaders = draftHeaders,
            customBodyTemplate = draftBody,
            timeoutMs = ConfigStore.onlineTimeoutMs(),
        )
        ioExecutor.execute {
            val err = runCatching { OnlineBackendHolder.get().validate(req) }
                .getOrElse { it.message?.take(200) ?: "校验异常" }
            ConfigStore.setOnlineLastError(err.orEmpty())
            ConfigStore.notifyUiOnly("probe")
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                probingProvider = false
                manualError = err
                if (err == null) {
                    toast(activity, "在线引擎连通性测试通过")
                }
                render()
            }
        }
    }

    private fun simpleWatcher(onText: (String) -> Unit): TextWatcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
        override fun afterTextChanged(s: Editable?) = onText(s?.toString().orEmpty())
    }
}
