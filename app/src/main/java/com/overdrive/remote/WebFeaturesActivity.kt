package com.overdrive.remote

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.*
import android.widget.LinearLayout
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
import com.overdrive.remote.ui.Ui

/** Hosts the car's own feature pages with the existing session. No native JS bridge. */
class WebFeaturesActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var base: Uri
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private var target = ""
    private var session = ""
    private var pageFailed = false
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val timeout = Runnable {
        status.text = "Still loading. Tap Reload to retry, or use your browser."
        status.visibility = View.VISIBLE
    }
    private fun sameOrigin(u: Uri) = u.scheme == base.scheme && u.host == base.host && u.port == base.port
    private fun loadPage() {
        pageFailed = false
        status.text = "Loading car features…"
        status.visibility = View.VISIBLE
        progress.visibility = View.VISIBLE
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, 20_000)
        web.loadUrl(target, com.overdrive.remote.api.Api(Prefs(this)).authHeaders() + ("Authorization" to "Bearer $session"))
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        if (!prefs.isConfigured) { finish(); return }
        base = Uri.parse(prefs.baseUrl)
        session = prefs.jwt
        val root = Ui.vbox(this)
        root.setBackgroundColor(Ui.BG)
        val bar = Ui.hbox(this)
        bar.addView(Ui.button(this, "‹ Back", false) { if (web.canGoBack()) web.goBack() else finish() }, Ui.lp(this, 0, weight = 1f))
        bar.addView(Ui.button(this, "Reload", false) { loadPage() }, Ui.lp(this, 0, weight = 1f))
        bar.addView(Ui.button(this, "Browser", false) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
        }, Ui.lp(this, 0, weight = 1f))
        root.addView(bar, LinearLayout.LayoutParams(-1, -2))
        status = Ui.text(this, "Loading car features…", 13f, Ui.MUTED)
        root.addView(status, Ui.lp(this, top = 6, bottom = 6, start = 12, end = 12))
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { isIndeterminate = true }
        root.addView(progress, LinearLayout.LayoutParams(-1, Ui.dp(this, 3)))
        web = WebView(this)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (sameOrigin(u)) return false
                if (request.isForMainFrame && u.scheme in listOf("https", "http"))
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, u)) }
                return true
            }
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                // WebView's loadUrl headers do not cover the scripts, styles, and API GETs.
                // Send the tunnel bypass and session only to the configured car origin.
                if (request.isForMainFrame || request.method != "GET" || !sameOrigin(request.url)) return null
                return try {
                    val c = URL(request.url.toString()).openConnection() as HttpURLConnection
                    c.instanceFollowRedirects = false
                    c.connectTimeout = 8000; c.readTimeout = 15000
                    request.requestHeaders.forEach { (key, value) ->
                        if (!key.equals("Accept-Encoding", true)) c.setRequestProperty(key, value)
                    }
                    // tunnel bypass headers (zrok, ngrok, localtunnel, pinggy) + any custom headers
                    (com.overdrive.remote.api.Api(Prefs(this@WebFeaturesActivity)).authHeaders() +
                        ("Authorization" to "Bearer $session")).forEach { (k, v) -> c.setRequestProperty(k, v) }
                    val code = c.responseCode
                    if (code in 300..399) { c.disconnect(); null } else {
                        val type = c.contentType.orEmpty().substringBefore(';').ifBlank { "application/octet-stream" }
                        val stream = if (code in 200..299) c.inputStream else c.errorStream
                        val data = object : java.io.FilterInputStream(stream ?: java.io.ByteArrayInputStream(byteArrayOf())) {
                            override fun close() { try { super.close() } finally { c.disconnect() } }
                        }
                        val headers = c.headerFields.filterKeys { it != null }.mapValues { it.value.joinToString(", ") }
                        WebResourceResponse(type, "UTF-8", code, c.responseMessage?.takeIf { it.isNotBlank() } ?: "Response", headers, data)
                    }
                } catch (_: Exception) { null }
            }
            override fun onPageFinished(view: WebView, url: String) {
                handler.removeCallbacks(timeout)
                progress.visibility = View.GONE
                if (!pageFailed && sameOrigin(Uri.parse(url))) {
                    view.evaluateJavascript("localStorage.setItem('byd_jwt', ${JSONObject.quote(session)});", null)
                    status.text = if (Uri.parse(url).path == "/login.html") "Session not accepted. Sign in here or reconnect in the app." else ""
                    status.visibility = if (status.text.isEmpty()) View.GONE else View.VISIBLE
                }
            }
            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (request.isForMainFrame) {
                    pageFailed = true
                    status.text = "Car page returned HTTP ${response.statusCode}. Tap Reload or Browser."
                    status.visibility = View.VISIBLE
                }
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) {
                    pageFailed = true
                    handler.removeCallbacks(timeout)
                    progress.visibility = View.GONE
                    status.text = "Couldn't load the car page. Check the connection and tap Reload or Browser."
                    status.visibility = View.VISIBLE
                }
            }
        }
        web.webChromeClient = WebChromeClient()
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        val page = intent.getStringExtra("page")?.takeIf { it in pages.map { p -> p.second } } ?: "/"
        target = prefs.baseUrl + page
        val cookies = CookieManager.getInstance()
        cookies.setAcceptCookie(true)
        cookies.setAcceptThirdPartyCookies(web, false)
        cookies.setCookie(prefs.baseUrl, "byd_session=${prefs.jwt}; Path=/; SameSite=Lax" +
            if (base.scheme == "https") "; Secure" else "") {
            loadPage()
        }
    }
    @Deprecated("Deprecated in Java") override fun onBackPressed() { if (web.canGoBack()) web.goBack() else finish() }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); if (::web.isInitialized) web.destroy(); super.onDestroy() }
    companion object {
        val pages = listOf("Full web dashboard" to "/", "Vehicle & model" to "/vehicle-control.html",
            "Charging" to "/charging.html", "Trips" to "/trips.html", "Sentry & surveillance" to "/surveillance.html",
            "Recording" to "/recording.html", "Events" to "/events.html", "Parking" to "/parking.html",
            "Automations" to "/automations.html", "Notifications" to "/notifications.html",
            "Storage" to "/storage.html", "Remote access" to "/remote-access.html", "Network" to "/network.html",
            "BYD cloud" to "/byd-cloud.html", "Seat positions" to "/seat-positions.html", "Road sense" to "/road-sense.html",
            "Assistant" to "/assistant.html", "ABRP" to "/abrp.html", "MQTT" to "/mqtt.html",
            "Telegram" to "/telegram.html", "WireGuard" to "/wireguard.html", "Sessions" to "/sessions.html",
            "Key mapping" to "/key-mapping.html", "Performance" to "/performance.html", "About & updates" to "/about.html")
    }
}
