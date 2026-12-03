package com.kermond.ebook2tts.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.kermond.ebook2tts.R
import com.kermond.ebook2tts.core.OnlineSettings
import com.kermond.ebook2tts.engine.ConfigStore
import com.kermond.ebook2tts.engine.OnlineUiState
import com.kermond.ebook2tts.engine.RuntimeLog
import com.kermond.ebook2tts.engine.SystemTtsDiscovery
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 诊断与日志页：展示在线引擎状态、系统 TTS 兜底记录、最近性能数据与持久化运行日志。
 */
class DiagnosticsActivity : Activity() {

    private lateinit var container: LinearLayout
    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss", Locale.ROOT)

    private val logListener: () -> Unit = {
        runOnUiThread {
            if (!isFinishing && !isDestroyed) render()
        }
    }

    private val configListener: (String) -> Unit = { _ ->
        runOnUiThread {
            if (!isFinishing && !isDestroyed) render()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RuntimeLog.init(this)
        ConfigStore.init(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Palette.BG)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Palette.BG)
            setPadding(8.dp(this@DiagnosticsActivity), 8.dp(this@DiagnosticsActivity), 16.dp(this@DiagnosticsActivity), 8.dp(this@DiagnosticsActivity))
        }
        applySystemInsets(topBar, padTop = true)
        topBar.addView(
            LinearLayout(this).apply {
                setPadding(8.dp(this@DiagnosticsActivity), 8.dp(this@DiagnosticsActivity), 10.dp(this@DiagnosticsActivity), 8.dp(this@DiagnosticsActivity))
                addView(tintedIcon(this@DiagnosticsActivity, R.drawable.ic_back, Palette.TEXT, 22))
                setOnClickListener { finish() }
            },
        )
        topBar.addView(
            TextView(this).apply {
                text = "诊断与日志"
                setTextColor(Palette.TEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                setTypeface(null, Typeface.BOLD)
            },
        )
        root.addView(topBar)
        root.addView(dividerView(this, 0))

        container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp(this@DiagnosticsActivity), 12.dp(this@DiagnosticsActivity), 16.dp(this@DiagnosticsActivity), 28.dp(this@DiagnosticsActivity))
        }
        val scroll = ScrollView(this).apply { addView(container) }
        applySystemInsets(scroll, padBottom = true)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
        RuntimeLog.addListener(logListener)
        ConfigStore.addListener(configListener)
        render()
    }

    override fun onDestroy() {
        RuntimeLog.removeListener(logListener)
        ConfigStore.removeListener(configListener)
        super.onDestroy()
    }

    private fun render() {
        container.removeAllViews()
        val uiState = ConfigStore.resolvedOnlineUiState()
        val kind = ConfigStore.onlineProviderKind()
        val stateLabel = when (uiState) {
            OnlineUiState.READY -> "已就绪"
            OnlineUiState.NO_KEY -> "待填密钥"
            OnlineUiState.ERROR -> "异常"
            OnlineUiState.OFF -> "未开启"
        }
        val voice = ConfigStore.onlineVoice().ifBlank { "默认" }
        val timeoutStr = OnlineSettings.formatTimeoutSeconds(ConfigStore.onlineTimeoutMs())
        val (fbPkg, fbLabel) = SystemTtsDiscovery.resolvePreferredLabel(this)
        val hasFb = fbPkg.isNotEmpty()
        val lastOnlineErr = ConfigStore.onlineLastError()
        val lastFbReason = ConfigStore.lastFallbackReason()
        val lastFbEngine = ConfigStore.lastFallbackEngine()
        val lastFbAt = ConfigStore.lastFallbackAt()
        val perf = ConfigStore.lastPerf()
        val logs = RuntimeLog.recent()

        // 1. 运行概览
        container.addView(
            sectionCard(
                this,
                title = "运行概览",
                trailing = statusChip(this, "在线 + 系统兜底", Palette.CLOUD),
            ) {
                addView(
                    keyValueRow(
                        this@DiagnosticsActivity,
                        label = "在线状态",
                        value = "$stateLabel（${kind.id}）",
                        valueColor = if (uiState == OnlineUiState.READY) Palette.ACCENT else Palette.TEXT_DIM,
                    ),
                )
                addView(
                    keyValueRow(
                        this@DiagnosticsActivity,
                        label = "默认音色 / 超时",
                        value = "$voice · $timeoutStr 秒",
                    ),
                )
                addView(
                    keyValueRow(
                        this@DiagnosticsActivity,
                        label = "兜底系统引擎",
                        value = fbLabel,
                        valueColor = if (hasFb) Palette.ACCENT else Palette.DANGER,
                    ),
                )
                if (lastOnlineErr.isNotEmpty()) {
                    addView(
                        keyValueRow(
                            this@DiagnosticsActivity,
                            label = "最近在线错误",
                            value = lastOnlineErr,
                            valueColor = Palette.DANGER,
                        ),
                    )
                }
                if (lastFbReason.isNotEmpty()) {
                    addView(
                        keyValueRow(
                            this@DiagnosticsActivity,
                            label = "最近回退记录",
                            value = "$lastFbEngine（$lastFbReason · ${formatTime(lastFbAt)}）",
                            valueColor = Palette.HYBRID,
                        ),
                    )
                }
            },
        )

        // 2. 系统 TTS 试听与通道验证
        container.addView(
            sectionCard(
                this,
                title = "系统 TTS 试听与通道验证",
                subtitle = "试听已整合到 Android 原生系统「文字转语音」设置页面，与微信读书、Legado 等外部阅读器走完全相同的系统通道。",
            ) {
                addView(
                    primaryButton(
                        this@DiagnosticsActivity,
                        label = "打开系统「文字转语音」试听",
                        iconRes = R.drawable.ic_settings_voice,
                    ) { openSystemTtsSettings(this@DiagnosticsActivity) },
                )
            },
        )

        // 3. 最近一次朗读性能数据
        container.addView(
            sectionCard(
                this,
                title = "最近一次朗读性能数据",
                trailing = if (perf == null) {
                    null
                } else {
                    smallTextButton(this, "清零", Palette.ACCENT) {
                        ConfigStore.resetPerfCounters()
                        RuntimeLog.i("Diagnostics", "perf counters cleared")
                    }
                },
            ) {
                if (perf == null) {
                    addView(
                        TextView(this@DiagnosticsActivity).apply {
                            text = "暂无合成记录。在系统 TTS 设置试听或使用阅读软件朗读后自动记录。"
                            setTextColor(Palette.TEXT_DIM)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                            setLineSpacing(4.dpF(this@DiagnosticsActivity), 1f)
                        },
                    )
                } else {
                    val backendLabel = when (perf.backend) {
                        "online" -> "在线引擎"
                        "system_tts" -> "系统 TTS 兜底"
                        "online+system_tts" -> "在线 + 系统 TTS 兜底"
                        else -> "--"
                    }
                    addView(keyValueRow(this@DiagnosticsActivity, "实际走线", backendLabel))
                    addView(
                        keyValueRow(
                            this@DiagnosticsActivity,
                            "首块出声 (TTFB)",
                            "${perf.firstChunkMs} ms",
                            Palette.ACCENT,
                        ),
                    )
                    addView(
                        keyValueRow(
                            this@DiagnosticsActivity,
                            "总耗时",
                            String.format(Locale.US, "%.2f 秒", perf.totalMs / 1000.0),
                        ),
                    )
                    addView(keyValueRow(this@DiagnosticsActivity, "丢块数", "${perf.droppedChunks}"))
                    addView(keyValueRow(this@DiagnosticsActivity, "记录时间", formatTime(perf.perfAt)))
                }
            },
        )

        // 4. 运行日志（最新在上方，持久落盘 + 实时刷新）
        val logActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(
                smallTextButton(this@DiagnosticsActivity, "清空", Palette.TEXT_DIM, enabled = logs.isNotEmpty()) {
                    RuntimeLog.clear()
                    toast(this@DiagnosticsActivity, "日志已清空")
                },
            )
            addView(
                smallTextButton(this@DiagnosticsActivity, "复制", Palette.ACCENT, enabled = logs.isNotEmpty()) {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("ebook2tts_logs", logs.asReversed().joinToString("\n")))
                    toast(this@DiagnosticsActivity, "日志已复制到剪贴板")
                },
            )
        }
        container.addView(
            sectionCard(
                this,
                title = "运行日志",
                subtitle = "最近 ${logs.size} 条（最新在上方，异常与合成轨迹自动持久化保存）。",
                trailing = logActions,
            ) {
                if (logs.isEmpty()) {
                    addView(
                        TextView(this@DiagnosticsActivity).apply {
                            text = "暂无日志。"
                            setTextColor(Palette.TEXT_DIM)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        },
                    )
                } else {
                    addView(
                        TextView(this@DiagnosticsActivity).apply {
                            text = logs.asReversed().take(120).joinToString("\n")
                            setTextColor(Palette.TEXT)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                            typeface = Typeface.MONOSPACE
                            setLineSpacing(4.dpF(this@DiagnosticsActivity), 1f)
                            setTextIsSelectable(true)
                        },
                    )
                }
            },
        )

        container.addView(
            primaryButton(this, "刷新诊断", R.drawable.ic_refresh) {
                render()
                toast(this, "诊断状态已刷新")
            },
        )
    }

    private fun formatTime(ms: Long): String {
        if (ms <= 0L) return "--"
        return synchronized(timeFormat) { timeFormat.format(Date(ms)) }
    }
}
