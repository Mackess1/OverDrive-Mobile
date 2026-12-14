package com.overdrive.remote.ui

import android.content.Intent
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Switch
import com.overdrive.remote.MainActivity
import com.overdrive.remote.Prefs
import com.overdrive.remote.SetupActivity
import com.overdrive.remote.widget.Widgets

class SettingsScreen(a: MainActivity) : Screen(a) {
    private val prefs = Prefs(act)
    override val view: View = build()

    private fun build(): View {
        val col = Ui.vbox(act, 18)
        col.addView(header("Settings", null, null), Ui.lp(act, top = 8, bottom = 18))
        col.addView(Ui.text(act, com.overdrive.remote.VehicleProfile.name(act), 20f, bold = true))
        col.addView(Ui.button(act, "Customize widgets", false) {
            act.startActivity(Intent(act, com.overdrive.remote.widget.WidgetConfigActivity::class.java))
        }, Ui.lp(act, top = 12, bottom = 12))
        val features = Ui.card(act)
        features.addView(Ui.label(act, "Car features & settings"))
        features.addView(Ui.text(act, "Opens the car's web interface inside the app, using your current session.", 12f, Ui.MUTED))
        com.overdrive.remote.WebFeaturesActivity.pages.forEach { (label, page) ->
            features.addView(Ui.button(act, label, false) {
                act.startActivity(Intent(act, com.overdrive.remote.WebFeaturesActivity::class.java).putExtra("page", page))
            }, Ui.lp(act, top = 8))
        }
        col.addView(features, Ui.lp(act, bottom = 16))

        // Connection
        val conn = Ui.card(act)
        conn.addView(Ui.label(act, "Connection"), Ui.lp(act, bottom = 8))
        val url = field(conn, "Car address", prefs.baseUrl)
        val fb = field(conn, "Backup address", prefs.fallbackUrl)
        val hdr = field(conn, "Extra headers (optional, one \"Name: value\" per line)", prefs.extraHeaders)
        hdr.isSingleLine = false
        hdr.minLines = 2
        hdr.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        conn.addView(Ui.text(act, "Works with zrok, Cloudflare Tunnel, ngrok, Tailscale, localtunnel, pinggy or a LAN IP. " +
            "Use extra headers for tunnels with their own login, e.g. CF-Access-Client-Id / CF-Access-Client-Secret.",
            12f, Ui.MUTED), Ui.lp(act, top = 8))
        conn.addView(Ui.button(act, "Save connection", filled = false) {
            prefs.baseUrl = url.text.toString()
            prefs.fallbackUrl = fb.text.toString()
            prefs.extraHeaders = hdr.text.toString()
            url.setText(prefs.baseUrl); fb.setText(prefs.fallbackUrl)
            Ui.toast(act, "Saved")
        }, Ui.lp(act, top = 12))
        if (prefs.deviceId.isNotEmpty())
            conn.addView(Ui.text(act, "Device ${prefs.deviceId}", 12f, Ui.MUTED), Ui.lp(act, top = 10))
        col.addView(conn)

        // Widgets
        val w = Ui.card(act)
        w.addView(Ui.label(act, "Widgets"), Ui.lp(act, bottom = 8))
        w.addView(Ui.text(act, "Background refresh", 15f), Ui.lp(act, bottom = 8))
        val row = Ui.hbox(act)
        fun renderIntervals() {
            row.removeAllViews()
            listOf(15, 30, 60, 120).forEach { m ->
                row.addView(Ui.chip(act, if (m < 60) "$m min" else "${m / 60} h", prefs.refreshMinutes == m) {
                    prefs.refreshMinutes = m
                    Widgets.schedule(act)
                    renderIntervals()
                }, Ui.lp(act, ViewGroup.LayoutParams.WRAP_CONTENT, end = 8))
            }
        }
        renderIntervals()
        w.addView(row)
        w.addView(Ui.text(act, "Android runs background refreshes at most every 15 minutes. " +
            "Tap the refresh icon on a widget for an instant update.", 12f, Ui.MUTED), Ui.lp(act, top = 10))
        w.addView(switch("Ask before unlocking from a widget", prefs.confirmUnlock) {
            prefs.confirmUnlock = it; Widgets.updateAll(act)
        }, Ui.lp(act, top = 12))
        col.addView(w, Ui.lp(act, top = 12))

        // Live view
        val lv = Ui.card(act)
        lv.addView(Ui.label(act, "Live view quality"), Ui.lp(act, bottom = 10))
        val qrow = Ui.hbox(act)
        fun renderQ() {
            qrow.removeAllViews()
            listOf("LOW", "MEDIUM", "HIGH").forEach { q ->
                qrow.addView(Ui.chip(act, q.lowercase().replaceFirstChar { it.uppercase() }, prefs.streamQuality == q) {
                    prefs.streamQuality = q; renderQ()
                }, Ui.lp(act, ViewGroup.LayoutParams.WRAP_CONTENT, end = 8))
            }
        }
        renderQ()
        lv.addView(qrow)
        lv.addView(Ui.text(act, "Low is best over a tunnel on mobile data.", 12f, Ui.MUTED), Ui.lp(act, top = 10))
        col.addView(lv, Ui.lp(act, top = 12))

        col.addView(Ui.button(act, "Sign out", filled = false) {
            confirm("Sign out?", "You'll need the access code to connect again.", "Sign out") {
                prefs.signOut()
                Widgets.updateAll(act)
                act.startActivity(Intent(act, SetupActivity::class.java))
                act.finish()
            }
        }, Ui.lp(act, top = 18))
        col.addView(Ui.text(act, "OverDrive Remote · companion for the open-source OverDrive app", 12f, Ui.MUTED),
            Ui.lp(act, top = 18, bottom = 24))
        return scroll(col)
    }

    private fun field(parent: android.widget.LinearLayout, label: String, value: String): EditText {
        parent.addView(Ui.text(act, label, 13f, Ui.MUTED), Ui.lp(act, top = 10, bottom = 6))
        val e = EditText(act).apply {
            setText(value)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            isSingleLine = true
            setTextColor(Ui.TEXT)
            textSize = 14f
            background = Ui.rounded(act, Ui.CARD_HI, 12, Ui.STROKE)
            val p = Ui.dp(act, 12); setPadding(p, p, p, p)
        }
        parent.addView(e, Ui.lp(act))
        return e
    }

    @Suppress("UseSwitchCompatOrMaterialCode")
    private fun switch(label: String, value: Boolean, onChange: (Boolean) -> Unit): Switch =
        Switch(act).apply {
            text = label
            isChecked = value
            setTextColor(Ui.TEXT)
            textSize = 14f
            setOnCheckedChangeListener { _, c -> onChange(c) }
        }
}
