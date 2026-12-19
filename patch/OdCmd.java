package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.widget.Toast;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.Prefs;
import com.overdrive.remote.api.Api;
import com.overdrive.remote.api.CarSnapshot;

import org.json.JSONObject;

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

    static void vent(final Activity a) {
        confirm(a, "Vent the windows?", "All windows open a little.", "Vent", new Runnable() { public void run() {
            send(a, Tr.ts("Vent windows"), new Cmd() { public JSONObject run(Api x) { return x.windows(0, 1); } }); } });
    }

    static void closeWindows(Activity a) { send(a, Tr.ts("Close windows"), new Cmd() { public JSONObject run(Api x) { return x.windows(0, 2); } }); }

    static void flash(Activity a) { send(a, Tr.ts("Find car"), new Cmd() { public JSONObject run(Api x) { return x.findCar(); } }); }
}
