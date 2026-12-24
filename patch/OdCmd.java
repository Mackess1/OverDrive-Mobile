package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.widget.Toast;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.Prefs;
import com.overdrive.remote.api.Api;
import com.overdrive.remote.api.CarSnapshot;

import org.json.JSONObject;

import java.util.List;

import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import kotlin.jvm.functions.Function2;

/** Car commands for the 4.0 screens, with the same confirmations as the home screen. */
final class OdCmd {
    private OdCmd() {}

    interface Cmd { JSONObject run(Api a); }

    static void send(final Activity act, final String label, final Cmd cmd) {
        Toast.makeText(act, label + "…", Toast.LENGTH_SHORT).show();
        CarRepo.INSTANCE.command(act, label, new Function1<Api, JSONObject>() {
            public JSONObject invoke(Api a) { return cmd.run(a); }
        }, new Function2<Boolean, String, Unit>() {
            public Unit invoke(Boolean ok, String msg) { try { if (msg != null) Toast.makeText(act, msg, Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) {} return Unit.INSTANCE; }
        });
    }

    static void confirm(Activity act, String t, String msg, String yes, final Runnable r) {
        Tr.show(new AlertDialog.Builder(act, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(Tr.ts(t)).setMessage(Tr.ts(msg))
            .setPositiveButton(Tr.ts(yes), new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) { r.run(); } })
            .setNegativeButton(Tr.ts("Cancel"), null));
    }

    static CarSnapshot snap(Activity a) { try { return CarRepo.INSTANCE.cached(a); } catch (Throwable t) { return null; } }

    static void lock(Activity a) { send(a, Tr.ts("Lock"), new Cmd() { public JSONObject run(Api x) { return x.lock(); } }); }

    static void unlock(final Activity a) {
        final Runnable go = new Runnable() { public void run() { send(a, Tr.ts("Unlock"), new Cmd() { public JSONObject run(Api x) { return x.unlock(); } }); } };
        if (new Prefs(a).getConfirmUnlock()) Auth.unlock(a, go, new Runnable() { public void run() { confirm(a, "Unlock the car?", "All doors will unlock.", "Unlock", go); } });
        else go.run();
    }

    static void lockToggle(Activity a) {
        CarSnapshot s = snap(a);
        if (s != null && s.getLockOverall() == 1) unlock(a); else lock(a);
    }

    static void climate(Activity a) {
        CarSnapshot s = snap(a);
        final boolean on = s != null && s.getAcOn();
        final int t = new Prefs(a).getClimateTemp();
        send(a, on ? Tr.ts("Climate off") : Tr.ts("Climate") + " " + Units.temp(t), new Cmd() { public JSONObject run(Api x) { return on ? x.climateOff() : x.climateOn(t); } });
    }

    static void trunk(final Activity a) {
        confirm(a, "Open the trunk?", "The tailgate will open.", "Open", new Runnable() { public void run() {
            send(a, Tr.ts("Trunk"), new Cmd() { public JSONObject run(Api x) { return x.trunk("open"); } }); } });
    }

    /** All four windows to 10%. The car's "all windows" command only opens them fully, so each one is sent its own target. */
    static JSONObject vent(Api x) {
        JSONObject r = null;
        for (int area = 1; area <= 4; area++) {
            r = x.windowPercent(area, 10);
            if (r == null || !r.optBoolean("success", true)) return r;
        }
        return r;
    }

    /** The Atto 3 EVO doesn't start from the phone. There Start turns the climate on instead, which wakes the car. */
    static boolean startsClimate(Context c) { return "atto3evo".equals(VehicleStage.modelKey(c)); }

    /** What Start does now: "poweroff", "poweron", or on an Atto 3 EVO that is off "climateon" and "climateoff". */
    static String startCmd(Context c, CarSnapshot s) {
        if (s != null && s.getAccOn()) return "poweroff";
        return !startsClimate(c) ? "poweron" : s != null && s.getAcOn() ? "climateoff" : "climateon";
    }

    /** Whether Start has been pressed: the car is on, or on an Atto 3 EVO its climate is. */
    static boolean started(Context c, CarSnapshot s) { return s != null && startCmd(c, s).endsWith("off"); }

    static String powerName(Context c, CarSnapshot s) {
        String cmd = startCmd(c, s);
        return Tr.ts("poweroff".equals(cmd) ? "Turn car off" : "climateoff".equals(cmd) ? "Climate off" : "Start car");
    }

    /** Start or turn off the car (parked only). Always asks for fingerprint, face, PIN or pattern. */
    static void power(final Activity a) {
        CarSnapshot s = snap(a);
        if (startCmd(a, s).startsWith("climate")) { climate(a); return; } // no fingerprint, like the climate button
        final boolean on = s != null && s.getAccOn();
        Auth.confirm(a, on ? "Turn your car off" : "Start your car", on ? "Confirm it's you to switch the car off" : "Confirm it's you to switch the car on", new Runnable() { public void run() {
            send(a, Tr.ts(on ? "Turning off" : "Starting"), new Cmd() { public JSONObject run(Api x) { return x.post(on ? "/api/vehicle/power-off" : "/api/vehicle/power-on", new JSONObject(), 60000); } }); } });
    }

    static void vent(final Activity a) {
        confirm(a, "Vent the windows?", "All four windows will open 10%.", "Vent", new Runnable() { public void run() {
            send(a, Tr.ts("Vent windows"), new Cmd() { public JSONObject run(Api x) { return vent(x); } }); } });
    }

    static void closeWindows(Activity a) { send(a, Tr.ts("Close windows"), new Cmd() { public JSONObject run(Api x) { return x.windows(0, 2); } }); }

    static int level(CarSnapshot snap, int i) {
        List<Integer> l = snap == null ? null : i % 2 == 0 ? snap.getSeatHeat() : snap.getSeatCool();
        return l == null || l.size() <= i / 2 || l.get(i / 2) == null ? -1 : l.get(i / 2);
    }

    static void seat(Activity act, CarSnapshot snap, int i) {
        if (level(snap, i) < 0) return;
        int[] values = new int[4];
        for (int j = 0; j < 4; j++) values[j] = Math.max(0, level(snap, j));
        // Off, Low, High, as on the Climate page.
        int next = values[i] = (values[i] + 1) % 3;
        if (next > 0) values[i ^ 1] = 0;
        OdCmd.send(act, Tr.ts(i % 2 == 0 ? "Heat" : "Ventilation"),
            a -> a.seat(i % 2 == 0 ? "heating" : "ventilation", 1 + i / 2, next,
                values[0], values[1], values[2], values[3]));
    }

    static JSONObject sentry(Api a, boolean on) { return on ? a.sentryDisable() : a.sentryEnable(); }

    static void flash(Activity a) { send(a, Tr.ts("Find car"), new Cmd() { public JSONObject run(Api x) { return x.findCar(); } }); }
}
