package com.overdrive.remote

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.overdrive.remote.api.Api
import com.overdrive.remote.api.CarSnapshot
import com.overdrive.remote.widget.Widgets
import org.json.JSONObject
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Shared entry point for fetching state and sending commands, used by the app and the widgets. */
object CarRepo {
    val io = Executors.newCachedThreadPool()
    val main = Handler(Looper.getMainLooper())

    private val listeners = mutableSetOf<(CarSnapshot) -> Unit>()

    fun prefs(ctx: Context) = Prefs(ctx)
    fun api(ctx: Context) = Api(Prefs(ctx))

    fun cached(ctx: Context): CarSnapshot? {
        val s = Prefs(ctx).cachedSnapshot
        if (s.isEmpty()) return null
        return try { CarSnapshot.fromCache(JSONObject(s)) } catch (_: Exception) { null }
    }

    fun addListener(l: (CarSnapshot) -> Unit) { listeners += l }
    fun removeListener(l: (CarSnapshot) -> Unit) { listeners -= l }

    /**
     * Blocking: fetches the three status endpoints in parallel, caches the
     * merged result and pushes it to widgets and open screens.
     */
    fun refreshBlocking(ctx: Context): CarSnapshot {
        val app = ctx.applicationContext
        val api = api(app)
        val fState = io.submit(Callable { runCatching { api.vehicleState() } })
        val fStatus = io.submit(Callable { runCatching { api.status() } })
        val fSentry = io.submit(Callable { runCatching { api.sentryStatus() } })
        val state = fState.get(40, TimeUnit.SECONDS)
        val status = fStatus.get(40, TimeUnit.SECONDS)
        val sentry = fSentry.get(40, TimeUnit.SECONDS)
        if (state.isFailure && status.isFailure) {
            throw (state.exceptionOrNull() ?: status.exceptionOrNull() ?: Exception("Refresh failed"))
        }
        val snap = CarSnapshot.fromApi(state.getOrNull(), status.getOrNull(), sentry.getOrNull())
        runCatching { VehicleProfile.refresh(app, api) }
        Prefs(app).cachedSnapshot = snap.toJson().toString()
        Widgets.updateAll(app)
        main.post { listeners.toList().forEach { it(snap) } }
        return snap
    }

    /** Async refresh with callbacks on the main thread. */
    fun refresh(ctx: Context, onDone: (CarSnapshot?, Exception?) -> Unit = { _, _ -> }) {
        val app = ctx.applicationContext
        io.execute {
            try {
                val s = refreshBlocking(app)
                main.post { onDone(s, null) }
            } catch (e: Exception) {
                main.post { onDone(null, e) }
            }
        }
    }

    /**
     * Runs a command off the main thread, then refreshes state a few seconds
     * later so the UI reflects what the car actually did.
     */
    fun command(ctx: Context, label: String, block: (Api) -> JSONObject, onDone: (Boolean, String) -> Unit) {
        val app = ctx.applicationContext
        io.execute {
            val (ok, msg) = try {
                val r = block(api(app))
                if (Api.ok(r)) true to "$label: done" else false to "$label: ${Api.message(r, "failed")}"
            } catch (e: Exception) {
                false to "$label: ${e.message}"
            }
            main.post { onDone(ok, msg) }
            try {
                Thread.sleep(3500)
                refreshBlocking(app)
            } catch (_: Exception) { }
        }
    }
}
