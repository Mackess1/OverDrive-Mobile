package com.overdrive.remote.alive;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.Prefs;
import com.overdrive.remote.api.Api;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;

/** The 4.0 look: rounded cards with a thin border, pill buttons and quiet labels, in the chosen theme's colours. */
final class OdKit {
    private OdKit() {}

    static final Handler MAIN = new Handler(Looper.getMainLooper());

    static Typeface font(boolean b) { return Typeface.create(b ? "sans-serif" : "sans-serif-medium", b ? Typeface.BOLD : Typeface.NORMAL); }

    static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }

    static int alpha(int c, int a) { return (c & 0x00FFFFFF) | (a << 24); }

    /** Red that reads on every theme: warm on dark, deeper on light. */
    static int red() { return Th.light() ? 0xFFC0392B : 0xFFFF8A7E; }

    static GradientDrawable box(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    static GradientDrawable outline(Context c, int color, int line, float radius) {
        GradientDrawable g = box(c, color, radius);
        g.setStroke(Math.max(1, dp(c, 1)), line);
        return g;
    }

    static TextView num(Context c, String s, float sp, int color) {
        TextView t = body(c, s, sp, color);
        t.setTypeface(font(true));
        t.setIncludeFontPadding(false);
        return t;
    }

    static TextView cap(Context c, String s) { return cap(c, s, Th.SUB); }

    static TextView cap(Context c, String s, int color) { return body(c, s == null ? "" : s, 12, color); }

    static TextView body(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    static TextView title(Context c, String s) {
        TextView t = num(c, s, 26, Th.TEXT);
        t.setPadding(0, dp(c, 2), 0, 0);
        return t;
    }

    static LinearLayout panel(Context c, int padDp) {
        LinearLayout l = col(c);
        l.setBackground(outline(c, Th.CARD, Th.STROKE, 20));
        int p = dp(c, padDp);
        l.setPadding(p, p, p, p);
        return l;
    }

    static LinearLayout col(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }

    static LinearLayout row(Context c) { LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); return l; }

    static LinearLayout.LayoutParams lpTop(Context c, int w, int h, float topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h); p.topMargin = dp(c, topDp); return p;
    }

    static LinearLayout.LayoutParams weight(Context c, float startDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f); p.setMarginStart(dp(c, startDp)); return p;
    }

    /** A pill button: filled (primary) or outlined. */
    static TextView button(Context c, String label, boolean primary, View.OnClickListener l) {
        TextView b = body(c, label, 14, primary ? Th.ON_ACCENT : Th.TEXT);
        b.setTypeface(font(false));
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 48));
        b.setPadding(dp(c, 18), dp(c, 6), dp(c, 18), dp(c, 6));
        b.setBackground(primary ? box(c, Th.ACCENT, 99) : outline(c, 0, Th.STROKE, 99));
        b.setFocusable(true);
        if (l != null) b.setOnClickListener(l);
        return b;
    }

    static TextView tint(TextView b, int color) {
        b.setTextColor(color);
        b.setBackground(outline(b.getContext(), 0, alpha(color, 0x88), 99));
        return b;
    }

    /** A small status pill. */
    static TextView tag(Context c, String s, int fg, int bg) {
        TextView t = body(c, s, 12, fg);
        t.setTypeface(font(false));
        t.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5));
        t.setBackground(box(c, bg, 99));
        return t;
    }

    /** Two buttons side by side, equal width. */
    static LinearLayout pair(Context c, View a, View b) {
        LinearLayout r = row(c);
        r.addView(a, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(b, weight(c, 10));
        return r;
    }

    /** A label with its value at the end of the line; returns the value's view. */
    static TextView line(Context c, LinearLayout to, String label, String value) {
        LinearLayout r = row(c);
        r.setMinimumHeight(dp(c, 38));
        r.addView(body(c, label, 13, Th.SUB), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = num(c, value, 14, Th.TEXT);
        r.addView(v);
        to.addView(r);
        return v;
    }

    /** A card with a label over a value; returns the value's view. */
    static TextView tile(Context c, LinearLayout row, String label, String value, float start) {
        LinearLayout p = panel(c, 14);
        p.addView(cap(c, label));
        TextView v = num(c, value, 19, Th.TEXT);
        p.addView(v, lpTop(c, -2, -2, 5));
        row.addView(p, start == 0 ? new LinearLayout.LayoutParams(0, -2, 1f) : weight(c, start));
        return v;
    }

    /** A rounded level bar. */
    static final class Rev extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float value;
        int color = Th.ACCENT, track = Th.veil(0x22);
        Rev(Context c, float value) { super(c); this.value = value; }
        void set(float v) { value = v; invalidate(); }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), dp(getContext(), 8)); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), f = Math.max(0, Math.min(1, value));
            p.setColor(track); c.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            if (Tr.rtl()) c.scale(-1, 1, w / 2, 0);
            if (f > 0) { p.setColor(color); c.drawRoundRect(0, 0, Math.max(h, w * f), h, h / 2, h / 2, p); }
        }
    }

    /** A circular gauge with a number in the middle. */
    static final class Ring extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float value;
        String text = "–";
        Ring(Context c) { super(c); }
        void set(float v, String s) { value = v; text = s; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, r = Math.min(getWidth(), getHeight()) / 2f - 5 * d, x = getWidth() / 2f, y = getHeight() / 2f;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(8 * d); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(Th.veil(0x22)); c.drawCircle(x, y, r, p);
            p.setColor(Th.ACCENT); if (value > 0) c.drawArc(x - r, y - r, x + r, y + r, -90, 360 * Math.min(1, value), false, p);
            p.setStyle(Paint.Style.FILL); p.setColor(Th.TEXT); p.setTypeface(font(true)); p.setTextSize(r * 0.62f); p.setTextAlign(Paint.Align.CENTER);
            c.drawText(text, x, y + r * 0.22f, p);
        }
    }

    /** The car from above, as a rounded shape with its windscreens. */
    static void carTop(Canvas c, Paint p, float cx, float cy, float w, float h, int color) {
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        c.drawRoundRect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, w * 0.38f, w * 0.38f, p);
        p.setColor(Th.light() ? 0xFFFFFFFF : alpha(Th.BG, 0xFF));
        c.drawRoundRect(cx - w * 0.37f, cy - h * 0.31f, cx + w * 0.37f, cy - h * 0.11f, w * 0.15f, w * 0.15f, p);
        c.drawRoundRect(cx - w * 0.33f, cy + h * 0.2f, cx + w * 0.33f, cy + h * 0.36f, w * 0.13f, w * 0.13f, p);
    }

    // ------------------------------------------------------------ data

    static Api api(Context c) { return new Api(new Prefs(c.getApplicationContext())); }

    interface Got { void got(JSONObject j); }

    /** GET in the background, answer on the main thread (null on any failure). */
    static void get(final Context c, final String path, final int timeoutMs, final Got g) {
        new Thread(() -> {
            JSONObject r = null;
            try { r = api(c).get(path, timeoutMs); } catch (Throwable ignored) { /* null says it failed */ }
            final JSONObject fr = r;
            MAIN.post(() -> { try { g.got(fr); } catch (RuntimeException ignored) { /* a page that is already gone */ } });
        }, "od-get").start();
    }

    // ------------------------------------------------------------ sharing

    interface Writer { void write(OutputStream o) throws IOException; }

    /** Saves a file in Downloads/OverDrive and opens the share sheet. */
    static void share(final MainActivity a, final String name, final String mime, final Writer w) {
        Tr.makeText(a, "Getting it ready…", 0).show();
        new Thread(() -> {
            Uri u = null;
            String err = null;
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                    v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                    v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/OverDrive");
                    u = a.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                    if (u == null) throw new IOException("no file");
                    try (OutputStream o = a.getContentResolver().openOutputStream(u)) { w.write(o); }
                } else {
                    // shortcut: Android 8 and 9 keep it in the app's folder without a share sheet; add a FileProvider if anyone on them asks
                    try (OutputStream o = new java.io.FileOutputStream(new File(a.getExternalFilesDir(null), name))) { w.write(o); }
                }
            } catch (IOException | RuntimeException e) {
                err = e.getMessage() == null ? "Failed" : e.getMessage();
                if (u != null) try { a.getContentResolver().delete(u, null, null); } catch (RuntimeException ignored) { /* half-written file stays */ }
            }
            final Uri fu = u;
            final String fe = err;
            MAIN.post(() -> {
                if (fe != null) { Tr.makeText(a, "Couldn't get the file from the car", 1).show(); return; }
                if (fu == null) { Tr.makeText(a, "Saved in the app's folder", 1).show(); return; }
                Intent i = new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, fu).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                i.setClipData(android.content.ClipData.newRawUri(name, fu));
                try { a.startActivity(Intent.createChooser(i, Tr.ts("Share"))); } catch (RuntimeException e) { Tr.makeText(a, "Saved to Downloads/OverDrive", 1).show(); }
            });
        }, "od-share").start();
    }

    static final String[][] PERIOD = {{"30", "Last 30 days"}, {"90", "Last 90 days"}, {"365", "Last year"}, {"36500", "Everything"}};

    /** Asks for a period, then shares the car's own CSV of it. path ends with "days=". */
    static void csv(final MainActivity a, final String name, final String path) {
        CarPage.choose(a, "Export as a spreadsheet", PERIOD, "", days -> share(a, name + ".csv", "text/csv", o -> {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            download(a, path + days, b);
            if (b.size() == 0 || b.toByteArray()[0] == '{') throw new IOException("not a CSV"); // an older OverDrive answers with JSON
            b.writeTo(o);
        }));
    }

    /** Saves a file from the car to Downloads/OverDrive. Android does the download, so it goes on with the app closed. */
    static void save(Context any, final String path, String as) {
        final Context c = any.getApplicationContext();
        final String name = as.replaceAll("[^A-Za-z0-9._-]", "_");
        new Thread(() -> {
            boolean ok = false;
            try {
                Api api = api(c);
                try { api.get("/api/recordings/stats", 10000); } catch (Exception ignored) { /* only finds which address answers */ }
                android.app.DownloadManager.Request r = new android.app.DownloadManager.Request(Uri.parse(api.currentBase() + path));
                for (Map.Entry<String, String> e : api.authHeaders().entrySet()) r.addRequestHeader(e.getKey(), e.getValue());
                r.setTitle(name).setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "OverDrive/" + name);
                ((android.app.DownloadManager) c.getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(r);
                ok = true;
            } catch (RuntimeException ignored) { /* said below */ }
            final String say = ok ? "Saving to Downloads/OverDrive" : "Couldn't start the download";
            MAIN.post(() -> Tr.makeText(c, say, 1).show());
        }, "od-save").start();
    }

    /** Copies a file from the car, signed in. */
    static void download(Context c, String path, OutputStream o) throws IOException {
        Api api = api(c);
        try { api.get("/api/recordings/stats", 10000); } catch (Exception ignored) { /* only finds which address answers */ }
        HttpURLConnection h = open(api, "GET", path);
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            java.io.InputStream in = h.getInputStream();
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
        } finally { h.disconnect(); }
    }

    static HttpURLConnection open(Api api, String method, String path) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(api.currentBase() + path).openConnection();
        h.setRequestMethod(method);
        h.setConnectTimeout(8000);
        h.setReadTimeout(30000);
        for (Map.Entry<String, String> e : api.authHeaders().entrySet()) h.setRequestProperty(e.getKey(), e.getValue());
        return h;
    }

    // ------------------------------------------------------------ text

    static String fmt1(double v) { return String.format(java.util.Locale.getDefault(), "%.1f", v); }

    static String fmt0(double v) { return String.format(java.util.Locale.getDefault(), "%.0f", v); }

    static boolean finite(double v) { return !Double.isNaN(v) && !Double.isInfinite(v); }

    static double optD(JSONObject o, String... keys) {
        for (String k : keys) if (o != null && o.has(k) && !o.isNull(k)) return o.optDouble(k, Double.NaN);
        return Double.NaN;
    }

    static String human(String id) {
        if (id == null || id.isEmpty()) return "";
        String s = id.replace('_', ' ').replace('-', ' ').replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase(java.util.Locale.ROOT).trim();
        return s.isEmpty() ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
