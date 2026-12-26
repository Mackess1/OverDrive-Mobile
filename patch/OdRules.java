package com.overdrive.remote.alive;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.ux.Page;
import com.overdrive.remote.ux.ViewsKt;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;

import kotlin.Unit;

/** Automations: counts, a switch on each, what it does in words, and ready-made ones to add. */
final class OdRules extends OdPage {
    /** name, what it does, trigger, conditions (type,comparator,value;…), message. All four only send a notification. */
    static final String[][] READY = {
        {"Battery at 20%", "Tells you when the battery drops to 20% away from a charger", "batteryLevel", "batteryLevel,eq,20;chargingState,eq,off", "Battery is at 20%"},
        {"Charging started", "Tells you when the car starts charging", "chargingState", "chargingState,eq,on", "Charging started"},
        {"Charging stopped", "Tells you when charging ends", "chargingState", "chargingState,eq,off", "Charging stopped"},
        {"Window left open", "Tells you when you switch the car off with a window open", "power", "power,eq,off;windowState,eq,open", "The car is off and a window is open"}};
    final Page editor;
    LinearLayout list, counts;
    boolean ready;
    JSONObject rules;

    OdRules(MainActivity h, Page editor) { super(h); this.editor = editor; }

    @Override public String getTitle() { return Tr.ts("Automations"); }

    @Override void fill(LinearLayout c) {
        LinearLayout p = OdKit.panel(act, 16);
        p.addView(OdKit.body(act, "They run on the car, even when the phone is away.", 13, Th.SUB));
        counts = OdKit.row(act);
        p.addView(counts, OdKit.lpTop(act, -1, -2, 12));
        c.addView(p);
        list = OdKit.col(act);
        add(list, 12);
        list.addView(OdKit.body(act, "Loading…", 14, Th.SUB));
    }

    @Override public void onShown() { load(); }

    @Override public void onRefresh() { load(); }

    void load() { OdKit.get(act, "/api/automations/list", 15000, j -> { rules = j; show(); }); }

    static String cmp(String c) {
        switch (c.toLowerCase(java.util.Locale.ROOT)) {
            case "gt": return ">";
            case "lt": return "<";
            case "gte": return "≥";
            case "lte": return "≤";
            case "neq": return "≠";
            default: return "=";
        }
    }

    /** 0 on, 1 only when run by hand, 2 off */
    static int mode(JSONObject a) { return a.optBoolean("disabled") || "disabled".equals(a.optString("mode")) ? 2 : a.optBoolean("manualOnly") || "manual".equals(a.optString("mode")) ? 1 : 0; }

    void count(String label, int n) {
        LinearLayout x = OdKit.col(act);
        x.addView(OdKit.cap(act, label));
        x.addView(OdKit.num(act, String.valueOf(n), 22, Th.TEXT), OdKit.lpTop(act, -2, -2, 4));
        counts.addView(x, new LinearLayout.LayoutParams(0, -2, 1f));
    }

    void show() {
        list.removeAllViews();
        counts.removeAllViews();
        if (rules == null) { list.addView(OdKit.body(act, "Couldn't reach the car.", 14, Th.SUB)); return; }
        Map<String, JSONObject> all = new TreeMap<>((a, b) -> {
            int x = name(rules.optJSONObject(a), a).compareToIgnoreCase(name(rules.optJSONObject(b), b));
            return x != 0 ? x : a.compareTo(b);
        });
        int[] n = new int[3];
        for (Iterator<String> it = rules.keys(); it.hasNext(); ) {
            String id = it.next();
            JSONObject a = rules.optJSONObject(id);
            if (a != null && a.has("actions")) { all.put(id, a); n[mode(a)]++; }
        }
        count("On", n[0]);
        count("By hand", n[1]);
        count("Off", n[2]);
        list.addView(OdKit.pair(act, OdKit.button(act, "Yours", !ready, v -> { ready = false; show(); }), OdKit.button(act, "Ready-made", ready, v -> { ready = true; show(); })));
        if (ready) { for (String[] t : READY) list.addView(template(t, all), OdKit.lpTop(act, -1, -2, 10)); return; }
        for (Map.Entry<String, JSONObject> e : all.entrySet()) list.addView(card(e.getKey(), e.getValue()), OdKit.lpTop(act, -1, -2, 10));
        if (all.isEmpty()) list.addView(OdKit.body(act, "No automations yet", 14, Th.SUB), OdKit.lpTop(act, -1, -2, 14));
        else if (editor != null) list.addView(OdKit.button(act, "Run one now or see its details", false, v -> pushRaw(editor)), OdKit.lpTop(act, -1, -2, 14));
    }

    static String name(JSONObject a, String id) { String s = a == null ? "" : a.optString("name"); return s.isEmpty() ? OdKit.human(id) : s; }

    static void words(StringBuilder b, String start, String join, JSONArray a, boolean cond) {
        if (a == null || a.length() == 0) return;
        b.append(b.length() > 0 ? "\n" : "").append(Tr.ts(start)).append(": ");
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            b.append(i > 0 ? join : "").append(Tr.ts(OdKit.human(o.optString("type"))));
            if (cond && o.has("value")) b.append(" ").append(cmp(o.optString("comparator"))).append(" ").append(o.optString("value"));
        }
    }

    View card(final String id, JSONObject a) {
        final int mode = mode(a);
        LinearLayout p = OdKit.panel(act, 6);
        StringBuilder b = new StringBuilder();
        words(b, "When", " " + Tr.ts("or") + " ", a.optJSONArray("triggers"), false);
        words(b, "If", "OR".equals(a.optString("conditionLogic")) ? " " + Tr.ts("or") + " " : ", ", a.optJSONArray("conditions"), true);
        words(b, "Then", ", ", a.optJSONArray("actions"), false);
        long last = a.optLong("lastTriggered");
        final JSONObject run = a.optJSONObject("lastRun"); // from OverDrive 73.1
        b.append("\n").append(last > 0 ? Tr.ts("Last ran") + " " + CarPage.date(last) : Tr.ts("Hasn't run yet"));
        if (mode == 1) b.append(" · ").append(Tr.ts("By hand"));
        p.addView(ViewsKt.switchRow(act, name(a, id), b.toString(), mode == 0, null, Th.ACCENT, on -> {
            post("/api/automations/mode/" + android.net.Uri.encode(id), CarPage.o("mode", on ? "automatic" : "disabled"), 20000, (ok, m, j) -> {
                if (!ok) say(j == null ? m : CarPage.why(j));
                load();
                return Unit.INSTANCE;
            });
            return Unit.INSTANCE;
        }));
        final boolean bad = run != null && OdRuns.bad(run.optString("status"));
        if (run != null || a.has("lastCheck")) p.addView(OdKit.tint(OdKit.button(act, bad ? "Last run failed. See why" : "Run history", false, v -> act.push(new OdRuns(act, id, name(a, id)))), bad ? Th.AMBER : Th.TEXT));
        return p;
    }

    View template(final String[] t, Map<String, JSONObject> have) {
        LinearLayout p = OdKit.panel(act, 16);
        p.addView(OdKit.num(act, t[0], 15, Th.TEXT));
        p.addView(OdKit.body(act, t[1], 13, Th.SUB), OdKit.lpTop(act, -1, -2, 5));
        boolean there = false;
        for (JSONObject a : have.values()) if (a.optString("name").equals(Tr.ts(t[0]))) there = true;
        final TextView add = OdKit.button(act, there ? "Added" : "Add", !there, null);
        if (!there) add.setOnClickListener(v -> {
            v.setEnabled(false);
            post("/api/automations/automation", ready(t), 20000, (ok, m, j) -> {
                say(ok ? "Added and switched on" : j == null ? m : CarPage.why(j));
                load();
                return Unit.INSTANCE;
            });
        });
        p.addView(add, OdKit.lpTop(act, -1, -2, 12));
        return p;
    }

    /** The automation as the car stores it. */
    static JSONObject ready(String[] t) {
        JSONArray cond = new JSONArray();
        for (String x : t[3].split(";")) {
            String[] v = x.split(",");
            cond.put(CarPage.o("type", v[0], "variables", vars(v[0]), "comparator", v[1], "value", v[2].matches("\\d+") ? (Object) Integer.valueOf(v[2]) : v[2]));
        }
        return CarPage.o("name", Tr.ts(t[0]), "triggers", new JSONArray().put(CarPage.o("type", t[2], "variables", vars(t[2]))), "conditions", cond, "conditionLogic", "AND",
            "actions", new JSONArray().put(CarPage.o("type", "notification", "variables", CarPage.o("message", Tr.ts(t[4])))));
    }

    /** windowState has to be told which window; "all" stands for any of them. */
    private static JSONObject vars(String type) { return "windowState".equals(type) ? CarPage.o("area", "all") : new JSONObject(); }
}
