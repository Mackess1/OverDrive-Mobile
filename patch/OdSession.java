package com.overdrive.remote.alive;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.ux.Page;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** One charge: what it cost, the price behind it, and correcting it. Also fixes what the charge history reads (release.py calls the public methods). */
public final class OdSession extends CarPage {
    private final JSONObject s;
    private final Page original;

    OdSession(MainActivity h, JSONObject s, Page original) { super(h, "Charging session"); this.s = s; this.original = original; }

    @Override void load() {
        getBody().removeAllViews();
        String place = s.optString("location");
        getBody().addView(OdKit.title(c, place.isEmpty() ? type(s) : place), OdKit.lpTop(c, -1, -2, 8));
        note(date(s.optLong("startTime")) + (place.isEmpty() ? "" : " · " + Tr.ts(type(s))));
        LinearLayout p = OdKit.panel(c, 16);
        double cost = OdKit.optD(s, "cost"), rate = OdKit.optD(s, "electricityRate"), kwh = OdKit.optD(s, "energyAdded"), a = OdKit.optD(s, "startSoc"), b = OdKit.optD(s, "endSoc"),
            min = OdKit.optD(s, "durationMinutes"), avg = OdKit.optD(s, "avgPower"), top = OdKit.optD(s, "peakPower"), km = OdKit.optD(s, "rangeGained");
        String cur = s.optString("currency"), tariff = s.isNull("tariffLabel") ? "" : s.optString("tariffLabel");
        OdKit.line(c, p, "Cost", cost >= 0 ? cost(s, cost) : "–");
        if (cost >= 0 && rate >= 0) OdKit.line(c, p, "Price per kWh", OdTrip.money(cur, rate) + (tariff.isEmpty() ? "" : " · " + tariff));
        OdKit.line(c, p, "Energy added", kwh > 0 ? about(s) + OdKit.fmt1(kwh) + " kWh" : "–");
        if (OdKit.finite(a) && OdKit.finite(b)) OdKit.line(c, p, "Battery", OdKit.fmt0(a) + "–" + OdKit.fmt0(b) + "%");
        if (min >= 0) OdKit.line(c, p, "Duration", (int) min / 60 + " h " + (int) min % 60 + " min");
        if (avg > 0) OdKit.line(c, p, "Avg power", OdKit.fmt1(avg) + " kW");
        if (top > 0) OdKit.line(c, p, "Peak", OdKit.fmt1(top) + " kW");
        if (km > 0) OdKit.line(c, p, "Range added", Units.dist(c, km));
        getBody().addView(p, OdKit.lpTop(c, -1, -2, 12));
        if (!about(s).isEmpty()) note("~ means the car estimated the energy.");
        if (s.optLong("id") > 0 && !s.optBoolean("inProgress")) button("Edit cost", 1, "ic_tune", () -> edit(cost));
        button("All details", 1, "ux_info", () -> { Od4.raw = true; try { c.push(original); } finally { Od4.raw = false; } });
    }

    private void edit(double cost) {
        form("Edit cost", Tr.ts("What this charge cost in total. Leave it empty to remove the cost."),
            new String[][]{{"Total cost", cost >= 0 ? String.format(java.util.Locale.ROOT, "%.2f", cost) : "", "num"}}, "Save", v -> {
                double n = typed(v[0]);
                if (Double.isNaN(n)) { say("That number is out of range."); return; }
                send("/api/charging/" + s.optLong("id") + "/cost", o("cost", n), j -> {
                    say("Saved");
                    if (!getAlive() || c.current() != this) return;
                    c.pop();
                    if (c.current() != null) c.current().onRefresh(); // the list and its total have the old cost
                });
            });
    }

    /** What was typed: -1 (the car's word for no cost) when empty, NaN when it isn't a cost. */
    static double typed(String v) {
        v = v.trim().replace(',', '.');
        if (v.isEmpty()) return -1;
        try { double n = Double.parseDouble(v); return n >= 0 && n < 1e8 ? n : Double.NaN; } catch (NumberFormatException e) { return Double.NaN; }
    }

    private static String type(JSONObject s) { return s.opt("isDc") instanceof Boolean ? s.optBoolean("isDc") ? "DC fast charge" : "AC charge" : "Charging"; }

    static String about(JSONObject s) { return s.optBoolean("energyEstimated") || s.optBoolean("energyIncomplete") ? "~" : ""; }

    // ------------------------------------------------------------ the original charge history

    /** The history looks for other names than the car sends for the place and the kind of charge. */
    public static void row(JSONObject s) {
        if (s == null) return;
        try {
            if (!s.isNull("placeLabel")) s.put("location", s.optString("placeLabel"));
            if (s.opt("isDc") instanceof Boolean) s.put("chargeType", s.optBoolean("isDc") ? "DC" : "AC");
        } catch (JSONException ignored) { /* keeps the row as it was */ }
    }

    public static String cost(JSONObject s, double cost) { return about(s) + OdTrip.money(s.optString("currency"), cost); }

    /** The totals of the period, over the list. */
    public static List<View> tiles(Page p, JSONObject s) {
        final MainActivity a = p.getHost();
        List<View> out = new ArrayList<>();
        final double kwh = OdKit.optD(s, "periodEnergyKwh"), cost = OdKit.optD(s, "periodCost"), rate = OdKit.optD(s, "avgCostPerKwh");
        final String about = s.optInt("periodEstimatedSessions") + s.optInt("periodIncompleteSessions") > 0 ? "~" : "";
        tile(a, out, "Energy added", kwh > 0 ? about + OdKit.fmt1(kwh) + " kWh" : "–");
        tile(a, out, "Sessions", String.valueOf(s.optInt("periodSessions")));
        final TextView total = tile(a, out, "Total cost", cost > 0 ? about + OdTrip.money("", cost) : "–"), per = tile(a, out, "Price per kWh", rate > 0 ? about + OdTrip.money("", rate) : "–");
        if (cost > 0) OdKit.get(a, "/api/charging/config", 15000, j -> { // the totals come without a currency
            JSONObject k = j == null ? null : j.optJSONObject("config");
            String cur = k == null ? "" : k.optString("currency");
            total.setText(about + OdTrip.money(cur, cost));
            if (rate > 0) per.setText(about + OdTrip.money(cur, rate));
        });
        return out;
    }

    private static TextView tile(MainActivity a, List<View> out, String label, String value) {
        LinearLayout r = OdKit.row(a);
        out.add(r);
        return OdKit.tile(a, r, label, value, 0);
    }

    /** The export, under the history's own links. */
    public static View footer(Page p, View links) {
        final MainActivity a = p.getHost();
        LinearLayout box = OdKit.col(a);
        box.addView(links);
        box.addView(OdKit.button(a, "Export charges as a spreadsheet", false, v -> OdKit.csv(a, "Charges", "/api/charging/export/sessions.csv?days=")), OdKit.lpTop(a, -1, -2, 12));
        return box;
    }
}
