package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.overdrive.remote.Prefs;
import com.overdrive.remote.api.Api;

import org.json.JSONObject;

/**
 * Updates for the OverDrive app on the car, through OverDrive's own update API — the same steps its web page uses:
 * /api/update/check → /api/update/preview → POST /api/update/install?confirm=true → poll /api/update/progress,
 * then wait for the car to come back on /status.
 */
public final class CarUpdate {
    private CarUpdate() {}
    static final Handler MAIN = new Handler(Looper.getMainLooper());
    static final long AUTO_EVERY = 12 * 60 * 60 * 1000L;
    static boolean busy;

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_carupdate", 0); }
    public static String carVersion(Context c) { return sp(c).getString("current", ""); }

    static Api api(Context c) { return new Api(new Prefs(c.getApplicationContext())); }

    interface Got { void got(JSONObject check, String error); }

    static void check(final Context c, final Got done) {
        new Thread(new Runnable() { public void run() {
            JSONObject r = null; String err = null;
            try {
                r = api(c).get("/api/update/check", 45000);
                if (r != null && r.has("currentVersion")) sp(c).edit().putString("current", r.optString("currentVersion")).apply();
                if (r != null && r.optBoolean("success", true) == false && !r.has("available")) err = r.optString("error", "unknown");
                else if (r != null && r.has("error") && !r.optBoolean("available")) err = r.optString("error");
            } catch (Throwable t) { err = friendly(t); }
            final JSONObject fr = r; final String fe = err;
            MAIN.post(new Runnable() { public void run() { done.got(fr, fe); } });
        } }).start();
    }

    static String friendly(Throwable t) {
        String m = t.getMessage() == null ? "" : t.getMessage();
        if (m.contains("HTTP 403")) return Tr.ts("OverDrive's security lock blocked this. Approve it on the car screen, or update from the car.");
        if (m.contains("HTTP 404")) return Tr.ts("This OverDrive version can't be updated from the phone. Update it on the car.");
        return Tr.ts("Couldn't reach the car.");
    }

    /** Settings button: check now and show the result. */
    public static void checkNow(final Activity a, final TextView status) {
        if (busy) return;
        if (status != null) status.setText(Tr.ts("Checking the car…"));
        check(a, new Got() { public void got(JSONObject r, String err) {
            if (a.isFinishing()) return;
            if (err != null) { if (status != null) status.setText(err); return; }
            String cur = r.optString("currentVersion", "");
            if (status != null) status.setText(Tr.ts("On the car") + ": OverDrive " + cur);
            if (r.has("catalogEndpoint")) {
                Dlg(a, Tr.ts("Alpha channel"), Tr.ts("Your car is on OverDrive's Alpha channel, where you pick a version from a list. Choose it on the car or on OverDrive's web page."), null, null);
            } else if (r.optBoolean("available")) {
                offer(a, r);
            } else {
                Dlg(a, Tr.ts("OverDrive is up to date"), "OverDrive " + cur, null, null);
            }
        } });
    }

    /** On app open, at most every 12 h: if the car has an update, offer it once per version. */
    public static void autoCheck(final Activity a) {
        final SharedPreferences p = sp(a);
        long now = System.currentTimeMillis();
        if (busy || now - p.getLong("lastAuto", 0) < AUTO_EVERY) return;
        p.edit().putLong("lastAuto", now).apply();
        check(a, new Got() { public void got(JSONObject r, String err) {
            if (err != null || r == null || !r.optBoolean("available") || a.isFinishing()) return;
            String v = r.optString("remoteVersion");
            if (v.equals(p.getString("offered", ""))) return;
            p.edit().putString("offered", v).apply();
            offer(a, r);
        } });
    }

    static void offer(final Activity a, final JSONObject check) {
        new Thread(new Runnable() { public void run() {
            JSONObject pv = null;
            try { pv = api(a).get("/api/update/preview", 30000); } catch (Throwable ignored) {}
            final JSONObject fp = pv;
            MAIN.post(new Runnable() { public void run() { if (!a.isFinishing()) showOffer(a, check, fp); } });
        } }).start();
    }

    static void showOffer(final Activity a, final JSONObject check, JSONObject pv) {
        final String cur = check.optString("currentVersion"), next = check.optString("remoteVersion");
        StringBuilder b = new StringBuilder();
        b.append("OverDrive ").append(cur).append("  →  ").append(next);
        String notes = check.optString("releaseNotes", "").trim();
        if (!notes.isEmpty()) b.append("\n\n").append(notes.length() > 900 ? notes.substring(0, 900) + "…" : notes);
        StringBuilder w = new StringBuilder();
        int down = pv == null ? 150 : pv.optInt("estimatedDowntimeSeconds", 150);
        w.append(Tr.ts("The car's OverDrive will restart and be offline for about")).append(" ").append(Math.max(1, Math.round(down / 60f))).append(" min.");
        if (pv != null && pv.optBoolean("tunnelUrlMayChange")) w.append("\n• ").append(Tr.ts("Your tunnel link may change. If the app can't connect afterwards, update the car address in Settings → Connection."));
        if (pv != null && pv.optBoolean("recommendInApp", false)) {
            String why = pv.optString("recommendInAppReason", "");
            w.append("\n• ").append(Tr.ts("OverDrive recommends updating from the car screen.")).append(why.isEmpty() ? "" : " " + why);
        }
        w.append("\n• ").append(Tr.ts("Don't turn the car off while it installs."));
        Dlg(a, Tr.ts("OverDrive update for your car"), b.toString() + "\n\n" + w, Tr.ts("Install on car"), new Runnable() {
            public void run() { install(a, cur, next); }
        });
    }

    // ------------------------------------------------------------ install + progress

    static void install(final Activity a, final String cur, final String next) {
        if (busy) return;
        busy = true;
        final Prog pg = new Prog(a, cur, next);
        new Thread(new Runnable() { public void run() {
            String err = null;
            try {
                JSONObject r = api(a).post("/api/update/install?confirm=true", new JSONObject(), 60000);
                if (r == null || !"scheduled".equals(r.optString("status"))) err = r == null ? Tr.ts("No answer from the car.") : r.optString("error", Tr.ts("The car didn't start the update."));
            } catch (Throwable t) { err = friendly(t); }
            if (err != null) { final String e = err; busy = false; MAIN.post(new Runnable() { public void run() { pg.fail(e); } }); return; }
            poll(a, pg);
        } }).start();
    }

    static void poll(Activity a, final Prog pg) {
        Api api = api(a);
        int fails = 0; boolean terminal = false;
        long start = System.currentTimeMillis();
        while (System.currentTimeMillis() - start < 20 * 60 * 1000L) {
            sleep(1500);
            try {
                final JSONObject p = api.get("/api/update/progress", 8000);
                fails = 0;
                final String phase = p.optString("phase");
                if ("idle".equals(phase)) continue;
                if ("stopping_daemons".equals(phase) || "installing".equals(phase)) terminal = true;
                MAIN.post(new Runnable() { public void run() { pg.show(p); } });
                if ("error".equals(phase)) {
                    busy = false;
                    final String e = p.optString("error", p.optString("message", "unknown"));
                    MAIN.post(new Runnable() { public void run() { pg.fail(e); } });
                    return;
                }
            } catch (Throwable t) {
                fails++;
                if ((fails >= 2 && terminal) || fails >= 4) break;
            }
        }
        // The car's OverDrive restarts mid-install: wait for it to answer again (up to 5 min).
        MAIN.post(new Runnable() { public void run() { pg.waiting(); } });
        for (int i = 0; i < 60; i++) {
            sleep(5000);
            try {
                JSONObject s = api.status();
                if (s == null) continue;
                String err = null;
                try { JSONObject p = api.get("/api/update/progress", 8000); if ("error".equals(p.optString("phase"))) err = p.optString("error", p.optString("message")); } catch (Throwable ignored) {}
                final String fe = err, nv = s.optString("appVersion", "");
                busy = false;
                if (nv.length() > 0) sp(pg.a).edit().putString("current", nv).apply();
                MAIN.post(new Runnable() { public void run() { if (fe != null) pg.fail(fe); else pg.done(nv); } });
                return;
            } catch (Throwable ignored) {}
        }
        busy = false;
        MAIN.post(new Runnable() { public void run() { pg.fail(Tr.ts("The car hasn't come back yet. Check it in a few minutes; the update may still be finishing.")); } });
    }

    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException ignored) {} }

    /** The progress card. */
    static final class Prog {
        final Activity a; final Dialog d; final TextView phase, msg; final ProgressBar bar; final TextView btn;
        Prog(final Activity a, String cur, String next) {
            this.a = a;
            float dp = a.getResources().getDisplayMetrics().density;
            d = new Dialog(a);
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            d.setCancelable(false);
            LinearLayout col = card(a);
            col.addView(Donate.text(a, Tr.ts("Updating OverDrive on your car"), 20f, Th.TEXT, true));
            col.addView(Donate.text(a, "\u200e" + cur + "  →  " + next, 13f, Th.MUTED2, false));
            phase = Donate.text(a, Tr.ts("Starting…"), 15f, Th.TEXT, false);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = (int) (18 * dp);
            col.addView(phase, l);
            bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
            bar.setIndeterminate(true);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Th.ACCENT));
            bar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Th.ACCENT));
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2); bl.topMargin = (int) (10 * dp);
            col.addView(bar, bl);
            msg = Donate.text(a, Tr.ts("You can leave this screen; the update carries on in the car."), 12f, Th.MUTED2, false);
            LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-1, -2); ml.topMargin = (int) (8 * dp);
            col.addView(msg, ml);
            btn = pill(a, Tr.ts("Hide"), false);
            LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(-1, -2); kl.topMargin = (int) (18 * dp);
            col.addView(btn, kl);
            btn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { try { d.dismiss(); } catch (Throwable ignored) {} } });
            CarUpdate.show(a, d, col);
        }
        void show(JSONObject p) {
            String ph = p.optString("phase");
            String label = "downloading".equals(ph) ? "Downloading" : "verifying".equals(ph) ? "Checking the download"
                : "stopping_daemons".equals(ph) ? "Stopping OverDrive" : "installing".equals(ph) ? "Installing" : "queued".equals(ph) ? "Waiting to start" : ph;
            phase.setText(Tr.ts(label));
            int pct = p.optInt("percent", -1);
            if ("downloading".equals(ph) && pct >= 0) { bar.setIndeterminate(false); bar.setProgress(pct); phase.append("  " + pct + "%"); }
            else bar.setIndeterminate(true);
        }
        void waiting() { phase.setText(Tr.ts("Waiting for the car to restart…")); bar.setIndeterminate(true); }
        void done(String v) {
            phase.setText(Tr.ts("OverDrive updated") + (v.isEmpty() ? "" : " · " + v));
            bar.setIndeterminate(false); bar.setProgress(100);
            msg.setText("");
            btn.setText(Tr.ts("Done"));
            if (!d.isShowing() && !a.isFinishing()) android.widget.Toast.makeText(a, Tr.ts("OverDrive updated on your car"), android.widget.Toast.LENGTH_LONG).show();
        }
        void fail(String e) {
            phase.setText(Tr.ts("The update didn't finish"));
            bar.setIndeterminate(false); bar.setProgress(0);
            msg.setText(e);
            btn.setText(Tr.ts("Close"));
            if (!d.isShowing() && !a.isFinishing()) try { d.show(); } catch (Throwable ignored) {}
        }
    }

    // ------------------------------------------------------------ small UI helpers

    static LinearLayout card(Activity a) {
        float dp = a.getResources().getDisplayMetrics().density;
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding((int) (24 * dp), (int) (24 * dp), (int) (24 * dp), (int) (16 * dp));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Th.SURFACE);
        bg.setCornerRadius(28 * dp);
        col.setBackground(bg);
        return col;
    }

    static TextView pill(Activity a, String s, boolean filled) {
        float dp = a.getResources().getDisplayMetrics().density;
        TextView t = Donate.text(a, s, 15.5f, filled ? Th.ON_ACCENT : Th.ACCENT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, (int) (13 * dp), 0, (int) (13 * dp));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(100 * dp);
        if (filled) g.setColor(Th.ACCENT); else g.setStroke((int) dp, Th.veil(0x33));
        t.setBackground(g);
        return t;
    }

    static void show(Activity a, Dialog d, View content) {
        ScrollView sv = new ScrollView(a);
        sv.addView(content);
        d.setContentView(sv);
        Window w = d.getWindow();
        if (w != null) {
            float dp = a.getResources().getDisplayMetrics().density;
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(Math.min(a.getResources().getDisplayMetrics().widthPixels - (int) (32 * dp), (int) (440 * dp)), -2);
        }
        try { d.show(); } catch (Throwable ignored) {}
    }

    /** A message with an optional action button. */
    static void Dlg(final Activity a, String title, String body, String action, final Runnable go) {
        float dp = a.getResources().getDisplayMetrics().density;
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout col = card(a);
        col.addView(Donate.text(a, title, 20f, Th.TEXT, true));
        TextView bt = Donate.text(a, body, 14f, Th.MUTED2, false);
        bt.setLineSpacing(0, 1.15f);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = (int) (10 * dp);
        col.addView(bt, l);
        if (action != null) {
            TextView ok = pill(a, action, true);
            LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, -2); ol.topMargin = (int) (20 * dp);
            col.addView(ok, ol);
            ok.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { d.dismiss(); go.run(); } });
        }
        TextView no = Donate.text(a, Tr.ts(action != null ? "Not now" : "OK"), 15f, Th.MUTED2, true);
        no.setGravity(Gravity.CENTER);
        no.setPadding(0, (int) (14 * dp), 0, (int) (4 * dp));
        no.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { d.dismiss(); } });
        col.addView(no, new LinearLayout.LayoutParams(-1, -2));
        show(a, d, col);
    }
}
