package com.overdrive.remote.live

import android.media.MediaCodec
import android.media.MediaFormat
import android.view.Surface
import java.nio.ByteBuffer

/**
 * Hardware H.264 decoder for the Annex-B stream that OverDrive sends.
 * Waits for SPS + PPS, reads the frame size from the SPS, then decodes straight to a Surface.
 */
class H264Decoder(
    private val surface: Surface,
    private val onSize: (Int, Int) -> Unit,
) {
    private var codec: MediaCodec? = null
    private var sps: ByteArray? = null
    private var pps: ByteArray? = null
    private var pts = 0L
    private val info = MediaCodec.BufferInfo()
    var framesDecoded = 0L; private set

    fun release() {
        try { codec?.stop() } catch (_: Exception) { }
        try { codec?.release() } catch (_: Exception) { }
        codec = null
    }

    /** Feed one WebSocket message (one access unit, or the SPS/PPS pair). */
    fun feed(au: ByteArray) {
        val nals = splitNals(au)
        var hasPicture = false
        for (n in nals) {
            if (n.isEmpty()) continue
            when (n[0].toInt() and 0x1F) {
                7 -> sps = withStartCode(n)
                8 -> pps = withStartCode(n)
                1, 5 -> hasPicture = true
            }
        }
        if (codec == null) {
            val s = sps; val p = pps
            if (s == null || p == null) return
            start(s, p)
        }
        if (hasPicture) queue(au)
        drain()
    }

    private fun start(s: ByteArray, p: ByteArray) {
        val (w, h) = SpsParser.size(s.copyOfRange(4, s.size)) ?: (1280 to 720)
        onSize(w, h)
        val fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h)
        fmt.setByteBuffer("csd-0", ByteBuffer.wrap(s))
        fmt.setByteBuffer("csd-1", ByteBuffer.wrap(p))
        fmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, maxOf(w * h, 1 shl 20))
        try { fmt.setInteger(MediaFormat.KEY_LOW_LATENCY, 1) } catch (_: Throwable) { }
        val c = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        c.configure(fmt, surface, null, 0)
        c.start()
        codec = c
    }

    private fun queue(au: ByteArray) {
        val c = codec ?: return
        val idx = c.dequeueInputBuffer(20_000)
        if (idx < 0) return // decoder busy: drop this frame rather than add latency
        val buf = c.getInputBuffer(idx) ?: return
        buf.clear()
        if (au.size > buf.capacity()) { c.queueInputBuffer(idx, 0, 0, pts, 0); return }
        buf.put(au)
        pts += 33_333
        c.queueInputBuffer(idx, 0, au.size, pts, 0)
    }

    private fun drain() {
        val c = codec ?: return
        while (true) {
            val idx = c.dequeueOutputBuffer(info, 0)
            when {
                idx >= 0 -> { c.releaseOutputBuffer(idx, true); framesDecoded++ }
                idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val f = c.outputFormat
                    var w = f.getInteger(MediaFormat.KEY_WIDTH)
                    var h = f.getInteger(MediaFormat.KEY_HEIGHT)
                    if (f.containsKey("crop-right") && f.containsKey("crop-left")) {
                        w = f.getInteger("crop-right") - f.getInteger("crop-left") + 1
                        h = f.getInteger("crop-bottom") - f.getInteger("crop-top") + 1
                    }
                    onSize(w, h)
                }
                else -> return
            }
        }
    }

    private fun withStartCode(n: ByteArray) = byteArrayOf(0, 0, 0, 1) + n

    companion object {
        /** Splits an Annex-B buffer into NAL units (without start codes). */
        fun splitNals(b: ByteArray): List<ByteArray> {
            val out = ArrayList<ByteArray>()
            var i = 0
            var start = -1
            while (i + 3 <= b.size) {
                val sc3 = b[i] == 0.toByte() && b[i + 1] == 0.toByte() && b[i + 2] == 1.toByte()
                if (sc3) {
                    if (start >= 0) {
                        var end = i
                        if (end > start && b[end - 1] == 0.toByte()) end-- // 4-byte start code
                        out += b.copyOfRange(start, end)
                    }
                    i += 3
                    start = i
                } else i++
            }
            if (start >= 0 && start < b.size) out += b.copyOfRange(start, b.size)
            if (start < 0 && b.isNotEmpty()) out += b // no start code: treat as one NAL
            return out
        }
    }
}

/** Reads width/height from an H.264 SPS (without start code). */
object SpsParser {
    private class Bits(private val d: ByteArray) {
        var pos = 0
        fun bit(): Int { val v = (d[pos shr 3].toInt() shr (7 - (pos and 7))) and 1; pos++; return v }
        fun bits(n: Int): Int { var v = 0; repeat(n) { v = (v shl 1) or bit() }; return v }
        fun ue(): Int { var z = 0; while (bit() == 0 && z < 31) z++; return (1 shl z) - 1 + bits(z) }
        fun se(): Int { val k = ue(); return if (k and 1 == 1) (k + 1) / 2 else -(k / 2) }
    }

    private fun unescape(n: ByteArray): ByteArray {
        val o = java.io.ByteArrayOutputStream(n.size)
        var zeros = 0
        for (b in n) {
            if (zeros >= 2 && b == 3.toByte()) { zeros = 0; continue }
            o.write(b.toInt())
            zeros = if (b == 0.toByte()) zeros + 1 else 0
        }
        return o.toByteArray()
    }

    fun size(nal: ByteArray): Pair<Int, Int>? = try {
        val r = Bits(unescape(nal))
        r.bits(8) // nal header
        val profile = r.bits(8); r.bits(8); r.bits(8)
        r.ue()
        var chroma = 1
        if (profile in setOf(100, 110, 122, 244, 44, 83, 86, 118, 128, 138, 139, 134, 135)) {
            chroma = r.ue()
            if (chroma == 3) r.bit()
            r.ue(); r.ue(); r.bit()
            if (r.bit() == 1) {
                for (i in 0 until if (chroma != 3) 8 else 12) {
                    if (r.bit() == 1) {
                        var last = 8; var next = 8
                        for (j in 0 until if (i < 6) 16 else 64) {
                            if (next != 0) next = (last + r.se() + 256) % 256
                            last = if (next == 0) last else next
                        }
                    }
                }
            }
        }
        r.ue()
        val pocType = r.ue()
        if (pocType == 0) r.ue()
        else if (pocType == 1) { r.bit(); r.se(); r.se(); repeat(r.ue()) { r.se() } }
        r.ue(); r.bit()
        val wMbs = r.ue() + 1
        val hMapUnits = r.ue() + 1
        val frameMbsOnly = r.bit()
        if (frameMbsOnly == 0) r.bit()
        r.bit()
        var w = wMbs * 16
        var h = (2 - frameMbsOnly) * hMapUnits * 16
        if (r.bit() == 1) {
            val l = r.ue(); val rr = r.ue(); val t = r.ue(); val b = r.ue()
            val cx = if (chroma == 0) 1 else 2
            val cy = (if (chroma == 1) 2 else 1) * (2 - frameMbsOnly)
            w -= (l + rr) * cx
            h -= (t + b) * cy
        }
        if (w in 16..8192 && h in 16..8192) w to h else null
    } catch (_: Exception) { null }
}
