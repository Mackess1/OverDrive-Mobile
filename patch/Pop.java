package com.overdrive.remote.alive;

import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.pages.AppSettingsPage;
import com.overdrive.remote.pages.AssistantPage;
import com.overdrive.remote.pages.ChargingPage;
import com.overdrive.remote.pages.MorePageKt;
import com.overdrive.remote.pages.TripsPage;
import com.overdrive.remote.ux.Page;

/**
 * The More button's pop-up, like the Mobile Monitor dashboard's navbar: the screen dims and
 * blurs, and a column of round glass shortcuts rises above the button, each with a label.
 * Tap outside (or Back) to close. "All features" opens the full More page.
 */
public final class Pop {
    /** Supports the developer through PayPal. */
    static final String DONATE_URL = "https://www.paypal.com/paypalme/Coxnificent";

    private Pop() {}

    static final int MORE_TAB = 4;
    static View overlay;

    /** Called once the bottom bar has its buttons: the last one (More) opens the pop-up. */
    static void install(View bar) {
        overlay = null;
        if (!(bar instanceof ViewGroup) || !(bar.getContext() instanceof MainActivity)) return;
        ViewGroup g = (ViewGroup) bar;
        if (g.getChildCount() <= MORE_TAB) return;
        final View more = g.getChildAt(MORE_TAB);
        final MainActivity m = (MainActivity) bar.getContext();
        more.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { v.performHapticFeedback(1); toggle(m, more); }
        });
    }

    interface Make { Page make(MainActivity m); }

    static final class Item {
        final String label, icon; final Make make;
        Item(String label, String icon, Make make) { this.label = label; this.icon = icon; this.make = make; }
    }

    static Item[] items() {
        return new Item[]{
            new Item("Live view", "ic_camera", null),
            new Item("Charging", "ic_bolt", new Make() { public Page make(MainActivity m) { return new ChargingPage(m); } }),
            new Item("Trips", "ux_route", new Make() { public Page make(MainActivity m) { return new TripsPage(m); } }),
            new Item("Find my car", "ic_pin", new Make() { public Page make(MainActivity m) { return new FindCarPage(m); } }),
            new Item("Sentry", "ux_shield", new Make() { public Page make(MainActivity m) { return MorePageKt.SentryPage(m); } }),
            new Item("Assistant", "ux_spark", new Make() { public Page make(MainActivity m) { return new AssistantPage(m); } }),
            new Item("Theme", "ux_palette", new Make() { public Page make(MainActivity m) { return new ThemePage(m); } }),
            new Item("Home style", "ux_widgets", new Make() { public Page make(MainActivity m) { return new StylePage(m); } }),
            new Item("App settings", "ux_settings", new Make() { public Page make(MainActivity m) { return new AppSettingsPage(m); } }),
            new Item("Donate", "ux_heart", null),
            new Item("All features", "ux_apps", null),
        };
    }

    static void toggle(MainActivity m, View anchor) {
        if (overlay != null) { dismiss(m, null); return; }
        show(m, anchor);
    }

    static int dp(View v, float x) { return (int) (x * v.getResources().getDisplayMetrics().density + 0.5f); }

    static View appRoot(MainActivity m) {
        ViewGroup content = (ViewGroup) m.findViewById(android.R.id.content);
        return content != null && content.getChildCount() > 0 ? content.getChildAt(0) : null;
    }

    static void show(final MainActivity m, View anchor) {
        final ViewGroup decor = (ViewGroup) m.getWindow().getDecorView();
        final FrameLayout ov = new FrameLayout(m);
        overlay = ov;
        boolean light = Th.light();
        ov.setBackgroundColor((Th.BG & 0x00FFFFFF) | (light ? 0x99000000 : 0x8C000000));
        ov.setClickable(true);
        ov.setFocusableInTouchMode(true);
        ov.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { dismiss(m, null); } });
        ov.setOnKeyListener(new View.OnKeyListener() {
            public boolean onKey(View v, int code, KeyEvent e) {
                if (code == KeyEvent.KEYCODE_BACK && e.getAction() == KeyEvent.ACTION_UP) { dismiss(m, null); return true; }
                return code == KeyEvent.KEYCODE_BACK;
            }
        });
        View root = appRoot(m);
        if (root != null && Build.VERSION.SDK_INT >= 31)
            root.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(dp(root, 6), dp(root, 6), android.graphics.Shader.TileMode.CLAMP));

        int[] loc = new int[2];
        anchor.getLocationInWindow(loc);
        int cx = loc[0] + anchor.getWidth() / 2;
        boolean rightSide = cx > decor.getWidth() / 2;
        int btn = dp(ov, 52);

        LinearLayout col = new LinearLayout(m);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        col.setGravity(rightSide ? Gravity.RIGHT : Gravity.LEFT);
        final Item[] its = items();
        final View[] rows = new View[its.length];
        for (int i = 0; i < its.length; i++) {
            final Item it = its[i];
            LinearLayout row = new LinearLayout(m);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView label = new TextView(m);
            label.setText(Tr.ts(it.label));
            label.setTextSize(13.5f);
            label.setTextColor(Th.TEXT);
            label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            label.setPadding(dp(ov, 12), dp(ov, 7), dp(ov, 12), dp(ov, 7));
            GradientDrawable lb = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Th.GLASS_TOP, Th.GLASS_BOTTOM});
            lb.setCornerRadius(dp(ov, 100));
            lb.setStroke(dp(ov, 1), Th.veil(0x26));
            label.setBackground(lb);
            label.setElevation(dp(ov, 4));
            FrameLayout circle = new FrameLayout(m);
            GradientDrawable cb = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Th.GLASS_TOP, Th.GLASS_BOTTOM});
            cb.setShape(GradientDrawable.OVAL);
            cb.setStroke(dp(ov, 1), (Th.ACCENT & 0x00FFFFFF) | 0x66000000);
            circle.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf((Th.ACCENT & 0x00FFFFFF) | 0x33000000), cb, null));
            circle.setElevation(dp(ov, 6));
            ImageView ic = new ImageView(m);
            int id = m.getResources().getIdentifier(it.icon, "drawable", m.getPackageName());
            if (id != 0) ic.setImageResource(id);
            ic.setImageTintList(ColorStateList.valueOf("Donate".equals(it.label) ? 0xFFFF5C7A : it.make == null && !"Live view".equals(it.label) ? Th.GOLD : Th.ACCENT));
            circle.addView(ic, new FrameLayout.LayoutParams(dp(ov, 24), dp(ov, 24), Gravity.CENTER));
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(btn, btn);
            if (rightSide) { ll.rightMargin = dp(ov, 10); row.addView(label, ll); row.addView(circle, cl); }
            else { ll.leftMargin = dp(ov, 10); row.addView(circle, cl); row.addView(label, ll); }
            View.OnClickListener go = new View.OnClickListener() {
                public void onClick(View v) { v.performHapticFeedback(1); dismiss(m, it); }
            };
            row.setOnClickListener(go);
            circle.setOnClickListener(go);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) rl.topMargin = dp(ov, 10);
            col.addView(row, rl);
            rows[i] = row;
        }
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | (rightSide ? Gravity.RIGHT : Gravity.LEFT));
        fl.bottomMargin = decor.getHeight() - loc[1] + dp(ov, 14);
        if (rightSide) fl.rightMargin = Math.max(dp(ov, 8), decor.getWidth() - (cx + btn / 2));
        else fl.leftMargin = Math.max(dp(ov, 8), cx - btn / 2);
        ov.addView(col, fl);
        decor.addView(ov, new ViewGroup.LayoutParams(-1, -1));
        ov.requestFocus();

        ov.setAlpha(0f);
        ov.animate().alpha(1f).setDuration(180).setInterpolator(new DecelerateInterpolator()).start();
        int n = rows.length;
        for (int i = 0; i < n; i++) {
            View r = rows[i];
            r.setAlpha(0f);
            r.setTranslationY(dp(ov, 18 + (n - i) * 4));
            r.setScaleX(0.7f); r.setScaleY(0.7f);
            r.animate().alpha(1f).translationY(0).scaleX(1f).scaleY(1f)
                .setStartDelay((n - 1 - i) * 28L).setDuration(300).setInterpolator(new OvershootInterpolator(1.4f)).start();
        }
    }

    static void dismiss(final MainActivity m, final Item chosen) {
        final View ov = overlay;
        overlay = null;
        if (ov == null) return;
        View root = appRoot(m);
        if (root != null && Build.VERSION.SDK_INT >= 31) root.setRenderEffect(null);
        ov.animate().alpha(0f).setDuration(chosen == null ? 150 : 110).withEndAction(new Runnable() {
            public void run() {
                if (ov.getParent() instanceof ViewGroup) ((ViewGroup) ov.getParent()).removeView(ov);
            }
        }).start();
        if (chosen == null) return;
        if ("Live view".equals(chosen.label)) { try { m.openLive(0); } catch (Throwable ignored) {} return; }
        if ("Donate".equals(chosen.label)) {
            try {
                m.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(DONATE_URL)));
            } catch (Throwable ignored) {}
            return;
        }
        try {
            m.selectTab(MORE_TAB);
            MainActivity.access$popToRoot(m);
            if (chosen.make != null) m.push(chosen.make.make(m));
        } catch (Throwable ignored) {}
    }
}
