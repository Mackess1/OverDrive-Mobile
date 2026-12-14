package com.overdrive.remote

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.overdrive.remote.api.CarSnapshot
import com.overdrive.remote.live.LiveActivity
import com.overdrive.remote.ui.ClimateScreen
import com.overdrive.remote.ui.ClipsScreen
import com.overdrive.remote.ui.HomeScreen
import com.overdrive.remote.ui.Screen
import com.overdrive.remote.ui.SettingsScreen
import com.overdrive.remote.ui.Ui
import com.overdrive.remote.ui.Alive
import com.overdrive.remote.ui.GlassNav
import com.overdrive.remote.ui.GlowBackground
import com.overdrive.remote.ui.NavItem
import com.overdrive.remote.widget.Widgets

class MainActivity : Activity() {

    private lateinit var content: FrameLayout
    private val navItems = ArrayList<NavItem>()
    private val screens = HashMap<Int, Screen>()
    private var current = -1
    private val listener: (CarSnapshot) -> Unit = { s -> screens[current]?.onSnapshot(s) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Prefs(this).isConfigured) {
            startActivity(Intent(this, SetupActivity::class.java))
            finish()
            return
        }
        val bg = GlowBackground(this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(buildNav(), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            val m = Ui.dp(this@MainActivity, 12)
            setMargins(m, Ui.dp(this@MainActivity, 4), m, Ui.dp(this@MainActivity, 14))
        })
        bg.addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(bg)
        show(savedInstanceState?.getInt("tab") ?: 0)
        Widgets.schedule(this)
    }

    private fun buildNav(): View {
        val bar = GlassNav(this)
        val items = listOf(
            R.drawable.ic_home to "Home",
            R.drawable.ic_climate to "Climate",
            R.drawable.ic_camera to "Live",
            R.drawable.ic_clips to "Clips",
            R.drawable.ic_tune to "Settings",
        )
        items.forEachIndexed { i, (icon, label) ->
            val item = NavItem(this, icon, label).apply {
                isClickable = true
                setOnClickListener { if (i == 2) openLive() else show(i) }
            }
            navItems += item
            bar.addView(item, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        return bar
    }

    fun openLive(mode: Int = 0) {
        startActivity(Intent(this, LiveActivity::class.java).putExtra(LiveActivity.EXTRA_MODE, mode))
    }

    fun show(i: Int) {
        if (i == current) { screens[i]?.onShown(); return }
        screens[current]?.onHidden()
        current = i
        navItems.forEachIndexed { idx, item -> item.setActive(idx == i) }
        val screen = screens.getOrPut(i) {
            when (i) {
                0 -> HomeScreen(this)
                1 -> ClimateScreen(this)
                3 -> ClipsScreen(this)
                else -> SettingsScreen(this)
            }
        }
        content.removeAllViews()
        content.addView(screen.view, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        Alive.staggerIn(screen.view)
        CarRepo.cached(this)?.let { screen.onSnapshot(it) }
        screen.onShown()
    }

    override fun onResume() {
        super.onResume()
        if (!Prefs(this).isConfigured) {
            startActivity(Intent(this, SetupActivity::class.java)); finish(); return
        }
        CarRepo.addListener(listener)
        screens[current]?.onShown()
    }

    override fun onPause() {
        super.onPause()
        CarRepo.removeListener(listener)
        screens[current]?.onHidden()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", current)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (current != 0) show(0) else @Suppress("DEPRECATION") super.onBackPressed()
    }
}
