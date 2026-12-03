package com.kermond.ebook2tts.ui

import android.app.Activity
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.kermond.ebook2tts.R
import com.kermond.ebook2tts.core.OnlineSettings
import com.kermond.ebook2tts.core.TtsProviderKind
import com.kermond.ebook2tts.engine.ConfigStore
import com.kermond.ebook2tts.engine.OnlineUiState
import com.kermond.ebook2tts.engine.SystemTtsDiscovery

/**
 * 首页概览：展示在线合成状态、弱网系统 TTS 兜底状态与快速启用清单（试听与默认引擎统一在系统 TTS 设置完成）。
 */
class HomeTab(
    private val activity: Activity,
    private val onNavigateTab: (Int) -> Unit,
) {
    private val scroll = ScrollView(activity).apply {
        setBackgroundColor(Palette.BG)
    }
    private val container = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(16.dp(activity), 10.dp(activity), 16.dp(activity), 28.dp(activity))
    }

    init {
        scroll.addView(container)
    }

    fun rootView(): View = scroll

    fun render() {
        container.removeAllViews()
        val uiState = ConfigStore.resolvedOnlineUiState()
        val onlineReady = uiState == OnlineUiState.READY
        val onlineEnabled = ConfigStore.onlineEnabled()
        val providerKind = ConfigStore.onlineProviderKind()
        val hasKeyOrCustom = ConfigStore.apiKeyMasked().isNotEmpty() ||
            (providerKind == TtsProviderKind.CUSTOM_HTTP && ConfigStore.onlineBaseUrl().startsWith("https://")) ||
            onlineReady
        val timeoutLabel = OnlineSettings.formatTimeoutSeconds(ConfigStore.onlineTimeoutMs())
        val (fallbackPkg, fallbackLabel) = SystemTtsDiscovery.resolvePreferredLabel(activity)
        val hasFallback = fallbackPkg.isNotEmpty()

        // Hero Card
        val accent = if (onlineReady) Palette.ACCENT else Palette.CLOUD
        val heroTitle = when {
            onlineReady -> "在线合成已就绪"
            onlineEnabled -> "在线待配置 · 系统兜底中"
            else -> "当前使用系统 TTS 兜底"
        }
        val heroSubtitle = if (onlineReady) {
            "优先使用云端大模型语音合成；若弱网首包超过 $timeoutLabel 秒或断网，自动平滑切换至「$fallbackLabel」。"
        } else {
            "轻量零本地模型设计：开启并配置在线引擎即可获得高拟真音色，未开启或弱网时无缝走「$fallbackLabel」。"
        }
        container.addView(
            sectionCard(
                activity,
                fillColor = Palette.SURFACE_ALT,
                borderColor = Palette.alpha(accent, 0.5f),
            ) {
                addView(
                    LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        val iconBox = LinearLayout(activity).apply {
                            gravity = Gravity.CENTER
                            background = roundedBg(activity, Palette.alpha(accent, 0.16f), radiusDp = 12f)
                            addView(
                                tintedIcon(
                                    activity,
                                    if (onlineReady) R.drawable.ic_cloud else R.drawable.ic_settings_voice,
                                    accent,
                                    20,
                                ),
                            )
                        }
                        addView(
                            iconBox,
                            LinearLayout.LayoutParams(40.dp(activity), 40.dp(activity)).apply {
                                marginEnd = 12.dp(activity)
                            },
                        )
                        val textCol = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        textCol.addView(
                            TextView(activity).apply {
                                text = heroTitle
                                setTextColor(Palette.TEXT)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
                                setTypeface(null, Typeface.BOLD)
                            },
                        )
                        textCol.addView(
                            statusChip(
                                activity,
                                if (onlineReady) "在线优先 · 弱网兜底" else "系统 TTS 兜底中",
                                accent,
                            ),
                            LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                            ).apply { topMargin = 4.dp(activity) },
                        )
                        addView(textCol)
                    },
                )
                addView(
                    TextView(activity).apply {
                        text = heroSubtitle
                        setTextColor(Palette.TEXT_DIM)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        setLineSpacing(4.dpF(activity), 1f)
                        setPadding(0, 12.dp(activity), 0, 0)
                    },
                )
            },
        )

        val lastErr = ConfigStore.onlineLastError()
        if (onlineEnabled && uiState == OnlineUiState.ERROR && lastErr.isNotEmpty()) {
            container.addView(
                infoBanner(
                    activity,
                    title = "在线合成异常（已自动回退系统 TTS）",
                    body = lastErr,
                    color = Palette.DANGER,
                    iconRes = R.drawable.ic_cloud,
                    action = smallTextButton(activity, "前往在线配置排查", Palette.DANGER) {
                        onNavigateTab(1)
                    },
                ),
            )
        }

        // 快速启用清单
        container.addView(
            sectionCard(
                activity,
                title = "快速启用清单",
                subtitle = "无需下载离线语音包；在线优先，弱网自动切回设备系统 TTS。",
            ) {
                addView(
                    checklistTile(
                        done = hasKeyOrCustom,
                        title = "1. 配置在线引擎与音色",
                        subtitle = "支持小米 MiMo、OpenAI 兼容与自定义 HTTP 接口。",
                        onClick = { onNavigateTab(1) },
                    ),
                )
                addView(
                    checklistTile(
                        done = onlineEnabled,
                        title = "2. 打开「启用在线朗读」开关",
                        subtitle = "开启前完成外发告知确认；关闭或断网时自动用系统 TTS 朗读。",
                        onClick = { onNavigateTab(1) },
                    ),
                )
                addView(
                    checklistTile(
                        done = onlineReady,
                        title = "3. 在系统设置启用「书声」并试听",
                        subtitle = "进入系统「文字转语音」设置选择「书声」，直接点击系统页的「播放 / 试听」按钮验证效果。",
                        onClick = { openSystemTtsSettings(activity) },
                    ),
                )
            },
        )

        // 弱网与离线兜底状态
        container.addView(
            sectionCard(
                activity,
                title = "弱网与离线兜底状态",
                subtitle = "当在线接口连接/首包超过阈值或断网时，本引擎直接调用设备内置 TTS 接续朗读，绝不中断阅读。",
                trailing = statusChip(
                    activity,
                    if (hasFallback) "兜底就绪" else "待检测",
                    if (hasFallback) Palette.ACCENT else Palette.HYBRID,
                ),
            ) {
                addView(
                    keyValueRow(
                        activity,
                        label = "系统兜底引擎",
                        value = fallbackLabel,
                        valueColor = if (hasFallback) Palette.TEXT else Palette.DANGER,
                    ),
                )
                addView(
                    keyValueRow(
                        activity,
                        label = "弱网首包超时",
                        value = "$timeoutLabel 秒后自动回退",
                        valueColor = Palette.CLOUD,
                    ),
                )
                addView(
                    secondaryButton(
                        activity,
                        label = "调整超时阈值与兜底引擎",
                        iconRes = R.drawable.ic_tune,
                        onClick = { onNavigateTab(2) },
                    ),
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { topMargin = 8.dp(activity) },
                )
            },
        )

        // 系统 TTS 对接与试听
        container.addView(
            sectionCard(
                activity,
                title = "系统 TTS 对接与试听",
                subtitle = "与系统原生 TTS 引擎一致：请在系统「文字转语音」设置中选用「书声」并点击「播放 / 试听」，微信读书、Legado 等阅读器将自动走同一链路。",
            ) {
                addView(
                    primaryButton(
                        activity,
                        label = "打开系统「文字转语音」设置（试听 / 设为默认）",
                        iconRes = R.drawable.ic_settings_voice,
                        onClick = { openSystemTtsSettings(activity) },
                    ),
                )
            },
        )
    }

    private fun checklistTile(
        done: Boolean,
        title: String,
        subtitle: String,
        onClick: () -> Unit,
    ): LinearLayout {
        val color = if (done) Palette.ACCENT else Palette.TEXT_DIM
        return LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12.dp(activity), 10.dp(activity), 12.dp(activity), 10.dp(activity))
            background = roundedBg(
                activity,
                fillColor = Palette.BG,
                radiusDp = 12f,
                strokeColor = if (done) Palette.alpha(Palette.ACCENT, 0.35f) else Palette.DIVIDER,
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = 8.dp(activity) }
            setOnClickListener { onClick() }

            addView(
                tintedIcon(activity, R.drawable.ic_check, color, 18),
                LinearLayout.LayoutParams(18.dp(activity), 18.dp(activity)).apply { marginEnd = 10.dp(activity) },
            )
            val col = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(
                TextView(activity).apply {
                    text = title
                    setTextColor(Palette.TEXT)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setTypeface(null, Typeface.BOLD)
                },
            )
            col.addView(
                TextView(activity).apply {
                    text = subtitle
                    setTextColor(Palette.TEXT_DIM)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setLineSpacing(2.dpF(activity), 1f)
                    setPadding(0, 2.dp(activity), 0, 0)
                },
            )
            addView(col)
            addView(
                tintedIcon(activity, R.drawable.ic_chevron_right, Palette.TEXT_DIM, 18),
                LinearLayout.LayoutParams(18.dp(activity), 18.dp(activity)),
            )
        }
    }
}
