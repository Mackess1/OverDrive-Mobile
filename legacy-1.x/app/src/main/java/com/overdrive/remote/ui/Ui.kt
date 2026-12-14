package com.overdrive.remote.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Colours and small view builders. The UI is built in code, with no third-party libraries. */
object Ui {
    fun tap(view: View) {
        view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return
        view.animate().cancel()
        view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(70).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
        }.start()
    }

    fun enter(view: View) {
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return
        view.animate().cancel()
        view.alpha = 0f
        view.translationY = dp(view.context, 10).toFloat()
        view.animate().alpha(1f).translationY(0f).setDuration(280)
            .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
    }
    // CoxyDash × Mobile Monitor palette
    const val BG = 0xFF0B1C22.toInt()
    const val BG_TOP = 0xFF12343C.toInt()
    const val NAV = 0xF20B1C22.toInt()
    const val CARD = 0x14FFFFFF
    const val CARD_HI = 0x1FFFFFFF
    const val STROKE = 0x1FFFFFFF
    const val TEXT = 0xFFE9FFFB.toInt()
    const val MUTED = 0xFF8FB3B3.toInt()
    const val ACCENT = 0xFF5EEAD4.toInt()
    const val ACCENT_DIM = 0x295EEAD4
    const val ON_ACCENT = 0xFF06231F.toInt()
    const val BLUE = 0xFF68DEFF.toInt()
    const val AMBER = 0xFFFFC857.toInt()
    const val RED = 0xFFFF8A80.toInt()
    const val WARM = 0xFFFFA26B.toInt()
    const val TRACK = 0x1FFFFFFF

    fun screenBg(): android.graphics.drawable.Drawable =
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(BG_TOP, BG, BG))

    /** Soft tinted circle behind an icon, as in CoxyDash. */
    fun badgeBg(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor((color and 0x00FFFFFF) or 0x24000000)
    }

    fun dp(ctx: Context, v: Number): Int = (v.toFloat() * ctx.resources.displayMetrics.density + 0.5f).toInt()

    fun socColor(soc: Double?): Int = when {
        soc == null -> MUTED
        soc < 20 -> RED
        soc < 50 -> AMBER
        else -> ACCENT
    }

    fun rounded(ctx: Context, color: Int, radiusDp: Number = 20, strokeColor: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(ctx, radiusDp).toFloat()
            if (strokeColor != null) setStroke(dp(ctx, 1), strokeColor)
        }

    fun text(ctx: Context, s: CharSequence = "", size: Float = 15f, color: Int = TEXT, bold: Boolean = false): TextView =
        TextView(ctx).apply {
            text = s
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

    fun label(ctx: Context, s: String) = text(ctx, s.uppercase(), 11f, MUTED, true).apply {
        letterSpacing = 0.12f
    }

    fun vbox(ctx: Context, padDp: Int = 0): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        val p = dp(ctx, padDp); setPadding(p, p, p, p)
    }

    fun hbox(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    fun card(ctx: Context, padDp: Int = 18): LinearLayout = vbox(ctx, padDp).apply {
        background = rounded(ctx, CARD, 20, STROKE)
    }

    fun lp(ctx: Context, w: Int = ViewGroup.LayoutParams.MATCH_PARENT, h: Int = ViewGroup.LayoutParams.WRAP_CONTENT,
           top: Int = 0, bottom: Int = 0, start: Int = 0, end: Int = 0, weight: Float = 0f) =
        LinearLayout.LayoutParams(w, h, weight).apply {
            setMargins(dp(ctx, start), dp(ctx, top), dp(ctx, end), dp(ctx, bottom))
        }

    fun spacer(ctx: Context, hDp: Int) = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(ctx, hDp))
    }

    fun press(ctx: Context, base: GradientDrawable): RippleDrawable =
        RippleDrawable(ColorStateList.valueOf(0x335EEAD4), base, null)

    /** A rounded action tile with an icon above a caption. */
    fun tile(ctx: Context, iconRes: Int, caption: String, tint: Int = TEXT, onClick: () -> Unit): ActionTile =
        ActionTile(ctx, iconRes, caption, tint, onClick)

    /** Full-width pill button. */
    fun button(ctx: Context, s: String, filled: Boolean = true, onClick: () -> Unit): TextView =
        text(ctx, s, 15.5f, if (filled) ON_ACCENT else ACCENT, true).apply {
            gravity = Gravity.CENTER
            val p = dp(ctx, 15); setPadding(p, p, p, p)
            background = press(ctx, rounded(ctx, if (filled) ACCENT else 0x00000000, 100, if (filled) null else 0x665EEAD4))
            isClickable = true
            setOnClickListener { tap(this); onClick() }
        }

    /** Small selectable chip. */
    fun chip(ctx: Context, s: String, selected: Boolean, onClick: () -> Unit): TextView =
        text(ctx, s, 13.5f, if (selected) ON_ACCENT else TEXT, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(ctx, 16), dp(ctx, 9), dp(ctx, 16), dp(ctx, 9))
            background = press(ctx, rounded(ctx, if (selected) ACCENT else CARD, 100, if (selected) null else STROKE))
            setOnClickListener { tap(this); onClick() }
        }

    fun toast(ctx: Context, s: String) = Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()

    fun agoText(ms: Long): String {
        if (ms <= 0) return "never"
        val s = (System.currentTimeMillis() - ms) / 1000
        return when {
            s < 60 -> "just now"
            s < 3600 -> "${s / 60} min ago"
            s < 86400 -> "${s / 3600} h ago"
            else -> "${s / 86400} d ago"
        }
    }
}

class ActionTile(ctx: Context, iconRes: Int, caption: String, tint: Int, onClick: () -> Unit) : LinearLayout(ctx) {
    val icon = ImageView(ctx)
    val caption: TextView = Ui.text(ctx, caption, 12f, Ui.MUTED, true)
    private var busy = false

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        val p = Ui.dp(ctx, 12); setPadding(p, Ui.dp(ctx, 16), p, Ui.dp(ctx, 14))
        background = Ui.press(ctx, Ui.rounded(ctx, Ui.CARD, 20, Ui.STROKE))
        icon.setImageResource(iconRes)
        icon.imageTintList = ColorStateList.valueOf(tint)
        icon.background = Ui.badgeBg(if (tint == Ui.TEXT) Ui.ACCENT else tint)
        val ip = Ui.dp(ctx, 10); icon.setPadding(ip, ip, ip, ip)
        val s = Ui.dp(ctx, 44)
        addView(icon, LayoutParams(s, s))
        this.caption.gravity = Gravity.CENTER
        this.caption.maxLines = 1
        addView(this.caption, Ui.lp(ctx, top = 8))
        isClickable = true
        setOnClickListener { if (!busy) { Ui.tap(this); onClick() } }
    }

    fun setActive(active: Boolean, color: Int = Ui.ACCENT) {
        background = Ui.press(context, Ui.rounded(context, if (active) (color and 0x00FFFFFF) or 0x1F000000 else Ui.CARD, 20,
            if (active) (color and 0x00FFFFFF) or 0x99000000.toInt() else Ui.STROKE))
        icon.imageTintList = ColorStateList.valueOf(if (active) Ui.ON_ACCENT else Ui.TEXT)
        icon.background = if (active) GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
            else Ui.badgeBg(Ui.ACCENT)
        caption.setTextColor(if (active) color else Ui.MUTED)
    }

    private var spin: android.animation.ObjectAnimator? = null

    fun setBusy(b: Boolean) {
        busy = b
        alpha = if (b) 0.6f else 1f
        spin?.cancel()
        if (b) {
            // icon breathes while the car is working on the command
            spin = android.animation.ObjectAnimator.ofFloat(icon, "alpha", 1f, 0.3f).apply {
                duration = 600; repeatCount = android.animation.ValueAnimator.INFINITE
                repeatMode = android.animation.ValueAnimator.REVERSE; start()
            }
        } else icon.alpha = 1f
    }
}

/** Simple grid of equal-width tiles, [cols] per row. */
fun gridOf(ctx: Context, cols: Int, views: List<View>, gapDp: Int = 10): LinearLayout {
    val root = Ui.vbox(ctx)
    views.chunked(cols).forEachIndexed { r, row ->
        val line = Ui.hbox(ctx)
        row.forEachIndexed { i, v ->
            line.addView(v, Ui.lp(ctx, 0, ViewGroup.LayoutParams.WRAP_CONTENT, start = if (i == 0) 0 else gapDp, weight = 1f))
        }
        repeat(cols - row.size) { line.addView(View(ctx), Ui.lp(ctx, 0, 1, start = gapDp, weight = 1f)) }
        root.addView(line, Ui.lp(ctx, top = if (r == 0) 0 else gapDp))
    }
    return root
}

@Suppress("unused")
fun FrameLayout.center(v: View) = addView(v, FrameLayout.LayoutParams(
    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

fun colorWithAlpha(c: Int, a: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
