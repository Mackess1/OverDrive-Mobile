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
        v.setBackground(d);
        // remove the top-bar refresh icon (refresh lives in Settings and runs automatically)
        v.post(new Runnable() { public void run() { installStatus(v); systemBars(v); } });
        if (v.getContext() instanceof android.app.Activity) {
            final android.app.Activity act = (android.app.Activity) v.getContext();
            Tr.attach(act);
            v.postDelayed(new Runnable() { public void run() { try { Up.autoCheck(act); } catch (Throwable ignored) {} } }, 4000);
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
        float t;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float[][] orbs = { {0.20f, 0.10f, 0.75f, 0.06f, 0.05f}, {0.90f, 0.38f, 0.60f, 0.05f, 0.08f}, {0.30f, 0.88f, 0.70f, 0.07f, 0.04f} };
        int[] colors() { return new int[]{ a(Th.ACCENT, 0x40), a(Th.BLUE, 0x2E), a(Th.AMBER, 0x1A) }; }
        public void draw(Canvas c) {
            Rect b = getBounds();
            float w = b.width(), h = b.height();
            if (w <= 0 || h <= 0) return;
            p.setShader(new LinearGradient(0, 0, 0, h, new int[]{Th.BG_TOP, Th.BG, Th.BG_BOTTOM}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(b, p);
            for (int i = 0; i < orbs.length; i++) {
                float[] o = orbs[i];
                float x = w * (o[0] + o[3] * (float) Math.sin(t + i * 2.1f));
                float y = h * (o[1] + o[4] * (float) Math.cos(t * 0.8f + i));
                float r = w * o[2];
                p.setShader(new RadialGradient(x, y, r, colors()[i], Color.TRANSPARENT, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, r, p);
            }
            p.setShader(null);
        }
        public void setAlpha(int a) {}
        public void setColorFilter(ColorFilter f) {}
        public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    // ------------------------------------------------------------------ top-bar status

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
    public static void settingsExtras(final com.overdrive.remote.ux.ScrollPage page) {
        final android.content.Context c = page.getHost();
        themePicker(page);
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
        languagePicker(page);
        updatesSection(page);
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
        final android.widget.LinearLayout auto = choiceRow(act, box, "Update automatically", false);
        final android.widget.Switch sw = new android.widget.Switch(act);
        sw.setChecked(Up.autoInstall(act));
        sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton x, boolean on) {
                Up.setAutoInstall(act, on);
                if (on) Up.ensureInstallPermission(act);
            }
        });
        auto.addView(sw);
        auto.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { sw.toggle(); } });
        android.widget.LinearLayout.LayoutParams al = new android.widget.LinearLayout.LayoutParams(-1, -2);
        al.topMargin = (int) dp(box, 6);
        box.addView(auto, al);
        android.widget.TextView note = new android.widget.TextView(act);
        note.setText("The app checks for updates once a day. With Update automatically on, new versions download and install by themselves.");
        note.setTextSize(12f);
        note.setTextColor(Th.MUTED2);
        android.widget.LinearLayout.LayoutParams nl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        nl.topMargin = (int) dp(box, 8);
        box.addView(note, nl);
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Updates", box, 0, 4, null);
    }

    /** Settings section: themes in groups, two per row; each card previews the theme's colours. */
    static void themePicker(final com.overdrive.remote.ux.ScrollPage page) {
        final android.app.Activity act = page.getHost();
        android.widget.LinearLayout list = new android.widget.LinearLayout(act);
        list.setOrientation(android.widget.LinearLayout.VERTICAL);
        for (int gi = 0; gi < Th.GROUPS.length; gi++) {
            Object[] g = Th.GROUPS[gi];
            int first = (Integer) g[1], count = (Integer) g[2];
            android.widget.TextView head = new android.widget.TextView(act);
            head.setText(Tr.ts((String) g[0]).toUpperCase(java.util.Locale.getDefault()));
            head.setTextSize(11f);
            head.setLetterSpacing(Tr.rtl() ? 0f : 0.12f);
            head.setTextColor(Th.MUTED2);
            head.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            android.widget.LinearLayout.LayoutParams hl = new android.widget.LinearLayout.LayoutParams(-1, -2);
            hl.topMargin = (int) dp(list, gi == 0 ? 2 : 16);
            hl.bottomMargin = (int) dp(list, 8);
            list.addView(head, hl);
            for (int i = 0; i < count; i += 2) {
                android.widget.LinearLayout line = new android.widget.LinearLayout(act);
                line.setOrientation(android.widget.LinearLayout.HORIZONTAL);
                line.setBaselineAligned(false);
                for (int k = 0; k < 2; k++) {
                    View cell = i + k < count ? themeCard(act, list, first + i + k) : new View(act);
                    android.widget.LinearLayout.LayoutParams cl = new android.widget.LinearLayout.LayoutParams(0, -1, 1f);
                    if (k == 1) cl.setMarginStart((int) dp(list, 10));
                    line.addView(cell, cl);
                }
                android.widget.LinearLayout.LayoutParams ll = new android.widget.LinearLayout.LayoutParams(-1, -2);
                if (i > 0) ll.topMargin = (int) dp(list, 10);
                list.addView(line, ll);
            }
        }
        com.overdrive.remote.ux.ScrollPage.section$default(page, "Theme", list, 0, 4, null);
    }

    /** A mini preview of one theme: its background with a card, a button and its accent dots. */
    static View themeCard(final android.app.Activity act, View ref, final int idx) {
        int[] p = Th.P[idx];
        boolean sel = Th.current == idx;
        android.widget.LinearLayout card = new android.widget.LinearLayout(act);
        card.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) dp(ref, 8);
        card.setPadding(pad, pad, pad, (int) dp(ref, 10));
        android.graphics.drawable.GradientDrawable cb = new android.graphics.drawable.GradientDrawable();
        cb.setCornerRadius(dp(ref, 18));
        cb.setColor(sel ? a(Th.ACCENT, 0x1C) : Th.veil(0x0A));
        cb.setStroke((int) dp(ref, sel ? 2 : 1), sel ? Th.ACCENT : Th.veil(0x1A));
        card.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(Th.veil(0x22)), cb, null));

        // preview: theme background, a card strip with three dots, and an accent "button"
        android.widget.FrameLayout prev = new android.widget.FrameLayout(act);
        android.graphics.drawable.GradientDrawable pb = new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{p[15], p[0], p[16]});
        pb.setCornerRadius(dp(ref, 12));
        pb.setStroke((int) dp(ref, 1), p[4]);
        prev.setBackground(pb);
        android.widget.LinearLayout inner = new android.widget.LinearLayout(act);
        inner.setOrientation(android.widget.LinearLayout.VERTICAL);
        int ip = (int) dp(ref, 8);
        inner.setPadding(ip, ip, ip, ip);
        android.widget.LinearLayout strip = new android.widget.LinearLayout(act);
        strip.setGravity(android.view.Gravity.CENTER_VERTICAL);
        int sp = (int) dp(ref, 6);
        strip.setPadding(sp, sp, sp, sp);
        android.graphics.drawable.GradientDrawable sbg = new android.graphics.drawable.GradientDrawable();
        sbg.setCornerRadius(dp(ref, 8));
        sbg.setColor(p[2]);
        sbg.setStroke((int) dp(ref, 1), p[4]);
        strip.setBackground(sbg);
        int[] dots = {p[8], p[9], p[10]};
        for (int k = 0; k < 3; k++) {
            View d = new View(act);
            android.graphics.drawable.GradientDrawable dg = new android.graphics.drawable.GradientDrawable();
            dg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            dg.setColor(dots[k]);
            d.setBackground(dg);
            int ds = (int) dp(ref, 9);
            android.widget.LinearLayout.LayoutParams dl = new android.widget.LinearLayout.LayoutParams(ds, ds);
            if (k > 0) dl.setMarginStart((int) dp(ref, 4));
            strip.addView(d, dl);
        }
        View line = new View(act);
        android.graphics.drawable.GradientDrawable lg = new android.graphics.drawable.GradientDrawable();
        lg.setCornerRadius(dp(ref, 3));
        lg.setColor((p[5] & 0x00FFFFFF) | 0x55000000);
        line.setBackground(lg);
        android.widget.LinearLayout.LayoutParams lnp = new android.widget.LinearLayout.LayoutParams(0, (int) dp(ref, 5), 1f);
        lnp.setMarginStart((int) dp(ref, 8));
        strip.addView(line, lnp);
        inner.addView(strip, new android.widget.LinearLayout.LayoutParams(-1, -2));
        View btn = new View(act);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dp(ref, 100));
        bg.setColor(p[8]);
        btn.setBackground(bg);
        android.widget.LinearLayout.LayoutParams bp = new android.widget.LinearLayout.LayoutParams((int) dp(ref, 46), (int) dp(ref, 10));
        bp.topMargin = (int) dp(ref, 7);
        inner.addView(btn, bp);
        prev.addView(inner, new android.widget.FrameLayout.LayoutParams(-1, -2));
        card.addView(prev, new android.widget.LinearLayout.LayoutParams(-1, (int) dp(ref, 64)));

        android.widget.LinearLayout nameRow = new android.widget.LinearLayout(act);
        nameRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.TextView name = new android.widget.TextView(act);
        name.setText(Th.NAMES[idx]);
        name.setTextSize(13.5f);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setTextColor(sel ? Th.ACCENT : Th.TEXT);
        name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        nameRow.addView(name, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        if (sel) {
            android.widget.TextView tick = new android.widget.TextView(act);
            tick.setText("✓");
            tick.setTextSize(15f);
            tick.setTextColor(Th.ACCENT);
            nameRow.addView(tick);
        }
        android.widget.LinearLayout.LayoutParams nl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        nl.topMargin = (int) dp(ref, 8);
        nl.setMarginStart((int) dp(ref, 4));
        nl.setMarginEnd((int) dp(ref, 4));
        card.addView(nameRow, nl);

        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (Th.current == idx) return;
                Th.save(act, idx);
                statusText = null; statusDot = null;
                act.recreate();
            }
        });
        return card;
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
