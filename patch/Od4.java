package com.overdrive.remote.alive;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.pages.Act;
import com.overdrive.remote.pages.AutomationsPage;
import com.overdrive.remote.pages.ChargingPage;
import com.overdrive.remote.pages.ConfigPage;
import com.overdrive.remote.pages.JsonViewPage;
import com.overdrive.remote.pages.Save;
import com.overdrive.remote.pages.Src;
import com.overdrive.remote.pages.TripDetailPage;
import com.overdrive.remote.pages.TripsPage;
import com.overdrive.remote.ux.Page;

import org.json.JSONObject;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 4.0 wiring. MainActivity.push passes every page through swap(): trips, automations, battery and
 * (while charging) charging open in their 4.0 versions, each keeping a button to the original.
 * Pages opened with OdPage.pushRaw skip this. release.py makes the third tab Trips and the fourth Sentry.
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
            if (p instanceof JsonViewPage && "Charging session".equals(p.getTitle())) {
                java.lang.reflect.Field f = JsonViewPage.class.getDeclaredField("data");
                f.setAccessible(true);
                return new OdSession(m, (JSONObject) f.get(p), p);
            }
            if (p instanceof AutomationsPage) return new OdRules(m, p);
            if (p instanceof ConfigPage) {
                Page fixed = CarSettings.fix(m, p.getTitle());
                if (fixed != null) return fixed;
            }
            if (p instanceof ConfigPage && ("Battery health".equals(p.getTitle()) || Tr.ts("Battery health").equals(p.getTitle()))) return new OdBattery(m, p);
            if (p instanceof ConfigPage && ("Notifications".equals(p.getTitle()) || Tr.ts("Notifications").equals(p.getTitle()))) return new NotifPage(m);
            if (p instanceof ConfigPage && ("Remote access".equals(p.getTitle()) || Tr.ts("Remote access").equals(p.getTitle()))) return remoteAccess(m);
            if (p instanceof ChargingPage) {
                CarSnapshot s = OdCmd.snap(m);
                if (s != null && s.getCharging()) return new OdCharge(m);
            }
        } catch (Throwable keepOriginal) { /* the original page still works */ }
        return p;
    }

    /** The car only takes saves on /config; the settings themselves come with /status, under "config". */
    static Page remoteAccess(MainActivity m) {
        Set<String> switches = new HashSet<>(Arrays.asList("enabled", "keepBluetoothOn", "unlockEnabled", "lockEnabled", "keyFobEnabled",
            "keyFobLockEnabled", "lockWithKeyInside", "confirmWithVehicle", "cloudFallback", "parkedPhoneAudioOff", "dryRun", "notifyPush", "notifyTelegram"));
        Set<String> none = Collections.emptySet();
        List<String> auto = Collections.emptyList();
        String status = "/api/remote-access/status";
        return new ConfigPage(m, "Remote access", "Phone-as-key, Bluetooth proximity and trusted devices.", Arrays.asList(
            new Src("Settings", status, new Save.Patch("/api/remote-access/config", "POST"), auto, switches, none, true),
            new Src("Status", status, Save.None.INSTANCE, auto, null, switches, true),
            new Src("Devices", "/api/remote-access/devices", Save.None.INSTANCE, auto, null, none, true)),
            Collections.<Act>emptyList(), "ux_key", Th.BLUE);
    }

    /** Climate has no tab any more: hold a climate button. */
    static void climate(MainActivity m) { m.push(new com.overdrive.remote.pages.ClimatePage(m)); }

    /** The third and fourth tabs' first pages. */
    public static Page tripsRoot(MainActivity m) {
        Page p = new TripsPage(m);
        tripsTab = new java.lang.ref.WeakReference<>(p);
        return p;
    }

    private static java.lang.ref.WeakReference<Page> tripsTab;

    /** TripsPage.isRoot: the tab's own page has no back arrow. */
    public static boolean isTab(Page p) { return tripsTab != null && tripsTab.get() == p; }

    public static Page sentryRoot(MainActivity m) { return new OdSentry(m, true); }

    /** "Turn car on" on Controls. True when this car's Start is the climate and it has been sent. */
    public static boolean start(Page p) {
        MainActivity m = p.getHost();
        if (!OdCmd.startsClimate(m)) return false;
        int t = new com.overdrive.remote.Prefs(m).getClimateTemp();
        OdCmd.send(m, Tr.ts("Climate") + " " + Units.temp(t), a -> a.climateOn(t));
        return true;
    }
}
