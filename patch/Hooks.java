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

    static int a(int c, int alpha) { return (c & 0x00FFFFFF) | (alpha << 24); }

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
        Th.load(v.getContext());
        final GlowDrawable d = new GlowDrawable();
        d.dp = v.getResources().getDisplayMetrics().density;
        v.setBackground(d);
        // remove the top-bar refresh icon (refresh lives in Settings and runs automatically)
        v.post(new Runnable() { public void run() { installStatus(v); systemBars(v); } });
        if (v.getContext() instanceof com.overdrive.remote.MainActivity && reopen != 0) {
            final com.overdrive.remote.MainActivity m = (com.overdrive.remote.MainActivity) v.getContext();
            final int what = reopen, y = reopenScroll;
            reopen = 0;
            v.postDelayed(new Runnable() { public void run() {
                try {
                    if (what == REOPEN_HOME) {
                        m.selectTab(0);
                        Tr.makeText(m, Tr.ts("Home style") + ": " + Tr.ts(Sty.NAMES[Sty.get(m)]), android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    m.push(new com.overdrive.remote.pages.AppSettingsPage(m));
                    if (what == REOPEN_STYLES) m.push(new StylePage(m, y));
                    else {
                        m.push(new ThemePage(m, y));
                        if (what == REOPEN_CUSTOM) m.push(new CustomThemePage(m));
                    }
                } catch (Throwable ignored) {}
            } }, 60);
        }
        if (v.getContext() instanceof android.app.Activity) {
            final android.app.Activity act = (android.app.Activity) v.getContext();
            Tr.attach(act);
            v.postDelayed(new Runnable() { public void run() {
                android.content.SharedPreferences p = act.getSharedPreferences("od_notif", 0);
                // Once per install, for everyone: alerts are silent on Android 13+ until this is allowed.
                if (!p.getBoolean("askedOnStart", false)) {
                    p.edit().putBoolean("askedOnStart", true).putBoolean("asked", true).apply();
                    askNotifications(act);
                }
            } }, 2500);
        }
        ValueAnimator a = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        a.setDuration(26000);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator x) { d.t = (Float) x.getAnimatedValue(); d.invalidateSelf(); }
        });
        animate(v, a);
    }

    /** Dark status- and navigation-bar icons on light themes, light icons on dark ones. */
    @SuppressWarnings("deprecation")
    static void systemBars(View v) {
        if (!(v.getContext() instanceof android.app.Activity)) return;
        android.view.Window w = ((android.app.Activity) v.getContext()).getWindow();
        boolean light = Th.light();
        try {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                int m = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                w.getInsetsController().setSystemBarsAppearance(light ? m : 0, m);
            } else {
                View d = w.getDecorView();
                int f = d.getSystemUiVisibility();
                int m = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                d.setSystemUiVisibility(light ? (f | m) : (f & ~m));
            }
        } catch (Throwable ignored) {}
    }

    static final class GlowDrawable extends Drawable {
        float t, dp = 3f;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float[][] orbs = { {0.20f, 0.10f, 0.75f, 0.06f, 0.05f}, {0.90f, 0.38f, 0.60f, 0.05f, 0.08f}, {0.30f, 0.88f, 0.70f, 0.07f, 0.04f} };
        int[] colors() { return new int[]{ a(Th.ACCENT, 0x40), a(Th.BLUE, 0x2E), a(Th.AMBER, 0x1A) }; }
        public void draw(Canvas c) {
            Rect b = getBounds();
            float w = b.width(), h = b.height();
            if (w <= 0 || h <= 0) return;
            p.setShader(new LinearGradient(0, 0, 0, h, new int[]{Th.BG_TOP, Th.BG, Th.BG_BOTTOM}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(b, p);
            p.setShader(null);
            if (Th.IMAGE && Bg.image != null) {
                p.setAlpha(255);
                Bg.drawCover(c, Bg.image, w, h, p);
                p.setColor((Th.BG & 0x00FFFFFF) | ((int) (2.55f * Th.DIM) << 24));
                c.drawRect(b, p);
            } else if (Th.ORBS) for (int i = 0; i < orbs.length; i++) {
                float[] o = orbs[i];
                float x = w * (o[0] + o[3] * (float) Math.sin(t + i * 2.1f));
                float y = h * (o[1] + o[4] * (float) Math.cos(t * 0.8f + i));
                float r = w * o[2];
                p.setShader(new RadialGradient(x, y, r, colors()[i], Color.TRANSPARENT, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, r, p);
            }
            p.setShader(null);
            try {
                Bg.base = Th.BG;
                Bg.draw(c, w, h, Th.PATTERN, Th.ACCENT, Th.SECOND, Th.GOLD, Th.TEXT, Th.STRENGTH, dp,
                    android.os.SystemClock.uptimeMillis(), false);
            } catch (Throwable e) { Th.PATTERN = Bg.NONE; } // never let a pattern take the app down
        }
        public void setAlpha(int a) {}
        public void setColorFilter(ColorFilter f) {}
        public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    // ------------------------------------------------------------------ top-bar status

    /** After a theme change the screen restarts; these bring you back to where you were. */
    public static final int REOPEN_THEMES = 1, REOPEN_CUSTOM = 2, REOPEN_STYLES = 3;
    public static int reopen, reopenScroll;
    public static final int REOPEN_HOME = 4;

    static android.widget.TextView statusText;
    static Dash1.Pulse statusDot;
    static String pendingText = "";
    static int pendingDot = 0;
    public static Runnable onStatusTap;

    /** Home reports "Parked" / "Car on" and the dot colour here; shown top right beside the car name. */
    public static void status(String text, int dotColor) {
        pendingText = text; pendingDot = dotColor;
        if (statusText != null) {
            statusText.setText(text);
            statusText.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
            statusDot.color = dotColor;
            statusDot.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
            statusDot.invalidate();
        }
    }

    /**
     * The top bar is the root's first child; its last child was the refresh icon (an icon in a
     * FrameLayout). Hide that and put a compact live status chip (dot + "Parked") in its place.
     */
    static void installStatus(View root) {
        if (!(root instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup r = (android.view.ViewGroup) root;
        if (r.getChildCount() == 0 || !(r.getChildAt(0) instanceof android.widget.LinearLayout)) return;
        android.widget.LinearLayout bar = (android.widget.LinearLayout) r.getChildAt(0);
        if (bar.getChildCount() == 0) return;
        View last = bar.getChildAt(bar.getChildCount() - 1);
        if (last instanceof android.widget.FrameLayout && ((android.widget.FrameLayout) last).getChildCount() == 1
                && ((android.widget.FrameLayout) last).getChildAt(0) instanceof android.widget.ImageView) {
            last.setVisibility(View.GONE);
        }
        if (statusText != null && statusText.getParent() != null) return;
        android.content.Context c = root.getContext();
        android.widget.LinearLayout chip = new android.widget.LinearLayout(c);
        chip.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        chip.setGravity(android.view.Gravity.CENTER_VERTICAL);
        int ph = (int) dp(root, 12), pv = (int) dp(root, 7);
        chip.setPadding(ph, pv, ph, pv);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dp(root, 100));
        bg.setColor(Th.veil(0x14));
        bg.setStroke((int) dp(root, 1), Th.veil(0x1F));
        chip.setBackground(bg);
        statusDot = new Dash1.Pulse(c);
        int ds = (int) dp(root, 12);
        android.widget.LinearLayout.LayoutParams dl = new android.widget.LinearLayout.LayoutParams(ds, ds);
        dl.setMarginEnd((int) dp(root, 7));
        chip.addView(statusDot, dl);
        statusText = new android.widget.TextView(c);
        statusText.setTextSize(13.5f);
        statusText.setTextColor(Th.SUB);
        statusText.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        chip.addView(statusText);
        chip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (onStatusTap != null) onStatusTap.run(); }
        });
        android.widget.LinearLayout.LayoutParams cl = new android.widget.LinearLayout.LayoutParams(-2, -2);
        cl.setMarginEnd((int) dp(root, 8));
        cl.gravity = android.view.Gravity.CENTER_VERTICAL;
        bar.addView(chip, cl);
        status(pendingText, pendingDot == 0 ? Th.ACCENT : pendingDot);
    }

    /** Adds a "Car data" section with a refresh button to the end of the Settings page. */
    /** Called with each /status reply, before Home is updated. Only a car that says it is a plug-in hybrid (DM-i) shows fuel. */
    public static void fuel(org.json.JSONObject status) {
        android.content.SharedPreferences p = Fuel.sp();
        if (p == null || status == null) return;
        org.json.JSONObject r = status.optJSONObject("range");
        double pct = r == null || !r.optBoolean("isPhev") ? Double.NaN : r.optDouble("fuelPercent", Double.NaN);
        Fuel.dmi = pct >= 0 && pct <= 100;
        if (Fuel.dmi) p.edit().putInt("pct", (int) Math.round(pct)).putInt("km", r.optInt("fuelRangeKm", -1)).apply();
        else p.edit().clear().apply();
    }

    /** Car pages the app had no way to open: title, subtitle, icon, path. */
    static final String[][] CAR_PAGES = {
        {"Communicate", "Talk through the car or show a message", "ux_send", "/communicate.html"},
        {"Driving score and savings", "Your score, and what driving cost next to a petrol car", "ux_spark", "savings"},
        {"Event recordings", "360° and front camera together, save as one video", "ic_clips", "/events.html"},
        {"Around my car", "The cars parked beside yours, in 3D", "ux_parking", "around"},
        {"Factory dashcam", "Original BYD recordings", "ux_rec", "/factory-dvr.html"},
        {"SafeKeep", "Back up clips and trips", "ux_cloud", "/safekeep.html"},
        {"Phone signal", "Helps the car notice you sooner for proximity", "ux_key", "beacon"},
        {"Module faults", "Warnings, tyres, 12 V and charging", "ux_warn", "/module-faults.html"},
        {"Service mode", "Hide apps and pause features for a workshop visit", "ux_settings", "/service-mode.html"},
        {"Background services", "Cameras, sentry, tunnels and bots", "ux_list", "/daemons.html"},
        {"Car screen widgets", "Glass widgets and floating shortcuts", "ux_widgets", "/widgets.html"},
        {"Apps & displays", "Open apps on the car and show instrument layouts", "ux_apps", "screens"},
        {"Widget builder", "Design a widget for the car screen", "ux_brush", "/widget-builder.html"},
    };

    /** Lets WebFeaturesActivity open CAR_PAGES; it falls back to the dashboard for any page it doesn't list. */
    public static java.util.List carPages(java.util.List base) {
        java.util.List<Object> l = new java.util.ArrayList<Object>(base);
        for (String[] p : CAR_PAGES) if (p[3].startsWith("/")) l.add(new kotlin.Pair<String, String>(p[0], p[3]));
        return l;
    }

    /** The native screen for a car page. */
    static com.overdrive.remote.ux.Page carPage(com.overdrive.remote.MainActivity c, String path) {
        switch (path) {
            case "savings": return new OdSavings(c, null);
            case "/events.html": return new EventsPage(c);
            case "/widget-builder.html": return new WidgetsPage(c);
            case "/communicate.html": return new CommunicatePage(c);
            case "/factory-dvr.html": return new DvrPage(c);
            case "/safekeep.html": return new SafeKeepPage(c);
            case "beacon": return new BeaconPage(c);
            case "around": return new AroundPage(c);
            case "/module-faults.html": return new FaultsPage(c);
            case "/service-mode.html": return new ServicePage(c);
            case "/daemons.html": return new ServicesPage(c);
            case "/widgets.html": return new GlassPage(c);
            case "screens": return new ScreensPage(c);
            default: return null;
        }
    }

    /** Climate: the steering-wheel heater, once the car says it has one. */
    public static void climateExtras(final com.overdrive.remote.ux.ScrollPage page) {
        final android.content.Context c = page.getCtx();
        page.get("/api/vehicle/state", (j, e) -> {
            org.json.JSONObject s = j == null ? null : j.optJSONObject("seats");
            if (s == null || s.optBoolean("steeringHeatSupported", true) == false || !(s.has("steeringHeatSupported") || s.has("steeringHeat"))) return kotlin.Unit.INSTANCE;
            android.widget.LinearLayout g = com.overdrive.remote.ux.KitKt.group(c, new android.view.View[]{steerRow(page, s.opt("steeringHeat"))});
            page.section("Steering wheel", g, 22);
            return kotlin.Unit.INSTANCE;
        });
    }
    /** The car may not know the heater's state yet, so this shows a blank instead of claiming it is off. */
    private static android.view.View steerRow(final com.overdrive.remote.ux.ScrollPage page, Object on) {
        final android.content.Context c = page.getCtx();
        final android.view.View[] me = new android.view.View[1];
        me[0] = com.overdrive.remote.ux.KitKt.row(c, "Steering wheel heater", null, "ic_flame", Th.AMBER, on instanceof Boolean ? Tr.ts((Boolean) on ? "On" : "Off") : null, true, () -> {
            Tr.show(new android.app.AlertDialog.Builder(c, CarPage.THEME).setTitle("Steering wheel heater").setNegativeButton("Cancel", null)
                .setItems(new String[]{Tr.ts("Turn on"), Tr.ts("Turn off")}, (d, i) -> page.post("/api/vehicle/climate", CarPage.o("action", i == 0 ? "steering_heat_on" : "steering_heat_off"), 45000, (ok, m, r) -> {
                    Tr.makeText(c, !ok ? (r == null ? m : CarPage.why(r)) : i == 0 ? "Steering wheel heater on" : "Steering wheel heater off", 1).show();
                    android.view.ViewGroup g = (android.view.ViewGroup) me[0].getParent();
                    if (ok && g != null) { int at = g.indexOfChild(me[0]); g.removeViewAt(at); g.addView(steerRow(page, i == 0), at); }
                    return kotlin.Unit.INSTANCE;
                })));
            return kotlin.Unit.INSTANCE;
        });
        return me[0];
    }

    /** A refusal in the car's own words, or the plain "HTTP 400" when it gives none. */
    public static String httpError(String plain, String body) {
        try {
            org.json.JSONObject j = new org.json.JSONObject(body);
            for (String k : new String[]{"message", "reason", "error"}) {
                String s = j.isNull(k) ? "" : j.optString(k).trim();
                if (!s.isEmpty() && s.length() < 400 && !s.startsWith("{")) return s;
            }
        } catch (Exception notJson) { /* keep the plain text */ }
        return plain;
    }

    /** More: the "On the car" section. */
    public static void moreExtras(com.overdrive.remote.ux.ScrollPage page) {
        final com.overdrive.remote.MainActivity c = page.getHost();
        View[] rows = new View[CAR_PAGES.length];
        for (int i = 0; i < rows.length; i++) {
            final String[] p = CAR_PAGES[i];
            rows[i] = com.overdrive.remote.ux.KitKt.row(c, p[0], p[1], p[2], Th.ACCENT, null, true, new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                public kotlin.Unit invoke() {
                    page.push(carPage(c, p[3]));
                    return kotlin.Unit.INSTANCE;
                } });
        }
        page.section("On the car", com.overdrive.remote.ux.KitKt.group(c, rows), 22);
    }

    public static void settingsExtras(final com.overdrive.remote.ux.ScrollPage page) {
        final android.content.Context c = page.getHost();
        carSection(page);
        themeRow(page);
        styleRow(page);
        widgetsSection(page);
        android.widget.LinearLayout box = new android.widget.LinearLayout(c);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        final android.widget.TextView b = new android.widget.TextView(c);
        b.setText("Refresh car data now");
        b.setTextSize(15.5f);
        b.setTextColor(Th.ACCENT);
        b.setGravity(android.view.Gravity.CENTER);
        b.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        int p = (int) dp(b, 14);
        b.setPadding(p, p, p, p);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setCornerRadius(dp(b, 100));
        g.setStroke((int) dp(b, 1), a(Th.ACCENT, 0x66));
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(a(Th.ACCENT, 0x33)), g, null));
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                b.setText("Refreshing…");
                com.overdrive.remote.CarRepo.INSTANCE.refresh(c, new kotlin.jvm.functions.Function2<Object, Exception, kotlin.Unit>() {
                    public kotlin.Unit invoke(Object s, Exception e) {
                        b.setText("Refresh car data now");
                        Tr.makeText(c, e != null ? (e.getMessage() != null ? e.getMessage() : "Couldn't reach the car")
                            : "Car data updated", android.widget.Toast.LENGTH_SHORT).show();
                        return kotlin.Unit.INSTANCE;
                    }
                });
            }
        });
        box.addView(b);
        android.widget.TextView note = new android.widget.TextView(c);
        note.setText("The app also refreshes by itself while Home is open, and you can tap the status chip at the top right.");
        note.setTextSize(12f);
        note.setTextColor(Th.MUTED2);
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) dp(b, 8);
        box.addView(note, lp);
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Car data", box, 0, 4, null);
        unitsSection(page);
        climateSection(page);
        alertsSection(page);
        languagePicker(page);
        updatesSection(page);
        group(page);
    }

    /** App settings, grouped under headings. Each list is a heading, then the sections that go under it. */
    static final String[][] GROUPS = {
        {"Look", "Theme", "Home style", "Your car", "Language"},
        {"Car", "Car data", "Units", "Scheduled climate", "Car notifications", "Updates"},
        {"Phone & widgets", "Widgets", "Live view"},
        {"Connection & account", "Connection", "Account"},
    };

    /**
     * Puts the sections of App settings in GROUPS order under a heading per group. A section is three
     * children of the body (caption, space, content). The two "Widgets" sections become one.
     * Anything it doesn't recognise (the version line, a section added later) stays at the end.
     */
    static void group(final com.overdrive.remote.ux.ScrollPage page) {
        final android.content.Context c = page.getHost();
        android.widget.LinearLayout body = page.getBody();
        java.util.Map<String, java.util.List<View>> found = new java.util.HashMap<String, java.util.List<View>>();
        java.util.List<View> head = new java.util.ArrayList<View>(), rest = new java.util.ArrayList<View>();
        java.util.List<View> kids = new java.util.ArrayList<View>();
        for (int i = 0; i < body.getChildCount(); i++) kids.add(body.getChildAt(i));
        boolean seen = false;
        for (int i = 0; i < kids.size(); i++) {
            String key = i + 2 < kids.size() ? sectionOf(kids.get(i)) : null;
            if (key == null) { (seen ? rest : head).add(kids.get(i)); continue; }
            seen = true;
            java.util.List<View> got = found.get(key);
            if (got == null) found.put(key, got = new java.util.ArrayList<View>(java.util.Arrays.asList(kids.get(i), kids.get(i + 1))));
            got.add(kids.get(i + 2));
            i += 2;
        }
        if (found.isEmpty()) return;
        body.removeAllViews();
        for (View v : head) body.addView(v);
        for (String[] g : GROUPS) {
            boolean any = false;
            for (int k = 1; k < g.length; k++) any |= found.containsKey(g[k]);
            if (!any) continue;
            android.widget.TextView h = new android.widget.TextView(c);
            h.setText(Tr.ts(g[0]));
            h.setTextSize(20f);
            h.setTextColor(Th.TEXT);
            h.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            h.setAccessibilityHeading(true);
            android.widget.LinearLayout.LayoutParams hl = new android.widget.LinearLayout.LayoutParams(-1, -2);
            hl.topMargin = (int) dp(h, body.getChildCount() == 0 ? 4 : 30);
            hl.bottomMargin = (int) dp(h, 2);
            body.addView(h, hl);
            for (int k = 1; k < g.length; k++) {
                java.util.List<View> s = found.remove(g[k]);
                if (s != null) for (View v : s) body.addView(v);
            }
        }
        for (java.util.List<View> s : found.values()) for (View v : s) body.addView(v);
        for (View v : rest) body.addView(v);
    }

    /** The GROUPS name of the section this caption starts, or null. Captions are upper-case and may be translated. */
    static String sectionOf(View v) {
        if (!(v instanceof android.widget.TextView)) return null;
        CharSequence s = ((android.widget.TextView) v).getText();
        if (s == null) return null;
        String t = s.toString();
        for (String[] g : GROUPS)
            for (int k = 1; k < g.length; k++)
                if (t.equalsIgnoreCase(g[k]) || t.equalsIgnoreCase(Tr.ts(g[k]))) return g[k];
        return null;
    }

    static android.widget.LinearLayout choiceRow(android.app.Activity act, View ref, String label, boolean sel) {
        android.widget.LinearLayout row = new android.widget.LinearLayout(act);
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        int pad = (int) dp(ref, 13);
        row.setPadding(pad, pad, pad, pad);
        android.graphics.drawable.GradientDrawable rb = new android.graphics.drawable.GradientDrawable();
        rb.setCornerRadius(dp(ref, 16));
        rb.setColor(sel ? a(Th.ACCENT, 0x22) : 0);
        if (sel) rb.setStroke((int) dp(ref, 1), a(Th.ACCENT, 0x99));
        row.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Th.veil(0x22)), rb, null));
        android.widget.TextView name = new android.widget.TextView(act);
        name.setText(label);
        name.setTextSize(15.5f);
        name.setTextColor(Th.TEXT);
        name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        row.addView(name, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        if (sel) {
            android.widget.TextView tick = new android.widget.TextView(act);
            tick.setText("✓");
            tick.setTextSize(18f);
            tick.setTextColor(Th.ACCENT);
            row.addView(tick);
        }
        return row;
    }

    /** Settings section: scheduled climate — days, time and on/off. */
    static void climateSection(final com.overdrive.remote.ux.ScrollPage page) {
        final com.overdrive.remote.MainActivity act = page.getHost();
        final float d = act.getResources().getDisplayMetrics().density;
        final android.widget.LinearLayout box = new android.widget.LinearLayout(act);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        final int[] st = { Precondition.hour(act), Precondition.minute(act), Precondition.days(act) };
        final boolean[] on = { Precondition.on(act) };
        final android.widget.TextView time = new android.widget.TextView(act);
        final android.widget.TextView next = new android.widget.TextView(act);
        final android.widget.TextView[] dayPills = new android.widget.TextView[7];
        final Runnable paint = new Runnable() { public void run() {
            time.setText(String.format(java.util.Locale.getDefault(), "%02d:%02d", st[0], st[1]));
            for (int i = 0; i < 7; i++) {
                boolean sel = (st[2] & (1 << i)) != 0;
                android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
                g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                g.setColor(sel ? Th.ACCENT : Th.veil(0x0C));
                g.setStroke((int) d, sel ? Th.ACCENT : Th.veil(0x22));
                dayPills[i].setBackground(g);
                dayPills[i].setTextColor(sel ? Th.ON_ACCENT : Th.TEXT);
            }
            long at = Precondition.next(act);
            next.setText(at == 0 ? Tr.ts("Off") : Tr.ts("Next") + ": " + android.text.format.DateFormat.format("EEE HH:mm", at));
        } };
        final Runnable save = new Runnable() { public void run() { Precondition.set(act, on[0], st[0], st[1], st[2]); paint.run(); } };
        box.addView(switchRow(act, box, "Start climate on a schedule", "On the days you pick, the car turns its climate on at this time using your A/C temperature. It's skipped if the climate is already on.", on[0], new Toggle() {
            public void set(boolean v) { on[0] = v; save.run(); if (v) askNotifications(act); } }));
        android.widget.LinearLayout tr = new android.widget.LinearLayout(act);
        tr.setGravity(android.view.Gravity.CENTER_VERTICAL);
        tr.setPadding(0, (int) (10 * d), 0, (int) (6 * d));
        android.widget.TextView tl = new android.widget.TextView(act);
        tl.setText(Tr.ts("Time"));
        tl.setTextSize(15f);
        tl.setTextColor(Th.TEXT);
        tr.addView(tl, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        time.setTextSize(22f);
        time.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        time.setTextColor(Th.ACCENT);
        time.setOnClickListener(new android.view.View.OnClickListener() { public void onClick(android.view.View v) {
            new android.app.TimePickerDialog(act, new android.app.TimePickerDialog.OnTimeSetListener() {
                public void onTimeSet(android.widget.TimePicker p, int h, int m) { st[0] = h; st[1] = m; save.run(); }
            }, st[0], st[1], android.text.format.DateFormat.is24HourFormat(act)).show();
        } });
        tr.addView(time);
        box.addView(tr);
        android.widget.LinearLayout dr = new android.widget.LinearLayout(act);
        String[] names = { "M", "T", "W", "T", "F", "S", "S" };
        java.text.DateFormatSymbols sym = new java.text.DateFormatSymbols(java.util.Locale.getDefault());
        String[] narrow = sym.getShortWeekdays(); // index 1 = Sunday
        for (int i = 0; i < 7; i++) {
            final int bit = i;
            android.widget.TextView p = new android.widget.TextView(act);
            String n = narrow[(i + 1) % 7 + 1];
            p.setText(n != null && n.length() > 0 ? n.substring(0, 1).toUpperCase(java.util.Locale.getDefault()) : names[i]);
            p.setGravity(android.view.Gravity.CENTER);
            p.setTextSize(14f);
            p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            p.setOnClickListener(new android.view.View.OnClickListener() { public void onClick(android.view.View v) {
                v.performHapticFeedback(1); st[2] ^= (1 << bit); save.run(); } });
            dayPills[i] = p;
            android.widget.LinearLayout.LayoutParams pl = new android.widget.LinearLayout.LayoutParams(0, (int) (38 * d), 1f);
            pl.leftMargin = pl.rightMargin = (int) (3 * d);
            dr.addView(p, pl);
        }
        box.addView(dr);
        next.setTextSize(12f);
        next.setTextColor(Th.MUTED2);
        next.setPadding(0, (int) (10 * d), 0, 0);
        box.addView(next);
        paint.run();
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Scheduled climate", box, 0, 4, null);
    }

    /** Settings section: tyre pressure, temperature and distance units. */
    static void unitsSection(final com.overdrive.remote.ux.ScrollPage page) {
        final com.overdrive.remote.MainActivity act = page.getHost();
        Units.init(act);
        android.widget.LinearLayout box = new android.widget.LinearLayout(act);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.addView(choiceRow(act, box, "Tyre pressure", "pressure", new String[]{"auto", "bar", "psi", "kpa"}, new String[]{"Automatic", "bar", "psi", "kPa"}));
        box.addView(choiceRow(act, box, "Temperature", "temp", new String[]{"auto", "f"}, new String[]{"°C", "°F"}));
        box.addView(choiceRow(act, box, "Distance", "distance", new String[]{"auto", "km", "mi"}, new String[]{"Automatic", "km", "mi"}));
        box.addView(choiceRow(act, box, "Range", "range", new String[]{"auto", "predicted"}, new String[]{"Car's reading", "Predicted"}));
        android.widget.TextView note = new android.widget.TextView(act);
        note.setText(Tr.ts("Predicted is what OverDrive has learned from your own trips. Until it has learned enough, you see the car's reading.")
            + "\n\n" + Tr.ts("Automatic follows your car. Used on Home, widgets, tiles and notifications. The car's own Controls and Climate pages keep the car's units."));
        note.setTextSize(12f);
        note.setTextColor(Th.MUTED2);
        android.widget.LinearLayout.LayoutParams nl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        nl.topMargin = (int) dp(box, 8);
        box.addView(note, nl);
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Units", box, 0, 4, null);
    }

    /** A label with a row of pill choices; saves to the Units setting and redraws widgets and tiles. */
    static android.view.View choiceRow(final android.app.Activity act, android.view.View ref, String label, final String key, final String[] values, String[] names) {
        final float d = act.getResources().getDisplayMetrics().density;
        android.widget.LinearLayout col = new android.widget.LinearLayout(act);
        col.setOrientation(android.widget.LinearLayout.VERTICAL);
        col.setPadding(0, (int) (8 * d), 0, (int) (8 * d));
        android.widget.TextView t = new android.widget.TextView(act);
        t.setText(Tr.ts(label));
        t.setTextSize(15f);
        t.setTextColor(Th.TEXT);
        col.addView(t);
        final android.widget.LinearLayout row = new android.widget.LinearLayout(act);
        android.widget.LinearLayout.LayoutParams rl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        rl.topMargin = (int) (8 * d);
        col.addView(row, rl);
        final android.widget.TextView[] pills = new android.widget.TextView[values.length];
        final Runnable paint = new Runnable() { public void run() {
            String cur = Units.get(key);
            for (int i = 0; i < pills.length; i++) {
                boolean on = values[i].equals(cur);
                android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
                g.setCornerRadius(100 * d);
                g.setColor(on ? Th.ACCENT : Th.veil(0x0C));
                g.setStroke((int) d, on ? Th.ACCENT : Th.veil(0x22));
                pills[i].setBackground(g);
                pills[i].setTextColor(on ? Th.ON_ACCENT : Th.TEXT);
            }
        } };
        for (int i = 0; i < values.length; i++) {
            final int k = i;
            android.widget.TextView p = new android.widget.TextView(act);
            p.setText(Tr.ts(names[i]));
            p.setTextSize(14f);
            p.setGravity(android.view.Gravity.CENTER);
            p.setPadding((int) (6 * d), (int) (10 * d), (int) (6 * d), (int) (10 * d));
            p.setOnClickListener(new android.view.View.OnClickListener() { public void onClick(android.view.View v) {
                v.performHapticFeedback(1);
                Units.set(key, values[k]);
                paint.run();
                redraw(act);
                if (!"range".equals(key) || !Predicted.on()) return;
                Predicted.last = 0;
                com.overdrive.remote.CarRepo.INSTANCE.refresh(act, new kotlin.jvm.functions.Function2<Object, Exception, kotlin.Unit>() {
                    public kotlin.Unit invoke(Object s, Exception e) { redraw(act); return kotlin.Unit.INSTANCE; }
                });
            } });
            pills[i] = p;
            android.widget.LinearLayout.LayoutParams pl = new android.widget.LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) pl.leftMargin = (int) (8 * d);
            row.addView(p, pl);
        }
        paint.run();
        return col;
    }

    /** Widgets and tiles, from the last reading. */
    static void redraw(android.app.Activity act) {
        try {
            com.overdrive.remote.api.CarSnapshot s = com.overdrive.remote.CarRepo.INSTANCE.cached(act);
            if (s != null) Wid.updateAll(act, s);
            com.overdrive.remote.widget.Widgets.INSTANCE.updateAll(act);
            QsTile.refreshAll(act);
        } catch (Throwable ignored) {}
    }

    /** Update channel: Stable, or Alpha for new versions first. */
    static android.view.View channelRow(final android.app.Activity act, final android.widget.TextView status) {
        final float d = act.getResources().getDisplayMetrics().density;
        android.widget.LinearLayout col = new android.widget.LinearLayout(act);
        col.setOrientation(android.widget.LinearLayout.VERTICAL);
        col.setPadding(0, (int) (12 * d), 0, 0);
        android.widget.TextView t = new android.widget.TextView(act);
        t.setText(Tr.ts("Update channel"));
        t.setTextSize(15f);
        t.setTextColor(Th.TEXT);
        col.addView(t);
        final android.widget.LinearLayout row = new android.widget.LinearLayout(act);
        android.widget.LinearLayout.LayoutParams rl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        rl.topMargin = (int) (8 * d);
        col.addView(row, rl);
        final android.widget.TextView hint = new android.widget.TextView(act);
        hint.setTextSize(12f);
        hint.setTextColor(Th.MUTED2);
        android.widget.LinearLayout.LayoutParams hl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        hl.topMargin = (int) (6 * d);
        final String[] values = { "stable", "alpha" };
        final String[] names = { "Stable", "Alpha" };
        final android.widget.TextView[] pills = new android.widget.TextView[2];
        final Runnable paint = new Runnable() { public void run() {
            String cur = Up.channel(act);
            for (int i = 0; i < 2; i++) {
                boolean on = values[i].equals(cur);
                android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
                g.setCornerRadius(100 * d);
                g.setColor(on ? Th.ACCENT : Th.veil(0x0C));
                g.setStroke((int) d, on ? Th.ACCENT : Th.veil(0x22));
                pills[i].setBackground(g);
                pills[i].setTextColor(on ? Th.ON_ACCENT : Th.TEXT);
            }
            hint.setText(Tr.ts("alpha".equals(cur)
                ? "Alpha gets new versions first, before they're checked. They may have bugs."
                : "Stable gets versions once they've been tried on Alpha."));
        } };
        for (int i = 0; i < 2; i++) {
            final int k = i;
            android.widget.TextView p = new android.widget.TextView(act);
            p.setText(Tr.ts(names[i]));
            p.setTextSize(14f);
            p.setGravity(android.view.Gravity.CENTER);
            p.setPadding((int) (6 * d), (int) (10 * d), (int) (6 * d), (int) (10 * d));
            p.setOnClickListener(new android.view.View.OnClickListener() { public void onClick(android.view.View v) {
                v.performHapticFeedback(1);
                if (values[k].equals(Up.channel(act))) return;
                Up.setChannel(act, values[k]);
                paint.run();
                Up.checkNow(act, status);
            } });
            pills[i] = p;
            android.widget.LinearLayout.LayoutParams pl = new android.widget.LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) pl.leftMargin = (int) (8 * d);
            row.addView(p, pl);
        }
        col.addView(hint, hl);
        paint.run();
        return col;
    }

    /** Settings section: charging and tyre-pressure notifications, and the low-pressure limit. */
    static void alertsSection(final com.overdrive.remote.ux.ScrollPage page) {
        final com.overdrive.remote.MainActivity act = page.getHost();
        android.widget.LinearLayout box = new android.widget.LinearLayout(act);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.addView(switchRow(act, box, "Charging", "Live progress while charging, and when it stops", Notif.charging(act), new Toggle() {
            public void set(boolean on) { Notif.setCharging(act, on); if (on) askNotifications(act); } }));
        box.addView(switchRow(act, box, "Tyre pressure", "When a tyre is low or losing pressure", Notif.tyres(act), new Toggle() {
            public void set(boolean on) { Notif.setTyres(act, on); if (on) askNotifications(act); } }));
        box.addView(switchRow(act, box, "Car in notifications", "A quiet card that stays in the notification shade with battery, range and lock state, plus Lock and Climate buttons", Notif.status(act), new Toggle() {
            public void set(boolean on) { Notif.setStatus(act, on); if (on) askNotifications(act); } }));
        box.addView(switchRow(act, box, "Left unlocked or window open", "When the car is parked and stays unlocked, or a window is open, for more than 5 minutes. The unlocked reminder has a Lock button.", Notif.security(act), new Toggle() {
            public void set(boolean on) { Notif.setSecurity(act, on); if (on) askNotifications(act); } }));
        box.addView(switchRow(act, box, "Sentry events", "When Sentry has recorded something new", Notif.sentry(act), new Toggle() {
            public void set(boolean on) { Notif.setSentry(act, on); if (on) askNotifications(act); } }));
        box.addView(switchRow(act, box, "Low battery", "When the battery drops to 20%", Notif.battery(act), new Toggle() {
            public void set(boolean on) { Notif.setBattery(act, on); if (on) askNotifications(act); } }));
        // low-pressure limit
        android.widget.LinearLayout lim = new android.widget.LinearLayout(act);
        lim.setOrientation(android.widget.LinearLayout.VERTICAL);
        lim.setPadding(0, (int) dp(box, 12), 0, 0);
        android.widget.LinearLayout top = new android.widget.LinearLayout(act);
        android.widget.TextView lt = new android.widget.TextView(act);
        lt.setText("Low-pressure limit");
        lt.setTextSize(15f);
        lt.setTextColor(Th.TEXT);
        top.addView(lt, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        final android.widget.TextView val = new android.widget.TextView(act);
        val.setTextSize(14f);
        val.setTextColor(Th.ACCENT);
        val.setText(limitText(Notif.lowKpa(act)));
        top.addView(val);
        lim.addView(top);
        android.widget.SeekBar sb = new android.widget.SeekBar(act);
        final int min = 160, step = 5;
        sb.setMax((300 - min) / step);
        sb.setProgress((Notif.lowKpa(act) - min) / step);
        sb.setProgressTintList(android.content.res.ColorStateList.valueOf(Th.ACCENT));
        sb.setThumbTintList(android.content.res.ColorStateList.valueOf(Th.ACCENT));
        sb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Th.veil(0x40)));
        sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar s, int p, boolean u) { val.setText(limitText(min + p * step)); }
            public void onStartTrackingTouch(android.widget.SeekBar s) {}
            public void onStopTrackingTouch(android.widget.SeekBar s) { Notif.setLowKpa(act, min + s.getProgress() * step); }
        });
        lim.addView(sb, new android.widget.LinearLayout.LayoutParams(-1, -2));
        android.widget.TextView note = new android.widget.TextView(act);
        note.setText("Your car's recommended pressure is on the sticker inside the driver's door. Tyre sensors usually report only after a short drive. The app checks every 15 minutes, or every 5 while charging.");
        note.setTextSize(12f);
        note.setTextColor(Th.MUTED2);
        android.widget.LinearLayout.LayoutParams nl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        nl.topMargin = (int) dp(box, 6);
        lim.addView(note, nl);
        box.addView(lim);
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Car notifications", box, 0, 4, null);
    }

    static String limitText(int kpa) {
        return Units.p(kpa);
    }

    interface Toggle { void set(boolean on); }

    static android.widget.LinearLayout switchRow(android.app.Activity act, View ref, String title, String sub, boolean on, final Toggle t) {
        android.widget.LinearLayout row = new android.widget.LinearLayout(act);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(0, (int) dp(ref, 8), 0, (int) dp(ref, 8));
        android.widget.LinearLayout txt = new android.widget.LinearLayout(act);
        txt.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.widget.TextView a = new android.widget.TextView(act);
        a.setText(title);
        a.setTextSize(15.5f);
        a.setTextColor(Th.TEXT);
        a.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        txt.addView(a);
        android.widget.TextView b = new android.widget.TextView(act);
        b.setText(sub);
        b.setTextSize(12.5f);
        b.setTextColor(Th.MUTED2);
        txt.addView(b);
        row.addView(txt, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        final android.widget.Switch sw = new android.widget.Switch(act);
        sw.setChecked(on);
        sw.setThumbTintList(android.content.res.ColorStateList.valueOf(Th.ACCENT));
        sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton x, boolean v) { t.set(v); }
        });
        row.addView(sw);
        row.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { sw.toggle(); } });
        return row;
    }

    /** Asks for permission to show notifications (Android 13+), once. */
    static void askNotifications(android.app.Activity a) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 33
                && a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 0x0E);
        } catch (Throwable ignored) {}
    }

    /** Settings section: app language. Arabic also mirrors the layout. */
    static void languagePicker(final com.overdrive.remote.ux.ScrollPage page) {
        final android.app.Activity act = page.getHost();
        android.widget.LinearLayout list = new android.widget.LinearLayout(act);
        list.setOrientation(android.widget.LinearLayout.VERTICAL);
        String cur = Tr.lang == null ? "" : Tr.lang;
        for (int i = 0; i < Tr.CODES.length; i++) {
            final String code = Tr.CODES[i];
            android.widget.LinearLayout row = choiceRow(act, list, Tr.NAMES[i], code.equals(cur));
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (code.equals(Tr.lang)) return;
                    Tr.setLang(act, code);
                    statusText = null; statusDot = null;
                    act.recreate();
                }
            });
            android.widget.LinearLayout.LayoutParams rl = new android.widget.LinearLayout.LayoutParams(-1, -2);
            rl.topMargin = i == 0 ? 0 : (int) dp(list, 6);
            list.addView(row, rl);
        }
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Language", list, 0, 4, null);
    }

    /** Settings section: installed version, check button and the daily automatic check. */
    static void updatesSection(final com.overdrive.remote.ux.ScrollPage page) {
        final android.app.Activity act = page.getHost();
        android.widget.LinearLayout box = new android.widget.LinearLayout(act);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        final android.widget.TextView st = new android.widget.TextView(act);
        st.setText(Tr.ts("Installed version ") + Up.installedName(act));
        st.setTextSize(14f);
        st.setTextColor(Th.SUB);
        box.addView(st);
        final android.widget.TextView b = new android.widget.TextView(act);
        b.setText("Check for updates");
        b.setTextSize(15.5f);
        b.setTextColor(Th.ACCENT);
        b.setGravity(android.view.Gravity.CENTER);
        b.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        int p = (int) dp(box, 14);
        b.setPadding(p, p, p, p);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setCornerRadius(dp(box, 100));
        g.setStroke((int) dp(box, 1), a(Th.ACCENT, 0x66));
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(a(Th.ACCENT, 0x33)), g, null));
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { Up.checkNow(act, st); }
        });
        android.widget.LinearLayout.LayoutParams bl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = (int) dp(box, 10);
        box.addView(b, bl);
        box.addView(channelRow(act, st));
        android.widget.TextView note = new android.widget.TextView(act);
        note.setText(Tr.ts("The app checks GitHub for a new version once a day and lets you know. Tap Update now to download and install it."));
        note.setTextSize(12f);
        note.setTextColor(Th.MUTED2);
        android.widget.LinearLayout.LayoutParams nl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        nl.topMargin = (int) dp(box, 8);
        box.addView(note, nl);
        // ---- OverDrive on the car
        android.widget.TextView ch = new android.widget.TextView(act);
        ch.setText(Tr.ts("OverDrive on the car"));
        ch.setTextSize(15f);
        ch.setTextColor(Th.TEXT);
        ch.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        android.widget.LinearLayout.LayoutParams chl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        chl.topMargin = (int) dp(box, 22);
        box.addView(ch, chl);
        final android.widget.TextView cst = new android.widget.TextView(act);
        String cv = CarUpdate.carVersion(act);
        cst.setText(cv.isEmpty() ? Tr.ts("Version not checked yet") : Tr.ts("On the car") + ": OverDrive " + cv);
        cst.setTextSize(14f);
        cst.setTextColor(Th.SUB);
        box.addView(cst);
        final android.widget.TextView cb = new android.widget.TextView(act);
        cb.setText(Tr.ts("Check car for updates"));
        cb.setTextSize(15.5f);
        cb.setTextColor(Th.ACCENT);
        cb.setGravity(android.view.Gravity.CENTER);
        cb.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        cb.setPadding(p, p, p, p);
        android.graphics.drawable.GradientDrawable cg = new android.graphics.drawable.GradientDrawable();
        cg.setCornerRadius(dp(box, 100));
        cg.setStroke((int) dp(box, 1), a(Th.ACCENT, 0x66));
        cb.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(a(Th.ACCENT, 0x33)), cg, null));
        cb.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { CarUpdate.checkNow(act, cst); } });
        android.widget.LinearLayout.LayoutParams cbl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        cbl.topMargin = (int) dp(box, 10);
        box.addView(cb, cbl);
        android.widget.TextView cn = new android.widget.TextView(act);
        cn.setText(Tr.ts("Installs the newest OverDrive on the car, the same way its web page does. The app also checks the car twice a day and lets you know when there's an update."));
        cn.setTextSize(12f);
        cn.setTextColor(Th.MUTED2);
        android.widget.LinearLayout.LayoutParams cnl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        cnl.topMargin = (int) dp(box, 8);
        box.addView(cn, cnl);
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Updates", box, 0, 4, null);
    }

    /** The Controls page's Vent button. */
    public static void vent(com.overdrive.remote.ux.Page page) { OdCmd.vent(page.getHost()); }

    /** Settings section: Home style, with a preview; tap to open the Style page. */
    static void styleRow(final com.overdrive.remote.ux.ScrollPage page) {
        final com.overdrive.remote.MainActivity act = page.getHost();
        android.widget.LinearLayout row = navRow(act, new Sty.Prev(act, Sty.get(act)), Tr.ts(Sty.NAMES[Sty.get(act)]),
            Tr.ts("21 Home layouts, with a swipe-through preview"));
        row.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { page.push(new StylePage(act)); } });
        android.widget.LinearLayout box = new android.widget.LinearLayout(act);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.addView(row);
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Home style", box, 0, 4, null);
    }

    /** Settings section: every widget on the home screen, tap one to change its colour, opacity and buttons. */
    static void widgetsSection(final com.overdrive.remote.ux.ScrollPage page) {
        final com.overdrive.remote.MainActivity act = page.getHost();
        final float d = act.getResources().getDisplayMetrics().density;
        android.widget.LinearLayout box = new android.widget.LinearLayout(act);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(act);
        String[] firstSet = {"com.overdrive.remote.widget.BatteryWidget", "com.overdrive.remote.widget.ControlsWidget", "com.overdrive.remote.widget.StatusWidget"};
        java.util.List<String> classes = new java.util.ArrayList<String>(java.util.Arrays.asList(firstSet));
        for (Class<?> k : Wid.ALL) classes.add(k.getName());
        int n = 0;
        for (final String cls : classes) {
            int[] ids;
            try { ids = m.getAppWidgetIds(new android.content.ComponentName(act, cls)); } catch (Throwable t) { ids = null; }
            if (ids == null) continue;
            for (final int wid : ids) {
                android.appwidget.AppWidgetProviderInfo info = m.getAppWidgetInfo(wid);
                String label = info != null ? info.loadLabel(act.getPackageManager()) : cls;
                android.widget.LinearLayout r = new android.widget.LinearLayout(act);
                r.setGravity(android.view.Gravity.CENTER_VERTICAL);
                r.setPadding((int) (16 * d), (int) (14 * d), (int) (14 * d), (int) (14 * d));
                android.widget.TextView t = new android.widget.TextView(act);
                t.setText(Tr.ts(label));
                t.setTextSize(15f);
                t.setTextColor(Th.TEXT);
                r.addView(t, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
                android.widget.TextView e = new android.widget.TextView(act);
                e.setText(Tr.ts("Customize") + "  ›");
                e.setTextSize(13f);
                e.setTextColor(Th.ACCENT);
                r.addView(e);
                android.graphics.drawable.GradientDrawable rb = new android.graphics.drawable.GradientDrawable();
                rb.setCornerRadius(16 * d);
                rb.setColor(Th.veil(0x0A));
                rb.setStroke((int) d, Th.veil(0x1A));
                r.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Th.veil(0x22)), rb, null));
                r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                    android.content.Intent i = new android.content.Intent().setClassName(act, "com.overdrive.remote.alive.W2Config")
                        .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, wid);
                    try { act.startActivity(i); } catch (Throwable ignored) {}
                } });
                android.widget.LinearLayout.LayoutParams rl = new android.widget.LinearLayout.LayoutParams(-1, -2);
                if (n > 0) rl.topMargin = (int) (8 * d);
                box.addView(r, rl);
                n++;
            }
        }
        if (n == 0) {
            android.widget.TextView t = new android.widget.TextView(act);
            t.setText(Tr.ts("No widgets on your home screen yet. Long-press your home screen, tap Widgets and find Overdrive Mobile."));
            t.setTextSize(13f);
            t.setTextColor(Th.MUTED2);
            box.addView(t);
        } else {
            android.widget.TextView t = new android.widget.TextView(act);
            t.setText(Tr.ts("Change each widget's colour, background opacity and buttons."));
            t.setTextSize(12f);
            t.setTextColor(Th.MUTED);
            android.widget.LinearLayout.LayoutParams tl = new android.widget.LinearLayout.LayoutParams(-1, -2);
            tl.topMargin = (int) (8 * d);
            box.addView(t, tl);
        }
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Widgets", box, 0, 4, null);
    }

    static android.widget.LinearLayout navRow(android.app.Activity act, View preview, String title, String sub) {
        android.widget.LinearLayout row = new android.widget.LinearLayout(act);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        View ref = preview;
        int pad = (int) (8 * act.getResources().getDisplayMetrics().density);
        row.setPadding(pad, pad, (int) (14 * act.getResources().getDisplayMetrics().density), pad);
        android.graphics.drawable.GradientDrawable rb = new android.graphics.drawable.GradientDrawable();
        rb.setCornerRadius(18 * act.getResources().getDisplayMetrics().density);
        rb.setColor(Th.veil(0x0A));
        rb.setStroke((int) act.getResources().getDisplayMetrics().density, Th.veil(0x1A));
        row.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Th.veil(0x22)), rb, null));
        float d = act.getResources().getDisplayMetrics().density;
        row.addView(preview, new android.widget.LinearLayout.LayoutParams((int) (64 * d), (int) (100 * d)));
        android.widget.LinearLayout info = new android.widget.LinearLayout(act);
        info.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.widget.TextView name = new android.widget.TextView(act);
        name.setText(title);
        name.setTextSize(16f);
        name.setTextColor(Th.TEXT);
        name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        info.addView(name);
        android.widget.TextView s2 = new android.widget.TextView(act);
        s2.setText(sub);
        s2.setTextSize(12.5f);
        s2.setTextColor(Th.MUTED2);
        info.addView(s2);
        android.widget.LinearLayout.LayoutParams il = new android.widget.LinearLayout.LayoutParams(0, -2, 1f);
        il.setMarginStart((int) (14 * d));
        row.addView(info, il);
        android.widget.TextView chev = new android.widget.TextView(act);
        chev.setText("›");
        chev.setTextSize(24f);
        chev.setTextColor(Th.MUTED2);
        if (Tr.rtl()) chev.setScaleX(-1f);
        row.addView(chev);
        return row;
    }

    /** Settings section: your car's nickname and picture, with how to make a clean PNG. */
    static void carSection(final com.overdrive.remote.ux.ScrollPage page) {
        final com.overdrive.remote.MainActivity act = page.getHost();
        final float d = act.getResources().getDisplayMetrics().density;
        android.widget.LinearLayout box = new android.widget.LinearLayout(act);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.widget.TextView nl = new android.widget.TextView(act);
        nl.setText("Nickname");
        nl.setTextSize(13f);
        nl.setTextColor(Th.MUTED2);
        box.addView(nl);
        final android.widget.EditText nick = new android.widget.EditText(act);
        nick.setSingleLine(true);
        String cur = Car.nickname(act);
        nick.setText(cur == null ? "" : cur);
        String real = "";
        try { real = new com.overdrive.remote.Prefs(act).getVehicleName(); } catch (Throwable ignored) {}
        nick.setHint(real == null || real.isEmpty() ? "My car" : real);
        nick.setTextColor(Th.TEXT);
        nick.setHintTextColor(Th.MUTED);
        nick.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Th.ACCENT));
        nick.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        final Runnable saveNick = new Runnable() { public void run() {
            String v = nick.getText().toString().trim();
            String old = Car.nickname(act);
            if ((old == null ? "" : old).equals(v)) return;
            Car.setNickname(act, v);
            Tr.makeText(act, v.isEmpty() ? Tr.ts("Using the car's own name") : Tr.ts("Nickname saved"), android.widget.Toast.LENGTH_SHORT).show();
            try { com.overdrive.remote.widget.Widgets.INSTANCE.updateAll(act); } catch (Throwable ignored) {}
            Wid.updateAll(act, com.overdrive.remote.CarRepo.INSTANCE.cached(act));
        } };
        nick.setOnEditorActionListener(new android.widget.TextView.OnEditorActionListener() {
            public boolean onEditorAction(android.widget.TextView v, int a, android.view.KeyEvent e) { saveNick.run(); v.clearFocus(); return false; }
        });
        nick.setOnFocusChangeListener(new View.OnFocusChangeListener() { public void onFocusChange(View v, boolean f) { if (!f) saveNick.run(); } });
        box.addView(nick, new android.widget.LinearLayout.LayoutParams(-1, -2));
        android.widget.TextView nh = new android.widget.TextView(act);
        nh.setText("Shown on Home, in the top bar and on widgets. Leave empty to use the car's own name.");
        nh.setTextSize(12f);
        nh.setTextColor(Th.MUTED);
        box.addView(nh);

        android.widget.LinearLayout photoRow = new android.widget.LinearLayout(act);
        photoRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        final android.widget.ImageView pv = new android.widget.ImageView(act);
        pv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        android.graphics.Bitmap bm = null;
        try { bm = com.overdrive.remote.VehicleProfile.INSTANCE.image(act); } catch (Throwable ignored) {}
        if (bm != null) pv.setImageBitmap(bm);
        android.graphics.drawable.GradientDrawable pb = new android.graphics.drawable.GradientDrawable();
        pb.setCornerRadius(14 * d);
        pb.setColor(Th.veil(0x0C));
        pv.setBackground(pb);
        pv.setPadding((int) (6 * d), (int) (6 * d), (int) (6 * d), (int) (6 * d));
        photoRow.addView(pv, new android.widget.LinearLayout.LayoutParams((int) (120 * d), (int) (72 * d)));
        android.widget.LinearLayout btns = new android.widget.LinearLayout(act);
        btns.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.widget.TextView pick = smallPill(act, Car.imageFile(act).exists() ? "Change car picture" : "Choose car picture", true);
        pick.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            PickActivity.onPicked = new Runnable() { public void run() {
                android.graphics.Bitmap b = Car.image(act);
                if (b != null) pv.setImageBitmap(b);
                Tr.makeText(act, Tr.ts("Car picture saved"), android.widget.Toast.LENGTH_SHORT).show();
                try { com.overdrive.remote.widget.Widgets.INSTANCE.updateAll(act); } catch (Throwable ignored) {}
                Wid.updateAll(act, com.overdrive.remote.CarRepo.INSTANCE.cached(act));
            } };
            act.startActivity(new android.content.Intent(act, PickActivity.class).putExtra(PickActivity.EXTRA_MODE, "car"));
        } });
        btns.addView(pick, new android.widget.LinearLayout.LayoutParams(-1, -2));
        if (Car.imageFile(act).exists()) {
            android.widget.TextView reset = smallPill(act, "Use the built-in picture", false);
            reset.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                Car.clearImage(act);
                android.graphics.Bitmap b = null;
                try { b = com.overdrive.remote.VehicleProfile.INSTANCE.image(act); } catch (Throwable ignored) {}
                if (b != null) pv.setImageBitmap(b); else pv.setImageDrawable(null);
                try { com.overdrive.remote.widget.Widgets.INSTANCE.updateAll(act); } catch (Throwable ignored) {}
                Wid.updateAll(act, com.overdrive.remote.CarRepo.INSTANCE.cached(act));
            } });
            android.widget.LinearLayout.LayoutParams rl = new android.widget.LinearLayout.LayoutParams(-1, -2);
            rl.topMargin = (int) (8 * d);
            btns.addView(reset, rl);
        }
        android.widget.LinearLayout.LayoutParams bl = new android.widget.LinearLayout.LayoutParams(0, -2, 1f);
        bl.setMarginStart((int) (12 * d));
        photoRow.addView(btns, bl);
        android.widget.LinearLayout.LayoutParams prl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        prl.topMargin = (int) (16 * d);
        GarageSettings.add(box);
        box.addView(photoRow, prl);
        android.widget.TextView how = new android.widget.TextView(act);
        how.setText("How to get a clean picture: take a photo of your car from the front corner, upload it to ChatGPT and ask it to “remove the background and give me a transparent PNG”. Save the PNG to your phone, then tap Choose car picture.");
        how.setTextSize(12f);
        how.setTextColor(Th.MUTED);
        how.setLineSpacing(0f, 1.15f);
        android.widget.LinearLayout.LayoutParams hl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        hl.topMargin = (int) (10 * d);
        box.addView(how, hl);
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Your car", box, 0, 4, null);
    }

    static android.widget.TextView smallPill(android.app.Activity act, String s, boolean filled) {
        float d = act.getResources().getDisplayMetrics().density;
        android.widget.TextView t = new android.widget.TextView(act);
        t.setText(s);
        t.setTextSize(13.5f);
        t.setGravity(android.view.Gravity.CENTER);
        t.setTextColor(filled ? Th.ON_ACCENT : Th.ACCENT);
        t.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        t.setPadding((int) (12 * d), (int) (10 * d), (int) (12 * d), (int) (10 * d));
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setCornerRadius(100 * d);
        g.setColor(filled ? Th.ACCENT : 0);
        if (!filled) g.setStroke((int) d, (Th.ACCENT & 0x00FFFFFF) | 0x88000000);
        t.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Th.veil(0x22)), g, null));
        return t;
    }

    /** Settings section: the current theme with a preview; tap to open the Theme page. */
    static void themeRow(final com.overdrive.remote.ux.ScrollPage page) {
        final com.overdrive.remote.MainActivity act = page.getHost();
        android.widget.LinearLayout row = new android.widget.LinearLayout(act);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        int pad = (int) dp(row, 8);
        row.setPadding(pad, pad, (int) dp(row, 14), pad);
        android.graphics.drawable.GradientDrawable rb = new android.graphics.drawable.GradientDrawable();
        rb.setCornerRadius(dp(row, 18));
        rb.setColor(Th.veil(0x0A));
        rb.setStroke((int) dp(row, 1), Th.veil(0x1A));
        row.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Th.veil(0x22)), rb, null));
        ThemePage.Prev pv = new ThemePage.Prev(act, Th.current, true);
        row.addView(pv, new android.widget.LinearLayout.LayoutParams((int) dp(row, 64), (int) dp(row, 84)));
        android.widget.LinearLayout info = new android.widget.LinearLayout(act);
        info.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.widget.TextView name = new android.widget.TextView(act);
        name.setText(Th.nameOf(Th.current));
        name.setTextSize(16f);
        name.setTextColor(Th.TEXT);
        name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        info.addView(name);
        android.widget.TextView sub = new android.widget.TextView(act);
        sub.setText(Tr.ts("57 themes, patterns, animations and your own"));
        sub.setTextSize(12.5f);
        sub.setTextColor(Th.MUTED2);
        info.addView(sub);
        android.widget.LinearLayout.LayoutParams il = new android.widget.LinearLayout.LayoutParams(0, -2, 1f);
        il.setMarginStart((int) dp(row, 14));
        row.addView(info, il);
        android.widget.TextView chev = new android.widget.TextView(act);
        chev.setText("›");
        chev.setTextSize(24f);
        chev.setTextColor(Th.MUTED2);
        if (Tr.rtl()) chev.setScaleX(-1f);
        row.addView(chev);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { page.push(new ThemePage(act)); }
        });
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Theme", row, 0, 4, null);
    }

    // ------------------------------------------------------------------ nav bar

    /** Frosted glass nav bar (Mobile Monitor) with a slow light sheen sweeping across. */
    public static void navBar(View v) {
        final GlassDrawable d = new GlassDrawable(v);
        v.setBackground(d);
        // the More button opens the shortcut pop-up (once the buttons exist)
        final View bar = v;
        v.post(new Runnable() { public void run() { Pop.install(bar); } });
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
            p.setShader(new LinearGradient(r.left, r.top, r.left + r.width() * 0.4f, r.bottom, Th.GLASS_TOP, Th.GLASS_BOTTOM, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            float k = Math.min(s * 2f, 1f);
            float x = r.left - r.width() * 0.6f + k * r.width() * 2.2f;
            p.setShader(new LinearGradient(x, 0, x + r.width() * 0.35f, r.bottom,
                new int[]{Color.TRANSPARENT, a(Th.BLUE, 0x24), Color.TRANSPARENT}, null, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            c.restore();
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(v, 1));
            p.setColor(a(Th.SUB, 0x47));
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
            g.setColor(Th.GOLD);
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
            p.setShader(new RadialGradient(cx, cy, r, new int[]{a(Th.GOLD, 0x8C), a(Th.AMBER, 0x2E), a(Th.AMBER, 0)},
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
