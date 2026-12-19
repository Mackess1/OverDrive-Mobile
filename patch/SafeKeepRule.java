package com.overdrive.remote.alive;

import android.view.View;

import com.overdrive.remote.MainActivity;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** A custom upload rule: network, car, charging, hours, speed and extra conditions. Nothing is sent until Save. */
final class SafeKeepRule extends CarPage {
    static final String[][] WIFI = {{"any", "Any Wi-Fi"}, {"home", "Home Wi-Fi only"}, {"off", "Never"}},
        MOBILE = {{"off", "Never"}, {"snapshots", "Snapshots only"}, {"on", "Everything"}},
        CAR = {{"any", "Any time"}, {"parked", "Parked"}, {"driving", "Driving"}},
        LOGIC = {{"AND", "All conditions"}, {"OR", "Any condition"}},
        DAYS = {{"monday", "Monday"}, {"tuesday", "Tuesday"}, {"wednesday", "Wednesday"}, {"thursday", "Thursday"}, {"friday", "Friday"}, {"saturday", "Saturday"}, {"sunday", "Sunday"}},
        SAME = {{"eq", "is"}, {"neq", "is not"}},
        MORE = {{"eq", "="}, {"neq", "≠"}, {"gt", ">"}, {"gte", "≥"}, {"lt", "<"}, {"lte", "≤"}};
    /** type, name, kind (enum, text, time or number), then lowest, highest and unit for numbers */
    static final String[][] COND = {{"locationZone", "Place", "text"}, {"batteryLevel", "Battery", "num", "0", "100", "%"}, {"power", "Car power", "enum"}, {"gear", "Gear", "enum"},
        {"speed", "Speed", "num", "0", "200", "km/h"}, {"chargingState", "Charging", "enum"}, {"wifiState", "Wi-Fi", "enum"}, {"wifiSsid", "Wi-Fi name", "text"},
        {"time", "Time of day", "time"}, {"day", "Day", "enum"}, {"aux12vVoltage", "12 V battery", "num", "9", "16", "V"}};

    interface Save { void on(JSONObject rule); }

    private final JSONObject rule;
    private final Save save;

    SafeKeepRule(MainActivity h, JSONObject old, Save save) {
        super(h, "Custom rule");
        JSONObject r;
        try { r = new JSONObject(old == null ? "{}" : old.toString()); } catch (JSONException e) { r = new JSONObject(); }
        if (!"custom".equals(r.optString("preset"))) {
            boolean snap = r.optJSONObject("network") != null && "snapshots".equals(r.optJSONObject("network").optString("mobile"));
            r = o("preset", "custom", "network", o("wifi", "any", "mobile", snap ? "snapshots" : "off"), "vehicle", "any", "charging", "any");
        }
        rule = r;
        this.save = save;
    }

    static String[][] values(String type) {
        switch (type) {
            case "power": return new String[][]{{"off", "Off"}, {"acc", "Accessory"}, {"on", "On"}};
            case "gear": return new String[][]{{"p", "P"}, {"r", "R"}, {"n", "N"}, {"d", "D"}};
            case "chargingState": return new String[][]{{"on", "Charging"}, {"off", "Not charging"}};
            case "wifiState": return new String[][]{{"on", "Connected"}, {"off", "Disconnected"}};
            default: return DAYS;
        }
    }

    static String[] def(String type) { for (String[] x : COND) if (x[0].equals(type)) return x; return null; }

    static String hm(int min) { return String.format(java.util.Locale.US, "%02d:%02d", min / 60 % 24, min % 60); }

    /** Minutes after midnight, or -1 when it isn't a time. */
    static int minutes(String s) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2})[:.](\\d{2})").matcher(s.trim());
        if (!m.matches()) return -1;
        int h = Integer.parseInt(m.group(1)), n = Integer.parseInt(m.group(2));
        return h < 24 && n < 60 ? h * 60 + n : -1;
    }

    private void set(JSONObject j, String k, Object v) { try { if (v == null) j.remove(k); else j.put(k, v); } catch (JSONException e) { throw new IllegalArgumentException(e); } load(); }

    private JSONObject net() {
        JSONObject n = rule.optJSONObject("network");
        if (n == null) { n = o("wifi", "any", "mobile", "off"); try { rule.put("network", n); } catch (JSONException e) { throw new IllegalArgumentException(e); } }
        return n;
    }

    private void time(String t, int now, final N n) {
        form(t, null, new String[][]{{"Time (HH:MM)", hm(now), ""}}, "OK", v -> { int m = minutes(v[0]); if (m < 0) say("Enter a time like 22:30"); else n.on(m); });
    }

    @Override void load() {
        final int y = getScroll().getScrollY();
        getBody().removeAllViews();
        List<View> rows = new ArrayList<>();
        rows.add(pick("Wi-Fi", null, WIFI, net().optString("wifi", "any"), x -> set(net(), "wifi", x)));
        rows.add(pick("Mobile data", null, MOBILE, net().optString("mobile", "off"), x -> set(net(), "mobile", x)));
        rows.add(pick("Car", null, CAR, rule.optString("vehicle", "any"), x -> set(rule, "vehicle", x)));
        rows.add(sw("Only while charging", null, "only".equals(rule.optString("charging")), on -> set(rule, "charging", on ? "only" : "any")));
        rows.add(num("Speed limit", "0 means no limit", rule.optDouble("maxMbps", 0), "Mbps", 0, 1000, x -> set(rule, "maxMbps", Double.parseDouble(x))));
        part("When to upload", rows);

        final JSONObject w = rule.optJSONObject("window");
        rows = new ArrayList<>();
        rows.add(sw("Only at certain hours", null, w != null, on -> set(rule, "window", on ? o("from", 0, "to", 360, "days", new JSONArray()) : null)));
        if (w != null) {
            rows.add(row("From", null, null, Th.ACCENT, hm(w.optInt("from")), () -> time("From", w.optInt("from"), m -> set(w, "from", m))));
            rows.add(row("To", null, null, Th.ACCENT, hm(w.optInt("to")), () -> time("To", w.optInt("to"), m -> set(w, "to", m))));
            final List<String> days = strings(w.optJSONArray("days"));
            StringBuilder b = new StringBuilder();
            for (String[] d : DAYS) if (days.contains(d[0])) b.append(b.length() > 0 ? ", " : "").append(Tr.ts(d[1]));
            rows.add(row("Days", b.length() == 0 ? Tr.ts("Every day") : b.toString(), null, () -> days(w, days)));
        }
        part("Hours", rows);

        rows = new ArrayList<>();
        JSONObject a = rule.optJSONObject("advanced");
        final List<JSONObject> l = list(a == null ? null : a.optJSONArray("conditions"));
        for (int i = 0; i < l.size(); i++) { final int at = i; final JSONObject x = l.get(i); rows.add(row(words(x), null, null, () ->
            choose(words(x), new String[][]{{"edit", "Change"}, {"remove", "Remove"}}, "", k -> { if ("edit".equals(k)) edit(l, at, x.optString("type")); else { l.remove(at); put(l); } }))); }
        if (l.size() > 1) rows.add(pick("Match", null, LOGIC, a.optString("logic", "AND"), x -> set(rule.optJSONObject("advanced"), "logic", x)));
        rows.add(row("Add a condition", "For example, only at Home or above 30% battery", "ux_add", () -> {
            String[][] t = new String[COND.length][];
            for (int i = 0; i < t.length; i++) t[i] = new String[]{COND[i][0], COND[i][1]};
            choose("Add a condition", t, "", k -> edit(l, -1, k));
        }));
        part("Extra conditions", rows);
        button("Save", 0, "ux_check", () -> { save.on(rule); getHost().pop(); });
        getScroll().post(() -> getScroll().scrollTo(0, y));
    }

    private void days(final JSONObject w, List<String> cur) {
        String[] n = new String[7];
        final boolean[] on = new boolean[7];
        for (int i = 0; i < 7; i++) { n[i] = Tr.ts(DAYS[i][1]); on[i] = cur.isEmpty() || cur.contains(DAYS[i][0]); }
        Tr.show(new android.app.AlertDialog.Builder(c, THEME).setTitle("Days").setMultiChoiceItems(n, on, (d, i, v) -> on[i] = v).setNegativeButton("Cancel", null).setPositiveButton("OK", (d, x) -> {
            JSONArray a = new JSONArray();
            for (int i = 0; i < 7; i++) if (on[i]) a.put(DAYS[i][0]);
            if (a.length() == 0) { say("Choose at least one"); return; }
            set(w, "days", a.length() == 7 ? new JSONArray() : a);
        }));
    }

    private static String words(JSONObject x) {
        String[] d = def(x.optString("type"));
        if (d == null) return x.optString("type") + " " + nameOf(MORE, x.optString("comparator", "eq")) + " " + x.optString("value");
        boolean same = "enum".equals(d[2]) || "text".equals(d[2]);
        String v = "enum".equals(d[2]) ? Tr.ts(nameOf(values(d[0]), x.optString("value"))) : "time".equals(d[2]) ? hm(x.optInt("value")) : "aux12vVoltage".equals(d[0]) ? x.optInt("value") / 10.0 + " V"
            : "num".equals(d[2]) ? x.optInt("value") + " " + d[5] : x.optString("value");
        return Tr.ts(d[1]) + " " + Tr.ts(nameOf(same ? SAME : MORE, x.optString("comparator", "eq"))) + " " + v;
    }

    private void put(List<JSONObject> l) {
        JSONObject a = rule.optJSONObject("advanced");
        set(rule, "advanced", l.isEmpty() ? null : o("logic", a == null ? "AND" : a.optString("logic", "AND"), "conditions", new JSONArray(l)));
    }

    /** at -1 adds. The comparison first, then the value. */
    private void edit(final List<JSONObject> l, final int at, final String type) {
        final String[] d = def(type);
        if (d == null) { say("This condition can only be removed here."); return; }
        boolean same = "enum".equals(d[2]) || "text".equals(d[2]);
        choose(d[1], same ? SAME : MORE, "", cmp -> {
            if ("enum".equals(d[2])) choose(d[1], values(type), "", v -> done(l, at, type, cmp, v));
            else if ("time".equals(d[2])) time(d[1], 0, m -> done(l, at, type, cmp, m));
            else if ("text".equals(d[2])) form(d[1], "locationZone".equals(type) ? "The name of a safe location, for example Home." : null, new String[][]{{d[1], "locationZone".equals(type) ? "Home" : "", ""}}, "OK",
                v -> { if (v[0].trim().isEmpty()) say("Enter a name"); else done(l, at, type, cmp, v[0].trim()); });
            else form(d[1], d[3] + " – " + d[4] + " " + d[5], new String[][]{{d[1], "", "num"}}, "OK", v -> {
                double n;
                try { n = Double.parseDouble(v[0].trim().replace(',', '.')); } catch (NumberFormatException e) { n = Double.NaN; }
                if (!(n >= Integer.parseInt(d[3]) && n <= Integer.parseInt(d[4]))) { say("That number is out of range."); return; }
                done(l, at, type, cmp, (int) Math.round("aux12vVoltage".equals(type) ? n * 10 : n)); // the car counts tenths of a volt
            });
        });
    }

    private void done(List<JSONObject> l, int at, String type, String cmp, Object v) {
        JSONObject x = o("type", type, "comparator", cmp, "value", v);
        if ("speed".equals(type)) try { x.put("variables", o("units", "kmph")); } catch (JSONException e) { throw new IllegalArgumentException(e); }
        if (at < 0) l.add(x); else l.set(at, x);
        put(l);
    }
}
