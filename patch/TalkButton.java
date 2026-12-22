package com.overdrive.remote.alive;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.TextView;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.MainActivity;
import com.overdrive.remote.api.Api;

import org.json.JSONException;
import org.json.JSONObject;

import java.net.URLEncoder;

/**
 * Hold to talk through the car, on Communicate and on Home. Letting go, or leaving the page or the app, stops it at once.
 * On Home the button shows the seconds itself, and it waits a moment so that scrolling over it never opens the microphone.
 */
final class TalkButton extends TextView {
    static final int RATE = 16000, MAX_MS = 30000, WAIT_MS = 250;

    interface Note { void say(String s); }

    private final MainActivity c;
    private final Note note;
    private final Runnable begin = this::begin;
    private int idle = Th.TEXT;
    private Talk talk;

    /** @param note where the state goes; null shows it on the button and problems in a short message. */
    TalkButton(MainActivity act, Note note) {
        super(act);
        c = act;
        this.note = note;
        setGravity(Gravity.CENTER);
        setTypeface(note == null ? OdKit.font(false) : android.graphics.Typeface.DEFAULT_BOLD);
        setTextSize(note == null ? 14f : 16f);
        int p = OdKit.dp(c, 14);
        if (note == null) { setMinHeight(OdKit.dp(c, 48)); setPadding(p, OdKit.dp(c, 6), p, OdKit.dp(c, 6)); } else setPadding(p, p, p, p);
        paint(false);
    }

    /** The text colour while it isn't talking, for a page that is light whatever the theme. */
    TalkButton ink(int color) { idle = color; paint(talk != null); return this; }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) { if (note == null) postDelayed(begin, WAIT_MS); else begin(); }
        else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) stop();
        return true;
    }
    @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); if (v != VISIBLE) stop(); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); stop(); }

    private void paint(boolean on) {
        if (note == null) setBackground(on ? OdKit.box(c, CarPage.BAD, 99) : OdKit.outline(c, 0, idle == Th.TEXT ? Th.STROKE : OdKit.alpha(idle, 0x44), 99));
        else {
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            g.setColor(on ? CarPage.BAD : Th.ACCENT);
            setBackground(g);
        }
        setTextColor(on ? 0xFF1A0A0A : note == null ? idle : Th.ON_ACCENT);
        setText(Tr.ts(on ? "Release to stop" : "Hold to talk"));
    }

    private void begin() {
        if (talk != null) return;
        getParent().requestDisallowInterceptTouchEvent(true);
        if (c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            c.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 71);
            problem("Allow the microphone, then hold to talk again");
            return;
        }
        performHapticFeedback(1);
        talk = new Talk();
        paint(true);
        state("Connecting…");
        talk.start();
    }

    void stop() {
        removeCallbacks(begin);
        Talk t = talk;
        if (t == null) return;
        talk = null;
        t.held = false;
        paint(false);
    }

    boolean talking() { return talk != null; }
    private void state(String s) { if (note != null) note.say(s); else setText(Tr.ts(s)); }
    private void problem(String s) { if (note != null) note.say(s); else Tr.makeText(c, s, 1).show(); }

    static String token(Api api) throws java.io.UnsupportedEncodingException {
        String a = api.authHeaders().get("Authorization");
        return a == null ? "" : URLEncoder.encode(a.replaceFirst("^Bearer ", ""), "UTF-8");
    }

    private static JSONObject stopped() throws JSONException { return new JSONObject().put("type", "stop").put("reason", "Released"); }

    private final class Talk extends Thread {
        volatile boolean held = true;
        private volatile String end;
        private final Ws ws = new Ws();

        @Override public void run() {
            try {
                Api api = CarRepo.INSTANCE.api(c.getApplicationContext());
                api.get("/api/communicate/status", 8000); // finds which of the car's addresses answers
                if (!held) return;
                ws.open(api.currentBase(), "/ws/communicate?token=" + token(api), api.authHeaders());
                ws.send(new JSONObject().put("type", "start").put("format", "pcm_s16le").put("sampleRate", RATE));
                ws.loop(new Ws.On() {
                    public void data(byte[] b) {}
                    public void text(JSONObject j) throws Exception {
                        String t = j.optString("type");
                        if ("live".equals(t)) {
                            if (!held) { ws.send(stopped()); return; }
                            new Thread(() -> record()).start();
                        } else if ("failed".equals(t)) { end = CarPage.why(j); ws.close(); }
                        else if ("stopped".equals(t)) { String r = j.optString("reason"); if (!"Released".equals(r)) end = r; ws.close(); }
                    }
                });
            } catch (Exception e) {
                if (end == null && held) end = e.getMessage() == null ? "Car audio connection was lost" : e.getMessage();
            } finally {
                held = false;
                ws.close();
                final String say = end;
                c.runOnUiThread(() -> {
                    if (talk == this) { talk = null; paint(false); }
                    if (talk != null || !isAttachedToWindow()) return;
                    if (say != null && !say.isEmpty()) problem(say); else if (note != null) note.say("Hold to talk, up to 30 seconds.");
                });
            }
        }

        /** 64 ms blocks, as the car's page sends (it accepts up to 32 KB). */
        private void record() {
            AudioRecord r = null;
            try {
                int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                r = new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 8192));
                if (r.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException("The microphone is in use by another app");
                r.startRecording();
                byte[] b = new byte[2048];
                long t0 = SystemClock.elapsedRealtime(), shown = -1;
                while (held) {
                    long ms = SystemClock.elapsedRealtime() - t0;
                    if (ms >= MAX_MS) break;
                    if (ms / 1000 != shown) {
                        shown = ms / 1000;
                        final String s = Tr.ts("LIVE") + "  0:" + (shown < 10 ? "0" : "") + shown + " / 0:30";
                        c.runOnUiThread(() -> { if (talk == this) state(s); });
                    }
                    int n = r.read(b, 0, b.length) & ~1;
                    if (n <= 0) throw new IllegalStateException("The microphone stopped");
                    ws.send(b, n);
                }
                ws.send(stopped());
            } catch (Exception e) {
                if (held) end = e.getMessage();
                ws.close();
            } finally {
                if (r != null) { try { r.stop(); } catch (IllegalStateException ignored) {} r.release(); }
            }
        }
    }
}
