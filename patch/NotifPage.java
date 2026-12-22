package com.overdrive.remote.alive;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import com.overdrive.remote.MainActivity;

import java.util.Arrays;
import java.util.Collections;

/** Notifications: what the phone needs to show alerts, a test, and which alerts it makes from the car's state. */
final class NotifPage extends CarPage {
    private String drawn;
    private boolean watching;

    NotifPage(MainActivity h) { super(h, "Notifications"); }

    @Override void load() {
        final boolean on = allowed(c), free = unrestricted(c);
        drawn = on + "," + free;
        getBody().removeAllViews();
        long at = Notif.sp(c).getLong("checkedAt", 0);
        part(Tr.ts("This phone"), Arrays.asList(
            row(Tr.ts("Notifications"), Tr.ts("Tap to open Android's settings"), "ux_bell", on ? Th.ACCENT : Notif.ORANGE,
                Tr.ts(on ? "Allowed" : "Blocked"), () -> openNotifications(c)),
            row(Tr.ts("Background checks"), Tr.ts(free ? "Android lets the app check on time" : "Android may delay alerts. Set Overdrive Mobile to Unrestricted or Not optimized."),
                "ux_battery", free ? Th.ACCENT : Notif.ORANGE, Tr.ts(free ? "Unrestricted" : "Limited"), this::openBattery),
            info(Tr.ts("Last checked"), at == 0 ? Tr.ts("Not yet") : date(at))));
        button(Tr.ts("Send test notification"), 1, "ux_bell", this::test);
        part(Tr.ts(FastService.TITLE), Collections.singletonList(sw(Tr.ts("Check every 30 seconds"),
            Tr.ts("Sentry alerts arrive within about a minute. Keeps a notification in the shade and uses more battery and mobile data."),
            FastService.on(c), v -> { FastService.set(c, v); if (v) Hooks.askNotifications(c); })));
        Hooks.alertsSection(this);
        // Coming back from Android's settings: show what changed there.
        if (!watching) {
            watching = true;
            getBody().getViewTreeObserver().addOnWindowFocusChangeListener(f -> {
                if (f && !(allowed(c) + "," + unrestricted(c)).equals(drawn)) load();
            });
        }
    }

    private void test() {
        if (!allowed(c)) {
            say(Tr.ts("Notifications are blocked. Allow them for Overdrive Mobile, then try again."));
            openNotifications(c);
            return;
        }
        Notif.post(c, Notif.CH_SECURITY, Notif.ID_TEST, Tr.ts("Test notification"), Tr.ts("Notifications from Overdrive Mobile work on this phone."));
    }

    static boolean allowed(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return false;
        return Build.VERSION.SDK_INT < 24 || nm.areNotificationsEnabled();
    }

    static boolean unrestricted(Context c) {
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        return Build.VERSION.SDK_INT < 23 || pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }

    static void openNotifications(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                c.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName()));
                return;
            }
        } catch (RuntimeException noSuchScreen) { /* use the app's own details page */ }
        openDetails(c);
    }

    private void openBattery() {
        try { c.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
        catch (RuntimeException noSuchScreen) { openDetails(c); }
    }

    private static void openDetails(Context c) {
        try { c.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.getPackageName()))); }
        catch (RuntimeException ignored) { /* nothing else to open */ }
    }
}
