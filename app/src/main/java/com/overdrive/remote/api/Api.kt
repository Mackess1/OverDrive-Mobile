package com.overdrive.remote.api

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.overdrive.remote.Prefs
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ApiException(val code: Int, message: String) : IOException(message)

/**
 * Talks to the OverDrive HTTP server running on the car's head unit.
 * Auth: POST /auth/token {token} returns a JWT (valid 1 year) that goes in
 * "Authorization: Bearer ..." on every other call.
 * All calls are blocking: run them off the main thread.
 */
class Api(private val prefs: Prefs) {

    private var activeBase: String? = null

    private fun bases(): List<String> =
        listOf(prefs.baseUrl, prefs.fallbackUrl).filter { it.isNotEmpty() }.distinct()

    /** Base URL that last worked; used for video/stream URLs. */
    fun currentBase(): String = activeBase ?: prefs.baseUrl

    /** Headers that stop tunnel services showing their browser warning pages instead of the API. */
    private val tunnelHeaders = mapOf(
        "skip_zrok_interstitial" to "true",          // zrok
        "ngrok-skip-browser-warning" to "true",      // ngrok
        "bypass-tunnel-reminder" to "true",          // localtunnel
        "X-Pinggy-No-Screen" to "true",              // pinggy
    )

    fun authHeaders(): Map<String, String> =
        tunnelHeaders + prefs.extraHeaderMap() + mapOf("Authorization" to "Bearer ${prefs.jwt}")

    private fun open(base: String, path: String, method: String, timeoutMs: Int): HttpURLConnection {
        val c = URL(base + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 8000
        c.readTimeout = timeoutMs
        c.setRequestProperty("Accept", "application/json")
        c.setRequestProperty("User-Agent", "OverDriveRemote/1.0")
        val h = if (prefs.jwt.isNotEmpty()) authHeaders() else authHeaders() - "Authorization"
        h.forEach { (k, v) -> c.setRequestProperty(k, v) }
        return c
    }

    private fun request(path: String, method: String, body: JSONObject?, timeoutMs: Int): JSONObject {
        var lastError: Exception? = null
        val order = (listOfNotNull(activeBase) + bases()).distinct()
        if (order.isEmpty()) throw ApiException(0, "No car address set")
        for (base in order) {
            try {
                val c = open(base, path, method, timeoutMs)
                if (body != null) {
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json")
                    c.outputStream.use { it.write(body.toString().toByteArray()) }
                }
                val code = c.responseCode
                val stream = if (code in 200..299) c.inputStream else c.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
                c.disconnect()
                activeBase = base
                if (code == 401) throw ApiException(401, "Session expired - sign in again")
                if (code !in 200..299) throw ApiException(code, "HTTP $code")
                return if (text.trimStart().startsWith("{")) JSONObject(text) else JSONObject().put("raw", text)
            } catch (e: ApiException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw ApiException(0, friendly(lastError))
    }

    private fun friendly(e: Exception?): String = when (e) {
        is java.net.UnknownHostException -> "Can't find the car's address. Check the tunnel URL."
        is java.net.SocketTimeoutException -> "The car didn't answer in time. It may be asleep or offline."
        is java.net.ConnectException -> "Can't connect to the car."
        null -> "Unknown error"
        else -> e.message ?: e.javaClass.simpleName
    }

    fun get(path: String, timeoutMs: Int = 15000) = request(path, "GET", null, timeoutMs)
    fun post(path: String, body: JSONObject? = JSONObject(), timeoutMs: Int = 20000) =
        request(path, "POST", body, timeoutMs)

    fun getBitmap(path: String, maxWidth: Int = 640): Bitmap? {
        for (base in (listOfNotNull(activeBase) + bases()).distinct()) {
            try {
                val c = open(base, path, "GET", 15000)
                if (c.responseCode != 200) { c.disconnect(); continue }
                val bytes = c.inputStream.use { it.readBytes() }
                c.disconnect()
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                var sample = 1
                while (o.outWidth / (sample * 2) >= maxWidth) sample *= 2
                return BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                    BitmapFactory.Options().apply { inSampleSize = sample })
            } catch (_: Exception) { }
        }
        return null
    }

    // ---------- Auth ----------

    /** Builds the login token using the server's current ID, just like the web login. */
    fun login(accessCode: String) {
        prefs.jwt = ""
        prefs.deviceId = ""
        val code = accessCode.trim().lowercase(java.util.Locale.ROOT)
        if (code.isEmpty()) throw ApiException(0, "Enter the access code.")
        val deviceId = get("/auth/status").optString("deviceId").trim()
        if (deviceId.isEmpty() || deviceId == "unknown" || deviceId == "null") {
            throw ApiException(0, "Couldn't read the car's device ID. Check the car address and try again.")
        }
        val fullToken = if (code.startsWith("$deviceId-")) code else "$deviceId-$code"
        val r = post("/auth/token", JSONObject().put("token", fullToken))
        if (!r.optBoolean("success")) throw ApiException(403, r.optString("error", "Invalid token"))
        val jwt = r.optString("jwt")
        if (jwt.isBlank() || jwt == "null") throw ApiException(0, "The car didn't return a login session. Try again.")
        prefs.deviceId = deviceId
        prefs.jwt = jwt
    }

    // ---------- Reads ----------

    fun vehicleState() = get("/api/vehicle/state")
    fun status() = get("/status")
    fun sentryStatus() = get("/api/surveillance/status")
    fun gps() = get("/api/gps")
    fun recordings(page: Int, type: String?, pageSize: Int = 20): JSONObject {
        val t = if (type.isNullOrEmpty()) "" else "&type=$type"
        return get("/api/recordings?page=$page&pageSize=$pageSize$t")
    }
    fun recordingStats() = get("/api/recordings/stats")
    fun chargeCap() = get("/api/vehicle/charge-cap")

    // ---------- Commands (long timeouts: some go through the BYD cloud) ----------

    fun lock() = post("/api/vehicle/lock", timeoutMs = 60000)
    fun unlock() = post("/api/vehicle/unlock", timeoutMs = 60000)
    fun findCar() = post("/api/vehicle/find-car", timeoutMs = 60000)
    fun flash() = post("/api/vehicle/flash", timeoutMs = 60000)
    fun trunk(action: String) = post("/api/vehicle/trunk", JSONObject().put("action", action), 60000)

    /** area 0 = all, 1-4 = LF/RF/LR/RR; command 1 open, 2 close, 3 stop. */
    fun windows(area: Int, command: Int) =
        post("/api/vehicle/window", JSONObject().put("area", area).put("command", command), 60000)
    fun windowPercent(area: Int, percent: Int) =
        post("/api/vehicle/window", JSONObject().put("area", area).put("targetPercent", percent), 60000)

    fun climateOn(temp: Int) = post("/api/vehicle/climate", JSONObject().put("action", "power_on").put("temp", temp), 60000)
    fun climateOff() = post("/api/vehicle/climate", JSONObject().put("action", "power_off"), 60000)
    fun climateTemp(temp: Int) = post("/api/vehicle/climate", JSONObject().put("action", "set_temp").put("temp", temp), 60000)
    fun climateFan(fan: Int) = post("/api/vehicle/climate", JSONObject().put("action", "set_fan").put("fan", fan), 60000)

    /** position 1 = driver, 2 = passenger. Full seat state is sent, as the cloud command needs it. */
    fun seat(action: String, position: Int, level: Int, dh: Int, dv: Int, ph: Int, pv: Int) =
        post("/api/vehicle/seat", JSONObject()
            .put("action", action).put("position", position).put("level", level)
            .put("driverHeat", dh).put("driverVent", dv)
            .put("passengerHeat", ph).put("passengerVent", pv), 60000)

    fun lights(target: String, enable: Boolean) =
        post("/api/vehicle/lights", JSONObject().put("target", target).put("enable", enable))
    fun batteryHeat(enabled: Boolean) =
        post("/api/vehicle/battery-heat", JSONObject().put("enabled", enabled), 60000)

    fun sentryEnable() = post("/api/surveillance/enable")
    fun sentryDisable() = post("/api/surveillance/disable")

    fun streamEnable() = post("/api/stream/enable")
    fun streamView(mode: Int) = post("/api/stream/view/$mode")
    fun streamQuality(q: String) = post("/api/stream/quality/$q")

    companion object {
        /** True when a command response says it worked. */
        fun ok(r: JSONObject): Boolean =
            r.optBoolean("success", false) || r.optBoolean("commandSuccess", false)

        fun message(r: JSONObject, fallback: String): String =
            r.optString("error").ifEmpty { r.optString("message").ifEmpty { fallback } }
    }
}
