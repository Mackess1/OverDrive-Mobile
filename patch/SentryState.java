package com.overdrive.remote.alive;

import android.os.SystemClock;

import com.overdrive.remote.Prefs;
import com.overdrive.remote.api.Api;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Whether Sentry is turned on. OverDrive's /status says "enabled" only while Sentry is armed, so with the car on it reads
 * off even right after you turned it on. The setting itself is in /config, which is what OverDrive's own page shows.
 */
public final class SentryState {
    private SentryState() {}

    private static final long FRESH_MS = 60000;
    private static String car = ""; // whose setting this is
    private static Boolean saved;
    private static long at = -FRESH_MS;
    private static int turn; // a read that was out while the setting changed is old news

    /** Api.sentryStatus passes its answer through here: "enabled" becomes the saved setting. */
    public static JSONObject status(Api api, JSONObject reply) {
        JSONObject s = reply == null ? null : reply.optJSONObject("status");
        if (s == null) return reply;
        String id = Units.app == null ? "" : new Prefs(Units.app).getDeviceId();
        Boolean on;
        int mine;
        boolean ask;
        synchronized (SentryState.class) {
            if (!car.equals(id)) { // signed in to another car
                car = id;
                saved = null;
                at = -FRESH_MS;
                turn++;
            }
            on = saved;
            mine = turn;
            ask = SystemClock.elapsedRealtime() - at >= FRESH_MS;
            if (ask) at = SystemClock.elapsedRealtime();
        }
        if (ask) {
            Boolean read = null;
            try { read = setting(api.get("/api/surveillance/config", 8000)); } catch (Exception keepLast) { /* ApiException is an IOException; asked again in a minute */ }
            synchronized (SentryState.class) {
                if (mine == turn && read != null) saved = read;
                on = saved;
            }
        }
        try { if (on != null) s.put("enabled", (boolean) on); } catch (JSONException impossible) { /* a boolean always fits */ }
        return reply;
    }

    /** Api.sentryEnable and sentryDisable pass their answers through here. */
    public static JSONObject changed(JSONObject reply, boolean on) {
        if (reply != null && reply.optBoolean("success")) {
            set(on);
            if (on && reply.optBoolean("deferred") && Units.app != null) CmdReceiver.toast(Units.app, Tr.ts("Sentry is on. It starts when you park and switch the car off."));
        }
        return reply;
    }

    static synchronized void set(boolean on) {
        saved = on;
        at = SystemClock.elapsedRealtime();
        turn++;
    }

    /** The saved setting in an answer from /config, or null when it isn't there. */
    static Boolean setting(JSONObject reply) {
        JSONObject c = reply == null ? null : reply.optJSONObject("config");
        Object v = c == null ? null : c.opt("enabled");
        return v instanceof Boolean ? (Boolean) v : null;
    }
}
