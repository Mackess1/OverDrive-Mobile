package com.overdrive.remote.alive;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.widget.RemoteViews;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.MainActivity;
import com.overdrive.remote.Prefs;
import com.overdrive.remote.VehicleProfile;
import com.overdrive.remote.api.CarSnapshot;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;

/**
 * The second set of home-screen widgets: Range card, Range & controls, Quick pills, Big battery
 * and Status card. Filled from the latest car data on every refresh (Notif.onSnapshot) and when
 * Android asks; buttons reuse the original widgets' commands (and unlock confirmation).
 */
public final class Wid {
    private Wid() {}

    static final Class<?>[] ALL = {W2Range.class, W2RangeCtl.class, W2Pills.class, W2Battery.class, W2Status.class};
    static final String[] LAYOUT = {"w2_range", "w2_rangectl", "w2_pills", "w2_battery", "w2_status"};

    static int id(Context c, String name) { return c.getResources().getIdentifier(name, "id", c.getPackageName()); }
    static int layout(Context c, String name) { return c.getResources().getIdentifier(name, "layout", c.getPackageName()); }
    static int drawable(Context c, String name) { return c.getResources().getIdentifier(name, "drawable", c.getPackageName()); }

    /** True when any widget of this set is on the home screen. */
    public static boolean any(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            for (Class<?> k : ALL) { int[] ids = m.getAppWidgetIds(new ComponentName(c, k)); if (ids != null && ids.length > 0) return true; }
        } catch (Throwable ignored) {}
        return false;
    }

    /** Re-draws every placed widget of this set. */
    public static void updateAll(Context c, CarSnapshot s) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            for (int k = 0; k < ALL.length; k++) {
                int[] ids = m.getAppWidgetIds(new ComponentName(c, ALL[k]));
                if (ids == null) continue;
                for (int wid : ids) m.updateAppWidget(wid, render(c, k, wid, s));
            }
        } catch (Throwable ignored) {}
    }

    static void update(Context c, int kind, int[] ids) {
        CarSnapshot s = null;
        try { s = CarRepo.INSTANCE.cached(c); } catch (Throwable ignored) {}
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int wid : ids) {
            try { m.updateAppWidget(wid, render(c, kind, wid, s)); } catch (Throwable ignored) {}
        }
    }

    static PendingIntent open(Context c) {
        return PendingIntent.getActivity(c, 7001, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static PendingIntent cmd(Context c, String cmd, int req) {
        if ("unlock".equals(cmd) || "trunk".equals(cmd)) {
            boolean ask = true;
            try { ask = "trunk".equals(cmd) || new Prefs(c).getConfirmUnlock(); } catch (Throwable ignored) {}
            if (ask) {
                Intent i = new Intent().setClassName(c, "com.overdrive.remote.ui.ConfirmActivity").putExtra("cmd", cmd)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
                return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            }
        }
        Intent i = new Intent().setClassName(c, "com.overdrive.remote.widget.WidgetActionReceiver")
            .setAction("com.overdrive.remote.WIDGET_ACTION").putExtra("cmd", cmd);
        return PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static String name(Context c) {
        try { return VehicleProfile.INSTANCE.name(c); } catch (Throwable t) { return "My car"; }
    }

    static Bitmap car(Context c) {
        try {
            Bitmap b = VehicleProfile.INSTANCE.image(c);
            if (b == null) return null;
            if (b.getWidth() > 500) b = Bitmap.createScaledBitmap(b, 500, Math.max(1, 500 * b.getHeight() / b.getWidth()), true);
            return b;
        } catch (Throwable t) { return null; }
    }

    static String time(CarSnapshot s) {
        if (s == null || s.getUpdatedAt() <= 0) return Tr.ts("Not synced");
        return DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(s.getUpdatedAt()));
    }

    static RemoteViews render(Context c, int kind, int wid, CarSnapshot s) {
        RemoteViews v = new RemoteViews(c.getPackageName(), layout(c, LAYOUT[kind]));
        v.setOnClickPendingIntent(id(c, "w2_root"), open(c));
        Bitmap car = car(c);
        if (car != null) v.setImageViewBitmap(id(c, "w2_car"), car);
        String nm = name(c);
        int soc = -1, range = -1;
        String unit = "km";
        boolean charging = false, locked = false, ac = false;
        if (s != null) {
            if (s.getSoc() != null) soc = (int) Math.round(s.getSoc());
            range = StyleHome.rangeIn(s);
            unit = StyleHome.unit(s);
            charging = s.getCharging();
            locked = s.getLockOverall() == 1;
            ac = s.getAcOn();
        }
        String rng = range >= 0 ? String.valueOf(range) : "--";
        int base = 7100 + kind * 40 + (wid % 1000) * 8;
        switch (kind) {
            case 0:
            case 1: {
                v.setTextViewText(id(c, "w2_name"), nm);
                v.setTextViewText(id(c, "w2_range"), rng);
                v.setTextViewText(id(c, "w2_unit"), " " + unit);
                v.setTextViewText(id(c, "w2_updated"), Tr.ts("Updated") + " " + time(s));
                v.setProgressBar(id(c, "w2_bar"), 100, Math.max(0, soc), false);
                v.setTextViewText(id(c, "w2_pct"), (charging ? "⚡ " : "") + (soc >= 0 ? soc + "%" : "--"));
                if (kind == 1) {
                    String eta = "";
                    if (charging && s != null) {
                        android.content.SharedPreferences p = c.getSharedPreferences("od_notif", 0);
                        int start = p.getInt("startSoc", -1);
                        long mins = (System.currentTimeMillis() - p.getLong("startAt", 0)) / 60000;
                        if (soc > start && start >= 0 && mins >= 5 && soc < 100) {
                            long left = Math.round((100 - soc) / ((soc - start) / (double) mins));
                            if (left > 0 && left < 48 * 60) eta = Tr.ts("Full in about") + " " + Notif.duration(left * 60000L);
                        }
                    }
                    v.setTextViewText(id(c, "w2_eta"), eta);
                    v.setOnClickPendingIntent(id(c, "w2_b1"), cmd(c, "lock", base + 1));
                    v.setOnClickPendingIntent(id(c, "w2_b2"), cmd(c, "unlock", base + 2));
                    v.setOnClickPendingIntent(id(c, "w2_b3"), cmd(c, "climate", base + 3));
                    v.setOnClickPendingIntent(id(c, "w2_b4"), cmd(c, "find", base + 4));
                    v.setInt(id(c, "w2_b1"), "setColorFilter", locked ? 0xFF1FBF5C : 0xFF111417);
                    v.setInt(id(c, "w2_b2"), "setColorFilter", !locked && s != null && s.getLockOverall() == 2 ? 0xFFE08A00 : 0xFF111417);
                    v.setInt(id(c, "w2_b3"), "setColorFilter", ac ? 0xFF0A84FF : 0xFF111417);
                }
                break;
            }
            case 2: {
                v.setTextViewText(id(c, "w2_name"), nm);
                v.setTextViewText(id(c, "w2_pct"), Notif.join((charging ? "⚡ " : "") + (soc >= 0 ? soc + "%" : "--"), range >= 0 ? range + " " + unit : ""));
                v.setOnClickPendingIntent(id(c, "w2_b1"), cmd(c, "climate", base + 1));
                v.setOnClickPendingIntent(id(c, "w2_b2"), cmd(c, "lock", base + 2));
                v.setOnClickPendingIntent(id(c, "w2_b3"), cmd(c, "unlock", base + 3));
                v.setInt(id(c, "w2_b1"), "setColorFilter", ac ? 0xFF5EB8FF : 0xFFE6E9EC);
                v.setInt(id(c, "w2_b2"), "setColorFilter", locked ? 0xFF5EEAD4 : 0xFFE6E9EC);
                v.setInt(id(c, "w2_b3"), "setColorFilter", !locked && s != null && s.getLockOverall() == 2 ? 0xFFFFC857 : 0xFFE6E9EC);
                break;
            }
            case 3: {
                v.setTextViewText(id(c, "w2_name"), nm.toUpperCase(java.util.Locale.getDefault()));
                v.setTextViewText(id(c, "w2_updated"), time(s));
                v.setProgressBar(id(c, "w2_bar"), 100, Math.max(0, soc), false);
                v.setTextViewText(id(c, "w2_pct"), soc >= 0 ? soc + "%" : "--");
                v.setTextColor(id(c, "w2_pct"), soc >= 0 && soc < 20 ? 0xFFFF6B6B : charging ? 0xFFFFC857 : 0xFF3DDC84);
                v.setTextViewText(id(c, "w2_range"), range >= 0 ? range + " " + unit : "");
                break;
            }
            default: {
                String title;
                int col = 0xFFFFFFFF;
                List<String> alerts = s != null ? StyleHome.alertList(c, s) : null;
                if (s == null) title = Tr.ts("NOT SYNCED");
                else if (charging) { title = Tr.ts("CHARGING") + (soc >= 0 ? "\n" + soc + "%" : ""); col = 0xFFFFC857; }
                else if (alerts != null && !alerts.isEmpty()) { title = Tr.ts("CHECK CAR"); col = 0xFFFFB15C; }
                else title = Tr.ts("ALL GOOD");
                v.setTextViewText(id(c, "w2_title"), title.replace("ALL GOOD", "ALL\nGOOD"));
                v.setTextColor(id(c, "w2_title"), col);
                v.setTextViewText(id(c, "w2_updated"), time(s));
                v.setImageViewResource(id(c, "w2_lock"), drawable(c, locked ? "ic_lock" : "ic_unlock"));
                v.setInt(id(c, "w2_lock"), "setColorFilter", locked ? 0xFFC9CFD4 : 0xFFFFC857);
                break;
            }
        }
        return v;
    }

    /** Shared provider: draws now, then refreshes the car's data in the background. */
    public abstract static class Base extends AppWidgetProvider {
        abstract int kind();

        @Override public void onUpdate(final Context c, AppWidgetManager m, int[] ids) {
            Tr.init(c);
            update(c, kind(), ids);
            final PendingResult pr = goAsync();
            new Thread(new Runnable() { public void run() {
                try { CarRepo.INSTANCE.refreshBlocking(c); } catch (Throwable ignored) {}
                try { pr.finish(); } catch (Throwable ignored) {}
            } }).start();
        }

        @Override public void onEnabled(Context c) { Notif.schedule(c); }
    }
}
