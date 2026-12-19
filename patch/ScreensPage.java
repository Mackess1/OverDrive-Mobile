package com.overdrive.remote.alive;

import android.net.Uri;
import android.view.View;

import com.overdrive.remote.MainActivity;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Apps & displays: open apps on the car's screen, and show or stop the layouts saved for its instrument display. */
final class ScreensPage extends CarPage {
    private boolean allApps;

    ScreensPage(MainActivity h) { super(h, "Apps & displays"); }

    static String reason(String r) {
        switch (r) {
            case "di5_layouts_unavailable_private_overlay_backend_not_verified":
            case "layouts_require_verified_di3_platform": return "OverDrive doesn't support instrument layouts on this car yet.";
            case "preset_not_found": return "That layout is no longer on the car.";
            default: return r.replace('_', ' ');
        }
    }

    @Override void load() {
        fetch(a -> {
            List<View> rows = new ArrayList<>();
            if (a[0] != null) {
                final boolean active = a[0].optBoolean("active"), busy = a[0].optBoolean("busy"), can = a[0].optBoolean("supported");
                String now = a[0].optString("presetId");
                for (final JSONObject p : list(a[0].optJSONArray("presets"))) {
                    final String id = p.optString("id"), name = p.optString("name", id);
                    boolean on = active && id.equals(now);
                    int n = p.optJSONArray("slots") == null ? 0 : p.optJSONArray("slots").length();
                    rows.add(row(name, n + " " + Tr.ts(n == 1 ? "app" : "apps"), "ux_apps", Th.ACCENT, on ? Tr.ts("Showing") : null, () -> {
                        List<String[]> l = new ArrayList<>();
                        if (can && !on) l.add(new String[]{"start", "Show on the instrument display"});
                        l.add(new String[]{"delete", "Delete"});
                        choose(name, l.toArray(new String[0][]), "", w -> {
                            if ("start".equals(w)) send("/api/cluster/layouts/start", o("presetId", id), j -> { say("Opening on the instrument display"); later(); });
                            else ask("Delete this layout?", name, "Delete", true, () -> delete(id));
                        });
                    }));
                }
                if (rows.isEmpty() && can) rows.add(row("No layouts saved yet", "Make one in OverDrive on the car, then start it from here.", null, null));
                part("Instrument display layouts", rows);
                if (!can) note(reason(a[0].optString("reason")));
                if (busy && !active) note("The car is changing the display…");
                if (active || busy) button("Stop showing it", 1, "ic_stop", () -> send("/api/cluster/layouts/stop", new JSONObject(), j -> later()));
            }

            rows = new ArrayList<>();
            List<JSONObject> apps = list(a[1] == null ? null : a[1].optJSONArray("apps"));
            Collections.sort(apps, (x, y) -> x.optString("label").compareToIgnoreCase(y.optString("label")));
            final List<String[]> names = new ArrayList<>();
            for (JSONObject x : apps) names.add(new String[]{x.optString("package"), x.optString("label", x.optString("package"))});
            for (final String[] x : allApps || names.size() <= 12 ? names : names.subList(0, 12))
                rows.add(row(x[1], null, "ux_apps", () -> choose(x[1], new String[][]{{"full", "Open full screen"}, {"split", "Open in split screen"}, {"pair", "Open side by side with…"}}, "", w -> {
                    if ("full".equals(w)) open(o("package", x[0]));
                    else if ("split".equals(w)) open(o("package", x[0], "split", true));
                    else {
                        List<String[]> others = new ArrayList<>(names);
                        others.remove(x);
                        choose("Second app", others.toArray(new String[0][]), "", p -> open(o("package", x[0], "split", true, "secondaryPackage", p)));
                    }
                })));
            part("Open an app on the car", rows);
            if (!allApps && names.size() > 12) button("Show all apps", 1, null, () -> { allApps = true; load(); });
            if (a[0] == null && a[1] == null) getBody().addView(errorView("Couldn't reach the car", () -> { load(); return kotlin.Unit.INSTANCE; }));
        }, "~/api/cluster/layouts", "~/api/apps/list");
    }

    private void open(JSONObject b) { send("/api/apps/launch", b, j -> say("Opened on the car")); }
    private void later() { load(); getBody().postDelayed(() -> { if (getAlive()) load(); }, 3000); }

    /** The car deletes with the DELETE method, which the app's own client can't send. */
    private void delete(final String id) {
        bg(api -> {
            api.get("/api/cluster/layouts/status", 10000); // finds which of the car's addresses answers
            java.net.HttpURLConnection h = null;
            try {
                h = (java.net.HttpURLConnection) new java.net.URL(api.currentBase() + "/api/cluster/layouts/presets?id=" + Uri.encode(id)).openConnection();
                h.setRequestMethod("DELETE");
                h.setConnectTimeout(8000);
                h.setReadTimeout(15000);
                for (java.util.Map.Entry<String, String> e : api.authHeaders().entrySet()) h.setRequestProperty(e.getKey(), e.getValue());
                return h.getResponseCode() == 200;
            } catch (java.io.IOException e) { return false; } finally { if (h != null) h.disconnect(); }
        }, (ok, e) -> { if (!Boolean.TRUE.equals(ok)) say("Couldn't delete it"); load(); return kotlin.Unit.INSTANCE; });
    }
}
