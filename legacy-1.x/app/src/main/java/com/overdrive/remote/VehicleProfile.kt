package com.overdrive.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.overdrive.remote.api.Api
import java.io.File
import java.net.URLEncoder

/** The model selected by the car, never the web renderer's default model. */
object VehicleProfile {
    private var lastChecked = 0L
    private var lastBase = ""
    fun name(ctx: Context): String = Prefs(ctx).vehicleName.ifBlank { "Connected car" }
    fun image(ctx: Context): Bitmap? {
        val prefs = Prefs(ctx)
        val model = (prefs.vehicleModel + " " + prefs.vehicleName).lowercase().filter { it.isLetterOrDigit() }
        if (model.contains("atto3evo")) {
            return BitmapFactory.decodeResource(ctx.resources, R.drawable.atto3_evo_black,
                BitmapFactory.Options().apply { inSampleSize = 2 })
        }
        return BitmapFactory.decodeFile(File(ctx.filesDir, "vehicle.png").path)
    }

    @Synchronized fun refresh(ctx: Context, api: Api) {
        val p = Prefs(ctx)
        if (lastBase == p.baseUrl && System.currentTimeMillis() - lastChecked < 60_000) return
        val selected = api.get("/api/models/selected")
        lastBase = p.baseUrl
        lastChecked = System.currentTimeMillis()
        val id = selected.optString("selectedModelId").ifBlank {
            if (selected.optString("modelSource") == "unset") "" else selected.optString("modelId")
        }
        if (id != p.vehicleModel) {
            File(ctx.filesDir, "vehicle.png").delete()
            p.vehicleModel = id
            p.vehicleName = ""
        }
        if (id.isBlank()) return
        val models = api.get("/api/models/manifest").optJSONArray("models")
        p.vehicleName = (0 until (models?.length() ?: 0)).mapNotNull { models?.optJSONObject(it) }
            .firstOrNull { it.optString("id") == id }?.optString("name")?.takeIf { it.isNotBlank() } ?: id
        if (image(ctx) == null) {
            api.getBitmap("/api/models/art?id=" + URLEncoder.encode(id, "UTF-8"), 600)?.let { bitmap ->
                val tmp = File(ctx.filesDir, "vehicle.tmp")
                tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                tmp.renameTo(File(ctx.filesDir, "vehicle.png"))
            }
        }
    }
}
