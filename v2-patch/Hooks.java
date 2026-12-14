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
    public static void rootBg(final View v) {
        final GlowDrawable d = new GlowDrawable();
        v.setBackground(d);
        // remove the top-bar refresh icon (refresh lives in Settings and runs automatically)
        v.post(new Runnable() { public void run() { hideBarRefresh(v); } });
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

    /** The top bar is the root's first child; its refresh button is the last child, an icon in a FrameLayout. */
    static void hideBarRefresh(View root) {
        if (!(root instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup r = (android.view.ViewGroup) root;
        if (r.getChildCount() == 0 || !(r.getChildAt(0) instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup bar = (android.view.ViewGroup) r.getChildAt(0);
        if (bar.getChildCount() == 0) return;
        View last = bar.getChildAt(bar.getChildCount() - 1);
        if (last instanceof android.widget.FrameLayout && ((android.widget.FrameLayout) last).getChildCount() == 1
                && ((android.widget.FrameLayout) last).getChildAt(0) instanceof android.widget.ImageView) {
            last.setVisibility(View.GONE);
        }
    }

    /** Adds a "Car data" section with a refresh button to the end of the Settings page. */
    public static void settingsExtras(final com.overdrive.remote.ux.ScrollPage page) {
        final android.content.Context c = page.getHost();
        android.widget.LinearLayout box = new android.widget.LinearLayout(c);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        final android.widget.TextView b = new android.widget.TextView(c);
        b.setText("Refresh car data now");
        b.setTextSize(15.5f);
        b.setTextColor(0xFF5EEAD4);
        b.setGravity(android.view.Gravity.CENTER);
        b.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        int p = (int) dp(b, 14);
        b.setPadding(p, p, p, p);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setCornerRadius(dp(b, 100));
        g.setStroke((int) dp(b, 1), 0x665EEAD4);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x335EEAD4), g, null));
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                b.setText("Refreshing…");
                com.overdrive.remote.CarRepo.INSTANCE.refresh(c, new kotlin.jvm.functions.Function2<Object, Exception, kotlin.Unit>() {
                    public kotlin.Unit invoke(Object s, Exception e) {
                        b.setText("Refresh car data now");
                        android.widget.Toast.makeText(c, e != null ? (e.getMessage() != null ? e.getMessage() : "Couldn't reach the car")
                            : "Car data updated", android.widget.Toast.LENGTH_SHORT).show();
                        return kotlin.Unit.INSTANCE;
                    }
                });
            }
        });
        box.addView(b);
        android.widget.TextView note = new android.widget.TextView(c);
        note.setText("The app also refreshes by itself while Home is open, and you can tap the status line on Home.");
        note.setTextSize(12f);
        note.setTextColor(0xFF8FB3B3);
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) dp(b, 8);
        box.addView(note, lp);
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Car data", box, 0, 4, null);
    }

    // ------------------------------------------------------------------ nav bar

    /** Frosted glass nav bar (Mobile Monitor) with a slow light sheen sweeping across. */
    public static void navBar(View v) {
        final GlassDrawable d = new GlassDrawable(v);
        v.setBackground(d);
        v.setElevation(0f);
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(8000);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator x) { d.s = (Float) x.getAnimatedValue(); d.invalidateSelf(); }
        });
        animate(v, a);
    }

    /**
     * 1.2.1-style floating glass pill: inset from the screen edges, fully rounded, frosted
     * gradient, a light sheen sweeping across, and a fine bright edge. It sits above the
     * gesture area (the bar's bottom padding carries the system inset).
     */
    static final class GlassDrawable extends Drawable {
        float s;
        final View v;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        final RectF r = new RectF();
        GlassDrawable(View v) { this.v = v; }
        public void draw(Canvas c) {
            Rect b = getBounds();
            float side = dp(v, 12), rad = dp(v, 28);
            float bottom = b.height() - v.getPaddingBottom() + dp(v, 8);
            r.set(side, dp(v, 2), b.width() - side, Math.max(bottom, dp(v, 40)));
            path.reset();
            path.addRoundRect(r, rad, rad, Path.Direction.CW);
            // soft shadow under the pill
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(0x55000810);
            c.save();
            c.translate(0, dp(v, 4));
            c.drawPath(path, p);
            c.restore();
            c.save();
            c.clipPath(path);
            p.setShader(new LinearGradient(r.left, r.top, r.left + r.width() * 0.4f, r.bottom, 0xF226424E, 0xFA081620, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            float k = Math.min(s * 2f, 1f);
            float x = r.left - r.width() * 0.6f + k * r.width() * 2.2f;
            p.setShader(new LinearGradient(x, 0, x + r.width() * 0.35f, r.bottom,
                new int[]{Color.TRANSPARENT, 0x2478DCFF, Color.TRANSPARENT}, null, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            c.restore();
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(v, 1));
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
        navExtras(pill, active);
        if (!active) { pill.setBackground(null); return; }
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
    }

    /** Icon pops to 1.12x and a small gold dot appears under the active tab's label. */
    static void navExtras(View pill, boolean active) {
        if (pill instanceof android.view.ViewGroup && ((android.view.ViewGroup) pill).getChildCount() > 0) {
            View icon = ((android.view.ViewGroup) pill).getChildAt(0);
            float sc = active ? 1.12f : 1f;
            icon.animate().scaleX(sc).scaleY(sc).setDuration(300)
                .setInterpolator(new android.view.animation.OvershootInterpolator(2f)).start();
        }
        if (!(pill.getParent() instanceof android.widget.LinearLayout)) return;
        android.widget.LinearLayout item = (android.widget.LinearLayout) pill.getParent();
        View dot = item.findViewWithTag("od_dot");
        if (dot == null) {
            dot = new View(pill.getContext());
            dot.setTag("od_dot");
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            g.setColor(GOLD);
            dot.setBackground(g);
            int s4 = (int) dp(pill, 4);
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(s4, s4);
            lp.topMargin = (int) dp(pill, 3);
            lp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
            item.addView(dot, lp);
        }
        dot.setVisibility(active ? View.VISIBLE : View.INVISIBLE);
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
