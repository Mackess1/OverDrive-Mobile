package com.overdrive.remote.alive;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import com.overdrive.remote.api.CarSnapshot;

import java.util.List;
import java.util.Locale;

/**
 * Car alerts as phone notifications:
 *  - charging started (battery %, power) and charging stopped / complete (final %, added, time);
 *  - tyre pressure: a tyre below the low-pressure limit, or one losing pressure quickly;
 *  - left unlocked or a window open, low battery, and new Sentry clips.
 * The phone works these out itself from the car's state; it doesn't use the car's own push messages.
 * Runs on every refresh of car data (in the app and the background job, see NotifJob).
 */
public final class Notif {
    private Notif() {}

    static final String CH_CHARGE = "charging_alerts", CH_TYRES = "tyres", CH_SECURITY = "security", CH_STATUS = "status",
        CH_SENTRY = "sentry", CH_BATTERY = "battery";
    /** Charging's first channel. It was too quiet to pop up, and Android doesn't let an app raise an existing channel. */
    static final String CH_CHARGE_OLD = "charging";
    static final int ORANGE = 0xFFFF8A3D;
    static final int ID_STATUS = 30;
    static final int JOB_ID = 0x0D0A7F;
    static final long QUARTER = 15L * 60 * 1000;

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_notif", Context.MODE_PRIVATE); }

    /** Either charging alert on: the live card while charging, or the finished/stopped one. */
    public static boolean charging(Context c) { return chargingLive(c) || chargingDone(c); }
    /** The card that stays up and updates while charging. Defaults to the old combined "Charging" switch. */
    public static boolean chargingLive(Context c) { return sp(c).getBoolean("chargingLive", sp(c).getBoolean("charging", true)); }
    /** "Charging complete" / "Charging stopped" when charging ends. */
    public static boolean chargingDone(Context c) { return sp(c).getBoolean("chargingDone", sp(c).getBoolean("charging", true)); }
    public static boolean tyres(Context c) { return tyreLow(c) || tyreDrop(c); }
    /** A tyre below the low-pressure limit. Defaults to the old combined "Tyre pressure" switch. */
    public static boolean tyreLow(Context c) { return sp(c).getBoolean("tyreLow", sp(c).getBoolean("tyres", true)); }
    /** A tyre losing pressure quickly, even above the limit. */
    public static boolean tyreDrop(Context c) { return sp(c).getBoolean("tyreDrop", sp(c).getBoolean("tyres", true)); }
    /** "Left unlocked" reminder while parked. Defaults to the old combined switch. */
    public static boolean unlocked(Context c) { return sp(c).getBoolean("unlocked", sp(c).getBoolean("security", true)); }
    /** "Window open" reminder while parked. */
    public static boolean windowOpen(Context c) { return sp(c).getBoolean("windowOpen", sp(c).getBoolean("security", true)); }
    /** "Scheduled climate is starting" when a scheduled precondition runs. */
    public static boolean scheduledClimate(Context c) { return sp(c).getBoolean("scheduledClimate", true); }
    public static void setScheduledClimate(Context c, boolean on) { sp(c).edit().putBoolean("scheduledClimate", on).apply(); }
    /** Optional always-there card with battery, range, lock state and Lock / Climate buttons. */
    public static boolean status(Context c) { return sp(c).getBoolean("status", false); }
    public static void setStatus(Context c, boolean on) {
        sp(c).edit().putBoolean("status", on).apply();
        schedule(c);
        if (!on) cancel(c, ID_STATUS);
        else try { CarSnapshot s = com.overdrive.remote.CarRepo.INSTANCE.cached(c); if (s != null) postStatus(c, s, System.currentTimeMillis() - s.getUpdatedAt() < 300000); } catch (Throwable ignored) {}
    }

    /** The car didn't answer: the card says so instead of showing its last state as if it were now. */
    static void unreachable(Context c) {
        try {
            CarSnapshot s = status(c) ? com.overdrive.remote.CarRepo.INSTANCE.cached(c) : null;
            if (s != null) { Tr.init(c); postStatus(c, s, false); }
        } catch (Throwable ignored) {}
    }

    @SuppressWarnings("deprecation")
    static void postStatus(Context c, CarSnapshot s, boolean live) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        channel(c, nm, CH_STATUS);
        Double socD = s.getSoc();
        int soc = socD == null ? -1 : (int) Math.round(socD);
        boolean unlocked = s.getLockOverall() == 2;
        String title = join(Tr.ts(NotifState.lock(s.getLockOverall(), PanelState.doorOpen(s))), soc >= 0 ? soc + "%" : "", range(s));
        Double cab = s.getInsideTempC();
        String text = join(label(s), s.getAcOn() ? Tr.ts("Climate on") : "", cab != null ? Tr.ts("Cabin") + " " + Units.temp(cab) : "");
        if (!live) { text = Tr.ts("Last known") + ": " + title; title = Tr.ts("Couldn't reach the car"); }
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        PendingIntent pi = open == null ? null : PendingIntent.getActivity(c, 13, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        int icon = c.getResources().getIdentifier("ic_car", "drawable", c.getPackageName());
        Notification.Builder b = (Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH_STATUS) : new Notification.Builder(c))
            .setSmallIcon(icon != 0 ? icon : android.R.drawable.stat_notify_more)
            .setColor(Th.ACCENT)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setWhen(s.getUpdatedAt()) // how old this is
            .setShowWhen(s.getUpdatedAt() > 0)
            .setCategory(Notification.CATEGORY_STATUS);
        if (soc >= 0) b.setProgress(100, soc, false);
        if (pi != null) b.setContentIntent(pi);
        try {
            int il = c.getResources().getIdentifier(unlocked ? "ic_lock" : "ic_unlock", "drawable", c.getPackageName());
            int ic = c.getResources().getIdentifier("ic_climate", "drawable", c.getPackageName());
            b.addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(c, il), Tr.ts(unlocked ? "Lock" : "Unlock"),
                Wid.cmd(c, unlocked ? "lock" : "unlock", 7500, -4, 0)).build());
            if (live) b.addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(c, ic), Tr.ts(s.getAcOn() ? "Climate off" : "Climate on"),
                Wid.cmd(c, "climate", 7500, -4, 1)).build());
        } catch (Throwable ignored) {}
        try { nm.notify(ID_STATUS, b.build()); } catch (Throwable ignored) {}
    }

    public static boolean sentry(Context c) { return sp(c).getBoolean("sentry", true); }
    public static void setSentry(Context c, boolean on) {
        // Turned back on: start from now, not from clips recorded while it was off.
        sp(c).edit().putBoolean("sentry", on).remove("clipTs").apply();
        schedule(c);
    }
    public static boolean battery(Context c) { return sp(c).getBoolean("battery", true); }
    public static void setBattery(Context c, boolean on) { sp(c).edit().putBoolean("battery", on).apply(); schedule(c); }

    public static boolean security(Context c) { return unlocked(c) || windowOpen(c); }
    public static void setUnlocked(Context c, boolean on) {
        sp(c).edit().putBoolean("unlocked", on).apply();
        if (!on) cancel(c, ID_UNLOCKED);
        schedule(c);
    }
    public static void setWindowOpen(Context c, boolean on) {
        sp(c).edit().putBoolean("windowOpen", on).apply();
        if (!on) cancel(c, ID_WINDOW);
        schedule(c);
    }
    static final int ID_UNLOCKED = 21, ID_WINDOW = 22, ID_TYRE_DROP = 23, ID_SENTRY = 24, ID_BATTERY = 25, ID_TEST = 26;
    /** How long the car must stay parked and unlocked (or with a window open) before reminding. */
    static final long REMIND_AFTER = 5 * 60 * 1000L;
    /** Low-pressure limit in kPa (default 220 kPa = 2.2 bar = 32 psi). */
    public static int lowKpa(Context c) { return sp(c).getInt("lowKpa", 220); }

    public static void setChargingLive(Context c, boolean on) {
        sp(c).edit().putBoolean("chargingLive", on).apply();
        if (!on) cancelLive(c);
        schedule(c);
    }
    public static void setChargingDone(Context c, boolean on) { sp(c).edit().putBoolean("chargingDone", on).apply(); schedule(c); }
    public static void setTyreLow(Context c, boolean on) { sp(c).edit().putBoolean("tyreLow", on).apply(); schedule(c); }
    public static void setTyreDrop(Context c, boolean on) { sp(c).edit().putBoolean("tyreDrop", on).apply(); schedule(c); }
    public static void setLowKpa(Context c, int k) { sp(c).edit().putInt("lowKpa", k).putString("tyreAlerted", "").apply(); }

    /** Background check every 15 minutes while any alert is on. */
    public static void schedule(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            if (!charging(c) && !tyres(c) && !security(c) && !status(c) && !sentry(c) && !battery(c) && !Wid.any(c)) { js.cancel(JOB_ID); return; }
            if (js.getPendingJob(JOB_ID) != null) return;
            js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, NotifJob.class))
                .setPeriodic(QUARTER)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build());
        } catch (Throwable ignored) {}
    }

    /** Called with every fresh snapshot of the car (CarRepo.refreshBlocking). */
    public static void onSnapshot(Context c, CarSnapshot s) {
        if (c == null || s == null) return;
        try {
            Tr.init(c);
            sp(c).edit().putLong("checkedAt", System.currentTimeMillis()).apply();
            parked(c, s);
            Wid.updateAll(c, s);
            if (charging(c)) checkCharging(c, s);
            if (tyres(c)) checkTyres(c, s);
            if (security(c)) checkSecurity(c, s);
            if (battery(c)) checkBattery(c, s);
            if (sentry(c) && !FastService.running) sentrySoon(c);
            if (status(c)) postStatus(c, s, true);
            QsTile.refreshAll(c);
        } catch (Throwable ignored) {}
    }

    /** Remembers when the car was switched off, for "Parked · 2 h 14 min". */
    static void parked(Context c, CarSnapshot s) {
        SharedPreferences p = sp(c);
        boolean on = s.getAccOn();
        boolean wasOn = p.getBoolean("accOn", true);
        if (!on && (wasOn || p.getLong("parkedAt", 0) == 0) && p.contains("accOn")) p.edit().putLong("parkedAt", System.currentTimeMillis()).apply();
        if (on) p.edit().putLong("parkedAt", 0).apply();
        p.edit().putBoolean("accOn", on).apply();
    }

    // ------------------------------------------------------------ low battery

    static final int LOW_SOC = 20;

    static void checkBattery(Context c, CarSnapshot s) {
        Double soc = s.getSoc();
        if (soc == null) return;
        SharedPreferences p = sp(c);
        boolean told = p.getBoolean("lowBattery", false);
        boolean now = NotifState.low(soc, s.getCharging(), told);
        if (now != told) p.edit().putBoolean("lowBattery", now).apply();
        if (now && !told) post(c, CH_BATTERY, ID_BATTERY, Tr.ts("Battery is low"), join(Tr.ts("Battery") + " " + Math.round(soc) + "%", range(s)));
        else if (!now && told) cancel(c, ID_BATTERY);
    }

    // ------------------------------------------------------------ Sentry

    private static long sentryAt;

    /** After a refresh: look for new clips in the background, at most once a minute. */
    static void sentrySoon(final Context c) {
        synchronized (Notif.class) {
            long now = android.os.SystemClock.elapsedRealtime();
            if (sentryAt != 0 && now - sentryAt < 60000) return;
            sentryAt = now;
        }
        new Thread(new Runnable() { public void run() {
            try { checkSentry(c.getApplicationContext(), 20); } catch (Throwable nextTime) { /* the car didn't answer */ }
        } }, "od-sentry").start();
    }

    private static final Object SENTRY = new Object();

    /** Compares the car's newest Sentry clips with the last one seen. Blocks: call it off the main thread.
     *  True when the car gave an answer; false when there was nothing to ask or it isn't ready. */
    static boolean checkSentry(Context c, int size) throws Exception {
        if (!sentry(c)) return false;
        synchronized (SENTRY) {
            org.json.JSONObject j = OdKit.api(c).get("/api/recordings?page=1&pageSize=" + size + "&group=event", 20000);
            if (j == null || !j.optBoolean("success") || j.optBoolean("warming")) return false; // the car is still reading its clips
            SharedPreferences p = sp(c);
            long last = p.getLong("clipTs", -1);
            NotifState.Clips n = NotifState.clips(j.optJSONArray("recordings"), last, System.currentTimeMillis());
            if (n.count == size && size < 20) return checkSentry(c, 20); // more than fit: count them all
            if (n.newest != last) p.edit().putLong("clipTs", n.newest).apply();
            if (n.count == 0) return true;
            post(c, CH_SENTRY, ID_SENTRY, n.count == 1 ? Tr.ts("Sentry recorded an event") : Tr.ts("New Sentry events") + ": " + n.count,
                join(OdSentry.line(n.clip), n.clip.optString("timeFormatted")));
            return true;
        }
    }

    // ------------------------------------------------------------ left unlocked / window open

    static void checkSecurity(Context c, CarSnapshot s) {
        SharedPreferences p = sp(c);
        long now = System.currentTimeMillis();
        boolean parked = !s.getAccOn();
        boolean unlocked = unlocked(c) && parked && s.getLockOverall() == 2;
        if (!unlocked) {
            if (p.getLong("unlockedSince", 0) != 0 || p.getBoolean("unlockAlerted", false)) {
                p.edit().putLong("unlockedSince", 0).putBoolean("unlockAlerted", false).apply();
                cancel(c, ID_UNLOCKED);
            }
        } else {
            long since = p.getLong("unlockedSince", 0);
            if (since == 0) { p.edit().putLong("unlockedSince", now).apply(); soon(c); }
            else if (now - since >= REMIND_AFTER && !p.getBoolean("unlockAlerted", false)) {
                p.edit().putBoolean("unlockAlerted", true).apply();
                Notification.Action lock = null;
                try {
                    int ic = c.getResources().getIdentifier("ic_lock", "drawable", c.getPackageName());
                    lock = new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(c, ic), Tr.ts("Lock"),
                        Wid.cmd(c, "lock", 7400, -3, 0)).build();
                } catch (Throwable ignored) {}
                long at = parkedAt(c);
                postWith(c, CH_SECURITY, ID_UNLOCKED, Tr.ts("Your car is unlocked"),
                    Tr.ts("It's parked and has been unlocked for a while.") + (at > 0 ? " " + Tr.ts("Parked") + " " + duration(now - at) + "." : ""), lock);
            }
        }
        java.util.Map w = s.getWindowsPercent();
        boolean open = false;
        if (w != null) for (Object v : w.values()) if (v instanceof Number && ((Number) v).intValue() > 0) open = true;
        open = open && parked && windowOpen(c);
        if (!open) {
            if (p.getLong("windowSince", 0) != 0 || p.getBoolean("windowAlerted", false)) {
                p.edit().putLong("windowSince", 0).putBoolean("windowAlerted", false).apply();
                cancel(c, ID_WINDOW);
            }
        } else {
            long since = p.getLong("windowSince", 0);
            if (since == 0) { p.edit().putLong("windowSince", now).apply(); soon(c); }
            else if (now - since >= REMIND_AFTER && !p.getBoolean("windowAlerted", false)) {
                p.edit().putBoolean("windowAlerted", true).apply();
                postWith(c, CH_SECURITY, ID_WINDOW, Tr.ts("A window is open"), Tr.ts("Your car is parked with a window open. Open the app to close it."), null);
            }
        }
    }

    static long parkedAt(Context c) { return sp(c).getLong("parkedAt", 0); }

    static void cancel(Context c, int id) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(0x0E00 + id);
    }

    // ------------------------------------------------------------ charging

    static void checkCharging(Context c, CarSnapshot s) {
        SharedPreferences p = sp(c);
        boolean was = p.getBoolean("wasCharging", false);
        boolean now = s.getCharging();
        boolean known = p.contains("wasCharging");
        Double socD = s.getSoc();
        int soc = socD == null ? -1 : (int) Math.round(socD);
        long t = System.currentTimeMillis();
        if (now && !was) {
            p.edit().putBoolean("wasCharging", true).putInt("startSoc", soc).putLong("startAt", t).apply();
            if (chargingLive(c)) live(c, s, soc, soc, t, true);
            soon(c);
        } else if (now) {
            if (chargingLive(c)) live(c, s, soc, p.getInt("startSoc", soc), p.getLong("startAt", t), false);
            soon(c);
        } else if (!now && was) {
            cancelLive(c);
            int start = p.getInt("startSoc", -1);
            long at = p.getLong("startAt", 0);
            p.edit().putBoolean("wasCharging", false).apply();
            boolean full = soc >= 99;
            String title = full ? Tr.ts("Charging complete") : Tr.ts("Charging stopped");
            String added = soc >= 0 && start >= 0 && soc > start ? "+" + (soc - start) + "%" : "";
            String took = at > 0 ? duration(t - at) : "";
            String body = join(soc >= 0 ? Tr.ts("Battery") + " " + soc + "%" : "", added, took, range(s));
            if (chargingDone(c)) post(c, CH_CHARGE, 11, title, body);
            try { ((JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).cancel(JOB_ID + 1); } catch (Throwable ignored) {}
        } else if (!known) {
            p.edit().putBoolean("wasCharging", now).apply();
        }
    }

    static final int LIVE_ID = 0x0E00 + 12;

    /** The charging notification that stays up and updates: %, power, added, time to full. */
    @SuppressWarnings("deprecation")
    static void live(Context c, CarSnapshot s, int soc, int start, long startAt, boolean first) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        channel(c, nm, CH_CHARGE);
        String kw = s.getChargingKw() > 0.05 ? String.format(Locale.getDefault(), "%.1f kW", s.getChargingKw()) : "";
        String added = soc >= 0 && start >= 0 && soc > start ? "+" + (soc - start) + "%" : "";
        long mins = (System.currentTimeMillis() - startAt) / 60000;
        String eta = "";
        long left = -1;
        if (soc >= 0 && start >= 0 && soc > start && mins >= 5 && soc < 100) {
            double perMin = (soc - start) / (double) mins;
            left = Math.round((100 - soc) / perMin);
            if (left <= 0 || left >= 48 * 60) left = -1;
            else eta = duration(left * 60000L) + " " + Tr.ts("to full");
        }
        // Title: what it is and when it's done, so the compact / lock-screen pill says it all.
        String title = Tr.ts("Car charging") + (soc >= 0 ? " · " + soc + "%" : "") + (eta.isEmpty() ? "" : " · " + eta);
        String text = join(eta.isEmpty() ? Tr.ts("Working out time to full…") : "", kw, added, label(s));
        String big = join(text, range(s));
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        PendingIntent pi = open == null ? null : PendingIntent.getActivity(c, 12, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        int icon = c.getResources().getIdentifier("ic_bolt", "drawable", c.getPackageName());
        Notification.Builder b = (Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH_CHARGE) : new Notification.Builder(c))
            .setSmallIcon(icon != 0 ? icon : android.R.drawable.stat_sys_download)
            .setColor(Th.ACCENT)
            .setContentTitle(title)
            .setContentText(text.isEmpty() ? Tr.ts("Charging started") : text)
            .setStyle(new Notification.BigTextStyle().bigText(big.isEmpty() ? Tr.ts("Charging started") : big))
            .setOngoing(true)
            .setOnlyAlertOnce(true) // sound once when charging starts, then quiet updates
            .setCategory(Notification.CATEGORY_PROGRESS);
        if (left > 0) {
            // A live countdown to full instead of time spent charging.
            b.setShowWhen(true).setWhen(System.currentTimeMillis() + left * 60000L).setUsesChronometer(true);
            if (Build.VERSION.SDK_INT >= 24) b.setChronometerCountDown(true);
        } else {
            b.setShowWhen(false);
        }
        if (soc >= 0) b.setProgress(100, soc, false);
        if (first) b.setSubText(Tr.ts("Charging started"));
        if (pi != null) b.setContentIntent(pi);
        try { nm.notify(LIVE_ID, b.build()); } catch (Throwable ignored) {}
    }

    static void cancelLive(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(LIVE_ID);
    }

    /** While charging, check again in about 5 minutes. */
    static void soon(Context c) {
        if (NotifJob.soonRunning) { NotifJob.again = true; return; }
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js != null && js.getPendingJob(JOB_ID + 1) == null) scheduleSoon(c);
    }

    static void scheduleSoon(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            js.schedule(new JobInfo.Builder(JOB_ID + 1, new ComponentName(c, NotifJob.class))
                .setMinimumLatency(5 * 60 * 1000L)
                .setOverrideDeadline(10 * 60 * 1000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build());
        } catch (Throwable ignored) {}
    }

    static void channel(Context c, NotificationManager nm, String channel) {
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(channel) == null) {
            String name = "Charging";
            int level = NotificationManager.IMPORTANCE_HIGH; // pops up
            switch (channel) {
                case CH_STATUS: name = "Car status"; level = NotificationManager.IMPORTANCE_LOW; break;
                case CH_SECURITY: name = "Security reminders"; break;
                case CH_TYRES: name = "Tyre pressure"; break;
                case CH_SENTRY: name = "Sentry events"; break;
                case CH_BATTERY: name = "Low battery"; break;
                default:
                    NotificationChannel old = nm.getNotificationChannel(CH_CHARGE_OLD);
                    if (old != null && old.getImportance() == NotificationManager.IMPORTANCE_NONE) level = NotificationManager.IMPORTANCE_NONE; // they turned it off
                    nm.deleteNotificationChannel(CH_CHARGE_OLD);
            }
            nm.createNotificationChannel(new NotificationChannel(channel, Tr.ts(name), level));
        }
    }

    static String label(CarSnapshot s) {
        String l = s.getChargingLabel();
        if (l == null) return "";
        l = l.trim();
        return l.equalsIgnoreCase("charging") || l.equalsIgnoreCase("unavailable") ? "" : Tr.ts(l);
    }

    static String range(CarSnapshot s) {
        int r = Units.range(s);
        if (r <= 0) return "";
        return r + " " + Units.distUnit(s) + " " + Tr.ts("range");
    }

    static String duration(long ms) {
        long m = Math.max(1, ms / 60000);
        return m < 60 ? m + " min" : (m / 60) + " h " + (m % 60) + " min";
    }

    static String join(String... parts) {
        StringBuilder b = new StringBuilder();
        for (String x : parts) if (x != null && !x.isEmpty()) { if (b.length() > 0) b.append(" · "); b.append(x); }
        return b.toString();
    }

    // ------------------------------------------------------------ tyres

    static void checkTyres(Context c, CarSnapshot s) {
        List<CarSnapshot.Tyre> list = s.getTyres();
        if (list == null || list.isEmpty()) return;
        SharedPreferences p = sp(c);
        int low = lowKpa(c);
        String alerted = p.getString("tyreAlerted", "");
        StringBuilder lowNow = new StringBuilder();
        StringBuilder lowText = new StringBuilder();
        StringBuilder dropText = new StringBuilder();
        SharedPreferences.Editor e = p.edit();
        boolean psiUnit = "mi".equalsIgnoreCase(s.getDistanceUnit());
        for (CarSnapshot.Tyre ty : list) {
            if (ty == null || ty.getName() == null) continue;
            Double k = ty.getKPa();
            if (k == null && ty.getPsi() != null) k = ty.getPsi() * 6.89476;
            if (k == null || k < 20) continue; // no reading (sensors usually wake when driving)
            String n = ty.getName();
            String key = "kpa_" + n;
            float prev = p.getFloat(key, -1f);
            long prevAt = p.getLong("at_" + n, 0);
            e.putFloat(key, k.floatValue()).putLong("at_" + n, System.currentTimeMillis());
            String reading = Tr.ts(n) + " " + fmt(k, psiUnit);
            if (k < low) {
                lowNow.append(n).append(',');
                if (!alerted.contains(n + ",")) { if (lowText.length() > 0) lowText.append(" · "); lowText.append(reading); }
            }
            // quick loss: 20 kPa (3 psi) or more since the last reading in the past 6 hours
            if (prev > 0 && prev - k >= 20 && System.currentTimeMillis() - prevAt < 6 * 3600 * 1000L && k >= low) {
                if (dropText.length() > 0) dropText.append(" · ");
                dropText.append(reading).append(" (−").append(fmtDelta(prev - k, psiUnit)).append(")");
            }
        }
        e.putString("tyreAlerted", lowNow.toString()).apply();
        if (lowText.length() > 0 && tyreLow(c))
            post(c, CH_TYRES, 20, Tr.ts("Low tyre pressure"),
                lowText + " · " + Tr.ts("Low-pressure limit") + " " + fmt(low, psiUnit));
        if (dropText.length() > 0 && tyreDrop(c))
            post(c, CH_TYRES, ID_TYRE_DROP, Tr.ts("Tyre losing pressure"), dropText.toString());
    }

    static String fmt(double kpa, boolean psi) {
        return Units.p(kpa);
    }

    static String fmtDelta(double kpa, boolean psi) {
        return Units.p(kpa);
    }

    // ------------------------------------------------------------ posting

    static void post(Context c, String channel, int id, String title, String text) { postWith(c, channel, id, title, text, null); }

    @SuppressWarnings("deprecation")
    static void postWith(Context c, String channel, int id, String title, String text, Notification.Action action) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        channel(c, nm, channel);
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        PendingIntent pi = open == null ? null : PendingIntent.getActivity(c, id, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        int icon = c.getResources().getIdentifier(CH_SECURITY.equals(channel) ? "ic_unlock" : CH_TYRES.equals(channel) ? "ux_warn" : CH_SENTRY.equals(channel) ? "ux_shield" : CH_BATTERY.equals(channel) ? "ux_battery" : "ic_bolt", "drawable", c.getPackageName());
        if (icon == 0) icon = c.getResources().getIdentifier("ic_stat_od", "drawable", c.getPackageName());
        Notification.Builder b = (Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, channel) : new Notification.Builder(c))
            .setSmallIcon(icon)
            .setColor(CH_CHARGE.equals(channel) ? Th.ACCENT : ORANGE)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(new Notification.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true);
        if (pi != null) b.setContentIntent(pi);
        if (action != null) b.addAction(action);
        try { nm.notify(0x0E00 + id, b.build()); } catch (Throwable ignored) {}
    }
}
