package com.overdrive.remote

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.ScrollView
import android.content.res.ColorStateList
import com.overdrive.remote.api.Api
import com.overdrive.remote.ui.Ui
import com.overdrive.remote.widget.Widgets

/** First-run screen: car address + the access code shown in OverDrive. */
class SetupActivity : Activity() {


    private lateinit var url: EditText
    private lateinit var fallback: EditText
    private lateinit var token: EditText
    private lateinit var error: android.widget.TextView
    private lateinit var go: android.widget.TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        val col = Ui.vbox(this, 24)
        col.gravity = Gravity.CENTER_HORIZONTAL

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_car)
            imageTintList = ColorStateList.valueOf(Ui.ACCENT)
            background = Ui.rounded(this@SetupActivity, Ui.ACCENT_DIM, 28)
            val p = Ui.dp(this@SetupActivity, 18); setPadding(p, p, p, p)
        }
        col.addView(logo, Ui.lp(this, Ui.dp(this, 84), Ui.dp(this, 84), top = 36))
        col.addView(Ui.text(this, "OverDrive Remote", 26f, bold = true).apply { gravity = Gravity.CENTER },
            Ui.lp(this, top = 18))
        col.addView(Ui.text(this, "Connect to the OverDrive app running on your car.", 14f, Ui.MUTED)
            .apply { gravity = Gravity.CENTER }, Ui.lp(this, top = 6, bottom = 26))

        fun field(labelText: String, hint: String, value: String, type: Int): EditText {
            col.addView(Ui.label(this, labelText), Ui.lp(this, top = 14, bottom = 6))
            val e = EditText(this).apply {
                setText(value)
                this.hint = hint
                inputType = type
                setTextColor(Ui.TEXT)
                setHintTextColor(0x668FB3B3)
                textSize = 15f
                isSingleLine = true
                background = Ui.rounded(this@SetupActivity, 0x12FFFFFF, 14, 0x29FFFFFF)
                val p = Ui.dp(this@SetupActivity, 14); setPadding(p, p, p, p)
            }
            col.addView(e, Ui.lp(this))
            return e
        }

        url = field("Car address (tunnel or LAN)", "zrok, Cloudflare, ngrok, Tailscale… URL", prefs.baseUrl,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        fallback = field("Backup address (optional)", "e.g. 192.168.1.50:8080 on home Wi-Fi", prefs.fallbackUrl,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        token = field("Access code", "Shown under Remote access in the car", "",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
        savedInstanceState?.let {
            url.setText(it.getString("setupUrl", prefs.baseUrl))
            fallback.setText(it.getString("setupFallback", prefs.fallbackUrl))
            token.setText(it.getString("setupCode", ""))
        }

        col.addView(Ui.text(this,
            "Enter the same access code you use on the OverDrive web page. " +
            "The app finds the device ID and combines them automatically.", 12f, Ui.MUTED),
            Ui.lp(this, top = 10))

        error = Ui.text(this, "", 13f, Ui.RED)
        col.addView(error, Ui.lp(this, top = 14))
        go = Ui.button(this, "Connect") { connect() }
        col.addView(go, Ui.lp(this, top = 14))

        setContentView(ScrollView(this).apply {
            background = Ui.screenBg()
            isFillViewport = true
            addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("setupUrl", url.text.toString())
        outState.putString("setupFallback", fallback.text.toString())
        outState.putString("setupCode", token.text.toString())
        super.onSaveInstanceState(outState)
    }

    private fun connect() {
        val prefs = Prefs(this)
        val u = url.text.toString()
        val t = token.text.toString()
        if (u.isBlank()) { error.text = "Enter the car's address."; return }
        if (t.isBlank()) { error.text = "Enter the access code."; return }
        prefs.baseUrl = u
        prefs.fallbackUrl = fallback.text.toString()
        error.text = ""
        go.text = "Connecting…"
        go.isEnabled = false
        CarRepo.io.execute {
            val result = runCatching {
                Api(prefs).login(t)
                CarRepo.refreshBlocking(this)
            }
            runOnUiThread {
                go.isEnabled = true
                go.text = "Connect"
                result.onSuccess {
                    Widgets.schedule(this)
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                }.onFailure { e ->
                    // Login may have worked even if the first state read failed (car asleep).
                    if (prefs.jwt.isNotEmpty()) {
                        Ui.toast(this, "Signed in. The car didn't answer yet: ${e.message}")
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    } else error.text = e.message ?: "Couldn't connect"
                }
            }
        }
    }
}
