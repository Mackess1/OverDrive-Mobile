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
 *  - tyre pressure: a tyre below the low-pressure limit, or one losing pressure quickly.
 * Runs on every refresh of car data (in the app and the background job, see NotifJob).
 */
public final class Notif {
    private Notif() {}

    static final String CH_CHARGE = "charging", CH_TYRES = "tyres";
    static final int JOB_ID = 0x0D0A7F;
    static final long QUARTER = 15L * 60 * 1000;

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_notif", Context.MODE_PRIVATE); }

    public static boolean charging(Context c) { return sp(c).getBoolean("charging", true); }
    public static boolean tyres(Context c) { return sp(c).getBoolean("tyres", true); }
    /** Low-pressure limit in kPa (default 220 kPa = 2.2 bar = 32 psi). */
    public static int lowKpa(Context c) { return sp(c).getInt("lowKpa", 220); }

    public static void setCharging(Context c, boolean on) {
        sp(c).edit().putBoolean("charging", on).apply();
        if (!on) cancelLive(c);
        schedule(c);
    }
    public static void setTyres(Context c, boolean on) { sp(c).edit().putBoolean("tyres", on).apply(); schedule(c); }
    public static void setLowKpa(Context c, int k) { sp(c).edit().putInt("lowKpa", k).putString("tyreAlerted", "").apply(); }

    /** Background check every 15 minutes while any alert is on. */
    public static void schedule(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            if (!charging(c) && !tyres(c) && !Wid.any(c)) { js.cancel(JOB_ID); return; }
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
            parked(c, s);
            Wid.updateAll(c, s);
            if (charging(c)) checkCharging(c, s);
            if (tyres(c)) checkTyres(c, s);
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
            live(c, s, soc, soc, t, true);
            soon(c);
        } else if (now) {
            live(c, s, soc, p.getInt("startSoc", soc), p.getLong("startAt", t), false);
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
            post(c, CH_CHARGE, 11, title, body);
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
        if (soc >= 0 && start >= 0 && soc > start && mins >= 5 && soc < 100) {
            double perMin = (soc - start) / (double) mins;
            long left = Math.round((100 - soc) / perMin);
            if (left > 0 && left < 48 * 60) eta = Tr.ts("Full in about") + " " + duration(left * 60000L);
        }
        String title = Tr.ts("Charging") + (soc >= 0 ? " · " + soc + "%" : "");
        String text = join(kw, added, label(s));
        String big = join(text, eta, range(s));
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
            .setShowWhen(true)
            .setWhen(startAt)
            .setUsesChronometer(true)
            .setCategory(Notification.CATEGORY_PROGRESS);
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
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null || js.getPendingJob(JOB_ID + 1) != null) return;
            js.schedule(new JobInfo.Builder(JOB_ID + 1, new ComponentName(c, NotifJob.class))
                .setMinimumLatency(5 * 60 * 1000L)
                .setOverrideDeadline(10 * 60 * 1000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build());
        } catch (Throwable ignored) {}
    }

    static void channel(Context c, NotificationManager nm, String channel) {
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(channel) == null) {
            boolean tyre = CH_TYRES.equals(channel);
            nm.createNotificationChannel(new NotificationChannel(channel, Tr.ts(tyre ? "Tyre pressure" : "Charging"),
                tyre ? NotificationManager.IMPORTANCE_HIGH : NotificationManager.IMPORTANCE_DEFAULT));
        }
    }

    static String label(CarSnapshot s) {
        String l = s.getChargingLabel();
        if (l == null) return "";
        l = l.trim();
        return l.equalsIgnoreCase("charging") ? "" : Tr.ts(l);
    }

    static String range(CarSnapshot s) {
        Integer r = s.getRangeKm();
        if (r == null || r <= 0) return "";
        boolean mi = "mi".equalsIgnoreCase(s.getDistanceUnit());
        return (mi ? Math.round(r * 0.621371) + " mi" : r + " km") + " " + Tr.ts("range");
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
        if (lowText.length() > 0)
            post(c, CH_TYRES, 20, Tr.ts("Low tyre pressure"),
                lowText + " · " + Tr.ts("Low-pressure limit") + " " + fmt(low, psiUnit));
        if (dropText.length() > 0)
            post(c, CH_TYRES, 21, Tr.ts("Tyre losing pressure"), dropText.toString());
    }

    static String fmt(double kpa, boolean psi) {
        return psi ? Math.round(kpa / 6.89476) + " psi"
                   : String.format(Locale.getDefault(), "%.1f bar", kpa / 100.0);
    }

    static String fmtDelta(double kpa, boolean psi) {
        return psi ? Math.round(kpa / 6.89476) + " psi" : String.format(Locale.getDefault(), "%.1f bar", kpa / 100.0);
    }

    // ------------------------------------------------------------ posting

    @SuppressWarnings("deprecation")
    static void post(Context c, String channel, int id, String title, String text) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        channel(c, nm, channel);
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        PendingIntent pi = open == null ? null : PendingIntent.getActivity(c, id, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        int icon = c.getResources().getIdentifier(CH_TYRES.equals(channel) ? "ux_warn" : "ic_bolt", "drawable", c.getPackageName());
        if (icon == 0) icon = c.getResources().getIdentifier("ic_stat_od", "drawable", c.getPackageName());
        Notification.Builder b = (Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, channel) : new Notification.Builder(c))
            .setSmallIcon(icon)
            .setColor(CH_TYRES.equals(channel) ? 0xFFFF8A3D : Th.ACCENT)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(new Notification.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true);
        if (pi != null) b.setContentIntent(pi);
        try { nm.notify(0x0E00 + id, b.build()); } catch (Throwable ignored) {}
    }
}
