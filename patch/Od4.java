package com.overdrive.remote.alive;

import android.content.Context;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.pages.AutomationsPage;
import com.overdrive.remote.pages.ChargingPage;
import com.overdrive.remote.pages.ClipsPage;
import com.overdrive.remote.pages.ConfigPage;
import com.overdrive.remote.pages.TripDetailPage;
import com.overdrive.remote.ux.Page;

import org.json.JSONObject;

/**
 * 4.0 wiring. MainActivity.push passes every page through swap(): trips, automations, battery and
 * (while charging) charging open in their 4.0 versions, each keeping a button to the original.
 * Pages opened with OdPage.pushRaw skip this. The Sentry tab's root is OdSentry.
 */
public final class Od4 {
    private Od4() {}

    static boolean raw;

    public static Page swap(MainActivity m, Page p) {
        if (raw || p == null || p instanceof OdPage) return p;
        try {
            if (p instanceof TripDetailPage) {
                java.lang.reflect.Field f = TripDetailPage.class.getDeclaredField("t");
                f.setAccessible(true);
                JSONObject t = (JSONObject) f.get(p);
                if (t != null) return new OdTrip(m, t, p);
            }
            if (p instanceof AutomationsPage) return new OdRules(m, p);
            if (p instanceof ConfigPage && ("Battery health".equals(p.getTitle()) || Tr.ts("Battery health").equals(p.getTitle()))) return new OdBattery(m, p);
            if (p instanceof ChargingPage) {
                CarSnapshot s = OdCmd.snap(m);
                if (s != null && s.getCharging()) return new OdCharge(m);
            }
        } catch (Throwable keepOriginal) { /* the original page still works */ }
        return p;
    }

    /** The Sentry tab's first page. */
    public static Page sentryRoot(MainActivity m) {
        try { return new OdSentry(m); } catch (Throwable t) { return new ClipsPage(m, false); }
    }

    static boolean wheelOn(Context c) { return c.getSharedPreferences("od4", 0).getBoolean("wheel", true); }

    static void setWheel(Context c, boolean on) { c.getSharedPreferences("od4", 0).edit().putBoolean("wheel", on).apply(); }
}
