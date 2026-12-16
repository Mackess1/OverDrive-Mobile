package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Explains what donations are for before anything opens. Nothing is required. */
public final class Donate {
    private Donate() {}
    static final int PINK = 0xFFFF5C7A;

    public static void show(final Activity a) {
        if (a == null || a.isFinishing()) return;
        final float d = a.getResources().getDisplayMetrics().density;
        final Dialog dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding((int) (24 * d), (int) (28 * d), (int) (24 * d), (int) (16 * d));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Th.SURFACE);
        bg.setCornerRadius(28 * d);
        col.setBackground(bg);

        ImageView heart = new ImageView(a);
        int res = a.getResources().getIdentifier("ux_heart", "drawable", a.getPackageName());
        if (res != 0) heart.setImageResource(res);
        heart.setColorFilter(PINK);
        int pad = (int) (14 * d);
        heart.setPadding(pad, pad, pad, pad);
        GradientDrawable hb = new GradientDrawable();
        hb.setShape(GradientDrawable.OVAL);
        hb.setColor((PINK & 0x00FFFFFF) | 0x22000000);
        heart.setBackground(hb);
        col.addView(heart, new LinearLayout.LayoutParams((int) (60 * d), (int) (60 * d)));

        TextView title = text(a, Tr.ts("Support Overdrive Mobile"), 22f, Th.TEXT, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
        tl.topMargin = (int) (14 * d);
        col.addView(title, tl);

        TextView body = text(a, Tr.ts("Overdrive Mobile is free, with no ads and no tracking. Donations are only used to maintain the app and keep upgrading it: new features, fixes and support for more cars."), 14f, Th.MUTED2, false);
        body.setGravity(Gravity.CENTER);
        body.setLineSpacing(0, 1.2f);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = (int) (10 * d);
        col.addView(body, bl);

        TextView small = text(a, Tr.ts("A small amount goes a long way, but it's never required. Every feature stays free either way."), 14f, Th.TEXT, false);
        small.setGravity(Gravity.CENTER);
        small.setLineSpacing(0, 1.2f);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = (int) (12 * d);
        col.addView(small, sl);

        TextView go = text(a, Tr.ts("Donate with PayPal"), 16f, 0xFFFFFFFF, true);
        go.setGravity(Gravity.CENTER);
        GradientDrawable gb = new GradientDrawable();
        gb.setColor(PINK);
        gb.setCornerRadius(100 * d);
        go.setBackground(gb);
        go.setPadding(0, (int) (14 * d), 0, (int) (14 * d));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, -2);
        gl.topMargin = (int) (22 * d);
        col.addView(go, gl);
        go.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            dlg.dismiss();
            try {
                a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(Pop.DONATE_URL)));
            } catch (Throwable ignored) {}
        } });

        TextView later = text(a, Tr.ts("Maybe later"), 15f, Th.MUTED2, true);
        later.setGravity(Gravity.CENTER);
        later.setPadding(0, (int) (14 * d), 0, (int) (6 * d));
        col.addView(later, new LinearLayout.LayoutParams(-1, -2));
        later.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { dlg.dismiss(); } });

        dlg.setContentView(col);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            int wd = Math.min(a.getResources().getDisplayMetrics().widthPixels - (int) (32 * d), (int) (420 * d));
            w.setLayout(wd, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    static TextView text(Activity a, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }
}
