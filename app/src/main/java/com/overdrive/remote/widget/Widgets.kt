package com.overdrive.remote.widget

import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.overdrive.remote.CarRepo
import com.overdrive.remote.MainActivity
import com.overdrive.remote.Prefs
import com.overdrive.remote.R
import com.overdrive.remote.api.CarSnapshot
import com.overdrive.remote.ui.ConfirmActivity
import com.overdrive.remote.ui.Ui
import kotlin.math.roundToInt

/** Renders all three widget types from the cached snapshot and handles their buttons. */
object Widgets {
    const val ACTION = "com.overdrive.remote.WIDGET_ACTION"
    const val EXTRA_CMD = "cmd"

    const val CMD_REFRESH = "refresh"
    const val CMD_LOCK = "lock"
    const val CMD_UNLOCK = "unlock"
    const val CMD_CLIMATE = "climate"
    const val CMD_SENTRY = "sentry"

    private const val JOB_ID = 4711

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val snap = CarRepo.cached(ctx)
        for (cls in listOf(BatteryWidget::class.java, ControlsWidget::class.java, StatusWidget::class.java)) {
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids.isEmpty()) continue
            for (id in ids) {
                val layout = when(cls) {
                    BatteryWidget::class.java -> R.layout.widget_battery
                    ControlsWidget::class.java -> R.layout.widget_controls
                    else -> R.layout.widget_status
                }
                mgr.updateAppWidget(id, render(ctx, snap, id, layout))
            }
        }
    }

    fun hasAnyWidget(ctx: Context): Boolean {
        val mgr = AppWidgetManager.getInstance(ctx)
        return listOf(BatteryWidget::class.java, ControlsWidget::class.java, StatusWidget::class.java)
            .any { mgr.getAppWidgetIds(ComponentName(ctx, it)).isNotEmpty() }
    }

    // ---------- Pending intents ----------

    private fun openApp(ctx: Context): PendingIntent =
        PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun cmd(ctx: Context, c: String, req: Int): PendingIntent =
        PendingIntent.getBroadcast(ctx, req, Intent(ctx, WidgetActionReceiver::class.java)
            .setAction(ACTION).putExtra(EXTRA_CMD, c),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun confirm(ctx: Context, c: String, req: Int): PendingIntent =
        PendingIntent.getActivity(ctx, req, Intent(ctx, ConfirmActivity::class.java)
            .putExtra(EXTRA_CMD, c)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    // ---------- Formatting ----------

    private fun rangeText(s: CarSnapshot?): String =
        if (s?.rangeKm == null) "-- km" else "${s.rangeKm} ${s.distanceUnit}"

    private fun updatedText(s: CarSnapshot?): String = if (s == null) "Not synced" else Ui.agoText(s.updatedAt)

    fun render(ctx: Context, s: CarSnapshot?, widgetId: Int, layout: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, layout)
        val style = WidgetStyle(ctx, widgetId)
        v.setImageViewBitmap(R.id.widget_background, style.background())
        v.setTextViewText(R.id.car_name, com.overdrive.remote.VehicleProfile.name(ctx))
        v.setTextViewText(R.id.range, rangeText(s))
        v.setTextViewText(R.id.soc, "⚡ " + (s?.soc?.roundToInt()?.let { "$it%" } ?: "—%") + if(s?.charging == true) " · Charging" else "")
        v.setTextViewText(R.id.btn_refresh, "↻ " + updatedText(s))
        com.overdrive.remote.VehicleProfile.image(ctx)?.let { v.setImageViewBitmap(R.id.car_art, it) }
        v.setOnClickPendingIntent(R.id.root, openApp(ctx))
        v.setOnClickPendingIntent(R.id.btn_refresh, cmd(ctx, CMD_REFRESH, 10))
        val settings = PendingIntent.getActivity(ctx, 10000 + widgetId,
            Intent(ctx, WidgetConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        v.setOnClickPendingIntent(R.id.widget_settings, settings)
        if(layout != R.layout.widget_battery) {
            val buttons = listOf(R.id.action_0, R.id.action_1, R.id.action_2, R.id.action_3)
            val icons = listOf(R.id.action_icon_0, R.id.action_icon_1, R.id.action_icon_2, R.id.action_icon_3)
            val labels = listOf(R.id.action_label_0, R.id.action_label_1, R.id.action_label_2, R.id.action_label_3)
            repeat(4) { slot ->
                val action = style.action(slot)
                v.setImageViewResource(icons[slot], WidgetStyle.icon(action))
                v.setTextViewText(labels[slot], when(action) {
                    "climate" -> if(s?.acOn == true) "AC on" else "Climate"
                    "sentry" -> if(s?.sentryEnabled == true) "Armed" else "Sentry"
                    "find" -> "Find car"; "trunk" -> "Trunk"; "flash" -> "Lights"
                    else -> action.replaceFirstChar { it.uppercase() }
                })
                val active = (action == "lock" && s?.lockOverall == 1) || (action == "unlock" && s?.lockOverall == 2) || (action == "climate" && s?.acOn == true)
                v.setInt(icons[slot], "setColorFilter", if(active) 0xFF138D73.toInt() else 0xFF243C48.toInt())
                val req = 20000 + widgetId * 10 + slot
                val pi = if(action == "trunk" || (action == CMD_UNLOCK && Prefs(ctx).confirmUnlock)) confirm(ctx, action, req) else cmd(ctx, action, req)
                v.setOnClickPendingIntent(buttons[slot], pi)
            }
        }
        return v
    }

    // ---------- Background refresh ----------

    fun schedule(ctx: Context) {
        val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        if (!hasAnyWidget(ctx)) { js.cancel(JOB_ID); return }
        val minutes = Prefs(ctx).refreshMinutes.toLong()
        val job = JobInfo.Builder(JOB_ID, ComponentName(ctx, RefreshJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(minutes * 60_000L)
            .setPersisted(true)
            .build()
        js.schedule(job)
    }

    /** Runs a widget button command. */
    fun run(ctx: Context, command: String) {
        val app = ctx.applicationContext
        if (!Prefs(app).isConfigured) {
            Toast.makeText(app, "Open OverDrive Remote to connect first", Toast.LENGTH_SHORT).show()
            return
        }
        val snap = CarRepo.cached(app)
        val toast: (Boolean, String) -> Unit = { _, msg -> Toast.makeText(app, msg, Toast.LENGTH_SHORT).show() }
        when (command) {
            CMD_REFRESH -> {
                Toast.makeText(app, "Refreshing…", Toast.LENGTH_SHORT).show()
                CarRepo.refresh(app) { _, e -> if (e != null) Toast.makeText(app, e.message, Toast.LENGTH_SHORT).show() }
            }
            "find" -> CarRepo.command(app, "Find car", { it.findCar() }, toast)
            "flash" -> CarRepo.command(app, "Flash lights", { it.flash() }, toast)
            "trunk" -> CarRepo.command(app, "Trunk", { it.trunk("open") }, toast)
            CMD_LOCK -> { Toast.makeText(app, "Locking…", Toast.LENGTH_SHORT).show(); CarRepo.command(app, "Lock", { it.lock() }, toast) }
            CMD_UNLOCK -> { Toast.makeText(app, "Unlocking…", Toast.LENGTH_SHORT).show(); CarRepo.command(app, "Unlock", { it.unlock() }, toast) }
            CMD_CLIMATE -> {
                val on = snap?.acOn == true
                Toast.makeText(app, if (on) "Turning climate off…" else "Starting climate…", Toast.LENGTH_SHORT).show()
                val t = Prefs(app).climateTemp
                CarRepo.command(app, "Climate", { if (on) it.climateOff() else it.climateOn(t) }, toast)
            }
            CMD_SENTRY -> {
                val on = snap?.sentryEnabled == true
                Toast.makeText(app, if (on) "Disarming sentry…" else "Arming sentry…", Toast.LENGTH_SHORT).show()
                CarRepo.command(app, "Sentry", { if (on) it.sentryDisable() else it.sentryEnable() }, toast)
            }
        }
    }
}

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = intent.getStringExtra(Widgets.EXTRA_CMD) ?: return
        Widgets.run(context, c)
    }
}

abstract class BaseWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Widgets.updateAll(context)
        Widgets.schedule(context)
        if (Prefs(context).isConfigured) {
            val pending = goAsync()
            CarRepo.io.execute {
                try { CarRepo.refreshBlocking(context) } catch (_: Exception) { } finally { pending.finish() }
            }
        }
    }

    override fun onEnabled(context: Context) = Widgets.schedule(context)
    override fun onDisabled(context: Context) = Widgets.schedule(context)
}

class BatteryWidget : BaseWidget()
class ControlsWidget : BaseWidget()
class StatusWidget : BaseWidget()

/** Periodic background refresh (every 15+ minutes, as Android allows). */
class RefreshJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        if (!Prefs(this).isConfigured) return false
        CarRepo.io.execute {
            var retry = false
            try { CarRepo.refreshBlocking(this) } catch (_: Exception) { retry = false }
            jobFinished(params, retry)
        }
        return true
    }
    override fun onStopJob(params: JobParameters) = true
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Widgets.schedule(context)
        Widgets.updateAll(context)
    }
}
