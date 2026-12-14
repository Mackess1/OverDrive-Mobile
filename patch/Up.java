package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.FileInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * Checks GitHub for a newer Overdrive Mobile, shows what's new, downloads the APK,
 * verifies its SHA-256 against the release file, then hands it to Android's installer.
 * Android also refuses any update not signed with the same key as the installed app.
 */
public final class Up {
    private Up() {}

    static final String LATEST = "https://raw.githubusercontent.com/Mackess1/Coxnificent-Overdrive/main/android-app/release/latest.json";
    static final Handler MAIN = new Handler(Looper.getMainLooper());

    static final class Info {
        long code; String name, apk, sha; String notes;
    }

    interface Done { void done(Info latest, String error); }

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_update", Context.MODE_PRIVATE); }

    public static boolean auto(Context c) { return sp(c).getBoolean("auto", true); }
    public static void setAuto(Context c, boolean on) { sp(c).edit().putBoolean("auto", on).apply(); }

    public static long installedCode(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 28) return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        } catch (Throwable t) { return 0; }
    }

    public static String installedName(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Throwable t) { return "?"; }
    }

    static void fetch(final Context ctx, final Done cb) {
        new Thread(new Runnable() { public void run() {
            Info info = null; String err = null;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(LATEST + "?t=" + System.currentTimeMillis()).openConnection();
                c.setConnectTimeout(10000); c.setReadTimeout(15000);
                c.setRequestProperty("Cache-Control", "no-cache");
                if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
                InputStream in = c.getInputStream();
                StringBuilder sb = new StringBuilder(); byte[] b = new byte[4096]; int n;
                while ((n = in.read(b)) > 0) sb.append(new String(b, 0, n, "UTF-8"));
                in.close();
                JSONObject j = new JSONObject(sb.toString());
                info = new Info();
                info.code = j.getLong("versionCode");
                info.name = j.getString("versionName");
                info.apk = j.getString("apk");
                info.sha = j.optString("sha256", "").toLowerCase();
                // notes in the app's language when available, else English
                Object notes = j.opt("notes");
                String lang = Tr.effective();
                JSONArray arr = null;
                if (notes instanceof JSONObject) {
                    JSONObject nj = (JSONObject) notes;
                    arr = nj.optJSONArray(lang);
                    if (arr == null) arr = nj.optJSONArray("en");
                } else if (notes instanceof JSONArray) arr = (JSONArray) notes;
                StringBuilder ns = new StringBuilder();
                if (arr != null) for (int i = 0; i < arr.length(); i++) ns.append("• ").append(arr.getString(i)).append('\n');
                info.notes = ns.toString().trim();
                sp(ctx).edit().putLong("last", System.currentTimeMillis()).apply();
            } catch (Throwable t) { err = t.getMessage() != null ? t.getMessage() : t.toString(); }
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

    /** Quiet daily check as the app opens; only speaks up when there is something new. */
    public static void autoCheck(final Activity a) {
        if (!auto(a)) return;
        long last = sp(a).getLong("last", 0);
        if (System.currentTimeMillis() - last < 24L * 3600 * 1000) return;
        fetch(a, new Done() { public void done(Info i, String e) {
            if (e == null && i != null && i.code > installedCode(a) && !a.isFinishing()) offer(a, i);
        } });
    }

    static void offer(final Activity a, final Info i) {
        String msg = Tr.ts("Installed version ") + installedName(a) + "\n" + Tr.ts("Latest version ") + i.name
            + (i.notes.isEmpty() ? "" : "\n\n" + Tr.ts("What's new") + ":\n" + i.notes);
        Tr.show(new AlertDialog.Builder(a, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(Tr.ts("Update available"))
            .setMessage(msg)
            .setPositiveButton(Tr.ts("Update now"), new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { download(a, i); } })
            .setNegativeButton(Tr.ts("Later"), null));
    }

    static void download(final Activity a, final Info i) {
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(a, Tr.ts("Allow Overdrive Mobile to install updates, then tap Update again."), Toast.LENGTH_LONG).show();
            try {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
            } catch (Throwable ignored) {}
            return;
        }
        final DownloadManager dm = (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
        String file = "OverdriveMobile-" + i.name + ".apk";
        DownloadManager.Request r = new DownloadManager.Request(Uri.parse(i.apk))
            .setTitle("Overdrive Mobile " + i.name)
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationInExternalFilesDir(a, Environment.DIRECTORY_DOWNLOADS, file);
        final long id = dm.enqueue(r);
        final TextView tv = new TextView(a);
        int p = (int) (20 * a.getResources().getDisplayMetrics().density);
        tv.setPadding(p, p, p, p);
        tv.setText(Tr.ts("Downloading… ") + "0%");
        final AlertDialog dlg = Tr.show(new AlertDialog.Builder(a, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Overdrive Mobile " + i.name).setView(tv).setCancelable(false));
        new Thread(new Runnable() { public void run() {
            boolean ok = false; String err = null;
            try {
                while (true) {
                    Cursor c = dm.query(new DownloadManager.Query().setFilterById(id));
                    if (c == null || !c.moveToFirst()) { err = "cancelled"; if (c != null) c.close(); break; }
                    int st = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    long done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                    c.close();
                    final int pct = total > 0 ? (int) (done * 100 / total) : 0;
                    MAIN.post(new Runnable() { public void run() { tv.setText(Tr.ts("Downloading… ") + pct + "%"); } });
                    if (st == DownloadManager.STATUS_SUCCESSFUL) { ok = true; break; }
                    if (st == DownloadManager.STATUS_FAILED) { err = "failed"; break; }
                    Thread.sleep(400);
                }
                if (ok && !i.sha.isEmpty()) {
                    ParcelFileDescriptor pfd = dm.openDownloadedFile(id);
                    MessageDigest md = MessageDigest.getInstance("SHA-256");
                    FileInputStream in = new FileInputStream(pfd.getFileDescriptor());
                    byte[] b = new byte[65536]; int n;
                    while ((n = in.read(b)) > 0) md.update(b, 0, n);
                    in.close(); pfd.close();
                    StringBuilder hex = new StringBuilder();
                    for (byte x : md.digest()) hex.append(String.format("%02x", x));
                    if (!hex.toString().equals(i.sha)) { ok = false; err = "checksum"; dm.remove(id); }
                }
            } catch (Throwable t) { ok = false; err = t.toString(); }
            final boolean fok = ok; final String ferr = err;
            MAIN.post(new Runnable() { public void run() {
                try { dlg.dismiss(); } catch (Throwable ignored) {}
                if (!fok) {
                    Toast.makeText(a, Tr.ts("checksum".equals(ferr)
                        ? "The download didn't match the release checksum, so it wasn't installed."
                        : "Download failed"), Toast.LENGTH_LONG).show();
                    return;
                }
                Uri uri = dm.getUriForDownloadedFile(id);
                Intent in = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                try { a.startActivity(in); } catch (Throwable t) {
                    Toast.makeText(a, Tr.ts("Download failed"), Toast.LENGTH_LONG).show();
                }
            } });
        } }).start();
    }
}
