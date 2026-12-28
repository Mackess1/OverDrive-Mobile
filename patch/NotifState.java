package com.overdrive.remote.alive;

import org.json.JSONArray;
import org.json.JSONObject;

/** The decisions behind Notif's alerts, without Android, so they can be checked on their own. */
final class NotifState {
    private NotifState() {}

    /** The doors in words. The car doesn't always know the lock, and then this says nothing rather than "Locked". */
    static String lock(int overall, boolean open) { return open ? "Door open" : overall == 1 ? "Locked" : overall == 2 ? "Unlocked" : ""; }

    /** Whether the battery counts as low. Once told, it stays low until it is above 25% or charging, so 20-21% doesn't repeat. */
    static boolean low(double soc, boolean charging, boolean told) {
        return !charging && soc >= 0 && (soc <= Notif.LOW_SOC || told && soc <= Notif.LOW_SOC + 5);
    }

    /** A tyre that lost 20 kPa (3 psi) or more within 6 hours. Below the limit the low-pressure alert says it, unless that one is off. */
    static boolean lostFast(double before, double now, long ageMs, int low, boolean lowOn) {
        return before > 0 && before - now >= 20 && ageMs < 6 * 3600 * 1000L && (now >= low || !lowOn);
    }

    /** Fast alerts: milliseconds until the next look. 30 seconds, doubling up to 5 minutes while the car can't be reached. */
    static long pause(int fails) { return Math.min(30000L << Math.min(fails, 4), 300000L); }

    static final class Clips { long newest; int count; JSONObject clip; }

    /** Sentry clips newer than last. The first look (last < 0) only remembers where to start; clips over a day old stay quiet. */
    static Clips clips(JSONArray list, long last, long now) {
        Clips r = new Clips();
        r.newest = Math.max(last, 0);
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null || !("sentry".equals(o.optString("type")) || "proximity".equals(o.optString("type")))) continue;
            long ts = o.optLong("timestamp");
            if (last >= 0 && ts > last && now - ts < 24 * 3600 * 1000L) r.count++;
            if (ts > r.newest) { r.newest = ts; r.clip = o; }
        }
        return r;
    }
}
