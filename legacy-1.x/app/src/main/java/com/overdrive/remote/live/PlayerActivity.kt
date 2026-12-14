package com.overdrive.remote.live

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.MediaController
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.VideoView
import com.overdrive.remote.Prefs
import com.overdrive.remote.api.Api
import com.overdrive.remote.ui.Ui

/** Plays a recorded clip straight from the car, sending the session token as a header. */
class PlayerActivity : Activity() {
    companion object {
        const val EXTRA_PATH = "path"
        const val EXTRA_TITLE = "title"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val path = intent.getStringExtra(EXTRA_PATH) ?: run { finish(); return }
        val api = Api(Prefs(this))

        val root = FrameLayout(this).apply { setBackgroundColor(0xFF000000.toInt()) }
        val video = VideoView(this)
        root.addView(video, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        val spinner = ProgressBar(this)
        root.addView(spinner, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        val title = TextView(this).apply {
            text = intent.getStringExtra(EXTRA_TITLE) ?: ""
            setTextColor(Ui.TEXT)
            textSize = 15f
            val p = Ui.dp(this@PlayerActivity, 16); setPadding(p, p * 2, p, p)
            setBackgroundColor(0x88000000.toInt())
        }
        root.addView(title, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP))
        setContentView(root)

        val mc = MediaController(this)
        mc.setAnchorView(video)
        video.setMediaController(mc)
        video.setVideoURI(Uri.parse(api.currentBase() + path), api.authHeaders())
        video.setOnPreparedListener { spinner.visibility = View.GONE; video.start(); mc.show(3000) }
        video.setOnErrorListener { _, _, _ ->
            spinner.visibility = View.GONE
            Ui.toast(this, "Couldn't play this clip")
            true
        }
        root.setOnClickListener { mc.show(3000) }
    }
}
