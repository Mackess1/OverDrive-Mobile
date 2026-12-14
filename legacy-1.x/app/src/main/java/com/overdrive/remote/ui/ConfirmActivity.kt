package com.overdrive.remote.ui

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import com.overdrive.remote.widget.Widgets

/** Tiny dialog shown when a widget button needs confirming (unlock). */
class ConfirmActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cmd = intent.getStringExtra(Widgets.EXTRA_CMD) ?: run { finish(); return }
        val (title, msg, yes) = when (cmd) {
            Widgets.CMD_UNLOCK -> Triple("Unlock the car?", "All doors will unlock.", "Unlock")
            "trunk" -> Triple("Open the trunk?", "The tailgate will open.", "Open")
            else -> Triple("Are you sure?", "", "Yes")
        }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(title)
            .setMessage(msg)
            .setPositiveButton(yes) { _, _ -> Widgets.run(this, cmd); finish() }
            .setNegativeButton("Cancel") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }
}
