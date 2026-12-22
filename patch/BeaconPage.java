package com.overdrive.remote.alive;

import android.Manifest;
import android.app.Activity;
import android.app.Fragment;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;
import com.overdrive.remote.MainActivity;
import org.json.JSONObject;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;

public final class BeaconPage extends CarPage {
    private static final String ROOT = "/api/remote-access/", PATH = ROOT + "beacon";
    private static final String QUESTION = "Which phone is this?";
    private static final String UNSUPPORTED = "OverDrive on your car doesn't use this signal yet. The car's BLE probe can still see it.";
    private final SharedPreferences prefs;
    private final Map<String,String> phones = new LinkedHashMap<>();
    private String selected;
    private boolean busy, loaded;
    private int generation;
    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (p, k) -> {
        if ("status".equals(k) || "enabled".equals(k)) draw();
    };

    BeaconPage(MainActivity host) {
        super(host, BeaconService.TITLE);
        prefs = Beacon.prefs(host);
        selected = prefs.getString("address", "");
    }

    @Override void load() {
        prefs.registerOnSharedPreferenceChangeListener(changes);
        draw();
        int request = ++generation;
        OdKit.get(c, ROOT + "status", 10000, j -> {
            if (request != generation) return;
            JSONObject config = j == null ? null : j.optJSONObject("config");
            if (config != null && config.optJSONArray("phones") != null) showPhones(config);
            else OdKit.get(c, ROOT + "devices", 10000, devices -> {
                if (request == generation) showPhones(devices);
            });
        });
    }

    private void showPhones(JSONObject j) {
        phones.clear();
        if (j != null) for (JSONObject phone : list(j.optJSONArray(j.has("phones") ? "phones" : "devices"))) {
            String address = phone.optString("address");
            if (!address.isEmpty()) phones.put(address, phone.optString("name", ""));
        }
        loaded = true;
        draw();
    }

    private void draw() {
        getBody().removeAllViews();
        boolean on = prefs.getBoolean("enabled", false);
        String status = on && !BeaconService.allowed(c) ? BeaconService.NEED : prefs.getString("status", "Off");
        part(Tr.ts(BeaconService.TITLE), Arrays.asList(
                sw(Tr.ts("Send phone signal"), null, on, this::toggle),
                info(Tr.ts("Status"), Tr.ts(status))));
        note(Tr.ts("The signal only helps the car notice you sooner. It never unlocks the car by itself."));
        if (!phones.isEmpty()) {
            List<String[]> options = new ArrayList<>();
            for (Map.Entry<String,String> e : phones.entrySet())
                options.add(new String[]{e.getKey(), e.getValue().isEmpty() ? e.getKey() : e.getValue() + " (" + e.getKey() + ")"});
            part(Tr.ts(QUESTION), Collections.singletonList(row(
                    phones.containsKey(selected) ? phones.get(selected) : Tr.ts("Select phone"),
                    phones.containsKey(selected) ? selected : null, "ux_key",
                    () -> choose(Tr.ts(QUESTION), options.toArray(new String[0][]), selected,
                            address -> { selected = address; draw(); }))));
            if (!busy && phones.containsKey(selected)) button(Tr.ts("Link to the car"), 0, null, this::link);
        } else if (loaded) note(Tr.ts("No approved phones available."));
        String address = prefs.getString("address", "");
        if (!address.isEmpty() && address.equals(selected))
            note(Tr.ts(prefs.getBoolean("linked", false) ? "Linked" : prefs.getString("refusal", UNSUPPORTED)));
        part(Tr.ts("BLE probe"), Collections.singletonList(row(Tr.ts("Service UUID"), Beacon.UUID, null, null)));
        button(Tr.ts("Copy"), 1, null, () -> c.getSystemService(ClipboardManager.class)
                .setPrimaryClip(ClipData.newPlainText(Tr.ts("Service UUID"), Beacon.UUID)));
        if (!busy) button(Tr.ts("Forget this phone"), 2, null, this::forget);
    }

    private void toggle(boolean on) {
        if (on) {
            List<String> needed = new ArrayList<>();
            if (!BeaconService.allowed(c)) needed.add(Manifest.permission.BLUETOOTH_ADVERTISE);
            if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) needed.add(Manifest.permission.POST_NOTIFICATIONS);
            if (!needed.isEmpty()) {
                draw();
                try {
                    Permissions f = new Permissions();
                    c.getFragmentManager().beginTransaction().add(f, "od_beacon").commitNow();
                    f.requestPermissions(needed.toArray(new String[0]), 1);
                } catch (RuntimeException e) {
                    Log.w("od_beacon", "Permissions", e);
                    BeaconService.status(c, BeaconService.NEED);
                    draw();
                }
                return;
            }
        }
        setEnabled(c, on);
    }

    private static void setEnabled(Context c, boolean on) {
        Beacon.prefs(c).edit().putBoolean("enabled", on).apply();
        BeaconService.sync(c);
    }

    public static final class Permissions extends Fragment {
        @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
            Activity a = getActivity();
            if (a == null) return;
            // Android permits foreground services even when notifications are declined.
            setEnabled(a, BeaconService.allowed(a));
            getFragmentManager().beginTransaction().remove(this).commitAllowingStateLoss();
        }
    }

    private void link() {
        String address = selected;
        Beacon b = Beacon.load(prefs);
        JSONObject body = o("phoneId", b.id, "key", b.encoded(),
                "name", phones.get(address), "address", address);
        busy = true;
        draw();
        post(PATH, body, 15000, (good, msg, j) -> {
            busy = false;
            if (prefs.getInt("id", 0) == b.id) {
                boolean ok = j != null && Boolean.TRUE.equals(j.opt("success"));
                String why = ok ? "Linked" : refusal(j == null ? msg : why(j));
                prefs.edit().putString("address", address).putBoolean("linked", ok).putString("refusal", why).apply();
                say(Tr.ts(why));
            }
            draw();
            return kotlin.Unit.INSTANCE;
        });
    }

    /** Only a car without this feature answers "not found"; anything else is a real reason, such as a fingerprint lock. */
    static String refusal(String why) { return why == null || why.matches("(?is).*(\\b404\\b|not found).*") ? UNSUPPORTED : why; }

    private void forget() {
        String address = prefs.getString("address", selected);
        Beacon.renew(prefs);
        selected = "";
        if (prefs.getBoolean("enabled", false)) BeaconService.sync(c);
        busy = !address.isEmpty();
        draw();
        if (!busy) return;
        // Api has no DELETE method. Use its base URL and signed-in headers.
        bg(api -> {
            HttpURLConnection h = null;
            try {
                api.get(ROOT + "status", 10000);
                h = (HttpURLConnection)new URL(api.currentBase() + PATH).openConnection();
                h.setConnectTimeout(8000);
                h.setReadTimeout(15000);
                h.setRequestMethod("DELETE");
                h.setDoOutput(true);
                for (Map.Entry<String,String> e : api.authHeaders().entrySet())
                    h.setRequestProperty(e.getKey(), e.getValue());
                h.setRequestProperty("Content-Type", "application/json");
                try (OutputStream out = h.getOutputStream()) {
                    out.write(o("address", address).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
                return h.getResponseCode();
            } catch (Exception ignored) { return -1; }
            finally { if (h != null) h.disconnect(); }
        }, (result, error) -> { busy = false; draw(); return kotlin.Unit.INSTANCE; });
    }
}
