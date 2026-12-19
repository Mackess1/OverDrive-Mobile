package com.overdrive.remote.alive;

import android.view.View;

import com.overdrive.remote.MainActivity;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Background services: what OverDrive is running on the car, its Wi-Fi switch and the Cloudflare tunnel. */
final class ServicesPage extends CarPage {
    ServicesPage(MainActivity h) { super(h, "Background services"); }

    @Override void load() {
        fetch(a -> {
            JSONObject d = a[0];
            List<View> core = new ArrayList<>(), more = new ArrayList<>(), rows = new ArrayList<>();
            for (JSONObject x : list(d.optJSONArray("daemons"))) {
                boolean run = x.optBoolean("running"), main = "core".equals(x.optString("group"));
                String s = x.isNull("running") ? "Unknown" : run ? "Running" : x.optBoolean("userStopped") ? "Turned off" : x.optBoolean("starting") ? "Starting" : "Stopped";
                (main ? core : more).add(row(x.optString("name"), null, run ? "ux_check" : "ux_info", run ? Th.ACCENT : main && "Stopped".equals(s) ? WARN : Th.MUTED, Tr.ts(s), null));
            }
            if (d.optBoolean("parkedShutdown")) note("The car is parked and OverDrive has shut its services down to save the battery.");
            part("Core", core);
            part("Optional", more);

            for (JSONObject t : list(d.optJSONArray("tunnels"))) {
                boolean run = t.optBoolean("running");
                String url = t.optString("url"), st = t.optString("state");
                String sub = !run ? "Reconnecting…" : !url.isEmpty() ? url : "error".equals(st) ? "Connection error" : "connected".equals(st) ? "Connected"
                    : !st.isEmpty() ? "Connecting…" : d.optBoolean("urlsHidden") ? "Address hidden while public streaming is on" : "Waiting for the public address…";
                rows.add(row(t.optString("type"), sub, "ux_link", run ? Th.ACCENT : WARN, null, null));
            }
            part("Tunnels", rows);

            rows = new ArrayList<>();
            if (a[1] != null && a[1].has("autoEnable")) rows.add(sw("Wi-Fi", "Turns the car's Wi-Fi on or off now. While off, OverDrive won't turn it back on by itself.", a[1].optBoolean("autoEnable"), on -> {
                if (on) { send("/api/network/wifi", o("enabled", true), j -> load()); return; }
                load(); // the switch shows the car's answer, so it goes back until you confirm
                ask("Turn the car's Wi-Fi off?", "If this phone reaches the car over Wi-Fi, the app loses the connection until Wi-Fi is turned on in the car.", "Turn off", true,
                    () -> send("/api/network/wifi", o("enabled", false), j -> load()));
            }));
            if (a[2] != null) {
                final boolean has = a[2].optBoolean("hasToken");
                rows.add(sw("Cloudflare: use my own tunnel", has ? "A token is saved on the car" : "Needs a tunnel token", a[2].optBoolean("isPaid"), on -> {
                    if (on && !has) { load(); token(); } else tunnel(o("isPaid", on));
                }));
                rows.add(row(has ? "Replace the tunnel token" : "Add a tunnel token", "Sent to the car and stored there. It is never shown again.", "ux_key", this::token));
                if (has) rows.add(row("Remove the tunnel token", null, "ux_delete", BAD, null, () ->
                    ask("Remove the tunnel token?", "The car goes back to a free Cloudflare address, which changes.", "Remove", true, () -> tunnel(o("isPaid", false, "clearToken", true)))));
            }
            part("Connections", rows);
        }, "/api/daemons", "~/api/network/wifi/auto-enable", "~/api/daemons/cloudflared/config");
    }

    private void token() {
        form("Cloudflare tunnel token", null, new String[][]{{"Token", "", "secret"}}, "Save", v -> {
            if (!v[0].trim().isEmpty()) tunnel(o("isPaid", true, "token", v[0].trim()));
        });
    }
    private void tunnel(JSONObject b) {
        send("/api/daemons/cloudflared/config", b, j -> { say(j.optString("message", "Saved. It applies when the tunnel restarts.")); load(); });
    }
}
