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

/** Runs the newer widget / tile commands: vent, closewin, power (start / stop the car). */
public final class CmdReceiver extends BroadcastReceiver {
    static final String ACTION = "com.overdrive.remote.ALIVE_CMD";
    static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static boolean handles(String cmd) { return "vent".equals(cmd) || "closewin".equals(cmd) || "power".equals(cmd); }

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
                path = "/api/vehicle/window"; body.put("action", "vent");
                doing = "Venting windows…"; ok = "Windows vented";
            } else if ("closewin".equals(cmd)) {
                path = "/api/vehicle/window"; body.put("area", 0).put("command", 2);
                doing = "Closing windows…"; ok = "Windows closing";
            } else {
                CarSnapshot s = null;
                try { s = CarRepo.INSTANCE.cached(c); } catch (Throwable ignored) {}
                boolean on = s != null && s.getAccOn();
                path = on ? "/api/vehicle/power-off" : "/api/vehicle/power-on";
                doing = on ? "Turning the car off…" : "Starting the car…";
                ok = on ? "Car turned off" : "Car started";
            }
        } catch (Exception e) { return; }
        toast(c, Tr.ts(doing));
        String msg;
        try {
            JSONObject r = new Api(new Prefs(c)).post(path, body, 60000);
            boolean good = r != null && r.optBoolean("success", false);
            msg = good ? Tr.ts(ok) : (r == null ? Tr.ts("No answer from the car.") : r.optString("error", r.optString("message", Tr.ts("The car didn't do it."))));
        } catch (Throwable t) {
            String m = t.getMessage() == null ? "" : t.getMessage();
            msg = m.contains("HTTP 403") ? Tr.ts("OverDrive asked for approval on the car screen.") : Tr.ts("Couldn't reach the car.");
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
