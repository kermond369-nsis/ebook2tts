package com.kermond.ebook2tts.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.kermond.ebook2tts.R

/**
 * 深邃墨夜（Ink-Night）原生界面组件工具集：纯 Android Framework View，零第三方 UI 依赖。
 */
object Palette {
    const val BG: Int = 0xFF0B1017.toInt()
    const val SURFACE: Int = 0xFF131B26.toInt()
    const val SURFACE_ALT: Int = 0xFF1B2636.toInt()
    const val DIVIDER: Int = 0xFF243247.toInt()

    const val ACCENT: Int = 0xFF3DD6A3.toInt()
    const val ON_ACCENT: Int = 0xFF062019.toInt()

    const val CLOUD: Int = 0xFF6CA8FF.toInt()
    const val HYBRID: Int = 0xFFF5B74F.toInt()
    const val DANGER: Int = 0xFFF06A6A.toInt()

    const val TEXT: Int = 0xFFF3F5F8.toInt()
    const val TEXT_DIM: Int = 0xFF8D9BB0.toInt()

    fun alpha(color: Int, fraction: Float): Int {
        val a = (fraction.coerceIn(0f, 1f) * 255f).toInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}

fun Int.dp(ctx: Context): Int =
    (this * ctx.resources.displayMetrics.density + 0.5f).toInt()

fun Int.dpF(ctx: Context): Float =
    this * ctx.resources.displayMetrics.density

fun Float.dpF(ctx: Context): Float =
    this * ctx.resources.displayMetrics.density

fun roundedBg(
    ctx: Context,
    fillColor: Int,
    radiusDp: Float = 14f,
    strokeColor: Int? = null,
    strokeWidthDp: Float = 1f,
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    cornerRadius = radiusDp.dpF(ctx)
    setColor(fillColor)
    if (strokeColor != null) {
        setStroke(strokeWidthDp.dpF(ctx).toInt().coerceAtLeast(1), strokeColor)
    }
}

fun tintedIcon(ctx: Context, resId: Int, color: Int, sizeDp: Int = 18): ImageView =
    ImageView(ctx).apply {
        setImageResource(resId)
        setColorFilter(color)
        val px = sizeDp.dp(ctx)
        layoutParams = LinearLayout.LayoutParams(px, px)
    }

fun dividerView(ctx: Context, vMarginDp: Int = 10): View = View(ctx).apply {
    setBackgroundColor(Palette.DIVIDER)
    layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        1.dp(ctx).coerceAtLeast(1),
    ).apply {
        topMargin = vMarginDp.dp(ctx)
        bottomMargin = vMarginDp.dp(ctx)
    }
}

fun toast(ctx: Context, msg: String) {
    Toast.makeText(ctx.applicationContext, msg, Toast.LENGTH_SHORT).show()
}

fun applySystemInsets(
    view: View,
    padTop: Boolean = false,
    padBottom: Boolean = false,
) {
    val origL = view.paddingLeft
    val origT = view.paddingTop
    val origR = view.paddingRight
    val origB = view.paddingBottom
    view.setOnApplyWindowInsetsListener { v, insets ->
        val (top, bottom) = if (Build.VERSION.SDK_INT >= 30) {
            val sys = insets.getInsets(
                android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.ime(),
            )
            sys.top to sys.bottom
        } else {
            @Suppress("DEPRECATION")
            insets.systemWindowInsetTop to insets.systemWindowInsetBottom
        }
        v.setPadding(
            origL,
            origT + if (padTop) top else 0,
            origR,
            origB + if (padBottom) bottom else 0,
        )
        insets
    }
    view.requestApplyInsets()
}

fun statusChip(
    ctx: Context,
    label: String,
    color: Int = Palette.ACCENT,
    iconRes: Int? = null,
): LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    setPadding(10.dp(ctx), 4.dp(ctx), 10.dp(ctx), 4.dp(ctx))
    background = roundedBg(
        ctx,
        fillColor = Palette.alpha(color, 0.14f),
        radiusDp = 20f,
        strokeColor = Palette.alpha(color, 0.45f),
    )
    if (iconRes != null) {
        addView(
            tintedIcon(ctx, iconRes, color, 13),
            LinearLayout.LayoutParams(13.dp(ctx), 13.dp(ctx)).apply {
                marginEnd = 4.dp(ctx)
            },
        )
    }
    addView(
        TextView(ctx).apply {
            text = label
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
        },
    )
}

fun sectionCard(
    ctx: Context,
    title: String? = null,
    subtitle: String? = null,
    trailing: View? = null,
    fillColor: Int = Palette.SURFACE,
    borderColor: Int = Palette.DIVIDER,
    buildBody: LinearLayout.() -> Unit,
): LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    background = roundedBg(ctx, fillColor, radiusDp = 18f, strokeColor = borderColor)
    setPadding(16.dp(ctx), 16.dp(ctx), 16.dp(ctx), 16.dp(ctx))
    layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { bottomMargin = 14.dp(ctx) }

    if (title != null || trailing != null) {
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = 12.dp(ctx) }
        }
        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        if (title != null) {
            titleCol.addView(
                TextView(ctx).apply {
                    text = title
                    setTextColor(Palette.TEXT)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                    setTypeface(null, Typeface.BOLD)
                },
            )
        }
        if (subtitle != null) {
            titleCol.addView(
                TextView(ctx).apply {
                    text = subtitle
                    setTextColor(Palette.TEXT_DIM)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setLineSpacing(3.dpF(ctx), 1f)
                    setPadding(0, 4.dp(ctx), 0, 0)
                },
            )
        }
        header.addView(titleCol)
        if (trailing != null) {
            header.addView(
                trailing,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { marginStart = 8.dp(ctx) },
            )
        }
        addView(header)
    }

    buildBody()
}

fun infoBanner(
    ctx: Context,
    title: String,
    body: String,
    color: Int = Palette.ACCENT,
    iconRes: Int = R.drawable.ic_warning,
    action: View? = null,
    bottomMarginDp: Int = 12,
): LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    background = roundedBg(
        ctx,
        fillColor = Palette.alpha(color, 0.08f),
        radiusDp = 14f,
        strokeColor = Palette.alpha(color, 0.40f),
    )
    setPadding(12.dp(ctx), 12.dp(ctx), 12.dp(ctx), 12.dp(ctx))
    layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { bottomMargin = bottomMarginDp.dp(ctx) }

    val topRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.TOP
    }
    topRow.addView(
        tintedIcon(ctx, iconRes, color, 18),
        LinearLayout.LayoutParams(18.dp(ctx), 18.dp(ctx)).apply {
            topMargin = 2.dp(ctx)
            marginEnd = 8.dp(ctx)
        },
    )
    val col = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }
    col.addView(
        TextView(ctx).apply {
            text = title
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTypeface(null, Typeface.BOLD)
        },
    )
    col.addView(
        TextView(ctx).apply {
            text = body
            setTextColor(Palette.TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setLineSpacing(3.dpF(ctx), 1f)
            setPadding(0, 3.dp(ctx), 0, 0)
        },
    )
    topRow.addView(col)
    addView(topRow)

    if (action != null) {
        addView(
            action,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = 8.dp(ctx) },
        )
    }
}

fun keyValueRow(
    ctx: Context,
    label: String,
    value: String,
    valueColor: Int = Palette.TEXT,
): LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.TOP
    setPadding(0, 4.dp(ctx), 0, 4.dp(ctx))

    addView(
        TextView(ctx).apply {
            text = label
            setTextColor(Palette.TEXT_DIM)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        },
        LinearLayout.LayoutParams(110.dp(ctx), LinearLayout.LayoutParams.WRAP_CONTENT),
    )
    addView(
        TextView(ctx).apply {
            text = value
            setTextColor(valueColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.END
            setLineSpacing(2.dpF(ctx), 1f)
        },
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
    )
}

fun primaryButton(
    ctx: Context,
    label: String,
    iconRes: Int? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
): LinearLayout = actionButton(
    ctx = ctx,
    label = label,
    bgColor = Palette.ACCENT,
    fgColor = Palette.ON_ACCENT,
    strokeColor = null,
    iconRes = iconRes,
    enabled = enabled,
    onClick = onClick,
)

fun secondaryButton(
    ctx: Context,
    label: String,
    iconRes: Int? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
): LinearLayout {
    val fg = if (danger) Palette.DANGER else Palette.TEXT
    val stroke = if (danger) Palette.alpha(Palette.DANGER, 0.55f) else Palette.DIVIDER
    return actionButton(
        ctx = ctx,
        label = label,
        bgColor = Palette.SURFACE_ALT,
        fgColor = fg,
        strokeColor = stroke,
        iconRes = iconRes,
        enabled = enabled,
        onClick = onClick,
    )
}

private fun actionButton(
    ctx: Context,
    label: String,
    bgColor: Int,
    fgColor: Int,
    strokeColor: Int?,
    iconRes: Int?,
    enabled: Boolean,
    onClick: () -> Unit,
): LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER
    minimumHeight = 46.dp(ctx)
    setPadding(12.dp(ctx), 10.dp(ctx), 12.dp(ctx), 10.dp(ctx))
    background = roundedBg(ctx, bgColor, radiusDp = 14f, strokeColor = strokeColor)
    isEnabled = enabled
    isClickable = enabled
    alpha = if (enabled) 1f else 0.42f
    if (enabled) {
        setOnClickListener { onClick() }
    }
    if (iconRes != null) {
        addView(
            tintedIcon(ctx, iconRes, fgColor, 18),
            LinearLayout.LayoutParams(18.dp(ctx), 18.dp(ctx)).apply { marginEnd = 6.dp(ctx) },
        )
    }
    addView(
        TextView(ctx).apply {
            text = label
            setTextColor(fgColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        },
    )
}

fun smallTextButton(
    ctx: Context,
    label: String,
    color: Int = Palette.ACCENT,
    enabled: Boolean = true,
    onClick: () -> Unit,
): TextView = TextView(ctx).apply {
    text = label
    setTextColor(if (enabled) color else Palette.TEXT_DIM)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
    setTypeface(null, Typeface.BOLD)
    setPadding(10.dp(ctx), 6.dp(ctx), 10.dp(ctx), 6.dp(ctx))
    isEnabled = enabled
    isClickable = enabled
    if (enabled) setOnClickListener { onClick() }
}

/** 自动折行流式布局（等效 Wrap） */
class WrapLayout(ctx: Context, private val hGapDp: Int = 8, private val vGapDp: Int = 8) : ViewGroup(ctx) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxW = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        val hGap = hGapDp.dp(context)
        val vGap = vGapDp.dp(context)
        var x = 0
        var y = 0
        var rowH = 0
        val childWSpec = MeasureSpec.makeMeasureSpec(maxW.coerceAtLeast(0), MeasureSpec.AT_MOST)
        val childHSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == GONE) continue
            c.measure(childWSpec, childHSpec)
            val cw = c.measuredWidth
            val ch = c.measuredHeight
            if (x > 0 && x + cw > maxW) {
                x = 0
                y += rowH + vGap
                rowH = 0
            }
            x += cw + hGap
            rowH = maxOf(rowH, ch)
        }
        val totalH = paddingTop + paddingBottom + y + rowH
        setMeasuredDimension(
            resolveSize(maxW + paddingLeft + paddingRight, widthMeasureSpec),
            resolveSize(totalH, heightMeasureSpec),
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxW = r - l - paddingLeft - paddingRight
        val hGap = hGapDp.dp(context)
        val vGap = vGapDp.dp(context)
        var x = paddingLeft
        var y = paddingTop
        var rowH = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == GONE) continue
            val cw = c.measuredWidth
            val ch = c.measuredHeight
            if (x > paddingLeft && (x - paddingLeft) + cw > maxW) {
                x = paddingLeft
                y += rowH + vGap
                rowH = 0
            }
            c.layout(x, y, x + cw, y + ch)
            x += cw + hGap
            rowH = maxOf(rowH, ch)
        }
    }
}

fun chipButton(
    ctx: Context,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit,
): TextView = TextView(ctx).apply {
    text = label
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
    setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
    setTextColor(if (selected) Palette.ACCENT else Palette.TEXT)
    setPadding(12.dp(ctx), 7.dp(ctx), 12.dp(ctx), 7.dp(ctx))
    background = roundedBg(
        ctx,
        fillColor = if (selected) Palette.alpha(Palette.ACCENT, 0.14f) else Palette.SURFACE_ALT,
        radiusDp = 10f,
        strokeColor = if (selected) Palette.ACCENT else Palette.DIVIDER,
    )
    setOnClickListener { onClick() }
}

fun segmentedBar(
    ctx: Context,
    segments: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
): LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.HORIZONTAL
    background = roundedBg(ctx, Palette.BG, radiusDp = 12f, strokeColor = Palette.DIVIDER)
    setPadding(3.dp(ctx), 3.dp(ctx), 3.dp(ctx), 3.dp(ctx))

    for ((id, label) in segments) {
        val active = id == selectedId
        addView(
            TextView(ctx).apply {
                text = label
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (active) Palette.ACCENT else Palette.TEXT_DIM)
                setPadding(6.dp(ctx), 9.dp(ctx), 6.dp(ctx), 9.dp(ctx))
                background = if (active) {
                    roundedBg(ctx, Palette.alpha(Palette.ACCENT, 0.16f), radiusDp = 9f)
                } else {
                    null
                }
                setOnClickListener { onSelect(id) }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
    }
}

fun radioOptionRow(
    ctx: Context,
    selected: Boolean,
    title: String,
    subtitle: String,
    badge: String? = null,
    danger: Boolean = false,
    onClick: () -> Unit,
): LinearLayout {
    val activeColor = if (danger) Palette.DANGER else Palette.ACCENT
    return LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(12.dp(ctx), 12.dp(ctx), 12.dp(ctx), 12.dp(ctx))
        background = roundedBg(
            ctx,
            fillColor = if (selected) Palette.alpha(activeColor, 0.08f) else Palette.BG,
            radiusDp = 14f,
            strokeColor = if (selected) activeColor else Palette.DIVIDER,
            strokeWidthDp = if (selected) 1.5f else 1f,
        )
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { bottomMargin = 8.dp(ctx) }
        setOnClickListener { onClick() }

        val dot = View(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (selected) activeColor else Color.TRANSPARENT)
                setStroke(2.dp(ctx), if (selected) activeColor else Palette.TEXT_DIM)
            }
        }
        addView(dot, LinearLayout.LayoutParams(16.dp(ctx), 16.dp(ctx)).apply { marginEnd = 10.dp(ctx) })

        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(
            TextView(ctx).apply {
                text = title
                setTextColor(if (selected) activeColor else Palette.TEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTypeface(null, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        if (badge != null) {
            titleRow.addView(
                statusChip(ctx, badge, Palette.CLOUD),
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { marginStart = 6.dp(ctx) },
            )
        }
        col.addView(titleRow)
        col.addView(
            TextView(ctx).apply {
                text = subtitle
                setTextColor(Palette.TEXT_DIM)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setLineSpacing(2.dpF(ctx), 1f)
                setPadding(0, 2.dp(ctx), 0, 0)
            },
        )
        addView(col)
    }
}

fun labeledInput(
    ctx: Context,
    label: String,
    hint: String,
    initialText: String = "",
    helperText: String? = null,
    password: Boolean = false,
    numericDecimal: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = 1,
    enabled: Boolean = true,
): Pair<LinearLayout, EditText> {
    val edit = EditText(ctx).apply {
        setText(initialText)
        this.hint = hint
        setHintTextColor(Palette.TEXT_DIM)
        setTextColor(Palette.TEXT)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setPadding(12.dp(ctx), 11.dp(ctx), 12.dp(ctx), 11.dp(ctx))
        background = roundedBg(ctx, Palette.BG, radiusDp = 12f, strokeColor = Palette.DIVIDER)
        isEnabled = enabled
        inputType = when {
            password -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            numericDecimal -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            minLines > 1 -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            else -> InputType.TYPE_CLASS_TEXT
        }
        if (minLines > 1) {
            this.minLines = minLines
            this.maxLines = maxLines
            gravity = Gravity.TOP or Gravity.START
        } else {
            setSingleLine(true)
        }
    }
    val box = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { bottomMargin = 10.dp(ctx) }
        addView(
            TextView(ctx).apply {
                text = label
                setTextColor(Palette.TEXT_DIM)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(2.dp(ctx), 0, 0, 4.dp(ctx))
            },
        )
        addView(
            edit,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        if (!helperText.isNullOrBlank()) {
            addView(
                TextView(ctx).apply {
                    text = helperText
                    setTextColor(Palette.TEXT_DIM)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setPadding(2.dp(ctx), 4.dp(ctx), 0, 0)
                },
            )
        }
    }
    return box to edit
}

fun switchRow(
    ctx: Context,
    title: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
): Pair<LinearLayout, Switch> {
    val sw = Switch(ctx).apply {
        isChecked = checked
        setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
    }
    val row = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(
            TextView(ctx).apply {
                text = title
                setTextColor(Palette.TEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTypeface(null, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        addView(sw)
    }
    return row to sw
}

fun openSystemTtsSettings(ctx: Context) {
    val candidates = listOf(
        Intent("com.android.settings.TTS_SETTINGS"),
        Intent("android.settings.TTS_SETTINGS"),
    )
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(intent)
            toast(ctx, "已打开系统「文字转语音」设置，请选择「书声」")
            return
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
    try {
        ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        toast(ctx, "已打开系统设置，请手动进入「文字转语音」")
    } catch (_: Exception) {
        toast(ctx, "未能打开系统设置，请手动前往「文字转语音」")
    }
}
