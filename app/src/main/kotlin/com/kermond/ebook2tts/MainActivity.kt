package com.kermond.ebook2tts

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.kermond.ebook2tts.engine.ConfigStore
import com.kermond.ebook2tts.engine.OnlineUiState
import com.kermond.ebook2tts.ui.DiagnosticsActivity
import com.kermond.ebook2tts.ui.HomeTab
import com.kermond.ebook2tts.ui.OnlineTab
import com.kermond.ebook2tts.ui.Palette
import com.kermond.ebook2tts.ui.SettingsTab
import com.kermond.ebook2tts.ui.applySystemInsets
import com.kermond.ebook2tts.ui.dividerView
import com.kermond.ebook2tts.ui.dp
import com.kermond.ebook2tts.ui.roundedBg
import com.kermond.ebook2tts.ui.statusChip
import com.kermond.ebook2tts.ui.tintedIcon

/**
 * 书声主界面：纯原生 Kotlin 三页结构（首页 / 在线 / 设置）+ 顶部状态与诊断入口。
 */
class MainActivity : Activity() {

    private var selectedTab = 0
    private lateinit var homeTab: HomeTab
    private lateinit var onlineTab: OnlineTab
    private lateinit var settingsTab: SettingsTab

    private lateinit var statusChipHolder: FrameLayout
    private lateinit var tabContainers: List<View>
    private lateinit var navButtons: List<Triple<LinearLayout, ImageView, TextView>>

    private val configListener: (String) -> Unit = { _ ->
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                refreshHeaderChip()
                when (selectedTab) {
                    0 -> homeTab.render()
                    1 -> onlineTab.refreshStatusOnly()
                    2 -> settingsTab.refreshIfIdle()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ConfigStore.init(this)
        selectedTab = savedInstanceState?.getInt(KEY_TAB, 0)?.coerceIn(0, 2) ?: 0

        homeTab = HomeTab(this, onNavigateTab = ::switchTab)
        onlineTab = OnlineTab(this)
        settingsTab = SettingsTab(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Palette.BG)
        }

        // Top AppBar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Palette.BG)
            setPadding(16.dp(this@MainActivity), 10.dp(this@MainActivity), 10.dp(this@MainActivity), 10.dp(this@MainActivity))
        }
        applySystemInsets(topBar, padTop = true)

        val logoBadge = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = roundedBg(this@MainActivity, Palette.ACCENT, radiusDp = 8f)
            addView(tintedIcon(this@MainActivity, R.drawable.ic_book, Palette.ON_ACCENT, 17))
        }
        topBar.addView(logoBadge, LinearLayout.LayoutParams(28.dp(this), 28.dp(this)).apply { marginEnd = 9.dp(this@MainActivity) })
        topBar.addView(
            TextView(this).apply {
                text = "书声"
                setTextColor(Palette.TEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                setTypeface(null, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )

        statusChipHolder = FrameLayout(this)
        topBar.addView(statusChipHolder)

        val diagBtn = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(10.dp(this@MainActivity), 8.dp(this@MainActivity), 10.dp(this@MainActivity), 8.dp(this@MainActivity))
            contentDescription = "运行诊断与日志"
            addView(tintedIcon(this@MainActivity, R.drawable.ic_monitor_heart, Palette.TEXT, 21))
            setOnClickListener {
                startActivity(Intent(this@MainActivity, DiagnosticsActivity::class.java))
            }
        }
        topBar.addView(diagBtn)
        root.addView(topBar)

        // Content Stack
        val contentHost = FrameLayout(this)
        tabContainers = listOf(homeTab.rootView(), onlineTab.rootView(), settingsTab.rootView())
        for (v in tabContainers) {
            contentHost.addView(
                v,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        root.addView(contentHost, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        // Bottom Navigation
        val bottomWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Palette.SURFACE)
        }
        bottomWrapper.addView(dividerView(this, 0))
        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(4.dp(this@MainActivity), 6.dp(this@MainActivity), 4.dp(this@MainActivity), 6.dp(this@MainActivity))
        }
        val items = listOf(
            R.drawable.ic_home to "首页",
            R.drawable.ic_cloud to "在线",
            R.drawable.ic_tune to "设置",
        )
        navButtons = items.mapIndexed { idx, (iconRes, title) ->
            val icon = ImageView(this).apply {
                setImageResource(iconRes)
            }
            val label = TextView(this).apply {
                text = title
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setPadding(0, 3.dp(this@MainActivity), 0, 0)
            }
            val btn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(6.dp(this@MainActivity), 6.dp(this@MainActivity), 6.dp(this@MainActivity), 4.dp(this@MainActivity))
                addView(icon, LinearLayout.LayoutParams(22.dp(this@MainActivity), 22.dp(this@MainActivity)))
                addView(label)
                setOnClickListener { switchTab(idx) }
            }
            navRow.addView(btn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            Triple(btn, icon, label)
        }
        bottomWrapper.addView(navRow)
        applySystemInsets(bottomWrapper, padBottom = true)
        root.addView(bottomWrapper)

        setContentView(root)
        ConfigStore.addListener(configListener)
        homeTab.render()
        onlineTab.render()
        settingsTab.render()
        switchTab(selectedTab)
        refreshHeaderChip()
    }

    override fun onResume() {
        super.onResume()
        refreshHeaderChip()
        when (selectedTab) {
            0 -> homeTab.render()
            2 -> settingsTab.refreshIfIdle()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(KEY_TAB, selectedTab)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        ConfigStore.removeListener(configListener)
        super.onDestroy()
    }

    private fun switchTab(index: Int) {
        selectedTab = index.coerceIn(0, 2)
        tabContainers.forEachIndexed { idx, view ->
            view.visibility = if (idx == selectedTab) View.VISIBLE else View.GONE
        }
        navButtons.forEachIndexed { idx, (btn, icon, label) ->
            val active = idx == selectedTab
            val color = if (active) Palette.ACCENT else Palette.TEXT_DIM
            icon.setColorFilter(color)
            label.setTextColor(color)
            label.setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
            btn.background = if (active) {
                roundedBg(this, Palette.alpha(Palette.ACCENT, 0.14f), radiusDp = 12f)
            } else {
                null
            }
        }
        when (selectedTab) {
            0 -> homeTab.render()
            1 -> onlineTab.render()
            2 -> settingsTab.render()
        }
    }

    private fun refreshHeaderChip() {
        val (label, color) = when (ConfigStore.resolvedOnlineUiState()) {
            OnlineUiState.READY -> "在线就绪" to Palette.ACCENT
            OnlineUiState.ERROR -> "在线异常" to Palette.DANGER
            OnlineUiState.NO_KEY -> "待填密钥" to Palette.HYBRID
            OnlineUiState.OFF -> "系统兜底" to Palette.CLOUD
        }
        statusChipHolder.removeAllViews()
        statusChipHolder.addView(statusChip(this, label, color))
    }

    companion object {
        private const val KEY_TAB = "selected_tab"
    }
}
