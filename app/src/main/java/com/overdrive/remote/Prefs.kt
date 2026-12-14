package com.overdrive.remote

import android.content.Context
import android.content.SharedPreferences

/** Small wrapper around SharedPreferences for connection details and cached state. */
class Prefs(context: Context) {
    private val app = context.applicationContext
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("odremote", Context.MODE_PRIVATE)

    /** Base URL of the car, e.g. https://abc123.share.zrok.io (no trailing slash). */
    var baseUrl: String
        get() = sp.getString("baseUrl", "") ?: ""
        set(v) = sp.edit().putString("baseUrl", normalizeUrl(v)).apply()

    /** Optional second URL used when the first one fails (e.g. LAN address). */
    var fallbackUrl: String
        get() = sp.getString("fallbackUrl", "") ?: ""
        set(v) = sp.edit().putString("fallbackUrl", normalizeUrl(v)).apply()

    var jwt: String
        get() = sp.getString("jwt", "") ?: ""
        set(v) = sp.edit().putString("jwt", v).apply()

    var deviceId: String
        get() = sp.getString("deviceId", "") ?: ""
        set(v) = sp.edit().putString("deviceId", v).apply()

    /** Last good combined snapshot as JSON, used by widgets and for instant startup. */
    var cachedSnapshot: String
        get() = sp.getString("snapshot", "") ?: ""
        set(v) = sp.edit().putString("snapshot", v).apply()

    /**
     * Extra HTTP headers sent with every request, one "Name: value" per line.
     * For tunnels with their own login, e.g. Cloudflare Access service tokens.
     */
    var extraHeaders: String
        get() = sp.getString("extraHeaders", "") ?: ""
        set(v) = sp.edit().putString("extraHeaders", v.trim()).apply()

    fun extraHeaderMap(): Map<String, String> = extraHeaders.lines()
        .mapNotNull { l -> val i = l.indexOf(':'); if (i <= 0) null else l.substring(0, i).trim() to l.substring(i + 1).trim() }
        .filter { it.first.isNotEmpty() }.toMap()

    var climateTemp: Int
        get() = sp.getInt("climateTemp", 22)
        set(v) = sp.edit().putInt("climateTemp", v.coerceIn(17, 33)).apply()

    var streamQuality: String
        get() = sp.getString("streamQuality", "MEDIUM") ?: "MEDIUM"
        set(v) = sp.edit().putString("streamQuality", v).apply()

    /** Widget refresh interval in minutes (Android allows 15 minimum). */
    var refreshMinutes: Int
        get() = sp.getInt("refreshMinutes", 30)
        set(v) = sp.edit().putInt("refreshMinutes", v.coerceAtLeast(15)).apply()

    var confirmUnlock: Boolean
        get() = sp.getBoolean("confirmUnlock", true)
        set(v) = sp.edit().putBoolean("confirmUnlock", v).apply()

    val isConfigured: Boolean get() = baseUrl.isNotEmpty() && jwt.isNotEmpty()

    var vehicleModel: String
        get() = sp.getString("vehicleModel", "") ?: ""
        set(v) = sp.edit().putString("vehicleModel", v).apply()
    var vehicleName: String
        get() = sp.getString("vehicleName", "") ?: ""
        set(v) = sp.edit().putString("vehicleName", v).apply()

    fun signOut() {
        sp.edit().remove("jwt").remove("snapshot").remove("vehicleModel").remove("vehicleName").remove("deviceId").apply()
        java.io.File(app.filesDir, "vehicle.png").delete()
        android.webkit.CookieManager.getInstance().removeAllCookies(null)
        android.webkit.WebStorage.getInstance().deleteAllData()
    }

    companion object {
        private val IP = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

        /**
         * Accepts any tunnel URL (zrok, Cloudflare, ngrok, Tailscale, localtunnel, pinggy, own domain)
         * or a LAN address. Hostnames default to https; IPs, .local names and localhost
         * default to http on OverDrive's port 8080.
         */
        fun normalizeUrl(raw: String): String {
            var u = raw.trim()
            if (u.isEmpty()) return ""
            if (!u.startsWith("http://") && !u.startsWith("https://")) {
                val hostPort = u.substringBefore("/")
                val host = hostPort.substringBefore(":")
                val isLan = IP.matches(host) || host.endsWith(".local") || host == "localhost" || !host.contains(".")
                u = if (isLan) {
                    val hp = if (hostPort.contains(":")) hostPort else "$hostPort:8080"
                    "http://" + hp + u.removePrefix(hostPort)
                } else "https://$u"
            }
            while (u.endsWith("/")) u = u.dropLast(1)
            return u
        }
    }
}
