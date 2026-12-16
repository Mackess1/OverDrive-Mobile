package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Feedback: report a bug, suggest a feature or send another idea. Fills in a GitHub issue form on the
 * app's repo (pictures are added there). App version, Android version, phone and car model are included;
 * the car's address and access code never are.
 */
public final class Feedback {
    private Feedback() {}
    static final String REPO = "https://github.com/Mackess1/OverDrive-Mobile";
    static final String[] TYPES = { "Bug", "Feature idea", "Other" };
    static final String[] TEMPLATES = { "bug.yml", "feature.yml", "other.yml" };
    static final String[] HINTS = {
        "What happened, and what did you expect? Steps to make it happen again help a lot.",
        "What would you like the app to do? How would you use it?",
        "Anything else: a question, an idea or a thank-you."
    };

    public static void show(final Activity a) {
        if (a == null || a.isFinishing()) return;
        final float d = a.getResources().getDisplayMetrics().density;
        final Dialog dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final int[] type = { 0 };

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding((int) (22 * d), (int) (24 * d), (int) (22 * d), (int) (14 * d));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Th.SURFACE);
        bg.setCornerRadius(28 * d);
        col.setBackground(bg);

        col.addView(Donate.text(a, Tr.ts("Send feedback"), 22f, Th.TEXT, true));
        TextView sub = Donate.text(a, Tr.ts("Report a bug or suggest a feature. It goes to the app's GitHub page, where you can also add pictures."), 13f, Th.MUTED2, false);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = (int) (6 * d);
        col.addView(sub, sl);

        final LinearLayout pills = new LinearLayout(a);
        LinearLayout.LayoutParams pl0 = new LinearLayout.LayoutParams(-1, -2);
        pl0.topMargin = (int) (16 * d);
        col.addView(pills, pl0);
        final TextView[] pv = new TextView[TYPES.length];
        final EditText title = field(a, d, Tr.ts("Short title"), false);
        final EditText body = field(a, d, Tr.ts(HINTS[0]), true);
        final Runnable paint = new Runnable() { public void run() {
            for (int i = 0; i < pv.length; i++) {
                boolean on = i == type[0];
                GradientDrawable g = new GradientDrawable();
                g.setCornerRadius(100 * d);
                g.setColor(on ? Th.ACCENT : Th.veil(0x0C));
                g.setStroke((int) d, on ? Th.ACCENT : Th.veil(0x22));
                pv[i].setBackground(g);
                pv[i].setTextColor(on ? Th.ON_ACCENT : Th.TEXT);
            }
            body.setHint(Tr.ts(HINTS[type[0]]));
        } };
        for (int i = 0; i < TYPES.length; i++) {
            final int k = i;
            TextView p = Donate.text(a, Tr.ts(TYPES[i]), 14f, Th.TEXT, true);
            p.setGravity(Gravity.CENTER);
            p.setPadding(0, (int) (10 * d), 0, (int) (10 * d));
            p.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { v.performHapticFeedback(1); type[0] = k; paint.run(); } });
            pv[i] = p;
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) l.leftMargin = (int) (8 * d);
            pills.addView(p, l);
        }

        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-1, -2);
        fl.topMargin = (int) (14 * d);
        col.addView(title, fl);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = (int) (10 * d);
        col.addView(body, bl);

        final String info = info(a);
        TextView inc = Donate.text(a, Tr.ts("Included") + ": " + info.replace("\n", " · "), 12f, Th.MUTED2, false);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-1, -2);
        il.topMargin = (int) (10 * d);
        col.addView(inc, il);
        TextView pics = Donate.text(a, Tr.ts("You can add pictures or screenshots on the next page. You'll need a free GitHub account to send it."), 12f, Th.MUTED2, false);
        LinearLayout.LayoutParams pil = new LinearLayout.LayoutParams(-1, -2);
        pil.topMargin = (int) (4 * d);
        col.addView(pics, pil);

        TextView go = Donate.text(a, Tr.ts("Continue on GitHub"), 16f, Th.ON_ACCENT, true);
        go.setGravity(Gravity.CENTER);
        GradientDrawable gb = new GradientDrawable();
        gb.setColor(Th.ACCENT);
        gb.setCornerRadius(100 * d);
        go.setBackground(gb);
        go.setPadding(0, (int) (14 * d), 0, (int) (14 * d));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, -2);
        gl.topMargin = (int) (18 * d);
        col.addView(go, gl);
        go.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            String t = title.getText().toString().trim(), b = body.getText().toString().trim();
            if (t.isEmpty() && b.isEmpty()) { title.setError(Tr.ts("Add a title or some details")); return; }
            if (t.isEmpty()) t = b.length() > 60 ? b.substring(0, 60) + "…" : b;
            Uri u = Uri.parse(REPO + "/issues/new").buildUpon()
                .appendQueryParameter("template", TEMPLATES[type[0]])
                .appendQueryParameter("title", t)
                .appendQueryParameter("details", b)
                .appendQueryParameter("device", info)
                .build();
            dlg.dismiss();
            try { a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, u)); } catch (Throwable ignored) {}
        } });
        TextView cancel = Donate.text(a, Tr.ts("Cancel"), 15f, Th.MUTED2, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, (int) (14 * d), 0, (int) (4 * d));
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { dlg.dismiss(); } });
        col.addView(cancel, new LinearLayout.LayoutParams(-1, -2));
        paint.run();

        ScrollView sv = new ScrollView(a);
        sv.addView(col);
        dlg.setContentView(sv);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            int wd = Math.min(a.getResources().getDisplayMetrics().widthPixels - (int) (24 * d), (int) (440 * d));
            w.setLayout(wd, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dlg.show();
    }

    static EditText field(Activity a, float d, String hint, boolean multi) {
        EditText e = new EditText(a);
        e.setHint(hint);
        e.setTextSize(15f);
        e.setTextColor(Th.TEXT);
        e.setHintTextColor(Th.MUTED2);
        e.setPadding((int) (14 * d), (int) (12 * d), (int) (14 * d), (int) (12 * d));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(16 * d);
        g.setColor(Th.veil(0x0A));
        g.setStroke((int) d, Th.veil(0x22));
        e.setBackground(g);
        if (multi) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMinLines(4);
            e.setMaxLines(8);
            e.setGravity(Gravity.TOP | Gravity.START);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setSingleLine(true);
        }
        return e;
    }

    /** App version, Android version, phone and car model. Never the car's address or access code. */
    static String info(Activity a) {
        String car = null;
        try { car = new com.overdrive.remote.Prefs(a).getVehicleModel(); } catch (Throwable ignored) {}
        return "Overdrive Mobile " + Up.installedName(a) + " (" + Up.installedCode(a) + ")\n"
            + "Android " + Build.VERSION.RELEASE + "\n"
            + Build.MANUFACTURER + " " + Build.MODEL
            + (car != null && !car.isEmpty() ? "\n" + car : "");
    }
}
