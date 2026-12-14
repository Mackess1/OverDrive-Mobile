package com.overdrive.remote.live

import android.app.Activity
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.overdrive.remote.CarRepo
import com.overdrive.remote.Prefs
import com.overdrive.remote.R
import com.overdrive.remote.api.Api
import com.overdrive.remote.ui.Ui
import java.net.URLEncoder

/** Native live camera view: H.264 over OverDrive's /ws socket, decoded in hardware. */
class LiveActivity : Activity(), SurfaceHolder.Callback {
    companion object { const val EXTRA_MODE = "mode" }

    private val modes = listOf("All", "Front", "Right", "Rear", "Left")
    private var mode = 0
    private lateinit var surface: SurfaceView
    private lateinit var frame: AspectFrame
    private lateinit var status: TextView
    private lateinit var chips: LinearLayout
    private lateinit var prefs: Prefs
    private lateinit var api: Api
    private lateinit var loadingPanel: LinearLayout
    private lateinit var loadingTitle: TextView
    private lateinit var loadingSpinner: android.widget.ProgressBar
    private lateinit var retry: TextView
    private lateinit var liveBadge: TextView

    @Volatile private var running = false
    @Volatile private var ws: WsClient? = null
    private var worker: Thread? = null
    private var surfaceReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        prefs = Prefs(this)
        api = Api(prefs)
        mode = intent.getIntExtra(EXTRA_MODE, 0).coerceIn(0, modes.lastIndex)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Ui.BG) }

        val top = Ui.hbox(this).apply { setPadding(Ui.dp(this@LiveActivity, 8), Ui.dp(this@LiveActivity, 10), Ui.dp(this@LiveActivity, 16), Ui.dp(this@LiveActivity, 10)) }
        val close = ImageView(this).apply {
            setImageResource(R.drawable.ic_close)
            imageTintList = ColorStateList.valueOf(Ui.TEXT)
            val p = Ui.dp(this@LiveActivity, 10); setPadding(p, p, p, p)
            background = Ui.rounded(this@LiveActivity, Ui.CARD, 16, Ui.STROKE)
            contentDescription = "Close live view"
            setOnClickListener { Ui.tap(this); finish() }
        }
        top.addView(close, LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)))
        val titleCol = Ui.vbox(this)
        titleCol.addView(Ui.label(this, "SURROUND VIEW"))
        titleCol.addView(Ui.text(this, "Your surroundings", 21f, bold = true), Ui.lp(this, top = 3))
        status = Ui.text(this, "Preparing cameras", 12f, Ui.MUTED)
        titleCol.addView(status)
        top.addView(titleCol, Ui.lp(this, 0, start = 6, weight = 1f))
        root.addView(top)
        val meta = Ui.hbox(this).apply { setPadding(Ui.dp(this@LiveActivity, 20), 0, Ui.dp(this@LiveActivity, 20), Ui.dp(this@LiveActivity, 16)) }
        meta.addView(Ui.text(this, com.overdrive.remote.VehicleProfile.name(this), 13f, Ui.MUTED), Ui.lp(this, 0, weight = 1f))
        liveBadge = Ui.text(this, "CONNECTING", 10f, Ui.MUTED, true).apply {
            letterSpacing = 0.12f
            background = Ui.rounded(this@LiveActivity, Ui.CARD, 12)
            val p = Ui.dp(this@LiveActivity, 8); setPadding(p, p, p, p)
        }
        meta.addView(liveBadge)
        root.addView(meta)

        val holder = FrameLayout(this).apply { setBackgroundColor(0xFF000000.toInt()) }
        frame = AspectFrame(this)
        surface = SurfaceView(this)
        surface.holder.addCallback(this)
        frame.addView(surface, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        holder.addView(frame, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))
        loadingPanel = Ui.vbox(this, 28).apply { gravity = Gravity.CENTER; setBackgroundColor(0xED0C1110.toInt()) }
        loadingSpinner = android.widget.ProgressBar(this).apply { indeterminateTintList = ColorStateList.valueOf(Ui.ACCENT) }
        loadingPanel.addView(loadingSpinner, LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)))
        loadingTitle = Ui.text(this, "Waking the cameras…", 18f, bold = true).apply { gravity = Gravity.CENTER }
        loadingPanel.addView(loadingTitle, Ui.lp(this, top = 18))
        loadingPanel.addView(Ui.text(this, "Video appears as soon as the car sends a frame.", 13f, Ui.MUTED).apply { gravity = Gravity.CENTER }, Ui.lp(this, top = 8))
        retry = Ui.button(this, "Reconnect", false) {
            retry.visibility = View.GONE
            ws?.close()
            if (!running && surfaceReady) startStream()
        }.apply { visibility = View.GONE }
        loadingPanel.addView(retry, Ui.lp(this, top = 20))
        holder.addView(loadingPanel, FrameLayout.LayoutParams(-1, -1))
        root.addView(holder, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        root.addView(Ui.label(this, "Camera angle"), Ui.lp(this, top = 20, start = 20))
        chips = Ui.hbox(this).apply {
            gravity = Gravity.CENTER
            setPadding(Ui.dp(this@LiveActivity, 20), Ui.dp(this@LiveActivity, 12), Ui.dp(this@LiveActivity, 20), Ui.dp(this@LiveActivity, 24))
        }
        root.addView(android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(chips)
        })
        renderChips()
        setContentView(root)
    }

    private fun renderChips() {
        chips.removeAllViews()
        modes.forEachIndexed { i, name ->
            chips.addView(Ui.chip(this, name, i == mode) { switchMode(i) },
                Ui.lp(this, ViewGroup.LayoutParams.WRAP_CONTENT, end = 8))
        }
    }

    private fun switchMode(i: Int) {
        mode = i
        renderChips()
        CarRepo.io.execute { runCatching { api.streamView(i) } }
    }

    private fun setStatus(s: String, color: Int = Ui.MUTED) = runOnUiThread {
        if (isFinishing || isDestroyed) return@runOnUiThread
        status.text = s
        status.setTextColor(color)
        val live = s.startsWith("● Live")
        loadingPanel.visibility = if (live) View.GONE else View.VISIBLE
        loadingTitle.text = s
        loadingSpinner.visibility = if (color == Ui.AMBER) View.GONE else View.VISIBLE
        retry.visibility = if (color == Ui.AMBER) View.VISIBLE else View.GONE
        liveBadge.text = if (live) "● LIVE" else if (color == Ui.AMBER) "RECONNECTING" else "CONNECTING"
        liveBadge.setTextColor(if (live) Ui.ACCENT else Ui.MUTED)
    }

    override fun surfaceCreated(h: SurfaceHolder) { surfaceReady = true; startStream() }
    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) {}
    override fun surfaceDestroyed(h: SurfaceHolder) { surfaceReady = false; stopStream() }

    override fun onResume() { super.onResume(); if (surfaceReady) startStream() }
    override fun onPause() { super.onPause(); stopStream() }

    private fun startStream() {
        if (running) return
        running = true
        worker = Thread({ loop() }, "live").also { it.start() }
    }

    private fun stopStream() {
        running = false
        ws?.close()
        worker?.interrupt()
        worker = null
    }

    private fun loop() {
        var attempt = 0
        while (running) {
            var decoder: H264Decoder? = null
            try {
                setStatus(if (attempt == 0) "Waking the cameras…" else "Reconnecting…")
                runCatching { api.streamQuality(prefs.streamQuality) }
                runCatching { api.streamView(mode) }
                api.streamEnable()

                val base = api.currentBase()
                val wsBase = when {
                    base.startsWith("https://") -> "wss://" + base.removePrefix("https://")
                    base.startsWith("http://") -> "ws://" + base.removePrefix("http://")
                    else -> "ws://$base"
                }
                val url = "$wsBase/ws?token=" + URLEncoder.encode(prefs.jwt, "UTF-8")
                decoder = H264Decoder(surface.holder.surface) { w, h -> runOnUiThread { frame.setAspect(w, h) } }
                val client = WsClient(url, api.authHeaders())
                ws = client
                var frames = 0L
                var lastUi = 0L
                val dec = decoder
                client.run(onOpen = { setStatus("Connected, waiting for video…") }) { msg ->
                    if (!running) return@run
                    dec.feed(msg)
                    frames++
                    val now = System.currentTimeMillis()
                    if (now - lastUi > 1000 && dec.framesDecoded > 0) {
                        lastUi = now
                        attempt = 0
                        setStatus("● Live  ·  ${modes[mode]}  ·  ${prefs.streamQuality.lowercase()}", Ui.ACCENT)
                    }
                }
            } catch (e: Exception) {
                if (running) setStatus(e.message ?: "Connection lost", Ui.AMBER)
            } finally {
                decoder?.release()
                ws = null
            }
            if (!running) break
            attempt++
            try { Thread.sleep(if (attempt < 3) 1500L else 4000L) } catch (_: InterruptedException) { break }
        }
    }
}

/** Keeps the video at its real aspect ratio, letterboxed in the available space. */
class AspectFrame(ctx: android.content.Context) : FrameLayout(ctx) {
    private var ratio = 4f / 3f
    fun setAspect(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val r = w.toFloat() / h
        if (r != ratio) { ratio = r; requestLayout() }
    }
    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val maxW = MeasureSpec.getSize(wSpec)
        val maxH = MeasureSpec.getSize(hSpec)
        var w = maxW
        var h = (w / ratio).toInt()
        if (maxH in 1 until h) { h = maxH; w = (h * ratio).toInt() }
        super.onMeasure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY))
    }
}

@Suppress("unused")
private fun View.gone() { visibility = View.GONE }
