package com.kermond.ebook2tts.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.kermond.ebook2tts.R
import com.kermond.ebook2tts.core.OnlineSettings
import com.kermond.ebook2tts.engine.ConfigStore
import com.kermond.ebook2tts.engine.SystemTtsDiscovery
import kotlin.math.roundToInt

/**
 * 全局设置页：语速、弱网超时阈值（预设档位 + 手动填写）、系统 TTS 兜底引擎与移动数据策略。
 */
class SettingsTab(
    private val activity: Activity,
) {
    private val scroll = ScrollView(activity).apply { setBackgroundColor(Palette.BG) }
    private val container = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(16.dp(activity), 10.dp(activity), 16.dp(activity), 28.dp(activity))
    }

    private var speedDraft: Float? = null
    private var lastSyncedTimeoutMs: Int = ConfigStore.onlineTimeoutMs()
    private var timeoutDraftText: String = OnlineSettings.formatTimeoutSeconds(lastSyncedTimeoutMs)

    init {
        scroll.addView(container)
    }

    fun rootView(): View = scroll

    fun refreshIfIdle() {
        if (activity.currentFocus is EditText) return
        render()
    }

    fun render() {
        container.removeAllViews()
        val curSpeed = (speedDraft ?: ConfigStore.speedValue()).coerceIn(0.5f, 2.0f)
        val curTimeoutMs = ConfigStore.onlineTimeoutMs()
        if (curTimeoutMs != lastSyncedTimeoutMs) {
            lastSyncedTimeoutMs = curTimeoutMs
            timeoutDraftText = OnlineSettings.formatTimeoutSeconds(curTimeoutMs)
        }
        val timeoutStr = OnlineSettings.formatTimeoutSeconds(curTimeoutMs)
        val engines = SystemTtsDiscovery.listInstalledEngines(activity)
        val preferredPkg = ConfigStore.fallbackTtsEngine()
        val (_, autoLabel) = SystemTtsDiscovery.resolvePreferredLabel(activity, preferredPackage = "")

        // ① 全局语速
        val speedBadge = statusChip(activity, String.format(java.util.Locale.US, "%.1f 倍", curSpeed))
        val speedBadgeText = speedBadge.getChildAt(0) as TextView
        container.addView(
            sectionCard(
                activity,
                title = "全局语速",
                subtitle = "同时作用于在线合成与系统 TTS 兜底；拖动松手即自动保存。",
                trailing = speedBadge,
            ) {
                addView(
                    SeekBar(activity).apply {
                        max = 15
                        progress = ((curSpeed - 0.5f) * 10f).roundToInt().coerceIn(0, 15)
                        setOnSeekBarChangeListener(
                            object : SeekBar.OnSeekBarChangeListener {
                                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                                    if (!fromUser) return
                                    val spd = 0.5f + p * 0.1f
                                    speedDraft = spd
                                    speedBadgeText.text = String.format(java.util.Locale.US, "%.1f 倍", spd)
                                }

                                override fun onStartTrackingTouch(sb: SeekBar?) = Unit

                                override fun onStopTrackingTouch(sb: SeekBar?) {
                                    val spd = (0.5f + progress * 0.1f).coerceIn(0.5f, 2.0f)
                                    speedDraft = null
                                    ConfigStore.setSpeedValue(spd)
                                    ConfigStore.notifyChanged("settings_speed")
                                    toast(activity, "语速已保存：${String.format(java.util.Locale.US, "%.1f", spd)} 倍")
                                    render()
                                }
                            },
                        )
                    },
                )
                val presets = WrapLayout(activity, 8, 8).apply {
                    setPadding(0, 8.dp(activity), 0, 0)
                    for (preset in listOf(0.8f, 1.0f, 1.2f, 1.5f)) {
                        addView(
                            chipButton(
                                activity,
                                String.format(java.util.Locale.US, "%.1f×", preset),
                                selected = kotlin.math.abs(curSpeed - preset) < 0.05f,
                            ) {
                                speedDraft = null
                                ConfigStore.setSpeedValue(preset)
                                ConfigStore.notifyChanged("settings_speed_chip")
                                toast(activity, "语速已设为 ${String.format(java.util.Locale.US, "%.1f", preset)} 倍")
                                render()
                            },
                        )
                    }
                }
                addView(presets)
            },
        )

        // ② 弱网回退与系统 TTS 兜底
        container.addView(
            sectionCard(
                activity,
                title = "弱网回退与系统 TTS 兜底",
                subtitle = "在线合成超时、断网或服务不可达时，自动切换为设备自带系统 TTS 引擎（已硬性排除本应用防递归）。",
                trailing = statusChip(activity, "$timeoutStr 秒超时", Palette.CLOUD),
            ) {
                addView(
                    TextView(activity).apply {
                        text = "弱网首包超时阈值"
                        setTextColor(Palette.TEXT)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                        setTypeface(null, Typeface.BOLD)
                        setPadding(0, 0, 0, 8.dp(activity))
                    },
                )
                val chips = WrapLayout(activity, 8, 6).apply {
                    for (ms in listOf(4000, 6000, 8000, 12000)) {
                        addView(
                            chipButton(activity, "${ms / 1000} 秒", selected = curTimeoutMs == ms) {
                                ConfigStore.setOnlineTimeoutMs(ms)
                                lastSyncedTimeoutMs = ms
                                timeoutDraftText = (ms / 1000).toString()
                                ConfigStore.notifyChanged("timeout_chip")
                                toast(activity, "弱网超时阈值已设为 ${ms / 1000} 秒")
                                render()
                            },
                        )
                    }
                }
                addView(chips)

                val (timeoutBox, timeoutEdit) = labeledInput(
                    activity,
                    label = "自定义超时（2–30 秒，支持小数如 2.5）",
                    hint = "如 5 或 2.5",
                    initialText = timeoutDraftText,
                    numericDecimal = true,
                )
                val manualRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.BOTTOM
                    setPadding(0, 12.dp(activity), 0, 0)
                    addView(
                        timeoutBox,
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = 10.dp(activity)
                            bottomMargin = 0
                        },
                    )
                    addView(
                        primaryButton(activity, "应用") {
                            applyManualTimeout(timeoutEdit.text?.toString().orEmpty())
                        },
                        LinearLayout.LayoutParams(92.dp(activity), LinearLayout.LayoutParams.WRAP_CONTENT),
                    )
                }
                addView(manualRow)
                addView(dividerView(activity, 14))

                addView(
                    LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, 0, 0, 6.dp(activity))
                        addView(
                            TextView(activity).apply {
                                text = "兜底系统 TTS 引擎"
                                setTextColor(Palette.TEXT)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                                setTypeface(null, Typeface.BOLD)
                            },
                            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
                        )
                        addView(
                            smallTextButton(activity, "刷新", Palette.ACCENT) {
                                render()
                            },
                        )
                    },
                )

                addView(
                    radioOptionRow(
                        activity,
                        selected = preferredPkg.isEmpty(),
                        title = "自动选择系统内置引擎（推荐）",
                        subtitle = if (autoLabel != "未检测到其他系统 TTS") {
                            "当前自动选定：$autoLabel"
                        } else {
                            "按手机厂商系统内置语音服务优先级自动匹配"
                        },
                        onClick = {
                            ConfigStore.setFallbackTtsEngine("")
                            ConfigStore.notifyChanged("fallback_auto")
                            render()
                        },
                    ),
                )

                if (engines.isEmpty()) {
                    addView(
                        TextView(activity).apply {
                            text = "当前设备未探测到其他可用系统 TTS 引擎，请在系统设置确认已启用系统语音服务。"
                            setTextColor(Palette.DANGER)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            setPadding(0, 4.dp(activity), 0, 0)
                        },
                    )
                } else {
                    for (eng in engines) {
                        addView(
                            radioOptionRow(
                                activity,
                                selected = preferredPkg == eng.packageName,
                                title = eng.label,
                                subtitle = eng.packageName,
                                badge = if (eng.isSystemApp) "系统内置" else null,
                                onClick = {
                                    ConfigStore.setFallbackTtsEngine(eng.packageName)
                                    ConfigStore.notifyChanged("fallback_pkg")
                                    render()
                                },
                            ),
                        )
                    }
                }
            },
        )

        // ③ 网络与流量策略
        val allowMobile = ConfigStore.netAllowMobileData()
        container.addView(
            sectionCard(
                activity,
                title = "网络与流量策略",
                subtitle = "关闭时，使用蜂窝移动网络将直接 0 毫秒回退系统自带 TTS，不消耗手机流量。",
            ) {
                val (row, _) = switchRow(activity, "允许使用移动数据流量", allowMobile) { next ->
                    ConfigStore.setNetAllowMobileData(next)
                    ConfigStore.notifyChanged("mobile_data")
                    toast(activity, if (next) "已允许在移动数据下使用在线合成" else "已设为仅在 Wi-Fi 下联网")
                    render()
                }
                addView(row)
                addView(
                    TextView(activity).apply {
                        text = if (allowMobile) {
                            "已允许：移动数据网络下仍优先在线合成（弱网超时后自动回退系统 TTS）。"
                        } else {
                            "已关闭（默认）：仅在无线网络（Wi-Fi）下发起在线合成，蜂窝网络下自动使用系统 TTS。"
                        }
                        setTextColor(Palette.TEXT_DIM)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        setLineSpacing(3.dpF(activity), 1f)
                        setPadding(0, 6.dp(activity), 0, 0)
                    },
                )
            },
        )

        // ④ 系统接入与工具
        container.addView(
            sectionCard(activity, title = "系统接入与工具") {
                addView(
                    navListRow(
                        iconRes = R.drawable.ic_settings_voice,
                        iconColor = Palette.ACCENT,
                        title = "系统「文字转语音」设置",
                        subtitle = "进入系统设置选用「书声」，直接试听或设为默认引擎",
                        onClick = { openSystemTtsSettings(activity) },
                    ),
                )
                addView(dividerView(activity, 4))
                addView(
                    navListRow(
                        iconRes = R.drawable.ic_monitor_heart,
                        iconColor = Palette.CLOUD,
                        title = "运行诊断与日志",
                        subtitle = "系统通道对照测试、弱网回退记录与实时运行日志",
                        onClick = { activity.startActivity(Intent(activity, DiagnosticsActivity::class.java)) },
                    ),
                )
                addView(dividerView(activity, 4))
                addView(
                    navListRow(
                        iconRes = R.drawable.ic_gavel,
                        iconColor = Palette.TEXT_DIM,
                        title = "在线朗读免责声明",
                        subtitle = "查看服务边界、密钥责任与隐私条款全文",
                        onClick = { activity.startActivity(Intent(activity, DisclaimerActivity::class.java)) },
                    ),
                )
            },
        )

        // ⑤ 关于书声
        val versionName = runCatching {
            activity.packageManager.getPackageInfo(activity.packageName, 0).versionName
        }.getOrNull().orEmpty().ifEmpty { "1.2.1" }
        container.addView(
            sectionCard(activity, title = "关于书声") {
                addView(keyValueRow(activity, "应用名称", "书声（ebook2tts）"))
                addView(keyValueRow(activity, "版本", "v$versionName（纯原生 Kotlin · 在线 + 系统兜底）"))
                addView(keyValueRow(activity, "作者 / 许可", "Kermond · MIT"))
            },
        )
    }

    private fun applyManualTimeout(raw: String) {
        val sec = raw.trim().replace(',', '.').toDoubleOrNull()
        if (sec == null || !sec.isFinite() || sec < 2.0 || sec > 30.0) {
            toast(activity, "请输入 2 到 30 之间的秒数（支持小数，如 2.5）")
            return
        }
        val ms = (sec * 1000.0).roundToInt().coerceIn(OnlineSettings.MIN_ONLINE_TIMEOUT_MS, OnlineSettings.MAX_ONLINE_TIMEOUT_MS)
        ConfigStore.setOnlineTimeoutMs(ms)
        lastSyncedTimeoutMs = ms
        timeoutDraftText = OnlineSettings.formatTimeoutSeconds(ms)
        ConfigStore.notifyChanged("timeout_manual")
        toast(activity, "弱网超时阈值已设为 $timeoutDraftText 秒")
        render()
    }

    private fun navListRow(
        iconRes: Int,
        iconColor: Int,
        title: String,
        subtitle: String,
        onClick: () -> Unit,
    ): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, 8.dp(activity), 0, 8.dp(activity))
        setOnClickListener { onClick() }

        addView(
            tintedIcon(activity, iconRes, iconColor, 20),
            LinearLayout.LayoutParams(20.dp(activity), 20.dp(activity)).apply { marginEnd = 12.dp(activity) },
        )
        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        col.addView(
            TextView(activity).apply {
                text = title
                setTextColor(Palette.TEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            },
        )
        col.addView(
            TextView(activity).apply {
                text = subtitle
                setTextColor(Palette.TEXT_DIM)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(0, 2.dp(activity), 0, 0)
            },
        )
        addView(col)
        addView(tintedIcon(activity, R.drawable.ic_chevron_right, Palette.TEXT_DIM, 18))
    }
}
