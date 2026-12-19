package com.overdrive.remote.alive;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.MainActivity;
import com.overdrive.remote.api.Api;
import com.overdrive.remote.ux.KitKt;

import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

import kotlin.Unit;

/** Talk through the car, listen to the cabin, and show a message on its screen. */
final class CommunicatePage extends CarPage {
    static final int RATE = 16000, MAX_MS = 30000;
    static final String[][] KIND = {{"toast", "Toast"}, {"dialog", "Dialog"}};
    static final String[][] SEVERITY = {{"info", "Info"}, {"warning", "Warning"}, {"alert", "Alert"}};
    static final String[][] PLACE = {{"top", "Top"}, {"center", "Center"}, {"bottom", "Bottom"}};
    static final String[][] TIME = {{"short", "Short"}, {"long", "Long"}};

    private String kind = "toast", severity = "info", place = "bottom", time = "short", draft = "";
    private JSONObject state = new JSONObject();
    private TextView talkBtn, talkText;
    private Talk talk;
    private Listen listen;

    CommunicatePage(MainActivity h) { super(h, "Communicate"); }

    @Override void load() {
        fetch(j -> { state = j[0]; draw(j[1]); }, "/api/communicate/status", "/api/communicate/settings");
    }

    private void draw(final JSONObject set) {
        // ---- talk
        LinearLayout card = KitKt.card(c, 18, Th.CARD);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        talkBtn = new TextView(c) {
            // Leaving the app or the page ends both directions straight away.
            @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); if (v != VISIBLE) stopAll(); }
            @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); stopTalk(); }
        };
        talkBtn.setGravity(Gravity.CENTER);
        talkBtn.setTextSize(16f);
        talkBtn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        talkBtn.setPadding(dp(14), dp(14), dp(14), dp(14));
        talkBtn.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) { v.getParent().requestDisallowInterceptTouchEvent(true); startTalk(); }
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) stopTalk();
            return true;
        });
        card.addView(talkBtn, new LinearLayout.LayoutParams(dp(150), dp(150)));
        talkText = KitKt.text(c, "", 13.5f, Th.SUB, 0);
        talkText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
        tl.topMargin = dp(14);
        card.addView(talkText, tl);
        section("Talk", card, 10);
        paint(talk != null);
        talkNote(state.optBoolean("audioReady") ? "Hold to talk, up to 30 seconds." : reason("audio"));

        List<View> rows = new ArrayList<>();
        rows.add(sw("Listen to the cabin", state.optBoolean("listenerReady") || listen != null ? "Plays the car's microphone on this phone" : reason("listener"),
            listen != null, on -> { if (on) startListen(); else stopListen(); }));
        rows.add(sw("Use custom voice level", "Otherwise the car's own volume is used", set.optBoolean("outputLevelOverrideEnabled"),
            on -> send("/api/communicate/settings", o("outputLevel", set.optInt("outputLevel", 70), "outputLevelOverrideEnabled", on), j -> load())));
        if (set.optBoolean("outputLevelOverrideEnabled"))
            rows.add(slide("Voice level", 0, 100, 5, set.optInt("outputLevel", 70), "%",
                n -> send("/api/communicate/settings", o("outputLevel", n, "outputLevelOverrideEnabled", true), null)));
        part("Sound", rows);

        // ---- message
        rows = new ArrayList<>();
        rows.add(pick("Presentation", null, KIND, kind, x -> { kind = x; load(); }));
        rows.add(pick("Severity", null, SEVERITY, severity, x -> { severity = x; load(); }));
        rows.add(pick("Position", null, PLACE, place, x -> { place = x; load(); }));
        rows.add(pick("Duration", null, TIME, time, x -> { time = x; load(); }));
        part("Message on the car's screen", rows);
        final EditText text = KitKt.field(c, Tr.ts("Message"), draft, false, false);
        final int max = state.optInt("maxMessageChars", 200);
        text.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});
        text.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
            public void onTextChanged(CharSequence s, int a, int b, int n) { draft = s.toString(); }
            public void afterTextChanged(android.text.Editable e) {}
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        getBody().addView(text, lp);
        if (!state.optBoolean("messagesReady")) note(reason("message"));
        button("Send", 0, "ux_send", () -> {
            if (draft.trim().isEmpty()) { say("Type a message first."); return; }
            send("/api/communicate/message", o("kind", kind, "message", draft.trim(), "severity", severity, "position", place, "duration", time), j -> {
                say(j.optBoolean("downgraded") ? "Shown as a toast while the car is moving" : "Shown on the car's screen");
                draft = "";
                text.setText("");
            });
        });

        rows = new ArrayList<>();
        for (final String[] p : new String[][]{{"voiceEnabled", "Allow talking"}, {"listenerEnabled", "Allow listening"}, {"messagesEnabled", "Allow messages"}})
            rows.add(sw(p[1], null, set.optBoolean(p[0]), on -> send("/api/communicate/settings", o(p[0], on), j -> load())));
        part("Allowed on this car", rows);
        if (set.optBoolean("emergencyDisabled")) note("Communicate was stopped with the emergency stop. Turn it back on in OverDrive on the car.");
    }

    private String reason(String what) {
        String r = state.isNull(what + "Reason") ? "" : state.optString(what + "Reason"), g = state.isNull(what + "Guidance") ? "" : state.optString(what + "Guidance");
        String s = (r + (g.isEmpty() || g.equals(r) ? "" : " " + g)).trim();
        return s.isEmpty() ? "Not available right now" : s;
    }

    private void paint(boolean on) {
        if (talkBtn == null) return;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(on ? BAD : Th.ACCENT);
        talkBtn.setBackground(g);
        talkBtn.setTextColor(on ? 0xFF1A0A0A : Th.ON_ACCENT);
        talkBtn.setText(Tr.ts(on ? "Release to stop" : "Hold to talk"));
    }
    private void talkNote(String s) { if (talkText != null) talkText.setText(Tr.ts(s)); }

    @Override public void onHidden() { stopAll(); }
    @Override public void destroy() { stopAll(); super.destroy(); }
    private void stopAll() { stopTalk(); stopListen(); }

    // ------------------------------------------------------------ talk

    private void startTalk() {
        if (talk != null) return;
        if (c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            c.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 71);
            talkNote("Allow the microphone, then hold to talk again");
            return;
        }
        talkBtn.performHapticFeedback(1);
        talk = new Talk();
        paint(true);
        talkNote("Connecting…");
        talk.start();
    }

    private void stopTalk() {
        Talk t = talk;
        if (t == null) return;
        talk = null;
        t.held = false;
        paint(false);
    }

    private static String token(Api api) throws Exception {
        String a = api.authHeaders().get("Authorization");
        return a == null ? "" : URLEncoder.encode(a.replaceFirst("^Bearer ", ""), "UTF-8");
    }

    private final class Talk extends Thread {
        volatile boolean held = true;
        private volatile String end;
        private final Ws ws = new Ws();
        private Thread mic;

        private void tell(final String s) { c.runOnUiThread(() -> { if (getAlive() && (talk == this || talk == null)) talkNote(s); }); }

        @Override public void run() {
            String msg = "Hold to talk, up to 30 seconds.";
            try {
                Api api = CarRepo.INSTANCE.api(c.getApplicationContext());
                api.get("/api/communicate/status", 8000); // finds which of the car's addresses answers
                if (!held) return;
                ws.open(api.currentBase(), "/ws/communicate?token=" + token(api), api.authHeaders());
                ws.send(o("type", "start", "format", "pcm_s16le", "sampleRate", RATE));
                ws.loop(new Ws.On() {
                    public void data(byte[] b) {}
                    public void text(JSONObject j) throws Exception {
                        String t = j.optString("type");
                        if ("live".equals(t)) {
                            if (!held) { ws.send(o("type", "stop", "reason", "Released")); return; }
                            mic = new Thread(() -> record());
                            mic.start();
                        } else if ("failed".equals(t)) { end = why(j); ws.close(); }
                        else if ("stopped".equals(t)) { String r = j.optString("reason"); if (!"Released".equals(r)) end = r; ws.close(); }
                    }
                });
            } catch (Exception e) {
                if (end == null && held) end = e.getMessage() == null ? "Car audio connection was lost" : e.getMessage();
            } finally {
                held = false;
                ws.close();
                final String say = end == null || end.isEmpty() ? msg : end;
                c.runOnUiThread(() -> { if (talk == this) { talk = null; paint(false); } if (getAlive() && talk == null) talkNote(say); });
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
                    if (ms / 1000 != shown) { shown = ms / 1000; tell(Tr.ts("LIVE") + "  0:" + (shown < 10 ? "0" : "") + shown + " / 0:30"); }
                    int n = r.read(b, 0, b.length) & ~1;
                    if (n <= 0) throw new IllegalStateException("The microphone stopped");
                    ws.send(b, n);
                }
                ws.send(o("type", "stop", "reason", "Released"));
            } catch (Exception e) {
                if (held) { end = e.getMessage(); }
                ws.close();
            } finally {
                if (r != null) { try { r.stop(); } catch (IllegalStateException ignored) {} r.release(); }
            }
        }
    }

    // ------------------------------------------------------------ listen

    private void startListen() {
        if (listen != null) return;
        listen = new Listen();
        listen.start();
    }
    private void stopListen() {
        Listen l = listen;
        if (l == null) return;
        listen = null;
        l.on = false;
        l.ws.close();
    }

    private final class Listen extends Thread {
        volatile boolean on = true;
        final Ws ws = new Ws();
        private AudioTrack out;
        private String end;

        @Override public void run() {
            try {
                Api api = CarRepo.INSTANCE.api(c.getApplicationContext());
                JSONObject t = api.post("/api/communicate/listen-ticket", new JSONObject(), 15000);
                if (!t.has("ticket")) throw new IllegalStateException(why(t));
                if (!on) return;
                ws.open(api.currentBase(), "/ws/cabin-audio?token=" + token(api) + "&ticket=" + URLEncoder.encode(t.getString("ticket"), "UTF-8"), api.authHeaders());
                ws.loop(new Ws.On() {
                    public void text(JSONObject j) {
                        String k = j.optString("type");
                        if ("ready".equals(k)) play(j.optInt("sampleRate", 48000));
                        else if ("failed".equals(k) || "stopped".equals(k)) { end = why(j); ws.close(); }
                    }
                    public void data(byte[] b) {
                        if (out == null) play(48000);
                        // Falls behind on a slow link: drop sound rather than build up a delay.
                        out.write(b, 0, b.length & ~1, AudioTrack.WRITE_NON_BLOCKING);
                    }
                });
            } catch (Exception e) {
                if (end == null && on) end = e.getMessage() == null ? "Car audio connection was lost" : e.getMessage();
            } finally {
                ws.close();
                if (out != null) { try { out.stop(); } catch (IllegalStateException ignored) {} out.release(); }
                c.runOnUiThread(() -> { if (listen == this) { listen = null; if (getAlive()) { if (end != null) say(end); load(); } } });
            }
        }

        private void play(int rate) {
            if (out != null) return;
            int min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            out = new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
                new AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build(),
                Math.max(min * 2, rate / 2), AudioTrack.MODE_STREAM, android.media.AudioManager.AUDIO_SESSION_ID_GENERATE);
            out.play();
        }
    }
}
