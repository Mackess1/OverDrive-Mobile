package com.overdrive.remote.alive;

import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.pages.ChargingPage;
import com.overdrive.remote.ux.Page;

import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Battery report: health, cells, 12 V, average use, drain while parked and the last charges. Shares as a PDF. */
final class OdBattery extends OdPage {
    static final String[] ROWS = {"Charge now", "Cell voltage", "Cell temperature", "Pack voltage", "12 V battery", "Average use", "Drain while parked"};
    final Page original;
    final Map<String, TextView> vals = new LinkedHashMap<>();
    OdKit.Ring ring;
    TextView health;
    LinearLayout charges;

    OdBattery(MainActivity h, Page original) { super(h); this.original = original; }

    @Override public String getTitle() { return Tr.ts("Battery report"); }

    @Override void fill(LinearLayout c) {
        LinearLayout head = OdKit.row(act);
        head.addView(OdKit.cap(act, DateFormat.getDateInstance(DateFormat.LONG).format(new Date())), new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(OdKit.button(act, "Share as PDF", true, v -> OdKit.share(act, "Battery-report.pdf", "application/pdf", this::pdf)));
        c.addView(head);

        LinearLayout hp = OdKit.panel(act, 16);
        hp.setOrientation(LinearLayout.HORIZONTAL);
        hp.setGravity(android.view.Gravity.CENTER_VERTICAL);
        ring = new OdKit.Ring(act);
        hp.addView(ring, new LinearLayout.LayoutParams(dp(76), dp(76)));
        LinearLayout ht = OdKit.col(act);
        ht.setPaddingRelative(dp(16), 0, 0, 0);
        ht.addView(OdKit.num(act, "Battery health", 16, Th.TEXT));
        health = OdKit.cap(act, "Waiting for the car's estimate");
        ht.addView(health, OdKit.lpTop(act, -1, -2, 5));
        hp.addView(ht, new LinearLayout.LayoutParams(0, -2, 1f));
        add(hp, 14);

        LinearLayout g = OdKit.panel(act, 16);
        for (String k : ROWS) vals.put(k, line(g, k, "–"));
        add(g, 12);

        add(OdKit.num(act, "Last charges", 15, Th.TEXT), 20);
        charges = OdKit.panel(act, 16);
        charges.addView(OdKit.body(act, "Loading…", 14, Th.SUB));
        add(charges, 8);

        TextView all = OdKit.button(act, "All charges", false, v -> pushRaw(new ChargingPage(act)));
        add(original == null ? all : OdKit.pair(act, all, OdKit.button(act, "Battery settings", false, v -> pushRaw(original))), 14);
        add(OdKit.button(act, "Export charges as a spreadsheet", false, v -> OdKit.csv(act, "Charges", "/api/charging/export/sessions.csv?days=")), 10);
        load();
    }

    TextView line(LinearLayout to, String label, String value) {
        LinearLayout r = OdKit.row(act);
        r.setMinimumHeight(dp(38));
        r.addView(OdKit.body(act, label, 13, Th.SUB), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = OdKit.num(act, value, 14, Th.TEXT);
        r.addView(v);
        to.addView(r);
        return v;
    }

    void set(String k, String v) { vals.get(k).setText(v); }

    @Override public void onRefresh() { load(); }

    void load() {
        OdKit.get(act, "/api/performance/battery?hours=24&points=2", 15000, j -> {
            JSONObject cur = j == null ? null : j.optJSONObject("current");
            double soh = OdKit.optD(cur, "soh"), est = OdKit.optD(cur, "estimatedCapacityKwh"), nom = OdKit.optD(cur, "nominalCapacityKwh");
            if (soh > 0) ring.set((float) (soh / 100), OdKit.fmt0(soh) + "%");
            if (est > 0 && nom > 0) health.setText(OdKit.fmt1(est) + " / " + OdKit.fmt1(nom) + " kWh · " + Tr.ts("OverDrive's estimate"));
            else if (soh > 0) health.setText(Tr.ts("OverDrive's estimate"));
            double v = OdKit.optD(cur, "voltage12v"), lo = OdKit.optD(cur, "tempLow"), hi = OdKit.optD(cur, "tempHigh"), soc = OdKit.optD(cur, "soc");
            if (v > 0) set("12 V battery", OdKit.fmt1(v) + " V");
            if (OdKit.finite(lo) && OdKit.finite(hi)) set("Cell temperature", Units.temp(lo) + " – " + Units.tempU(hi));
            if (OdKit.finite(soc)) set("Charge now", OdKit.fmt0(soc) + "%");
        });
        OdKit.get(act, "/api/performance/hv-cells", 15000, j -> {
            double lo = OdKit.optD(j, "cellVoltMin"), hi = OdKit.optD(j, "cellVoltMax"), pv = OdKit.optD(j, "packVolt");
            if (OdKit.finite(lo) && OdKit.finite(hi)) set("Cell voltage", String.format(Locale.getDefault(), "%.3f – %.3f V · %.0f mV", lo, hi, (hi - lo) * 1000));
            if (OdKit.finite(pv)) set("Pack voltage", OdKit.fmt0(pv) + " V");
        });
        OdKit.get(act, "/api/trips/summary?days=30", 15000, j -> {
            JSONObject p = j == null ? null : j.optJSONObject("period");
            double km = OdKit.optD(p, "totalDistanceKm"), kwh = OdKit.optD(p, "totalEnergyKwh");
            if (km > 1 && kwh > 0) set("Average use", use(kwh / km * 100) + " · " + Tr.ts("30 days"));
        });
        OdKit.get(act, "/api/performance/parking-delta?maxAgeHours=72", 15000, j -> {
            double d = OdKit.optD(j, "deltaSoc"), min = OdKit.optD(j, "idleMinutes");
            if (j != null && j.optBoolean("available", true) && OdKit.finite(d) && min >= 60) set("Drain while parked", OdKit.fmt1(Math.abs(d) / min * 1440) + "% " + Tr.ts("a day"));
        });
        OdKit.get(act, "/api/charging?days=90&limit=5", 15000, j -> {
            charges.removeAllViews();
            List<JSONObject> l = CarPage.list(j == null ? null : j.optJSONArray("sessions"));
            for (JSONObject x : l.subList(0, Math.min(5, l.size()))) {
                long at = (long) OdKit.optD(x, "startTime", "start", "timestamp");
                double kwh = OdKit.optD(x, "energyKwh", "energyAddedKwh", "energyAdded", "kwh"), kw = OdKit.optD(x, "avgPowerKw", "avgPower", "averagePower");
                double a = OdKit.optD(x, "socStart", "startSoc"), b = OdKit.optD(x, "socEnd", "endSoc");
                line(charges, at > 0 ? DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(at)) : "–",
                    (OdKit.finite(kwh) ? OdKit.fmt1(kwh) + " kWh" : "–") + (OdKit.finite(a) && OdKit.finite(b) ? " · " + OdKit.fmt0(a) + "–" + OdKit.fmt0(b) + "%" : "") + (kw > 0 ? " · " + OdKit.fmt0(kw) + " kW" : ""));
            }
            if (l.isEmpty()) charges.addView(OdKit.body(act, j == null ? "Couldn't reach the car." : "No charging sessions in this period", 14, Th.SUB));
        });
    }

    /** kWh per 100 km, or per 100 miles when the app shows miles. */
    static String use(double per100km) { return Units.miles(null) ? OdKit.fmt1(per100km * 1.609344) + " kWh/100 mi" : OdKit.fmt1(per100km) + " kWh/100 km"; }

    /** One A4 page with what is on the screen. */
    void pdf(java.io.OutputStream out) throws java.io.IOException {
        PdfDocument doc = new PdfDocument();
        try {
            PdfDocument.Page pg = doc.startPage(new PdfDocument.PageInfo.Builder(595, 842, 1).create());
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            int[] y = {70};
            put(pg, p, y, Tr.ts("Battery report"), null, 24);
            String name = "";
            try { name = com.overdrive.remote.VehicleProfile.INSTANCE.name(act) + " · "; } catch (RuntimeException ignored) { /* no name saved */ }
            put(pg, p, y, name + DateFormat.getDateInstance(DateFormat.LONG).format(new Date()), null, 12);
            y[0] += 16;
            put(pg, p, y, Tr.ts("Battery health"), ring.text, 13);
            put(pg, p, y, health.getText().toString(), null, 10);
            for (Map.Entry<String, TextView> e : vals.entrySet()) put(pg, p, y, Tr.ts(e.getKey()), e.getValue().getText().toString(), 13);
            y[0] += 16;
            put(pg, p, y, Tr.ts("Last charges"), null, 15);
            for (int i = 0; i < charges.getChildCount(); i++) if (charges.getChildAt(i) instanceof LinearLayout) {
                LinearLayout r = (LinearLayout) charges.getChildAt(i);
                put(pg, p, y, ((TextView) r.getChildAt(0)).getText().toString(), ((TextView) r.getChildAt(1)).getText().toString(), 12);
            }
            put(pg, p, y, "Overdrive Mobile", null, 9);
            doc.finishPage(pg);
            doc.writeTo(out);
        } finally { doc.close(); }
    }

    static void put(PdfDocument.Page pg, Paint p, int[] y, String a, String b, float size) {
        p.setTextSize(size);
        p.setFakeBoldText(size > 14);
        p.setColor(size < 12 ? 0xFF666666 : 0xFF111111);
        p.setTextAlign(Paint.Align.LEFT);
        pg.getCanvas().drawText(a, 50, y[0], p);
        p.setTextAlign(Paint.Align.RIGHT);
        if (b != null) pg.getCanvas().drawText(b, 545, y[0], p);
        y[0] += Math.round(size * 2);
    }
}
