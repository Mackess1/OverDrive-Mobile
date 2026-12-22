package com.overdrive.remote.alive;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.Prefs;
import com.overdrive.remote.api.Api;
import com.overdrive.remote.api.CarSnapshot;

import org.json.JSONObject;

/** Runs the newer widget / tile commands: vent, closewin, power (start / stop the car), poweron, poweroff, and wifi, which AuthActivity turns into wifion or wifioff. */
public final class CmdReceiver extends BroadcastReceiver {
    static final String ACTION = "com.overdrive.remote.ALIVE_CMD";
    static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static boolean handles(String cmd) { return "vent".equals(cmd) || "closewin".equals(cmd) || "climateon".equals(cmd) || "climateoff".equals(cmd) || (cmd != null && (cmd.startsWith("power") || cmd.startsWith("wifi"))); }

    // ---- the three original widgets (smali calls these): icons, names and taps for the newer buttons
    public static int widgetIcon(Context c, String cmd, int res) {
        int r = Wid.doorsIcon(res), i = newer(cmd) ? Wid.drawable(c, Wid.ACTION_ICONS[Wid.actionIndex(cmd)]) : 0;
        return i != 0 ? i : r;
    }
    public static CharSequence widgetLabel(String cmd, CharSequence was) {
        return "poweron".equals(cmd) ? "Start" : "poweroff".equals(cmd) ? "Turn off" : "closewin".equals(cmd) ? "Close windows" : "live".equals(cmd) ? "Live view" : "wifi".equals(cmd) ? "Wi-Fi" : was;
    }
    /** Null: the original widget code handles it. */
    public static android.app.PendingIntent widgetTap(Context c, String cmd, int req) { return newer(cmd) ? Wid.cmd(c, cmd, req) : null; }
    static boolean newer(String cmd) { return handles(cmd) || "live".equals(cmd) || "map".equals(cmd); }

    static Intent intent(Context c, String cmd) {
        return new Intent(c, CmdReceiver.class).setAction(ACTION).putExtra("cmd", cmd);
    }

    @Override public void onReceive(Context ctx, Intent intent) {
        final Context c = ctx.getApplicationContext();
        final String cmd = intent == null ? null : intent.getStringExtra("cmd");
        if (!handles(cmd)) return;
        final PendingResult done = goAsync();
        new Thread(new Runnable() { public void run() {
            try { exec(c, cmd); } catch (Throwable ignored) {} finally { try { done.finish(); } catch (Throwable ignored) {} }
        } }).start();
    }

    /** Blocking: sends the command, shows a short message, then refreshes widgets and tiles. */
    static void exec(final Context c, String cmd) {
        Tr.init(c);
        String path; JSONObject body = new JSONObject(); String doing, ok;
        try {
            if ("vent".equals(cmd)) {
                path = null;
                doing = "Venting windows…"; ok = "Windows vented";
            } else if ("closewin".equals(cmd)) {
                path = "/api/vehicle/window"; body.put("area", 0).put("command", 2);
                doing = "Closing windows…"; ok = "Windows closing";
            } else if (cmd.startsWith("climate")) {
                boolean on = "climateon".equals(cmd);
                path = null;
                doing = on ? "Climate on" : "Climate off"; ok = on ? "Climate is on" : "Climate is off";
            } else if ("wifi".equals(cmd)) {
                return; // the question comes first, in AuthActivity
            } else if (cmd.startsWith("wifi")) {
                boolean on = "wifion".equals(cmd);
                path = "/api/network/wifi"; body.put("enabled", on);
                doing = on ? "Turning the car's Wi-Fi on…" : "Turning the car's Wi-Fi off…";
                ok = on ? "The car's Wi-Fi is on" : "The car's Wi-Fi is off";
            } else {
                CarSnapshot s = null;
                try { s = CarRepo.INSTANCE.cached(c); } catch (Throwable ignored) {}
                boolean on = "power".equals(cmd) ? s != null && s.getAccOn() : "poweroff".equals(cmd);
                path = on ? "/api/vehicle/power-off" : "/api/vehicle/power-on";
                doing = on ? "Turning the car off…" : "Starting the car…";
                ok = on ? "Car turned off" : "Car started";
            }
        } catch (Exception e) { return; }
        toast(c, Tr.ts(doing));
        String msg;
        try {
            Api api = new Api(new Prefs(c));
            JSONObject r = "climateon".equals(cmd) ? api.climateOn(new Prefs(c).getClimateTemp()) : "climateoff".equals(cmd) ? api.climateOff()
                : path == null ? OdCmd.vent(api) : api.post(path, body, 60000);
            boolean good = r != null && r.optBoolean("success", false);
            msg = good ? Tr.ts(ok) : (r == null ? Tr.ts("No answer from the car.") : r.optString("error", r.optString("message", Tr.ts("The car didn't do it."))));
        } catch (Throwable t) {
            String m = t.getMessage() == null ? "" : t.getMessage();
            msg = m.contains("HTTP 403") ? Tr.ts("OverDrive asked for approval on the car screen.")
                // Turning it off can cut the very connection the answer comes back on.
                : Tr.ts("wifioff".equals(cmd) && !m.contains("HTTP") ? "The car stopped answering. Its Wi-Fi may be off now." : "Couldn't reach the car.");
        }
        toast(c, msg);
        try {
            Thread.sleep(2500);
            CarSnapshot s = CarRepo.INSTANCE.refreshBlocking(c);
            if (s != null) Notif.onSnapshot(c, s);
        } catch (Throwable ignored) {}
    }

    static void toast(final Context c, final String t) {
        MAIN.post(new Runnable() { public void run() { try { Toast.makeText(c, t, Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) {} } });
    }
}
