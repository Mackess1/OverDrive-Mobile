package com.overdrive.remote.alive;

import android.util.Base64;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Map;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** A small two-way WebSocket for talking and listening through the car. (live.WsClient only receives.) */
final class Ws {
    interface On { void text(JSONObject j) throws Exception; void data(byte[] b) throws Exception; }

    private static final int MAX = 1 << 20;
    private final SecureRandom rnd = new SecureRandom();
    private volatile Socket socket;
    private volatile boolean closed;
    private DataInputStream in;
    private OutputStream out;

    /** Blocking; call off the main thread. base is the car's http(s) address. */
    void open(String base, String path, Map<String, String> headers) throws Exception {
        URI u = new URI(base);
        boolean tls = "https".equalsIgnoreCase(u.getScheme());
        int port = u.getPort() > 0 ? u.getPort() : tls ? 443 : 80;
        Socket s = new Socket();
        socket = s;
        s.connect(new InetSocketAddress(u.getHost(), port), 10000);
        s.setTcpNoDelay(true);
        s.setSoTimeout(20000);
        if (tls) {
            SSLSocket t = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(s, u.getHost(), port, true);
            socket = s = t;
            t.startHandshake();
            if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(u.getHost(), t.getSession())) throw new IOException("Certificate doesn't match the car's address");
        }
        if (closed) { close(); throw new IOException("Closed"); }
        in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
        out = s.getOutputStream();
        byte[] key = new byte[16];
        rnd.nextBytes(key);
        StringBuilder h = new StringBuilder("GET ").append(path).append(" HTTP/1.1\r\nHost: ").append(u.getHost());
        if (u.getPort() > 0) h.append(':').append(port);
        h.append("\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: ").append(Base64.encodeToString(key, Base64.NO_WRAP)).append("\r\n");
        for (Map.Entry<String, String> e : headers.entrySet()) h.append(e.getKey()).append(": ").append(e.getValue()).append("\r\n");
        out.write(h.append("\r\n").toString().getBytes(StandardCharsets.UTF_8));
        out.flush();
        String status = line();
        for (String l = line(); !l.isEmpty(); l = line()) { /* headers */ }
        if (!status.contains(" 101")) throw new IOException(status.contains(" 401") || status.contains(" 403") ? "The car refused the audio connection" : "The car can't open an audio connection");
        s.setSoTimeout(40000); // the car is silent while you talk, for up to 30 seconds
    }

    private String line() throws IOException {
        StringBuilder b = new StringBuilder();
        for (int x = in.readUnsignedByte(); x != '\n'; x = in.readUnsignedByte()) {
            if (x != '\r') b.append((char) x);
            if (b.length() > 8192) throw new IOException("Bad answer");
        }
        return b.toString();
    }

    void send(JSONObject j) throws IOException { frame(1, j.toString().getBytes(StandardCharsets.UTF_8), -1); }
    void send(byte[] pcm, int n) throws IOException { frame(2, pcm, n); }

    private synchronized void frame(int op, byte[] b, int len) throws IOException {
        int n = len < 0 ? b.length : len;
        byte[] f = new byte[n + 8];
        int at = 0;
        f[at++] = (byte) (0x80 | op);
        if (n < 126) f[at++] = (byte) (0x80 | n);
        else { f[at++] = (byte) (0x80 | 126); f[at++] = (byte) (n >> 8); f[at++] = (byte) n; } // frames stay under 64 KB
        byte[] mask = new byte[4];
        rnd.nextBytes(mask);
        for (byte m : mask) f[at++] = m;
        for (int i = 0; i < n; i++) f[at++] = (byte) (b[i] ^ mask[i & 3]);
        out.write(f, 0, at);
        out.flush();
    }

    /** Reads until either side closes. */
    void loop(On on) throws Exception {
        while (!closed) {
            int a = in.readUnsignedByte(), b = in.readUnsignedByte(), op = a & 15;
            long n = b & 127;
            if (n == 126) n = in.readUnsignedShort(); else if (n == 127) n = in.readLong();
            if (n < 0 || n > MAX || (b & 128) != 0 || (a & 128) == 0) throw new IOException("Bad frame");
            byte[] p = new byte[(int) n];
            in.readFully(p);
            if (op == 8) return;
            if (op == 9) frame(10, p, -1);
            else if (op == 1) on.text(new JSONObject(new String(p, StandardCharsets.UTF_8)));
            else if (op == 2) on.data(p);
        }
    }

    /** Safe on any thread: closing a TLS socket can write, so it runs on its own. */
    void close() {
        closed = true;
        final Socket s = socket;
        if (s != null) new Thread(() -> { try { s.close(); } catch (IOException ignored) {} }).start();
    }
}
