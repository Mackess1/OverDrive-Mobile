package com.overdrive.remote.alive;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.View;

import com.overdrive.remote.MainActivity;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Module faults: the warnings the car already reports. Read-only; nothing is sent to the car's modules. */
final class FaultsPage extends CarPage {
    FaultsPage(MainActivity h) { super(h, "Module faults"); }

    static String name(String s) {
        switch (s) {
            case "warning": return "Warning";
            case "clear": return "Clear";
            case "partial": return "Partly read";
            case "not_scanned": return "Not scanned";
            default: return "Unavailable";
        }
    }
    View status(String t, String sub, String s) {
        boolean w = "warning".equals(s), ok = "clear".equals(s);
        return row(t, sub.isEmpty() ? null : sub, w ? "ux_warn" : ok ? "ux_check" : "ux_info", w ? WARN : ok ? Th.ACCENT : Th.MUTED, Tr.ts(name(s)), null);
    }

    @Override void load() {
        fetch("/api/diagnostics/module-faults", d -> {
            if (!d.optString("notice").isEmpty()) note(d.optString("notice"));
            JSONObject s = d.optJSONObject("summary");
            List<View> rows = new ArrayList<>();
            if (s != null) for (String[] p : new String[][]{{"warningModules", "Warnings"}, {"clearModules", "Clear"}, {"partialModules", "Partly read"},
                {"unavailableModules", "Unavailable"}, {"notScannedModules", "Not scanned"}}) rows.add(info(p[1], String.valueOf(s.optInt(p[0]))));
            rows.add(info("Updated", date(d.optLong("vehicleDataTimestamp", d.optLong("timestamp")))));
            part("Summary", rows);
            List<JSONObject> mods = list(d.optJSONArray("modules"));
            if (mods.isEmpty()) note("No readings are available yet. Make sure the car is awake and refresh.");
            for (JSONObject m : mods) {
                rows = new ArrayList<>();
                rows.add(status(m.optString("summary", m.optString("id")), m.optString("source"), m.optString("status")));
                for (JSONObject r : list(m.optJSONArray("readings"))) {
                    String sub = r.optString("summary");
                    if (r.has("pressureKpa")) sub += (sub.isEmpty() ? "" : " · ") + r.optString("pressureKpa") + " kPa";
                    if (r.has("voltage")) sub += (sub.isEmpty() ? "" : " · ") + r.optString("voltage") + " " + r.optString("voltageUnit", "V");
                    rows.add(status(r.optString("label", r.optString("id")), sub, r.optString("status")));
                }
                part(m.optString("name", m.optString("id")), rows);
            }
            button("Copy report", 1, "ux_share", () -> {
                try {
                    ((ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Module faults", d.toString(2)));
                    say("Copied");
                } catch (JSONException e) { say("Failed"); }
            });
        });
    }
}
