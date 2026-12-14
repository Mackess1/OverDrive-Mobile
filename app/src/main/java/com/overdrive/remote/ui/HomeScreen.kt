package com.overdrive.remote.ui

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.content.res.ColorStateList
import com.overdrive.remote.CarRepo
import com.overdrive.remote.MainActivity
import com.overdrive.remote.Prefs
import com.overdrive.remote.R
import com.overdrive.remote.api.Api
import com.overdrive.remote.api.CarSnapshot
import org.json.JSONObject
import kotlin.math.roundToInt

/** A tab's content. */
abstract class Screen(val act: MainActivity) {
    abstract val view: View
    open fun onSnapshot(s: CarSnapshot) {}
    open fun onShown() {}
    open fun onHidden() {}

    protected val ctx: Context get() = act

    /** Runs a car command with a busy state on the tile and a toast with the result. */
    protected fun send(tile: ActionTile?, label: String, block: (Api) -> JSONObject) {
        tile?.setBusy(true)
        Ui.toast(act, "$label…")
        CarRepo.command(act, label, block) { _, msg ->
            tile?.setBusy(false)
            Ui.toast(act, msg)
        }
    }

    protected fun confirm(title: String, msg: String, yes: String, action: () -> Unit) {
        AlertDialog.Builder(act, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(title).setMessage(msg)
            .setPositiveButton(yes) { _, _ -> action() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    protected fun scroll(inner: View): ScrollView = ScrollView(act).apply {
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        addView(inner, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    protected fun header(title: String, sub: TextView?, onRefresh: (() -> Unit)?): LinearLayout {
        val row = Ui.hbox(act)
        val col = Ui.vbox(act)
        col.addView(Ui.text(act, title, 26f, bold = true))
        if (sub != null) col.addView(sub, Ui.lp(act, top = 2))
        row.addView(col, Ui.lp(act, 0, weight = 1f))
        if (onRefresh != null) {
            val b = ImageView(act).apply {
                setImageResource(R.drawable.ic_refresh)
                imageTintList = ColorStateList.valueOf(Ui.TEXT)
                val p = Ui.dp(act, 10); setPadding(p, p, p, p)
                background = Ui.press(act, Ui.rounded(act, Ui.CARD, 14, Ui.STROKE))
                setOnClickListener {
                    animate().rotationBy(360f).setDuration(600).start()
                    onRefresh()
                }
            }
            row.addView(b, LinearLayout.LayoutParams(Ui.dp(act, 44), Ui.dp(act, 44)))
        }
        return row
    }
}

/** Horizontal charge bar. */
class BarView(ctx: Context) : View(ctx) {
    var value = 0f; set(v) { field = v.coerceIn(0f, 100f); invalidate() }
    var color = Ui.ACCENT; set(v) { field = v; invalidate() }
    var limit: Float? = null; set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val r = height / 2f
        p.color = 0xFF26303C.toInt()
        c.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), r, r, p)
        p.color = color
        val w = width * value / 100f
        if (w > 0) c.drawRoundRect(RectF(0f, 0f, maxOf(w, height.toFloat()), height.toFloat()), r, r, p)
        limit?.let {
            p.color = 0xAAFFFFFF.toInt()
            val x = width * it / 100f
            c.drawRect(x - 1.5f, 0f, x + 1.5f, height.toFloat(), p)
        }
    }
}

class HomeScreen(a: MainActivity) : Screen(a) {
    private val carName = Ui.text(act, "Connected car", 22f, bold = true)
    private val carImage = ImageView(act).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
    private val sub = Ui.text(act, "Connecting…", 13f, Ui.MUTED)
    private val socText = Ui.text(act, "--", 56f, bold = true)
    private val socUnit = Ui.text(act, "%", 22f, Ui.MUTED, true)
    private val rangeText = Ui.text(act, "-- km", 20f, bold = true)
    private val chargeText = Ui.text(act, "", 13f, Ui.MUTED)
    private val bar = BarView(act)
    private val gauge = GaugeView(act)
    private val live = PulseDot(act)
    private val glow = Underglow(act)
    private var ticks = 0

    private val lockTitle = Ui.text(act, "Unknown", 20f, bold = true)
    private val lockSub = Ui.text(act, "Doors", 13f, Ui.MUTED)
    private val lockIcon = ImageView(act)

    private lateinit var tClimate: ActionTile
    private lateinit var tSentry: ActionTile
    private lateinit var tLock: ActionTile
    private lateinit var tUnlock: ActionTile

    private val statusBox = Ui.vbox(act)
    private val tyreBox = Ui.vbox(act)
    private val tyreCard = Ui.card(act)
    private val locText = Ui.text(act, "Location unavailable", 14f, Ui.MUTED)
    private var snap: CarSnapshot? = null
    private var refreshing = false
    private var shown = false
    private var refreshError = false
    private val refreshProgress = android.widget.ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal).apply {
        isIndeterminate = true
        visibility = View.GONE
        indeterminateTintList = ColorStateList.valueOf(Ui.ACCENT)
    }
    private val freshnessTick = object : Runnable {
        override fun run() {
            if (!shown) return
            if (!refreshing && !refreshError) snap?.let {
                sub.text = (if (it.accOn) "Car on" else "Parked") + "  ·  updated " + Ui.agoText(it.updatedAt)
            }
            // quietly pull fresh data every 30 s while the screen is open, so it stays live
            if (++ticks % 2 == 0 && !refreshing) refresh()
            CarRepo.main.postDelayed(this, 15_000)
        }
    }

    override val view: View = build()

    private fun build(): View {
        val col = Ui.vbox(act, 18)
        // transparent: the living glow background shows through
        carName.gravity = Gravity.CENTER
        carName.letterSpacing = 0.08f
        col.addView(carName, Ui.lp(act, top = 18))
        val subRow = Ui.hbox(act).apply { gravity = Gravity.CENTER }
        subRow.addView(live, LinearLayout.LayoutParams(Ui.dp(act, 12), Ui.dp(act, 12)).apply { marginEnd = Ui.dp(act, 8) })
        subRow.addView(sub)
        col.addView(subRow, Ui.lp(act, top = 8))
        col.addView(refreshProgress, Ui.lp(act, h = Ui.dp(act, 3), top = 10))
        val metrics = Ui.hbox(act).apply { gravity = Gravity.CENTER }
        rangeText.textSize = 30f
        socText.textSize = 30f
        socUnit.textSize = 17f
        metrics.addView(rangeText, Ui.lp(act, ViewGroup.LayoutParams.WRAP_CONTENT))
        metrics.addView(Ui.text(act, "  |  ", 26f, Ui.MUTED), Ui.lp(act, ViewGroup.LayoutParams.WRAP_CONTENT))
        metrics.addView(socText, Ui.lp(act, ViewGroup.LayoutParams.WRAP_CONTENT))
        metrics.addView(socUnit, Ui.lp(act, ViewGroup.LayoutParams.WRAP_CONTENT))
        col.addView(metrics, Ui.lp(act, top = 28))
        col.addView(Ui.text(act, "Estimated range · Battery", 12f, Ui.MUTED).apply { gravity = Gravity.CENTER }, Ui.lp(act, top = 4))
        val stage = android.widget.FrameLayout(act)
        stage.addView(glow, android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        stage.addView(carImage, android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        col.addView(stage, Ui.lp(act, h = Ui.dp(act, 220), top = 10))
        chargeText.gravity = Gravity.CENTER
        col.addView(chargeText, Ui.lp(act, bottom = 18))
        val stateRow = Ui.hbox(act)
        stateRow.addView(Ui.text(act, "Vehicle status", 13f, Ui.MUTED), Ui.lp(act, 0, weight = 1f))
        lockTitle.textSize = 14f
        stateRow.addView(lockTitle, Ui.lp(act, ViewGroup.LayoutParams.WRAP_CONTENT))
        col.addView(stateRow, Ui.lp(act, bottom = 12))
        tLock = Ui.tile(act, R.drawable.ic_lock, "Lock") { send(tLock, "Lock") { it.lock() } }
        tUnlock = Ui.tile(act, R.drawable.ic_unlock, "Unlock") {
            if (Prefs(act).confirmUnlock) confirm("Unlock the car?", "All doors will unlock.", "Unlock") {
                send(tUnlock, "Unlock") { it.unlock() }
            } else send(tUnlock, "Unlock") { it.unlock() }
        }
        lateinit var heroFind: ActionTile
        heroFind = Ui.tile(act, R.drawable.ic_pin, "Find") { send(heroFind, "Find car") { it.findCar() } }
        lateinit var heroLights: ActionTile
        heroLights = Ui.tile(act, R.drawable.ic_light, "Lights") { send(heroLights, "Flash lights") { it.flash() } }
        col.addView(gridOf(act, 4, listOf(tLock, tUnlock, heroFind, heroLights)))
        val gaugeCard = Ui.card(act, 14)
        gaugeCard.addView(Ui.label(act, "Battery").apply { setPadding(Ui.dp(act, 6), Ui.dp(act, 4), 0, 0) })
        gaugeCard.addView(gauge, Ui.lp(act))
        col.addView(gaugeCard, Ui.lp(act, top = 14))
        col.addView(Ui.button(act, "Vehicle settings & all features   ›", false) {
            act.startActivity(Intent(act, com.overdrive.remote.WebFeaturesActivity::class.java))
        }, Ui.lp(act, top = 12))
        col.addView(Ui.button(act, "↻ Refresh vehicle", false) { refresh() }, Ui.lp(act, top = 8))

        // Quick actions
        col.addView(Ui.label(act, "Quick actions"), Ui.lp(act, top = 22, bottom = 10, start = 4))
        tClimate = Ui.tile(act, R.drawable.ic_climate, "Climate") {
            val on = snap?.acOn == true
            val t = Prefs(act).climateTemp
            send(tClimate, if (on) "Climate off" else "Climate $t°") { if (on) it.climateOff() else it.climateOn(t) }
        }
        tSentry = Ui.tile(act, R.drawable.ic_shield, "Sentry") {
            val on = snap?.sentryEnabled == true
            send(tSentry, if (on) "Disarm sentry" else "Arm sentry") { if (on) it.sentryDisable() else it.sentryEnable() }
        }
        lateinit var tTrunk: ActionTile
        tTrunk = Ui.tile(act, R.drawable.ic_up, "Trunk") {
            confirm("Open the trunk?", "The tailgate will open.", "Open") { send(tTrunk, "Trunk") { it.trunk("open") } }
        }
        lateinit var tClose: ActionTile
        tClose = Ui.tile(act, R.drawable.ic_window, "Close windows") { send(tClose, "Close windows") { it.windows(0, 2) } }
        lateinit var tVent: ActionTile
        tVent = Ui.tile(act, R.drawable.ic_down, "Vent") {
            confirm("Vent the windows?", "All windows will open slightly.", "Vent") {
                send(tVent, "Vent windows") { api ->
                    var last = JSONObject()
                    for (area in 1..4) last = api.windowPercent(area, 15)
                    last
                }
            }
        }
        lateinit var tFind: ActionTile
        tFind = Ui.tile(act, R.drawable.ic_pin, "Find car") { send(tFind, "Find car") { it.findCar() } }
        lateinit var tFlash: ActionTile
        tFlash = Ui.tile(act, R.drawable.ic_light, "Flash") { send(tFlash, "Flash lights") { it.flash() } }
        val tLive = Ui.tile(act, R.drawable.ic_camera, "Live view") { act.openLive() }
        val tMap = Ui.tile(act, R.drawable.ic_car, "Location") { openMap() }
        col.addView(gridOf(act, 3, listOf(tClimate, tSentry, tLive, tTrunk, tClose, tVent, tFind, tFlash, tMap)))

        // Status
        val st = Ui.card(act)
        st.addView(Ui.label(act, "Status"), Ui.lp(act, bottom = 8))
        st.addView(statusBox)
        col.addView(st, Ui.lp(act, top = 22))

        tyreCard.addView(Ui.label(act, "Tyres"), Ui.lp(act, bottom = 10))
        tyreCard.addView(tyreBox)
        col.addView(tyreCard, Ui.lp(act, top = 12))

        val loc = Ui.card(act)
        loc.addView(Ui.label(act, "Location"), Ui.lp(act, bottom = 8))
        loc.addView(locText)
        loc.addView(Ui.button(act, "Open in Maps", filled = false) { openMap() }, Ui.lp(act, top = 12))
        col.addView(loc, Ui.lp(act, top = 12, bottom = 24))
        return scroll(col)
    }

    private fun openMap() {
        val s = snap
        if (s?.lat == null || s.lng == null) {
            CarRepo.io.execute {
                val r = runCatching { CarRepo.api(act).gps() }.getOrNull()
                val l = r?.optJSONObject("location")
                act.runOnUiThread {
                    if (l != null && l.optDouble("lat", 0.0) != 0.0) launchMap(l.optDouble("lat"), l.optDouble("lng"))
                    else Ui.toast(act, "No GPS position from the car yet")
                }
            }
        } else launchMap(s.lat, s.lng)
    }

    private fun launchMap(lat: Double, lng: Double) {
        val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(My car)")
        try { act.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        catch (_: Exception) {
            act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=$lat,$lng")))
        }
    }

    private fun refresh() {
        if (refreshing) return
        refreshing = true
        refreshError = false
        refreshProgress.visibility = View.VISIBLE
        sub.text = "Refreshing…"
        CarRepo.refresh(act) { s, e ->
            refreshing = false
            refreshProgress.visibility = View.GONE
            if (e != null) {
                refreshError = true
                sub.text = e.message
                sub.setTextColor(Ui.AMBER)
            } else if (s != null) onSnapshot(s)
        }
    }

    override fun onShown() {
        if (shown) return
        shown = true
        Ui.enter(carImage)
        Hover.start(carImage)
        CarRepo.main.post(freshnessTick)
        refresh()
    }

    override fun onHidden() {
        shown = false
        CarRepo.main.removeCallbacks(freshnessTick)
        carImage.animate().cancel()
        Hover.stop(carImage)
        carImage.alpha = 1f
        carImage.translationY = 0f
    }

    private fun statusRow(icon: Int, label: String, value: String, color: Int = Ui.TEXT): View {
        val row = Ui.hbox(act)
        row.setPadding(0, Ui.dp(act, 7), 0, Ui.dp(act, 7))
        val iv = ImageView(act).apply {
            setImageResource(icon); imageTintList = ColorStateList.valueOf(if (color == Ui.TEXT) Ui.MUTED else color)
        }
        val s = Ui.dp(act, 18)
        row.addView(iv, LinearLayout.LayoutParams(s, s))
        row.addView(Ui.text(act, label, 14f, Ui.MUTED), Ui.lp(act, 0, start = 12, weight = 1f))
        row.addView(Ui.text(act, value, 14f, color, true))
        return row
    }

    override fun onSnapshot(s: CarSnapshot) {
        val changed = snap != null && (snap?.soc != s.soc || snap?.rangeKm != s.rangeKm)
        if (shown && changed) { Ui.enter(socText); Ui.enter(rangeText) }
        refreshError = false
        carName.text = com.overdrive.remote.VehicleProfile.name(act)
        val art = com.overdrive.remote.VehicleProfile.image(act)
        if (art != null) carImage.setImageBitmap(art) else carImage.setImageResource(R.drawable.ic_car)
        snap = s
        sub.setTextColor(Ui.MUTED)
        sub.text = (if (s.accOn) "Car on" else "Parked") + "  ·  updated " + Ui.agoText(s.updatedAt)

        if (s.soc != null) Alive.countTo(socText, s.soc.roundToInt()) else socText.text = "--"
        if (s.rangeKm != null) Alive.countTo(rangeText, s.rangeKm, " ${s.distanceUnit}") else rangeText.text = "--"
        live.color = if (refreshError) Ui.AMBER else if (System.currentTimeMillis() - s.updatedAt < 120_000) Ui.ACCENT else Ui.MUTED
        glow.charging = s.charging
        gauge.set(s.soc, if (s.rangeKm != null) "${s.rangeKm} ${s.distanceUnit} range" else "range --",
            when {
                s.charging && s.chargingKw > 0.05 -> "⚡ Charging · %.1f kW".format(s.chargingKw)
                s.charging -> "⚡ Charging"
                else -> "Not charging"
            }, s.charging)
        bar.value = s.soc?.toFloat() ?: 0f
        bar.color = Ui.socColor(s.soc)
        socText.setTextColor(if (s.charging) Ui.ACCENT else Ui.TEXT)
        val chargingLabel = s.chargingLabel.trim()
        val hasChargingLabel = chargingLabel.isNotEmpty() && chargingLabel.lowercase() !in
            setOf("unavailable", "unknown", "n/a", "null", "none", "not available", "--", "-", "status unavailable")
        chargeText.text = when {
            s.charging && s.chargingKw > 0.05 -> "⚡ Charging at %.1f kW".format(s.chargingKw)
            s.charging -> "⚡ Charging"
            hasChargingLabel -> chargingLabel
            else -> ""
        }
        chargeText.visibility = if (chargeText.text.isEmpty()) View.GONE else View.VISIBLE
        chargeText.setTextColor(if (s.charging) Ui.ACCENT else Ui.MUTED)

        when (s.lockOverall) {
            1 -> { lockTitle.text = "Locked"; lockIcon.setImageResource(R.drawable.ic_lock)
                lockIcon.imageTintList = ColorStateList.valueOf(Ui.ACCENT) }
            2 -> { lockTitle.text = "Unlocked"; lockIcon.setImageResource(R.drawable.ic_unlock)
                lockIcon.imageTintList = ColorStateList.valueOf(Ui.AMBER) }
            else -> { lockTitle.text = "Lock state unknown"; lockIcon.setImageResource(R.drawable.ic_lock)
                lockIcon.imageTintList = ColorStateList.valueOf(Ui.MUTED) }
        }
        val unlockedDoors = s.doorsLocked.filter { it.key in setOf("lf", "rf", "lr", "rr") && it.value == 2 }.keys
        lockSub.text = if (unlockedDoors.isEmpty()) "All doors" else "Unlocked: " + unlockedDoors.joinToString { doorName(it) }
        tLock.setActive(s.lockOverall == 1)
        tUnlock.setActive(s.lockOverall == 2, Ui.AMBER)
        tClimate.setActive(s.acOn, Ui.BLUE)
        tClimate.caption.text = if (s.acOn) "Climate on" else "Climate"
        tSentry.setActive(s.sentryEnabled)
        tSentry.caption.text = when { s.sentryRecording -> "Recording"; s.sentryEnabled -> "Sentry on"; else -> "Sentry" }

        statusBox.removeAllViews()
        statusBox.addView(statusRow(R.drawable.ic_temp, "Cabin", s.insideTempC?.let { "%.0f°C".format(it) } ?: "--"))
        statusBox.addView(statusRow(R.drawable.ic_climate, "Climate",
            if (s.acOn) "On" + (s.fanLevel?.let { " · fan $it" } ?: "") else "Off", if (s.acOn) Ui.BLUE else Ui.TEXT))
        val openWins = s.windowsPercent.filter { it.key in setOf("lf", "rf", "lr", "rr") && it.value > 0 }
        statusBox.addView(statusRow(R.drawable.ic_window, "Windows",
            when { s.windowsPercent.isEmpty() -> "--"; openWins.isEmpty() -> "Closed"
                else -> openWins.entries.joinToString { "${doorName(it.key)} ${it.value}%" } },
            if (openWins.isEmpty()) Ui.TEXT else Ui.AMBER))
        s.windowsPercent["sunroof"]?.let {
            statusBox.addView(statusRow(R.drawable.ic_window, "Sunroof", if (it > 0) "$it% open" else "Closed",
                if (it > 0) Ui.AMBER else Ui.TEXT))
        }
        statusBox.addView(statusRow(R.drawable.ic_shield, "Sentry",
            when { s.sentryRecording -> "Recording"; s.sentryActive -> "Watching"; s.sentryEnabled -> "Armed (starts when parked)"; else -> "Off" },
            if (s.sentryEnabled) Ui.ACCENT else Ui.TEXT))
        statusBox.addView(statusRow(R.drawable.ic_power, "Car", if (s.accOn) "On" else "Off / parked"))
        if (s.appVersion.isNotEmpty()) statusBox.addView(statusRow(R.drawable.ic_tune, "OverDrive", s.appVersion))

        tyreBox.removeAllViews()
        tyreCard.visibility = if (s.tyres.isEmpty()) View.GONE else View.VISIBLE
        val cells = s.tyres.map { t ->
            Ui.vbox(act, 12).apply {
                background = Ui.rounded(act, Ui.CARD_HI, 14)
                addView(Ui.text(act, t.name, 12f, Ui.MUTED))
                val v = when {
                    t.kPa != null && t.psi != null -> "${t.kPa.roundToInt()} kPa"
                    else -> "--"
                }
                addView(Ui.text(act, v, 17f, bold = true), Ui.lp(act, top = 2))
                val extra = listOfNotNull(t.psi?.let { "%.1f psi".format(it) }, t.tempC?.let { "${it.roundToInt()}°C" })
                addView(Ui.text(act, extra.joinToString("  ·  "), 12f, Ui.MUTED))
            }
        }
        if (cells.isNotEmpty()) tyreBox.addView(gridOf(act, 2, cells))

        locText.text = if (s.lat != null && s.lng != null) "%.5f, %.5f".format(s.lat, s.lng) else "Location unavailable"
    }

    private fun doorName(k: String) = when (k) {
        "lf" -> "front L"; "rf" -> "front R"; "lr" -> "rear L"; "rr" -> "rear R"; else -> k
    }
}
