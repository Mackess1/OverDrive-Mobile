package com.overdrive.remote.alive;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.net.HttpURLConnection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Hooks patched into OverDrive Remote 2.0.0: CoxyDash x Mobile Monitor motion
 * (living glow background, glass nav with sheen, amber pulsing active tab)
 * and support for any tunnel provider. Plain Java on purpose: no Kotlin
 * runtime or lambdas, so it runs on any Android 8+ without desugaring.
 */
public final class Hooks {
    private Hooks() {}

    static final int BG = 0xFF0B1C22;
    static final int GOLD = 0xFFFFD166;

    static float dp(View v, float x) { return x * v.getResources().getDisplayMetrics().density; }

    /** Ties an endless animator to the view's attached state. */
    static void animate(final View v, final ValueAnimator a) {
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View x) { if (!a.isStarted()) a.start(); }
            public void onViewDetachedFromWindow(View x) { a.cancel(); }
        });
        if (v.isAttachedToWindow()) a.start();
    }

    // ------------------------------------------------------------------ background

    /** Root background: teal-black base with three soft glows drifting slowly. */
    public static void rootBg(View v) {
        final GlowDrawable d = new GlowDrawable();
        v.setBackground(d);
        ValueAnimator a = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        a.setDuration(26000);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator x) { d.t = (Float) x.getAnimatedValue(); d.invalidateSelf(); }
        });
        animate(v, a);
    }

    static final class GlowDrawable extends Drawable {
        float t;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float[][] orbs = { {0.20f, 0.10f, 0.75f, 0.06f, 0.05f}, {0.90f, 0.38f, 0.60f, 0.05f, 0.08f}, {0.30f, 0.88f, 0.70f, 0.07f, 0.04f} };
        final int[] colors = { 0x405EEAD4, 0x2E68DEFF, 0x1AFFC857 };
        public void draw(Canvas c) {
            Rect b = getBounds();
            float w = b.width(), h = b.height();
            if (w <= 0 || h <= 0) return;
            p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF0E2A33, BG, 0xFF07141A}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(b, p);
            for (int i = 0; i < orbs.length; i++) {
                float[] o = orbs[i];
                float x = w * (o[0] + o[3] * (float) Math.sin(t + i * 2.1f));
                float y = h * (o[1] + o[4] * (float) Math.cos(t * 0.8f + i));
                float r = w * o[2];
                p.setShader(new RadialGradient(x, y, r, colors[i], Color.TRANSPARENT, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, r, p);
            }
            p.setShader(null);
        }
        public void setAlpha(int a) {}
        public void setColorFilter(ColorFilter f) {}
        public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    // ------------------------------------------------------------------ nav bar

    /** Frosted glass nav bar (Mobile Monitor) with a slow light sheen sweeping across. */
    public static void navBar(View v) {
        final GlassDrawable d = new GlassDrawable(dp(v, 26), dp(v, 1));
        v.setBackground(d);
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(8000);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator x) { d.s = (Float) x.getAnimatedValue(); d.invalidateSelf(); }
        });
        animate(v, a);
    }

    static final class GlassDrawable extends Drawable {
        float s;
        final float r, stroke;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        GlassDrawable(float r, float stroke) { this.r = r; this.stroke = stroke; }
        public void draw(Canvas c) {
            Rect b = getBounds();
            float w = b.width(), h = b.height();
            path.reset();
            // rounded top corners, square bottom (sits on the screen edge)
            path.addRoundRect(new RectF(0, 0, w, h + r), r, r, Path.Direction.CW);
            c.save();
            c.clipPath(path);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, 0, w * 0.4f, h, 0xF226424E, 0xFA081620, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            float k = Math.min(s * 2f, 1f);
            float x = -w * 0.6f + k * w * 2.2f;
            p.setShader(new LinearGradient(x, 0, x + w * 0.35f, h,
                new int[]{Color.TRANSPARENT, 0x2478DCFF, Color.TRANSPARENT}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            c.restore();
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(stroke);
            p.setColor(0x47A0DCEB);
            c.drawPath(path, p);
        }
        public void setAlpha(int a) {}
        public void setColorFilter(ColorFilter f) {}
        public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Active tab: amber radial glow that breathes, as in the Mobile Monitor navbar. */
    public static void navPill(View pill, boolean active) {
        Object old = pill.getTag(0x7f0f0f0f);
        if (old instanceof ValueAnimator) ((ValueAnimator) old).cancel();
        if (!active) { pill.setBackground(null); pill.animate().scaleX(1f).scaleY(1f).setDuration(160).start(); return; }
        final HaloDrawable d = new HaloDrawable();
        pill.setBackground(d);
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(2600);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator x) { d.f = (Float) x.getAnimatedValue(); d.invalidateSelf(); }
        });
        pill.setTag(0x7f0f0f0f, a);
        a.start();
        pill.animate().scaleX(1.08f).scaleY(1.08f).setDuration(160).start();
    }

    static final class HaloDrawable extends Drawable {
        float f;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public void draw(Canvas c) {
            Rect b = getBounds();
            float cx = b.exactCenterX(), cy = b.exactCenterY();
            float r = Math.min(b.width(), b.height()) * (0.62f + 0.22f * f);
            p.setShader(new RadialGradient(cx, cy, r, new int[]{0x8CFFC440, 0x2EFFA028, 0x00FFA028},
                new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r, p);
        }
        public void setAlpha(int a) {}
        public void setColorFilter(ColorFilter f) {}
        public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    // ------------------------------------------------------------------ tunnels

    static final Pattern IP = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");

    /** Any tunnel host -> https; IPs, .local, localhost -> http on port 8080. */
    public static String normalizeUrl(String raw) {
        String u = raw == null ? "" : raw.trim();
        if (u.isEmpty()) return "";
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            int slash = u.indexOf('/');
            String hostPort = slash < 0 ? u : u.substring(0, slash);
            int colon = hostPort.indexOf(':');
            String host = colon < 0 ? hostPort : hostPort.substring(0, colon);
            boolean lan = IP.matcher(host).matches() || host.endsWith(".local") || host.equals("localhost") || !host.contains(".");
            if (lan) {
                String hp = colon >= 0 ? hostPort : hostPort + ":8080";
                u = "http://" + hp + u.substring(hostPort.length());
            } else {
                u = "https://" + u;
            }
        }
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    static final String[][] TUNNEL = {
        {"skip_zrok_interstitial", "true"},       // zrok
        {"ngrok-skip-browser-warning", "true"},   // ngrok
        {"bypass-tunnel-reminder", "true"},       // localtunnel
        {"X-Pinggy-No-Screen", "true"},           // pinggy
    };

    /** Adds headers that stop tunnel services showing their browser warning pages. */
    public static void tunnelHeaders(HttpURLConnection c) {
        for (String[] h : TUNNEL) c.setRequestProperty(h[0], h[1]);
    }

    /** Returns a copy of [m] with the tunnel headers added (for WebView and maps of headers). */
    public static Map withTunnel(Map m) {
        LinkedHashMap out = new LinkedHashMap();
        for (String[] h : TUNNEL) out.put(h[0], h[1]);
        if (m != null) out.putAll(m);
        return out;
    }
}
