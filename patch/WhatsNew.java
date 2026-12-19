package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Shown once after updating to a new major version. */
public final class WhatsNew {
    private WhatsNew() {}
    static final int CODE = 32;

    public static void maybeShow(final Activity a) {
        try {
            android.content.SharedPreferences p = a.getSharedPreferences("od_update", 0);
            if (p.getInt("whatsNewSeen", 0) >= CODE) return;
            p.edit().putInt("whatsNewSeen", CODE).apply();
            a.getWindow().getDecorView().postDelayed(new Runnable() { public void run() { show(a); } }, 600);
        } catch (Throwable ignored) {}
    }

    static final String[][] ITEMS = {
        {"ic_temp", "Units", "Choose bar, psi or kPa, °C or °F, and km or miles in Settings → Units."},
        {"ic_climate", "Scheduled climate", "Pick days and a time, and the car warms or cools itself before you leave."},
        {"ic_car", "Car in your notifications", "An optional live card with battery, range and lock state, with Lock and Climate buttons."},
        {"ic_lock", "Quick Settings tiles and shortcuts", "Lock, Climate and Find from the pull-down panel or by long-pressing the app icon."},
        {"ux_warn", "Left unlocked or window open", "A reminder with a Lock button when the parked car stays open."},
    };

    public static void show(final Activity a) {
        if (a.isFinishing()) return;
        final float d = a.getResources().getDisplayMetrics().density;
        final Dialog dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding((int) (24 * d), (int) (26 * d), (int) (24 * d), (int) (18 * d));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Th.SURFACE);
        bg.setCornerRadius(28 * d);
        col.setBackground(bg);

        TextView badge = new TextView(a);
        badge.setText("3.0");
        badge.setTextSize(13f);
        badge.setTextColor(Th.ON_ACCENT);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        GradientDrawable bb = new GradientDrawable();
        bb.setColor(Th.ACCENT);
        bb.setCornerRadius(100 * d);
        badge.setBackground(bb);
        badge.setPadding((int) (12 * d), (int) (4 * d), (int) (12 * d), (int) (4 * d));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2);
        col.addView(badge, bl);

        TextView title = new TextView(a);
        title.setText(Tr.ts("What's new"));
        title.setTextSize(26f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(Th.TEXT);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
        tl.topMargin = (int) (12 * d);
        tl.bottomMargin = (int) (8 * d);
        col.addView(title, tl);

        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        for (String[] it : ITEMS) {
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, (int) (10 * d), 0, (int) (10 * d));
            android.widget.ImageView ic = new android.widget.ImageView(a);
            int res = a.getResources().getIdentifier(it[0], "drawable", a.getPackageName());
            if (res != 0) ic.setImageResource(res);
            ic.setColorFilter(Th.ACCENT);
            ic.setPadding((int) (9 * d), (int) (9 * d), (int) (9 * d), (int) (9 * d));
            GradientDrawable ib = new GradientDrawable();
            ib.setShape(GradientDrawable.OVAL);
            ib.setColor(Th.veil(0x14));
            ic.setBackground(ib);
            row.addView(ic, new LinearLayout.LayoutParams((int) (40 * d), (int) (40 * d)));
            LinearLayout txt = new LinearLayout(a);
            txt.setOrientation(LinearLayout.VERTICAL);
            TextView h = new TextView(a);
            h.setText(Tr.ts(it[1]));
            h.setTextSize(15f);
            h.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            h.setTextColor(Th.TEXT);
            txt.addView(h);
            TextView b = new TextView(a);
            b.setText(Tr.ts(it[2]));
            b.setTextSize(13f);
            b.setTextColor(Th.MUTED2);
            txt.addView(b);
            LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(0, -2, 1f);
            xl.leftMargin = (int) (14 * d);
            row.addView(txt, xl);
            list.addView(row);
        }
        ScrollView sv = new ScrollView(a);
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView ok = new TextView(a);
        ok.setText(Tr.ts("Got it"));
        ok.setTextSize(16f);
        ok.setGravity(Gravity.CENTER);
        ok.setTextColor(Th.ON_ACCENT);
        ok.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        GradientDrawable ob = new GradientDrawable();
        ob.setColor(Th.ACCENT);
        ob.setCornerRadius(100 * d);
        ok.setBackground(ob);
        ok.setPadding(0, (int) (14 * d), 0, (int) (14 * d));
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, -2);
        ol.topMargin = (int) (16 * d);
        col.addView(ok, ol);
        ok.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { dlg.dismiss(); } });

        dlg.setContentView(col);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            int wd = Math.min(a.getResources().getDisplayMetrics().widthPixels - (int) (32 * d), (int) (440 * d));
            int ht = Math.min(a.getResources().getDisplayMetrics().heightPixels - (int) (120 * d), (int) (620 * d));
            w.setLayout(wd, ViewGroup.LayoutParams.WRAP_CONTENT);
            col.setMinimumHeight(0);
            col.setLayoutParams(new android.widget.FrameLayout.LayoutParams(wd, ht));
        }
        dlg.show();
    }
}
