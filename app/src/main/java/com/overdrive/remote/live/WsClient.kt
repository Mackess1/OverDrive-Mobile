package com.overdrive.remote.live

import android.util.Base64
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.security.SecureRandom
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Minimal binary WebSocket client (RFC 6455), enough for OverDrive's /ws video feed.
 * Each complete message from the car is one encoded H.264 access unit.
 * Runs its read loop on the calling thread; call [close] from any thread to stop it.
 */
class WsClient(
    private val url: String,
    private val headers: Map<String, String>,
) {
    @Volatile private var socket: Socket? = null
    @Volatile private var closed = false
    private var out: OutputStream? = null
    private val rnd = SecureRandom()

    fun close() {
        closed = true
        try { out?.let { synchronized(it) { writeFrame(it, 0x8, ByteArray(0)) } } } catch (_: Exception) { }
        try { socket?.close() } catch (_: Exception) { }
    }

    /** Connects and blocks, calling [onMessage] for each binary message, until closed or the connection drops. */
    fun run(onOpen: () -> Unit, onMessage: (ByteArray) -> Unit) {
        val u = URI(url)
        val secure = u.scheme == "wss" || u.scheme == "https"
        val port = if (u.port != -1) u.port else if (secure) 443 else 80
        val host = u.host
        val raw = Socket()
        raw.connect(InetSocketAddress(host, port), 10000)
        raw.tcpNoDelay = true
        raw.soTimeout = 30000
        val s: Socket = if (secure) {
            (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(raw, host, port, true).also { (it as SSLSocket).startHandshake() }
        } else raw
        socket = s
        if (closed) { s.close(); return }

        val key = Base64.encodeToString(ByteArray(16).also { rnd.nextBytes(it) }, Base64.NO_WRAP)
        val path = (u.rawPath.ifEmpty { "/" }) + (u.rawQuery?.let { "?$it" } ?: "")
        val hostHeader = if ((secure && port == 443) || (!secure && port == 80)) host else "$host:$port"
        val req = StringBuilder()
            .append("GET ").append(path).append(" HTTP/1.1\r\n")
            .append("Host: ").append(hostHeader).append("\r\n")
            .append("Upgrade: websocket\r\nConnection: Upgrade\r\n")
            .append("Sec-WebSocket-Key: ").append(key).append("\r\n")
            .append("Sec-WebSocket-Version: 13\r\n")
            .append("User-Agent: OverDriveRemote/1.0\r\n")
        headers.forEach { (k, v) -> req.append(k).append(": ").append(v).append("\r\n") }
        req.append("\r\n")
        val o = s.getOutputStream()
        out = o
        o.write(req.toString().toByteArray())
        o.flush()

        val input = DataInputStream(BufferedInputStream(s.getInputStream(), 65536))
        val status = readLine(input)
        if (!status.contains(" 101")) {
            throw IOException(if (status.contains(" 401")) "Not authorised for live view" else "Live view refused: $status")
        }
        while (readLine(input).isNotEmpty()) { /* skip response headers */ }
        onOpen()

        var message = java.io.ByteArrayOutputStream()
        while (!closed) {
            val b0 = input.readUnsignedByte()
            val b1 = input.readUnsignedByte()
            val fin = (b0 and 0x80) != 0
            val opcode = b0 and 0x0F
            val masked = (b1 and 0x80) != 0
            var len = (b1 and 0x7F).toLong()
            if (len == 126L) len = input.readUnsignedShort().toLong()
            else if (len == 127L) len = input.readLong()
            if (len > 16L * 1024 * 1024) throw IOException("Frame too large")
            val mask = if (masked) ByteArray(4).also { input.readFully(it) } else null
            val payload = ByteArray(len.toInt())
            input.readFully(payload)
            if (mask != null) for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()

            when (opcode) {
                0x0, 0x1, 0x2 -> {
                    if (opcode != 0x0) message = java.io.ByteArrayOutputStream(maxOf(payload.size, 1024))
                    message.write(payload)
                    if (fin) {
                        // Only binary messages carry video; text messages are ignored.
                        if (opcode != 0x1) onMessage(message.toByteArray())
                        message.reset()
                    }
                }
                0x8 -> { closed = true }
                0x9 -> try { synchronized(o) { writeFrame(o, 0xA, payload) } } catch (_: IOException) { } // ping -> pong
                0xA -> { }
            }
        }
        try { s.close() } catch (_: Exception) { }
    }

    private fun readLine(input: DataInputStream): String {
        val sb = StringBuilder()
        while (true) {
            val c = input.read()
            if (c == -1) throw IOException("Connection closed")
            if (c == '\n'.code) break
            if (c != '\r'.code) sb.append(c.toChar())
            if (sb.length > 8192) throw IOException("Bad response")
        }
        return sb.toString()
    }

    /** Client frames must be masked. */
    private fun writeFrame(o: OutputStream, opcode: Int, payload: ByteArray) {
        val header = java.io.ByteArrayOutputStream()
        header.write(0x80 or opcode)
        val n = payload.size
        when {
            n < 126 -> header.write(0x80 or n)
            n < 65536 -> { header.write(0x80 or 126); header.write(n shr 8); header.write(n and 0xFF) }
            else -> { header.write(0x80 or 127); for (i in 7 downTo 0) header.write(((n.toLong() shr (8 * i)) and 0xFF).toInt()) }
        }
        val mask = ByteArray(4).also { rnd.nextBytes(it) }
        header.write(mask)
        val masked = ByteArray(n) { (payload[it].toInt() xor mask[it % 4].toInt()).toByte() }
        o.write(header.toByteArray())
        o.write(masked)
        o.flush()
    }
}
