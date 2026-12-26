package com.overdrive.remote.alive;

import android.content.SharedPreferences;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;

import org.json.JSONObject;

/**
 * Driving score and savings. From a trip: that trip's score, sprint times and hard starts and stops.
 * Opened on its own: the average score of the last 30 days. Below, what the energy cost next to a
 * petrol car over 7, 30 or 90 days, at the petrol price and use you set.
 */
final class OdSavings extends CarPage {
    /** key in the 30-day answer, key in a trip, what to do about a low one */
    static final String[][] TIPS = {
        {"anticipation", "anticipationScore", "Look further ahead and lift off earlier; braking late costs the most here."},
        {"smoothness", "smoothnessScore", "Press and release the pedal more gently."},
        {"speedDiscipline", "speedDisciplineScore", "Hold a steadier, slightly lower speed on fast roads."},
        {"efficiency", "efficiencyScore", "Shorter bursts of power and milder climate settings use less."},
        {"consistency", "consistencyScore", "Keep the same calm style from trip to trip."}};
    final OdTrip trip;
    int days = 30;

    OdSavings(MainActivity h, OdTrip trip) { super(h, "Driving score and savings"); this.trip = trip; }

    static SharedPreferences sp(MainActivity act) { return act.getSharedPreferences("od_savings", 0); }

    @Override void load() {
        fetch(a -> {
            score(trip != null ? trip.dna : a[1] == null ? null : a[1].optJSONObject("dna"), trip != null);
            money(a[0].optJSONObject("period"));
        }, "/api/trips/summary?days=" + days, "~/api/trips/dna?days=30");
    }

    private void top(android.view.View v, float dp) { getBody().addView(v, OdKit.lpTop(c, -1, -2, dp)); }

    private void score(JSONObject s, boolean one) {
        double sum = 0, worst = 101;
        int n = 0;
        String tip = "Drive a few more trips and the score shows up here.";
        for (String[] t : TIPS) {
            double v = OdKit.optD(s, one ? t[1] : t[0]);
            if (!(v >= 0)) continue;
            sum += v;
            n++;
            if (v < worst) { worst = v; tip = t[2]; }
        }
        double all = OdKit.optD(s, "overall");
        if (!(all >= 0)) all = n == 0 ? -1 : sum / n;
        LinearLayout p = OdKit.panel(c, 16);
        p.setOrientation(LinearLayout.HORIZONTAL);
        p.setGravity(android.view.Gravity.CENTER_VERTICAL);
        OdKit.Ring ring = new OdKit.Ring(c);
        if (all >= 0) ring.set((float) (all / 100), OdKit.fmt0(all));
        p.addView(ring, new LinearLayout.LayoutParams(dp(84), dp(84)));
        LinearLayout t = OdKit.col(c);
        t.setPaddingRelative(dp(16), 0, 0, 0);
        t.addView(OdKit.num(c, one ? "This trip's score" : "Your 30-day score", 16, Th.TEXT));
        t.addView(OdKit.body(c, all >= 85 ? "Very smooth. Keep it up." : tip, 13, Th.SUB), OdKit.lpTop(c, -1, -2, 5));
        p.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        top(p, 8);
        if (!one) return;
        LinearLayout r1 = OdKit.row(c), r2 = OdKit.row(c);
        OdKit.tile(c, r1, "0 – 100 km/h", OdKit.finite(trip.best) ? OdKit.fmt1(trip.best) + " s" : "–", 0);
        OdKit.tile(c, r1, "40 – 80 km/h", OdKit.finite(trip.best4080) ? OdKit.fmt1(trip.best4080) + " s" : "–", 10);
        OdKit.tile(c, r2, "Hard starts", String.valueOf(trip.starts), 0);
        OdKit.tile(c, r2, "Hard stops", String.valueOf(trip.stops), 10);
        top(r1, 10);
        top(r2, 10);
        top(OdKit.cap(c, "Times come from the recorded trip, so they're approximate. A dash means the trip had no such run."), 8);
    }

    static final class Comparison {
        final float price, use;
        final String cur;
        final double km, ev, petrol;
        Comparison(MainActivity act, JSONObject p) {
            SharedPreferences prefs = sp(act);
            price = prefs.getFloat("price", -1f);
            use = prefs.getFloat("use", 7.2f);
            cur = prefs.getString("cur", "$");
            km = p.optDouble("totalDistanceKm", Double.NaN);
            ev = p.optDouble("totalCost", Double.NaN) + p.optDouble("totalFuelCost", Fuel.dmi ? Double.NaN : 0);
            petrol = price > 0 ? km * use / 100 * price : Double.NaN;
        }
        boolean more() { return petrol < ev; }
        String amount() { return OdKit.finite(petrol - ev) ? cur + OdKit.fmt1(Math.abs(petrol - ev)) : "–"; }
    }

    private void money(JSONObject p) {
        top(OdKit.num(c, "Energy and savings", 16, Th.TEXT), 22);
        LinearLayout pills = OdKit.row(c);
        for (final int d : new int[]{7, 30, 90}) {
            TextView b = OdKit.button(c, d + " " + Tr.ts("days"), d == days, v -> { if (days != d) { days = d; load(); } });
            pills.addView(b, pills.getChildCount() == 0 ? new LinearLayout.LayoutParams(0, -2, 1f) : OdKit.weight(c, 8));
        }
        top(pills, 10);
        if (p == null) { note("No trips in this period."); return; }
        Comparison sum = new Comparison(c, p);
        double km = sum.km, kwh = p.optDouble("totalEnergyKwh", 0), ev = sum.ev, petrol = sum.petrol;
        final float price = sum.price, use = sum.use;
        final String cur = sum.cur;
        LinearLayout r1 = OdKit.row(c), r2 = OdKit.row(c);
        OdKit.tile(c, r1, "Distance", OdKit.finite(km) ? Units.dist(c, km) : "–", 0);
        OdKit.tile(c, r1, "Energy", OdKit.fmt0(kwh) + " kWh", 10);
        OdKit.tile(c, r2, "Cost", OdKit.finite(ev) ? cur + OdKit.fmt1(ev) : "–", 0);
        OdKit.tile(c, r2, "Petrol car", OdKit.finite(petrol) ? cur + OdKit.fmt1(petrol) : "–", 10);
        top(r1, 12);
        top(r2, 10);
        boolean more = sum.more();
        LinearLayout s = OdKit.panel(c, 16);
        s.setBackground(OdKit.outline(c, OdKit.alpha(Th.ACCENT, 0x1E), OdKit.alpha(Th.ACCENT, 0x55), 20));
        s.addView(OdKit.cap(c, more ? "Cost more than petrol" : "You saved"));
        s.addView(OdKit.num(c, sum.amount(), 30, more ? Th.AMBER : Th.ACCENT), OdKit.lpTop(c, -2, -2, 5));
        s.addView(OdKit.cap(c, price > 0 ? Tr.ts("Petrol car") + ": " + OdKit.fmt1(use) + " L/100 km · " + cur + String.format(java.util.Locale.getDefault(), "%.2f", price) + "/L" : "Set a petrol price to compare."), OdKit.lpTop(c, -2, -2, 6));
        top(s, 10);
        button("Petrol price and use", 1, "ic_tune", () -> form("Petrol price and use", null, new String[][]{
            {"Petrol price per litre", price > 0 ? String.valueOf(price) : "", "num"}, {"Petrol car, L/100 km", String.valueOf(use), "num"}, {"Currency symbol", cur, ""}}, "Save", v -> {
                float a, b;
                try { a = Float.parseFloat(v[0].trim().replace(',', '.')); b = Float.parseFloat(v[1].trim().replace(',', '.')); } catch (NumberFormatException e) { a = b = -1; }
                if (!(a > 0 && a < 100000 && b > 1 && b < 40)) { say("That number is out of range."); return; }
                String sym = v[2].trim();
                sp(c).edit().putFloat("price", a).putFloat("use", b).putString("cur", sym.isEmpty() || sym.length() > 4 ? cur : sym).apply();
                load();
            }));
        button("Export trips as a spreadsheet", 1, "ux_download", () -> OdKit.csv(c, "Trips", "/api/safekeep/export/trips.csv?days="));
        note("The cost of your car comes from OverDrive, at the rates you set for charging.");
    }
}
