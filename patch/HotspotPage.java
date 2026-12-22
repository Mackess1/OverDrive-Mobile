package com.overdrive.remote.alive;

import android.view.View;

import com.overdrive.remote.MainActivity;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The car's Wi-Fi hotspot: on or off, its name and password, and how much data it used. */
final class HotspotPage extends CarPage {
    private static final String ROOT = "/api/hotspot";

    HotspotPage(MainActivity h) { super(h, "Network & hotspot"); }

    @Override void load() {
        fetch(ROOT, j -> {
            final JSONObject s = j.getJSONObject("status");
            List<View> rows = new ArrayList<>();
            rows.add(sw("Hotspot", s.optBoolean("transitioning") ? "Starting…" : null, s.optBoolean("enabled"), on -> send(ROOT + (on ? "/enable" : "/disable"), new JSONObject(), x -> {
                say(on ? "Turning the hotspot on…" : "Turning the hotspot off…");
                getBody().postDelayed(() -> { if (getAlive()) load(); }, 6000); // the car needs a few seconds
            })));
            if (s.optBoolean("enabled")) rows.add(info("Connected devices", String.valueOf(s.optInt("clientCount"))));
            rows.add(info("Data used", bytes(s.optDouble("dataUsedBytes", 0))));
            part("Hotspot", rows);
            if (!s.optString("lastError").isEmpty()) note(s.optString("lastError"));

            part("Settings", Arrays.asList(
                row("Network name", null, null, Th.ACCENT, s.optString("ssid"), () -> form(Tr.ts("Network name"), null, new String[][]{{"Network name", s.optString("ssid"), ""}}, "Save", x -> save("ssid", x[0].trim()))),
                row("Password", null, null, Th.ACCENT, Tr.ts(s.optBoolean("hasPassword") ? "Set" : "Not set"), () -> form(Tr.ts("Password"), Tr.ts("8 to 63 characters."), new String[][]{{"Password", "", "secret"}}, "Save", x -> {
                    if (x[0].length() < 8 || x[0].length() > 63) say("The password needs 8 to 63 characters."); else save("password", x[0]);
                })),
                num("Data limit", "0 means no limit", s.optDouble("dataCapMb", 0), "MB", 0, 10000000, x -> save("dataCapMb", (long) Double.parseDouble(x))),
                flag(s, "autoStartBoot", "Start with the car", null),
                flag(s, "keepAlive", "Keep it on", "Turns it back on when the car switches it off"),
                flag(s, "proxyForClients", "Use OverDrive's proxy for connected devices", null),
                flag(s, "clientTunnel", "Send connected devices through the tunnel", null),
                flag(s, "proxySystemWide", "Use OverDrive's proxy for the car", null)));
            button("Reset usage counter", 1, "ic_refresh", () -> ask(Tr.ts("Reset usage counter"), Tr.ts("The data usage counter will start again from zero."), Tr.ts("Reset"), false,
                () -> send(ROOT + "/reset-usage", new JSONObject(), x -> load())));
        });
    }

    private View flag(JSONObject s, String key, String name, String sub) { return sw(name, sub, s.optBoolean(key), on -> save(key, on)); }

    private void save(String key, Object v) { send(ROOT + "/settings", o(key, v), x -> load()); }
}
