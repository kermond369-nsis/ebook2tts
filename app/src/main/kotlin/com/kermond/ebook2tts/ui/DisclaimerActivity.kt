package com.kermond.ebook2tts.ui

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.kermond.ebook2tts.R

/**
 * 免责声明全文页。
 */
class DisclaimerActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Palette.BG)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Palette.BG)
            setPadding(8.dp(this@DisclaimerActivity), 8.dp(this@DisclaimerActivity), 16.dp(this@DisclaimerActivity), 8.dp(this@DisclaimerActivity))
        }
        applySystemInsets(topBar, padTop = true)
        topBar.addView(
            LinearLayout(this).apply {
                setPadding(8.dp(this@DisclaimerActivity), 8.dp(this@DisclaimerActivity), 10.dp(this@DisclaimerActivity), 8.dp(this@DisclaimerActivity))
                addView(tintedIcon(this@DisclaimerActivity, R.drawable.ic_back, Palette.TEXT, 22))
                setOnClickListener { finish() }
            },
        )
        topBar.addView(
            TextView(this).apply {
                text = "在线朗读免责声明"
                setTextColor(Palette.TEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                setTypeface(null, Typeface.BOLD)
            },
        )
        root.addView(topBar)
        root.addView(dividerView(this, 0))

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp(this@DisclaimerActivity), 12.dp(this@DisclaimerActivity), 16.dp(this@DisclaimerActivity), 28.dp(this@DisclaimerActivity))
            addView(renderLegalMarkdown(this@DisclaimerActivity, LegalTexts.disclaimerFullText))
        }
        val scroll = ScrollView(this).apply { addView(content) }
        applySystemInsets(scroll, padBottom = true)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
    }
}
