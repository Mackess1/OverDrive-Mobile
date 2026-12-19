package com.overdrive.remote.alive;

import android.app.DatePickerDialog;
import android.view.View;

import com.overdrive.remote.MainActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/** Service mode: hide apps and pause features for a workshop visit, with an end date. */
final class ServicePage extends CarPage {
    static final String[][] FEATURES = {{"automations", "Automations"}, {"keymap", "Key mapping"}, {"proximity", "Proximity"},
        {"roadsense", "RoadSense"}, {"widgets", "Widgets"}, {"seat_positions", "Seat positions"}};

    private final Set<String> hide = new TreeSet<>(), pause = new TreeSet<>();
    private boolean hidden, dashcam = true, cabin, alerts = true, loaded;
    private String end, today;

    ServicePage(MainActivity h) { super(h, "Service mode"); }

    @Override public void onRefresh() { loaded = false; load(); }

    @Override void load() {
        fetch(a -> {
            JSONObject s = a[0];
            boolean back = s.optBoolean("restoring");
            if (s.optBoolean("active") || back) { running(s, back); return; }
            today = s.optString("serverLocalDate", String.format(Locale.US, "%tF", Calendar.getInstance()));
            if (end == null || end.compareTo(today) < 0) end = nextDay(today);
            if (!loaded) preset(a[1]);
            setup(a[2]);
        }, "/api/service-mode/status", "~/api/service-mode/preset", "/api/service-mode/apps");
    }

    private void preset(JSONObject p) {
        JSONObject q = p == null ? null : p.optJSONObject("preset");
        if (q == null) q = new JSONObject();
        JSONObject k = q.optJSONObject("keep");
        if (k == null) k = new JSONObject();
        hidden = q.optBoolean("hidden");
        dashcam = k.optBoolean("dashcam", true); cabin = k.optBoolean("cabin_audio"); alerts = k.optBoolean("alerts", true);
        hide.clear(); pause.clear();
        hide.addAll(strings(q.optJSONArray("hiddenPackages")));
        for (String f : strings(q.optJSONArray("disabledFeatures"))) if (!nameOf(FEATURES, f).equals(f)) pause.add(f);
        loaded = true;
    }

    private void running(JSONObject s, boolean back) {
        List<View> rows = new ArrayList<>();
        boolean h = s.optBoolean("hidden");
        rows.add(row(back ? "Restoring apps and features…" : h ? "Service mode is on, OverDrive hidden" : "Service mode is on",
            back ? "The car keeps trying until everything is back." : null, "ux_settings", back ? WARN : Th.ACCENT, null, null));
        if (!back) rows.add(info("Ends by itself", date(s.optLong("endsAtEpochMs"))));
        rows.add(info("Apps hidden", String.valueOf(strings(s.optJSONArray("hiddenPackages")).size())));
        StringBuilder f = new StringBuilder();
        for (String x : strings(s.optJSONArray("disabledFeatures"))) f.append(f.length() > 0 ? ", " : "").append(Tr.ts(nameOf(FEATURES, x)));
        if (f.length() > 0) rows.add(row("Paused", f.toString(), null, null));
        String err = s.isNull("lastError") ? "" : s.optString("lastError");
        if (!err.isEmpty()) rows.add(row("Last problem", err, "ux_warn", WARN, null, null));
        part("Now", rows);
        button(back ? "Try again now" : "End and restore", 0, "ic_refresh", () -> send("/api/service-mode/end", o("reason", "phone"), j -> { say("Service mode ended. Apps and features are back."); load(); }));
    }

    private void setup(JSONObject a) {
        note("Hides the apps you choose and pauses features while the car is at a workshop. Everything comes back on the end date, or when you end it here.");
        List<View> rows = new ArrayList<>();
        rows.add(row("End date", null, "ux_clock", Th.ACCENT, end, this::pickDate));
        part("How long", rows);

        rows = new ArrayList<>();
        rows.add(sw("Hide OverDrive too", "OverDrive leaves the car's screens until the visit ends", hidden, on -> { hidden = on; savePreset(); load(); }));
        if (hidden) {
            rows.add(sw("Keep the dashcam recording", null, dashcam, on -> { dashcam = on; savePreset(); }));
            rows.add(sw("Keep cabin audio", null, cabin, on -> { cabin = on; savePreset(); }));
            rows.add(sw("Keep alerts", null, alerts, on -> { alerts = on; savePreset(); }));
        }
        part("OverDrive", rows);

        rows = new ArrayList<>();
        for (final String[] f : FEATURES) {
            if (hidden) rows.add(row(f[1], "Paused while OverDrive is hidden", null, null));
            else rows.add(sw(f[1], null, pause.contains(f[0]), on -> { if (on) pause.add(f[0]); else pause.remove(f[0]); }));
        }
        part("Pause", rows);

        rows = new ArrayList<>();
        Set<String> listed = new TreeSet<>();
        for (JSONObject app : list(a.optJSONArray("apps"))) {
            final String p = app.optString("package");
            if (p.isEmpty()) continue;
            listed.add(p);
            rows.add(sw(app.optString("label", p), p, hide.contains(p), on -> { if (on) hide.add(p); else hide.remove(p); }));
        }
        hide.retainAll(listed); // an app that is gone can't be hidden
        if (rows.isEmpty()) rows.add(row("No apps to hide", "No apps you installed were found on the car.", null, null));
        part("Apps to hide", rows);

        button("Start service mode", 0, "ic_power", () -> {
            if (hidden) ask("Hide OverDrive now?", "OverDrive leaves the car's screens until the visit ends. End it here, with /service off on Telegram, or with the key combo on the car.", "Hide and start", false, this::start);
            else start();
        });
        note("The key combo that ends a hidden visit is set in OverDrive on the car.");
    }

    private JSONObject keep() { return o("dashcam", dashcam, "cabin_audio", cabin, "alerts", alerts); }
    private void savePreset() { send("/api/service-mode/preset", o("hidden", hidden, "keep", keep()), null); }
    private void start() {
        send("/api/service-mode/start", o("endDate", end, "hiddenPackages", new JSONArray(hide), "disabledFeatures", new JSONArray(pause), "hidden", hidden, "keep", keep()),
            j -> { say("Service mode started."); load(); });
    }

    private static Calendar cal(String d) {
        String[] p = d.split("-");
        Calendar k = Calendar.getInstance();
        k.clear();
        k.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]));
        return k;
    }
    static String nextDay(String d) { Calendar k = cal(d); k.add(Calendar.DAY_OF_MONTH, 1); return String.format(Locale.US, "%tF", k); }

    private void pickDate() {
        Calendar k = cal(end);
        DatePickerDialog d = new DatePickerDialog(c, (v, y, m, day) -> { end = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, day); load(); },
            k.get(Calendar.YEAR), k.get(Calendar.MONTH), k.get(Calendar.DAY_OF_MONTH));
        d.getDatePicker().setMinDate(cal(today).getTimeInMillis());
        d.show();
    }
}
