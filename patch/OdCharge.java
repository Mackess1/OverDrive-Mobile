package com.overdrive.remote.alive;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.pages.ChargingPage;
import com.overdrive.remote.ux.ViewsKt;
import com.overdrive.remote.ux.Page;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import kotlin.Unit;

/**
 * Charging now: a gauge with the battery, the power and your limit, the power so far, the time to the
 * limit, and a slider for it. Opens instead of the charging history while the car charges.
 */
final class OdCharge extends OdPage {
    static final List<float[]> SEEN = new ArrayList<>(); // {seconds, kW}
    static double startSoc = Double.NaN;
    static long base, lastAt;
    Gauge gauge;
    Curve curve;
    TextView eta, etaSub, range, added, peak;
    LinearLayout limit;
    int cap = -1;
    double packKwh = Double.NaN;

    OdCharge(MainActivity h) { super(h); }

    @Override public String getTitle() { return Tr.ts("Charging"); }

    @Override void fill(LinearLayout c) {
        gauge = new Gauge(act);
        c.addView(gauge, new LinearLayout.LayoutParams(-1, dp(290)));

        LinearLayout cp = OdKit.panel(act, 16);
        LinearLayout h = OdKit.row(act);
        h.addView(OdKit.num(act, "Power so far", 15, Th.TEXT), new LinearLayout.LayoutParams(0, -2, 1f));
        peak = OdKit.cap(act, "");
        h.addView(peak);
        cp.addView(h);
        curve = new Curve(act);
        cp.addView(curve, OdKit.lpTop(act, -1, dp(84), 12));
        add(cp, 6);

        LinearLayout r = OdKit.row(act);
        eta = OdKit.tile(act, r, "Time to your limit", "–", 0);
        etaSub = OdKit.cap(act, " ");
        ((LinearLayout) eta.getParent()).addView(etaSub, OdKit.lpTop(act, -2, -2, 4));
        range = OdKit.tile(act, r, "Range now", "–", 10);
        added = OdKit.cap(act, " ");
        ((LinearLayout) range.getParent()).addView(added, OdKit.lpTop(act, -2, -2, 4));
        add(r, 12);

        limit = OdKit.panel(act, 16);
        limit.addView(OdKit.body(act, "Loading…", 14, Th.SUB));
        add(limit, 12);
        add(OdKit.button(act, "Charge history", false, v -> pushRaw(new ChargingPage(act))), 14);

        update(OdCmd.snap(act));
        loadCap();
        session();
        OdKit.get(act, "/api/performance/battery?hours=1&points=2", 15000, j -> {
            packKwh = OdKit.optD(j == null ? null : j.optJSONObject("current"), "estimatedCapacityKwh", "nominalCapacityKwh");
            update(OdCmd.snap(act));
        });
    }

    /** The car keeps the power since the cable went in; that replaces what the app saw by itself. */
    void session() {
        OdKit.get(act, "/api/charging?days=7&limit=1", 15000, j -> {
            List<org.json.JSONObject> l = CarPage.list(j == null ? null : j.optJSONArray("sessions"));
            if (l.isEmpty() || !l.get(0).optBoolean("inProgress")) return;
            final org.json.JSONObject x = l.get(0);
            OdKit.get(act, "/api/charging/" + x.optLong("id") + "/samples", 15000, k -> {
                List<org.json.JSONObject> s = CarPage.list(k == null ? null : k.optJSONArray("samples"));
                if (s.size() < 2) return;
                SEEN.clear();
                base = s.get(0).optLong("t");
                int step = 1 + s.size() / 300;
                for (int i = 0; i < s.size(); i += step) SEEN.add(new float[]{(s.get(i).optLong("t") - base) / 1000f, (float) Math.abs(s.get(i).optDouble("power", 0))});
                lastAt = System.currentTimeMillis();
                startSoc = OdKit.optD(x, "startSoc");
                update(OdCmd.snap(act));
            });
        });
    }

    @Override public void onSnapshot(CarSnapshot s) { update(s); }

    /** Adds each new reading to what the car already recorded. */
    static void record(CarSnapshot s) {
        if (s == null || !s.getCharging()) return;
        long now = System.currentTimeMillis();
        if (now - lastAt > 3600_000L) SEEN.clear();
        if (now - lastAt < 5000 && !SEEN.isEmpty() || now < base) return;
        if (SEEN.isEmpty()) { base = now; startSoc = s.getSoc() == null ? Double.NaN : s.getSoc(); }
        lastAt = now;
        SEEN.add(new float[]{(now - base) / 1000f, (float) Math.abs(s.getChargingKw())});
        while (SEEN.size() > 400) SEEN.remove(0);
    }

    void update(CarSnapshot s) {
        if (s == null || gauge == null) return;
        record(s);
        Double soc = s.getSoc();
        double kw = Math.abs(s.getChargingKw());
        gauge.set(soc, s.getCharging() ? OdKit.fmt1(kw) + " kW" : Tr.ts("Not charging"));
        float top = 0;
        for (float[] f : SEEN) top = Math.max(top, f[1]);
        peak.setText(top > 0 ? Tr.ts("Peak") + " " + OdKit.fmt0(top) + " kW" : "");
        int target = cap > 0 ? cap : 100;
        // shortcut: assumes the power stays as it is, so it reads short on DC above 80%; use the car's own time left once the app gets it
        int min = minutes(s, packKwh, target);
        eta.setText(min < 0 ? "–" : min >= 60 ? min / 60 + " h " + min % 60 + " min" : min + " min");
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.MINUTE, Math.max(0, min));
        etaSub.setText(min < 0 ? " " : Tr.ts("about") + " " + android.text.format.DateFormat.getTimeFormat(act).format(cal.getTime()));
        range.setText(s.getRangeKm() == null ? "–" : Units.range(s) + " " + Units.distUnit(s));
        double plus = soc == null ? Double.NaN : (soc - startSoc) / 100 * packKwh;
        added.setText(plus > 0 ? "+" + OdKit.fmt1(plus) + " kWh" : " ");
        curve.invalidate();
    }

    static int minutes(CarSnapshot s, double packKwh, int target) {
        Double soc = s.getSoc();
        double kw = Math.abs(s.getChargingKw());
        return soc != null && s.getCharging() && kw > .5 && packKwh > 0 && soc < target ? (int)Math.round((target - soc) * .6 * packKwh / kw) : -1;
    }

    static void readCap(MainActivity act, CarPage.N done) {
        OdKit.get(act, "/api/vehicle/charge-cap", 15000, j -> {
            int n = j == null || !j.optBoolean("supported", true) ? -1 : j.optInt("percent", -1);
            done.on(n >= 50 && n <= 100 ? n : -1);
        });
    }

    static void slider(MainActivity act, LinearLayout limit, int cap, CarPage.N save) {
        String label = Tr.ts("Charge limit");
        TextView t = OdKit.num(act, label + "  ·  " + cap + "%", 15, Th.TEXT);
        limit.addView(t);
        View sb = ViewsKt.slider(act, 50, 100, cap, Th.AMBER,
            x -> { t.setText(label + "  ·  " + Math.round(x / 5f) * 5 + "%"); return Unit.INSTANCE; },
            x -> { save.on(Math.round(x / 5f) * 5); return Unit.INSTANCE; });
        sb.setContentDescription(label);
        sb.setMinimumHeight(OdKit.dp(act, 48));
        limit.addView(sb, OdKit.lpTop(act, -1, -2, 10));
    }

    static void writeCap(Page page, int v, Runnable reload) {
        page.post("/api/vehicle/charge-cap", CarPage.o("percent", v, "enabled", true), 30000, (ok, m, j) -> {
            Tr.makeText(page.getHost(), ok ? Tr.ts("Charge limit") + " " + v + "%" : j == null ? m : CarPage.why(j), 1).show();
            reload.run();
            return Unit.INSTANCE;
        });
    }

    void loadCap() {
        readCap(act, n -> {
            limit.removeAllViews();
            gauge.limit = cap = n;
            update(OdCmd.snap(act));
            if (cap <= 0) { limit.addView(OdKit.body(act, "The car didn't report a charge limit.", 14, Th.SUB)); return; }
            slider(act, limit, cap, v -> writeCap(this, v, this::loadCap));
        });
    }

    static final class Gauge extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Double soc;
        String kw = "";
        int limit = -1;
        Gauge(Context c) { super(c); }
        void set(Double soc, String kw) { this.soc = soc; this.kw = kw; setContentDescription((soc == null ? "–" : OdKit.fmt0(soc) + "%") + ", " + kw); invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, cx = getWidth() / 2f, cy = getHeight() / 2f + 8 * d, r = Math.min(cx, cy) - 26 * d;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(14 * d); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(Th.veil(0x20)); c.drawArc(cx - r, cy - r, cx + r, cy + r, 135, 270, false, p);
            if (soc != null && soc > 0) { p.setColor(Th.ACCENT); c.drawArc(cx - r, cy - r, cx + r, cy + r, 135, (float) (2.7 * Math.min(100, soc)), false, p); }
            p.setTextAlign(Paint.Align.CENTER);
            if (limit > 0) {
                double a = Math.toRadians(135 + 2.7 * limit);
                float x = (float) Math.cos(a), y = (float) Math.sin(a);
                p.setStrokeWidth(4 * d); p.setColor(Th.AMBER);
                c.drawLine(cx + x * (r - 11 * d), cy + y * (r - 11 * d), cx + x * (r + 11 * d), cy + y * (r + 11 * d), p);
                p.setStyle(Paint.Style.FILL); p.setTypeface(OdKit.font(false)); p.setTextSize(12 * d);
                c.drawText(limit + "%", cx + x * (r + 26 * d), cy + y * (r + 24 * d) + 4 * d, p);
            }
            p.setStyle(Paint.Style.FILL); p.setTypeface(OdKit.font(true));
            p.setColor(Th.TEXT); p.setTextSize(60 * d); c.drawText(soc == null ? "–" : OdKit.fmt0(soc) + "%", cx, cy + 8 * d, p);
            p.setColor(Th.ACCENT); p.setTextSize(24 * d); c.drawText(kw, cx, cy + 46 * d, p);
        }
    }

    static final class Curve extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path line = new Path(), area = new Path();
        Curve(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            p.setStyle(Paint.Style.FILL);
            if (SEEN.size() < 2) { p.setColor(Th.SUB); p.setTextSize(13 * d); c.drawText(Tr.ts("Builds up while this page is open."), 0, h / 2, p); return; }
            float t0 = SEEN.get(0)[0], span = Math.max(1, SEEN.get(SEEN.size() - 1)[0] - t0), max = 1;
            for (float[] f : SEEN) max = Math.max(max, f[1]);
            line.reset();
            for (int i = 0; i < SEEN.size(); i++) {
                float x = (SEEN.get(i)[0] - t0) / span * w, y = h - SEEN.get(i)[1] / max * (h - 4 * d);
                if (i == 0) line.moveTo(x, y); else line.lineTo(x, y);
            }
            area.set(line); area.lineTo(w, h); area.lineTo(0, h); area.close();
            p.setColor(OdKit.alpha(Th.ACCENT, 0x33)); c.drawPath(area, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f * d); p.setColor(Th.ACCENT); c.drawPath(line, p);
        }
    }
}
