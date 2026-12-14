package com.overdrive.remote.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Motion and glow pieces that make the app feel alive, styled after
 * CoxyDash and the Mobile Monitor dashboard.
 */
object Alive {
    const val CYAN = 0xFF68DEFF.toInt()
    const val GOLD = 0xFFFFD166.toInt()

    /** Cards slide up and fade in one after another. */
    fun staggerIn(root: View) {
        val group = findColumn(root) ?: return
        val d = Ui.dp(root.context, 22).toFloat()
        for (i in 0 until group.childCount) {
            val c = group.getChildAt(i)
            c.alpha = 0f
            c.translationY = d
            c.animate().alpha(1f).translationY(0f)
                .setStartDelay(40L * i.coerceAtMost(10)).setDuration(420)
                .setInterpolator(DecelerateInterpolator(2f)).start()
        }
    }

    private fun findColumn(v: View): ViewGroup? {
        if (v is android.widget.ScrollView && v.childCount > 0) return v.getChildAt(0) as? ViewGroup
        return v as? ViewGroup
    }

    /** Springy press feedback on any tappable view. */
    @SuppressLint("ClickableViewAccessibility")
    fun pressable(v: View) {
        v.setOnTouchListener { view, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    view.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(3f)).start()
            }
            false
        }
    }

    /** Animates a number in a TextView from its current value. */
    fun countTo(tv: android.widget.TextView, target: Int, suffix: String = "") {
        val from = tv.tag as? Int ?: 0
        tv.tag = target
        ValueAnimator.ofInt(from, target).apply {
            duration = 900
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener { tv.text = "${it.animatedValue}$suffix" }
            start()
        }
    }
}

/** Living background: soft glow orbs drifting slowly behind the content. */
class GlowBackground(ctx: Context) : FrameLayout(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f
    private val anim = ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
        duration = 26000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; invalidate() }
    }
    private val orbs = listOf(
        floatArrayOf(0.20f, 0.10f, 0.75f, 0.06f, 0.05f), // x, y, radius (of width), drift x, drift y
        floatArrayOf(0.90f, 0.35f, 0.60f, 0.05f, 0.08f),
        floatArrayOf(0.30f, 0.85f, 0.70f, 0.07f, 0.04f),
    )
    private val colors = intArrayOf(0x405EEAD4, 0x2E68DEFF, 0x1AFFC857)

    init { setWillNotDraw(false) }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        paint.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(0xFF0E2A33.toInt(), Ui.BG, 0xFF07141A.toInt()),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, paint)
        orbs.forEachIndexed { i, o ->
            val x = w * (o[0] + o[3] * sin(t + i * 2.1f))
            val y = h * (o[1] + o[4] * cos(t * 0.8f + i))
            val r = w * o[2]
            paint.shader = RadialGradient(x, y, r, colors[i], Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, paint)
        }
        paint.shader = null
    }
}

/** Little "live" dot that sends out a ripple ring. */
class PulseDot(ctx: Context) : View(ctx) {
    var color = Ui.ACCENT; set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var f = 0f
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1800; repeatCount = ValueAnimator.INFINITE
        addUpdateListener { f = it.animatedValue as Float; invalidate() }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }
    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = min(cx, cy)
        p.color = color; p.alpha = ((1 - f) * 120).toInt()
        c.drawCircle(cx, cy, r * (0.35f + 0.65f * f), p)
        p.alpha = 255
        c.drawCircle(cx, cy, r * 0.35f, p)
    }
}

/**
 * The hero battery gauge: a 270° ring that sweeps to the charge level,
 * glows, and runs a flowing current along the ring while charging.
 */
class GaugeView(ctx: Context) : View(ctx) {
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val flow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Ui.TEXT; textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Ui.MUTED; textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val rect = RectF()

    private var shown = 0f          // animated 0..100
    private var target = 0f
    private var known = false
    private var line1 = "--"
    private var line2 = ""
    private var line3 = ""
    private var charging = false
    private var color = Ui.ACCENT
    private var phase = 0f
    private var breathe = 0f

    private val sweepAnim = ValueAnimator.ofFloat(0f, 1f)
    private val loop = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2400; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { phase = it.animatedValue as Float; breathe = (sin(phase * Math.PI * 2) * 0.5 + 0.5).toFloat(); invalidate() }
    }

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) } // needed for the blur glow

    override fun onAttachedToWindow() { super.onAttachedToWindow(); loop.start() }
    override fun onDetachedFromWindow() { loop.cancel(); sweepAnim.cancel(); super.onDetachedFromWindow() }

    fun set(soc: Double?, range: String, status: String, isCharging: Boolean) {
        known = soc != null
        target = (soc ?: 0.0).toFloat().coerceIn(0f, 100f)
        line2 = range
        line3 = status
        charging = isCharging
        color = Ui.socColor(soc)
        val from = shown
        sweepAnim.cancel()
        sweepAnim.removeAllUpdateListeners()
        sweepAnim.duration = 1100
        sweepAnim.interpolator = DecelerateInterpolator(2.2f)
        sweepAnim.addUpdateListener {
            shown = from + (target - from) * (it.animatedValue as Float)
            line1 = if (known) "${shown.roundToInt()}" else "--"
            invalidate()
        }
        sweepAnim.start()
    }

    override fun onMeasure(w: Int, h: Int) {
        val s = MeasureSpec.getSize(w)
        setMeasuredDimension(s, (s * 0.86f).toInt())
    }

    override fun onDraw(c: Canvas) {
        val size = min(width.toFloat(), height / 0.86f)
        val stroke = size * 0.055f
        val r = size * 0.40f
        val cx = width / 2f
        val cy = height * 0.55f
        rect.set(cx - r, cy - r, cx + r, cy + r)
        val start = 135f; val total = 270f
        val sweep = total * shown / 100f

        track.strokeWidth = stroke; track.color = Ui.TRACK
        c.drawArc(rect, start, total, false, track)

        if (sweep > 0.5f) {
            // glow underneath, breathing gently
            glow.strokeWidth = stroke * 1.9f
            glow.color = (color and 0x00FFFFFF) or (((0x30 + 0x40 * breathe).toInt()) shl 24)
            glow.maskFilter = BlurMaskFilter(stroke * 1.4f, BlurMaskFilter.Blur.NORMAL)
            c.drawArc(rect, start, sweep, false, glow)

            arc.strokeWidth = stroke
            val sg = SweepGradient(cx, cy, intArrayOf(Alive.CYAN, color, color, Alive.CYAN), floatArrayOf(0f, 0.3f, 0.7f, 1f))
            val m = Matrix(); m.setRotate(start - 10f, cx, cy); sg.setLocalMatrix(m)
            arc.shader = sg
            c.drawArc(rect, start, sweep, false, arc)

            if (charging) {
                flow.strokeWidth = stroke * 0.45f
                flow.color = 0xCCFFFFFF.toInt()
                val dash = stroke * 0.9f
                flow.pathEffect = DashPathEffect(floatArrayOf(dash, dash * 2.2f), -phase * dash * 3.2f * 6f)
                c.drawArc(rect, start, sweep, false, flow)
            }

            // amber tip dot, like the app icon
            val a = Math.toRadians((start + sweep).toDouble())
            val tx = cx + r * cos(a).toFloat(); val ty = cy + r * sin(a).toFloat()
            dot.color = Alive.GOLD
            dot.maskFilter = BlurMaskFilter(stroke * (0.8f + breathe * 0.6f), BlurMaskFilter.Blur.NORMAL)
            dot.alpha = 160
            c.drawCircle(tx, ty, stroke * 0.9f, dot)
            dot.maskFilter = null; dot.alpha = 255
            c.drawCircle(tx, ty, stroke * 0.62f, dot)
        }

        big.textSize = size * 0.22f
        c.drawText(line1, cx - (if (known) size * 0.03f else 0f), cy + size * 0.03f, big)
        if (known) {
            small.textSize = size * 0.075f; small.color = Ui.MUTED
            c.drawText("%", cx + big.measureText(line1) / 2f + size * 0.015f, cy - size * 0.06f, small)
        }
        small.textSize = size * 0.068f; small.color = Ui.TEXT
        c.drawText(line2, cx, cy + size * 0.14f, small)
        small.textSize = size * 0.052f
        small.color = if (charging) Ui.ACCENT else Ui.MUTED
        c.drawText(line3, cx, cy + size * 0.22f, small)
    }
}

/**
 * Floating glass bottom bar from the Mobile Monitor dashboard:
 * frosted gradient, a slow light sheen sweeping across, and an
 * amber glowing active tab with a dot under its label.
 */
class GlassNav(ctx: Context) : LinearLayout(ctx) {
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
    private var s = 0f
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 8000; repeatCount = ValueAnimator.INFINITE
        addUpdateListener { s = it.animatedValue as Float; invalidate() }
    }
    private val clip = android.graphics.Path()

    init {
        orientation = HORIZONTAL
        setWillNotDraw(false)
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xE626424E.toInt(), 0xF2081620.toInt())).apply {
            cornerRadius = Ui.dp(ctx, 28).toFloat()
            setStroke(Ui.dp(ctx, 1), 0x47A0DCEB)
        }
        elevation = Ui.dp(ctx, 10).toFloat()
        val p = Ui.dp(ctx, 6); setPadding(p, Ui.dp(ctx, 8), p, Ui.dp(ctx, 8))
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun dispatchDraw(c: Canvas) {
        super.dispatchDraw(c)
        // sheen sweeps across during the first half of the cycle, then rests
        val k = (s * 2f).coerceAtMost(1f)
        val w = width.toFloat()
        val x = -w * 0.6f + k * w * 2.2f
        sheen.shader = LinearGradient(x, 0f, x + w * 0.35f, height.toFloat(),
            intArrayOf(Color.TRANSPARENT, 0x1F78DCFF, Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        val r = Ui.dp(context, 28).toFloat()
        clip.reset(); clip.addRoundRect(RectF(0f, 0f, w, height.toFloat()), r, r, android.graphics.Path.Direction.CW)
        c.save(); c.clipPath(clip)
        c.drawRect(0f, 0f, w, height.toFloat(), sheen)
        c.restore()
    }
}

/** One nav item: icon in a pill that glows amber when active, label, and a dot. */
class NavItem(ctx: Context, iconRes: Int, label: String) : LinearLayout(ctx) {
    private val halo = HaloView(ctx)
    private val icon = android.widget.ImageView(ctx)
    private val text = Ui.text(ctx, label, 10.5f, 0xFF8FA7B8.toInt(), true)
    private val dot = View(ctx)

    init {
        orientation = VERTICAL
        gravity = android.view.Gravity.CENTER_HORIZONTAL
        val box = FrameLayout(ctx)
        box.addView(halo, FrameLayout.LayoutParams(Ui.dp(ctx, 52), Ui.dp(ctx, 36), android.view.Gravity.CENTER))
        icon.setImageResource(iconRes)
        box.addView(icon, FrameLayout.LayoutParams(Ui.dp(ctx, 22), Ui.dp(ctx, 22), android.view.Gravity.CENTER))
        addView(box, LayoutParams(Ui.dp(ctx, 52), Ui.dp(ctx, 34)))
        addView(text, Ui.lp(ctx, ViewGroup.LayoutParams.WRAP_CONTENT, top = 2))
        dot.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Alive.GOLD) }
        addView(dot, LayoutParams(Ui.dp(ctx, 4), Ui.dp(ctx, 4)).apply { topMargin = Ui.dp(ctx, 3) })
        setActive(false)
        Alive.pressable(this)
    }

    fun setActive(a: Boolean) {
        val c = if (a) Alive.GOLD else 0xFF8FA7B8.toInt()
        icon.imageTintList = android.content.res.ColorStateList.valueOf(c)
        text.setTextColor(c)
        dot.visibility = if (a) View.VISIBLE else View.INVISIBLE
        halo.active = a
        icon.animate().scaleX(if (a) 1.12f else 1f).scaleY(if (a) 1.12f else 1f)
            .setDuration(300).setInterpolator(OvershootInterpolator(2f)).start()
    }
}

/** Pulsing amber radial glow behind the active nav icon. */
class HaloView(ctx: Context) : View(ctx) {
    var active = false; set(v) { field = v; if (v) anim.start() else { anim.cancel(); invalidate() } }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var f = 0f
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2600; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
        addUpdateListener { f = it.animatedValue as Float; invalidate() }
    }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }
    override fun onDraw(c: Canvas) {
        if (!active) return
        val cx = width / 2f; val cy = height / 2f
        val r = min(cx, cy) * (0.95f + 0.35f * f)
        p.shader = RadialGradient(cx, cy, r, intArrayOf(0x8CFFC440.toInt(), 0x2EFFA028, 0x00FFA028),
            floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p)
    }
}

/** Soft glow pool under the car photo; pulses amber while charging. */
class Underglow(ctx: Context) : View(ctx) {
    var charging = false; set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var f = 0f
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 3200; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
        addUpdateListener { f = it.animatedValue as Float; invalidate() }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }
    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height * 0.80f
        val rx = width * (0.38f + 0.04f * f); val ry = height * 0.16f
        val core = if (charging) Alive.GOLD else Ui.ACCENT
        val a = if (charging) (0x55 + 0x50 * f).toInt() else (0x38 + 0x20 * f).toInt()
        p.shader = RadialGradient(cx, cy, rx, intArrayOf((core and 0x00FFFFFF) or (a shl 24), 0x00000000),
            null, Shader.TileMode.CLAMP)
        c.save(); c.scale(1f, ry / rx, cx, cy)
        c.drawCircle(cx, cy, rx, p)
        c.restore()
    }
}

/** Gentle hovering motion for the hero car. */
object Hover {
    fun start(v: View) {
        v.tag = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 4200; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
            interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            val d = Ui.dp(v.context, 5).toFloat()
            addUpdateListener { v.translationY = -d * (it.animatedValue as Float) }
            start()
        }
    }
    fun stop(v: View) { (v.tag as? ValueAnimator)?.cancel(); v.tag = null; v.translationY = 0f }
}
