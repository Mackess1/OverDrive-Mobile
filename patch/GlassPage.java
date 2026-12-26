package com.overdrive.remote.alive;

import android.view.View;

import com.overdrive.remote.MainActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The glass widgets and floating shortcuts OverDrive draws on the car's own screen. */
final class GlassPage extends CarPage {
    static final String[][] ALL = {
        {"battery", "Battery & range", "Charge and range left"}, {"charging", "Charging", "Time to full and the charge limit"},
        {"trip", "Live trip", "Distance, time and efficiency"}, {"drive", "Live drive", "Power, regen and speed over five minutes"},
        {"dynamics", "Drive dynamics", "Speed inside a power ring"}, {"roadsense", "RoadSense", "Speed breakers, potholes and rough road ahead"},
        {"power", "Vehicle power & tyres", "Power flow and tyre pressures"}, {"controls", "Vehicle controls", "Lock, climate, boot, lights and windows, in Park only"},
        {"shortcuts", "Automation shortcuts", "Three keys that each run an automation"}, {"seats", "Seat positions", "Your saved positions, in Park only"}};
    static final String[][] MODE = {{"home", "Home screen only"}, {"global", "Over every app"}};
    static final String[][] POS = {{"bottom-left", "Bottom left"}, {"bottom-center", "Bottom centre"}, {"bottom-right", "Bottom right"},
        {"top-left", "Top left"}, {"top-right", "Top right"}, {"left", "Left edge"}, {"right", "Right edge"}};
    static final String[][] LOOK = {{"auto", "Auto"}, {"night", "Always night"}, {"day", "Always day"}};
    static final String[][] MOTORS = {{"auto", "Auto"}, {"fwd", "Front motor"}, {"rwd", "Rear motor"}, {"awd", "Dual motor"}};

    static final String[][] REAR_SIZE = {{"20", "Small"}, {"25", "Medium"}, {"35", "Large"}}, REAR_AT = {{"tl", "Top left"}, {"tr", "Top right"}};

    GlassPage(MainActivity h) { super(h, "Car screen widgets"); }

    static JSONObject saved(JSONObject d) {
        JSONObject all = d.optJSONObject("config");
        if (all == null) throw new IllegalStateException("no config"); // an error, not "defaults": a list edit would overwrite the car's
        JSONObject g = all.optJSONObject("glassWidgets");
        return g == null ? new JSONObject() : g;
    }
    static List<String> chosen(JSONObject g) {
        return g.optJSONArray("widgets") == null ? new ArrayList<>(Arrays.asList("battery", "charging", "trip", "power")) : strings(g.optJSONArray("widgets"));
    }

    @Override void load() {
        fetch(a -> {
            final JSONObject d = a[0], g = saved(d);
            final boolean on = g.optBoolean("enabled");
            List<View> rows = new ArrayList<>();
            rows.add(sw("Show widgets on screen", null, on, x -> set("enabled", x)));
            rows.add(pick("Where", null, MODE, g.optString("mode", "home"), x -> set("mode", x)));
            rows.add(sw("Floating shortcuts button", "Your automation shortcuts, over any app", g.optBoolean("floatingShortcuts"), x -> set("floatingShortcuts", x)));
            if (a[1] != null && a[1].optBoolean("writable")) rows.add(sw("Screenshot privacy", "Covers private details on the car's screen and web pages. Still check a picture before you share it.", a[1].optBoolean("enabled"),
                x -> send("/api/settings/screenshot-privacy", o("enabled", x), null)));
            part("On the car's screen", rows);

            final List<String> sel = chosen(g);
            rows = new ArrayList<>();
            for (String id : sel) for (String[] w : ALL) if (w[0].equals(id)) rows.add(widget(w, true));
            for (String[] w : ALL) if (!sel.contains(w[0])) rows.add(widget(w, false));
            part("Widgets", rows);
            if (sel.size() > 1) button("Change the order", 1, "ux_list", () -> order(sel));

            rows = new ArrayList<>();
            if (on) rows.add(row("Arrange on screen", "Opens arrange mode on the car's screen: drag them there, then tap Done", "ic_tune", () ->
                send("/api/widgets/arrange", new JSONObject(), j -> say("Arrange mode is open on the car's screen"))));
            JSONObject lay = g.optJSONObject("layout");
            if (lay != null && lay.length() > 0) rows.add(row("Put them back in a row", "Undoes the arrangement made on the car", "ic_refresh", () -> set("layout", new JSONObject())));
            rows.add(pick("Position", null, POS, g.optString("position", "bottom-left"), x -> set("position", x)));
            rows.add(slide("Distance from the side", 0, 600, 4, g.optInt("offsetX", 24), " dp", n -> save("offsetX", n)));
            rows.add(slide("Distance from the top or bottom", 0, 600, 4, g.optInt("offsetY", 24), " dp", n -> save("offsetY", n)));
            rows.add(slide("Size", 60, 130, 5, (int) Math.round(g.optDouble("scale", 1) * 100), "%", n -> save("scale", n / 100.0)));
            part("Placement", rows);

            rows = new ArrayList<>();
            rows.add(pick("Day / night look", null, LOOK, g.optString("theme", "auto"), x -> set("theme", x)));
            rows.add(slide("Glass tint", 70, 95, 1, (int) Math.round(g.optDouble("tint", 0.82) * 100), "%", n -> save("tint", n / 100.0)));
            rows.add(sw("Reduce motion", null, g.optBoolean("reduceMotion"), x -> set("reduceMotion", x)));
            rows.add(pick("Motors", null, MOTORS, g.optString("motors", "auto"), x -> set("motors", x)));
            rows.add(sw("Show charging only while charging", null, g.optBoolean("chargingOnlyWhenActive", true), x -> set("chargingOnlyWhenActive", x)));
            rows.add(sw("Show blind-spot detections", null, g.optBoolean("showBlindSpot", true), x -> set("showBlindSpot", x)));
            rows.add(sw("Altitude and slope on RoadSense", null, g.optBoolean("terrain", true), x -> set("terrain", x)));
            part("Look", rows);

            if (!d.optBoolean("rearViewSupported")) return;
            JSONObject r = d.getJSONObject("config").optJSONObject("reverseView");
            if (r == null) r = new JSONObject();
            rows = new ArrayList<>();
            rows.add(sw("Show the whole rear camera", "A small picture over the car's own reverse view, while OverDrive records or Blind Spot is on", r.optBoolean("enabled"), x -> rear("enabled", x)));
            if (r.optBoolean("enabled")) {
                int s = r.optInt("sizePct", 25);
                rows.add(pick("Size", null, REAR_SIZE, s < 23 ? "20" : s < 30 ? "25" : "35", x -> rear("sizePct", Integer.parseInt(x))));
                rows.add(pick("Position", "Pick the corner where it covers none of your car's guidelines or warnings", REAR_AT, r.optString("corner", "tr"), x -> rear("corner", x)));
            }
            part("Rear view in reverse", rows);
        }, "/api/settings/unified", "~/api/settings/screenshot-privacy");
    }

    private View widget(final String[] w, boolean on) { return sw(w[1], w[2], on, x -> relist(x ? 2 : 0, w[0])); }

    private void order(final List<String> sel) {
        final List<String[]> l = new ArrayList<>();
        for (String id : sel) l.add(new String[]{id, nameOf(ALL, id)});
        choose("Which widget?", l.toArray(new String[0][]), "", id -> choose(nameOf(ALL, id), new String[][]{{"-1", "Move up"}, {"1", "Move down"}}, "", m -> relist(Integer.parseInt(m), id)));
    }

    /** Changes the list as it is on the car now, as arrange mode can change it too. how: 2 add, 0 remove, ±1 move. */
    private void relist(final int how, final String id) {
        bg(api -> {
            List<String> l = chosen(saved(api.get("/api/settings/unified", 20000)));
            int i = l.indexOf(id);
            if (how == 2) { if (i < 0) l.add(id); }
            else if (i >= 0) { l.remove(i); if (how != 0) l.add(Math.max(0, Math.min(l.size(), i + how)), id); }
            return l;
        }, (l, e) -> { if (l == null) { say("Couldn't reach the car"); load(); } else set("widgets", new JSONArray(l)); return Unit(); });
    }
    private static kotlin.Unit Unit() { return kotlin.Unit.INSTANCE; }

    private void rear(String key, Object v) { send("/api/settings/unified", o("section", "reverseView", "data", o(key, v)), j -> load()); }

    /** Saves one key (the car keeps the others), then has the car redraw. */
    private void save(String key, Object v) {
        send("/api/settings/unified", o("section", "glassWidgets", "data", o(key, v)), null);
    }
    private void set(String key, Object v) {
        send("/api/settings/unified", o("section", "glassWidgets", "data", o(key, v)), j ->
            post("/api/widgets/sync", new JSONObject(), 15000, (ok, m, r) -> { load(); return Unit(); })); // the overlay also checks by itself
    }
}
