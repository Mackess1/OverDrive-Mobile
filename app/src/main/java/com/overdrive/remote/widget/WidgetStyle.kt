package com.overdrive.remote.widget

import android.content.Context
import android.graphics.*
import com.overdrive.remote.R

class WidgetStyle(ctx: Context, private val id: Int = 0) {
    private val sp = ctx.getSharedPreferences("widgetStyles", Context.MODE_PRIVATE)
    private fun key(k: String) = "$id:$k"
    var color: Int
        get() = sp.getInt(key("color"), sp.getInt("0:color", 0))
        set(v) { sp.edit().putInt(key("color"), v).apply() }
    var opacity: Int
        get() = sp.getInt(key("opacity"), sp.getInt("0:opacity", 100))
        set(v) { sp.edit().putInt(key("opacity"), v.coerceIn(0, 100)).apply() }
    fun action(slot: Int) = sp.getString(key("action$slot"), sp.getString("0:action$slot", defaults[slot])) ?: defaults[slot]
    fun action(slot: Int, value: String) { sp.edit().putString(key("action$slot"), value).apply() }
    fun background(): Bitmap {
        val b = Bitmap.createBitmap(600, 320, Bitmap.Config.ARGB_8888)
        val colors = palettes[color.coerceIn(0, palettes.lastIndex)]
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 600f, 320f, colors, null, Shader.TileMode.CLAMP)
            alpha = opacity * 255 / 100
        }
        Canvas(b).drawRoundRect(0f, 0f, 600f, 320f, 42f, 42f, paint)
        return b
    }
    companion object {
        val defaults = listOf("unlock", "lock", "climate", "find")
        val actions = linkedMapOf("unlock" to "Unlock doors", "lock" to "Lock doors", "climate" to "Climate on / off",
            "find" to "Find car / horn", "flash" to "Flash lights", "trunk" to "Open trunk", "sentry" to "Sentry on / off")
        fun icon(action: String) = when(action) {
            "unlock" -> R.drawable.ic_unlock; "lock" -> R.drawable.ic_lock; "climate" -> R.drawable.ic_fan
            "find" -> R.drawable.ic_pin; "flash" -> R.drawable.ic_light; "trunk" -> R.drawable.ic_up
            else -> R.drawable.ic_shield
        }
        val colorNames = arrayOf("Ice blue", "Warm yellow", "Pearl white", "Wisteria purple")
        val palettes = arrayOf(intArrayOf(0xFFF0FFFA.toInt(), 0xFFCAE6FF.toInt()),
            intArrayOf(0xFFFFFDE6.toInt(), 0xFFFFE4B5.toInt()), intArrayOf(0xFFFFFFFF.toInt(), 0xFFDDE1E7.toInt()),
            intArrayOf(0xFFF2EAFF.toInt(), 0xFFC8BEF2.toInt()))
    }
}
