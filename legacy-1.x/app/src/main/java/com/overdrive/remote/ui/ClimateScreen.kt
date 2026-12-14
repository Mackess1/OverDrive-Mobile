package com.overdrive.remote.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.overdrive.remote.CarRepo
import com.overdrive.remote.MainActivity
import com.overdrive.remote.Prefs
import com.overdrive.remote.R
import com.overdrive.remote.api.Api
import com.overdrive.remote.api.CarSnapshot
import org.json.JSONObject

class ClimateScreen(a: MainActivity) : Screen(a) {
    private val prefs = Prefs(act)
    private var temp = prefs.climateTemp
    private val tempText = Ui.text(act, "", 68f).apply { gravity = Gravity.CENTER }
    private val stateText = Ui.text(act, "Waiting for vehicle", 13f, Ui.MUTED).apply { gravity = Gravity.CENTER }
    private val cabinText = Ui.text(act, "", 14f, Ui.MUTED).apply { gravity = Gravity.CENTER }
    private val feedback = Ui.text(act, "", 13f, Ui.MUTED)
    private val dial = ClimateDial(act)
    private lateinit var power: TextView
    private val fanRow = Ui.hbox(act)
    private val seatBox = Ui.vbox(act)
    private var snap: CarSnapshot? = null
    private var commandPending = false
    private var refreshPending = false
    private var heat = intArrayOf(0, 0)
    private var vent = intArrayOf(0, 0)
    override val view: View = build()

    private fun build(): View {
        val col = Ui.vbox(act, 20)
        col.addView(header("Climate", Ui.text(act, "Your cabin, your comfort", 13f, Ui.MUTED)) { refresh() }, Ui.lp(act, top = 8, bottom = 22))
        val card = Ui.card(act, 20)
        card.gravity = Gravity.CENTER_HORIZONTAL
        val dialFrame = FrameLayout(act)
        dialFrame.addView(dial, FrameLayout.LayoutParams(-1, -1))
        val center = Ui.vbox(act).apply { gravity = Gravity.CENTER }
        center.addView(Ui.label(act, "Set temperature").apply { gravity = Gravity.CENTER })
        center.addView(tempText)
        center.addView(stateText, Ui.lp(act, top = 4))
        dialFrame.addView(center, FrameLayout.LayoutParams(-1, -1))
        card.addView(dialFrame, Ui.lp(act, h = Ui.dp(act, 240)))
        val adjust = Ui.hbox(act)
        adjust.addView(Ui.button(act, "−", false) { setTemp(temp - 1) }.apply { contentDescription = "Decrease temperature" }, Ui.lp(act, 0, weight = 1f))
        adjust.addView(Ui.text(act, "17°  —  33°", 12f, Ui.MUTED).apply { gravity = Gravity.CENTER }, Ui.lp(act, 0, weight = 1f))
        adjust.addView(Ui.button(act, "+", false) { setTemp(temp + 1) }.apply { contentDescription = "Increase temperature" }, Ui.lp(act, 0, weight = 1f))
        card.addView(adjust)
        card.addView(cabinText, Ui.lp(act, top = 16))
        power = Ui.button(act, "Start climate") { togglePower() }
        card.addView(power, Ui.lp(act, top = 16))
        col.addView(card)
        col.addView(feedback, Ui.lp(act, top = 10, bottom = 8))
        val fan = Ui.card(act)
        fan.addView(Ui.text(act, "Airflow", 18f, bold = true))
        fan.addView(Ui.text(act, "Choose a fan speed", 12f, Ui.MUTED), Ui.lp(act, top = 3, bottom = 14))
        fan.addView(android.widget.HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; addView(fanRow) })
        col.addView(fan, Ui.lp(act, top = 6))
        val seats = Ui.card(act)
        seats.addView(Ui.text(act, "Seat comfort", 18f, bold = true))
        seats.addView(seatBox)
        col.addView(seats, Ui.lp(act, top = 14))
        col.addView(Ui.label(act, "Vehicle preparation"), Ui.lp(act, top = 24, bottom = 12))
        lateinit var heatTile: ActionTile
        heatTile = Ui.tile(act, R.drawable.ic_flame, "Battery preheat") {
            confirm("Battery preheat", "Warm the battery before driving or fast charging?", "Start") { send(heatTile, "Battery preheat") { it.batteryHeat(true) } }
        }
        lateinit var drlTile: ActionTile
        drlTile = Ui.tile(act, R.drawable.ic_light, "Daytime lights") {
            val current = snap ?: run { Ui.toast(act, "Refresh vehicle status first"); return@tile }
            send(drlTile, if (current.drlOn) "DRL off" else "DRL on") { it.lights("dayTimeLight", !current.drlOn) }
        }
        col.addView(gridOf(act, 2, listOf(heatTile, drlTile)), Ui.lp(act, bottom = 24))
        updateSetpoint()
        renderFan(null)
        renderSeats()
        return scroll(col)
    }

    private fun updateSetpoint() {
        tempText.text = "$temp°"
        tempText.contentDescription = "Selected temperature $temp degrees Celsius"
        dial.temperature = temp
    }

    private fun setTemp(value: Int) {
        if (commandPending) return
        val next = value.coerceIn(17, 33)
        if (next == temp) return
        temp = next
        prefs.climateTemp = temp
        updateSetpoint()
        if (snap?.acOn == true) runCommand("Set temperature", { it.climateTemp(next) })
    }

    private fun togglePower() {
        val on = snap?.acOn == true
        val selected = temp
        runCommand(if(on) "Stop climate" else "Start climate", { if(on) it.climateOff() else it.climateOn(selected) })
    }

    private fun runCommand(label: String, block: (Api) -> JSONObject) {
        if (commandPending) return
        commandPending = true
        power.isEnabled = false
        power.alpha = 0.5f
        feedback.text = "$label · sending…"
        feedback.setTextColor(Ui.MUTED)
        CarRepo.command(act, label, block) { ok, message ->
            commandPending = false
            power.isEnabled = true
            power.alpha = 1f
            feedback.text = if (ok) "$label · sent. Updating vehicle status…" else message
            feedback.setTextColor(if(ok) Ui.ACCENT else Ui.AMBER)
        }
    }

    private fun renderFan(level: Int?) {
        fanRow.removeAllViews()
        for (i in 1..7) fanRow.addView(Ui.chip(act, "$i", level == i) {
            runCommand("Fan speed $i", { it.climateFan(i) })
        }.apply { minimumWidth = Ui.dp(act, 48); minimumHeight = Ui.dp(act, 48); contentDescription = "Fan speed $i" }, Ui.lp(act, ViewGroup.LayoutParams.WRAP_CONTENT, end = 6))
    }

    private fun renderSeats() {
        seatBox.removeAllViews()
        if (snap == null || snap?.seatHeat?.size ?: 0 < 2) {
            seatBox.addView(Ui.text(act, "Seat status will appear when the car reports it.", 13f, Ui.MUTED), Ui.lp(act, top = 14))
            return
        }
        for (seat in 0..1) {
            seatBox.addView(Ui.label(act, if(seat == 0) "Driver" else "Passenger"), Ui.lp(act, top = 18, bottom = 10))
            fun levelRow(label: String, action: String, current: Int): View {
                val group = Ui.vbox(act)
                group.addView(Ui.text(act, label, 13f, Ui.MUTED), Ui.lp(act, bottom = 8))
                val row = Ui.hbox(act)
                listOf("Off", "Low", "High").forEachIndexed { level, name ->
                    row.addView(Ui.chip(act, name, current == level) { setSeat(action, seat, level) }.apply { minimumHeight = Ui.dp(act, 48) }, Ui.lp(act, 0, end = if(level < 2) 6 else 0, weight = 1f))
                }
                group.addView(row)
                return group
            }
            seatBox.addView(levelRow("Heating", "heating", heat[seat]))
            if (snap?.ventSupported == true) seatBox.addView(levelRow("Ventilation", "ventilation", vent[seat]), Ui.lp(act, top = 10))
        }
    }

    private fun setSeat(action: String, seat: Int, level: Int) {
        val h = heat.copyOf(); val v = vent.copyOf()
        if(action == "heating") { h[seat] = level; if(level > 0) v[seat] = 0 }
        else { v[seat] = level; if(level > 0) h[seat] = 0 }
        runCommand("${if(seat == 0) "Driver" else "Passenger"} seat", {
            it.seat(action, seat + 1, level, h[0], v[0], h[1], v[1])
        })
    }

    private fun refresh() {
        if(refreshPending) return
        refreshPending = true
        if(snap == null) feedback.text = "Reading cabin status…"
        CarRepo.refresh(act) { _, error ->
            refreshPending = false
            if(error != null) { feedback.text = "Couldn't refresh. Tap the refresh icon to retry."; feedback.setTextColor(Ui.AMBER) }
        }
    }
    override fun onShown() { refresh() }
    override fun onSnapshot(s: CarSnapshot) {
        snap = s
        stateText.text = if(s.acOn) "CLIMATE ON" else "CLIMATE OFF"
        stateText.setTextColor(if(s.acOn) Ui.ACCENT else Ui.MUTED)
        dial.active = s.acOn
        cabinText.text = s.insideTempC?.let { "Cabin temperature  ·  %.0f°C".format(it) } ?: ""
        cabinText.visibility = if(cabinText.text.isEmpty()) View.GONE else View.VISIBLE
        power.text = if(s.acOn) "Turn climate off" else "Start climate"
        if(!commandPending) { feedback.text = "Updated ${Ui.agoText(s.updatedAt)}"; feedback.setTextColor(Ui.MUTED) }
        if(s.seatHeat.size >= 2) heat = intArrayOf(s.seatHeat[0], s.seatHeat[1])
        if(s.seatCool.size >= 2) vent = intArrayOf(s.seatCool[0], s.seatCool[1])
        renderFan(if(s.acOn) s.fanLevel else null)
        renderSeats()
    }
}

private class ClimateDial(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val arc = RectF()
    var temperature = 22
        set(value) { field = value; invalidate() }
    var active = false
        set(value) { field = value; invalidate() }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val diameter = minOf(width.toFloat(), height.toFloat()) - Ui.dp(context, 28)
        val left = (width - diameter) / 2f
        val top = (height - diameter) / 2f
        arc.set(left, top, left + diameter, top + diameter)
        paint.strokeWidth = Ui.dp(context, 5).toFloat()
        paint.color = Ui.STROKE
        canvas.drawArc(arc, 135f, 270f, false, paint)
        paint.color = if(active) Ui.ACCENT else Ui.MUTED
        canvas.drawArc(arc, 135f, 270f * ((temperature - 17) / 16f).coerceIn(0f, 1f), false, paint)
    }
}
