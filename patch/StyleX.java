package com.overdrive.remote.alive;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.Prefs;
import com.overdrive.remote.VehicleProfile;
import com.overdrive.remote.api.Api;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.pages.ChargingPage;
import com.overdrive.remote.pages.MorePageKt;
import com.overdrive.remote.pages.TripsPage;

import org.json.JSONObject;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The ten extra Home styles (Sty.GAUGE … Sty.STORY). Built on StyleHome's helpers, so commands,
 * confirmations, refresh and the car picture/nickname behave exactly as in the other styles.
 */
final class StyleX {
    final StyleHome h;
    final MainActivity act;
    final int style;

    // shared per style
    TextView t1, t2, t3, t4, t5;
    LinearLayout boxA, boxB, boxC;
    View lockBtn;
    ImageView lockIcon;
    Gauge gauge;
    Slide slide;
    Top top;
    Rings rings;
    StyleHome.Bar bar;
    TextView[] corner = new TextView[4];
    TextView[] legend = new TextView[3];
    View[] dots;
    HorizontalScrollView pager;

    StyleX(StyleHome h) { this.h = h; this.act = h.act; this.style = h.style; }

    boolean below() { return style != Sty.TERMINAL && style != Sty.BENTO && style != Sty.GLANCE; }
    boolean explore() { return style == Sty.BENTO || style == Sty.GLANCE; }
    boolean hovers() { return style != Sty.TERMINAL && style != Sty.BLUEPRINT; }

    int dp(float v) { return h.dp(v); }
    static int a(int c, int al) { return StyleHome.a(c, al); }
    String ts(String s) { return Tr.ts(s); }

    String name() { try { return VehicleProfile.INSTANCE.name(act); } catch (Throwable t) { return ts("My car"); } }

    View car(int heightDp) {
        h.carImage = new ImageView(act);
        h.carImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return h.preview ? h.carImage : new VehicleStage(h.carImage);
    }

    ImageView ic(String name, int color) {
        ImageView iv = new ImageView(act);
        iv.setImageResource(h.icon(name));
        iv.setImageTintList(ColorStateList.valueOf(color));
        return iv;
    }

    View.OnClickListener click(final Runnable r) {
        return new View.OnClickListener() { public void onClick(View v) { v.performHapticFeedback(1); r.run(); } };
    }

    Runnable lockR() { return new Runnable() { public void run() { h.toggleLock(); } }; }
    Runnable climR() { return new Runnable() { public void run() { h.toggleClimate(); } }; }
    Runnable trunkR() { return new Runnable() { public void run() { h.trunk(); } }; }
    Runnable findR() { return new Runnable() { public void run() { h.findCar(); } }; }
    Runnable hornR() { return new Runnable() { public void run() { h.flash(); } }; }
    Runnable winR() { return new Runnable() { public void run() { h.closeWindows(); } }; }
    Runnable lightsR() { return new Runnable() { public void run() {
        h.send("Flash lights", new StyleHome.Cmd() { public JSONObject run(Api a) { return a.flash(); } }); } }; }
    Runnable chargeR() { return new Runnable() { public void run() { h.push(new ChargingPage(act)); } }; }

    /** Rounded pill button: icon and label. */
    View pill(String icn, String label, boolean on, int color, Runnable r) {
        LinearLayout b = h.hbox();
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(12), dp(11), dp(12), dp(11));
        b.setBackground(h.press(h.round(on ? a(color, 0x2A) : h.cardFill(), 100, on ? a(color, 0x99) : Th.veil(0x1C))));
        b.addView(ic(icn, on ? color : Th.TEXT), new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView t = h.text(ts(label), 13, on ? color : Th.TEXT, true);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        b.addView(t, h.lp(-2, -2, 0, 0, 8, 0, 0));
        b.setOnClickListener(click(r));
        return b;
    }

    int lockColor(int lk) { return lk == 1 ? Th.ACCENT : Th.AMBER; }
    String tyreSummary(CarSnapshot s, boolean[] low, String[] each) {
        try {
            List<CarSnapshot.Tyre> ty = s.getTyres();
            boolean mi = "mi".equalsIgnoreCase(s.getDistanceUnit());
            int lowK = Notif.lowKpa(act);
            double min = 9999;
            if (ty != null) for (int i = 0; i < ty.size() && i < 4; i++) {
                CarSnapshot.Tyre t = ty.get(i);
                Double k = t.getKPa();
                if (k == null && t.getPsi() != null) k = t.getPsi() * 6.89476;
                if (k == null || k < 20) continue;
                min = Math.min(min, k);
                if (low != null) low[i] = k < lowK;
                if (each != null) each[i] = mi ? Math.round(k / 6.89476) + " psi" : String.format(Locale.getDefault(), "%.1f bar", k / 100.0);
            }
            if (min > 9000) return null;
            return mi ? Math.round(min / 6.89476) + " psi" : String.format(Locale.getDefault(), "%.1f bar", min / 100.0);
        } catch (Throwable t) { return null; }
    }

    double minKpa(CarSnapshot s) {
        double min = -1;
        try {
            List<CarSnapshot.Tyre> ty = s.getTyres();
            if (ty != null) for (CarSnapshot.Tyre t : ty) {
                Double k = t.getKPa();
                if (k == null && t.getPsi() != null) k = t.getPsi() * 6.89476;
                if (k != null && k > 20 && (min < 0 || k < min)) min = k;
            }
        } catch (Throwable ignored) {}
        return min;
    }

    boolean[] windowsOpen(CarSnapshot s) {
        boolean[] o = new boolean[4];
        Map w = s.getWindowsPercent();
        String[] k = {"lf", "rf", "lr", "rr"};
        if (w != null) for (int i = 0; i < 4; i++) { Object v = w.get(k[i]); o[i] = v instanceof Number && ((Number) v).intValue() > 0; }
        return o;
    }

    boolean anyOpen(CarSnapshot s) { for (boolean b : windowsOpen(s)) if (b) return true; return false; }

    String state(CarSnapshot s) { return ts(s.getCharging() ? "Charging" : s.getAccOn() ? "Car on" : "Parked"); }

    String cabin(CarSnapshot s) { Double c = s.getInsideTempC(); return c != null ? Math.round(c) + "°" : "--"; }

    String sentry(CarSnapshot s) { return ts(s.getSentryRecording() ? "Recording" : s.getSentryActive() ? "Watching" : s.getSentryEnabled() ? "Armed" : "Off"); }

    /** Fades in coloured story text and similar one-shot reveals. */
    void reveal(View v) {
        if (h.preview) return;
        v.setAlpha(0f);
        v.animate().alpha(1f).setDuration(600).start();
    }

    static float ease(float from, float to, long start, long dur) {
        float k = Math.min(1f, (android.os.SystemClock.uptimeMillis() - start) / (float) dur);
        k = 1 - (1 - k) * (1 - k) * (1 - k);
        return from + (to - from) * k;
    }

    // ================================================================ build

    void build(LinearLayout col) {
        switch (style) {
            case Sty.GAUGE: buildGauge(col); break;
            case Sty.ZEN: buildZen(col); break;
            case Sty.BLUEPRINT: buildBlueprint(col); break;
            case Sty.TERMINAL: buildTerminal(col); break;
            case Sty.BENTO: buildBento(col); break;
            case Sty.GLANCE: buildGlance(col); break;
            case Sty.FOB: buildFob(col); break;
            case Sty.RINGS: buildRings(col); break;
            case Sty.HUD: buildHud(col); break;
            default: buildStory(col); break;
        }
    }

    void apply(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        switch (style) {
            case Sty.GAUGE: applyGauge(s, soc, range, charging, lk); break;
            case Sty.ZEN: applyZen(s, soc, range, charging, lk); break;
            case Sty.BLUEPRINT: applyBlueprint(s, soc, range, charging, lk); break;
            case Sty.TERMINAL: applyTerminal(s, soc, range, charging, lk); break;
            case Sty.BENTO: applyBento(s, soc, range, charging, lk); break;
            case Sty.GLANCE: applyGlance(s, soc, range, charging, lk); break;
            case Sty.FOB: applyFob(s, soc, range, charging, lk); break;
            case Sty.RINGS: applyRings(s, soc, range, charging, lk); break;
            case Sty.HUD: applyHud(s, soc, range, charging, lk); break;
            default: applyStory(s, soc, range, charging, lk); break;
        }
    }

    // ================================================================ 1. Gauge

    void buildGauge(LinearLayout col) {
        FrameLayout stage = new FrameLayout(act);
        gauge = new Gauge(act);
        stage.addView(gauge, new FrameLayout.LayoutParams(-1, -1));
        col.addView(stage, h.lp(-1, dp(250), 4, 0, 0, 0, 0));
        FrameLayout cs = new FrameLayout(act);
        View sh = new View(act) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float w = getWidth(), hh = getHeight();
                p.setShader(new RadialGradient(w / 2, hh * 0.85f, w * 0.4f, new int[]{0x55000000, 0}, null, Shader.TileMode.CLAMP));
                c.save(); c.scale(1f, 0.18f, w / 2, hh * 0.85f); c.drawCircle(w / 2, hh * 0.85f, w * 0.4f, p); c.restore();
            }
        };
        cs.addView(sh, new FrameLayout.LayoutParams(-1, -1));
        cs.addView(car(130), new FrameLayout.LayoutParams(-1, -1));
        col.addView(cs, h.lp(-1, dp(130), -6, 0, 30, 30, 0));
        col.addView(h.addressRow(true), h.lp(-1, -2, 2, 0, 0, 0, 0));
        h.alertBox = h.vbox();
        col.addView(h.alertBox, h.lp(-1, -2, 0, 0, 0, 0, 0));
        boxA = new LinearLayout(act);
        boxA.setBaselineAligned(false);
        col.addView(boxA, h.lp(-1, -2, 14, 0, 0, 0, 0));
        boxB = new LinearLayout(act);
        boxB.setBaselineAligned(false);
        col.addView(boxB, h.lp(-1, -2, 10, 0, 0, 0, 0));
        LinearLayout stats = new LinearLayout(act);
        stats.setBaselineAligned(false);
        t1 = stat(stats, "Cabin", 0);
        t2 = stat(stats, "Charging", 10);
        col.addView(stats, h.lp(-1, -2, 14, 0, 0, 0, 0));
    }

    TextView stat(LinearLayout row, String label, int startMargin) {
        LinearLayout c = h.card(14, 18);
        c.addView(h.label(label));
        TextView v = h.text("--", 20, Th.TEXT, true);
        c.addView(v, h.lp(-2, -2, 6, 0, 0, 0, 0));
        row.addView(c, h.lp(0, -2, 0, 0, startMargin, 0, 1f));
        return v;
    }

    void applyGauge(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        gauge.set(soc, range >= 0 ? range + " " + StyleHome.unit(s) : "--", charging ? ts("Charging") : state(s), charging ? Th.AMBER : soc >= 0 && soc < 20 ? 0xFFFF6B6B : Th.ACCENT);
        boolean locked = lk == 1;
        boxA.removeAllViews();
        boxA.addView(pill(locked ? "ic_lock" : "ic_unlock", locked ? "Locked" : "Unlocked", true, lockColor(lk), lockR()), h.lp(0, -2, 0, 0, 0, 0, 1f));
        boxA.addView(pill("ic_climate", s.getAcOn() ? "A/C on" : "A/C", s.getAcOn(), Th.BLUE, climR()), h.lp(0, -2, 0, 0, 10, 0, 1f));
        boxB.removeAllViews();
        boxB.addView(pill("ux_trunk", "Trunk", false, Th.ACCENT, trunkR()), h.lp(0, -2, 0, 0, 0, 0, 1f));
        boxB.addView(pill("ux_horn", "Horn", false, Th.ACCENT, hornR()), h.lp(0, -2, 0, 0, 10, 0, 1f));
        t1.setText(cabin(s) + (s.getAcOn() ? "  →  " + new Prefs(act).getClimateTemp() + "°" : ""));
        if (charging) {
            String eta = h.eta(s, soc);
            t2.setText(s.getChargingKw() > 0.05 ? String.format(Locale.getDefault(), "%.1f kW", s.getChargingKw()) + (eta.isEmpty() ? "" : " · " + eta) : eta.isEmpty() ? "--" : eta);
            t2.setTextColor(Th.AMBER);
        } else { t2.setText(ts("Not charging")); t2.setTextColor(Th.MUTED2); }
    }

    /** 270° instrument dial: battery on the arc, % and range in the middle. */
    static final class Gauge extends View {
        int pct = -1, color; String range = "--", sub = "";
        float shown = 0, from = 0; long at;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        Gauge(Context c) { super(c); setLayerType(LAYER_TYPE_SOFTWARE, null); }
        void set(int pct, String range, String sub, int color) {
            if (pct != this.pct) { from = shown; at = android.os.SystemClock.uptimeMillis(); }
            this.pct = pct; this.range = range; this.sub = sub; this.color = color; invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), hh = getHeight();
            shown = ease(from, Math.max(0, Math.min(100, pct)), at, 1200);
            float breathe = 0.6f + 0.4f * (float) Math.sin(android.os.SystemClock.uptimeMillis() / 900.0);
            float rad = Math.min(w * 0.42f, hh * 0.46f), cx = w / 2, cy = hh * 0.52f, sw = 14 * d;
            r.set(cx - rad, cy - rad, cx + rad, cy + rad);
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(sw);
            p.setColor(Th.veil(0x16));
            c.drawArc(r, 135, 270, false, p);
            // ticks
            p.setStrokeWidth(1.4f * d); p.setStrokeCap(Paint.Cap.BUTT);
            for (int i = 0; i <= 20; i++) {
                double ang = Math.toRadians(135 + 270 * i / 20.0);
                float r1 = rad - sw - 4 * d, r2 = r1 - (i % 5 == 0 ? 10 * d : 5 * d);
                p.setColor(i % 5 == 0 ? Th.veil(0x66) : Th.veil(0x30));
                c.drawLine(cx + (float) Math.cos(ang) * r1, cy + (float) Math.sin(ang) * r1, cx + (float) Math.cos(ang) * r2, cy + (float) Math.sin(ang) * r2, p);
            }
            if (shown > 0.5f) {
                p.setStrokeWidth(sw); p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(color);
                p.setShadowLayer((6 + 8 * breathe) * d, 0, 0, a(color, (int) (0x70 + 0x50 * breathe)));
                c.drawArc(r, 135, 270f * shown / 100f, false, p);
                p.clearShadowLayer();
                double ang = Math.toRadians(135 + 270f * shown / 100f);
                p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFFFFF);
                p.setShadowLayer(8 * d * breathe, 0, 0, 0xFFFFFFFF);
                c.drawCircle(cx + (float) Math.cos(ang) * rad, cy + (float) Math.sin(ang) * rad, 4.5f * d, p);
                p.clearShadowLayer();
                p.setStyle(Paint.Style.STROKE);
            }
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            p.setColor(Th.TEXT); p.setTextSize(58 * d);
            String big = pct >= 0 ? String.valueOf(Math.round(shown)) : "--";
            float bw = p.measureText(big);
            c.drawText(big, cx - 6 * d, cy + 4 * d, p);
            p.setTextSize(20 * d); p.setColor(Th.MUTED2);
            c.drawText("%", cx + bw / 2 + 4 * d, cy + 4 * d, p);
            p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            p.setTextSize(17 * d); p.setColor(Th.TEXT);
            c.drawText(range, cx, cy + 30 * d, p);

            p.setTextSize(10 * d); p.setColor(Th.MUTED);
            float ly = cy + rad * 0.82f + 18 * d;
            c.drawText("0", cx - rad * 0.72f, ly, p);
            c.drawText("100", cx + rad * 0.72f, ly, p);
            if (isShown()) postInvalidateDelayed(33);
        }
    }

    // ================================================================ 2. Zen

    void buildZen(LinearLayout col) {
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        t1 = h.label("");
        t1.setGravity(Gravity.CENTER);
        t1.setVisibility(View.GONE);
        col.addView(t1, h.lp(-1, -2, 18, 0, 0, 0, 0));
        LinearLayout big = h.hbox();
        big.setGravity(Gravity.CENTER | Gravity.TOP);
        t2 = h.text("--", 104, Th.TEXT, false);
        t2.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        big.addView(t2);
        TextView pc = h.text("%", 28, Th.MUTED2, false);
        pc.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        big.addView(pc, h.lp(-2, -2, 18, 0, 4, 0, 0));
        col.addView(big, h.lp(-1, -2, 8, 0, 0, 0, 0));
        t3 = h.text("", 18, Th.SUB, false);
        t3.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t3.setGravity(Gravity.CENTER);
        col.addView(t3, h.lp(-1, -2, 2, 0, 0, 0, 0));
        View cv = car(150);
        cv.setAlpha(0.92f);
        col.addView(cv, h.lp(-1, dp(150), 22, 0, 16, 16, 0));
        col.addView(h.addressRow(true), h.lp(-1, -2, 6, 0, 0, 0, 0));
        h.alertBox = h.vbox();
        col.addView(h.alertBox, h.lp(-1, -2, 0, 0, 0, 0, 0));
        slide = new Slide(act);
        col.addView(slide, h.lp(-1, dp(64), 22, 0, 0, 0, 0));
        boxA = h.hbox();
        boxA.setGravity(Gravity.CENTER);
        col.addView(boxA, h.lp(-1, -2, 16, 0, 0, 0, 0));
    }

    TextView link(String s, int color, Runnable r) {
        TextView t = h.text(ts(s), 14, color, true);
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        t.setBackground(h.press(h.round(0, 100, 0)));
        t.setOnClickListener(click(r));
        return t;
    }

    void applyZen(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        final boolean locked = lk == 1;
        t1.setText((state(s) + "  ·  " + ts(locked ? "Locked" : "Unlocked")).toUpperCase(Locale.getDefault()));
        h.count(t2, soc, "", "");
        t2.setTextColor(charging ? Th.AMBER : Th.TEXT);
        String eta = charging ? h.eta(s, soc) : "";
        t3.setText(charging && !eta.isEmpty() ? ts("Full in about") + " " + eta
            : range >= 0 ? String.format(ts("%s left"), range + " " + StyleHome.unit(s)) : "");
        slide.set(locked ? ts("Slide to unlock") : ts("Slide to lock"), locked ? "ic_unlock" : "ic_lock", locked ? Th.AMBER : Th.ACCENT, new Runnable() { public void run() {
            if (locked) {
                Runnable go = new Runnable() { public void run() { h.send("Unlock", new StyleHome.Cmd() { public JSONObject run(Api a) { return a.unlock(); } }); } };
                if (new Prefs(act).getConfirmUnlock()) h.confirm("Unlock the car?", "All doors will unlock.", "Unlock", go); else go.run();
            } else h.send("Lock", new StyleHome.Cmd() { public JSONObject run(Api a) { return a.lock(); } });
        } });
        boxA.removeAllViews();
        boxA.addView(link(s.getAcOn() ? "Stop climate" : "Start climate", s.getAcOn() ? Th.BLUE : Th.ACCENT, climR()));
        boxA.addView(h.text("·", 14, Th.MUTED, false));
        boxA.addView(link("Horn", Th.ACCENT, hornR()));
        boxA.addView(h.text("·", 14, Th.MUTED, false));
        boxA.addView(link("Trunk", Th.ACCENT, trunkR()));
    }

    /** Slide-to-lock bar: drag the knob to the end to send the command. */
    final class Slide extends View {
        float pos; boolean drag; String label = ""; int color = Th.ACCENT; Runnable done; Drawable icon;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        ValueAnimator back;
        Slide(Context c) { super(c); }
        void set(String label, String icn, int color, Runnable done) {
            this.label = label; this.color = color; this.done = done;
            icon = act.getDrawable(h.icon(icn)).mutate();
            icon.setTint(color == Th.ACCENT ? Th.ON_ACCENT : 0xFF1A1206);
            setContentDescription(label);
            invalidate();
        }
        float knob() { return getHeight() - 2 * dp(6); }
        float travel() { return getWidth() - 2 * dp(6) - knob(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), hh = getHeight(), pad = dp(6), k = knob();
            r.set(0, 0, w, hh);
            p.setStyle(Paint.Style.FILL); p.setColor(Th.veil(0x12)); c.drawRoundRect(r, hh / 2, hh / 2, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1)); p.setColor(Th.veil(0x22)); c.drawRoundRect(r, hh / 2, hh / 2, p);
            float kx = pad + pos * travel();
            p.setStyle(Paint.Style.FILL); p.setColor(a(color, 0x30));
            r.set(pad, pad, kx + k, hh - pad); c.drawRoundRect(r, k / 2, k / 2, p);
            p.setColor(a(Th.SUB, (int) (255 * Math.max(0, 1 - pos * 1.6f))));
            p.setTextAlign(Paint.Align.CENTER); p.setTextSize(dp(15)); p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            c.drawText(label, w / 2 + k / 3 - dp(14), hh / 2 + dp(5), p);
            float lw = p.measureText(label) / 2 + w / 2 + k / 3 - dp(14);
            long tt = android.os.SystemClock.uptimeMillis();
            for (int i = 0; i < 3; i++) {
                float ph = (float) ((tt / 260.0 - i) % 3 + 3) % 3 / 3f;
                p.setColor(a(Th.SUB, (int) (255 * Math.max(0, 1 - pos * 1.6f) * (0.25f + 0.75f * (1 - ph)))));
                c.drawText("›", lw + dp(8) + i * dp(8), hh / 2 + dp(5), p);
            }
            p.setColor(color); p.setShadowLayer(dp(8), 0, 0, a(color, 0x88));
            c.drawCircle(kx + k / 2, hh / 2, k / 2, p); p.clearShadowLayer();
            if (icon != null) {
                int is = dp(22);
                icon.setBounds((int) (kx + k / 2 - is / 2), (int) (hh / 2 - is / 2), (int) (kx + k / 2 + is / 2), (int) (hh / 2 + is / 2));
                icon.draw(c);
            }
            if (isShown() && !drag) postInvalidateDelayed(50);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            float pad = dp(6), k = knob();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (back != null) back.cancel();
                    drag = e.getX() < pad + pos * travel() + k + dp(12);
                    if (drag) getParent().requestDisallowInterceptTouchEvent(true);
                    return drag;
                case MotionEvent.ACTION_MOVE:
                    if (!drag) return false;
                    pos = Math.max(0, Math.min(1, (e.getX() - pad - k / 2) / travel()));
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (!drag) return false;
                    drag = false;
                    boolean fire = pos > 0.85f && e.getActionMasked() == MotionEvent.ACTION_UP;
                    if (fire) { pos = 1; invalidate(); performHapticFeedback(1); if (done != null) done.run(); }
                    back = ValueAnimator.ofFloat(pos, 0f);
                    back.setStartDelay(fire ? 700 : 0);
                    back.setDuration(260);
                    back.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                        public void onAnimationUpdate(ValueAnimator v) { pos = (Float) v.getAnimatedValue(); invalidate(); } });
                    back.start();
                    return true;
            }
            return false;
        }
    }

    // ================================================================ 3. Blueprint

    void buildBlueprint(LinearLayout col) {
        car(0); // picture not shown in this style
        t1 = h.label("");
        FrameLayout stage = new FrameLayout(act);
        stage.setBackground(h.round(h.cardFill(), 24, Th.veil(0x1C)));
        stage.setClipToOutline(true);
        top = new Top(act);
        stage.addView(top, new FrameLayout.LayoutParams(-1, -1));
        col.addView(stage, h.lp(-1, dp(380), 10, 0, 0, 0, 0));
        h.alertBox = h.vbox();
        col.addView(h.alertBox, h.lp(-1, -2, 0, 0, 0, 0, 0));
        LinearLayout bc = h.card(16, 20);
        LinearLayout r = h.hbox();
        t2 = h.text("--", 24, Th.TEXT, true);
        r.addView(t2, h.lp(0, -2, 0, 0, 0, 0, 1f));
        t3 = h.text("", 14, Th.SUB, false);
        r.addView(t3);
        bc.addView(r);
        bar = new StyleHome.Bar(act, 10);
        bc.addView(bar, h.lp(-1, dp(10), 12, 0, 0, 0, 0));
        col.addView(bc, h.lp(-1, -2, 14, 0, 0, 0, 0));
        boxA = new LinearLayout(act);
        boxA.setBaselineAligned(false);
        col.addView(boxA, h.lp(-1, -2, 16, 0, 0, 0, 0));
        col.addView(h.addressRow(false), h.lp(-1, -2, 4, 0, 0, 0, 0));
    }

    void applyBlueprint(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        boolean locked = lk == 1;
        t1.setText((state(s) + "  ·  " + ts(locked ? "Locked" : "Unlocked")).toUpperCase(Locale.getDefault()));
        boolean[] low = new boolean[4];
        String[] each = new String[4];
        tyreSummary(s, low, each);
        top.set(windowsOpen(s), each, low, locked);
        t2.setText(soc >= 0 ? soc + "%" : "--");
        t3.setText(charging ? ts("Charging") : range >= 0 ? range + " " + StyleHome.unit(s) : "");
        t3.setTextColor(charging ? Th.AMBER : Th.SUB);
        bar.set(soc, charging ? Th.AMBER : Th.ACCENT, charging);
        boxA.removeAllViews();
        boxA.addView(h.circle(locked ? "ic_lock" : "ic_unlock", locked ? "Locked" : "Unlocked", true, lockColor(lk), lockR()), new LinearLayout.LayoutParams(0, -2, 1f));
        boxA.addView(h.circle("ic_climate", "A/C", s.getAcOn(), Th.BLUE, climR()), new LinearLayout.LayoutParams(0, -2, 1f));
        boxA.addView(h.circle("ic_window", "Close windows", anyOpen(s), Th.AMBER, winR()), new LinearLayout.LayoutParams(0, -2, 1f));
        boxA.addView(h.circle("ux_trunk", "Trunk", false, Th.ACCENT, trunkR()), new LinearLayout.LayoutParams(0, -2, 1f));
    }

    /** Top-down drawing of the car on a grid: windows, tyres and pressures. */
    static final class Top extends View {
        boolean[] open = new boolean[4], low = new boolean[4];
        String[] tyre = new String[4];
        boolean locked;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        final Path path = new Path();
        Top(Context c) { super(c); }
        void set(boolean[] open, String[] tyre, boolean[] low, boolean locked) { this.open = open; this.tyre = tyre; this.low = low; this.locked = locked; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), hh = getHeight();
            int line = Th.light() ? Th.BLUE : Th.SECOND != 0 ? Th.SECOND : Th.BLUE;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1, 0.7f * d)); p.setColor(a(line, 0x16));
            for (float x = 0; x < w; x += 18 * d) c.drawLine(x, 0, x, hh, p);
            for (float y = 0; y < hh; y += 18 * d) c.drawLine(0, y, w, y, p);
            float tt = android.os.SystemClock.uptimeMillis();
            float sx = (tt % 4000) / 4000f * (w + 80 * d) - 40 * d;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(sx - 60 * d, 0, sx, 0, 0, a(line, 0x30), Shader.TileMode.CLAMP));
            c.drawRect(sx - 60 * d, 0, sx, hh, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(a(line, 0x70));
            c.drawLine(sx, 0, sx, hh, p);
            float pulse = 0.5f + 0.5f * (float) Math.sin(tt / 350.0);
            float bw = Math.min(w * 0.38f, hh * 0.42f), bh = hh * 0.82f, cx = w / 2, t = (hh - bh) / 2;
            float l = cx - bw / 2, rr = cx + bw / 2, b = t + bh;
            // dimension lines
            p.setColor(a(line, 0x55)); p.setStrokeWidth(d);
            p.setPathEffect(new DashPathEffect(new float[]{4 * d, 4 * d}, 0));
            c.drawLine(l - 8 * d, t, l - 30 * d, t, p); c.drawLine(l - 8 * d, b, l - 30 * d, b, p);
            p.setPathEffect(null);
            // wheels
            p.setStyle(Paint.Style.FILL);
            float ww = bw * 0.13f, wh = bh * 0.13f;
            float[][] wp = {{l - ww * 0.55f, t + bh * 0.2f}, {rr + ww * 0.55f, t + bh * 0.2f}, {l - ww * 0.55f, t + bh * 0.8f}, {rr + ww * 0.55f, t + bh * 0.8f}};
            for (int i = 0; i < 4; i++) {
                p.setColor(low[i] ? 0xFFFF6B6B : a(line, 0xAA));
                r.set(wp[i][0] - ww / 2, wp[i][1] - wh / 2, wp[i][0] + ww / 2, wp[i][1] + wh / 2);
                c.drawRoundRect(r, ww * 0.35f, ww * 0.35f, p);
            }
            // body
            r.set(l, t, rr, b);
            p.setColor((Th.BG & 0x00FFFFFF) | 0xF0000000);
            c.drawRoundRect(r, bw * 0.32f, bw * 0.28f, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(line);
            p.setShadowLayer(6 * d, 0, 0, a(line, 0x66));
            c.drawRoundRect(r, bw * 0.32f, bw * 0.28f, p);
            p.clearShadowLayer();
            // windscreen, roof, rear window
            p.setStrokeWidth(1.4f * d); p.setColor(a(line, 0xCC));
            path.reset();
            path.moveTo(l + bw * 0.14f, t + bh * 0.3f); path.quadTo(cx, t + bh * 0.22f, rr - bw * 0.14f, t + bh * 0.3f);
            path.lineTo(rr - bw * 0.2f, t + bh * 0.38f); path.quadTo(cx, t + bh * 0.34f, l + bw * 0.2f, t + bh * 0.38f); path.close();
            c.drawPath(path, p);
            r.set(l + bw * 0.2f, t + bh * 0.4f, rr - bw * 0.2f, t + bh * 0.76f);
            c.drawRoundRect(r, bw * 0.08f, bw * 0.08f, p);
            path.reset();
            path.moveTo(l + bw * 0.2f, t + bh * 0.79f); path.quadTo(cx, t + bh * 0.81f, rr - bw * 0.2f, t + bh * 0.79f);
            path.lineTo(rr - bw * 0.16f, t + bh * 0.86f); path.quadTo(cx, t + bh * 0.89f, l + bw * 0.16f, t + bh * 0.86f); path.close();
            c.drawPath(path, p);
            // hood lines + lights
            c.drawLine(l + bw * 0.25f, t + bh * 0.05f, l + bw * 0.3f, t + bh * 0.2f, p);
            c.drawLine(rr - bw * 0.25f, t + bh * 0.05f, rr - bw * 0.3f, t + bh * 0.2f, p);
            p.setStrokeWidth(3 * d); p.setColor(0xFFFFFFFF);
            c.drawLine(l + bw * 0.12f, t + bh * 0.035f, l + bw * 0.3f, t + bh * 0.02f, p);
            c.drawLine(rr - bw * 0.12f, t + bh * 0.035f, rr - bw * 0.3f, t + bh * 0.02f, p);
            p.setColor(0xFFFF4D4D);
            c.drawLine(l + bw * 0.12f, b - bh * 0.02f, rr - bw * 0.12f, b - bh * 0.02f, p);
            // mirrors
            p.setStyle(Paint.Style.FILL); p.setColor(a(line, 0xAA));
            r.set(l - 9 * d, t + bh * 0.31f, l + 1 * d, t + bh * 0.35f); c.drawOval(r, p);
            r.set(rr - 1 * d, t + bh * 0.31f, rr + 9 * d, t + bh * 0.35f); c.drawOval(r, p);
            // side windows: front-left, front-right, rear-left, rear-right
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(4 * d);
            float[][] seg = {{l + bw * 0.07f, 0.42f, 0.57f}, {rr - bw * 0.07f, 0.42f, 0.57f}, {l + bw * 0.07f, 0.6f, 0.74f}, {rr - bw * 0.07f, 0.6f, 0.74f}};
            for (int i = 0; i < 4; i++) {
                p.setColor(open[i] ? a(Th.AMBER, (int) (0x80 + 0x7F * pulse)) : a(line, 0x66));
                if (open[i]) p.setShadowLayer((3 + 6 * pulse) * d, 0, 0, Th.AMBER);
                c.drawLine(seg[i][0], t + bh * seg[i][1], seg[i][0], t + bh * seg[i][2], p);
                p.clearShadowLayer();
            }
            p.setStrokeCap(Paint.Cap.BUTT);
            // tyre labels
            p.setStyle(Paint.Style.FILL); p.setTypeface(Typeface.MONOSPACE);
            String[] nm = {"FL", "FR", "RL", "RR"};
            for (int i = 0; i < 4; i++) {
                boolean left = i % 2 == 0;
                float x = left ? wp[i][0] - ww - 6 * d : wp[i][0] + ww + 6 * d;
                p.setTextAlign(left ? Paint.Align.RIGHT : Paint.Align.LEFT);
                p.setTextSize(10 * d); p.setColor(Th.MUTED);
                c.drawText(nm[i], x, wp[i][1] - 6 * d, p);
                p.setTextSize(14 * d); p.setColor(low[i] ? 0xFFFF6B6B : Th.TEXT);
                c.drawText(tyre[i] != null ? tyre[i] : "--", x, wp[i][1] + 12 * d, p);
            }
            p.setTextAlign(Paint.Align.LEFT);
            if (isShown()) postInvalidateDelayed(40);
        }
    }

    // ================================================================ 4. Terminal

    void buildTerminal(LinearLayout col) {
        LinearLayout term = h.vbox();
        term.setPadding(dp(16), dp(14), dp(16), dp(16));
        term.setBackground(h.round(Th.light() ? 0xFF10161A : 0xE6050A0C, 16, a(Th.ACCENT, 0x55)));
        LinearLayout bar0 = h.hbox();
        int[] dc = {0xFFFF5F57, 0xFFFEBC2E, 0xFF28C840};
        for (int c : dc) {
            View v = new View(act);
            GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(c);
            v.setBackground(g);
            bar0.addView(v, h.lp(dp(10), dp(10), 0, 0, 0, 6, 0));
        }
        TextView tt = mono("overdrive", 11, 0xFF7C8A8F);
        tt.setGravity(Gravity.CENTER);
        bar0.addView(tt, h.lp(0, -2, 0, 0, 0, 26, 1f));
        term.addView(bar0);
        View cv = car(110);
        ColorMatrix gray = new ColorMatrix();
        gray.setSaturation(0);
        int ac = Th.ACCENT;
        ColorMatrix tint = new ColorMatrix(new float[]{
            ((ac >> 16) & 0xFF) / 255f, 0, 0, 0, 0,
            0, ((ac >> 8) & 0xFF) / 255f, 0, 0, 0,
            0, 0, (ac & 0xFF) / 255f, 0, 0,
            0, 0, 0, 1, 0});
        gray.postConcat(tint);
        ColorMatrix boost = new ColorMatrix();
        boost.setScale(1.5f, 1.5f, 1.5f, 1f);
        gray.postConcat(boost);
        h.carImage.setColorFilter(new ColorMatrixColorFilter(gray));
        term.addView(cv, h.lp(-1, dp(110), 12, 0, 20, 20, 0));
        t1 = mono("", 13, 0xFFD8E2E4);
        t1.setLineSpacing(dp(3), 1f);
        term.addView(t1, h.lp(-1, -2, 10, 0, 0, 0, 0));
        LinearLayout pr = h.hbox();
        pr.addView(mono("$ ", 13, Th.ACCENT));
        TextView cur = mono("▌", 13, Th.ACCENT);
        pr.addView(cur);
        ObjectAnimator blink = ObjectAnimator.ofFloat(cur, "alpha", 1f, 0f);
        blink.setDuration(600); blink.setRepeatCount(ValueAnimator.INFINITE); blink.setRepeatMode(ValueAnimator.REVERSE);
        blink.start();
        term.addView(pr, h.lp(-1, -2, 8, 0, 0, 0, 0));
        col.addView(term, h.lp(-1, -2, 8, 0, 0, 0, 0));
        h.alertBox = h.vbox();
        col.addView(h.alertBox, h.lp(-1, -2, 0, 0, 0, 0, 0));
        boxA = h.vbox();
        col.addView(boxA, h.lp(-1, -2, 14, 0, 0, 0, 0));
        LinearLayout cmds = h.vbox();
        cmds.setPadding(dp(14), dp(10), dp(14), dp(10));
        cmds.setBackground(h.round(Th.light() ? 0xFF10161A : 0xE6050A0C, 16, Th.veil(0x1C)));
        cmds.addView(cmd("charging", chargeR()));
        cmds.addView(cmd("trips", new Runnable() { public void run() { h.push(new TripsPage(act)); } }));
        cmds.addView(cmd("sentry", new Runnable() { public void run() { h.push(MorePageKt.SentryPage(act)); } }));
        cmds.addView(cmd("battery-health", new Runnable() { public void run() { h.push(MorePageKt.BatteryPage(act)); } }));
        cmds.addView(cmd("find-my-car", findR()));
        col.addView(cmds, h.lp(-1, -2, 14, 0, 0, 0, 0));
    }

    TextView mono(String s, float sp, int color) {
        TextView t = h.text(s, sp, color, false);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        return t;
    }

    View cmd(String c, Runnable r) {
        TextView t = mono("> open " + c, 13, 0xFFB8C6CA);
        t.setPadding(dp(4), dp(9), dp(4), dp(9));
        t.setBackground(h.press(h.round(0, 6, 0)));
        t.setOnClickListener(click(r));
        return t;
    }

    View termBtn(String label, boolean on, int color, Runnable r) {
        TextView t = mono("[ " + ts(label).toUpperCase(Locale.getDefault()) + " ]", 13, on ? (Th.light() ? 0xFF10161A : 0xFF050A0C) : color);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(1);
        t.setPadding(dp(4), dp(13), dp(4), dp(13));
        GradientDrawable g = h.round(on ? color : 0, 6, a(color, 0xAA));
        t.setBackground(h.press(g));
        t.setOnClickListener(click(r));
        return t;
    }

    void applyTerminal(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        int key = 0xFF7C8A8F, val = 0xFFE6F1F2, ok = Th.ACCENT, warn = Th.AMBER;
        SpannableStringBuilder b = new SpannableStringBuilder();
        line(b, "$ ", Th.ACCENT, "status", val);
        b.append('\n');
        int n = soc >= 0 ? Math.round(soc / 5f) : 0;
        StringBuilder bar = new StringBuilder("[");
        for (int i = 0; i < 20; i++) bar.append(i < n ? '█' : '░');
        bar.append("]");
        kv(b, "battery", (soc >= 0 ? soc + "%" : "--") + " " + bar, charging ? warn : soc >= 0 && soc < 20 ? 0xFFFF6B6B : ok, key);
        kv(b, "range", range >= 0 ? range + " " + StyleHome.unit(s) : "--", val, key);
        if (charging) {
            String eta = h.eta(s, soc);
            kv(b, "power", s.getChargingKw() > 0.05 ? String.format(Locale.getDefault(), "%.1f kW", s.getChargingKw()) : "--", warn, key);
            if (!eta.isEmpty()) kv(b, "full in", eta, warn, key);
        }
        kv(b, "windows", ts(anyOpen(s) ? "Open" : "Closed").toLowerCase(Locale.getDefault()), anyOpen(s) ? warn : val, key);
        kv(b, "cabin", cabin(s) + "C" + (s.getAcOn() ? "  (" + ts("A/C on").toLowerCase(Locale.getDefault()) + ")" : ""), val, key);
        String ty = tyreSummary(s, null, null);
        kv(b, "tyres", ty != null ? "min " + ty : "--", val, key);
        kv(b, "sentry", sentry(s).toLowerCase(Locale.getDefault()), s.getSentryRecording() ? warn : val, key);
        long age = (System.currentTimeMillis() - s.getUpdatedAt()) / 1000;
        kv(b, "synced", age < 60 ? age + "s ago" : (age / 60) + "m ago", key, key);
        b.delete(b.length() - 1, b.length());
        type(t1, b);
        boolean locked = lk == 1;
        boxA.removeAllViews();
        LinearLayout r1 = new LinearLayout(act);
        r1.addView(termBtn(locked ? "Unlock" : "Lock", locked, lockColor(lk), lockR()), h.lp(0, -2, 0, 0, 0, 0, 1f));
        r1.addView(termBtn(s.getAcOn() ? "Climate off" : "Climate", s.getAcOn(), Th.BLUE, climR()), h.lp(0, -2, 0, 0, 8, 0, 1f));
        boxA.addView(r1);
        LinearLayout r2 = new LinearLayout(act);
        r2.addView(termBtn("Trunk", false, Th.ACCENT, trunkR()), h.lp(0, -2, 0, 0, 0, 0, 1f));
        r2.addView(termBtn("Horn", false, Th.ACCENT, hornR()), h.lp(0, -2, 0, 0, 8, 0, 1f));
        r2.addView(termBtn("Windows", false, Th.ACCENT, winR()), h.lp(0, -2, 0, 0, 8, 0, 1f));
        boxA.addView(r2, h.lp(-1, -2, 8, 0, 0, 0, 0));
    }

    boolean typed;

    /** First time: types the readout out line by line; later updates just swap the text. */
    void type(final TextView t, final SpannableStringBuilder full) {
        if (typed || h.preview) { t.setText(full); typed = true; return; }
        typed = true;
        final String plain = full.toString();
        ValueAnimator va = ValueAnimator.ofInt(0, plain.length());
        va.setDuration(Math.min(1800, plain.length() * 6L));
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                int n = (Integer) a.getAnimatedValue();
                SpannableStringBuilder part = new SpannableStringBuilder(full, 0, n);
                part.append("▌");
                t.setText(part);
            } });
        va.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { t.setText(full); } });
        va.start();
    }

    void line(SpannableStringBuilder b, String a1, int c1, String a2, int c2) {
        int st = b.length(); b.append(a1); b.setSpan(new ForegroundColorSpan(c1), st, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        st = b.length(); b.append(a2); b.setSpan(new ForegroundColorSpan(c2), st, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    void kv(SpannableStringBuilder b, String k, String v, int vc, int kc) {
        StringBuilder kk = new StringBuilder(k);
        while (kk.length() < 9) kk.append(' ');
        line(b, kk.toString(), kc, v + "\n", vc);
    }

    // ================================================================ 5. Bento

    LinearLayout tileBox(int pad) {
        LinearLayout c = h.card(pad, 22);
        return c;
    }

    void buildBento(LinearLayout col) {
        LinearLayout big = tileBox(16);
        LinearLayout tr = h.hbox();
        tr.setGravity(Gravity.TOP);
        LinearLayout tl = h.vbox();
        t1 = h.label("");
        LinearLayout rr = h.hbox();
        rr.setGravity(Gravity.BOTTOM);
        rr.setBaselineAligned(false);
        t2 = h.text("--", 46, Th.TEXT, true);
        t2.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        rr.addView(t2);
        t3 = h.text("", 16, Th.SUB, true);
        rr.addView(t3, h.lp(-2, -2, 0, 8, 6, 0, 0));
        tl.addView(rr, h.lp(-2, -2, 4, 0, 0, 0, 0));
        tr.addView(tl, h.lp(0, -2, 0, 0, 0, 0, 1f));
        big.addView(tr);
        big.addView(car(130), h.lp(-1, dp(130), 0, 0, 10, 10, 0));
        col.addView(big, h.lp(-1, -2, 6, 0, 0, 0, 0));
        h.alertBox = h.vbox();
        col.addView(h.alertBox, h.lp(-1, -2, 0, 0, 0, 0, 0));
        boxA = new LinearLayout(act);
        boxA.setBaselineAligned(false);
        col.addView(boxA, h.lp(-1, dp(128), 10, 0, 0, 0, 0));
        boxB = new LinearLayout(act);
        boxB.setBaselineAligned(false);
        col.addView(boxB, h.lp(-1, dp(132), 10, 0, 0, 0, 0));
        boxC = new LinearLayout(act);
        boxC.setBaselineAligned(false);
        col.addView(boxC, h.lp(-1, dp(96), 10, 0, 0, 0, 0));
    }

    void applyBento(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        boolean locked = lk == 1;
        t1.setText(state(s).toUpperCase(Locale.getDefault()));
        h.count(t2, range, "", "");
        t3.setText(StyleHome.unit(s));
        // row 2: battery + lock
        boxA.removeAllViews();
        LinearLayout bt = tileBox(14);
        bt.addView(h.label("Battery"));
        TextView pc = h.text(soc >= 0 ? soc + "%" : "--", 34, charging ? Th.AMBER : Th.TEXT, true);
        bt.addView(pc, h.lp(-2, -2, 8, 0, 0, 0, 0));
        StyleHome.Bar b = new StyleHome.Bar(act, 8);
        b.set(soc, charging ? Th.AMBER : Th.ACCENT, charging);
        bt.addView(b, h.lp(-1, dp(8), 12, 0, 0, 0, 0));
        if (charging) { String e = h.eta(s, soc); bt.addView(h.text(e.isEmpty() ? ts("Charging") : ts("Full in about") + " " + e, 11, Th.AMBER, false), h.lp(-2, -2, 6, 0, 0, 0, 0)); }
        bt.setOnClickListener(click(chargeR()));
        boxA.addView(bt, h.lp(0, -1, 0, 0, 0, 0, 1f));
        LinearLayout lt = tileBox(14);
        int lc = lockColor(lk);
        lt.setBackground(h.press(h.round(a(lc, Th.light() ? 0x22 : 0x26), 22, a(lc, 0x66))));
        lt.setGravity(Gravity.CENTER);
        lt.addView(ic(locked ? "ic_lock" : "ic_unlock", lc), new LinearLayout.LayoutParams(dp(36), dp(36)));
        lt.addView(h.text(ts(locked ? "Locked" : "Unlocked"), 16, lc, true), h.lp(-2, -2, 10, 0, 0, 0, 0));
        lt.addView(h.text(ts(locked ? "Tap to unlock" : "Tap to lock"), 11, Th.MUTED2, false), h.lp(-2, -2, 3, 0, 0, 0, 0));
        lt.setOnClickListener(click(lockR()));
        boxA.addView(lt, h.lp(0, -1, 0, 0, 10, 0, 1f));
        // row 3: climate + location
        boxB.removeAllViews();
        LinearLayout cl = tileBox(14);
        LinearLayout ch = h.hbox();
        ch.addView(h.label("A/C"), h.lp(0, -2, 0, 0, 0, 0, 1f));
        View dot = new View(act);
        GradientDrawable dg = new GradientDrawable(); dg.setShape(GradientDrawable.OVAL); dg.setColor(s.getAcOn() ? Th.BLUE : Th.veil(0x30));
        dot.setBackground(dg);
        ch.addView(dot, new LinearLayout.LayoutParams(dp(10), dp(10)));
        cl.addView(ch);
        LinearLayout tr = h.hbox();
        h.acTemp = h.text(new Prefs(act).getClimateTemp() + "°", 30, Th.TEXT, true);
        tr.addView(h.acTemp, h.lp(0, -2, 0, 0, 0, 0, 1f));
        tr.addView(h.stepper("−", -1));
        tr.addView(h.stepper("+", 1), h.lp(-2, -2, 0, 0, 6, 0, 0));
        cl.addView(tr, h.lp(-1, -2, 8, 0, 0, 0, 0));
        cl.addView(h.text((s.getAcOn() ? ts("On") : ts("Tap to start")) + "  ·  " + ts("Cabin") + " " + cabin(s), 11, Th.MUTED2, false), h.lp(-2, -2, 8, 0, 0, 0, 0));
        cl.setOnClickListener(click(climR()));
        boxB.addView(cl, h.lp(0, -1, 0, 0, 0, 0, 1.25f));
        LinearLayout lo = tileBox(14);
        lo.addView(ic("ic_pin", Th.AMBER), new LinearLayout.LayoutParams(dp(22), dp(22)));
        h.addressText = h.text(ts("Location unavailable"), 13, Th.TEXT, true);
        h.addressText.setMaxLines(3);
        h.addressText.setEllipsize(TextUtils.TruncateAt.END);
        lo.addView(h.addressText, h.lp(-1, -2, 10, 0, 0, 0, 0));
        lo.setOnClickListener(click(findR()));
        boxB.addView(lo, h.lp(0, -1, 0, 0, 10, 0, 1f));
        // row 4: sentry, tyres, windows
        boxC.removeAllViews();
        String ty = tyreSummary(s, null, null);
        boolean open = anyOpen(s);
        boxC.addView(mini("ic_shield", "Sentry", sentry(s), s.getSentryRecording() ? Th.AMBER : Th.ACCENT, new Runnable() { public void run() { h.push(MorePageKt.SentryPage(act)); } }), h.lp(0, -1, 0, 0, 0, 0, 1f));
        boxC.addView(mini("ic_tyre", "Tyres", ty != null ? ty : "--", Th.ACCENT, null), h.lp(0, -1, 0, 0, 10, 0, 1f));
        boxC.addView(mini("ic_window", "Windows", ts(open ? "Open" : "Closed"), open ? Th.AMBER : Th.ACCENT, winR()), h.lp(0, -1, 0, 0, 10, 0, 1f));
    }

    View mini(String icn, String label, String value, int color, Runnable r) {
        LinearLayout c = tileBox(12);
        c.addView(ic(icn, color), new LinearLayout.LayoutParams(dp(20), dp(20)));
        TextView v = h.text(value, 14, Th.TEXT, true);
        v.setMaxLines(1);
        v.setEllipsize(TextUtils.TruncateAt.END);
        c.addView(v, h.lp(-2, -2, 10, 0, 0, 0, 0));
        c.addView(h.text(ts(label), 11, Th.MUTED2, false), h.lp(-2, -2, 2, 0, 0, 0, 0));
        if (r != null) c.setOnClickListener(click(r));
        return c;
    }

    // ================================================================ 6. Glance (swipe cards)

    void buildGlance(LinearLayout col) {
        t1 = h.text("", 22, Th.TEXT, true);
        col.addView(t1, h.lp(-1, -2, 4, 0, 0, 0, 0));
        t2 = h.text("", 13, Th.SUB, false);
        col.addView(t2, h.lp(-1, -2, 4, 0, 0, 0, 0));
        col.addView(car(170), h.lp(-1, dp(170), 6, 0, 10, 10, 0));
        h.alertBox = h.vbox();
        col.addView(h.alertBox, h.lp(-1, -2, 0, 0, 0, 0, 0));
        pager = new HorizontalScrollView(act) {
            boolean flung;
            int from;
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) from = Math.round(getScrollX() / (float) (pageW() + dp(12)));
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) from = Math.round(getScrollX() / (float) (pageW() + dp(12)));
                flung = false;
                boolean r = super.onTouchEvent(e);
                if ((a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) && !flung) {
                    int pw = pageW() + dp(12);
                    float moved = (getScrollX() - from * pw) / (float) pw;
                    go(moved > 0.18f ? from + 1 : moved < -0.18f ? from - 1 : from);
                }
                return r;
            }
            @Override public void fling(int vx) {
                flung = true;
                go(vx > 300 ? from + 1 : vx < -300 ? from - 1 : from);
            }
            void go(int to) {
                to = Math.max(0, Math.min(3, to));
                smoothScrollTo(to * (pageW() + dp(12)), 0);
                dotsAt(to);
            }
        };
        pager.setHorizontalScrollBarEnabled(false);
        pager.setClipToPadding(false);
        pager.setOverScrollMode(View.OVER_SCROLL_NEVER);
        boxA = h.hbox();
        boxA.setGravity(Gravity.TOP);
        pager.addView(boxA);
        col.addView(pager, h.lp(-1, dp(290), 12, 0, 0, 0, 0));
        LinearLayout dl = h.hbox();
        dl.setGravity(Gravity.CENTER);
        dots = new View[4];
        for (int i = 0; i < 4; i++) {
            dots[i] = new View(act);
            dl.addView(dots[i], h.lp(dp(i == 0 ? 18 : 7), dp(7), 0, 0, 4, 4, 0));
        }
        col.addView(dl, h.lp(-1, -2, 12, 0, 0, 0, 0));
        dotsAt(0);
    }

    int pageW() { return act.getResources().getDisplayMetrics().widthPixels - dp(36) - dp(30); }

    void snap() {
        int pw = pageW() + dp(12);
        int to = Math.max(0, Math.min(3, Math.round(pager.getScrollX() / (float) pw)));
        pager.smoothScrollTo(to * pw, 0);
        dotsAt(to);
    }

    void dotsAt(int i) {
        if (dots == null) return;
        for (int k = 0; k < dots.length; k++) {
            dots[k].setBackground(h.round(k == i ? Th.ACCENT : Th.veil(0x33), 100, 0));
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) dots[k].getLayoutParams();
            lp.width = dp(k == i ? 18 : 7);
            dots[k].setLayoutParams(lp);
        }
    }

    LinearLayout page(String label, String icn, int color) {
        LinearLayout c = h.card(18, 26);
        LinearLayout hd = h.hbox();
        ImageView iv = ic(icn, color);
        GradientDrawable o = new GradientDrawable(); o.setShape(GradientDrawable.OVAL); o.setColor(a(color, 0x24));
        iv.setBackground(o);
        iv.setPadding(dp(8), dp(8), dp(8), dp(8));
        hd.addView(iv, new LinearLayout.LayoutParams(dp(36), dp(36)));
        hd.addView(h.text(ts(label), 16, Th.TEXT, true), h.lp(0, -2, 0, 0, 12, 0, 1f));
        c.addView(hd);
        return c;
    }

    View spacer() { View v = new View(act); return v; }

    void applyGlance(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        boolean locked = lk == 1;
        Calendar cal = Calendar.getInstance();
        int hr = cal.get(Calendar.HOUR_OF_DAY);
        t1.setText(ts(hr < 12 ? "Good morning" : hr < 18 ? "Good afternoon" : "Good evening"));
        t2.setText(ts("Swipe the cards"));
        int sx = pager.getScrollX();
        boxA.removeAllViews();
        int pw = pageW();
        // battery
        LinearLayout p1 = page("Battery", "ic_bolt", charging ? Th.AMBER : Th.ACCENT);
        p1.addView(h.text(soc >= 0 ? soc + "%" : "--", 56, charging ? Th.AMBER : Th.TEXT, true), h.lp(-2, -2, 16, 0, 0, 0, 0));
        StyleHome.Bar b = new StyleHome.Bar(act, 12);
        b.set(soc, charging ? Th.AMBER : Th.ACCENT, charging);
        p1.addView(b, h.lp(-1, dp(12), 12, 0, 0, 0, 0));
        String eta = charging ? h.eta(s, soc) : "";
        p1.addView(h.text(Notif.join(range >= 0 ? range + " " + StyleHome.unit(s) + " " + ts("range") : "",
            charging && s.getChargingKw() > 0.05 ? String.format(Locale.getDefault(), "%.1f kW", s.getChargingKw()) : "",
            !eta.isEmpty() ? ts("Full in about") + " " + eta : ""), 13, Th.SUB, false), h.lp(-2, -2, 12, 0, 0, 0, 0));
        p1.addView(spacer(), h.lp(-1, 0, 0, 0, 0, 0, 1f));
        p1.addView(pill("ic_bolt", "Charging", false, Th.ACCENT, chargeR()));
        boxA.addView(p1, h.lp(pw, -1, 0, 0, 0, 12, 0));
        // climate
        LinearLayout p2 = page("Climate", "ic_climate", Th.BLUE);
        LinearLayout tr = h.hbox();
        h.acTemp = h.text(new Prefs(act).getClimateTemp() + "°", 56, Th.TEXT, true);
        tr.addView(h.acTemp, h.lp(0, -2, 0, 0, 0, 0, 1f));
        tr.addView(h.stepper("−", -1));
        tr.addView(h.stepper("+", 1), h.lp(-2, -2, 0, 0, 8, 0, 0));
        p2.addView(tr, h.lp(-1, -2, 16, 0, 0, 0, 0));
        p2.addView(h.text(ts("Cabin") + " " + cabin(s) + (s.getAcOn() ? "  ·  " + ts("A/C on") : ""), 13, Th.SUB, false), h.lp(-2, -2, 12, 0, 0, 0, 0));
        p2.addView(spacer(), h.lp(-1, 0, 0, 0, 0, 0, 1f));
        p2.addView(pill("ic_power", s.getAcOn() ? "Stop climate" : "Start climate", s.getAcOn(), Th.BLUE, climR()));
        boxA.addView(p2, h.lp(pw, -1, 0, 0, 0, 12, 0));
        // security
        LinearLayout p3 = page("Security", "ic_shield", lockColor(lk));
        FrameLayout lb = new FrameLayout(act);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(a(lockColor(lk), 0x22));
        g.setStroke(dp(2), lockColor(lk));
        lb.setBackground(g);
        lb.addView(ic(locked ? "ic_lock" : "ic_unlock", lockColor(lk)), new FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER));
        lb.setOnClickListener(click(lockR()));
        lb.setContentDescription(ts(locked ? "Unlock" : "Lock"));
        LinearLayout sr = h.hbox();
        sr.addView(lb, h.lp(dp(84), dp(84), 0, 0, 0, 0, 0));
        LinearLayout sx2 = h.vbox();
        sx2.addView(h.text(ts(locked ? "Locked" : "Unlocked"), 22, lockColor(lk), true));
        sx2.addView(h.text(ts("Windows") + ": " + ts(anyOpen(s) ? "Open" : "Closed"), 13, Th.SUB, false), h.lp(-2, -2, 8, 0, 0, 0, 0));
        sx2.addView(h.text(ts("Sentry") + ": " + sentry(s), 13, Th.SUB, false), h.lp(-2, -2, 4, 0, 0, 0, 0));
        sr.addView(sx2, h.lp(0, -2, 0, 0, 16, 0, 1f));
        p3.addView(sr, h.lp(-1, -2, 18, 0, 0, 0, 0));
        p3.addView(spacer(), h.lp(-1, 0, 0, 0, 0, 0, 1f));
        p3.addView(pill("ic_window", "Close windows", anyOpen(s), Th.AMBER, winR()));
        boxA.addView(p3, h.lp(pw, -1, 0, 0, 0, 12, 0));
        // location
        LinearLayout p4 = page("Location", "ic_pin", Th.AMBER);
        h.addressText = h.text(ts("Location unavailable"), 20, Th.TEXT, true);
        h.addressText.setMaxLines(3);
        p4.addView(h.addressText, h.lp(-1, -2, 18, 0, 0, 0, 0));
        long parked = act.getSharedPreferences("od_notif", 0).getLong("parkedAt", 0);
        if (parked > 0 && !s.getAccOn()) {
            long m = (System.currentTimeMillis() - parked) / 60000;
            p4.addView(h.text(ts("Parked") + " · " + (m < 60 ? m + " min" : (m / 60) + " h " + (m % 60) + " min"), 13, Th.SUB, false), h.lp(-2, -2, 10, 0, 0, 0, 0));
        }
        p4.addView(spacer(), h.lp(-1, 0, 0, 0, 0, 0, 1f));
        LinearLayout lr = new LinearLayout(act);
        lr.addView(pill("ux_horn", "Flash & horn", false, Th.ACCENT, hornR()), h.lp(0, -2, 0, 0, 0, 0, 1f));
        lr.addView(pill("ic_pin", "Find my car", true, Th.ACCENT, findR()), h.lp(0, -2, 0, 0, 8, 0, 1f));
        p4.addView(lr);
        boxA.addView(p4, h.lp(pw, -1, 0, 0, 0, 0, 0));
        final int keep = sx;
        pager.post(new Runnable() { public void run() { pager.scrollTo(keep, 0); } });
    }

    // ================================================================ 7. Key fob

    void buildFob(LinearLayout col) {
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        t1 = h.text("", 15, Th.SUB, true);
        t1.setGravity(Gravity.CENTER);
        col.addView(t1, h.lp(-1, -2, 6, 0, 0, 0, 0));
        col.addView(car(150), h.lp(-1, dp(150), 6, 0, 10, 10, 0));
        h.alertBox = h.vbox();
        col.addView(h.alertBox, h.lp(-1, -2, 0, 0, 0, 0, 0));
        FrameLayout fob = new FrameLayout(act);
        GradientDrawable fg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF3A4047, 0xFF1A1E22, 0xFF0D1012});
        fg.setCornerRadius(dp(110));
        fg.setStroke(dp(1), 0x40FFFFFF);
        fob.setBackground(fg);
        fob.setElevation(dp(14));
        View shine = new View(act);
        GradientDrawable sg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x22FFFFFF, 0x00FFFFFF});
        sg.setCornerRadius(dp(100));
        shine.setBackground(sg);
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(dp(150), dp(220), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        sl.topMargin = dp(8);
        fob.addView(shine, sl);
        boxA = h.vbox();
        boxA.setGravity(Gravity.CENTER_HORIZONTAL);
        fob.addView(boxA, new FrameLayout.LayoutParams(-1, -1));
        col.addView(fob, h.lp(dp(200), dp(400), 18, 0, 0, 0, 0));
        t2 = h.text("", 12, Th.MUTED2, false);
        t2.setGravity(Gravity.CENTER);
        col.addView(t2, h.lp(-1, -2, 14, 0, 0, 0, 0));
        col.addView(h.addressRow(true), h.lp(-1, -2, 4, 0, 0, 0, 0));
    }

    View fobBtn(String icn, int sizeDp, boolean on, int color, String desc, Runnable r) {
        FrameLayout b = new FrameLayout(act);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF2C3237, 0xFF15191C});
        g.setShape(GradientDrawable.OVAL);
        g.setStroke(dp(on ? 2 : 1), on ? color : 0x33FFFFFF);
        b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(a(color, 0x55)), g, null));
        b.setElevation(dp(4));
        b.addView(ic(icn, on ? color : 0xFFE6EBEE), new FrameLayout.LayoutParams(dp(sizeDp * 0.38f), dp(sizeDp * 0.38f), Gravity.CENTER));
        b.setContentDescription(ts(desc));
        b.setOnClickListener(click(r));
        return b;
    }

    TextView fobLabel(String s) {
        TextView t = h.text(ts(s).toUpperCase(Locale.getDefault()), 9.5f, 0xFF8E989E, true);
        t.setLetterSpacing(Tr.rtl() ? 0f : 0.12f);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    void applyFob(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        final boolean locked = lk == 1;
        t1.setText(Notif.join(soc >= 0 ? soc + "%" : "", range >= 0 ? range + " " + StyleHome.unit(s) : ""));
        t1.setTextColor(charging ? Th.AMBER : Th.SUB);
        boxA.removeAllViews();
        TextView brand = h.text("OVERDRIVE", 10, 0xFF8E989E, true);
        brand.setLetterSpacing(0.4f);
        boxA.addView(brand, h.lp(-2, -2, 30, 0, 0, 0, 0));
        boxA.addView(fobBtn("ic_lock", 78, locked, Th.ACCENT, "Lock", new Runnable() { public void run() {
            h.send("Lock", new StyleHome.Cmd() { public JSONObject run(Api a) { return a.lock(); } }); } }), h.lp(dp(78), dp(78), 22, 0, 0, 0, 0));
        boxA.addView(fobLabel("Lock"), h.lp(-2, -2, 6, 0, 0, 0, 0));
        boxA.addView(fobBtn("ic_unlock", 62, !locked && lk == 2, Th.AMBER, "Unlock", new Runnable() { public void run() {
            Runnable go = new Runnable() { public void run() { h.send("Unlock", new StyleHome.Cmd() { public JSONObject run(Api a) { return a.unlock(); } }); } };
            if (new Prefs(act).getConfirmUnlock()) h.confirm("Unlock the car?", "All doors will unlock.", "Unlock", go); else go.run(); } }), h.lp(dp(62), dp(62), 16, 0, 0, 0, 0));
        boxA.addView(fobLabel("Unlock"), h.lp(-2, -2, 6, 0, 0, 0, 0));
        LinearLayout r = h.hbox();
        r.setGravity(Gravity.CENTER);
        LinearLayout c1 = h.vbox(); c1.setGravity(Gravity.CENTER_HORIZONTAL);
        c1.addView(fobBtn("ux_trunk", 50, false, Th.ACCENT, "Trunk", trunkR()), new LinearLayout.LayoutParams(dp(50), dp(50)));
        c1.addView(fobLabel("Trunk"), h.lp(-2, -2, 6, 0, 0, 0, 0));
        r.addView(c1);
        LinearLayout c2 = h.vbox(); c2.setGravity(Gravity.CENTER_HORIZONTAL);
        c2.addView(fobBtn("ux_horn", 50, false, 0xFFFF6B6B, "Find car", hornR()), new LinearLayout.LayoutParams(dp(50), dp(50)));
        c2.addView(fobLabel("Horn"), h.lp(-2, -2, 6, 0, 0, 0, 0));
        r.addView(c2, h.lp(-2, -2, 0, 0, 26, 0, 0));
        boxA.addView(r, h.lp(-2, -2, 16, 0, 0, 0, 0));
        boxA.addView(fobBtn("ic_climate", 50, s.getAcOn(), Th.BLUE, "A/C", climR()), h.lp(dp(50), dp(50), 14, 0, 0, 0, 0));
        boxA.addView(fobLabel(s.getAcOn() ? "A/C on" : "A/C"), h.lp(-2, -2, 6, 0, 0, 0, 0));
        View led = new View(act);
        GradientDrawable lg = new GradientDrawable(); lg.setShape(GradientDrawable.OVAL);
        lg.setColor(charging ? Th.AMBER : lockColor(lk));
        led.setBackground(lg);
        led.setElevation(dp(2));
        if (!h.preview) {
            ObjectAnimator la = ObjectAnimator.ofFloat(led, "alpha", 1f, 0.15f);
            la.setDuration(charging ? 500 : 1400); la.setRepeatCount(ValueAnimator.INFINITE); la.setRepeatMode(ValueAnimator.REVERSE);
            la.start();
        }
        boxA.addView(led, h.lp(dp(6), dp(6), 14, 0, 0, 0, 0));
        t2.setText(ts("Tip: Unlock asks first if confirmations are on"));
    }

    // ================================================================ 8. Rings

    void buildRings(LinearLayout col) {
        t1 = h.text("", 24, Th.TEXT, true);
        col.addView(h.addressRow(false), h.lp(-1, -2, 0, 0, 0, 0, 0));
        LinearLayout r = h.hbox();
        rings = new Rings(act);
        r.addView(rings, new LinearLayout.LayoutParams(dp(176), dp(176)));
        LinearLayout lg = h.vbox();
        String[] names = {"Battery", "Comfort", "Tyres"};
        for (int i = 0; i < 3; i++) {
            LinearLayout row = h.vbox();
            row.addView(h.label(names[i]));
            legend[i] = h.text("--", 22, Th.TEXT, true);
            row.addView(legend[i], h.lp(-2, -2, 4, 0, 0, 0, 0));
            lg.addView(row, h.lp(-1, -2, i == 0 ? 0 : 14, 0, 0, 0, 0));
        }
        r.addView(lg, h.lp(0, -2, 0, 0, 22, 0, 1f));
        col.addView(r, h.lp(-1, -2, 14, 0, 0, 0, 0));
        col.addView(car(150), h.lp(-1, dp(150), 10, 0, 10, 10, 0));
        h.alertBox = h.vbox();
        col.addView(h.alertBox, h.lp(-1, -2, 0, 0, 0, 0, 0));
        boxA = new LinearLayout(act);
        boxA.setBaselineAligned(false);
        col.addView(boxA, h.lp(-1, -2, 14, 0, 0, 0, 0));
    }

    void applyRings(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        int target = new Prefs(act).getClimateTemp();
        Double cab = s.getInsideTempC();
        float comfort = cab == null ? 0f : (float) Math.max(0.05, Math.min(1, 1 - Math.abs(cab - target) / 14.0));
        double k = minKpa(s);
        float tyre = k < 0 ? 0f : (float) Math.max(0.05, Math.min(1, k / 250.0));
        int c0 = charging ? Th.AMBER : soc >= 0 && soc < 20 ? 0xFFFF6B6B : Th.ACCENT;
        int c2 = k > 0 && k < Notif.lowKpa(act) ? 0xFFFF6B6B : 0xFFB9A4FF;
        rings.set(new float[]{soc < 0 ? 0 : soc / 100f, comfort, tyre}, new int[]{c0, Th.BLUE, c2}, "");
        legend[0].setText((soc >= 0 ? soc + "%" : "--") + (range >= 0 ? "  ·  " + range + " " + StyleHome.unit(s) : ""));
        legend[0].setTextColor(c0);
        legend[1].setText(cab != null ? Math.round(cab) + "° → " + target + "°" : "--");
        legend[1].setTextColor(Th.BLUE);
        String ty = tyreSummary(s, null, null);
        legend[2].setText(ty != null ? ty : "--");
        legend[2].setTextColor(c2);
        boolean locked = lk == 1;
        boxA.removeAllViews();
        boxA.addView(h.circle(locked ? "ic_lock" : "ic_unlock", locked ? "Locked" : "Unlocked", true, lockColor(lk), lockR()), new LinearLayout.LayoutParams(0, -2, 1f));
        boxA.addView(h.circle("ic_climate", "A/C", s.getAcOn(), Th.BLUE, climR()), new LinearLayout.LayoutParams(0, -2, 1f));
        boxA.addView(h.circle("ux_trunk", "Trunk", false, Th.ACCENT, trunkR()), new LinearLayout.LayoutParams(0, -2, 1f));
        boxA.addView(h.circle("ux_horn", "Horn", false, Th.ACCENT, hornR()), new LinearLayout.LayoutParams(0, -2, 1f));
    }

    /** Three concentric progress rings. */
    static final class Rings extends View {
        float[] v = new float[3], from = new float[3], cur = new float[3]; int[] c = {0, 0, 0}; String mid = ""; long at;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        Rings(Context ctx) { super(ctx); setLayerType(LAYER_TYPE_SOFTWARE, null); }
        void set(float[] v, int[] c, String mid) {
            from = cur.clone(); at = android.os.SystemClock.uptimeMillis();
            this.v = v; this.c = c; this.mid = mid; invalidate();
        }
        @Override protected void onDraw(Canvas cv) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), hh = getHeight();
            float sw = 15 * d, gap = 4 * d, cx = w / 2, cy = hh / 2, rad = Math.min(w, hh) / 2 - sw / 2 - 2 * d;
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(sw);
            float t = android.os.SystemClock.uptimeMillis();
            for (int i = 0; i < 3; i++) {
                cur[i] = ease(from[i], v[i], at + i * 150, 1300);
                float rr = rad - i * (sw + gap);
                r.set(cx - rr, cy - rr, cx + rr, cy + rr);
                p.setColor(a(c[i], 0x26)); p.clearShadowLayer();
                cv.drawArc(r, 0, 360, false, p);
                if (cur[i] > 0.005f) {
                    float br = 0.6f + 0.4f * (float) Math.sin(t / 800.0 + i);
                    p.setColor(c[i]); p.setShadowLayer((4 + 5 * br) * d, 0, 0, a(c[i], 0x99));
                    cv.drawArc(r, -90, 360 * Math.min(1, cur[i]), false, p);
                }
            }
            p.clearShadowLayer();
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setColor(Th.TEXT);
            p.setTextSize(18 * d); p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            cv.drawText(mid, cx, cy + 6 * d, p);
            if (isShown()) postInvalidateDelayed(33);
        }
    }

    // ================================================================ 9. HUD

    void buildHud(LinearLayout col) {
        FrameLayout stage = new FrameLayout(act);
        stage.addView(new Hud(act), new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, dp(170), Gravity.CENTER);
        cl.leftMargin = dp(26); cl.rightMargin = dp(26);
        stage.addView(car(170), cl);
        int[] g = {Gravity.TOP | Gravity.START, Gravity.TOP | Gravity.END, Gravity.BOTTOM | Gravity.START, Gravity.BOTTOM | Gravity.END};
        for (int i = 0; i < 4; i++) {
            corner[i] = mono("", 11, Th.MUTED2);
            corner[i].setGravity(i % 2 == 0 ? Gravity.START : Gravity.END);
            corner[i].setLineSpacing(dp(2), 1f);
            FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-2, -2, g[i]);
            l.setMargins(dp(18), dp(16), dp(18), dp(16));
            stage.addView(corner[i], l);
        }
        col.addView(stage, h.lp(-1, dp(300), 6, 0, 0, 0, 0));
        t1 = mono("", 12, Th.SUB);
        t1.setMaxLines(1);
        t1.setEllipsize(TextUtils.TruncateAt.END);
        t1.setTextDirection(View.TEXT_DIRECTION_LOCALE);
        LinearLayout ar = h.hbox();
        ar.addView(mono("LOC ", 12, Th.ACCENT));
        h.addressText = t1;
        ar.addView(t1, h.lp(0, -2, 0, 0, 0, 0, 1f));
        ar.setPadding(dp(4), dp(12), dp(4), dp(12));
        ar.setOnClickListener(click(findR()));
        col.addView(ar);
        h.alertBox = h.vbox();
        col.addView(h.alertBox, h.lp(-1, -2, 0, 0, 0, 0, 0));
        boxA = new LinearLayout(act);
        col.addView(boxA, h.lp(-1, -2, 8, 0, 0, 0, 0));
        boxB = new LinearLayout(act);
        col.addView(boxB, h.lp(-1, -2, 8, 0, 0, 0, 0));
    }

    View hudBtn(String icn, String label, boolean on, int color, Runnable r) {
        LinearLayout b = h.hbox();
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(8), dp(14), dp(8), dp(14));
        b.setBackground(h.press(h.round(on ? a(color, 0x22) : a(color, 0x08), 4, a(color, on ? 0xCC : 0x66))));
        b.addView(ic(icn, color), new LinearLayout.LayoutParams(dp(16), dp(16)));
        TextView t = mono(ts(label).toUpperCase(Locale.getDefault()), 12, color);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        b.addView(t, h.lp(-2, -2, 0, 0, 8, 0, 0));
        b.setOnClickListener(click(r));
        return b;
    }

    void applyHud(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        boolean locked = lk == 1;
        int ok = Th.ACCENT, warn = Th.AMBER;
        hud(corner[0], "BAT", soc >= 0 ? soc + "%" : "--", charging ? warn : soc >= 0 && soc < 20 ? 0xFFFF6B6B : ok);
        hud(corner[1], "RNG", range >= 0 ? range + " " + StyleHome.unit(s).toUpperCase(Locale.ROOT) : "--", ok);
        hud(corner[2], "CAB", cabin(s) + (s.getAcOn() ? " A/C" : ""), s.getAcOn() ? Th.BLUE : ok);
        String ty = tyreSummary(s, null, null);
        boolean tlow = minKpa(s) > 0 && minKpa(s) < Notif.lowKpa(act);
        hud(corner[3], "TYR", ty != null ? ty.toUpperCase(Locale.ROOT) : "--", tlow ? 0xFFFF6B6B : ok);
        boxA.removeAllViews();
        boxA.addView(hudBtn(locked ? "ic_lock" : "ic_unlock", locked ? "Locked" : "Unlocked", true, lockColor(lk), lockR()), h.lp(0, -2, 0, 0, 0, 0, 1f));
        boxA.addView(hudBtn("ic_climate", s.getAcOn() ? "Climate off" : "Climate", s.getAcOn(), Th.BLUE, climR()), h.lp(0, -2, 0, 0, 8, 0, 1f));
        boxA.addView(hudBtn("ux_trunk", "Trunk", false, ok, trunkR()), h.lp(0, -2, 0, 0, 8, 0, 1f));
        boxB.removeAllViews();
        boxB.addView(hudBtn("ux_horn", "Horn", false, ok, hornR()), h.lp(0, -2, 0, 0, 0, 0, 1f));
        boxB.addView(hudBtn("ic_light", "Lights", false, ok, lightsR()), h.lp(0, -2, 0, 0, 8, 0, 1f));
        boxB.addView(hudBtn("ic_window", "Windows", anyOpen(s), anyOpen(s) ? warn : ok, winR()), h.lp(0, -2, 0, 0, 8, 0, 1f));
    }

    void hud(TextView t, String k, String v, int c) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        line(b, k + "\n", Th.MUTED, v, c);
        b.setSpan(new android.text.style.RelativeSizeSpan(1.65f), k.length() + 1, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new StyleSpan(Typeface.BOLD), k.length() + 1, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        t.setText(b);
    }

    /** Corner brackets, a crosshair and scan lines. */
    static final class Hud extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        Hud(Context c) { super(c); setLayerType(LAYER_TYPE_SOFTWARE, null); }
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), hh = getHeight();
            int ac = Th.ACCENT;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(w / 2, hh / 2, w * 0.55f, new int[]{a(ac, 0x26), 0}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, hh, p);
            p.setShader(null);
            p.setColor(a(ac, 0x0C));
            for (float y = 0; y < hh; y += 4 * d) c.drawRect(0, y, w, y + d, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(a(ac, 0xCC));
            p.setShadowLayer(6 * d, 0, 0, a(ac, 0x88));
            float tt = android.os.SystemClock.uptimeMillis();
            float scan = (tt % 3200) / 3200f * hh;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, scan - 40 * d, 0, scan, 0, a(ac, 0x40), Shader.TileMode.CLAMP));
            c.drawRect(0, scan - 40 * d, w, scan, p);
            p.setShader(null);
            p.setColor(a(ac, 0x90));
            c.drawRect(0, scan - d, w, scan, p);
            p.setStyle(Paint.Style.STROKE);
            float pulse = 0.55f + 0.45f * (float) Math.sin(tt / 600.0);
            p.setColor(a(ac, (int) (0x80 + 0x7F * pulse)));
            float L = 26 * d, m = 4 * d;
            c.drawLine(m, m, m + L, m, p); c.drawLine(m, m, m, m + L, p);
            c.drawLine(w - m, m, w - m - L, m, p); c.drawLine(w - m, m, w - m, m + L, p);
            c.drawLine(m, hh - m, m + L, hh - m, p); c.drawLine(m, hh - m, m, hh - m - L, p);
            c.drawLine(w - m, hh - m, w - m - L, hh - m, p); c.drawLine(w - m, hh - m, w - m, hh - m - L, p);
            p.clearShadowLayer();
            p.setStrokeWidth(d); p.setColor(a(ac, 0x30));
            p.setPathEffect(new DashPathEffect(new float[]{3 * d, 5 * d}, 0));
            c.drawLine(w * 0.08f, hh / 2, w * 0.92f, hh / 2, p);
            c.drawLine(w / 2, hh * 0.1f, w / 2, hh * 0.9f, p);
            p.setPathEffect(null);
            r.set(w / 2 - w * 0.34f, hh / 2 - hh * 0.36f, w / 2 + w * 0.34f, hh / 2 + hh * 0.36f);
            p.setColor(a(ac, 0x40));
            float rot = (tt / 40f) % 360;
            c.drawArc(r, 200 + rot, 50, false, p); c.drawArc(r, 290 + rot, 50, false, p);
            c.drawArc(r, 20 + rot, 50, false, p); c.drawArc(r, 110 + rot, 50, false, p);
            p.setStyle(Paint.Style.FILL);
            if (isShown()) postInvalidateDelayed(33);
        }
    }

    // ================================================================ 10. Story

    void buildStory(LinearLayout col) {
        t1 = h.text("", 30, Th.TEXT, true);
        t1.setTypeface(Typeface.create("serif", Typeface.BOLD));
        col.addView(t1, h.lp(-1, -2, 10, 0, 0, 0, 0));
        t2 = h.text("", 21, Th.SUB, false);
        t2.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        t2.setLineSpacing(dp(4), 1f);
        col.addView(t2, h.lp(-1, -2, 14, 0, 0, 0, 0));
        col.addView(car(170), h.lp(-1, dp(170), 16, 0, 10, 10, 0));
        col.addView(h.addressRow(false), h.lp(-1, -2, 0, 0, 0, 0, 0));
        h.alertBox = h.vbox();
        col.addView(h.alertBox, h.lp(-1, -2, 0, 0, 0, 0, 0));
        col.addView(h.label("Quick actions"), h.lp(-1, -2, 20, 0, 0, 0, 0));
        boxA = new LinearLayout(act);
        col.addView(boxA, h.lp(-1, -2, 10, 0, 0, 0, 0));
        boxB = new LinearLayout(act);
        col.addView(boxB, h.lp(-1, -2, 10, 0, 0, 0, 0));
    }

    /** Puts values into a translated sentence and colours them. */
    void sentence(SpannableStringBuilder b, String template, int color, String... vals) {
        String t = ts(template);
        int i = 0, vi = 0;
        while (i < t.length()) {
            int at = t.indexOf("%s", i);
            if (at < 0 || vi >= vals.length) { b.append(t.substring(i)); break; }
            b.append(t.substring(i, at));
            int st = b.length();
            b.append(vals[vi++]);
            b.setSpan(new ForegroundColorSpan(color), st, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new StyleSpan(Typeface.BOLD), st, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            i = at + 2;
        }
        b.append(' ');
    }

    void applyStory(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        int hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        t1.setText(ts(hr < 12 ? "Good morning" : hr < 18 ? "Good afternoon" : "Good evening") + ".");
        boolean locked = lk == 1;
        int ac = Th.ACCENT, warn = Th.AMBER;
        SpannableStringBuilder b = new SpannableStringBuilder();
        sentence(b, "The doors are %s.", locked ? ac : warn, ts(locked ? "locked" : "unlocked"));
        if (soc >= 0) {
            if (range >= 0) sentence(b, "The battery is at %s, about %s of range.", charging ? warn : ac, soc + "%", range + " " + StyleHome.unit(s));
            else sentence(b, "The battery is at %s.", charging ? warn : ac, soc + "%");
        }
        if (charging) { String e = h.eta(s, soc); if (!e.isEmpty()) sentence(b, "It should be full in about %s.", warn, e); }
        Double cab = s.getInsideTempC();
        if (s.getAcOn()) sentence(b, "The climate is running and the cabin is %s.", Th.BLUE, cab != null ? Math.round(cab) + "°" : "--");
        else if (cab != null) sentence(b, "Inside it's %s.", ac, Math.round(cab) + "°");
        if (anyOpen(s)) sentence(b, "A window is %s.", warn, ts("open"));
        if (s.getSentryRecording()) sentence(b, "Sentry is %s.", warn, ts("recording"));
        boolean first = t2.getText().length() == 0;
        t2.setText(b);
        if (first) reveal(t2);
        boxA.removeAllViews();
        boxA.addView(pill(locked ? "ic_unlock" : "ic_lock", locked ? "Unlock it" : "Lock it", !locked, Th.AMBER, lockR()), h.lp(0, -2, 0, 0, 0, 0, 1f));
        boxA.addView(pill("ic_climate", s.getAcOn() ? "Stop climate" : "Start climate", s.getAcOn(), Th.BLUE, climR()), h.lp(0, -2, 0, 0, 10, 0, 1f));
        boxB.removeAllViews();
        boxB.addView(pill("ic_window", "Close the windows", anyOpen(s), Th.AMBER, winR()), h.lp(0, -2, 0, 0, 0, 0, 1f));
        boxB.addView(pill("ux_horn", "Horn", false, Th.ACCENT, hornR()), h.lp(0, -2, 0, 0, 10, 0, 1f));
    }

    // ================================================================ previews (StylePage)

    static void prev(Sty.Prev v, Canvas c, int style, float w, float h, float d) {
        Paint p = v.p;
        float pad = 10 * d;
        int text = Th.TEXT, muted = Th.veil(0x66), acc = Th.ACCENT, card = Th.light() ? 0xF2FFFFFF : Th.veil(0x16);
        RectF r = new RectF();
        switch (style) {
            case Sty.GAUGE: {
                float cx = w / 2, cy = h * 0.27f, rad = w * 0.3f;
                r.set(cx - rad, cy - rad, cx + rad, cy + rad);
                p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(5 * d);
                p.setColor(Th.veil(0x22)); c.drawArc(r, 135, 270, false, p);
                p.setColor(acc); c.drawArc(r, 135, 200, false, p);
                p.setStrokeCap(Paint.Cap.BUTT); p.setStyle(Paint.Style.FILL);
                v.rr(c, cx - 12 * d, cy - 6 * d, cx + 12 * d, cy + 4 * d, 2 * d, text);
                v.carAt(c, cx, h * 0.52f, w * 0.5f);
                for (int i = 0; i < 2; i++) for (int k = 0; k < 2; k++)
                    v.rr(c, pad + k * (w / 2 - pad + 2 * d), h * 0.64f + i * 15 * d, (k == 0 ? w / 2 - 2 * d : w - pad), h * 0.64f + i * 15 * d + 11 * d, 6 * d, i == 0 && k == 0 ? ((acc & 0x00FFFFFF) | 0x44000000) : card);
                v.rr(c, pad, h * 0.84f, w / 2 - 2 * d, h - pad, 6 * d, card);
                v.rr(c, w / 2 + 2 * d, h * 0.84f, w - pad, h - pad, 6 * d, card);
                break;
            }
            case Sty.ZEN: {
                v.rr(c, w * 0.35f, pad + 4 * d, w * 0.65f, pad + 8 * d, 2 * d, muted);
                p.setStyle(Paint.Style.FILL); p.setColor(text); p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(h * 0.17f); p.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
                c.drawText("75", w / 2, h * 0.3f, p);
                v.rr(c, w * 0.32f, h * 0.35f, w * 0.68f, h * 0.38f, 2 * d, muted);
                v.carAt(c, w / 2, h * 0.53f, w * 0.6f);
                v.rr(c, pad, h * 0.75f, w - pad, h * 0.75f + 18 * d, 9 * d, Th.veil(0x16));
                p.setColor(acc); c.drawCircle(pad + 9 * d, h * 0.75f + 9 * d, 7 * d, p);
                v.rr(c, w * 0.2f, h * 0.9f, w * 0.8f, h * 0.9f + 4 * d, 2 * d, muted);
                break;
            }
            case Sty.BLUEPRINT: {
                v.rr(c, pad, pad, w - pad, h * 0.66f, 8 * d, card);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(0.6f * d); p.setColor((Th.BLUE & 0x00FFFFFF) | 0x22000000);
                for (float x = pad; x < w - pad; x += 7 * d) c.drawLine(x, pad, x, h * 0.66f, p);
                for (float y = pad; y < h * 0.66f; y += 7 * d) c.drawLine(pad, y, w - pad, y, p);
                p.setStrokeWidth(1.5f * d); p.setColor(Th.BLUE);
                r.set(w / 2 - w * 0.16f, pad + 8 * d, w / 2 + w * 0.16f, h * 0.66f - 8 * d); c.drawRoundRect(r, 9 * d, 9 * d, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(acc); c.drawCircle(w / 2, h * 0.37f, 6 * d, p);
                v.rr(c, pad, h * 0.7f, w - pad, h * 0.8f, 6 * d, card);
                for (int i = 0; i < 4; i++) { p.setColor(Th.veil(0x22)); c.drawCircle(pad + 10 * d + i * (w - 2 * pad - 20 * d) / 3f, h * 0.88f, 7 * d, p); }
                break;
            }
            case Sty.TERMINAL: {
                v.rr(c, pad, pad, w - pad, h * 0.68f, 6 * d, 0xFF070C0E);
                p.setColor(0xFFFF5F57); c.drawCircle(pad + 6 * d, pad + 6 * d, 2 * d, p);
                p.setColor(0xFFFEBC2E); c.drawCircle(pad + 12 * d, pad + 6 * d, 2 * d, p);
                p.setColor(0xFF28C840); c.drawCircle(pad + 18 * d, pad + 6 * d, 2 * d, p);
                for (int i = 0; i < 8; i++) {
                    float y = h * 0.3f + i * 6.5f * d;
                    v.rr(c, pad + 6 * d, y, pad + 22 * d, y + 2.5f * d, d, 0xFF7C8A8F);
                    v.rr(c, pad + 26 * d, y, pad + 26 * d + (w * 0.3f) * ((i * 37 % 10) / 10f + 0.4f), y + 2.5f * d, d, i == 0 ? acc : 0xFFD8E2E4);
                }
                v.rr(c, pad + 6 * d, pad + 14 * d, w - pad - 6 * d, h * 0.26f, 2 * d, (acc & 0x00FFFFFF) | 0x33000000);
                for (int i = 0; i < 3; i++) {
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(acc);
                    r.set(pad + i * (w - 2 * pad) / 3f + 2 * d, h * 0.73f, pad + (i + 1) * (w - 2 * pad) / 3f - 2 * d, h * 0.81f); c.drawRect(r, p);
                    p.setStyle(Paint.Style.FILL);
                }
                v.rr(c, pad, h * 0.85f, w - pad, h - pad, 6 * d, 0xFF070C0E);
                break;
            }
            case Sty.BENTO: {
                v.rr(c, pad, pad, w - pad, h * 0.34f, 8 * d, card);
                v.rr(c, pad + 6 * d, pad + 6 * d, pad + 30 * d, pad + 16 * d, 2 * d, text);
                v.carAt(c, w / 2 + 10 * d, h * 0.24f, w * 0.5f);
                v.rr(c, pad, h * 0.37f, w / 2 - 2 * d, h * 0.55f, 8 * d, card);
                v.rr(c, w / 2 + 2 * d, h * 0.37f, w - pad, h * 0.55f, 8 * d, (acc & 0x00FFFFFF) | 0x33000000);
                v.rr(c, pad, h * 0.58f, w * 0.58f, h * 0.76f, 8 * d, card);
                v.rr(c, w * 0.58f + 4 * d, h * 0.58f, w - pad, h * 0.76f, 8 * d, card);
                for (int i = 0; i < 3; i++) v.rr(c, pad + i * (w - 2 * pad) / 3f + (i > 0 ? 2 * d : 0), h * 0.79f, pad + (i + 1) * (w - 2 * pad) / 3f - (i < 2 ? 2 * d : 0), h - pad, 7 * d, card);
                break;
            }
            case Sty.GLANCE: {
                v.rr(c, pad, pad, w * 0.6f, pad + 9 * d, 2 * d, text);
                v.rr(c, pad, pad + 13 * d, w * 0.75f, pad + 17 * d, 2 * d, muted);
                v.carAt(c, w / 2, h * 0.3f, w * 0.66f);
                v.rr(c, pad, h * 0.46f, w * 0.8f, h * 0.88f, 9 * d, card);
                v.rr(c, w * 0.83f, h * 0.46f, w + 20 * d, h * 0.88f, 9 * d, card);
                v.rr(c, pad + 8 * d, h * 0.52f, pad + 40 * d, h * 0.6f, 2 * d, text);
                v.rr(c, pad + 8 * d, h * 0.64f, w * 0.72f, h * 0.66f, d, acc);
                for (int i = 0; i < 4; i++) v.rr(c, w / 2 - 14 * d + i * 7 * d, h * 0.92f, w / 2 - 14 * d + i * 7 * d + (i == 0 ? 8 : 4) * d, h * 0.92f + 3 * d, 2 * d, i == 0 ? acc : muted);
                break;
            }
            case Sty.FOB: {
                v.rr(c, w * 0.3f, pad, w * 0.7f, pad + 5 * d, 2 * d, muted);
                v.carAt(c, w / 2, h * 0.2f, w * 0.6f);
                float fw = w * 0.36f, top = h * 0.36f;
                p.setShader(new LinearGradient(0, top, 0, h - pad, 0xFF3A4047, 0xFF0D1012, Shader.TileMode.CLAMP));
                r.set(w / 2 - fw / 2, top, w / 2 + fw / 2, h - pad); c.drawRoundRect(r, fw / 2, fw / 2, p);
                p.setShader(null);
                p.setColor(0xFF1E2226); p.setStyle(Paint.Style.FILL);
                c.drawCircle(w / 2, top + 26 * d, 13 * d, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.4f * d); p.setColor(acc); c.drawCircle(w / 2, top + 26 * d, 13 * d, p);
                p.setStyle(Paint.Style.FILL); p.setColor(0xFF1E2226);
                c.drawCircle(w / 2, top + 54 * d, 10 * d, p);
                c.drawCircle(w / 2 - 9 * d, top + 78 * d, 7 * d, p);
                c.drawCircle(w / 2 + 9 * d, top + 78 * d, 7 * d, p);
                break;
            }
            case Sty.RINGS: {
                v.rr(c, pad, pad, w * 0.6f, pad + 9 * d, 2 * d, text);
                float cx = pad + w * 0.22f, cy = h * 0.27f;
                int[] cs = {acc, Th.BLUE, 0xFFB9A4FF};
                float[] vs = {0.75f, 0.55f, 0.9f};
                p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(5 * d);
                for (int i = 0; i < 3; i++) {
                    float rr = w * 0.2f - i * 7 * d;
                    r.set(cx - rr, cy - rr, cx + rr, cy + rr);
                    p.setColor((cs[i] & 0x00FFFFFF) | 0x33000000); c.drawArc(r, 0, 360, false, p);
                    p.setColor(cs[i]); c.drawArc(r, -90, 360 * vs[i], false, p);
                }
                p.setStrokeCap(Paint.Cap.BUTT); p.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 3; i++) {
                    v.rr(c, w * 0.56f, h * 0.15f + i * 15 * d, w * 0.72f, h * 0.15f + i * 15 * d + 3 * d, d, muted);
                    v.rr(c, w * 0.56f, h * 0.15f + i * 15 * d + 5 * d, w * 0.85f, h * 0.15f + i * 15 * d + 10 * d, 2 * d, cs[i]);
                }
                v.carAt(c, w / 2, h * 0.6f, w * 0.62f);
                for (int i = 0; i < 4; i++) { p.setColor(i == 0 ? ((acc & 0x00FFFFFF) | 0x44000000) : Th.veil(0x22)); c.drawCircle(pad + 10 * d + i * (w - 2 * pad - 20 * d) / 3f, h * 0.86f, 7 * d, p); }
                break;
            }
            case Sty.HUD: {
                float t = pad, b = h * 0.62f;
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f * d); p.setColor(acc);
                float L = 10 * d;
                c.drawLine(pad, t, pad + L, t, p); c.drawLine(pad, t, pad, t + L, p);
                c.drawLine(w - pad, t, w - pad - L, t, p); c.drawLine(w - pad, t, w - pad, t + L, p);
                c.drawLine(pad, b, pad + L, b, p); c.drawLine(pad, b, pad, b - L, p);
                c.drawLine(w - pad, b, w - pad - L, b, p); c.drawLine(w - pad, b, w - pad, b - L, p);
                p.setStyle(Paint.Style.FILL);
                v.carAt(c, w / 2, (t + b) / 2, w * 0.62f);
                p.setColor((Th.BG & 0x00FFFFFF) | 0xCC000000); c.drawCircle(w / 2, (t + b) / 2, 8 * d, p);
                p.setStyle(Paint.Style.STROKE); p.setColor(acc); c.drawCircle(w / 2, (t + b) / 2, 8 * d, p); p.setStyle(Paint.Style.FILL);
                v.rr(c, pad + 4 * d, t + 4 * d, pad + 18 * d, t + 10 * d, d, acc);
                v.rr(c, w - pad - 18 * d, t + 4 * d, w - pad - 4 * d, t + 10 * d, d, acc);
                v.rr(c, pad + 4 * d, b - 10 * d, pad + 18 * d, b - 4 * d, d, acc);
                v.rr(c, w - pad - 18 * d, b - 10 * d, w - pad - 4 * d, b - 4 * d, d, acc);
                for (int i = 0; i < 2; i++) for (int k = 0; k < 2; k++) {
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor((acc & 0x00FFFFFF) | 0x99000000);
                    r.set(pad + k * (w / 2 - pad + 2 * d), h * 0.7f + i * 16 * d, k == 0 ? w / 2 - 2 * d : w - pad, h * 0.7f + i * 16 * d + 12 * d);
                    c.drawRect(r, p); p.setStyle(Paint.Style.FILL);
                }
                break;
            }
            default: {
                v.rr(c, pad, pad + 2 * d, w * 0.66f, pad + 13 * d, 3 * d, text);
                for (int i = 0; i < 4; i++) {
                    float y = pad + 22 * d + i * 9 * d;
                    v.rr(c, pad, y, pad + (w - 2 * pad) * (i == 3 ? 0.5f : 0.95f), y + 4 * d, 2 * d, muted);
                    if (i == 1) v.rr(c, pad + w * 0.3f, y, pad + w * 0.45f, y + 4 * d, 2 * d, acc);
                }
                v.carAt(c, w / 2, h * 0.55f, w * 0.66f);
                for (int i = 0; i < 2; i++) for (int k = 0; k < 2; k++)
                    v.rr(c, pad + k * (w / 2 - pad + 2 * d), h * 0.75f + i * 15 * d, k == 0 ? w / 2 - 2 * d : w - pad, h * 0.75f + i * 15 * d + 11 * d, 6 * d, card);
            }
        }
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.LEFT);
    }
}
