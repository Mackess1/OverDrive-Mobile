package com.overdrive.remote.alive;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.ux.Page;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Trip log (4.0): distance, use and cost, a data logger (speed, pedal, brake, battery) you drag
 * through, the route coloured by speed with the dragged moment marked, then sprint times, hard
 * starts and stops and OverDrive's scores. Sprint times come from the recorded samples, so they're
 * approximate. The original trip page stays one tap away.
 */
final class OdTrip extends OdPage {
    final JSONObject t;
    final Page original;
    final List<JSONObject> samples = new ArrayList<JSONObject>();
    Logger logger;
    OdMap map;
    TextView clock;
    double best = Double.NaN, best4080 = Double.NaN;
    int starts, stops;
    JSONObject dna;

    OdTrip(MainActivity h, JSONObject t, Page original) { super(h); this.t = t == null ? new JSONObject() : t; this.original = original; }

    @Override public String getTitle() { return Tr.ts("Trip"); }

    String hm(long ms) { return ms <= 0 ? "–" : DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(ms)); }

    @Override void fill(LinearLayout c) {
        long st = t.optLong("startTime", 0), en = t.optLong("endTime", 0);
        c.addView(OdKit.title(act, st > 0 ? DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(st)) : Tr.ts("Trip")));
        c.addView(OdKit.cap(act, hm(st) + " – " + hm(en)));

        map = new OdMap(act);
        map.setBackground(OdKit.box(act, Th.CARD, 20));
        map.setClipToOutline(true);
        add(map, 14);
        map.getLayoutParams().height = dp(230);

        LinearLayout ch = OdKit.row(act);
        clock = OdKit.num(act, "–", 30, Th.TEXT);
        ch.addView(clock, new LinearLayout.LayoutParams(0, -2, 1f));
        ch.addView(OdKit.body(act, Tr.ts("Drag to move along the trip"), 12, Th.SUB));
        add(ch, 16);
        logger = new Logger(act);
        add(logger, 6);

        LinearLayout tiles = OdKit.row(act);
        double km = OdKit.optD(t, "distanceKm"), per = OdKit.optD(t, "energyPerKm"), cost = OdKit.optD(t, "tripCost");
        tile(tiles, Tr.ts("Distance"), OdKit.finite(km) ? Units.dist(act, km) : "–", 0);
        tile(tiles, "Average use", OdKit.finite(per) && per > 0 ? OdBattery.use(per * 100) : "–", 6);
        tile(tiles, Tr.ts("Cost"), OdKit.finite(cost) && cost > 0 ? money(cost) : "–", 6);
        add(tiles, 14);


        add(OdKit.button(act, "Driving score and savings", true, v -> act.push(new OdSavings(act, this))), 18);
        if (original != null) add(OdKit.button(act, Tr.ts("Trip details and options") + " ›", false, new View.OnClickListener() {
            public void onClick(View v) { pushRaw(original); } }), 8);

        String id = t.optString("id", "");
        if (!id.isEmpty()) {
            OdKit.get(act, "/api/trips/" + id, 15000, new OdKit.Got() { public void got(JSONObject j) { dna = j == null ? null : j.optJSONObject("trip"); } });
            OdKit.get(act, "/api/trips/" + id + "/telemetry", 30000, new OdKit.Got() { public void got(JSONObject j) { telemetry(j); } });
        }
    }

    String money(double v) { return money(t.optString("currency", ""), v); }

    static String money(String cur, double v) { return (cur.length() == 1 ? cur : "") + String.format(java.util.Locale.getDefault(), "%.2f", v) + (cur.length() > 1 ? " " + cur : ""); }

    void tile(LinearLayout row, String label, String value, float start) { OdKit.tile(act, row, label, value, start); }

    void telemetry(JSONObject j) {
        JSONArray a = j == null ? null : j.optJSONArray("telemetry");
        if (a == null || a.length() < 2) { clock.setText(Tr.ts("No samples")); return; }
        samples.clear();
        List<double[]> ll = new ArrayList<double[]>();
        List<Integer> cs = new ArrayList<Integer>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject s = a.optJSONObject(i);
            if (s == null) continue;
            samples.add(s);
            double la = OdKit.optD(s, "la"), lo = OdKit.optD(s, "lo");
            if (OdKit.finite(la) && OdKit.finite(lo) && !(la == 0 && lo == 0)) { ll.add(new double[]{la, lo}); cs.add(OdMap.speedColor(s.optDouble("s", 0))); }
        }
        if (!ll.isEmpty()) map.track(ll, cs);
        logger.cursor = samples.size() / 2;
        logger.invalidate();
        moved();
        drive();
    }

    /** Sprint times and hard starts/stops from the samples (≥1 s apart, so these are approximate). */
    void drive() {
        best = best4080 = Double.NaN;
        starts = stops = 0;
        long lastHard = 0;
        for (int i = 0; i < samples.size(); i++) {
            double v0 = samples.get(i).optDouble("s", -1);
            long t0 = samples.get(i).optLong("t", 0);
            if (v0 >= 0 && v0 <= 3) for (int k = i + 1; k < samples.size(); k++) {
                double v = samples.get(k).optDouble("s", -1); long tk = samples.get(k).optLong("t", 0);
                if (tk - t0 > 25000 || v < 0) break;
                if (v >= 100) { double sec = (tk - t0) / 1000.0; if (!(sec >= best)) best = sec; break; }
            }
            if (v0 >= 38 && v0 <= 42) for (int k = i + 1; k < samples.size(); k++) {
                double v = samples.get(k).optDouble("s", -1); long tk = samples.get(k).optLong("t", 0);
                if (tk - t0 > 15000 || v < v0 - 3) break;
                if (v >= 80) { double sec = (tk - t0) / 1000.0; if (!(sec >= best4080)) best4080 = sec; break; }
            }
            if (i > 0) {
                double vp = samples.get(i - 1).optDouble("s", -1); long tp = samples.get(i - 1).optLong("t", 0);
                double dt = (t0 - tp) / 1000.0;
                if (vp >= 0 && v0 >= 0 && dt > 0.2 && dt < 3) {
                    double acc = (v0 - vp) / 3.6 / dt; // m/s²
                    if (t0 - lastHard > 4000) {
                        if (acc > 3.0) { starts++; lastHard = t0; }
                        else if (acc < -3.5) { stops++; lastHard = t0; }
                    }
                }
            }
        }
    }

    void moved() {
        if (samples.isEmpty()) return;
        JSONObject s = samples.get(Math.max(0, Math.min(samples.size() - 1, logger.cursor)));
        long tm = s.optLong("t", 0);
        clock.setText(tm > 0 ? android.text.format.DateFormat.format(android.text.format.DateFormat.is24HourFormat(act) ? "HH:mm:ss" : "h:mm:ss", tm).toString() : "–");
        double la = OdKit.optD(s, "la"), lo = OdKit.optD(s, "lo");
        if (OdKit.finite(la) && OdKit.finite(lo) && !(la == 0 && lo == 0)) map.cursor(la, lo);
    }

    /** Stacked traces with readouts at the left; drag to move the cursor. */
    final class Logger extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        int cursor;
        final String[] names = {Tr.ts("Speed"), Tr.ts("Pedal"), Tr.ts("Brake"), Tr.ts("Battery")};
        Logger(Context c) { super(c); }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), dp(4 * 52)); }
        double val(JSONObject s, int k) {
            switch (k) {
                case 0: return s.optDouble("s", Double.NaN);
                case 1: return s.optBoolean("pu", false) ? Double.NaN : s.optDouble("a", Double.NaN);
                case 2: return s.optBoolean("pu", false) ? Double.NaN : (s.optBoolean("bp", false) ? Math.max(1, s.optDouble("b", 1)) : s.optDouble("b", 0));
                default: return s.has("so") ? s.optDouble("so") : Double.NaN;
            }
        }
        String unit(int k, double v) {
            if (!OdKit.finite(v)) return "–";
            switch (k) { case 0: return OdKit.fmt0(Units.miles(null) ? v * 0.621371 : v); case 2: return v > 0 ? Tr.ts("on") : Tr.ts("off"); default: return OdKit.fmt0(v) + "%"; }
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), d = getResources().getDisplayMetrics().density, lane = 52 * d, left = 64 * d, gw = w - left;
            int n = samples.size();
            int[] colors = {Th.ACCENT, Th.TEXT, OdKit.red(), Th.BLUE};
            for (int k = 0; k < 4; k++) {
                float top = k * lane;
                p.setStyle(Paint.Style.FILL);
                p.setTypeface(OdKit.font(false)); p.setTextSize(11 * d); p.setColor(Th.SUB); 
                c.drawText(names[k], 0, top + 14 * d, p);
                
                p.setTypeface(OdKit.font(true)); p.setTextSize(15 * d); p.setColor(Th.TEXT);
                c.drawText(n == 0 ? "–" : unit(k, val(samples.get(Math.min(n - 1, cursor)), k)), 0, top + 34 * d, p);
                p.setColor(Th.veil(0x0E)); c.drawRect(left, top + 4 * d, w, top + lane - 6 * d, p);
                if (n < 2) continue;
                double max = k == 0 ? 1 : 100;
                if (k == 0) for (JSONObject s : samples) max = Math.max(max, val(s, 0));
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth((k == 1 ? 1.4f : 2f) * d); p.setColor(colors[k]);
                if (k == 2) {
                    p.setStyle(Paint.Style.FILL);
                    for (int i = 0; i < n; i++) { double v = val(samples.get(i), 2); if (OdKit.finite(v) && v > 0) { float x = left + gw * i / (n - 1f); c.drawRect(x, top + 10 * d, x + Math.max(1.5f * d, gw / n), top + lane - 12 * d, p); } }
                    continue;
                }
                path.reset(); boolean on = false;
                for (int i = 0; i < n; i++) {
                    double v = val(samples.get(i), k);
                    if (!OdKit.finite(v)) { on = false; continue; }
                    float x = left + gw * i / (n - 1f), y = (float) (top + lane - 8 * d - (lane - 16 * d) * Math.min(1, v / max));
                    if (!on) path.moveTo(x, y); else path.lineTo(x, y);
                    on = true;
                }
                c.drawPath(path, p);
            }
            if (n > 1) { float x = left + gw * cursor / (n - 1f); p.setStyle(Paint.Style.FILL); p.setColor(Th.AMBER); c.drawRect(x - d, 0, x + d, 4 * lane, p); }
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (samples.size() < 2) return false;
            getParent().requestDisallowInterceptTouchEvent(true);
            float left = 64 * getResources().getDisplayMetrics().density;
            float f = (e.getX() - left) / Math.max(1, getWidth() - left);
            cursor = Math.max(0, Math.min(samples.size() - 1, Math.round(f * (samples.size() - 1))));
            invalidate(); moved();
            return true;
        }
    }
}
