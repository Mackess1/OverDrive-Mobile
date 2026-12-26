package com.overdrive.remote.alive;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;

import com.overdrive.remote.api.Api;

import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The clip player, with a camera picker: All, Front, Right, Rear or Left. PlayerActivity.onCreate
 * hands over to open(). The choice is remembered, so the next clip opens on the same camera.
 */
public final class ClipPlayer extends FrameLayout implements TextureView.SurfaceTextureListener {

    /** Clip type by video path, noted as the Clips list is drawn. The car's own DVR has one camera. */
    private static final Map<String, String> TYPES = new LinkedHashMap<String, String>() {
        @Override protected boolean removeEldestEntry(Map.Entry<String, String> e) { return size() > 600; }
    };

    /** Called for every row of the Clips list. */
    public static void note(JSONObject clip) {
        try {
            synchronized (TYPES) { TYPES.put(clip.optString("videoUrl"), clip.optString("type")); }
        } catch (Throwable ignored) {}
    }

    public static void open(Activity a, Api api, String path) {
        a.setContentView(new ClipPlayer(a, api, path));
    }

    private final Activity act;
    private final Api api;
    private final String path;
    private final float d;
    private final boolean oneCamera;

    private final TextureView tex;
    private final FrameLayout stage;
    private final View top, cover;
    private final LinearLayout bottom;
    private final LinearLayout chips;
    private final ProgressBar spinner;
    private final SeekBar seek;
    private final TextView now, total;
    private final Glyph play;

    private MediaPlayer mp;
    private Surface out;
    private boolean prepared, frameSeen, wantPlay = true, dragging, failed, gone;
    private int resumeAt, videoW, videoH;

    private int cam;
    private boolean dashcam, layoutKnown;
    private float[] region = ClipRegion.of(false, ClipRegion.ALL);
    private ValueAnimator zoom;
    private boolean chrome = true;
    private TextView markedChip;
    private JSONObject events;
    private int[][] marks = {};
    private int jumped = -1;
    private boolean markedOnly;

    private ClipPlayer(Activity a, Api api, String path) {
        super(a);
        act = a;
        this.api = api;
        this.path = path;
        d = getResources().getDisplayMetrics().density;
        String type;
        synchronized (TYPES) { type = TYPES.get(path); }
        oneCamera = "oemDashcam".equals(type);
        cam = oneCamera ? ClipRegion.ALL : Math.max(0, Math.min(4, a.getSharedPreferences("od_clips", 0).getInt("camera", 0)));
        setBackgroundColor(0xFF000000);

        stage = new FrameLayout(a);
        addView(stage, new LayoutParams(-1, -1));
        tex = new TextureView(a);
        tex.setOpaque(false);
        tex.setSurfaceTextureListener(this);
        stage.addView(tex, new LayoutParams(-1, -1));
        cover = new View(a); // hides the one unplaced picture before the first crop
        cover.setBackgroundColor(0xFF000000);
        stage.addView(cover, new LayoutParams(-1, -1));
        final GestureDetector g = new GestureDetector(a, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) { chrome(!chrome); return true; }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (oneCamera || !layoutKnown || videoW == 0) return true;
                pick(cam != ClipRegion.ALL ? ClipRegion.ALL : ClipRegion.at(dashcam, e.getX(), e.getY(),
                    ClipRegion.fit(region, videoW, videoH, tex.getWidth(), tex.getHeight())));
                return true;
            }
        });
        stage.setOnTouchListener(new OnTouchListener() {
            public boolean onTouch(View v, MotionEvent e) { return g.onTouchEvent(e); }
        });
        tex.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (r - l != or - ol || b - t != ob - ot) draw();
            }
        });

        spinner = new ProgressBar(a);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(tint()));
        addView(spinner, new LayoutParams(dp(44), dp(44), Gravity.CENTER));

        // Title
        LinearLayout bar = new LinearLayout(a);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(10), dp(8), dp(16), dp(8));
        ImageView close = new ImageView(a);
        close.setImageResource(getResources().getIdentifier("ic_close", "drawable", a.getPackageName()));
        close.setColorFilter(0xFFFFFFFF);
        close.setPadding(dp(11), dp(11), dp(11), dp(11));
        close.setBackground(pill(0x66000000, 0x33FFFFFF));
        close.setContentDescription(Tr.ts("Close"));
        close.setOnClickListener(new OnClickListener() { public void onClick(View v) { act.finish(); } });
        bar.addView(close, new LinearLayout.LayoutParams(dp(46), dp(46)));
        TextView title = new TextView(a);
        title.setText(a.getIntent().getStringExtra("title"));
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(15f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setMaxLines(2);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f);
        tl.setMarginStart(dp(12));
        bar.addView(title, tl);
        ImageView save = new ImageView(a);
        save.setImageResource(getResources().getIdentifier("ux_download", "drawable", a.getPackageName()));
        save.setColorFilter(0xFFFFFFFF);
        save.setPadding(dp(11), dp(11), dp(11), dp(11));
        save.setBackground(pill(0x66000000, 0x33FFFFFF));
        save.setContentDescription(Tr.ts("Download"));
        save.setOnClickListener(new OnClickListener() { public void onClick(View v) {
            boolean dvr = path.startsWith("/api/factory-dvr/"); // its address has no name in it, but the title starts with one
            OdKit.save(act, dvr ? path + "&download=1" : path, dvr ? String.valueOf(act.getIntent().getStringExtra("title")).split(" · ")[0] : Uri.parse(path).getLastPathSegment());
        } });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(dp(46), dp(46));
        sl.setMarginStart(dp(12));
        bar.addView(save, sl);
        top = bar;
        addView(top, new LayoutParams(-1, -2, Gravity.TOP));

        // Controls
        bottom = new LinearLayout(a);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(0, dp(18), 0, dp(6));
        bottom.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x00000000, 0xB0000000, 0xD0000000}));
        bottom.setClickable(true);
        addView(bottom, new LayoutParams(-1, -2, Gravity.BOTTOM));

        LinearLayout line = new LinearLayout(a);
        line.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(dp(16), 0, dp(16), 0);
        now = time(a);
        total = time(a);
        seek = new SeekBar(a);
        seek.setProgressTintList(ColorStateList.valueOf(tint()));
        seek.setThumbTintList(ColorStateList.valueOf(tint()));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(0x66FFFFFF));
        seek.setEnabled(false);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) { if (user) now.setText(clock(p)); }
            public void onStartTrackingTouch(SeekBar s) { dragging = true; }
            public void onStopTrackingTouch(SeekBar s) { dragging = false; seekTo(s.getProgress()); }
        });
        line.addView(now);
        line.addView(seek, new LinearLayout.LayoutParams(0, dp(36), 1f));
        line.addView(total);
        bottom.addView(line, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout keys = new LinearLayout(a);
        keys.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        keys.setGravity(Gravity.CENTER);
        keys.addView(key(Glyph.BACK, "Back 10 seconds", 48, new OnClickListener() { public void onClick(View v) { skip(-10000); } }));
        play = key(Glyph.PAUSE, "Pause", 56, new OnClickListener() { public void onClick(View v) { toggle(); } });
        keys.addView(play);
        keys.addView(key(Glyph.FORWARD, "Forward 10 seconds", 48, new OnClickListener() { public void onClick(View v) { skip(10000); } }));
        bottom.addView(keys, new LinearLayout.LayoutParams(-1, -2));

        markedOnly = a.getSharedPreferences("od_clips", 0).getBoolean("marked", false);
        markedChip = chip("Only the marked moments", new OnClickListener() { public void onClick(View v) {
            markedOnly = !markedOnly;
            jumped = -1;
            act.getSharedPreferences("od_clips", 0).edit().putBoolean("marked", markedOnly).apply();
            paint(markedChip, markedOnly);
            wake();
        } });
        markedChip.setVisibility(GONE); // until the clip turns out to have some
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-2, -2);
        ml.gravity = Gravity.CENTER_HORIZONTAL;
        ml.topMargin = dp(8);
        bottom.addView(markedChip, ml);

        chips = new LinearLayout(a);
        chips.setGravity(Gravity.CENTER);
        chips.setPadding(dp(12), dp(10), dp(12), dp(6));
        if (!oneCamera) {
            HorizontalScrollView sc = new HorizontalScrollView(a);
            sc.setHorizontalScrollBarEnabled(false);
            sc.setFillViewport(true);
            sc.addView(chips, new LayoutParams(-1, -2));
            bottom.addView(sc, new LinearLayout.LayoutParams(-1, -2));
            for (int i = 0; i < ClipRegion.NAMES.length; i++) chips.addView(chip(i));
            paintChips();
            readLayout();
        } else {
            layoutKnown = true;
        }
    }

    // ---- camera

    /** Light themes have dark accents that would vanish on the black player. */
    private static int tint() { return Th.light() ? 0xFFFFFFFF : Th.ACCENT; }

    private TextView chip(final int c) {
        return chip(ClipRegion.NAMES[c], new OnClickListener() { public void onClick(View v) { pick(c); wake(); } });
    }

    private TextView chip(String name, OnClickListener l) {
        TextView t = new TextView(act);
        t.setText(Tr.ts(name));
        t.setTextSize(14f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(dp(56));
        t.setMinHeight(dp(44));
        t.setPadding(dp(14), 0, dp(14), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(4), 0, dp(4), 0);
        t.setLayoutParams(lp);
        t.setOnClickListener(l);
        return t;
    }

    private void paintChips() {
        for (int i = 0; i < chips.getChildCount(); i++) paint((TextView) chips.getChildAt(i), i == cam);
    }

    private void paint(TextView t, boolean on) {
        t.setSelected(on);
        t.setTextColor(on ? (Th.light() ? 0xFF000000 : Th.ON_ACCENT) : 0xFFFFFFFF);
        t.setBackground(on ? pill(tint(), 0) : pill(0x66202428, 0x40FFFFFF));
    }

    /** Once both the length and the event file are known. */
    private void readMarks() {
        if (events == null || !prepared) return;
        marks = ClipMarks.of(events, seek.getMax());
        markedChip.setVisibility(marks.length == 0 ? GONE : VISIBLE);
        paint(markedChip, markedOnly);
    }

    /** Skips to the next marked moment, and stops after the last one. True when it did either. */
    private boolean skipUnmarked(int at) {
        if (!markedOnly || marks.length == 0) return false;
        int i = ClipMarks.next(marks, at);
        if (i < 0) {
            wantPlay = false;
            mp.pause();
            state();
            chrome(true);
            return true;
        }
        if (at >= marks[i][0] - 100 || jumped == i) return false; // once per moment, as a jump can land a little early
        jumped = i;
        mp.seekTo(marks[i][0], MediaPlayer.SEEK_CLOSEST);
        return true;
    }

    private void pick(int c) {
        if (c == cam) return;
        cam = c;
        act.getSharedPreferences("od_clips", 0).edit().putInt("camera", c).apply();
        paintChips();
        if (layoutKnown) zoomTo(ClipRegion.of(dashcam, cam), true);
    }

    /** The clip's event file on the car says how its cameras are arranged. No file means the 2x2 grid. */
    private void readLayout() {
        new Thread(new Runnable() { public void run() {
            JSONObject j = null;
            try { if (path.contains("/video/")) j = api.get(path.replaceFirst("/video/", "/api/events/"), 8000); } catch (Throwable ignored) {}
            final JSONObject ev = j;
            final boolean result = j != null && "dashcam".equals(j.optString("layout"));
            act.runOnUiThread(new Runnable() { public void run() {
                dashcam = result;
                events = ev;
                readMarks();
                layoutKnown = true;
                zoomTo(ClipRegion.of(dashcam, cam), frameSeen);
            } });
        } }, "clip-layout").start();
    }

    private void zoomTo(final float[] to, boolean animate) {
        if (zoom != null) zoom.cancel();
        if (!animate || !frameSeen) { region = to; draw(); return; }
        final float[] from = region;
        zoom = ValueAnimator.ofFloat(0f, 1f);
        zoom.setDuration(240);
        zoom.setInterpolator(new DecelerateInterpolator(2f));
        zoom.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator v) {
                region = ClipRegion.mix(from, to, (Float) v.getAnimatedValue());
                draw();
            }
        });
        zoom.start();
    }

    /** Places the chosen camera in the view and hides the others. */
    private void draw() {
        int w = tex.getWidth(), h = tex.getHeight();
        if (!frameSeen || videoW == 0 || videoH == 0 || w == 0 || h == 0) return;
        float[] f = ClipRegion.fit(region, videoW, videoH, w, h);
        float[] t = ClipRegion.transform(region, f, w, h);
        Matrix m = new Matrix();
        m.setScale(t[0], t[1]);
        m.postTranslate(t[2], t[3]);
        tex.setTransform(m);
        tex.setClipBounds(new Rect((int) Math.ceil(f[0]), (int) Math.ceil(f[1]), (int) Math.floor(f[2]), (int) Math.floor(f[3])));
        tex.invalidate();
    }

    // ---- playback

    private void prepare() {
        if (mp != null || out == null || failed) return;
        prepared = false;
        spinner.setVisibility(VISIBLE);
        final MediaPlayer p = new MediaPlayer();
        mp = p;
        p.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
            public void onVideoSizeChanged(MediaPlayer x, int w, int h) { if (w > 0 && h > 0) { videoW = w; videoH = h; draw(); } }
        });
        p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            public void onPrepared(MediaPlayer x) {
                if (mp != x) return;
                prepared = true;
                spinner.setVisibility(GONE);
                int len = Math.max(0, x.getDuration());
                seek.setMax(len);
                seek.setEnabled(len > 0);
                total.setText(clock(len));
                readMarks();
                if (resumeAt > 0) x.seekTo(resumeAt);
                if (wantPlay && !gone) x.start();
                state();
                wake();
            }
        });
        p.setOnInfoListener(new MediaPlayer.OnInfoListener() {
            public boolean onInfo(MediaPlayer x, int what, int extra) {
                if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) spinner.setVisibility(VISIBLE);
                if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) spinner.setVisibility(GONE);
                return false;
            }
        });
        p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            public void onCompletion(MediaPlayer x) {
                wantPlay = false;
                seek.setProgress(seek.getMax());
                now.setText(clock(seek.getMax()));
                state();
                chrome(true);
            }
        });
        p.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            public boolean onError(MediaPlayer x, int what, int extra) { fail(); return true; }
        });
        try {
            p.setDataSource(act, Uri.parse(api.currentBase() + path), api.authHeaders());
            p.setSurface(out);
            p.prepareAsync();
        } catch (Throwable t) {
            fail();
        }
    }

    private void fail() {
        failed = true;
        wantPlay = false;
        release();
        spinner.setVisibility(GONE);
        seek.setEnabled(false);
        state();
        chrome(true);
        Tr.makeText(act, "Couldn't play this clip", 1).show();
    }

    private void release() {
        prepared = false;
        MediaPlayer p = mp;
        mp = null;
        if (p != null) try { p.release(); } catch (Throwable ignored) {}
    }

    private void toggle() {
        if (failed) { failed = false; wantPlay = true; prepare(); state(); return; }
        wantPlay = !wantPlay;
        if (wantPlay && prepared && markedOnly && marks.length > 0 && ClipMarks.next(marks, mp.getCurrentPosition()) < 0) { jumped = 0; mp.seekTo(marks[0][0], MediaPlayer.SEEK_CLOSEST); }
        if (prepared) { if (wantPlay) mp.start(); else mp.pause(); }
        state();
        wake();
    }

    private void skip(int ms) {
        if (!prepared) return;
        seekTo(mp.getCurrentPosition() + ms);
        wake();
    }

    private void seekTo(int ms) {
        if (!prepared) return;
        ms = Math.max(0, Math.min(seek.getMax(), ms));
        jumped = -1;
        mp.seekTo(ms);
        seek.setProgress(ms);
        now.setText(clock(ms));
        wake();
    }

    private void state() {
        play.set(wantPlay ? Glyph.PAUSE : Glyph.PLAY);
        play.setContentDescription(Tr.ts(wantPlay ? "Pause" : "Play"));
        if (wantPlay) act.getWindow().addFlags(128); else act.getWindow().clearFlags(128); // keep screen on
        removeCallbacks(tick);
        if (wantPlay && prepared) post(tick);
    }

    private final Runnable tick = new Runnable() { public void run() {
        if (!prepared || !wantPlay) return;
        if (!dragging) {
            int at = mp.getCurrentPosition();
            seek.setProgress(at);
            now.setText(clock(at));
            if (skipUnmarked(at) && !wantPlay) return;
        }
        postDelayed(this, 250);
    } };

    // ---- surface and window

    @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) {
        frameSeen = false;
        cover.setVisibility(VISIBLE);
        out = new Surface(s);
        prepare();
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { draw(); }

    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) {
        if (prepared) resumeAt = mp.getCurrentPosition();
        release();
        if (out != null) out.release();
        out = null;
        return true;
    }

    /** The crop waits for the first picture: on some phones an earlier one stops the video showing. */
    @Override public void onSurfaceTextureUpdated(SurfaceTexture s) {
        if (!frameSeen && prepared) { frameSeen = true; draw(); cover.setVisibility(GONE); }
    }

    /** Pauses in the background; carries on when you come back, unless you had paused it yourself. */
    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        if (tick == null) return;
        boolean hidden = v != VISIBLE;
        if (hidden == gone) return;
        gone = hidden;
        if (!prepared) return;
        if (hidden) mp.pause(); else if (wantPlay) mp.start();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        removeCallbacks(hide);
        if (zoom != null) zoom.cancel();
        release();
        super.onDetachedFromWindow();
    }

    // ---- controls that get out of the way

    private final Runnable hide = new Runnable() { public void run() { if (wantPlay && prepared && !dragging) chrome(false); else wake(); } };

    private boolean wide() { return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE; }

    /** Upright there's room for the controls beside the picture; sideways they fade after a moment. */
    private void wake() {
        removeCallbacks(hide);
        if (wide() && wantPlay) postDelayed(hide, 3500);
    }

    private void chrome(final boolean on) {
        chrome = on;
        for (final View v : new View[]{top, bottom}) {
            v.animate().cancel();
            if (on) v.setVisibility(VISIBLE);
            v.animate().alpha(on ? 1f : 0f).setDuration(180).withEndAction(new Runnable() { public void run() {
                if (!chrome) v.setVisibility(INVISIBLE);
            } }).start();
        }
        if (on) wake();
    }

    @Override protected void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        chrome(true);
    }

    // ---- small pieces

    private int dp(float v) { return Math.round(v * d); }

    private GradientDrawable pill(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(100 * d);
        if (stroke != 0) g.setStroke(Math.max(1, dp(1)), stroke);
        return g;
    }

    private TextView time(Context c) {
        TextView t = new TextView(c);
        t.setText("0:00");
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(12.5f);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(dp(40));
        return t;
    }

    private Glyph key(int kind, String label, int size, OnClickListener l) {
        Glyph g = new Glyph(act);
        g.set(kind);
        g.setContentDescription(Tr.ts(label));
        g.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(size), dp(size));
        lp.setMargins(dp(10), 0, dp(10), 0);
        g.setLayoutParams(lp);
        if (kind == Glyph.PAUSE) { g.setBackground(pill(tint(), 0)); g.color(Th.light() ? 0xFF000000 : Th.ON_ACCENT); }
        return g;
    }

    static String clock(int ms) {
        int s = ms / 1000;
        return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
            : String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    /** Play, pause, back and forward, drawn rather than loaded. */
    static final class Glyph extends View {
        static final int PLAY = 0, PAUSE = 1, BACK = 2, FORWARD = 3;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path shape = new Path();
        private int kind;

        Glyph(Context c) { super(c); p.setColor(0xFFFFFFFF); setClickable(true); setFocusable(true); }

        void set(int k) { kind = k; invalidate(); }
        void color(int c) { p.setColor(c); invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), u = w / 24f;
            if (kind == PAUSE) {
                c.drawRect(8 * u, 7 * u, 10.8f * u, 17 * u, p);
                c.drawRect(13.2f * u, 7 * u, 16 * u, 17 * u, p);
            } else if (kind == PLAY) {
                tri(c, 9 * u, 17.5f * u, 12 * u, 5.5f * u);
            } else {
                boolean f = kind == FORWARD;
                tri(c, f ? 5.5f * u : 18.5f * u, 12 * u, 12 * u, 4.6f * u);
                tri(c, 12 * u, f ? 18.5f * u : 5.5f * u, 12 * u, 4.6f * u);
            }
        }

        /** A triangle from a flat side at x to a point at tip. */
        private void tri(Canvas c, float x, float tip, float y, float half) {
            shape.reset();
            shape.moveTo(x, y - half);
            shape.lineTo(tip, y);
            shape.lineTo(x, y + half);
            shape.close();
            c.drawPath(shape, p);
        }
    }
}
