package com.overdrive.remote.alive;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.MainActivity;
import com.overdrive.remote.api.Api;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.ux.Page;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import kotlin.jvm.functions.Function2;

/**
 * Find my car: an OpenStreetMap map with the car on a glowing ring and a P sign, your phone's position
 * (if you allow location) with a walking line, and a card with how long it has been parked, the
 * address, distance, walking time and battery, plus Flash & horn and Navigate.
 */
public final class FindCarPage extends Page {
    final MainActivity act;
    CarSnapshot snap;
    MapView map;
    TextView parked, lockTxt, addr, dist, walk, batt;

    public FindCarPage(MainActivity host) { super(host); act = host; }

    @Override public String getTitle() { return Tr.ts("Find my car"); }

    int dp(float v) { return (int) (v * act.getResources().getDisplayMetrics().density + 0.5f); }

    TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return t;
    }

    int icon(String n) { return act.getResources().getIdentifier(n, "drawable", act.getPackageName()); }

    @Override public View build() {
        FrameLayout root = new FrameLayout(act);
        map = new MapView(act);
        root.addView(map, new FrameLayout.LayoutParams(-1, -1));
        // bottom card
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Th.GLASS_TOP, Th.GLASS_BOTTOM});
        g.setCornerRadius(dp(28));
        g.setStroke(dp(1), Th.veil(0x26));
        card.setBackground(g);
        card.setElevation(dp(10));
        LinearLayout top = new LinearLayout(act);
        top.setGravity(Gravity.CENTER_VERTICAL);
        parked = text(Tr.ts("Parked").toUpperCase(Locale.getDefault()), 12, Th.MUTED2, true);
        parked.setLetterSpacing(Tr.rtl() ? 0f : 0.12f);
        top.addView(parked, new LinearLayout.LayoutParams(0, -2, 1f));
        lockTxt = text("", 12, Th.ACCENT, true);
        top.addView(lockTxt);
        card.addView(top);
        addr = text(Tr.ts("Location unavailable"), 19, Th.TEXT, true);
        addr.setMaxLines(2);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, -2);
        al.topMargin = dp(8);
        card.addView(addr, al);
        LinearLayout stats = new LinearLayout(act);
        dist = stat(stats, "away");
        walk = stat(stats, "walk");
        batt = stat(stats, "battery");
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = dp(12);
        card.addView(stats, sl);
        LinearLayout btns = new LinearLayout(act);
        TextView fl = pill(Tr.ts("Flash & horn"), false, "ux_horn");
        fl.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { horn(); } });
        btns.addView(fl, new LinearLayout.LayoutParams(0, dp(52), 1f));
        TextView nav = pill(Tr.ts("Navigate"), true, "ux_send");
        nav.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { navigate(); } });
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(0, dp(52), 1f);
        nl.setMarginStart(dp(10));
        btns.addView(nav, nl);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = dp(16);
        card.addView(btns, bl);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        cl.leftMargin = dp(12); cl.rightMargin = dp(12); cl.bottomMargin = dp(104);
        root.addView(card, cl);
        TextView attr = text("© OpenStreetMap contributors", 10, Th.MUTED, false);
        attr.setPadding(dp(8), dp(3), dp(8), dp(3));
        attr.setBackground(round((Th.BG & 0x00FFFFFF) | 0xAA000000, 8));
        FrameLayout.LayoutParams atl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        atl.topMargin = dp(8); atl.rightMargin = dp(10);
        root.addView(attr, atl);
        try { snap = CarRepo.INSTANCE.cached(act); } catch (Throwable ignored) {}
        apply();
        return root;
    }

    GradientDrawable round(int c, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(r)); return g; }

    TextView stat(LinearLayout parent, String lbl) {
        LinearLayout b = new LinearLayout(act);
        b.setOrientation(LinearLayout.VERTICAL);
        TextView v = text("--", 24, Th.TEXT, true);
        b.addView(v);
        TextView l = text(Tr.ts(lbl), 12, Th.MUTED, false);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
        ll.topMargin = dp(4);
        b.addView(l, ll);
        parent.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        return v;
    }

    TextView pill(String s, boolean filled, String ic) {
        TextView t = text(s, 15, filled ? Th.ON_ACCENT : Th.TEXT, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(100));
        g.setColor(filled ? Th.ACCENT : 0);
        if (!filled) g.setStroke(dp(1), Th.veil(0x33));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.veil(0x26)), g, null));
        int id = icon(ic);
        if (id != 0) {
            android.graphics.drawable.Drawable d = act.getDrawable(id).mutate();
            d.setTint(filled ? Th.ON_ACCENT : Th.TEXT);
            d.setBounds(0, 0, dp(18), dp(18));
            t.setCompoundDrawablesRelative(d, null, null, null);
            t.setCompoundDrawablePadding(dp(8));
            t.setPadding(dp(18), 0, dp(18), 0);
        }
        return t;
    }

    void toast(String s) { Tr.makeText(act, s, Toast.LENGTH_SHORT).show(); }

    void horn() {
        toast(Tr.ts("Find car") + "…");
        CarRepo.INSTANCE.command(act, "Find car", new Function1<Api, JSONObject>() {
            public JSONObject invoke(Api a) { return a.findCar(); }
        }, new Function2<Boolean, String, Unit>() {
            public Unit invoke(Boolean ok, String msg) { toast(msg); return Unit.INSTANCE; }
        });
    }

    void navigate() {
        if (snap == null || snap.getLat() == null || snap.getLng() == null) { toast(Tr.ts("No GPS position from the car yet")); return; }
        double lat = snap.getLat(), lng = snap.getLng();
        try { act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + lat + "," + lng + "&mode=w"))); return; }
        catch (Throwable ignored) {}
        try { act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + lat + "," + lng + "?q=" + lat + "," + lng + "(" + Uri.encode(getTitle()) + ")"))); }
        catch (Throwable e) { toast(Tr.ts("No maps app installed")); }
    }

    @Override public void onShown() {
        askLocation();
        CarRepo.INSTANCE.refresh(act, new Function2<CarSnapshot, Exception, Unit>() {
            public Unit invoke(CarSnapshot s, Exception e) { if (s != null) { snap = s; apply(); } return Unit.INSTANCE; }
        });
    }

    @Override public void onSnapshot(CarSnapshot s) { if (s != null) { snap = s; apply(); } }

    void askLocation() {
        if (Build.VERSION.SDK_INT < 23) return;
        if (act.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            || act.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) return;
        android.content.SharedPreferences p = act.getSharedPreferences("od_car", 0);
        if (p.getBoolean("askedLoc", false)) return;
        p.edit().putBoolean("askedLoc", true).apply();
        act.requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 0x10);
    }

    @SuppressWarnings("MissingPermission")
    Location phone() {
        try {
            if (act.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && act.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null;
            LocationManager lm = (LocationManager) act.getSystemService(android.content.Context.LOCATION_SERVICE);
            Location best = null;
            for (String pr : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(pr);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
            return best;
        } catch (Throwable t) { return null; }
    }

    void apply() {
        if (snap == null || parked == null) return;
        long since = act.getSharedPreferences("od_notif", 0).getLong("parkedAt", 0);
        String p = Tr.ts(snap.getAccOn() ? "Car on" : "Parked");
        if (!snap.getAccOn() && since > 0) p += " · " + Notif.duration(System.currentTimeMillis() - since);
        parked.setText(p.toUpperCase(Locale.getDefault()));
        int lk = snap.getLockOverall();
        lockTxt.setText(Tr.ts(lk == 1 ? "Locked" : lk == 2 ? "Unlocked" : ""));
        lockTxt.setTextColor(lk == 1 ? Th.ACCENT : Th.AMBER);
        Double soc = snap.getSoc();
        batt.setText(soc != null ? Math.round(soc) + "%" : "--");
        final Double lat = snap.getLat(), lng = snap.getLng();
        if (lat == null || lng == null) { addr.setText(Tr.ts("No GPS position from the car yet")); return; }
        String key = String.format(Locale.ROOT, "%.4f,%.4f", lat, lng);
        String known = StyleHome.ADDR.get(key);
        addr.setText(known != null ? known : String.format(Locale.getDefault(), "%.5f, %.5f", lat, lng));
        if (known == null) new Thread(new Runnable() { public void run() {
            final String a = StyleHome.lookup(act, lat, lng);
            if (a != null) { StyleHome.ADDR.put(String.format(Locale.ROOT, "%.4f,%.4f", lat, lng), a);
                addr.post(new Runnable() { public void run() { addr.setText(a); } }); }
        } }).start();
        Location me = phone();
        boolean mi = "mi".equalsIgnoreCase(snap.getDistanceUnit());
        if (me != null) {
            float[] res = new float[1];
            Location.distanceBetween(me.getLatitude(), me.getLongitude(), lat, lng, res);
            float m = res[0];
            dist.setText(mi ? (m < 300 ? Math.round(m * 3.28084) + " ft" : String.format(Locale.getDefault(), "%.1f mi", m / 1609.34))
                : (m < 1000 ? Math.round(m) + " m" : String.format(Locale.getDefault(), "%.1f km", m / 1000)));
            long minutes = Math.max(1, Math.round(m / 80.0));
            walk.setText(minutes < 120 ? minutes + " min" : "—");
            map.set(lat, lng, me.getLatitude(), me.getLongitude());
        } else {
            dist.setText("--");
            walk.setText("--");
            map.set(lat, lng, Double.NaN, Double.NaN);
        }
    }

    // ------------------------------------------------------------ map

    /** OpenStreetMap tiles around the car (cached), darkened on dark themes, with the car and phone marked. */
    final class MapView extends View {
        double lat = Double.NaN, lng, pLat = Double.NaN, pLng;
        int zoom = 17;
        final Map<String, Bitmap> tiles = new HashMap<String, Bitmap>();
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final Paint tp = new Paint(Paint.FILTER_BITMAP_FLAG);
        Bitmap carBmp;

        MapView(android.content.Context c) {
            super(c);
            if (!Th.light()) {
                ColorMatrix inv = new ColorMatrix(new float[]{-1, 0, 0, 0, 255, 0, -1, 0, 0, 255, 0, 0, -1, 0, 255, 0, 0, 0, 1, 0});
                ColorMatrix sat = new ColorMatrix(); sat.setSaturation(0.25f);
                ColorMatrix dim = new ColorMatrix(); dim.setScale(0.62f, 0.72f, 0.78f, 1f);
                inv.postConcat(sat); inv.postConcat(dim);
                tp.setColorFilter(new ColorMatrixColorFilter(inv));
            }
            try { carBmp = com.overdrive.remote.VehicleProfile.INSTANCE.image(c); } catch (Throwable ignored) {}
            setLayerType(LAYER_TYPE_SOFTWARE, null); // for the ring's glow
        }

        void set(double lat, double lng, double pLat, double pLng) {
            this.lat = lat; this.lng = lng; this.pLat = pLat; this.pLng = pLng;
            zoom = 17;
            if (!Double.isNaN(pLat)) {
                float[] r = new float[1];
                Location.distanceBetween(lat, lng, pLat, pLng, r);
                if (r[0] > 400) zoom = 16;
                if (r[0] > 900) zoom = 15;
                if (r[0] > 2000) zoom = 14;
                if (r[0] > 5000) zoom = 13;
            }
            invalidate();
        }

        double tx(double lng, int z) { return (lng + 180) / 360 * (1 << z); }
        double ty(double lat, int z) { double r = Math.toRadians(lat); return (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * (1 << z); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            c.drawColor(Th.light() ? 0xFFE8ECEF : 0xFF0C171C);
            if (Double.isNaN(lat)) return;
            float ts = 256 * d * 0.9f;
            // centre between car and phone, nudged up so the card doesn't cover the car
            double cx = tx(lng, zoom), cy = ty(lat, zoom);
            if (!Double.isNaN(pLat)) { cx = (cx + tx(pLng, zoom)) / 2; cy = (cy + ty(pLat, zoom)) / 2; }
            float ox = (float) (w / 2 - cx * ts), oy = (float) (h * 0.34f - cy * ts);
            int x0 = (int) Math.floor(-ox / ts), x1 = (int) Math.floor((w - ox) / ts);
            int y0 = (int) Math.floor(-oy / ts), y1 = (int) Math.floor((h - oy) / ts);
            for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) {
                Bitmap t = tile(zoom, x, y);
                if (t != null) c.drawBitmap(t, null, new RectF(ox + x * ts, oy + y * ts, ox + (x + 1) * ts, oy + (y + 1) * ts), tp);
            }
            float carX = (float) (ox + tx(lng, zoom) * ts), carY = (float) (oy + ty(lat, zoom) * ts);
            if (!Double.isNaN(pLat)) {
                float px = (float) (ox + tx(pLng, zoom) * ts), py = (float) (oy + ty(pLat, zoom) * ts);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4 * d); p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(0xFF2F8CFF); p.setPathEffect(new DashPathEffect(new float[]{1, 10 * d}, 0));
                Path path = new Path(); path.moveTo(px, py); path.quadTo((px + carX) / 2 + 30 * d, (py + carY) / 2, carX, carY);
                c.drawPath(path, p); p.setPathEffect(null);
                p.setStyle(Paint.Style.FILL); p.setColor(0x332F8CFF); c.drawCircle(px, py, 18 * d, p);
                p.setColor(0xFFFFFFFF); c.drawCircle(px, py, 9 * d, p);
                p.setColor(0xFF2F8CFF); c.drawCircle(px, py, 6.5f * d, p);
            }
            // glowing ring + car
            float pulse = 0.7f + 0.3f * (float) Math.sin(SystemClock.uptimeMillis() / 600.0);
            RectF ring = new RectF(carX - 70 * d, carY - 16 * d, carX + 70 * d, carY + 22 * d);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setColor((Th.ACCENT & 0x00FFFFFF) | ((int) (0xE0 * pulse) << 24));
            p.setShadowLayer(12 * d, 0, 0, Th.ACCENT);
            c.drawOval(ring, p); p.clearShadowLayer();
            p.setStyle(Paint.Style.FILL);
            if (carBmp != null) {
                float cw = 150 * d, ch = cw * carBmp.getHeight() / carBmp.getWidth();
                c.drawBitmap(carBmp, null, new RectF(carX - cw / 2, carY - ch + 12 * d, carX + cw / 2, carY + 12 * d), p);
            } else { p.setColor(Th.ACCENT); c.drawCircle(carX, carY, 8 * d, p); }
            // P sign
            float sx = carX + 58 * d, sy = carY - 120 * d;
            p.setColor(0xFF8FA7B8); c.drawRect(sx + 15 * d, sy + 30 * d, sx + 18 * d, sy + 70 * d, p);
            RectF sign = new RectF(sx, sy, sx + 34 * d, sy + 34 * d);
            p.setColor(0xFF1E6BFF); c.drawRoundRect(sign, 7 * d, 7 * d, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(0xFFFFFFFF); c.drawRoundRect(sign, 7 * d, 7 * d, p);
            p.setStyle(Paint.Style.FILL); p.setTextSize(22 * d); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextAlign(Paint.Align.CENTER);
            c.drawText("P", sx + 17 * d, sy + 25 * d, p);
            p.setTextAlign(Paint.Align.LEFT);
            postInvalidateDelayed(60);
        }

        final java.util.Set<String> loading = new java.util.HashSet<String>();
        final Map<String, Long> failed = new HashMap<String, Long>();

        Bitmap tile(final int z, int x, final int y) {
            final int n = 1 << z;
            final int xx = ((x % n) + n) % n;
            if (y < 0 || y >= n) return null;
            final String k = z + "_" + xx + "_" + y;
            Bitmap b = tiles.get(k);
            if (b != null || loading.contains(k)) return b;
            Long f0 = failed.get(k);
            if (f0 != null && SystemClock.uptimeMillis() - f0 < 30000) return null; // retry a failed tile after 30 s
            loading.add(k);
            new Thread(new Runnable() { public void run() {
                Bitmap bm = null;
                try {
                    File dir = new File(act.getCacheDir(), "tiles");
                    dir.mkdirs();
                    File f = new File(dir, k + ".png");
                    if (!f.exists() || System.currentTimeMillis() - f.lastModified() > 30L * 24 * 3600 * 1000) {
                        HttpURLConnection con = (HttpURLConnection) new URL("https://tile.openstreetmap.org/" + z + "/" + xx + "/" + y + ".png").openConnection();
                        con.setRequestProperty("User-Agent", "OverdriveMobile/2.7 (+https://github.com/Mackess1/Coxnificent-Overdrive)");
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
    }
}
