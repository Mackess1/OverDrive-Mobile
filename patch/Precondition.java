package com.overdrive.remote.alive;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import com.overdrive.remote.api.CarSnapshot;

import java.util.Calendar;

/**
 * Scheduled climate: on the chosen days, at the chosen time, the app checks the car and turns the
 * climate on if it is off, using the A/C temperature from Climate. Reschedules itself after every run,
 * after a reboot and after an update.
 */
public final class Precondition extends BroadcastReceiver {
    static final String ACTION = "com.overdrive.remote.PRECONDITION";
    static final int REQ = 7600;

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_precond", 0); }
    public static boolean on(Context c) { return sp(c).getBoolean("on", false); }
    public static int hour(Context c) { return sp(c).getInt("hour", 7); }
    public static int minute(Context c) { return sp(c).getInt("minute", 30); }
    /** Bit 0 = Monday … bit 6 = Sunday. Default weekdays. */
    public static int days(Context c) { return sp(c).getInt("days", 0x1F); }

    public static void set(Context c, boolean on, int hour, int minute, int days) {
        sp(c).edit().putBoolean("on", on).putInt("hour", hour).putInt("minute", minute).putInt("days", days).apply();
        schedule(c);
    }

    /** Next run in ms, or 0 when off or no day is chosen. */
    public static long next(Context c) {
        if (!on(c) || days(c) == 0) return 0;
        Calendar k = Calendar.getInstance();
        long now = k.getTimeInMillis();
        k.set(Calendar.HOUR_OF_DAY, hour(c));
        k.set(Calendar.MINUTE, minute(c));
        k.set(Calendar.SECOND, 0);
        k.set(Calendar.MILLISECOND, 0);
        for (int i = 0; i < 8; i++) {
            int dow = (k.get(Calendar.DAY_OF_WEEK) + 5) % 7; // Monday = 0
            if ((days(c) & (1 << dow)) != 0 && k.getTimeInMillis() > now + 30000) return k.getTimeInMillis();
            k.add(Calendar.DAY_OF_MONTH, 1);
        }
        return 0;
    }

    static PendingIntent pi(Context c) {
        Intent i = new Intent(c, Precondition.class).setAction(ACTION);
        return PendingIntent.getBroadcast(c, REQ, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    public static void schedule(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            PendingIntent p = pi(c);
            long at = next(c);
            am.cancel(p);
            if (at == 0) return;
            boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
            try {
                if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
            } catch (SecurityException e) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
            }
        } catch (Throwable ignored) {}
    }

    @Override public void onReceive(final Context ctx, Intent intent) {
        final Context c = ctx.getApplicationContext();
        String a = intent == null ? null : intent.getAction();
        if (!ACTION.equals(a)) { schedule(c); return; } // boot or update
        final PendingResult done = goAsync();
        new Thread(new Runnable() { public void run() {
            try {
                Tr.init(c);
                CarSnapshot s = com.overdrive.remote.CarRepo.INSTANCE.refreshBlocking(c);
                if (s != null && !s.getAcOn()) {
                    Intent go = new Intent().setClassName(c, "com.overdrive.remote.widget.WidgetActionReceiver")
                        .setAction("com.overdrive.remote.WIDGET_ACTION").putExtra("cmd", "climate");
                    c.sendBroadcast(go);
                    if (Notif.scheduledClimate(c)) Notif.post(c, Notif.CH_STATUS, 31, Tr.ts("Scheduled climate"),
                        Tr.ts("Climate is starting so the car is comfortable when you leave."));
                }
            } catch (Throwable ignored) {
            } finally {
                schedule(c);
                try { done.finish(); } catch (Throwable ignored) {}
            }
        } }).start();
    }
}
