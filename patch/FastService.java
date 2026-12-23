package com.overdrive.remote.alive;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import com.overdrive.remote.CarRepo;

/**
 * Fast alerts (off by default): looks for new Sentry clips every 30 seconds and reads the car's state every 2 minutes.
 * Android only allows that with a permanent notification. If Android stops it, NotifJob's 15-minute check still runs.
 */
public final class FastService extends Service {
    static final String TITLE = "Fast alerts";
    private static final String CHANNEL = "od_fast";
    private static final long STATE_EVERY = 2 * 60 * 1000L;
    static volatile boolean running;

    private volatile boolean stopped;
    private Thread loop;
    private PowerManager.WakeLock awake;

    static boolean on(Context c) { return Notif.sp(c).getBoolean("fast", false); }

    static void set(Context c, boolean on) {
        Notif.sp(c).edit().putBoolean("fast", on).apply();
        sync(c);
    }

    /** Starts or stops the service to match the switch. Android refuses a start from the background; opening the app tries again. */
    static void sync(Context c) {
        try {
            Intent i = new Intent(c, FastService.class);
            if (!on(c)) c.stopService(i);
            else if (!running) c.startForegroundService(i);
        } catch (RuntimeException e) { Log.w(CHANNEL, "Start", e); }
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        try {
            Tr.init(this);
            String title = Tr.ts(TITLE);
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel(CHANNEL, title, NotificationManager.IMPORTANCE_LOW));
            Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
            Notification.Builder b = new Notification.Builder(this, CHANNEL)
                    .setSmallIcon(android.R.drawable.stat_notify_more).setOngoing(true).setShowWhen(false)
                    .setContentTitle(title).setContentText(Tr.ts("Watching your car for changes"));
            if (open != null) b.setContentIntent(PendingIntent.getActivity(this, 14, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            startForeground(0xFA57, b.build());
        } catch (RuntimeException e) {
            Log.w(CHANNEL, "Foreground", e);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!on(this)) { stopSelf(); return START_NOT_STICKY; }
        if (loop == null) {
            // Without this the phone sleeps between checks and 30 seconds turns into many minutes.
            awake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "overdrive:fast");
            awake.acquire();
            running = true;
            loop = new Thread(this::watch, "od-fast");
            loop.start();
        }
        return START_STICKY;
    }

    private void watch() {
        long stateAt = 0;
        int fails = 0;
        while (!stopped) {
            boolean ok = false;
            try { ok = Notif.checkSentry(this, 5); } catch (Throwable unreachable) { /* counted below */ }
            long now = SystemClock.elapsedRealtime();
            if (!stopped && (stateAt == 0 || now - stateAt >= STATE_EVERY)) {
                try { CarRepo.INSTANCE.refreshBlocking(this); ok = true; stateAt = now; } catch (Throwable noAnswer) { Notif.unreachable(this); }
            } else if (!Notif.sentry(this)) ok = true; // nothing to ask this time
            fails = ok ? 0 : fails + 1;
            try { Thread.sleep(NotifState.pause(fails)); } catch (InterruptedException stop) { return; }
        }
    }

    @Override public void onDestroy() {
        stopped = true;
        if (loop != null) { running = false; loop.interrupt(); }
        if (awake != null && awake.isHeld()) awake.release();
        super.onDestroy();
    }
}
