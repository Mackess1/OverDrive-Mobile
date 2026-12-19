package com.overdrive.remote.alive;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * OpenStreetMap tiles (cached, darkened on dark themes) fitted around tracks. A track is a list of
 * lat/lng points with one colour per point (speed colours), plus an optional cursor and car mark.
 */
final class OdMap extends View {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final Paint tp = new Paint(Paint.FILTER_BITMAP_FLAG);
    final Map<String, Bitmap> tiles = new HashMap<String, Bitmap>();
    final Set<String> loading = new HashSet<String>();
    final Map<String, Long> failed = new HashMap<String, Long>();
    final List<double[]> pts = new ArrayList<double[]>();   // lat, lng
    final List<Integer> cols = new ArrayList<Integer>();
    final List<Integer> breaks = new ArrayList<Integer>();  // index where a new track starts
    double carLat = Double.NaN, carLng, curLat = Double.NaN, curLng;
    float topPad, bottomPad;

    OdMap(Context c) {
        super(c);
        if (!Th.light()) {
            ColorMatrix inv = new ColorMatrix(new float[]{-1, 0, 0, 0, 255, 0, -1, 0, 0, 255, 0, 0, -1, 0, 255, 0, 0, 0, 1, 0});
            ColorMatrix sat = new ColorMatrix(); sat.setSaturation(0.2f);
            ColorMatrix dim = new ColorMatrix(); dim.setScale(0.55f, 0.66f, 0.72f, 1f);
            inv.postConcat(sat); inv.postConcat(dim);
            tp.setColorFilter(new ColorMatrixColorFilter(inv));
        }
    }

    void clear() { pts.clear(); cols.clear(); breaks.clear(); invalidate(); }

    void track(List<double[]> latLng, List<Integer> colors) {
        breaks.add(pts.size());
        pts.addAll(latLng);
        cols.addAll(colors);
        invalidate();
    }

    void car(double lat, double lng) { carLat = lat; carLng = lng; invalidate(); }

    void cursor(double lat, double lng) { curLat = lat; curLng = lng; invalidate(); }

    static double tx(double lng, int z) { return (lng + 180) / 360 * (1 << z); }

    static double ty(double lat, int z) { double r = Math.toRadians(lat); return (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * (1 << z); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        c.drawColor(Th.light() ? 0xFFE8ECEF : 0xFF0C171C);
        double minLa = 90, maxLa = -90, minLo = 180, maxLo = -180;
        for (double[] q : pts) { minLa = Math.min(minLa, q[0]); maxLa = Math.max(maxLa, q[0]); minLo = Math.min(minLo, q[1]); maxLo = Math.max(maxLo, q[1]); }
        if (!Double.isNaN(carLat)) { minLa = Math.min(minLa, carLat); maxLa = Math.max(maxLa, carLat); minLo = Math.min(minLo, carLng); maxLo = Math.max(maxLo, carLng); }
        if (minLa > maxLa) return;
        float ts = 256 * d * 0.9f;
        float usableH = h - topPad - bottomPad;
        int zoom = 17;
        while (zoom > 3) {
            double wx = (tx(maxLo, zoom) - tx(minLo, zoom)) * ts, hy = (ty(minLa, zoom) - ty(maxLa, zoom)) * ts;
            if (wx < w * 0.8 && hy < usableH * 0.8) break;
            zoom--;
        }
        double cx = (tx(minLo, zoom) + tx(maxLo, zoom)) / 2, cy = (ty(minLa, zoom) + ty(maxLa, zoom)) / 2;
        float ox = (float) (w / 2 - cx * ts), oy = (float) (topPad + usableH / 2 - cy * ts);
        int x0 = (int) Math.floor(-ox / ts), x1 = (int) Math.floor((w - ox) / ts);
        int y0 = (int) Math.floor(-oy / ts), y1 = (int) Math.floor((h - oy) / ts);
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) {
            Bitmap t = tile(zoom, x, y);
            if (t != null) c.drawBitmap(t, null, new RectF(ox + x * ts, oy + y * ts, ox + (x + 1) * ts, oy + (y + 1) * ts), tp);
        }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5 * d); p.setStrokeCap(Paint.Cap.ROUND);
        float px = 0, py = 0;
        for (int i = 0; i < pts.size(); i++) {
            float x = (float) (ox + tx(pts.get(i)[1], zoom) * ts), y = (float) (oy + ty(pts.get(i)[0], zoom) * ts);
            if (i > 0 && !breaks.contains(i)) { p.setColor(cols.get(i)); c.drawLine(px, py, x, y, p); }
            px = x; py = y;
        }
        p.setStyle(Paint.Style.FILL);
        for (int b : breaks) if (b < pts.size()) {
            float x = (float) (ox + tx(pts.get(b)[1], zoom) * ts), y = (float) (oy + ty(pts.get(b)[0], zoom) * ts);
            p.setColor(Th.TEXT); c.drawCircle(x, y, 5 * d, p);
        }
        if (!Double.isNaN(curLat)) {
            float x = (float) (ox + tx(curLng, zoom) * ts), y = (float) (oy + ty(curLat, zoom) * ts);
            p.setColor(Th.BG); c.drawCircle(x, y, 9 * d, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setColor(Th.AMBER); c.drawCircle(x, y, 8 * d, p); p.setStyle(Paint.Style.FILL);
        }
        if (!Double.isNaN(carLat)) {
            float x = (float) (ox + tx(carLng, zoom) * ts), y = (float) (oy + ty(carLat, zoom) * ts);
            p.setColor(Th.ACCENT); c.drawCircle(x, y, 14 * d, p);
            p.setColor(Th.ON_ACCENT); p.setTypeface(OdKit.font(true)); p.setTextSize(14 * d); p.setTextAlign(Paint.Align.CENTER);
            c.drawText("P", x, y + 5 * d, p); p.setTextAlign(Paint.Align.LEFT);
        }
    }

    Bitmap tile(final int z, int x, final int y) {
        final int n = 1 << z;
        final int xx = ((x % n) + n) % n;
        if (y < 0 || y >= n) return null;
        final String k = z + "_" + xx + "_" + y;
        Bitmap b = tiles.get(k);
        if (b != null || loading.contains(k)) return b;
        Long f0 = failed.get(k);
        if (f0 != null && SystemClock.uptimeMillis() - f0 < 30000) return null;
        loading.add(k);
        final Context ctx = getContext();
        new Thread(new Runnable() { public void run() {
            Bitmap bm = null;
            try {
                File dir = new File(ctx.getCacheDir(), "tiles");
                dir.mkdirs();
                File f = new File(dir, k + ".png");
                if (!f.exists() || System.currentTimeMillis() - f.lastModified() > 30L * 24 * 3600 * 1000) {
                    HttpURLConnection con = (HttpURLConnection) new URL("https://tile.openstreetmap.org/" + z + "/" + xx + "/" + y + ".png").openConnection();
                    con.setRequestProperty("User-Agent", "OverdriveMobile/4.0 (+https://github.com/Mackess1/Overdrive-Mobile)");
                    con.setConnectTimeout(8000); con.setReadTimeout(10000);
                    if (con.getResponseCode() == 200) {
                        InputStream in = con.getInputStream();
                        FileOutputStream out = new FileOutputStream(f);
                        byte[] buf = new byte[16384]; int r;
                        while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
                        in.close(); out.close();
                    }
                }
                if (f.exists()) bm = BitmapFactory.decodeFile(f.getAbsolutePath());
            } catch (Throwable ignored) {}
            final Bitmap fb = bm;
            post(new Runnable() { public void run() {
                if (fb != null) tiles.put(k, fb); else failed.put(k, SystemClock.uptimeMillis());
                loading.remove(k); invalidate(); } });
        } }).start();
        return null;
    }

    /** Speed colour: blue slow → accent → amber fast. */
    static int speedColor(double kmh) {
        float f = (float) Math.max(0, Math.min(1, kmh / 120.0));
        return f < 0.55f ? mix(Th.BLUE, Th.ACCENT, f / 0.55f) : mix(Th.ACCENT, Th.AMBER, (f - 0.55f) / 0.45f);
    }

    static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }
}
