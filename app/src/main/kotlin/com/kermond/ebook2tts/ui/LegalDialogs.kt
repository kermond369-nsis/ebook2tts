package com.kermond.ebook2tts.ui

import android.animation.ObjectAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.kermond.ebook2tts.R

/**
 * 极简 Markdown 法律文档渲染器（支持 # / ## / ### / 引用 / 列表 / 表格 / **加粗**）。
 */
fun renderLegalMarkdown(ctx: Context, markdown: String): LinearLayout {
    val root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    val lines = markdown.split('\n')
    var i = 0
    while (i < lines.lengthCompat) {
        val trimmed = lines[i].trimEnd().trim()
        if (trimmed.isEmpty()) {
            root.addView(View(ctx), LinearLayout.LayoutParams(1, 8.dp(ctx)))
            i++
            continue
        }
        if (trimmed.startsWith('|')) {
            val tableRows = ArrayList<String>()
            while (i < lines.size && lines[i].trim().startsWith('|')) {
                tableRows.add(lines[i].trim())
                i++
            }
            root.addView(renderTable(ctx, tableRows))
            continue
        }
        when {
            trimmed.startsWith("### ") -> root.addView(headingView(ctx, trimmed.substring(4), 14f))
            trimmed.startsWith("## ") -> root.addView(headingView(ctx, trimmed.substring(3), 15.5f))
            trimmed.startsWith("# ") -> root.addView(headingView(ctx, trimmed.substring(2), 17.5f))
            trimmed.startsWith("> ") -> root.addView(quoteView(ctx, trimmed.substring(2)))
            trimmed.startsWith("- ") -> root.addView(bulletView(ctx, trimmed.substring(2)))
            NUMBERED_REGEX.containsMatchIn(trimmed) -> root.addView(numberedView(ctx, trimmed))
            else -> root.addView(paragraphView(ctx, trimmed))
        }
        i++
    }
    return root
}

private val List<String>.lengthCompat: Int get() = size
private val NUMBERED_REGEX = Regex("""^\d+\.\s""")

private fun inlineBold(raw: String): CharSequence {
    val sb = SpannableStringBuilder()
    var pos = 0
    while (pos < raw.length) {
        val open = raw.indexOf("**", pos)
        if (open < 0) {
            sb.append(raw.substring(pos))
            break
        }
        val close = raw.indexOf("**", open + 2)
        if (close < 0) {
            sb.append(raw.substring(pos))
            break
        }
        if (open > pos) sb.append(raw.substring(pos, open))
        val start = sb.length
        sb.append(raw.substring(open + 2, close))
        sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        pos = close + 2
    }
    return sb
}

private fun headingView(ctx: Context, text: String, sp: Float): TextView = TextView(ctx).apply {
    this.text = text
    setTextColor(Palette.ACCENT)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
    setTypeface(null, Typeface.BOLD)
    setPadding(0, 12.dp(ctx), 0, 6.dp(ctx))
}

private fun paragraphView(ctx: Context, text: String): TextView = TextView(ctx).apply {
    this.text = inlineBold(text)
    setTextColor(Palette.TEXT)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
    setLineSpacing(4.dpF(ctx), 1f)
    setPadding(0, 0, 0, 6.dp(ctx))
}

private fun quoteView(ctx: Context, text: String): LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.HORIZONTAL
    background = roundedBg(ctx, Palette.BG, radiusDp = 8f)
    setPadding(10.dp(ctx), 8.dp(ctx), 10.dp(ctx), 8.dp(ctx))
    layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { bottomMargin = 8.dp(ctx) }
    addView(
        View(ctx).apply { setBackgroundColor(Palette.ACCENT) },
        LinearLayout.LayoutParams(3.dp(ctx), LinearLayout.LayoutParams.MATCH_PARENT).apply { marginEnd = 8.dp(ctx) },
    )
    addView(
        TextView(ctx).apply {
            this.text = inlineBold(text)
            setTextColor(Palette.TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setLineSpacing(4.dpF(ctx), 1f)
        },
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
    )
}

private fun bulletView(ctx: Context, text: String): LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.HORIZONTAL
    setPadding(4.dp(ctx), 0, 0, 4.dp(ctx))
    addView(
        TextView(ctx).apply {
            this.text = "·"
            setTextColor(Palette.TEXT_DIM)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(null, Typeface.BOLD)
        },
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginEnd = 6.dp(ctx)
        },
    )
    addView(
        TextView(ctx).apply {
            this.text = inlineBold(text)
            setTextColor(Palette.TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setLineSpacing(4.dpF(ctx), 1f)
        },
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
    )
}

private fun numberedView(ctx: Context, raw: String): LinearLayout {
    val dot = raw.indexOf('.')
    val num = if (dot > 0) raw.substring(0, dot + 1) else ""
    val body = if (dot > 0) raw.substring(dot + 1).trimStart() else raw
    return LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(4.dp(ctx), 0, 0, 4.dp(ctx))
        addView(
            TextView(ctx).apply {
                text = num
                setTextColor(Palette.ACCENT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setTypeface(null, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = 6.dp(ctx)
            },
        )
        addView(
            TextView(ctx).apply {
                text = inlineBold(body)
                setTextColor(Palette.TEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setLineSpacing(4.dpF(ctx), 1f)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
    }
}

private fun renderTable(ctx: Context, rows: List<String>): LinearLayout {
    val box = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = roundedBg(ctx, Palette.BG, radiusDp = 8f, strokeColor = Palette.DIVIDER)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = 4.dp(ctx); bottomMargin = 8.dp(ctx) }
    }
    var rowIdx = 0
    for (line in rows) {
        val cells = line.trim('|').split('|').map { it.trim() }
        if (cells.all { it.all { ch -> ch == '-' || ch == ':' || ch == ' ' } }) continue
        val isHeader = rowIdx == 0
        rowIdx++
        val rowView = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            if (isHeader) setBackgroundColor(Palette.SURFACE_ALT)
        }
        for (cell in cells) {
            rowView.addView(
                TextView(ctx).apply {
                    text = inlineBold(cell)
                    setTextColor(if (isHeader) Palette.ACCENT else Palette.TEXT)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTypeface(null, if (isHeader) Typeface.BOLD else Typeface.NORMAL)
                    setPadding(8.dp(ctx), 6.dp(ctx), 8.dp(ctx), 6.dp(ctx))
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
        }
        box.addView(rowView)
        box.addView(dividerView(ctx, 0))
    }
    return box
}

/** 开启在线朗读单独同意弹窗（个保法第二十三条） */
fun showOnlineConsentDialog(activity: Activity, onResult: (Boolean) -> Unit) {
    val container = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(20.dp(activity), 14.dp(activity), 20.dp(activity), 8.dp(activity))
    }
    container.addView(
        TextView(activity).apply {
            text = LegalTexts.onlineConsentIntro
            setTextColor(Palette.TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setLineSpacing(4.dpF(activity), 1f)
        },
    )
    val check = CheckBox(activity).apply {
        text = LegalTexts.onlineConsentSentence
        setTextColor(Palette.TEXT)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        setPadding(4.dp(activity), 10.dp(activity), 0, 4.dp(activity))
    }
    container.addView(check)

    val dialog = AlertDialog.Builder(activity)
        .setTitle("开启在线朗读前请确认")
        .setView(container)
        .setCancelable(false)
        .setNegativeButton("取消") { d, _ ->
            d.dismiss()
            onResult(false)
        }
        .setPositiveButton("同意并开启") { d, _ ->
            d.dismiss()
            onResult(true)
        }
        .create()

    dialog.setCanceledOnTouchOutside(false)
    dialog.setOnShowListener {
        val posBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        posBtn.isEnabled = check.isChecked
        check.setOnCheckedChangeListener { _, checked ->
            posBtn.isEnabled = checked
        }
    }
    dialog.show()
}

/**
 * Token Plan 风险确认弹窗（必须滑动到条款最底部并勾选后方可同意）。
 */
fun showTokenPlanRiskDialog(activity: Activity, onResult: (Boolean) -> Unit) {
    var reachedBottom = false

    val root = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(Palette.SURFACE)
    }

    val header = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(16.dp(activity), 14.dp(activity), 16.dp(activity), 12.dp(activity))
    }
    header.addView(
        tintedIcon(activity, R.drawable.ic_warning, Palette.DANGER, 20),
        LinearLayout.LayoutParams(20.dp(activity), 20.dp(activity)).apply { marginEnd = 8.dp(activity) },
    )
    header.addView(
        TextView(activity).apply {
            text = "Token Plan 合规风险确认"
            setTextColor(Palette.TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(null, Typeface.BOLD)
        },
    )
    root.addView(header)
    root.addView(dividerView(activity, 0))

    val content = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(16.dp(activity), 12.dp(activity), 16.dp(activity), 24.dp(activity))
    }
    for (line in LegalTexts.tokenPlanPunchLines) {
        content.addView(
            TextView(activity).apply {
                text = line
                setTextColor(Palette.TEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 19.5f)
                setTypeface(null, Typeface.BOLD)
                setLineSpacing(4.dpF(activity), 1f)
                setPadding(0, 0, 0, 12.dp(activity))
            },
        )
    }
    content.addView(dividerView(activity, 8))
    content.addView(renderLegalMarkdown(activity, LegalTexts.tokenPlanClauses))

    val scroll = ScrollView(activity).apply {
        addView(content)
    }
    val maxScrollH = (activity.resources.displayMetrics.heightPixels * 0.52f).toInt()
    root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, maxScrollH))
    root.addView(dividerView(activity, 0))

    val footer = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(16.dp(activity), 10.dp(activity), 16.dp(activity), 12.dp(activity))
    }
    val scrollHint = TextView(activity).apply {
        text = "请滑动阅读至底部"
        setTextColor(Palette.HYBRID)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        setTypeface(null, Typeface.BOLD)
        setPadding(0, 0, 0, 8.dp(activity))
    }
    val confirmCheck = CheckBox(activity).apply {
        text = LegalTexts.tokenPlanConfirmSentence
        setTextColor(Palette.TEXT)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        visibility = View.GONE
        isEnabled = false
    }
    footer.addView(scrollHint)
    footer.addView(confirmCheck)

    val dialog = AlertDialog.Builder(activity)
        .setView(root)
        .setCancelable(false)
        .setNegativeButton("取消") { d, _ ->
            d.dismiss()
            onResult(false)
        }
        .setPositiveButton("同意并继续", null)
        .create()

    footer.let { root.addView(it) }
    dialog.setCanceledOnTouchOutside(false)
    dialog.setOnShowListener {
        val posBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        fun updateConfirmBtn() {
            val ready = reachedBottom && confirmCheck.isChecked
            posBtn.alpha = if (ready) 1f else 0.4f
        }
        fun checkAtBottom() {
            if (reachedBottom) return
            val child = scroll.getChildAt(0) ?: return
            if (child.bottom <= scroll.height + scroll.scrollY + 24.dp(activity)) {
                reachedBottom = true
                scrollHint.visibility = View.GONE
                confirmCheck.visibility = View.VISIBLE
                confirmCheck.isEnabled = true
                updateConfirmBtn()
            }
        }
        scroll.viewTreeObserver.addOnScrollChangedListener { checkAtBottom() }
        scroll.post { checkAtBottom() }
        confirmCheck.setOnCheckedChangeListener { _, _ -> updateConfirmBtn() }
        updateConfirmBtn()

        posBtn.setOnClickListener {
            if (!reachedBottom || !confirmCheck.isChecked) {
                ObjectAnimator.ofFloat(scrollHint, "translationX", 0f, -12f, 12f, -8f, 8f, 0f)
                    .setDuration(360)
                    .start()
                toast(activity, if (!reachedBottom) "请先滑动阅读风险说明至底部" else "请勾选确认后再继续")
            } else {
                dialog.dismiss()
                onResult(true)
            }
        }
    }
    dialog.show()
}
