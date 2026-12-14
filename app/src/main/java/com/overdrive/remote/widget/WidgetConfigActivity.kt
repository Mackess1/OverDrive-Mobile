package com.overdrive.remote.widget

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.*
import com.overdrive.remote.VehicleProfile
import com.overdrive.remote.ui.Ui

class WidgetConfigActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        val style = WidgetStyle(this, id)
        var color = style.color
        var opacity = style.opacity
        val chosen = (0..3).map { style.action(it) }.toMutableList()
        val col = Ui.vbox(this, 20)
        col.setBackgroundColor(Ui.BG)
        col.addView(Ui.text(this, "Widget settings", 26f, bold = true))
        col.addView(Ui.text(this, if(id == 0) "Defaults for widgets without individual settings" else "Customize this widget", 13f, Ui.MUTED))
        col.addView(Ui.text(this, VehicleProfile.name(this), 20f, bold = true), Ui.lp(this, top = 20))
        val photo = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        VehicleProfile.image(this)?.let { photo.setImageBitmap(it) }
        col.addView(photo, Ui.lp(this, h = Ui.dp(this, 120)))
        col.addView(Ui.text(this, "Uses the currently connected car. Change its model in Car features → Vehicle & model.", 13f, Ui.MUTED))
        lateinit var colorButton: TextView
        colorButton = Ui.button(this, "Background: ${WidgetStyle.colorNames[color]}", false) {
            AlertDialog.Builder(this).setTitle("Background color").setSingleChoiceItems(WidgetStyle.colorNames, color) { d, i ->
                color = i; colorButton.text = "Background: ${WidgetStyle.colorNames[i]}"; d.dismiss()
            }.show()
        }
        col.addView(colorButton, Ui.lp(this, top = 20))
        val label = Ui.text(this, "Background opacity: $opacity%", 15f)
        col.addView(label, Ui.lp(this, top = 20))
        col.addView(SeekBar(this).apply {
            max = 100; progress = opacity
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) { opacity = p; label.text = "Background opacity: $p%" }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
        col.addView(Ui.label(this, "Vehicle controls"), Ui.lp(this, top = 20))
        repeat(4) { slot ->
            lateinit var button: TextView
            button = Ui.button(this, "${slot + 1}. ${WidgetStyle.actions[chosen[slot]]}", false) {
                AlertDialog.Builder(this).setTitle("Control ${slot + 1}")
                    .setItems(WidgetStyle.actions.values.toTypedArray()) { _, which ->
                        chosen[slot] = WidgetStyle.actions.keys.elementAt(which)
                        button.text = "${slot + 1}. ${WidgetStyle.actions[chosen[slot]]}"
                    }.show()
            }
            col.addView(button, Ui.lp(this, top = 10))
        }
        col.addView(Ui.button(this, "Save") {
            style.color = color; style.opacity = opacity
            chosen.forEachIndexed { slot, action -> style.action(slot, action) }
            Widgets.updateAll(this); Widgets.schedule(this)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)); finish()
        }, Ui.lp(this, top = 24))
        col.addView(Ui.button(this, "Cancel", false) { finish() }, Ui.lp(this, top = 10))
        col.addView(Ui.text(this, "If updates stop, review battery and background activity permissions in your phone's app settings.", 12f, Ui.MUTED), Ui.lp(this, top = 20))
        col.addView(Ui.button(this, "Phone app settings", false) {
            startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:$packageName")))
        }, Ui.lp(this, top = 8))
        setContentView(ScrollView(this).apply { addView(col) })
    }
}
