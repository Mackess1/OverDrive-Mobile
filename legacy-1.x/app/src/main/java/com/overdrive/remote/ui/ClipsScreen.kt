package com.overdrive.remote.ui

import android.content.Intent
import android.graphics.Bitmap
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import com.overdrive.remote.CarRepo
import com.overdrive.remote.MainActivity
import com.overdrive.remote.live.PlayerActivity
import org.json.JSONObject

/** Recordings browser: sentry, proximity and normal dashcam clips. */
class ClipsScreen(a: MainActivity) : Screen(a) {
    private val list = Ui.vbox(act)
    private val chips = Ui.hbox(act)
    private val info = Ui.text(act, "", 13f, Ui.MUTED)
    private val more = Ui.button(act, "Load more", filled = false) { load(page + 1) }
    private var type: String? = "sentry"
    private var page = 1
    private var loading = false
    private val thumbs = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    override val view: View = build()

    private fun build(): View {
        val col = Ui.vbox(act, 18)
        col.addView(header("Clips", info) { load(1) }, Ui.lp(act, top = 8, bottom = 14))
        col.addView(android.widget.HorizontalScrollView(act).apply {
            isHorizontalScrollBarEnabled = false
            addView(chips)
        }, Ui.lp(act, bottom = 14))
        col.addView(list)
        col.addView(more, Ui.lp(act, top = 12, bottom = 24))
        renderChips()
        return scroll(col)
    }

    private fun renderChips() {
        chips.removeAllViews()
        listOf("sentry" to "Sentry", "proximity" to "Proximity", "normal" to "Dashcam", null to "All").forEach { (t, label) ->
            chips.addView(Ui.chip(act, label, type == t) { type = t; renderChips(); load(1) },
                Ui.lp(act, ViewGroup.LayoutParams.WRAP_CONTENT, end = 8))
        }
    }

    private var loadedOnce = false
    override fun onShown() { if (!loadedOnce) load(1) }

    private fun load(p: Int) {
        if (loading) return
        loading = true
        loadedOnce = true
        if (p == 1) { list.removeAllViews(); info.text = "Loading…" }
        more.visibility = View.GONE
        val t = type
        CarRepo.io.execute {
            val r = runCatching { CarRepo.api(act).recordings(p, t) }
            act.runOnUiThread {
                loading = false
                r.onFailure { info.text = it.message; info.setTextColor(Ui.AMBER) }
                r.onSuccess { j ->
                    info.setTextColor(Ui.MUTED)
                    if (j.optBoolean("warming") || j.optBoolean("reconciling")) {
                        info.text = "The car is indexing clips, try again in a moment"
                        return@onSuccess
                    }
                    page = j.optInt("page", p)
                    val arr = j.optJSONArray("recordings")
                    val total = j.optInt("totalCount")
                    info.text = "$total clip" + (if (total == 1) "" else "s")
                    if (arr == null || arr.length() == 0) {
                        if (p == 1) list.addView(Ui.text(act, "No clips here yet.", 14f, Ui.MUTED), Ui.lp(act, top = 20))
                        return@onSuccess
                    }
                    for (i in 0 until arr.length()) list.addView(row(arr.getJSONObject(i)), Ui.lp(act, bottom = 10))
                    more.visibility = if (page < j.optInt("totalPages", 1)) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun row(rec: JSONObject): View {
        val card = Ui.hbox(act)
        card.background = Ui.press(act, Ui.rounded(act, Ui.CARD, 18, Ui.STROKE))
        val p = Ui.dp(act, 10); card.setPadding(p, p, p, p)

        val img = ImageView(act).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = Ui.rounded(act, Ui.CARD_HI, 12)
            clipToOutline = true
        }
        card.addView(img, LinearLayout.LayoutParams(Ui.dp(act, 120), Ui.dp(act, 72)))

        val col = Ui.vbox(act)
        val date = rec.optString("dateFormatted", rec.optString("date"))
        val time = rec.optString("timeFormatted", rec.optString("time"))
        col.addView(Ui.text(act, "$date  $time", 14f, bold = true))
        val place = rec.optJSONObject("place")?.optString("short").orEmpty()
        val kind = when (rec.optString("type")) {
            "sentry" -> "Sentry"; "proximity" -> "Proximity"; "normal", "oemDashcam" -> "Dashcam"
            else -> rec.optString("type")
        }
        col.addView(Ui.text(act, listOf(kind, rec.optString("sizeFormatted")).filter { it.isNotEmpty() }.joinToString("  ·  "),
            12f, Ui.MUTED), Ui.lp(act, top = 2))
        val actors = buildList {
            rec.optInt("personCount").takeIf { it > 0 }?.let { add("$it person" + if (it > 1) "s" else "") }
            rec.optInt("vehicleCount").takeIf { it > 0 }?.let { add("$it vehicle" + if (it > 1) "s" else "") }
            rec.optInt("bikeCount").takeIf { it > 0 }?.let { add("$it bike" + if (it > 1) "s" else "") }
            rec.optInt("animalCount").takeIf { it > 0 }?.let { add("$it animal" + if (it > 1) "s" else "") }
        }
        if (actors.isNotEmpty()) col.addView(Ui.text(act, actors.joinToString(", "), 12f,
            if (rec.optString("peakSeverity") == "CRITICAL") Ui.RED else Ui.AMBER), Ui.lp(act, top = 2))
        if (place.isNotEmpty()) col.addView(Ui.text(act, place, 12f, Ui.MUTED).apply { maxLines = 1 }, Ui.lp(act, top = 2))
        card.addView(col, Ui.lp(act, 0, start = 12, weight = 1f))
        card.gravity = Gravity.CENTER_VERTICAL

        val thumbPath = rec.optString("heroThumbnailUrl").ifEmpty { rec.optString("thumbnailUrl") }
        if (thumbPath.isNotEmpty()) {
            val cached = thumbs.get(thumbPath)
            if (cached != null) img.setImageBitmap(cached) else CarRepo.io.execute {
                val bmp = CarRepo.api(act).getBitmap(thumbPath, 320)
                if (bmp != null) { thumbs.put(thumbPath, bmp); act.runOnUiThread { img.setImageBitmap(bmp) } }
            }
        }

        card.setOnClickListener {
            act.startActivity(Intent(act, PlayerActivity::class.java)
                .putExtra(PlayerActivity.EXTRA_PATH, rec.optString("videoUrl"))
                .putExtra(PlayerActivity.EXTRA_TITLE, "$kind · $date $time"))
        }
        return card
    }
}
