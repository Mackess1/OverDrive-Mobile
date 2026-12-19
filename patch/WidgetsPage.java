package com.overdrive.remote.alive;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.api.Api;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import kotlin.Unit;

/**
 * Widget builder: your own widgets for the car's screen. Show, hide or delete any of them, add a
 * ready-made one, or make one from a gauge and up to four readings. A widget made elsewhere, or
 * changed on the car since, can't be edited here: this editor would drop the parts it doesn't know.
 */
final class WidgetsPage extends CarPage {
    static final String[][] SIZES = {{"small", "Small"}, {"medium", "Medium"}, {"wide", "Wide"}};
    static final String[][] READY = {{"charge-ring", "Charge ring"}, {"tyres-regen", "Tyres & regen"}, {"hazard-ahead", "Hazard ahead"}, {"battery-pack", "Battery pack"},
        {"speed-power", "Speed & power"}, {"efficiency", "Trip efficiency"}, {"battery-rebuilt", "Battery cell"}};

    WidgetsPage(MainActivity h) { super(h, "Widget builder"); }

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("od_widgets", 0); }

    /** What this phone made the widget from, or null when it wasn't this phone or the car's copy has changed. */
    static JSONObject spec(Context c, JSONObject w) {
        try {
            String s = sp(c).getString(w.optString("id"), null);
            JSONObject j = s == null ? null : new JSONObject(s);
            return j != null && String.valueOf(w.optJSONObject("doc")).equals(j.optString("doc")) ? j : null;
        } catch (JSONException e) { return null; }
    }

    @Override public void onShown() { if (getBody().getChildCount() > 0) load(); }

    @Override void load() {
        fetch("/api/widgets/custom", d -> {
            List<JSONObject> l = list(d.optJSONArray("widgets"));
            List<View> rows = new ArrayList<>();
            for (final JSONObject w : l) {
                JSONObject doc = w.optJSONObject("doc") == null ? new JSONObject() : w.optJSONObject("doc");
                final boolean on = w.optBoolean("shown");
                rows.add(row(doc.optString("name", "Widget"), Tr.ts(nameOf(SIZES, doc.optString("size"))), "ux_widgets", on ? Th.ACCENT : Th.SUB, Tr.ts(on ? "Shown" : "Hidden"), () -> menu(w, on)));
            }
            part("Your widgets", rows);
            if (rows.isEmpty()) note("No widgets of your own yet.");
            JSONObject lim = d.optJSONObject("limits");
            if (lim == null || l.size() < lim.optInt("maxWidgets", 32)) {
                button("Make a widget", 0, "ux_add", () -> push(new Edit(c, null, null)));
                button("Add a ready-made one", 1, "ux_download", () -> choose("Add a ready-made one", READY, "", this::ready));
            } else note("The car is full. Delete a widget to make another.");
            button("Where they show on the car", 1, "ic_tune", () -> push(new GlassPage(c)));
        });
    }

    private void menu(final JSONObject w, final boolean on) {
        final String id = w.optString("id");
        final JSONObject spec = spec(c, w);
        List<String[]> l = new ArrayList<>();
        if (spec != null) l.add(new String[]{"edit", "Edit"});
        l.add(new String[]{"show", on ? "Hide on the car" : "Show on the car"});
        l.add(new String[]{"delete", "Delete"});
        choose(w.optJSONObject("doc") == null ? "Widget" : w.optJSONObject("doc").optString("name", "Widget"), l.toArray(new String[0][]), "", k -> {
            if ("edit".equals(k)) push(new Edit(c, id, spec));
            else if ("show".equals(k)) send("/api/widgets/custom/" + Uri.encode(id) + "/show", o("shown", !on), j -> load());
            else ask("Delete this widget?", "It is removed from the car and can't be restored.", "Delete", true, () -> request(this, "DELETE", id, null, j -> { sp(c).edit().remove(id).apply(); load(); }));
        });
    }

    private void ready(final String name) {
        get("/shared/widget-builder/templates/" + name + ".json", (j, e) -> {
            if (j == null || j.optJSONArray("layers") == null) { say("This car's OverDrive doesn't have that widget"); return Unit.INSTANCE; }
            final String id = newId();
            request(this, "PUT", id, j, r -> send("/api/widgets/custom/" + id + "/show", o("shown", true), x -> { say("Added to the car"); load(); }));
            return Unit.INSTANCE;
        });
    }

    static String newId() { return "phone-" + Long.toString(System.currentTimeMillis(), 36); }

    private static JSONObject exchange(Api api, String method, String id, JSONObject doc) throws IOException {
        api.get("/api/widgets/custom", 10000); // finds which of the car's addresses answers
        HttpURLConnection h = OdKit.open(api, method, "/api/widgets/custom/" + Uri.encode(id));
        try {
            if (doc != null) {
                h.setDoOutput(true);
                h.setRequestProperty("Content-Type", "application/json");
                try (java.io.OutputStream s = h.getOutputStream()) { s.write(o("doc", doc).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
            }
            int code = h.getResponseCode();
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            try (java.io.InputStream in = code < 400 ? h.getInputStream() : h.getErrorStream()) {
                byte[] buf = new byte[8192];
                if (in != null) for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            }
            try { return new JSONObject(b.toString("UTF-8")); } catch (JSONException e) { throw new IOException("HTTP " + code); }
        } finally { h.disconnect(); }
    }

    /** The car's reply in a form the page understands; PUT and DELETE aren't in the app's own request helper. */
    static void request(final CarPage p, final String method, final String id, final JSONObject doc, final J ok) {
        p.bg(api -> { try { return exchange(api, method, id, doc); } catch (IOException e) { return null; }
        }, (r, e) -> {
            JSONObject j = r instanceof JSONObject ? (JSONObject) r : null;
            if (j == null) p.say("Couldn't reach the car");
            else if (!j.optBoolean("success")) p.say(why(j));
            else try { ok.on(j); } catch (JSONException x) { p.load(); }
            return Unit.INSTANCE;
        });
    }

    // ------------------------------------------------------------ the editor

    static final class Edit extends CarPage {
        static final String[][] SHAPES = {{"ring", "Ring"}, {"bar", "Bar"}},
            COLORS = {{"glowAccent", "The car's accent"}, {"glowGood", "Green"}, {"glowWarn", "Amber"}, {"glowDanger", "Red"}};
        final String id;
        final JSONObject spec;
        JSONObject values = new JSONObject(), units = new JSONObject();
        List<JSONObject> signals = new ArrayList<>();

        Edit(MainActivity h, String id, JSONObject old) {
            super(h, id == null ? "Make a widget" : "Edit widget");
            this.id = id == null ? newId() : id;
            JSONObject s = null;
            try { if (old != null) s = new JSONObject(old.toString()); } catch (JSONException e) { /* starts fresh */ }
            spec = s != null ? s : o("name", "My widget", "size", "medium", "shape", "ring", "color", "glowAccent", "main", "soc", "reads", new JSONArray().put("ev_range_km").put("is_charging"));
        }

        void set(String k, Object v) { try { spec.put(k, v); } catch (JSONException e) { throw new IllegalArgumentException(e); } draw(); }

        @Override void load() {
            fetch(a -> {
                signals = new ArrayList<>();
                // these two are codes, not readings
                for (JSONObject s : list(a[0].optJSONArray("signals"))) if (!s.optString("key").matches("hazard_type|hazard_sev")) signals.add(s);
                if (a[0].optJSONObject("units") != null) units = a[0].getJSONObject("units");
                if (a[1] != null && a[1].optJSONObject("values") != null) values = a[1].getJSONObject("values");
                draw();
            }, "/api/widgets/signals", "~/api/widgets/values");
        }

        JSONObject sig(String key) { for (JSONObject s : signals) if (key.equals(s.optString("key"))) return s; return new JSONObject(); }

        String[][] options(boolean gauge) {
            List<String[]> l = new ArrayList<>();
            for (JSONObject s : signals) if (!gauge || "number".equals(s.optString("type")) && s.optDouble("max", 0) > s.optDouble("min", 0)) l.add(new String[]{s.optString("key"), s.optString("label")});
            return l.toArray(new String[0][]);
        }

        void draw() {
            final int y = getScroll().getScrollY();
            getBody().removeAllViews();
            final List<Object[]> items = layers(spec, signals);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(8);
            getBody().addView(new Preview(c, width(spec.optString("size")), items, values, units, spec.optString("color")), lp);
            note("With the car's readings now. A dash means the car has no reading.");

            List<View> rows = new ArrayList<>();
            rows.add(row("Name", null, null, Th.ACCENT, spec.optString("name"), () -> form("Name", null, new String[][]{{"Name", spec.optString("name"), ""}}, "OK", v -> {
                String n = v[0].trim();
                if (n.isEmpty() || n.length() > 40) say("Enter a name of up to 40 characters"); else set("name", n); })));
            rows.add(pick("Size", null, SIZES, spec.optString("size"), x -> set("size", x)));
            rows.add(pick("Gauge", null, SHAPES, spec.optString("shape"), x -> set("shape", x)));
            rows.add(pick("The gauge shows", null, options(true), spec.optString("main"), x -> set("main", x)));
            rows.add(pick("Colour", null, COLORS, spec.optString("color"), x -> set("color", x)));
            part("Widget", rows);

            rows = new ArrayList<>();
            final List<String> reads = strings(spec.optJSONArray("reads"));
            final int max = reads(spec);
            for (int i = 0; i < Math.min(max, reads.size()); i++) {
                final int at = i;
                rows.add(row(sig(reads.get(i)).optString("label", reads.get(i)), null, null, () -> choose("Reading", new String[][]{{"change", "Change"}, {"remove", "Remove"}}, "", k -> {
                    if ("remove".equals(k)) { reads.remove(at); set("reads", new JSONArray(reads)); }
                    else choose("Reading", options(false), reads.get(at), x -> { reads.set(at, x); set("reads", new JSONArray(reads)); });
                })));
            }
            if (reads.size() < max) rows.add(row("Add a reading", null, "ux_add", () -> choose("Add a reading", options(false), "", x -> { reads.add(x); set("reads", new JSONArray(reads)); })));
            part("Readings beside it", rows);
            button("Save and show on the car", 0, "ux_check", this::save);
            getScroll().post(() -> getScroll().scrollTo(0, y));
        }

        void save() {
            request(this, "PUT", id, doc(spec, signals), r -> {
                JSONObject s = new JSONObject(spec.toString());
                s.put("doc", String.valueOf(r.optJSONObject("doc")));
                sp(c).edit().putString(id, s.toString()).apply();
                send("/api/widgets/custom/" + id + "/show", o("shown", true), j -> { say("Saved on the car"); getHost().pop(); });
            });
        }
    }

    // ------------------------------------------------------------ the car's widget format

    static int width(String size) { return "small".equals(size) ? 272 : "wide".equals(size) ? 520 : 400; }

    /** How many readings fit beside the gauge. */
    static int reads(JSONObject spec) {
        int w = width(spec.optString("size"));
        return "bar".equals(spec.optString("shape")) ? w == 272 ? 2 : w == 400 ? 3 : 4 : w == 272 ? 2 : 4;
    }

    /** A reading as the car writes it: the text template, its unit, and how many decimals. */
    static String[] show(JSONObject s) {
        String k = s.optString("key");
        if ("bool".equals(s.optString("type"))) return new String[]{"=!known(" + k + ") ? '–' : " + k + " ? 'Yes' : 'No'", "", "0"};
        switch (s.optString("unit")) {
            case "km": return new String[]{"{dist(" + k + ")}", "=dist_unit", "0"};
            case "km/h": return new String[]{"{dist(" + k + ")}", "=speed_unit", "0"};
            case "bar": return new String[]{"{tyre(" + k + ")}", "=tyre_unit", "1"};
            case "Wh/km": return new String[]{"{consumption(" + k + "):1}", "=consumption_unit", "1"};
            case "currency": return new String[]{"{" + k + ":2}", "=currency", "2"};
            case "kW": case "kWh": return new String[]{"{" + k + ":1}", s.optString("unit"), "1"};
            default: return new String[]{"{" + k + "}", s.optString("unit"), "0"};
        }
    }

    /** Pairs of {layer as the car stores it, the signal it shows or null for a fixed word}. */
    static List<Object[]> layers(JSONObject spec, List<JSONObject> signals) {
        List<Object[]> l = new ArrayList<>();
        JSONObject main = null;
        for (JSONObject s : signals) if (s.optString("key").equals(spec.optString("main"))) main = s;
        if (main == null) return l;
        int w = width(spec.optString("size"));
        boolean bar = "bar".equals(spec.optString("shape"));
        double lo = main.optDouble("min", 0), hi = main.optDouble("max", 100);
        String v = "=(" + main.optString("key") + " - " + num(lo) + ") / " + num(hi - lo);
        String[] m = show(main);
        String title = plain(spec.optString("name"));
        if (bar) {
            l.add(new Object[]{text(26, 38, 15, title, "", "left", "text2"), null});
            l.add(new Object[]{text(26, 84, 36, m[0], m[1], "left", "text"), main});
            l.add(new Object[]{CarPage.o("type", "bar", "name", "Gauge", "x", 26, "y", 98, "w", w - 52, "h", 9, "value", v, "color", spec.optString("color"), "track", "etch", "glow", 0.8, "motion", "liquid"), main});
        } else {
            l.add(new Object[]{CarPage.o("type", "ring", "name", "Gauge", "cx", 80, "cy", 92, "r", 54, "width", 12, "start", 135, "sweep", 270, "value", v, "color", spec.optString("color"), "track", "etch", "glow", 1, "motion", "liquid"), main});
            l.add(new Object[]{text(80, 101, 28, m[0], "%".equals(m[1]) ? "%" : "", "center", "text"), main});
            l.add(new Object[]{text(80, 148, 13, title, "", "center", "text3"), null});
        }
        List<String> reads = CarPage.strings(spec.optJSONArray("reads"));
        int n = Math.min(reads(spec), reads.size()), cols = bar ? Math.max(1, n) : w == 272 ? 1 : 2, x0 = bar ? 26 : 162, step = (w - x0 - 14) / cols;
        for (int i = 0; i < n; i++) for (JSONObject s : signals) if (s.optString("key").equals(reads.get(i))) {
            int x = x0 + i % cols * step, y = bar ? 134 : 48 + i / cols * 68;
            String[] t = show(s);
            l.add(new Object[]{text(x, y, 12, plain(s.optString("label")), "", "left", "text3"), null});
            l.add(new Object[]{text(x, y + 26, 21, t[0], t[1], "left", "text"), s});
        }
        return l;
    }

    static JSONObject doc(JSONObject spec, List<JSONObject> signals) {
        JSONArray a = new JSONArray();
        for (Object[] x : layers(spec, signals)) a.put(x[0]);
        return CarPage.o("format", 1, "name", spec.optString("name"), "size", spec.optString("size"), "about", "", "layers", a);
    }

    private static JSONObject text(int x, int y, int size, String text, String unit, String align, String color) {
        return CarPage.o("type", "text", "name", "Text", "x", x, "y", y, "size", size, "weight", 600, "text", text, "unit", unit, "align", align, "color", color);
    }

    /** Words, not an expression: the car reads a leading = and anything in braces as a formula. */
    static String plain(String s) { return s.replaceAll("[{}]", "").replaceAll("^[=\\s]+", ""); }

    static String num(double v) { return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v); }

    /** Draws the same layers the car gets, at the same positions. */
    static final class Preview extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int w;
        final List<Object[]> items;
        final JSONObject values, units;
        final int accent;

        Preview(Context c, int w, List<Object[]> items, JSONObject values, JSONObject units, String color) {
            super(c);
            this.w = w;
            this.items = items == null ? Collections.<Object[]>emptyList() : items;
            this.values = values;
            this.units = units;
            accent = "glowGood".equals(color) ? 0xFF4ADE80 : "glowWarn".equals(color) ? 0xFFFFB547 : "glowDanger".equals(color) ? 0xFFFF6B6B : 0xFF35E0D0;
        }

        @Override protected void onMeasure(int a, int b) { int x = MeasureSpec.getSize(a); setMeasuredDimension(x, (int) (184 * scale(x))); }

        float scale(int x) { return Math.min(x / (float) w, getResources().getDisplayMetrics().density * 1.2f); }

        String words(JSONObject s) {
            String k = s.optString("key"), u = s.optString("unit");
            if (values.isNull(k)) return "–";
            if ("bool".equals(s.optString("type"))) return Tr.ts(values.optBoolean(k) ? "Yes" : "No");
            double v = values.optDouble(k);
            if (Double.isNaN(v)) return values.optString(k);
            boolean mi = "mi".equals(units.optString("distance"));
            String t = units.optString("tyre", "psi"), d = show(s)[2];
            if (u.equals("km") || u.equals("km/h")) v = mi ? v * 0.621371 : v;
            else if (u.equals("Wh/km")) v = mi ? v * 0.1609344 : v / 10;
            else if (u.equals("bar")) { v = "kpa".equals(t) ? v * 100 : "bar".equals(t) ? v : v * 14.5038; if (!"bar".equals(t)) d = "0"; }
            u = u.equals("km") ? mi ? "mi" : "km" : u.equals("km/h") ? mi ? "mph" : "km/h" : u.equals("Wh/km") ? mi ? "kWh/100 mi" : "kWh/100 km" : u.equals("bar") ? "kpa".equals(t) ? "kPa" : t : u.equals("currency") ? "" : u;
            return String.format(java.util.Locale.getDefault(), "%." + d + "f", v) + (u.isEmpty() ? "" : (u.equals("%") ? "" : " ") + u);
        }

        @Override protected void onDraw(Canvas c) {
            float k = scale(getWidth());
            c.translate((getWidth() - w * k) / 2, 0);
            c.scale(k, k);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF141C24); // the car's night glass, whatever the phone's theme
            c.drawRoundRect(0, 0, w, 184, 26, 26, p);
            for (Object[] x : items) {
                JSONObject l = (JSONObject) x[0], s = (JSONObject) x[1];
                String type = l.optString("type");
                if ("text".equals(type)) {
                    p.setStyle(Paint.Style.FILL);
                    p.setTypeface(OdKit.font(true));
                    p.setTextSize(l.optInt("size"));
                    p.setTextAlign("center".equals(l.optString("align")) ? Paint.Align.CENTER : Paint.Align.LEFT);
                    String col = l.optString("color");
                    p.setColor("text".equals(col) ? 0xFFF2F6FA : "text2".equals(col) ? 0xFFB4C0CC : 0xFF8896A4);
                    String t = s == null ? l.optString("text") : words(s);
                    if (s != null && l.optString("unit").isEmpty() && t.indexOf(' ') > 0) t = t.substring(0, t.indexOf(' '));
                    c.drawText(t, l.optInt("x"), l.optInt("y"), p);
                    continue;
                }
                double lo = s.optDouble("min", 0), v = values.optDouble(s.optString("key"), lo);
                float f = (float) Math.max(0, Math.min(1, (v - lo) / Math.max(1e-6, s.optDouble("max", 100) - lo)));
                if (Float.isNaN(f)) f = 0;
                if ("bar".equals(type)) {
                    float bx = l.optInt("x"), by = l.optInt("y"), bw = l.optInt("w"), bh = l.optInt("h");
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(0x33FFFFFF); c.drawRoundRect(bx, by, bx + bw, by + bh, bh, bh, p);
                    p.setColor(accent); if (f > 0) c.drawRoundRect(bx, by, bx + Math.max(bh, bw * f), by + bh, bh, bh, p);
                } else {
                    float cx = l.optInt("cx"), cy = l.optInt("cy"), r = l.optInt("r");
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(l.optInt("width")); p.setStrokeCap(Paint.Cap.ROUND);
                    p.setColor(0x33FFFFFF); c.drawArc(cx - r, cy - r, cx + r, cy + r, 135, 270, false, p);
                    p.setColor(accent); if (f > 0) c.drawArc(cx - r, cy - r, cx + r, cy + r, 135, 270 * f, false, p);
                }
            }
        }
    }
}
