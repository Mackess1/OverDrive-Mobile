package com.overdrive.remote.alive;

import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.Prefs;
import com.overdrive.remote.api.Api;
import com.overdrive.remote.live.H264Decoder;
import com.overdrive.remote.live.WsClient;

import java.net.URLEncoder;

import kotlin.Unit;

/**
 * A live camera on a Custom Home page. It plays only after a tap, as it wakes the car's cameras, and stops when Home is
 * left or after a few minutes. The car sends one picture at a time, so starting one block stops the other.
 */
final class HomeCam extends FrameLayout implements TextureView.SurfaceTextureListener {
    static final String[] NAMES = {"All cameras", "Front camera", "Right camera", "Rear camera", "Left camera"};
    private static final long LIMIT = 5 * 60000;
    private static HomeCam playing;

    private final MainActivity act;
    private final int cam;
    private final LinearLayout cover;
    private final ImageView icon;
    private final TextView says;
    private final View open;
    private TextureView tex;
    private Run run;
    private int videoW = 4, videoH = 3;

    HomeCam(MainActivity a, int cam) {
        super(a);
        act = a;
        this.cam = Blocks.clamp(cam, 0, 4);
        setBackgroundColor(0xFF0B0F12);
        cover = OdKit.col(a);
        cover.setGravity(Gravity.CENTER);
        icon = new ImageView(a);
        icon.setImageResource(a.getResources().getIdentifier("ic_camera", "drawable", a.getPackageName()));
        icon.setColorFilter(0xFFFFFFFF);
        cover.addView(icon, new LinearLayout.LayoutParams(OdKit.dp(a, 28), OdKit.dp(a, 28)));
        says = OdKit.body(a, "", 13, 0xE6FFFFFF);
        says.setGravity(Gravity.CENTER);
        says.setPadding(OdKit.dp(a, 12), OdKit.dp(a, 6), OdKit.dp(a, 12), 0);
        cover.addView(says);
        addView(cover, new LayoutParams(-1, -1));
        TextView o = OdKit.num(a, "⛶", 18, 0xFFFFFFFF);
        o.setGravity(Gravity.CENTER);
        o.setBackground(OdKit.box(a, 0x99000000, 99));
        o.setContentDescription(Tr.ts("Open Live view"));
        o.setOnClickListener(v -> { stop(); act.openLive(this.cam); });
        open = o;
        // Clear of the block's rounded corner.
        LayoutParams lp = new LayoutParams(OdKit.dp(a, 44), OdKit.dp(a, 44), Gravity.BOTTOM | Gravity.RIGHT);
        lp.setMargins(0, 0, OdKit.dp(a, 8), OdKit.dp(a, 8));
        addView(open, lp);
        setOnClickListener(v -> { if (run == null) play(); else stop(); });
        idle(null);
    }

    /** Keeps the words and the button inside a round or pointed block. */
    HomeCam keepIn(android.graphics.Rect in, float w, float h) {
        if (in == null) return this;
        cover.setPadding(in.left, in.top, (int) w - in.right, (int) h - in.bottom);
        says.setPadding(0, OdKit.dp(act, 4), 0, 0);
        ((LayoutParams) open.getLayoutParams()).setMargins(0, 0, (int) w - in.right, (int) h - in.bottom);
        return this;
    }

    static void stopAll() { if (playing != null) playing.stop(); }

    private void idle(String why) {
        icon.setVisibility(VISIBLE);
        cover.setVisibility(VISIBLE);
        open.setVisibility(GONE);
        says.setText(why == null ? Tr.ts(NAMES[cam]) + "\n" + Tr.ts("Tap to watch") : why);
        setContentDescription(says.getText());
    }

    private void play() {
        stopAll();
        playing = this;
        performHapticFeedback(1);
        icon.setVisibility(GONE);
        says.setText(Tr.ts("Waking the cameras…"));
        setContentDescription(Tr.ts(NAMES[cam]) + ". " + Tr.ts("Tap to stop"));
        tex = new TextureView(act);
        tex.setSurfaceTextureListener(this);
        addView(tex, 0, new LayoutParams(-1, -1));
        run = new Run();
        postDelayed(timeUp, LIMIT);
    }

    private final Runnable timeUp = () -> { if (run != null) { stop(); idle(Tr.ts("Stopped to save the car's battery. Tap to watch again.")); } };

    void stop() { end(null); }

    private void end(String why) {
        removeCallbacks(timeUp);
        if (playing == this) playing = null;
        Run r = run;
        run = null;
        if (r != null) r.close();
        if (tex != null) { removeView(tex); tex = null; }
        idle(why);
    }

    @Override protected void onDetachedFromWindow() { if (run != null) stop(); super.onDetachedFromWindow(); }

    @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); if (v != VISIBLE && run != null) stop(); }

    // ------------------------------------------------------------ the picture

    @Override public void onSurfaceTextureAvailable(SurfaceTexture t, int w, int h) { fill(); if (run != null) run.begin(t); }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) { fill(); }

    @Override public void onSurfaceTextureUpdated(SurfaceTexture t) { if (cover.getVisibility() == VISIBLE && run != null && run.live) { cover.setVisibility(GONE); open.setVisibility(VISIBLE); } }

    /** The decoder may still be drawing on it: its thread lets go of it. */
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture t) { return false; }

    /** Fills the block without stretching: what doesn't fit is cut off evenly. */
    private void fill() {
        if (tex == null || tex.getWidth() == 0 || tex.getHeight() == 0) return;
        float w = tex.getWidth(), h = tex.getHeight(), have = videoW / (float) videoH, want = w / h;
        Matrix m = new Matrix();
        m.setScale(Math.max(1, have / want), Math.max(1, want / have), w / 2, h / 2);
        tex.setTransform(m);
    }

    /** One go at watching: asks the car for the camera, then decodes until closed. The same steps as Live view. */
    private final class Run {
        private volatile boolean closed;
        volatile boolean live;
        private volatile WsClient ws;

        void begin(final SurfaceTexture t) {
            new Thread(() -> {
                Surface s = new Surface(t);
                String error = null;
                try {
                    for (int tries = 0; !closed && tries < 3; tries++) {
                        live = false;
                        error = watch(s);
                        if (live) tries = 0; // it was playing, so this was a dropped connection
                        if (!closed) Thread.sleep(1500);
                    }
                } catch (InterruptedException e) { /* closing */ } finally { s.release(); t.release(); }
                final String why = error;
                post(() -> { if (run == this) end((why == null ? Tr.ts("Couldn't reach the car.") : why) + "\n" + Tr.ts("Tap to try again")); });
            }, "homecam").start();
        }

        /** Returns when the connection ends, with what went wrong. */
        private String watch(Surface s) {
            H264Decoder dec = null;
            try {
                Prefs p = new Prefs(act);
                Api api = new Api(p);
                try { api.streamQuality(p.getStreamQuality()); api.streamView(cam); } catch (Exception older) { /* the car then sends its last view */ }
                api.streamEnable();
                final String url = api.currentBase().replaceFirst("^http", "ws") + "/ws?token=" + URLEncoder.encode(p.getJwt(), "UTF-8");
                final H264Decoder d = dec = new H264Decoder(s, (w, h) -> {
                    post(() -> { if (run == this && w > 0 && h > 0) { videoW = w; videoH = h; fill(); } });
                    return Unit.INSTANCE;
                });
                WsClient c = new WsClient(url, api.authHeaders());
                ws = c;
                if (closed) return null;
                c.run(() -> Unit.INSTANCE, msg -> {
                    if (!closed) { d.feed(msg); live = live || d.getFramesDecoded() > 0; }
                    return Unit.INSTANCE;
                });
                return null;
            } catch (Exception e) { return closed ? null : e.getMessage();
            } finally { ws = null; if (dec != null) dec.release(); }
        }

        void close() { closed = true; WsClient c = ws; if (c != null) c.close(); }
    }
}
