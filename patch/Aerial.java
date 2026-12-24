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
 * On the Atto 3 and Sealion 7 it starts from BYD's own factory calibration (lens, angle and position of each camera, from the
 * car's 360 view app), and Adjust makes small corrections on top. On other models it starts from typical values,
 * and every camera's position, angle and lens can be adjusted. Settings are saved on the phone.
 *
 * Hooks: LiveActivity.<init> adds the "Aerial" chip (index 5), onCreate calls attach(), switchMode() and the
 * stream start ask view()/select() for the car view number (0, the four cameras, when Aerial is chosen).
 * H264Decoder.start() asks out() which Surface to decode into, drain() calls tick() so the switch between the
 * normal picture and the aerial renderer happens on the decoder's thread, and release() calls gone().
 */
public final class Aerial {
    private Aerial() {}

    public static final int MODE = 5, MODE3D = 6;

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
            active = mode == MODE || mode == MODE3D;
            view.setVisibility(active ? View.VISIBLE : View.GONE);
            view.set3d(mode == MODE3D);
            if (active) view.auto();
        } catch (Throwable t) { view = null; active = false; }
        LiveUi.attach(a);
    }

    /** Called when a chip is tapped: shows or hides the aerial view, returns the view number to ask the car for. */
    public static int select(Activity a, int mode) {
        active = (mode == MODE || mode == MODE3D) && view != null;
        if (view != null) {
            view.setVisibility(active ? View.VISIBLE : View.GONE);
            if (!active) view.closePanel();
            view.set3d(mode == MODE3D);
            if (active) view.auto();
        }
        LiveUi.chosen(mode);
        if (noSwap) restartStream();
        return view(mode);
    }

    public static int view(int mode) { return mode == MODE || mode == MODE3D ? 0 : mode; }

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
        // BYD factory calibration (kb = true): rotation (columns: right, down, axis), position, lens; the user's
        // corrections are small turns (degrees) and moves (metres) on top.
        boolean kb; float[] R0, C0, F, K, O0; float ar, dTilt, dTurn, dLean, dx, dy, dz;
        Cam copy() { Cam c = new Cam(); c.set(this); return c; }
        void set(Cam o) { x=o.x; y=o.y; z=o.z; yaw=o.yaw; pitch=o.pitch; roll=o.roll; hfov=o.hfov; fish=o.fish; ox=o.ox; oy=o.oy; rot=o.rot; mirror=o.mirror;
            kb=o.kb; ar=o.ar; R0=o.R0; C0=o.C0; F=o.F; K=o.K; O0=o.O0; dTilt=o.dTilt; dTurn=o.dTurn; dLean=o.dLean; dx=o.dx; dy=o.dy; dz=o.dz; }
        JSONObject json() throws Exception {
            return new JSONObject().put("x",x).put("y",y).put("z",z).put("yaw",yaw).put("pitch",pitch).put("roll",roll)
                .put("hfov",hfov).put("fish",fish).put("ox",ox).put("oy",oy).put("rot",rot).put("mirror",mirror)
                .put("kb",kb).put("dTilt",dTilt).put("dTurn",dTurn).put("dLean",dLean).put("dx",dx).put("dy",dy).put("dz",dz);
        }
        void read(JSONObject o) {
            dTilt=(float)o.optDouble("dTilt",0); dTurn=(float)o.optDouble("dTurn",0); dLean=(float)o.optDouble("dLean",0);
            dx=(float)o.optDouble("dx",0); dy=(float)o.optDouble("dy",0); dz=(float)o.optDouble("dz",0);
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

    /**
     * BYD's own factory calibration for the Atto 3 (project SC2E2), from the car's 360 view app (AutoVideo,
     * resource_byd/sc2e2 avm_config.yaml). Per camera, in app order front, right, rear, left: the rotation from
     * camera to car (column-major: image right, image down, optical axis), the position in metres from the car's
     * centre (x forward, y left, z up), the focal lengths in picture widths, the equidistant fisheye terms
     * k1..k4 and the lens centre offset. Cameras are 1920 x 1300.
     */
    static final float[][] ATTO3 = {
            { 0.018785f, -0.999222f, 0.034684f, -0.292224f, -0.038662f, -0.955568f, 0.956165f, 0.007814f, -0.292723f,  2.209867f, -0.000978f, 0.676967f,  0.231610f, 0.231571f,  0.157910f, -0.078342f, 0.024175f, -0.002953f,  -0.000154f, 0.000072f },
            { -0.999779f, -0.020497f, -0.004739f, -0.009050f, 0.622377f, -0.782666f, 0.018992f, -0.782449f, -0.622424f,  0.591224f, -0.996176f, 1.086442f,  0.230597f, 0.230873f,  0.157820f, -0.078894f, 0.024721f, -0.003081f,  0.000342f, 0.000006f },
            { 0.020572f, 0.999671f, -0.015330f, 0.520900f, -0.023804f, -0.853286f, -0.853370f, 0.009569f, -0.521218f,  -2.190039f, 0.062440f, 0.685572f,  0.231975f, 0.232009f,  0.155954f, -0.074792f, 0.022724f, -0.002773f,  -0.000168f, 0.001685f },
            { 0.999797f, -0.020047f, 0.002018f, -0.011573f, -0.653401f, -0.756923f, 0.016493f, 0.756746f, -0.653500f,  0.612196f, 1.020676f, 1.072928f,  0.230959f, 0.231090f,  0.156490f, -0.076696f, 0.023431f, -0.002852f,  0.000099f, -0.001450f }
    };
    static final float ATTO3_L = 4.4313f, ATTO3_W = 1.862f, ATTO3_ASPECT = 1920f / 1300f;

    static boolean atto3(Context c) {
        String k = "";
        try { k = VehicleStage.modelKey(c); } catch (Throwable ignored) {}
        return k.startsWith("atto3") || k.startsWith("yuanplus");
    }

    static boolean sealion7(Context c) { return VehicleStage.modelKey(c).startsWith("sealion7"); }

    static Cam factory(AerialCal cal, int i) {
        float[] a = cal.cams[i];
        Cam c = new Cam();
        c.kb = true; c.ar = cal.aspect;
        c.R0 = java.util.Arrays.copyOfRange(a, 0, 9); c.C0 = java.util.Arrays.copyOfRange(a, 9, 12);
        c.F = java.util.Arrays.copyOfRange(a, 12, 14); c.K = java.util.Arrays.copyOfRange(a, 14, 18); c.O0 = java.util.Arrays.copyOfRange(a, 18, 20);
        c.yaw = YAW[i];
        return c;
    }

    static Cam def(int i, float L, float W, AerialCal cal) { return cal != null ? factory(cal, i) : def(i, L, W); }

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

    /** A number typed for a slider, or NaN when it isn't one or doesn't fit. It may be finer than the slider's steps. */
    static float typed(String s, float min, float max) {
        try {
            float v = Float.parseFloat(s.trim().replace(',', '.'));
            return v >= min && v <= max ? v : Float.NaN;
        } catch (NumberFormatException e) { return Float.NaN; }
    }

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_aerial", 0); }

    static Cam[] load(Context c, float L, float W, AerialCal cal) {
        boolean kb = cal != null;
        Cam[] cams = new Cam[4];
        for (int i = 0; i < 4; i++) cams[i] = def(i, L, W, cal);
        try {
            JSONArray a = new JSONArray(sp(c).getString("cams", "[]"));
            // Settings made for the other camera model (for example 3.6.0's guesses) don't carry over.
            for (int i = 0; i < 4 && i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (o.optBoolean("kb", false) == kb) cams[i].read(o);
            }
        } catch (Throwable ignored) {}
        return cams;
    }

    static final AerialCal ATTO3_CAL = new AerialCal(ATTO3_L, ATTO3_W, ATTO3_ASPECT, ATTO3, new float[]{ 30, 10 }, new float[]{ 50, 25 });

    /**
     * The Sealion 7 has no camera settings in its own 360 app. These are BYD's for project "ufejkl", from the Atto 3's app:
     * a car of almost the same size (4.82 x 1.945 m), and roughly fit an owner's pictures. BYD doesn't name the model.
     */
    static final AerialCal SEALION7_CAL = AerialSets.find("ufejkl").cal;

    /**
     * Sealion 7 Performance, 2025: worked out from one car's pictures and BYD's own top view of the same spot, not
     * factory values. Per camera: tilt, turn, lean, height, forward / back, sideways, field of view, fisheye %.
     */
    static final float[][] SEALION7 = {
        { 14.5f, 0, -0.5f, 0.67f, 2.35f, 0, 194, 63 }, { 38.5f, 0, 0.5f, 1.22f, 0.69f, -1.05f, 194, 63 },
        { 34, 0.5f, 0, 0.94f, -2.27f, 0, 194, 63 }, { 36.5f, 1, 0.5f, 1.17f, 0.67f, 1.04f, 194, 63 } };
    static final String OWNER = "owner";

    static Cam preset(float[][] p, int i) {
        Cam c = new Cam(); float[] a = p[i];
        c.pitch = a[0]; c.yaw = YAW[i] + a[1]; c.roll = a[2]; c.z = a[3]; c.x = a[4]; c.y = a[5]; c.hfov = a[6]; c.fish = a[7] / 100f;
        return c;
    }

    /** The camera set the owner picked for this model: a BYD project code, OWNER, or "" when none was picked. */
    static String picked(Context c) {
        SharedPreferences p = sp(c);
        return VehicleStage.modelKey(c).equals(p.getString("setModel", null)) ? p.getString("set", "") : "";
    }

    /** BYD's settings for this car: built in for the Atto 3 and Sealion 7, otherwise what the car sent before for the same model. */
    static AerialCal cal(Context c) {
        if (atto3(c)) return ATTO3_CAL;
        try {
            SharedPreferences p = sp(c);
            if (picked(c).equals(OWNER)) return null;
            AerialSets.Set set = AerialSets.find(picked(c));
            if (set != null) return set.cal;
            if (sealion7(c)) return p.getBoolean("calOff", false) ? null : SEALION7_CAL;
            if (VehicleStage.modelKey(c).equals(p.getString("calModel", null))) return AerialCal.parse(p.getString("cal", ""));
        } catch (RuntimeException ignored) {}
        return null;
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
        // null: no factory settings, so typical values the user lines up
        volatile AerialCal cal;
        volatile float L, W;
        volatile boolean kb;
        private boolean asked;
        final Cam[] cams;
        float span;
        int focus = -1;
        LinearLayout panel;
        final ScaleGestureDetector pinch;
        // 3D (experimental): orbit camera around the car (degrees, metres) and the 3D car drawn over the bowl
        volatile boolean d3;
        volatile float yaw = 210, pitch = 25, dist = 7.8f; // as in BYD's 3D view
        android.webkit.WebView car3d;
        boolean car3dReady;
        float lastX, lastY; boolean dragging;

        AerialView(Context c) {
            super(c);
            setBackgroundColor(0xFF1C1F21);
            cal = cal(c);
            kb = cal != null;
            float[] d = kb ? new float[]{ cal.L, cal.W } : dims(c); L = d[0]; W = d[1];
            cams = load(c, L, W, cal);
            span = Math.max(6f, Math.min(20f, sp(c).getFloat("span", kb ? 12.18f : L + 6.5f)));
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
                    if (d3) { dist = Math.max(4f, Math.min(10.5f, dist / g.getScaleFactor())); orbitChanged(); return true; }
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

        @Override public boolean onTouchEvent(MotionEvent e) {
            pinch.onTouchEvent(e);
            if (d3) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) { lastX = e.getX(); lastY = e.getY(); dragging = true; getParent().requestDisallowInterceptTouchEvent(true); }
                else if (a == MotionEvent.ACTION_POINTER_DOWN) dragging = false;
                else if (a == MotionEvent.ACTION_MOVE && dragging && e.getPointerCount() == 1 && !pinch.isInProgress()) {
                    float dx = e.getX() - lastX, dy = e.getY() - lastY; lastX = e.getX(); lastY = e.getY();
                    float k = 180f / Math.max(1, getWidth());
                    yaw = (yaw - dx * k + 360) % 360;
                    pitch = Math.max(8f, Math.min(85f, pitch + dy * k));
                    orbitChanged();
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) dragging = false;
            }
            return true;
        }

        /** In 3D the 3D car sits on top but the drags are for the orbit, except over the Adjust panel. */
        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            if (!d3) return false;
            if (panel != null && e.getY() >= panel.getTop()) return false;
            if (e.getX() >= adjust.getLeft() && e.getX() <= adjust.getRight() && e.getY() >= adjust.getTop() && e.getY() <= adjust.getBottom()) return false;
            return true;
        }

        /** The orbit camera, in the car's frame: eye and target (metres), vertical field of view (degrees). */
        float[] eye() {
            double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
            return new float[]{ (float) (dist * Math.cos(p) * Math.cos(y)), (float) (dist * Math.cos(p) * Math.sin(y)), (float) (0.6 + dist * Math.sin(p)) };
        }
        static final float[] TARGET = { 0, 0, 0.6f };
        static final float FOV = 45f;

        void orbitChanged() {
            gl.redraw();
            if (car3d != null && car3dReady) {
                float[] e = eye();
                float asp = getWidth() / (float) Math.max(1, getHeight());
                car3d.evaluateJavascript(String.format(Locale.US,
                    "window.setOrbit&&window.setOrbit({eye:[%f,%f,%f],target:[%f,%f,%f],fov:%f,aspect:%f,L:%f})",
                    e[0], e[1], e[2], TARGET[0], TARGET[1], TARGET[2], FOV, asp, L), null);
            }
        }

        void set3d(boolean on) {
            if (d3 == on) return;
            d3 = on;
            car.setVisibility(on ? GONE : VISIBLE);
            if (on) {
                showCar3d();
                try {
                    if (!sp(getContext()).getBoolean("hint3d", false)) {
                        android.widget.Toast.makeText(getContext(), Tr.ts("Experimental: drag to look around, pinch to zoom."), android.widget.Toast.LENGTH_LONG).show();
                        sp(getContext()).edit().putBoolean("hint3d", true).apply();
                    }
                } catch (Throwable ignored) {}
            } else if (car3d != null) car3d.setVisibility(GONE);
            gl.redraw();
        }

        /** Your 3D car (paint and decals) on a see-through page over the camera bowl, moved with the same camera. */
        void showCar3d() {
            if (car3d != null) { car3d.setVisibility(VISIBLE); orbitChanged(); return; }
            String model = "";
            try {
                String key = VehicleStage.modelKey(getContext());
                for (String item : "atto2 atto3 atto3-evo destroyer dolphin han m6 seagull seal seal-u seal-u-dmi seal6-gt sealion7 tang".split(" "))
                    if (item.replace("-", "").equals(key)) model = item;
            } catch (Throwable ignored) {}
            if (model.isEmpty()) return;
            try {
                final android.webkit.WebView w = new android.webkit.WebView(getContext());
                car3d = w;
                w.setBackgroundColor(Color.TRANSPARENT);
                w.getSettings().setJavaScriptEnabled(true);
                w.getSettings().setAllowFileAccess(false);
                w.getSettings().setAllowContentAccess(false);
                w.setWebViewClient(new VehicleStage.LocalAssets(getContext()));
                w.setWebChromeClient(new android.webkit.WebChromeClient() {
                    @Override public void onReceivedTitle(android.webkit.WebView v, String title) {
                        if (v != car3d || !"vehicle-ready".equals(title) || car3dReady) return;
                        car3dReady = true;
                        try {
                            com.overdrive.remote.api.CarSnapshot s = com.overdrive.remote.CarRepo.INSTANCE.cached(getContext());
                            if (s != null) v.evaluateJavascript("window.updateVehicle(" + VehicleStage.encode(getContext(), s) + ")", null);
                        } catch (Throwable ignored) {}
                        orbitChanged();
                    }
                });
                w.setFocusable(false);
                addView(w, indexOfChild(adjust), new LayoutParams(-1, -1));
                w.loadUrl(VehicleStage.ORIGIN + "index.html?style=" + Sty.get(getContext()) + "&view=live#" + model);
            } catch (Throwable t) { car3d = null; }
        }

        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) { super.onLayout(ch, l, t, r, b); placeCar(); if (d3 && ch) orbitChanged(); }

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
            if (car3d != null) { try { car3d.destroy(); } catch (Throwable ignored) {} car3d = null; }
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
            boolean guess = !picked(c).isEmpty() || kb && sealion7(c);
            hint.setText(Tr.ts("Tap a number to type it.") + " " + Tr.ts(guess
                ? "This camera set is a guess for your car. If the lines on the ground don't meet, try another set. Pinch to zoom." : kb
                ? "Your car's factory camera settings are already in. If a line doesn't meet where two cameras join, nudge that camera a little. Pinch to zoom."
                : "Park beside straight lines, like a parking bay. Adjust each camera until the lines are straight and meet where the cameras join. Pinch to zoom."));
            hint.setTextColor(0xB3FFFFFF); hint.setTextSize(12);
            hint.setPadding(0, dp(8), 0, dp(4));
            panel.addView(hint);
            if (cal != ATTO3_CAL) {
                String now = picked(c).isEmpty() && kb && sealion7(c) ? "ufejkl" : picked(c);
                TextView set = pill(c, Tr.ts("Camera set") + (now.isEmpty() ? "" : " · " + (now.equals(OWNER) ? Tr.ts("Owner's pictures") : now)));
                set.setGravity(Gravity.CENTER);
                set.setMinHeight(dp(48));
                set.setOnClickListener(v -> sets(now));
                panel.addView(set, new LinearLayout.LayoutParams(-1, -2));
            }
            ScrollView sc = new ScrollView(c);
            LinearLayout list = new LinearLayout(c);
            list.setOrientation(LinearLayout.VERTICAL);
            sc.addView(list);
            int maxH = (int) (getHeight() * 0.42f);
            panel.addView(sc, new LinearLayout.LayoutParams(-1, maxH > dp(120) ? maxH : dp(220)));

            final int i = focus;
            final float base = YAW[i];
            if (kb) {
                // Factory calibration: small corrections on top of BYD's values.
                slider(list, "Tilt", -15, 15, 0.2f, "°", new Get() { public float get(Cam k) { return k.dTilt; } public void set(Cam k, float v) { k.dTilt = v; } });
                slider(list, "Turn", -15, 15, 0.2f, "°", new Get() { public float get(Cam k) { return k.dTurn; } public void set(Cam k, float v) { k.dTurn = v; } });
                slider(list, "Lean", -15, 15, 0.2f, "°", new Get() { public float get(Cam k) { return k.dLean; } public void set(Cam k, float v) { k.dLean = v; } });
                slider(list, "Height", -0.3f, 0.3f, 0.01f, " m", new Get() { public float get(Cam k) { return k.dz; } public void set(Cam k, float v) { k.dz = v; } });
                slider(list, "Forward / back", -0.3f, 0.3f, 0.01f, " m", new Get() { public float get(Cam k) { return k.dx; } public void set(Cam k, float v) { k.dx = v; } });
                slider(list, "Sideways", -0.3f, 0.3f, 0.01f, " m", new Get() { public float get(Cam k) { return k.dy; } public void set(Cam k, float v) { k.dy = v; } });
            } else {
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
            }
            if (kb) {
                slider(list, "Picture shift ↔", -20, 20, 0.2f, "%", new Get() { public float get(Cam k) { return k.ox * 100; } public void set(Cam k, float v) { k.ox = v / 100f; } });
                slider(list, "Picture shift ↕", -20, 20, 0.2f, "%", new Get() { public float get(Cam k) { return k.oy * 100; } public void set(Cam k, float v) { k.oy = v / 100f; } });
            }
            LinearLayout row = new LinearLayout(c);
            row.setPadding(0, dp(8), 0, dp(4));
            TextView turn = pill(c, Tr.ts("Turn picture"));
            turn.setOnClickListener(new OnClickListener() { public void onClick(View v) { edit(i, new Get() { public float get(Cam k) { return 0; } public void set(Cam k, float x) { k.rot = (k.rot + 1) & 3; } }, 0); } });
            TextView mir = pill(c, Tr.ts("Mirror"));
            mir.setOnClickListener(new OnClickListener() { public void onClick(View v) { edit(i, new Get() { public float get(Cam k) { return 0; } public void set(Cam k, float x) { k.mirror = !k.mirror; } }, 0); } });
            TextView rst = pill(c, Tr.ts("Reset"));
            rst.setOnClickListener(new OnClickListener() { public void onClick(View v) {
                synchronized (cams) { cams[i].set(def(i, L, W, cal)); }
                save(getContext(), cams, span); buildPanel(); gl.redraw();
            } });
            for (TextView b : new TextView[]{ turn, mir, rst }) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.setMargins(0, 0, dp(8), 0);
                row.addView(b, lp);
            }
            list.addView(row);
            if (cal == ATTO3_CAL) return;
            LinearLayout byd = new LinearLayout(c);
            byd.setPadding(0, dp(4), 0, dp(8));
            TextView b = pill(c, Tr.ts(kb ? "Remove BYD's settings" : "Use BYD's settings"));
            b.setOnClickListener(new OnClickListener() { public void onClick(View v) {
                if (!kb && sealion7(getContext())) { sp(getContext()).edit().putBoolean("calOff", false).apply(); use(SEALION7_CAL); return; }
                if (!kb) { ask("", true); return; }
                sp(getContext()).edit().remove("cal").remove("calModel").putBoolean("calOff", true).apply();
                use(null);
            } });
            byd.addView(b);
            list.addView(byd);
        }

        /** Every camera set to try, the ones for a car nearest this one's size first. */
        void sets(String now) {
            final Context c = getContext();
            float[] d = dims(c);
            java.util.List<AerialSets.Set> all = new java.util.ArrayList<>(java.util.Arrays.asList(AerialSets.all()));
            java.util.Collections.sort(all, (a, b) -> Float.compare(Math.abs(a.cal.L - d[0]) + Math.abs(a.cal.W - d[1]), Math.abs(b.cal.L - d[0]) + Math.abs(b.cal.W - d[1])));
            int own = sealion7(c) ? 1 : 0, at = own == 1 && now.equals(OWNER) ? 0 : -1;
            String[] names = new String[all.size() + own];
            if (own == 1) names[0] = Tr.ts("Owner's pictures") + " (Sealion 7)";
            for (int i = 0; i < all.size(); i++) {
                AerialSets.Set s = all.get(i);
                // Codes, sizes and car names read left to right in Arabic too.
                names[i + own] = "\u2066" + s.codes + " (" + (s.car.isEmpty() ? "?" : s.car) + ")\u2069\n"
                    + "\u2066" + s.cal.L + " × " + s.cal.W + " m" + "\u2069";
                if (java.util.Arrays.asList(s.codes.split(" / ")).contains(now)) at = i + own;
            }
            android.app.AlertDialog list = Tr.show(new android.app.AlertDialog.Builder(c, CarPage.THEME).setTitle("Camera set")
                .setSingleChoiceItems(names, at, (dialog, i) -> {
                    dialog.dismiss();
                    boolean owner = own == 1 && i == 0;
                    use(owner ? null : all.get(i - own).cal);
                    if (owner) {
                        synchronized (cams) { for (int k = 0; k < 4; k++) cams[k].set(preset(SEALION7, k)); }
                        save(c, cams, span);
                    }
                    sp(c).edit().putString("set", owner ? OWNER : all.get(i - own).codes.split(" / ")[0]).putString("setModel", VehicleStage.modelKey(c)).apply();
                    if (panel != null) buildPanel();
                    gl.redraw();
                })
                .setNegativeButton("Cancel", null));
            // Not scrolled right to the one in use: the best matches sit above it.
            list.getListView().setSelection(Math.max(0, at - 3));
        }

        /** Switches to BYD's settings, or back to typical ones, and starts the small corrections afresh. */
        void use(AerialCal k) {
            sp(getContext()).edit().remove("cams").remove("set").remove("setModel").apply();
            float[] d = k != null ? new float[]{ k.L, k.W } : dims(getContext());
            synchronized (cams) {
                L = d[0]; W = d[1]; cal = k; kb = k != null;
                for (int i = 0; i < 4; i++) cams[i].set(def(i, L, W, k));
            }
            if (panel != null) buildPanel();
            placeCar();
            orbitChanged();
        }

        /** Looks for BYD's settings by itself the first time, unless the cameras were already lined up by hand. */
        void auto() {
            if (asked || kb) return;
            asked = true;
            SharedPreferences p = sp(getContext());
            if (!p.getBoolean("calOff", false) && p.getString("cams", "[]").equals("[]")) ask("", false);
        }

        /** Asks OverDrive for BYD's camera settings: for this car, or for a named project of BYD's 360 app. */
        void ask(final String project, final boolean tell) {
            final Context c = getContext();
            final String model = VehicleStage.modelKey(c);
            OdKit.get(c, "/api/cameras/calibration" + (project.isEmpty() ? "" : "?project=" + android.net.Uri.encode(project)), 30000, j -> {
                if (!isAttachedToWindow() || kb) return;
                if (j == null || !j.optBoolean("success")) {
                    if (tell) say("Couldn't get BYD's settings. The car must be awake and have a newer OverDrive.");
                    return;
                }
                if (!j.isNull("config")) {
                    String yaml = j.optString("config");
                    AerialCal k = null;
                    try { k = AerialCal.parse(yaml); } catch (RuntimeException ignored) { /* another layout: keep typical values */ }
                    if (k != null) {
                        sp(c).edit().putString("cal", yaml).putString("calModel", model).putBoolean("calOff", false).apply();
                        use(k);
                        say("BYD's camera settings are in. If it looks worse, tap Adjust and remove them.");
                    } else if (tell) say("BYD's settings for this car can't be used here.");
                } else {
                    JSONArray projects = j.optJSONArray("projects");
                    // OverDrive before pull request 2579 doesn't send the car type.
                    boolean typed = !j.isNull("carType");
                    String own = project.isEmpty() && typed ? AerialCal.project(j.optString("carType"), projects) : null;
                    if (own != null) ask(own, tell);
                    else if (!tell) return;
                    else if (project.isEmpty() && !typed && projects != null && projects.length() > 0) askType(projects);
                    else say("BYD's 360 app on this car has no settings for it.");
                }
            });
        }

        /** This OverDrive doesn't send the car type number, so the owner gives it. */
        private void askType(final JSONArray projects) {
            final Context c = getContext();
            final android.widget.EditText in = new android.widget.EditText(c);
            in.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            in.setHint(Tr.ts("Car type number"));
            FrameLayout box = new FrameLayout(c);
            box.setPadding(dp(22), dp(8), dp(22), 0);
            box.addView(in);
            Tr.show(new android.app.AlertDialog.Builder(c, CarPage.THEME).setTitle("Car type number").setView(box)
                .setMessage(Tr.ts("In OverDrive on the car, open Diagnostics, then ADB Console, and run this. Enter the number it shows.") + "\n\ngetprop persist.sys.car.type")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Continue", (d, w) -> {
                    String p = AerialCal.project(in.getText().toString(), projects);
                    if (p != null) ask(p, true);
                    else say("BYD's 360 app on this car has no settings for it.");
                }));
        }

        private void say(String s) { Tr.makeText(getContext(), s, android.widget.Toast.LENGTH_LONG).show(); }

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
            final TextView val = new TextView(c); val.setTextColor(Color.WHITE); val.setTextSize(13);
            val.setPaintFlags(val.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setMinimumHeight(dp(44));
            head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            head.addView(val);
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
            head.setOnClickListener(x -> {
                float now; synchronized (cams) { now = g.get(cams[i]); }
                final android.widget.EditText in = new android.widget.EditText(c);
                in.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
                in.setText(String.format(Locale.US, "%.2f", now));
                in.setSelectAllOnFocus(true);
                FrameLayout box = new FrameLayout(c);
                box.setPadding(dp(22), dp(8), dp(22), 0);
                box.addView(in);
                Tr.show(new android.app.AlertDialog.Builder(c, CarPage.THEME).setTitle(Tr.ts(NAMES[i]) + " · " + Tr.ts(label)).setView(box)
                    .setMessage(fmt0(min, step, unit) + "  …  " + fmt0(max, step, unit))
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Save", (d, w) -> {
                        float v = typed(in.getText().toString(), min, max);
                        if (Float.isNaN(v)) { say("That number is out of range."); return; }
                        edit(i, g, v);
                        sb.setProgress(Math.round((v - min) / step));
                        val.setText(fmt(v, step, unit));
                    }));
            });
        }

        String fmt(float v, float step, String unit) {
            String sign = kb && v > 0.0001f && !unit.equals("%") ? "+" : "";
            return sign + fmt0(v, step, unit);
        }

        String fmt0(float v, float step, String unit) {
            String n = step >= 1 && Math.abs(v - Math.round(v)) < 0.05f ? String.valueOf(Math.round(v)) : step >= 0.1f ? String.format(Locale.US, "%.1f", v) : String.format(Locale.US, "%.2f", v);
            return n + unit;
        }
    }

    // ---------------------------------------------------------------- the renderer

    static final String GLSL = "// Bird's-eye stitcher. The ground (z = 0) is seen through four cameras that share one 2x2 mosaic.\n// Car frame: x forward, y left, z up, metres, origin at the car's centre on the ground. POSITION is the\n// point being drawn: on the ground (z = 0) for the aerial view, on the bowl around the car for 3D.\n// Per camera i: R (columns: image right, image down, optical axis, in car axes), C (position),\n// K = (f, a, maxTheta, mode). mode 0: r = f * tan(a*theta) / a (adjustable lens). mode 1: BYD's factory lens,\n// equidistant fisheye theta_d = theta * (1 + k1 t^2 + k2 t^4 + k3 t^6 + k4 t^8) with L = (k1..k4).\n// F = (fx, fy) in picture widths. I = (cos rot, sin rot, mirror, picture aspect w/h).\n// O = principal point offset plus the user's shift, T = tile rect in mosaic uv (x0, y0, w, h).\nuniform SAMPLER uTex;\nuniform mat4 uST;\nuniform vec2 uHalf;\n// Joins: per car end, (cos, sin) of the join line's angle from the bumper line and tan(half the blend angle).\nuniform vec3 uSeamF;\nuniform vec3 uSeamR;\n// uProbe picks one camera, untouched, to measure its colours. uLook = (fill under the car, brightness lift).\nuniform vec4 uProbe;\nuniform vec2 uLook;\nVARYINGS\n#CAMS\nvec4 cam(vec3 P, mat3 R, vec3 C, vec4 K, vec4 L, vec2 F, vec4 I, vec2 O, vec4 T) {\n    vec3 v = (P - C) * R;\n    float rho = length(v.xy);\n    float th = atan(rho, v.z);\n    if (th > K.z) return vec4(0.0);\n    float td;\n    if (K.w > 0.5) {\n        float t2 = th * th;\n        td = th * (1.0 + t2 * (L.x + t2 * (L.y + t2 * (L.z + t2 * L.w))));\n    } else {\n        if (K.y * th > 1.5) return vec4(0.0);\n        td = tan(K.y * th) / K.y;\n    }\n    vec2 p = rho > 1e-6 ? v.xy / rho * td * F : vec2(0.0);\n    p.x *= I.z;\n    p = vec2(I.x * p.x - I.y * p.y, I.y * p.x + I.x * p.y);\n    vec2 s = vec2(0.5 + p.x + O.x, 0.5 + p.y * I.w + O.y);\n    if (s.x < 0.002 || s.y < 0.002 || s.x > 0.998 || s.y > 0.998) return vec4(0.0);\n    vec2 uv = T.xy + s * T.zw;\n    vec2 tx = (uST * vec4(uv.x, 1.0 - uv.y, 0.0, 1.0)).xy;\n    return vec4(TEX(uTex, tx).rgb, 1.0);\n}\nvec4 shown(vec4 s, vec3 ga, vec3 gb, float t, float w) { return vec4(s.rgb * mix(gb, ga, t), s.a) * w; }\nvoid main() {\n    vec3 P = POSITION;\n    float probe = dot(uProbe, vec4(1.0)), shade = 1.0;\n    // Under the car no camera sees the ground: mirror what is just outside it, darker, like a shadow.\n    if (uLook.x * (1.0 - probe) > 0.5) {\n        vec2 q = abs(P.xy) - uHalf - 0.06;\n        float sd = max(q.x, q.y);\n        if (sd < 0.0) {\n            if (q.x > q.y) P.x -= 2.0 * q.x * sign(P.x); else P.y -= 2.0 * q.y * sign(P.y);\n        } else sd = length(max(q, 0.0));\n        shade = mix(0.1, 1.0, smoothstep(-0.4, 0.15, sd));\n    }\n    // Which end's joins this point is near, and how far it is on the front or rear camera's side of the join.\n    vec3 sm = P.x > 0.0 ? uSeamF : uSeamR;\n    vec2 d = abs(P.xy) - uHalf, o = max(d, 0.0);\n    float h = clamp(length(o) * sm.z, 0.05, 0.25);\n    float e = smoothstep(-h, h, d.x * sm.x - d.y * sm.y), l = smoothstep(-0.05, 0.05, P.y), f = step(0.0, P.x);\n    vec4 wt = mix(vec4(e * f, (1.0 - e) * (1.0 - l), e * (1.0 - f), (1.0 - e) * l), uProbe, probe); // front, right, rear, left\n    // Each camera's colours are matched at both of its joins, and in between by how far across it the point is.\n    float ty = 0.5 + 0.5 * clamp(P.y / (uHalf.y + o.x * sm.x / sm.y), -1.0, 1.0);\n    float tx = 0.5 + 0.5 * clamp(P.x / (uHalf.x + o.y * sm.y / sm.x), -1.0, 1.0);\n    // uD dims the cameras not being adjusted, so the one being adjusted stands out.\n    vec4 a = vec4(0.0);\n    if (wt.x > 0.0) a += shown(cam(P, uR0, uC0, uK0, uL0, uF0, uI0, uO0, uT0), uGa0 * uD0, uGb0 * uD0, ty, wt.x);\n    if (wt.y > 0.0) a += shown(cam(P, uR1, uC1, uK1, uL1, uF1, uI1, uO1, uT1), uGa1 * uD1, uGb1 * uD1, tx, wt.y);\n    if (wt.z > 0.0) a += shown(cam(P, uR2, uC2, uK2, uL2, uF2, uI2, uO2, uT2), uGa2 * uD2, uGb2 * uD2, ty, wt.z);\n    if (wt.w > 0.0) a += shown(cam(P, uR3, uC3, uK3, uL3, uF3, uI3, uO3, uT3), uGa3 * uD3, uGb3 * uD3, tx, wt.w);\n    vec3 c = a.rgb / max(a.a, 0.001) * shade;\n    c = c * uLook.y / (1.0 + (uLook.y - 1.0) * min(c, 1.0));\n    gl_FragColor = a.a > 0.001 ? vec4(c, 1.0) : vec4(0.11, 0.12, 0.13, 1.0 - probe);\n}\n";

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
        int prog, prog3, oes, w = 1, hgt = 1;
        boolean frame, dead;
        final float[] stm = new float[16];
        FloatBuffer quad;
        int aP, uView, uST, uHalf, uTex;
        int[][] uc = new int[4][11];
        // 3D: the bowl program's locations, and the bowl mesh
        int aP3, uMVP3, uST3, uHalf3, uTex3;
        final int[][] uc2 = new int[4][11], uc3 = new int[4][11];
        // Joins, colour probe and look, for each program.
        final int[] ux2 = new int[4], ux3 = new int[4];
        // Colour matching: log(end camera / side camera) per corner (front-left, front-right, rear-left, rear-right).
        static final int CELL = 16;
        final float[][] match = new float[4][3];
        int fbo, frames; boolean matched;
        final ByteBuffer cell = ByteBuffer.allocateDirect(CELL * CELL * 4);
        FloatBuffer bowlV; java.nio.ShortBuffer bowlI; int bowlN;
        final float[] mvp = new float[16];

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
                    EGL14.EGL_DEPTH_SIZE, 16, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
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

        static String cams() {
            StringBuilder cams = new StringBuilder();
            for (int i = 0; i < 4; i++) cams.append("uniform mat3 uR").append(i).append(";uniform vec3 uC").append(i).append(";uniform vec4 uK").append(i)
                .append(";uniform vec4 uI").append(i).append(";uniform vec2 uO").append(i).append(";uniform vec4 uT").append(i).append(";uniform float uD").append(i)
                .append(";uniform vec4 uL").append(i).append(";uniform vec2 uF").append(i)
                .append(";uniform vec3 uGa").append(i).append(";uniform vec3 uGb").append(i).append(";\n");
            return cams.toString();
        }

        static int link(String vs, String fs) {
            int p = GLES20.glCreateProgram();
            GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, vs));
            GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, fs));
            GLES20.glLinkProgram(p);
            return p;
        }

        void build() {
            String head = "#extension GL_OES_EGL_image_external : require\nprecision highp float;\n#define SAMPLER samplerExternalOES\n#define TEX texture2D\n";
            // Flat aerial view: the screen is the ground.
            String fs = head + "#define POSITION vec3(vG, 0.0)\n" + GLSL.replace("#CAMS", cams()).replace("VARYINGS", "varying vec2 vG;");
            String vs = "attribute vec2 aP;uniform vec4 uView;varying vec2 vG;void main(){gl_Position=vec4(aP,0.,1.);vG=vec2(uView.x+aP.y*uView.z,uView.y-aP.x*uView.w);}";
            prog = link(vs, fs);
            aP = GLES20.glGetAttribLocation(prog, "aP");
            uView = GLES20.glGetUniformLocation(prog, "uView");
            uST = GLES20.glGetUniformLocation(prog, "uST");
            uHalf = GLES20.glGetUniformLocation(prog, "uHalf");
            extras(prog, ux2);
            uTex = GLES20.glGetUniformLocation(prog, "uTex");
            String[] nm = { "uR", "uC", "uK", "uI", "uO", "uT", "uD", "uL", "uF", "uGa", "uGb" };
            for (int i = 0; i < 4; i++) for (int k = 0; k < 11; k++) uc2[i][k] = GLES20.glGetUniformLocation(prog, nm[k] + i);
            // 3D: the same cameras painted on a bowl around the car.
            String fs3 = head + "#define POSITION vP\n" + GLSL.replace("#CAMS", cams()).replace("VARYINGS", "varying vec3 vP;");
            String vs3 = "attribute vec3 aP3;uniform mat4 uMVP;varying vec3 vP;void main(){vP=aP3;gl_Position=uMVP*vec4(aP3,1.0);}";
            prog3 = link(vs3, fs3);
            aP3 = GLES20.glGetAttribLocation(prog3, "aP3");
            uMVP3 = GLES20.glGetUniformLocation(prog3, "uMVP");
            uST3 = GLES20.glGetUniformLocation(prog3, "uST");
            uHalf3 = GLES20.glGetUniformLocation(prog3, "uHalf");
            extras(prog3, ux3);
            uTex3 = GLES20.glGetUniformLocation(prog3, "uTex");
            for (int i = 0; i < 4; i++) for (int k = 0; k < 11; k++) uc3[i][k] = GLES20.glGetUniformLocation(prog3, nm[k] + i);
            uc = uc2;
            bowl(5f, 12f, 4f, 48, 96);
        }

        /** Flat ground out to r0 metres from the car's centre, then a wall rising to h metres at rMax. */
        void bowl(float r0, float rMax, float h, int nr, int na) {
            float[] v = new float[(nr + 1) * (na + 1) * 3];
            int k = 0;
            for (int i = 0; i <= nr; i++) {
                float r = rMax * i / nr, z = r < r0 ? 0 : (float) (h * Math.pow((r - r0) / (rMax - r0), 2));
                for (int j = 0; j <= na; j++) {
                    double a = 2 * Math.PI * j / na;
                    v[k++] = (float) (r * Math.cos(a)); v[k++] = (float) (r * Math.sin(a)); v[k++] = z;
                }
            }
            short[] ix = new short[nr * na * 6];
            k = 0;
            for (int i = 0; i < nr; i++) for (int j = 0; j < na; j++) {
                int a = i * (na + 1) + j, b = a + na + 1;
                ix[k++] = (short) a; ix[k++] = (short) b; ix[k++] = (short) (a + 1);
                ix[k++] = (short) (a + 1); ix[k++] = (short) b; ix[k++] = (short) (b + 1);
            }
            bowlV = ByteBuffer.allocateDirect(v.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            bowlV.put(v).position(0);
            bowlI = ByteBuffer.allocateDirect(ix.length * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
            bowlI.put(ix).position(0);
            bowlN = ix.length;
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
                if (v.d3) { draw3d(); return; }
                flat();
                if (due()) measure();
                gains();
                float hm = v.span / 2f, wm = hm * w / (float) hgt;
                GLES20.glUniform4f(uView, 0, 0, hm, wm);
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
                EGL14.eglSwapBuffers(dpy, win);
            } catch (Throwable ignored) {}
        }

        /** Everything the flat program needs except which part of the ground to draw. */
        void flat() {
            GLES20.glDisable(GLES20.GL_DEPTH_TEST);
            uc = uc2;
            GLES20.glUseProgram(prog);
            GLES20.glUniformMatrix4fv(uST, 1, false, stm, 0);
            GLES20.glUniform2f(uHalf, v.L / 2f, v.W / 2f);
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
            look(ux2);
        }

        /** Every 15th frame, unless a camera is being adjusted. */
        boolean due() { return v.focus < 0 && frames++ % 15 == 0; }

        /** 3D: the camera bowl seen from the orbit camera; the 3D car page on top lines up with it. */
        void draw3d() {
            if (due()) { flat(); measure(); }
            uc = uc3;
            GLES20.glUseProgram(prog3);
            GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            GLES20.glClearColor(0.11f, 0.12f, 0.13f, 1f);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            float[] e = v.eye(), proj = new float[16], view = new float[16];
            android.opengl.Matrix.perspectiveM(proj, 0, AerialView.FOV, w / (float) Math.max(1, hgt), 0.1f, 100f);
            android.opengl.Matrix.setLookAtM(view, 0, e[0], e[1], e[2], AerialView.TARGET[0], AerialView.TARGET[1], AerialView.TARGET[2], 0, 0, 1);
            android.opengl.Matrix.multiplyMM(mvp, 0, proj, 0, view, 0);
            GLES20.glUniformMatrix4fv(uMVP3, 1, false, mvp, 0);
            GLES20.glUniformMatrix4fv(uST3, 1, false, stm, 0);
            GLES20.glUniform2f(uHalf3, v.L / 2f, v.W / 2f);
            GLES20.glUniform1i(uTex3, 0);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oes);
            float aspect = videoAspect();
            float[][] tiles = { {0,0}, {.5f,0}, {0,.5f}, {.5f,.5f} };
            for (int i = 0; i < 4; i++) uniforms(i, v.snapshotCam(i), aspect, tiles[i], v.focus < 0 || v.focus == i ? 1f : 0.45f);
            look(ux3);
            gains();
            GLES20.glEnableVertexAttribArray(aP3);
            GLES20.glVertexAttribPointer(aP3, 3, GLES20.GL_FLOAT, false, 0, bowlV);
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, bowlN, GLES20.GL_UNSIGNED_SHORT, bowlI);
            EGL14.eglSwapBuffers(dpy, win);
        }

        static void extras(int p, int[] u) {
            String[] n = { "uSeamF", "uSeamR", "uProbe", "uLook" };
            for (int i = 0; i < 4; i++) u[i] = GLES20.glGetUniformLocation(p, n[i]);
        }

        /** Join angle from the bumper line and blend angle, in degrees: BYD's own on the Atto 3, else through the car's corners. */
        float[] seam(boolean front) {
            AerialCal k = v.cal;
            if (k != null) return front ? k.front : k.rear;
            return new float[]{ (float) Math.toDegrees(Math.atan2(v.L, v.W)), 15 };
        }

        void look(int[] u) {
            for (int e = 0; e < 2; e++) {
                float[] s = seam(e == 0);
                double a = Math.toRadians(s[0]);
                GLES20.glUniform3f(u[e], (float) Math.cos(a), (float) Math.sin(a), (float) Math.tan(Math.toRadians(s[1] / 2)));
            }
            GLES20.glUniform4f(u[2], 0, 0, 0, 0);
            GLES20.glUniform2f(u[3], 1, 1.23f); // 1.23: light_up_val in BYD's avm_param.yaml
        }

        /** Looks at the ground beside each corner through both cameras that see it. Call after flat(). */
        void measure() {
            if (fbo == 0) {
                int[] t = new int[1];
                GLES20.glGenTextures(1, t, 0);
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0]);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST);
                GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, CELL, CELL, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
                int[] f = new int[1];
                GLES20.glGenFramebuffers(1, f, 0); fbo = f[0];
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo);
                GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, t[0], 0);
            }
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo);
            if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) {
                GLES20.glViewport(0, 0, CELL, CELL);
                GLES20.glUniform2f(ux2[3], 0, 1);
                byte[][] px = new byte[2][CELL * CELL * 4];
                for (int k = 0; k < 4; k++) {
                    int sx = k < 2 ? 1 : -1, sy = k % 2 == 0 ? 1 : -1;
                    double a = Math.toRadians(seam(k < 2)[0]);
                    GLES20.glUniform4f(uView, sx * (v.L / 2 + 0.9f * (float) Math.sin(a)), sy * (v.W / 2 + 0.9f * (float) Math.cos(a)), 0.45f, 0.45f);
                    for (int s = 0; s < 2; s++) {
                        int cam = s == 0 ? (k < 2 ? 0 : 2) : (sy > 0 ? 3 : 1);
                        GLES20.glUniform4f(ux2[2], cam == 0 ? 1 : 0, cam == 1 ? 1 : 0, cam == 2 ? 1 : 0, cam == 3 ? 1 : 0);
                        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
                        cell.position(0);
                        GLES20.glReadPixels(0, 0, CELL, CELL, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, cell);
                        cell.position(0); cell.get(px[s]);
                    }
                    float[] m = AerialMatch.corner(px[0], px[1]);
                    // Ease towards the new match, so the picture doesn't flicker when something moves past a corner.
                    for (int c = 0; c < 3; c++) match[k][c] += (m[c] - match[k][c]) * (matched ? 0.2f : 1f);
                }
                for (float[] m : match) if (m[0] != 0) matched = true;
            }
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
            GLES20.glViewport(0, 0, w, hgt);
            look(ux2);
        }

        /** Both cameras at a join move halfway towards each other. */
        void gains() {
            int[][] at = { {0, 1}, {1, 3}, {2, 3}, {0, 2} }; // per camera: corners at its left or front, and right or rear, end
            for (int i = 0; i < 4; i++) for (int s = 0; s < 2; s++) {
                float[] m = match[at[i][s]];
                float half = i % 2 == 0 ? -0.5f : 0.5f;
                GLES20.glUniform3f(uc[i][9 + s], (float) Math.exp(half * m[0]), (float) Math.exp(half * m[1]), (float) Math.exp(half * m[2]));
            }
        }

        void uniforms(int i, Cam q, float aspect, float[] tile, float dim) {
            if (q.kb) { factoryUniforms(i, q, tile, dim); return; }
            GLES20.glUniform4f(uc[i][7], 0, 0, 0, 0);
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
            GLES20.glUniform2f(uc[i][8], (float) f, (float) f);
            double k = q.rot * Math.PI / 2;
            GLES20.glUniform4f(uc[i][3], (float) Math.cos(k), (float) Math.sin(k), q.mirror ? -1 : 1, aspect);
            GLES20.glUniform2f(uc[i][4], q.ox, q.oy);
            GLES20.glUniform4f(uc[i][5], tile[0], tile[1], .5f, .5f);
            GLES20.glUniform1f(uc[i][6], dim);
        }

        /** BYD factory calibration with the user's small corrections applied on top. */
        void factoryUniforms(int i, Cam q, float[] tile, float dim) {
            double d = Math.PI / 180;
            double[][] r0 = new double[3][3];
            for (int col = 0; col < 3; col++) for (int row = 0; row < 3; row++) r0[row][col] = q.R0[col * 3 + row];
            // R = Rz(turn, about the car's up axis) * R0 * Rx(-tilt, camera's right axis) * Rz(lean, camera's axis)
            double[][] m = mul(mul(rotZ(q.dTurn * d), r0), mul(rotX(-q.dTilt * d), rotZ(q.dLean * d)));
            float[] cm = new float[9];
            for (int col = 0; col < 3; col++) for (int row = 0; row < 3; row++) cm[col * 3 + row] = (float) m[row][col];
            GLES20.glUniformMatrix3fv(uc[i][0], 1, false, cm, 0);
            GLES20.glUniform3f(uc[i][1], q.C0[0] + q.dx, q.C0[1] + q.dy, q.C0[2] + q.dz);
            GLES20.glUniform4f(uc[i][2], 0, 0, 1.72f, 1);
            GLES20.glUniform4f(uc[i][7], q.K[0], q.K[1], q.K[2], q.K[3]);
            GLES20.glUniform2f(uc[i][8], q.F[0], q.F[1]);
            double k = q.rot * Math.PI / 2;
            GLES20.glUniform4f(uc[i][3], (float) Math.cos(k), (float) Math.sin(k), q.mirror ? -1 : 1, q.ar);
            GLES20.glUniform2f(uc[i][4], q.O0[0] + q.ox, q.O0[1] + q.oy);
            GLES20.glUniform4f(uc[i][5], tile[0], tile[1], .5f, .5f);
            GLES20.glUniform1f(uc[i][6], dim);
        }

        static double[][] rotX(double a) { double c = Math.cos(a), s = Math.sin(a); return new double[][]{ {1,0,0}, {0,c,-s}, {0,s,c} }; }
        static double[][] rotZ(double a) { double c = Math.cos(a), s = Math.sin(a); return new double[][]{ {c,-s,0}, {s,c,0}, {0,0,1} }; }
        static double[][] mul(double[][] a, double[][] b) {
            double[][] o = new double[3][3];
            for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) for (int k = 0; k < 3; k++) o[r][c] += a[r][k] * b[k][c];
            return o;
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
