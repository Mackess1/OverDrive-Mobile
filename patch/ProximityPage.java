package com.overdrive.remote.alive;

import android.view.View;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.ux.KitKt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import kotlin.Unit;

final class ProximityPage extends CarPage {
    private static final String ROOT = "/api/remote-access/", STATUS = ROOT + "status";
    private static final String TITLE = "Proximity unlock", ADD = "Add phone";
    private JSONObject saved;
    private TextView live;
    private boolean busy;

    ProximityPage(MainActivity h) { super(h, TITLE); }

    @Override void load() {
        if (busy) return;
        busy = true;
        fetch(a -> {
            busy = false;
            if (settings(a[0]) == null) {
                saved = null;
                note(Tr.ts("Proximity unlock is unavailable. Check your connection or update OverDrive."));
            } else show(a[0]);
        }, "~" + STATUS);
    }

    private static JSONObject settings(JSONObject j) {
        if (j == null || !j.optBoolean("success")) return null;
        JSONObject s = j.optJSONObject("savedConfig");
        return s != null && s.optJSONArray("phones") != null ? s : null;
    }

    private void show(JSONObject j) {
        JSONObject next = settings(j);
        if (saved == null || !saved.toString().equals(next.toString())) {
            saved = next;
            draw();
        } else if (getBody().getChildCount() == 0) draw();
        String text = Tr.ts(saved.optBoolean("enabled") ? "On" : "Off");
        if (saved.optBoolean("dryRun", true))
            text += " · " + Tr.ts("Test mode. Nothing locks or unlocks.");
        JSONObject signal = j.optJSONObject("signal");
        String address = saved.optString("deviceAddress");
        if (!address.isEmpty()) {
            text += "\n" + Tr.ts("Selected phone") + " · " + name(saved.optString("deviceName"), address);
            if (signal != null && saved.optBoolean("enabled")) text += " · " + reading(signal);
        }
        live.setText(text);
    }

    private static String reading(JSONObject signal) {
        String state = signal.optString("state");
        String label = Tr.ts("NEAR".equals(state) ? "Near" : "AWAY".equals(state) ? "Away" : "Unknown");
        Object value = signal.opt("filteredRssi");
        if (!(value instanceof Number)) value = signal.opt("rawRssi");
        return value instanceof Number ? label + " · " + value + " " + Tr.ts("RSSI") : label;
    }

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            TextView view = live;
            if (!busy && view.isShown() && view.getWindowVisibility() == View.VISIBLE && view.hasWindowFocus()) {
                get(STATUS, (j, e) -> {
                    if (view != live || !view.isAttachedToWindow()) return Unit.INSTANCE;
                    if (!busy) {
                        if (settings(j) != null) show(j);
                        else view.setText(Tr.ts("Status unavailable"));
                    }
                    if (view == live) {
                        view.removeCallbacks(this);
                        view.postDelayed(this, 3000);
                    }
                    return Unit.INSTANCE;
                });
            } else view.postDelayed(this, 3000);
        }
    };

    private void draw() {
        int y = getScroll().getScrollY();
        CharSequence last = live == null ? "" : live.getText();
        getBody().removeAllViews();
        live = KitKt.text(c, last.toString(), 15f, Th.TEXT, 0);
        live.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) { v.postDelayed(poll, 3000); }
            public void onViewDetachedFromWindow(View v) { v.removeCallbacks(poll); }
        });
        getBody().addView(live);
        part(Tr.ts(TITLE), Arrays.asList(
                toggle("Proximity on", "enabled"),
                toggle("Unlock when I arrive", "unlockEnabled"),
                toggle("Lock when I leave", "lockEnabled"),
                toggle("Test mode", "dryRun"),
                sw(Tr.ts("Keep Bluetooth on"), Tr.ts("Required for phone detection while parked"),
                        saved.optBoolean("keepBluetoothOn"), b -> change(o("keepBluetoothOn", b)))));
        part(Tr.ts("Notifications"), Arrays.asList(toggle("Push notifications", "notifyPush"),
                toggle("Telegram", "notifyTelegram")));

        List<JSONObject> phones = list(saved.optJSONArray("phones"));
        List<View> rows = new ArrayList<>();
        List<String[]> options = new ArrayList<>();
        for (JSONObject p : phones) {
            String address = p.optString("address"), label = name(p.optString("name"), address);
            options.add(new String[]{address, label});
            rows.add(sw(label, null, p.optBoolean("enabled"), b -> phone(address, null, b)));
        }
        if (phones.size() < 8) rows.add(row(Tr.ts(ADD), null, null, this::addPhone));
        part(Tr.ts("Approved phones"), rows);

        rows = new ArrayList<>();
        String selected = saved.optString("deviceAddress");
        if (!phones.isEmpty()) rows.add(pick(Tr.ts("Selected phone"), null, options.toArray(new String[0][]),
                selected, address -> change(o("deviceAddress", address))));
        boolean advanced = saved.optBoolean("advancedMode");
        rows.add(sw(Tr.ts("Advanced mode"), Tr.ts("Applies custom thresholds and other saved advanced rules"),
                advanced, b -> change(o("advancedMode", b))));
        int near = advanced ? saved.optInt("nearThreshold") : -12;
        int away = advanced ? saved.optInt("awayThreshold") : -24;
        if (advanced && !selected.isEmpty()) {
            String unit = " " + Tr.ts("RSSI");
            rows.add(slide(Tr.ts("Near"), away + 1, 20, 1, near, unit, n -> change(o("nearThreshold", n))));
            rows.add(slide(Tr.ts("Away"), -127, near - 1, 1, away, unit, n -> change(o("awayThreshold", n))));
        } else {
            rows.add(info(Tr.ts("Near"), String.valueOf(near)));
            rows.add(info(Tr.ts("Away"), String.valueOf(away)));
        }
        part(Tr.ts("Sensitivity"), rows);
        part(Tr.ts("More"), Arrays.asList(
                row(Tr.ts("Phone signal"), Tr.ts("Helps the car notice you sooner"), null, () -> c.push(new BeaconPage(c))),
                row(Tr.ts("All settings"), Tr.ts("Key fob and safe zones"), null, () -> {
                    boolean raw = Od4.raw;
                    Od4.raw = true;
                    try { c.push(Od4.remoteAccess(c)); } finally { Od4.raw = raw; }
                })));
        getScroll().post(() -> getScroll().scrollTo(0, y));
    }

    private View toggle(String title, String key) {
        return sw(Tr.ts(title), null, saved.optBoolean(key), b -> change(o(key, b)));
    }

    private static String name(String name, String address) {
        return Tr.ts(name.isEmpty() ? address : name + " (" + address.substring(Math.max(0, address.length() - 5)) + ")");
    }

    private void addPhone() {
        JSONObject before = saved;
        get(ROOT + "devices", (j, e) -> {
            if (saved != before || !live.isShown()) return Unit.INSTANCE;
            if (j == null || !j.optBoolean("success")) say(j == null ? e : why(j));
            else {
                List<String[]> choices = new ArrayList<>();
                for (JSONObject d : list(j.optJSONArray("devices"))) {
                    String address = d.optString("address");
                    boolean known = address.isEmpty();
                    for (JSONObject p : list(saved.optJSONArray("phones")))
                        if (address.equalsIgnoreCase(p.optString("address"))) known = true;
                    if (!known) choices.add(new String[]{address, name(d.optString("name"), address)});
                }
                if (choices.isEmpty()) say("No other paired phones.");
                else choose(Tr.ts(ADD), choices.toArray(new String[0][]), "", address -> {
                    for (JSONObject d : list(j.optJSONArray("devices")))
                        if (address.equals(d.optString("address"))) {
                            phone(address, d.optString("name"), false);
                            return;
                        }
                });
            }
            return Unit.INSTANCE;
        });
    }

    // The server replaces this array. Never edit the displayed snapshot or copy effective defaults.
    private void phone(String address, String newName, boolean enabled) {
        try {
            JSONArray phones = new JSONArray(saved.getJSONArray("phones").toString());
            if (newName != null) phones.put(o("address", address, "name", newName, "enabled", false,
                    "nearThreshold", -12, "awayThreshold", -24));
            else for (int i = 0; i < phones.length(); i++) {
                JSONObject p = phones.getJSONObject(i);
                if (address.equals(p.getString("address"))) p.put("enabled", enabled);
            }
            JSONObject patch = o("phones", phones);
            if (saved.optString("deviceAddress").isEmpty()) patch.put("deviceAddress", address);
            change(patch, enabled);
        } catch (JSONException ex) { load(); }
    }

    private void change(JSONObject patch) {
        change(patch, false);
    }

    private void change(JSONObject patch, boolean enablingPhone) {
        draw(); // Restore the accepted values even if the confirmation is dismissed.
        if (busy) return;
        JSONObject before = saved;
        boolean real = patch.optBoolean("unlockEnabled", saved.optBoolean("unlockEnabled"))
                && !patch.optBoolean("dryRun", saved.optBoolean("dryRun", true));
        Runnable apply = () -> save(before, patch);
        if (real && (patch.optBoolean("unlockEnabled") || patch.has("dryRun") || patch.optBoolean("enabled")
                || patch.optBoolean("keepBluetoothOn") || enablingPhone))
            ask(Tr.ts(TITLE), Tr.ts("The car will unlock by itself when your phone is near. Anyone holding your phone can unlock it."),
                    Tr.ts("Enable"), true, apply);
        else apply.run();
    }

    private void save(JSONObject before, JSONObject patch) {
        if (busy) return;
        busy = true;
        // Revision is server-owned, not a compare-and-set. Check the whole saved snapshot first.
        get(STATUS, (current, error) -> {
            if (settings(current) == null || !before.toString().equals(settings(current).toString())) {
                busy = false;
                if (settings(current) == null) {
                    say(current == null ? error : why(current));
                    load();
                } else {
                    say("Settings changed. Try again.");
                    show(current);
                }
                return Unit.INSTANCE;
            }
            post(ROOT + "config", patch, 45000, (good, msg, j) -> {
                busy = false;
                if (!good || settings(j) == null) {
                    say(j == null ? msg : why(j));
                    load();
                } else {
                    show(j);
                    // A failed collector start returns success with the master switched back off.
                    if (patch.optBoolean("enabled", before.optBoolean("enabled")) && !saved.optBoolean("enabled")) {
                        for (JSONObject event : list(j.optJSONArray("events")))
                            if ("error".equals(event.optString("type"))) { say(why(event)); break; }
                    }
                }
                return Unit.INSTANCE;
            });
            return Unit.INSTANCE;
        });
    }
}
