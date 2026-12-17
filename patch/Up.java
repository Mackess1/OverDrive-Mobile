package com.overdrive.remote.alive;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * Updates from GitHub.
 *
 * The app checks once a day (a background job, plus a check when the app opens) and from Settings → Check for
 * updates. A newer version is offered with a Download button that opens the APK from GitHub in the browser; the
 * user installs it with Android's own installer. The app does not install anything itself.
 */
public final class Up {
    private Up() {}

    static final String LATEST = "https://raw.githubusercontent.com/Mackess1/Overdrive-Mobile/main/release/latest.json";
    static final String ACTION_STATUS = "com.overdrive.remote.UPDATE_STATUS";
    static final String CHANNEL = "updates";
    static final int JOB_ID = 0x0D0A7E;
    static final long DAY = 24L * 3600 * 1000;
    static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** The activity on screen, if any (kept by TrInit). */
    static Activity front;

    static final class Info {
        long code; String name, apk, sha; String notes;
    }

    interface Done { void done(Info latest, String error); }

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_update", Context.MODE_PRIVATE); }

    /** Automatic installs were removed: updates are offered, then downloaded in the browser. */
    public static boolean autoInstall(Context c) { return false; }

    public static long installedCode(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 28) return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        } catch (Throwable t) { return 0; }
    }

    public static String installedName(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Throwable t) { return "?"; }
    }


    // ------------------------------------------------------------ daily job

    /** Makes sure the once-a-day background check is scheduled. Safe to call on every start. */
    public static void schedule(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null || js.getPendingJob(JOB_ID) != null) return;
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(c, UpJob.class))
                .setPeriodic(DAY)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build();
            js.schedule(job);
        } catch (Throwable ignored) {}
    }

    /** Runs on a background thread from UpJob. */
    static void backgroundCheck(Context c) {
        Info i;
        try { i = fetchSync(c); } catch (Throwable t) { return; }
        if (i.code <= installedCode(c)) return;
        if (sp(c).getLong("notified", 0) != i.code) {
            sp(c).edit().putLong("notified", i.code).apply();
            Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
            notify(c, 1, Tr.ts("Update available") + " · " + i.name, Tr.ts("Tap to download the new version."),
                open == null ? null : PendingIntent.getActivity(c, 1, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }
    }

    // ------------------------------------------------------------ check

    static Info fetchSync(Context ctx) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(LATEST + "?t=" + System.currentTimeMillis()).openConnection();
        c.setConnectTimeout(10000); c.setReadTimeout(15000);
        c.setRequestProperty("Cache-Control", "no-cache");
        if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
        InputStream in = c.getInputStream();
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[4096]; int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        in.close();
        JSONObject j = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
        Info info = new Info();
        info.code = j.getLong("versionCode");
        info.name = j.getString("versionName");
        info.apk = j.getString("apk");
        info.sha = j.optString("sha256", "").toLowerCase();
        Object notes = j.opt("notes");
        JSONArray arr = null;
        if (notes instanceof JSONObject) {
            JSONObject nj = (JSONObject) notes;
            arr = nj.optJSONArray(Tr.effective());
            if (arr == null) arr = nj.optJSONArray("en");
        } else if (notes instanceof JSONArray) arr = (JSONArray) notes;
        StringBuilder ns = new StringBuilder();
        if (arr != null) for (int i = 0; i < arr.length(); i++) ns.append("• ").append(arr.getString(i)).append('\n');
        info.notes = ns.toString().trim();
        sp(ctx).edit().putLong("last", System.currentTimeMillis()).apply();
        return info;
    }

    static void fetch(final Context ctx, final Done cb) {
        new Thread(new Runnable() { public void run() {
            Info info = null; String err = null;
            try { info = fetchSync(ctx); } catch (Throwable t) { err = String.valueOf(t.getMessage()); }
            final Info fi = info; final String fe = err;
            MAIN.post(new Runnable() { public void run() { cb.done(fi, fe); } });
        } }).start();
    }

    /** Settings button. */
    public static void checkNow(final Activity a, final TextView status) {
        if (status != null) status.setText(Tr.ts("Checking…"));
        fetch(a, new Done() { public void done(Info i, String e) {
            if (e != null || i == null) {
                if (status != null) status.setText(Tr.ts("Couldn't check for updates"));
                return;
            }
            if (i.code <= installedCode(a)) {
                if (status != null) status.setText(Tr.ts("You're up to date") + " · " + installedName(a));
            } else {
                if (status != null) status.setText(Tr.ts("Update available") + " · " + i.name);
                offer(a, i);
            }
        } });
    }

    static long lastOpenCheck;
    static long offeredCode;
    static boolean checking;

    /**
     * Every time the app comes to the front (at most every 10 minutes): ask GitHub for the latest
     * version and, if it's newer, say so straight away (or install it when automatic updates are on).
     * Offered once per version each time the app is started.
     */
    public static void onOpen(final Activity a) {
        try { ShortcutActivity.consume(a); } catch (Throwable ignored) {}
        try { Precondition.schedule(a); } catch (Throwable ignored) {}
        try { Wid.mergeOriginalDoors(a); com.overdrive.remote.widget.Widgets.INSTANCE.updateAll(a); } catch (Throwable ignored) {}
        try { WhatsNew.maybeShow(a); } catch (Throwable ignored) {}
        try { a.getWindow().getDecorView().postDelayed(new Runnable() { public void run() { CarUpdate.autoCheck(a); } }, 4000); } catch (Throwable ignored) {}
        try {
            schedule(a);
            long now = System.currentTimeMillis();
            if (checking || now - lastOpenCheck < 10 * 60 * 1000L) return;
            lastOpenCheck = now;
            checking = true;
            fetch(a, new Done() { public void done(final Info i, String e) {
                checking = false;
                if (e != null || i == null || i.code <= installedCode(a) || a.isFinishing() || offeredCode == i.code) return;
                offeredCode = i.code;
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() { public void run() {
                    if (a.isFinishing()) return;
                    offer(a, i);
                } }, 1200);
            } });
        } catch (Throwable ignored) { checking = false; }
    }

    /** When the app opens: check if a day has passed, then update or offer. */
    public static void autoCheck(final Activity a) {
        schedule(a);
        if (System.currentTimeMillis() - sp(a).getLong("last", 0) < DAY) return;
        fetch(a, new Done() { public void done(Info i, String e) {
            if (e != null || i == null || i.code <= installedCode(a) || a.isFinishing()) return;
            offer(a, i);
        } });
    }

    static void offer(final Activity a, final Info i) {
        String msg = Tr.ts("Installed version ") + installedName(a) + "\n" + Tr.ts("Latest version ") + i.name
            + (i.notes.isEmpty() ? "" : "\n\n" + Tr.ts("What's new") + ":\n" + i.notes);
        Tr.show(new AlertDialog.Builder(a, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(Tr.ts("Update available"))
            .setMessage(msg)
            .setPositiveButton(Tr.ts("Download"), new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { install(a, i, true); } })
            .setNegativeButton(Tr.ts("Later"), null));
    }

    /**
     * The app no longer installs updates itself (no "install unknown apps" permission). "Download" opens the new APK
     * from GitHub in the browser; Android's own installer takes it from there.
     */
    static void install(final Activity a, final Info i, boolean visible) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(i.apk)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Toast.makeText(a, Tr.ts("When it has downloaded, open it to install the update."), Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(a, Tr.ts("Couldn't open the download."), Toast.LENGTH_LONG).show();
        }
    }

    static void notify(Context c, int id, String title, String text, PendingIntent tap) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null)
                nm.createNotificationChannel(new NotificationChannel(CHANNEL, Tr.ts("Updates"), NotificationManager.IMPORTANCE_DEFAULT));
            int icon = c.getResources().getIdentifier("ic_stat_od", "drawable", c.getPackageName());
            Notification.Builder b = (Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c))
                .setSmallIcon(icon != 0 ? icon : android.R.drawable.stat_sys_download_done)
                .setContentTitle(title).setContentText(text).setAutoCancel(true);
            if (tap != null) b.setContentIntent(tap);
            nm.notify(0x0D00 + id, b.build());
        } catch (Throwable ignored) {}
    }
}
