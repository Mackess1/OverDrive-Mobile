package com.overdrive.remote.alive;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;

/**
 * Your own name and picture for the car. VehicleProfile.name() and .image() are patched to
 * ask here first, so the nickname and picture show everywhere: Home, the top bar, widgets.
 */
public final class Car {
    private Car() {}

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_car", Context.MODE_PRIVATE); }

    /** The nickname, or null to use the car's own name. */
    public static String nickname(Context c) {
        try {
            String n = sp(c).getString("nick", "");
            return n == null || n.trim().isEmpty() ? null : n.trim();
        } catch (Throwable t) { return null; }
    }

    public static void setNickname(Context c, String n) { sp(c).edit().putString("nick", n == null ? "" : n.trim()).apply(); }

    public static File imageFile(Context c) { return new File(c.getFilesDir(), "custom_car.png"); }

    static Bitmap cached;
    static long cachedAt;

    /** The custom car picture, or null to use the built-in one. */
    public static Bitmap image(Context c) {
        try {
            File f = imageFile(c);
            if (!f.exists()) { cached = null; return snapshot(c); }
            if (cached != null && cachedAt == f.lastModified()) return cached;
            cached = BitmapFactory.decodeFile(f.getAbsolutePath());
            cachedAt = f.lastModified();
            return cached;
        } catch (Throwable t) { return null; }
    }

    // ---- a still of the 3D car (paint and decals included), used wherever a car picture is shown when 3D is on
    static Bitmap snap; static long snapAt;
    static File snapFile(Context c) { return new File(c.getFilesDir(), "car3d.png"); }
    static String snapKey(Context c) { return VehicleStage.modelKey(c) + ":" + GarageSettings.selection(c) + ":" + GarageSettings.color(c, GarageSettings.selection(c)); }
    static boolean snapFresh(Context c) {
        android.content.SharedPreferences p = c.getSharedPreferences("od_car", 0);
        return snapFile(c).exists() && snapKey(c).equals(p.getString("snapKey", ""))
            && System.currentTimeMillis() - p.getLong("snapTime", 0) < 7L * 24 * 3600 * 1000;
    }
    static Bitmap snapshot(Context c) {
        try {
            if (!GarageSettings.enabled(c)) return null;
            File f = snapFile(c);
            if (!f.exists() || !snapKey(c).equals(c.getSharedPreferences("od_car", 0).getString("snapKey", ""))) return null;
            if (snap != null && snapAt == f.lastModified()) return snap;
            snap = BitmapFactory.decodeFile(f.getAbsolutePath());
            snapAt = f.lastModified();
            return snap;
        } catch (Throwable t) { return null; }
    }
    // ---- a straight-down still of the 3D car, for the Live aerial view
    static Bitmap topSnap; static long topAt;
    static File topFile(Context c) { return new File(c.getFilesDir(), "cartop.png"); }
    static boolean topFresh(Context c) {
        android.content.SharedPreferences p = c.getSharedPreferences("od_car", 0);
        return topFile(c).exists() && snapKey(c).equals(p.getString("topKey", ""));
    }
    /** The top-down picture of the car (front at the top), or null if the 3D car hasn't made one yet. */
    static Bitmap top(Context c) {
        try {
            if (!GarageSettings.enabled(c) || !topFresh(c)) return null;
            File f = topFile(c);
            if (topSnap != null && topAt == f.lastModified()) return topSnap;
            topSnap = BitmapFactory.decodeFile(f.getAbsolutePath());
            topAt = f.lastModified();
            return topSnap;
        } catch (Throwable t) { return null; }
    }
    static void saveTop(Context c, Bitmap b) {
        try {
            if (b.getWidth() < 20 || b.getHeight() < 40) return;
            if (b.getHeight() > 700) b = Bitmap.createScaledBitmap(b, Math.max(1, 700 * b.getWidth() / b.getHeight()), 700, true);
            File tmp = new File(c.getFilesDir(), "cartop.tmp");
            java.io.FileOutputStream o = new java.io.FileOutputStream(tmp);
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
            o.close();
            if (!tmp.renameTo(topFile(c))) return;
            c.getSharedPreferences("od_car", 0).edit().putString("topKey", snapKey(c)).apply();
            topSnap = null;
        } catch (Throwable ignored) {}
    }

    /** Where the still's car sits on Home (left, top, right, bottom as parts of the stage), or null for an older still. */
    static float[] snapPlace(Context c) {
        String[] v = c.getSharedPreferences("od_car", 0).getString("snapPlace", "").split(",");
        if (v.length != 4) return null;
        float[] place = new float[4];
        try { for (int i = 0; i < 4; i++) place[i] = Float.parseFloat(v[i]); } catch (NumberFormatException e) { return null; }
        return place;
    }

    /** fit is the page's carSnapshotFit: how far the still is zoomed out, and the crop Home adds. */
    static String place(int[] edges, int w, int h, String fit) {
        String[] f = fit.split(",");
        if (edges == null || f.length != 3) return "";
        float zoom = Float.parseFloat(f[0]), dx = Float.parseFloat(f[1]), dy = Float.parseFloat(f[2]);
        return (((float) edges[0] / w - .5f) * zoom + .5f - dx) + "," + (((float) edges[1] / h - .5f) * zoom + .5f - dy) + ","
            + (((float) edges[2] / w - .5f) * zoom + .5f - dx) + "," + (((float) edges[3] / h - .5f) * zoom + .5f - dy);
    }

    static void saveSnapshot(Context c, Bitmap b, String fit) {
        try {
            String place = place(edges(b), b.getWidth(), b.getHeight(), fit);
            b = trim(b);
            if (b.getWidth() < 40 || b.getHeight() < 20) return;
            if (b.getWidth() > 900) b = Bitmap.createScaledBitmap(b, 900, Math.max(1, 900 * b.getHeight() / b.getWidth()), true);
            File tmp = new File(c.getFilesDir(), "car3d.tmp");
            java.io.FileOutputStream o = new java.io.FileOutputStream(tmp);
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
            o.close();
            if (!tmp.renameTo(snapFile(c))) return;
            c.getSharedPreferences("od_car", 0).edit().putString("snapKey", snapKey(c)).putLong("snapTime", System.currentTimeMillis()).putString("snapPlace", place).apply();
            snap = null;
            com.overdrive.remote.api.CarSnapshot s = null;
            try { s = com.overdrive.remote.CarRepo.INSTANCE.cached(c); } catch (Throwable ignored) {}
            Wid.updateAll(c, s);
            try { com.overdrive.remote.widget.Widgets.INSTANCE.updateAll(c); } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
    }

    public static void clearImage(Context c) {
        try { imageFile(c).delete(); } catch (Throwable ignored) {}
        cached = null;
    }

    /** Crops away fully transparent edges so every picture sits the same way in the layouts. */
    static Bitmap trim(Bitmap b) {
        int[] e = edges(b);
        return e == null ? b : Bitmap.createBitmap(b, e[0], e[1], e[2] - e[0], e[3] - e[1]);
    }

    /** Left, top, right and bottom of what isn't transparent, or null when nothing can be cropped. */
    private static int[] edges(Bitmap b) {
        if (!b.hasAlpha()) return null;
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        int l = w, t = h, r = -1, bt = -1;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if ((px[y * w + x] >>> 24) > 12) { if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > bt) bt = y; }
        }
        return r < l || bt < t ? null : new int[] {l, t, r + 1, bt + 1};
    }
}
