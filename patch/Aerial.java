package com.overdrive.remote.alive;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaCodec;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Locale;

/**
 * Bird's-eye ("Aerial") view for Live view.
 *
 * The car streams its four cameras as one 2x2 picture (front top-left, right top-right, rear bottom-left,
 * left bottom-right). In Aerial mode the Live screen asks the car for that picture, and the video decoder draws
 * into a SurfaceTexture here instead of the normal SurfaceView. A shader projects the ground around the car into
 * each camera (a fisheye lens model, tan(a*theta)/a), blends the four where they meet, and draws the result on a
 * TextureView laid over the normal picture. A top-down still of the 3D car covers the middle.
 *
 * Nobody has the car's factory calibration, so every camera's position, angle and lens can be adjusted on the
 * screen and is saved on the phone.
 *
 * Hooks: LiveActivity.<init> adds the "Aerial" chip (index 5), onCreate calls attach(), switchMode() and the
 * stream start ask view()/select() for the car view number (0, the four cameras, when Aerial is chosen).
 * H264Decoder.start() asks out() which Surface to decode into, drain() calls tick() so the switch between the
 * normal picture and the aerial renderer happens on the decoder's thread, and release() calls gone().
 */
public final class Aerial {
    private Aerial() {}

    public static final int MODE = 5;

    static volatile boolean active;
    static volatile Surface input;
    private static Object decoder;
    private static Surface holder, current;
    private static boolean noSwap;
    private static Field codecField;
    private static java.lang.ref.WeakReference<Activity> act = new java.lang.ref.WeakReference<Activity>(null);
    private static AerialView view;

    // ---------------------------------------------------------------- hooks

    public static void attach(Activity a) {
        try {
            act = new java.lang.ref.WeakReference<Activity>(a);
            Field ff = a.getClass().getDeclaredField("frame"); ff.setAccessible(true);
            View frame = (View) ff.get(a);
            ViewGroup parent = (ViewGroup) frame.getParent();
            Field fm = a.getClass().getDeclaredField("mode"); fm.setAccessible(true);
            int mode = fm.getInt(a);
            view = new AerialView(a);
            parent.addView(view, new FrameLayout.LayoutParams(-1, -1));
            active = mode == MODE;
            view.setVisibility(active ? View.VISIBLE : View.GONE);
        } catch (Throwable t) { view = null; active = false; }
    }

    /** Called when a chip is tapped: shows or hides the aerial view, returns the view number to ask the car for. */
    public static int select(Activity a, int mode) {
        active = mode == MODE && view != null;
        if (view != null) {
            view.setVisibility(active ? View.VISIBLE : View.GONE);
            if (!active) view.closePanel();
        }
        if (noSwap) restartStream();
        return view(mode);
    }

    public static int view(int mode) { return mode == MODE ? 0 : mode; }

    /** H264Decoder.start(): the Surface to configure the codec with. */
    public static Surface out(Object dec, Surface s) {
        synchronized (Aerial.class) {
            decoder = dec; holder = s;
            current = active && input != null ? input : s;
            return current;
        }
    }

    /** H264Decoder.drain(), on the decoder's thread: moves the output to the aerial renderer or back. */
    public static void tick(Object dec) {
        Surface want;
        synchronized (Aerial.class) {
            if (dec != decoder) return;
            want = active && input != null ? input : holder;
            if (want == null || want == current || noSwap) return;
        }
        try {
            if (codecField == null) { codecField = dec.getClass().getDeclaredField("codec"); codecField.setAccessible(true); }
            MediaCodec c = (MediaCodec) codecField.get(dec);
            if (c == null) return;
            c.setOutputSurface(want);
            synchronized (Aerial.class) { current = want; }
        } catch (Throwable t) {
            // This phone's decoder can't change its output while running: restart the stream instead.
            noSwap = true;
            restartStream();
        }
    }

    public static void gone(Object dec) {
        synchronized (Aerial.class) { if (dec == decoder) { decoder = null; current = null; } }
    }

    private static void restartStream() {
        final Activity a = act.get();
        if (a == null) return;
        a.runOnUiThread(new Runnable() { public void run() {
            try {
                Method stop = a.getClass().getDeclaredMethod("stopStream"); stop.setAccessible(true);
                Method start = a.getClass().getDeclaredMethod("startStream"); start.setAccessible(true);
                stop.invoke(a); start.invoke(a);
            } catch (Throwable ignored) {}
        } });
    }

    private static Field frameField, ratioField;

    /** Width / height of the video (and so of each camera's quarter), from Live view's own frame. */
    static float videoAspect() {
        try {
            Activity a = act.get();
            if (frameField == null) { frameField = a.getClass().getDeclaredField("frame"); frameField.setAccessible(true); }
            Object frame = frameField.get(a);
            if (ratioField == null) { ratioField = frame.getClass().getDeclaredField("ratio"); ratioField.setAccessible(true); }
            float v = ratioField.getFloat(frame);
            if (v > 0.3f && v < 4f) return v;
        } catch (Throwable ignored) {}
        return 4f / 3f;
    }

    // ---------------------------------------------------------------- settings

    static final String[] NAMES = { "Front", "Right", "Rear", "Left" };
    static final float[] YAW = { 0, -90, 180, 90 };

    static final class Cam {
        float x, y, z, yaw, pitch, roll, hfov, fish, ox, oy; int rot; boolean mirror;
        Cam copy() { Cam c = new Cam(); c.set(this); return c; }
        void set(Cam o) { x=o.x; y=o.y; z=o.z; yaw=o.yaw; pitch=o.pitch; roll=o.roll; hfov=o.hfov; fish=o.fish; ox=o.ox; oy=o.oy; rot=o.rot; mirror=o.mirror; }
        JSONObject json() throws Exception {
            return new JSONObject().put("x",x).put("y",y).put("z",z).put("yaw",yaw).put("pitch",pitch).put("roll",roll)
                .put("hfov",hfov).put("fish",fish).put("ox",ox).put("oy",oy).put("rot",rot).put("mirror",mirror);
        }
        void read(JSONObject o) {
            x=(float)o.optDouble("x",x); y=(float)o.optDouble("y",y); z=(float)o.optDouble("z",z); yaw=(float)o.optDouble("yaw",yaw);
            pitch=(float)o.optDouble("pitch",pitch); roll=(float)o.optDouble("roll",roll); hfov=(float)o.optDouble("hfov",hfov);
            fish=(float)o.optDouble("fish",fish); ox=(float)o.optDouble("ox",ox); oy=(float)o.optDouble("oy",oy);
            rot=o.optInt("rot",rot)&3; mirror=o.optBoolean("mirror",mirror);
        }
    }

    /** Length and width of the body in metres, by model. */
    static float[] dims(Context c) {
        String k = "";
        try { k = VehicleStage.modelKey(c); } catch (Throwable ignored) {}
        String[][] t = {
            {"sealion7","4.83","1.925"}, {"sealion6","4.775","1.89"}, {"sealu","4.785","1.89"}, {"seal","4.80","1.875"},
            {"atto2","4.31","1.83"}, {"atto3","4.455","1.875"}, {"yuanplus","4.455","1.875"}, {"dolphin","4.29","1.77"},
            {"seagull","3.78","1.715"}, {"han","4.995","1.91"}, {"tang","4.97","1.95"}, {"m6","4.71","1.81"},
            {"emax7","4.71","1.81"}, {"destroyer","4.78","1.837"}, {"qin","4.765","1.837"}, {"song","4.775","1.89"},
            {"shark","5.457","1.971"}, {"sealion5","4.738","1.86"} };
        for (String[] r : t) if (k.startsWith(r[0])) return new float[]{ Float.parseFloat(r[1]), Float.parseFloat(r[2]) };
        return new float[]{ 4.455f, 1.875f };
    }

    static Cam def(int i, float L, float W) {
        Cam c = new Cam();
        c.hfov = 190; c.fish = 1; c.yaw = YAW[i];
        switch (i) {
            case 0: c.x = L/2 - 0.05f; c.z = 0.6f; c.pitch = 30; break;
            case 2: c.x = -(L/2 - 0.05f); c.z = 0.95f; c.pitch = 35; break;
            default: c.x = L/2 - 1.35f; c.y = (i == 3 ? 1 : -1) * (W/2 + 0.1f); c.z = 1.0f; c.pitch = 45; break;
        }
        return c;
    }

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_aerial", 0); }

    static Cam[] load(Context c, float L, float W) {
        Cam[] cams = new Cam[4];
        for (int i = 0; i < 4; i++) cams[i] = def(i, L, W);
        try {
            JSONArray a = new JSONArray(sp(c).getString("cams", "[]"));
            for (int i = 0; i < 4 && i < a.length(); i++) cams[i].read(a.getJSONObject(i));
        } catch (Throwable ignored) {}
        return cams;
    }

    static void save(Context c, Cam[] cams, float span) {
        try {
            JSONArray a = new JSONArray();
            for (Cam k : cams) a.put(k.json());
            sp(c).edit().putString("cams", a.toString()).putFloat("span", span).apply();
        } catch (Throwable ignored) {}
    }

    // ---------------------------------------------------------------- the view

    static final class AerialView extends FrameLayout implements TextureView.SurfaceTextureListener {
        final TextureView tex;
        final ImageView car;
        final TextView adjust;
        final Gl gl;
        final float L, W;
        final Cam[] cams;
        float span;
        int focus = -1;
        LinearLayout panel;
        final ScaleGestureDetector pinch;

        AerialView(Context c) {
            super(c);
            setBackgroundColor(0xFF1C1F21);
            float[] d = dims(c); L = d[0]; W = d[1];
            cams = load(c, L, W);
            span = Math.max(6f, Math.min(20f, sp(c).getFloat("span", L + 6.5f)));
            tex = new TextureView(c);
            tex.setOpaque(true);
            tex.setSurfaceTextureListener(this);
            addView(tex, new LayoutParams(-1, -1));
            car = new ImageView(c);
            car.setScaleType(ImageView.ScaleType.FIT_XY);
            Bitmap top = Car.top(c);
            if (top != null) car.setImageBitmap(top);
            else {
                GradientDrawable g = new GradientDrawable();
                g.setColor(0xFF2A2E33); g.setStroke(dp(2), 0xFF5A6068); g.setCornerRadius(dp(14));
                car.setImageDrawable(g);
            }
            car.setContentDescription(Tr.ts("Your car"));
            addView(car, new LayoutParams(1, 1));
            adjust = pill(c, Tr.ts("Adjust"));
            adjust.setOnClickListener(new OnClickListener() { public void onClick(View v) { openPanel(); } });
            LayoutParams ap = new LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
            ap.setMargins(0, dp(10), dp(10), 0);
            addView(adjust, ap);
            gl = new Gl(this);
            pinch = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector g) {
                    span = Math.max(6f, Math.min(20f, span / g.getScaleFactor()));
                    placeCar(); gl.redraw(); return true;
                }
                @Override public void onScaleEnd(ScaleGestureDetector g) { save(getContext(), cams, span); }
            });
        }

        /** The phone's graphics can't draw the aerial view: say so instead of showing a blank screen. */
        void unavailable() {
            removeView(adjust);
            TextView m = new TextView(getContext());
            m.setText(Tr.ts("Aerial view doesn't work on this phone."));
            m.setTextColor(0xCCFFFFFF); m.setTextSize(14); m.setGravity(Gravity.CENTER);
            m.setPadding(dp(24), 0, dp(24), 0);
            addView(m, new LayoutParams(-1, -1));
        }

        int dp(float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

        TextView pill(Context c, String s) {
            TextView t = new TextView(c);
            t.setText(s); t.setTextColor(Color.WHITE); t.setTextSize(13);
            t.setPadding(dp(14), dp(7), dp(14), dp(7));
            GradientDrawable g = new GradientDrawable(); g.setColor(0x99000000); g.setCornerRadius(dp(18));
            t.setBackground(g);
            return t;
        }

        @Override public boolean onTouchEvent(MotionEvent e) { pinch.onTouchEvent(e); return true; }

        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) { super.onLayout(ch, l, t, r, b); placeCar(); }

        /** Puts the car picture where the car is on the ground picture. */
        void placeCar() {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float ppm = h / span;
            float len = L * ppm * 1.05f, wid;
            android.graphics.drawable.Drawable dr = car.getDrawable();
            if (dr instanceof android.graphics.drawable.BitmapDrawable && dr.getIntrinsicHeight() > 0)
                wid = len * dr.getIntrinsicWidth() / dr.getIntrinsicHeight();
            else wid = W * ppm * 1.05f;
            LayoutParams p = (LayoutParams) car.getLayoutParams();
            int pw = Math.round(wid), ph = Math.round(len);
            if (p.width != pw || p.height != ph) {
                p.width = pw; p.height = ph; car.setLayoutParams(p);
            }
            car.setX(w / 2f - pw / 2f);
            car.setY(h / 2f - ph / 2f);
        }

        // ---- the TextureView the picture is drawn on
        public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) { gl.window(s, w, h); }
        public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { gl.size(w, h); }
        public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { gl.noWindow(s); return false; }
        public void onSurfaceTextureUpdated(SurfaceTexture s) {}

        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (view == this) { view = null; active = false; }
            gl.quit();
        }

        // ---- adjust panel
        Cam snapshotCam(int i) { synchronized (cams) { return cams[i].copy(); } }

        void openPanel() {
            if (panel != null) return;
            adjust.setVisibility(GONE);
            focus = 0;
            panel = new LinearLayout(getContext());
            panel.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable bg = new GradientDrawable(); bg.setColor(0xE6121416);
            bg.setCornerRadii(new float[]{dp(18),dp(18),dp(18),dp(18),0,0,0,0});
            panel.setBackground(bg);
            panel.setPadding(dp(14), dp(10), dp(14), dp(10));
            panel.setClickable(true);
            LayoutParams pp = new LayoutParams(-1, -2, Gravity.BOTTOM);
            addView(panel, pp);
            buildPanel();
            gl.redraw();
        }

        void closePanel() {
            if (panel == null) return;
            removeView(panel); panel = null; focus = -1;
            adjust.setVisibility(VISIBLE);
            save(getContext(), cams, span);
            gl.redraw();
        }

        void buildPanel() {
            final Context c = getContext();
            panel.removeAllViews();
            LinearLayout top = new LinearLayout(c);
            top.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout chips = new LinearLayout(c);
            for (int i = 0; i < 4; i++) {
                final int k = i;
                TextView t = pill(c, Tr.ts(NAMES[i]));
                GradientDrawable g = (GradientDrawable) t.getBackground();
                g.setColor(i == focus ? Th.ACCENT : 0x33FFFFFF);
                t.setTextColor(i == focus ? Th.ON_ACCENT : Color.WHITE);
                t.setOnClickListener(new OnClickListener() { public void onClick(View v) { focus = k; buildPanel(); gl.redraw(); } });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.setMargins(0, 0, dp(6), 0);
                chips.addView(t, lp);
            }
            HorizontalScrollView hs = new HorizontalScrollView(c);
            hs.setHorizontalScrollBarEnabled(false);
            hs.addView(chips);
            top.addView(hs, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView done = pill(c, Tr.ts("Done"));
            ((GradientDrawable) done.getBackground()).setColor(Th.ACCENT);
            done.setTextColor(Th.ON_ACCENT);
            done.setOnClickListener(new OnClickListener() { public void onClick(View v) { closePanel(); } });
            top.addView(done);
            panel.addView(top);

            TextView hint = new TextView(c);
            hint.setText(Tr.ts("Park beside straight lines, like a parking bay. Adjust each camera until the lines are straight and meet where the cameras join. Pinch to zoom."));
            hint.setTextColor(0xB3FFFFFF); hint.setTextSize(12);
            hint.setPadding(0, dp(8), 0, dp(4));
            panel.addView(hint);

            ScrollView sc = new ScrollView(c);
            LinearLayout list = new LinearLayout(c);
            list.setOrientation(LinearLayout.VERTICAL);
            sc.addView(list);
            int maxH = (int) (getHeight() * 0.42f);
            panel.addView(sc, new LinearLayout.LayoutParams(-1, maxH > dp(120) ? maxH : dp(220)));

            final int i = focus;
            final float base = YAW[i];
            slider(list, "Tilt", 0, 90, 1, "°", new Get() { public float get(Cam k) { return k.pitch; } public void set(Cam k, float v) { k.pitch = v; } });
            slider(list, "Turn", -30, 30, 0.5f, "°", new Get() { public float get(Cam k) { return k.yaw - base; } public void set(Cam k, float v) { k.yaw = base + v; } });
            slider(list, "Lean", -30, 30, 0.5f, "°", new Get() { public float get(Cam k) { return k.roll; } public void set(Cam k, float v) { k.roll = v; } });
            slider(list, "Height", 0.2f, 2.0f, 0.01f, " m", new Get() { public float get(Cam k) { return k.z; } public void set(Cam k, float v) { k.z = v; } });
            slider(list, "Forward / back", -L/2 - 1, L/2 + 1, 0.01f, " m", new Get() { public float get(Cam k) { return k.x; } public void set(Cam k, float v) { k.x = v; } });
            slider(list, "Sideways", -W/2 - 1, W/2 + 1, 0.01f, " m", new Get() { public float get(Cam k) { return k.y; } public void set(Cam k, float v) { k.y = v; } });
            slider(list, "Field of view", 90, 230, 1, "°", new Get() { public float get(Cam k) { return k.hfov; } public void set(Cam k, float v) { k.hfov = v; } });
            slider(list, "Fisheye", 0, 100, 1, "%", new Get() { public float get(Cam k) { return k.fish * 100; } public void set(Cam k, float v) { k.fish = v / 100f; } });
            slider(list, "Picture shift ↔", -20, 20, 0.2f, "%", new Get() { public float get(Cam k) { return k.ox * 100; } public void set(Cam k, float v) { k.ox = v / 100f; } });
            slider(list, "Picture shift ↕", -20, 20, 0.2f, "%", new Get() { public float get(Cam k) { return k.oy * 100; } public void set(Cam k, float v) { k.oy = v / 100f; } });

            LinearLayout row = new LinearLayout(c);
            row.setPadding(0, dp(8), 0, dp(4));
            TextView turn = pill(c, Tr.ts("Turn picture"));
            turn.setOnClickListener(new OnClickListener() { public void onClick(View v) { edit(i, new Get() { public float get(Cam k) { return 0; } public void set(Cam k, float x) { k.rot = (k.rot + 1) & 3; } }, 0); } });
            TextView mir = pill(c, Tr.ts("Mirror"));
            mir.setOnClickListener(new OnClickListener() { public void onClick(View v) { edit(i, new Get() { public float get(Cam k) { return 0; } public void set(Cam k, float x) { k.mirror = !k.mirror; } }, 0); } });
            TextView rst = pill(c, Tr.ts("Reset"));
            rst.setOnClickListener(new OnClickListener() { public void onClick(View v) {
                synchronized (cams) { cams[i].set(def(i, L, W)); }
                save(getContext(), cams, span); buildPanel(); gl.redraw();
            } });
            for (TextView b : new TextView[]{ turn, mir, rst }) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.setMargins(0, 0, dp(8), 0);
                row.addView(b, lp);
            }
            list.addView(row);
        }

        interface Get { float get(Cam k); void set(Cam k, float v); }

        void edit(int i, Get g, float v) {
            synchronized (cams) { g.set(cams[i], v); }
            gl.redraw();
            save(getContext(), cams, span);
        }

        void slider(LinearLayout list, String label, final float min, final float max, final float step, final String unit, final Get g) {
            final Context c = getContext();
            final int i = focus;
            LinearLayout head = new LinearLayout(c);
            TextView name = new TextView(c); name.setText(Tr.ts(label)); name.setTextColor(Color.WHITE); name.setTextSize(13);
            final TextView val = new TextView(c); val.setTextColor(0xB3FFFFFF); val.setTextSize(13);
            head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            head.addView(val);
            head.setPadding(0, dp(6), 0, 0);
            list.addView(head);
            final SeekBar sb = new SeekBar(c);
            final int n = Math.round((max - min) / step);
            sb.setMax(n);
            float cur; synchronized (cams) { cur = g.get(cams[i]); }
            sb.setProgress(Math.round((Math.max(min, Math.min(max, cur)) - min) / step));
            val.setText(fmt(cur, step, unit));
            try { sb.setProgressTintList(android.content.res.ColorStateList.valueOf(Th.ACCENT)); sb.setThumbTintList(android.content.res.ColorStateList.valueOf(Th.ACCENT)); } catch (Throwable ignored) {}
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int p, boolean user) {
                    if (!user) return;
                    float v = min + p * step;
                    val.setText(fmt(v, step, unit));
                    synchronized (cams) { g.set(cams[i], v); }
                    gl.redraw();
                }
                public void onStartTrackingTouch(SeekBar s) { getParent().requestDisallowInterceptTouchEvent(true); }
                public void onStopTrackingTouch(SeekBar s) { save(getContext(), cams, span); }
            });
            list.addView(sb, new LinearLayout.LayoutParams(-1, -2));
        }

        String fmt(float v, float step, String unit) {
            String n = step >= 1 ? String.valueOf(Math.round(v)) : step >= 0.1f ? String.format(Locale.US, "%.1f", v) : String.format(Locale.US, "%.2f", v);
            return n + unit;
        }
    }

    // ---------------------------------------------------------------- the renderer

    static final String GLSL = "// Bird's-eye stitcher. The ground (z = 0) is seen through four cameras that share one 2x2 mosaic.\n// Car frame: x forward, y left, z up, metres, origin at the car's centre on the ground.\n// Per camera i: R (rows: image right, image down, optical axis), C (position),\n// K = (f, a, maxTheta, 0) with r = f * tan(a*theta) / a, I = (cos rot, sin rot, mirror, tile aspect w/h),\n// O = centre offset, T = tile rect in mosaic uv (x0, y0, w, h).\nuniform SAMPLER uTex;\nuniform mat4 uST;\nuniform vec2 uHalf;\nuniform float uBlend;\nvarying vec2 vG;\n#CAMS\nvec4 cam(vec3 P, mat3 R, vec3 C, vec4 K, vec4 I, vec2 O, vec4 T) {\n    vec3 v = (P - C) * R;\n    float rho = length(v.xy);\n    float th = atan(rho, v.z);\n    if (th > K.z || K.y * th > 1.5) return vec4(0.0);\n    float r = K.x * tan(K.y * th) / K.y;\n    vec2 p = rho > 1e-6 ? v.xy / rho * r : vec2(0.0);\n    p.x *= I.z;\n    p = vec2(I.x * p.x - I.y * p.y, I.y * p.x + I.x * p.y);\n    vec2 s = vec2(0.5 + p.x + O.x, 0.5 + p.y * I.w + O.y);\n    if (s.x < 0.002 || s.y < 0.002 || s.x > 0.998 || s.y > 0.998) return vec4(0.0);\n    vec2 uv = T.xy + s * T.zw;\n    vec2 tx = (uST * vec4(uv.x, 1.0 - uv.y, 0.0, 1.0)).xy;\n    return vec4(TEX(uTex, tx).rgb, 1.0);\n}\nvoid main() {\n    vec3 P = vec3(vG, 0.0);\n    float u = vG.x / uHalf.x, w = vG.y / uHalf.y;\n    vec4 wt = vec4(u - abs(w), -w - abs(u), -u - abs(w), w - abs(u)); // front, right, rear, left\n    wt = smoothstep(-uBlend, uBlend, wt);\n    // uD dims the cameras not being adjusted, so the one being adjusted stands out.\n    vec4 s0 = cam(P, uR0, uC0, uK0, uI0, uO0, uT0); s0.rgb *= uD0; s0 *= wt.x;\n    vec4 s1 = cam(P, uR1, uC1, uK1, uI1, uO1, uT1); s1.rgb *= uD1; s1 *= wt.y;\n    vec4 s2 = cam(P, uR2, uC2, uK2, uI2, uO2, uT2); s2.rgb *= uD2; s2 *= wt.z;\n    vec4 s3 = cam(P, uR3, uC3, uK3, uI3, uO3, uT3); s3.rgb *= uD3; s3 *= wt.w;\n    vec4 a = s0 + s1 + s2 + s3;\n    gl_FragColor = a.a > 0.001 ? vec4(a.rgb / a.a, 1.0) : vec4(0.11, 0.12, 0.13, 1.0);\n}\n";

    static final class Gl implements SurfaceTexture.OnFrameAvailableListener {
        final AerialView v;
        final HandlerThread th;
        final Handler h;
        EGLDisplay dpy = EGL14.EGL_NO_DISPLAY;
        EGLContext ctx = EGL14.EGL_NO_CONTEXT;
        EGLConfig cfg;
        EGLSurface pbuf = EGL14.EGL_NO_SURFACE, win = EGL14.EGL_NO_SURFACE;
        SurfaceTexture st, winTex;
        Surface inSurf;
        int prog, oes, w = 1, hgt = 1;
        boolean frame, dead;
        final float[] stm = new float[16];
        FloatBuffer quad;
        int aP, uView, uST, uHalf, uBlend, uTex;
        final int[][] uc = new int[4][7];

        Gl(AerialView view) {
            v = view;
            th = new HandlerThread("aerial-gl");
            th.start();
            h = new Handler(th.getLooper());
            h.post(new Runnable() { public void run() { init(); } });
        }

        void init() {
            try {
                dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
                int[] ver = new int[2];
                EGL14.eglInitialize(dpy, ver, 0, ver, 1);
                int[] at = { EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT | EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE };
                EGLConfig[] cs = new EGLConfig[1]; int[] n = new int[1];
                EGL14.eglChooseConfig(dpy, at, 0, cs, 0, 1, n, 0);
                cfg = cs[0];
                ctx = EGL14.eglCreateContext(dpy, cfg, EGL14.EGL_NO_CONTEXT, new int[]{ EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE }, 0);
                pbuf = EGL14.eglCreatePbufferSurface(dpy, cfg, new int[]{ EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE }, 0);
                EGL14.eglMakeCurrent(dpy, pbuf, pbuf, ctx);
                int[] t = new int[1];
                GLES20.glGenTextures(1, t, 0); oes = t[0];
                GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oes);
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
                st = new SurfaceTexture(oes);
                st.setOnFrameAvailableListener(this, h);
                inSurf = new Surface(st);
                build();
                quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
                quad.put(new float[]{ -1,-1, 1,-1, -1,1, 1,1 }).position(0);
                android.opengl.Matrix.setIdentityM(stm, 0);
                input = inSurf;
            } catch (Throwable e) {
                input = null;
                v.post(new Runnable() { public void run() { v.unavailable(); } });
            }
        }

        static int shader(int type, String src) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            int[] ok = new int[1];
            GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) throw new RuntimeException(GLES20.glGetShaderInfoLog(s));
            return s;
        }

        void build() {
            StringBuilder cams = new StringBuilder();
            for (int i = 0; i < 4; i++) cams.append("uniform mat3 uR").append(i).append(";uniform vec3 uC").append(i).append(";uniform vec4 uK").append(i)
                .append(";uniform vec4 uI").append(i).append(";uniform vec2 uO").append(i).append(";uniform vec4 uT").append(i).append(";uniform float uD").append(i).append(";\n");
            String fs = "#extension GL_OES_EGL_image_external : require\nprecision highp float;\n#define SAMPLER samplerExternalOES\n#define TEX texture2D\n"
                + GLSL.replace("#CAMS", cams.toString());
            String vs = "attribute vec2 aP;uniform vec4 uView;varying vec2 vG;void main(){gl_Position=vec4(aP,0.,1.);vG=vec2(uView.x+aP.y*uView.z,uView.y-aP.x*uView.w);}";
            prog = GLES20.glCreateProgram();
            GLES20.glAttachShader(prog, shader(GLES20.GL_VERTEX_SHADER, vs));
            GLES20.glAttachShader(prog, shader(GLES20.GL_FRAGMENT_SHADER, fs));
            GLES20.glLinkProgram(prog);
            aP = GLES20.glGetAttribLocation(prog, "aP");
            uView = GLES20.glGetUniformLocation(prog, "uView");
            uST = GLES20.glGetUniformLocation(prog, "uST");
            uHalf = GLES20.glGetUniformLocation(prog, "uHalf");
            uBlend = GLES20.glGetUniformLocation(prog, "uBlend");
            uTex = GLES20.glGetUniformLocation(prog, "uTex");
            String[] nm = { "uR", "uC", "uK", "uI", "uO", "uT", "uD" };
            for (int i = 0; i < 4; i++) for (int k = 0; k < 7; k++) uc[i][k] = GLES20.glGetUniformLocation(prog, nm[k] + i);
        }

        void window(final SurfaceTexture s, final int ww, final int hh) {
            h.post(new Runnable() { public void run() {
                if (ctx == EGL14.EGL_NO_CONTEXT) return;
                try {
                    winTex = s;
                    win = EGL14.eglCreateWindowSurface(dpy, cfg, new Surface(s), new int[]{ EGL14.EGL_NONE }, 0);
                    w = ww; hgt = hh;
                    draw();
                } catch (Throwable e) { win = EGL14.EGL_NO_SURFACE; }
            } });
        }

        void size(final int ww, final int hh) { h.post(new Runnable() { public void run() { w = ww; hgt = hh; draw(); } }); }

        void noWindow(final SurfaceTexture s) {
            h.post(new Runnable() { public void run() {
                if (win != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglMakeCurrent(dpy, pbuf, pbuf, ctx);
                    EGL14.eglDestroySurface(dpy, win);
                    win = EGL14.EGL_NO_SURFACE;
                }
                winTex = null;
                s.release();
            } });
        }

        private final Runnable drawNow = new Runnable() { public void run() { draw(); } };
        void redraw() { h.removeCallbacks(drawNow); h.post(drawNow); }

        public void onFrameAvailable(SurfaceTexture s) {
            if (dead || ctx == EGL14.EGL_NO_CONTEXT) return;
            try {
                EGLSurface cur = win != EGL14.EGL_NO_SURFACE ? win : pbuf;
                EGL14.eglMakeCurrent(dpy, cur, cur, ctx);
                st.updateTexImage();
                st.getTransformMatrix(stm);
                frame = true;
                draw();
            } catch (Throwable ignored) {}
        }

        void draw() {
            if (dead || win == EGL14.EGL_NO_SURFACE) return;
            try {
                EGL14.eglMakeCurrent(dpy, win, win, ctx);
                GLES20.glViewport(0, 0, w, hgt);
                if (!frame || !active) {
                    GLES20.glClearColor(0.11f, 0.12f, 0.13f, 1f);
                    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
                    EGL14.eglSwapBuffers(dpy, win);
                    return;
                }
                GLES20.glUseProgram(prog);
                float hm = v.span / 2f, wm = hm * w / (float) hgt;
                GLES20.glUniform4f(uView, 0, 0, hm, wm);
                GLES20.glUniformMatrix4fv(uST, 1, false, stm, 0);
                GLES20.glUniform2f(uHalf, v.L / 2f, v.W / 2f);
                GLES20.glUniform1f(uBlend, 0.15f);
                GLES20.glUniform1i(uTex, 0);
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
                GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oes);
                float aspect = videoAspect();
                float[][] tiles = { {0,0}, {.5f,0}, {0,.5f}, {.5f,.5f} };
                for (int i = 0; i < 4; i++) {
                    Cam q = v.snapshotCam(i);
                    uniforms(i, q, aspect, tiles[i], v.focus < 0 || v.focus == i ? 1f : 0.45f);
                }
                GLES20.glEnableVertexAttribArray(aP);
                GLES20.glVertexAttribPointer(aP, 2, GLES20.GL_FLOAT, false, 0, quad);
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
                EGL14.eglSwapBuffers(dpy, win);
            } catch (Throwable ignored) {}
        }

        void uniforms(int i, Cam q, float aspect, float[] tile, float dim) {
            double r = Math.PI / 180, y = q.yaw * r, p = q.pitch * r, ro = q.roll * r;
            double[] d = { Math.cos(p) * Math.cos(y), Math.cos(p) * Math.sin(y), -Math.sin(p) };
            double[] r0 = { Math.sin(y), -Math.cos(y), 0 };
            double[] dn0 = { d[1]*r0[2]-d[2]*r0[1], d[2]*r0[0]-d[0]*r0[2], d[0]*r0[1]-d[1]*r0[0] };
            float[] m = new float[9];
            for (int k = 0; k < 3; k++) {
                m[k] = (float) (Math.cos(ro) * r0[k] + Math.sin(ro) * dn0[k]);
                m[3 + k] = (float) (-Math.sin(ro) * r0[k] + Math.cos(ro) * dn0[k]);
                m[6 + k] = (float) d[k];
            }
            GLES20.glUniformMatrix3fv(uc[i][0], 1, false, m, 0);
            GLES20.glUniform3f(uc[i][1], q.x, q.y, q.z);
            double a = Math.max(0.02, 1 - 0.98 * q.fish), th = q.hfov / 2 * r;
            if (a * th > 1.45) a = 1.45 / th;
            double f = 0.5 / (Math.tan(a * th) / a);
            GLES20.glUniform4f(uc[i][2], (float) f, (float) a, (float) Math.min(th + 15 * r, 100 * r), 0);
            double k = q.rot * Math.PI / 2;
            GLES20.glUniform4f(uc[i][3], (float) Math.cos(k), (float) Math.sin(k), q.mirror ? -1 : 1, aspect);
            GLES20.glUniform2f(uc[i][4], q.ox, q.oy);
            GLES20.glUniform4f(uc[i][5], tile[0], tile[1], .5f, .5f);
            GLES20.glUniform1f(uc[i][6], dim);
        }

        void quit() {
            dead = true;
            h.post(new Runnable() { public void run() {
                try {
                    if (input == inSurf) input = null;
                    if (dpy != EGL14.EGL_NO_DISPLAY) {
                        EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                        if (win != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(dpy, win);
                        if (pbuf != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(dpy, pbuf);
                        if (ctx != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(dpy, ctx);
                    }
                    if (inSurf != null) inSurf.release();
                    if (st != null) st.release();
                } catch (Throwable ignored) {}
                th.quitSafely();
            } });
        }
    }
}
