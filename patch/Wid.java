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
        mergeOriginalDoors(c);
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

    static PendingIntent cmd(Context c, String cmd, int req) { return cmd(c, cmd, req, -1, -1); }

    /** A button's command. The data address makes every widget button its own PendingIntent. */
    static PendingIntent cmd(Context c, String cmd, int req, int wid, int slot) {
        android.net.Uri id = android.net.Uri.parse("overdrive-widget://" + wid + "/" + slot + "/" + cmd);
        if ("live".equals(cmd) || "map".equals(cmd)) {
            Intent i = new Intent(c, ShortcutActivity.class).setData(android.net.Uri.parse("overdrive-shortcut://open/" + cmd + "?w=" + wid + "_" + slot))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        if ("power".equals(cmd) || "poweron".equals(cmd) || "poweroff".equals(cmd)) {
            Intent i = new Intent(c, AuthActivity.class).putExtra("cmd", cmd).setData(id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        if (CmdReceiver.handles(cmd)) {
            return PendingIntent.getBroadcast(c, req, CmdReceiver.intent(c, cmd).setData(id), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        if ("unlock".equals(cmd) || "trunk".equals(cmd)) {
            boolean ask = true;
            try { ask = "trunk".equals(cmd) || new Prefs(c).getConfirmUnlock(); } catch (Throwable ignored) {}
            if (ask) {
                Intent i = new Intent().setClassName(c, "com.overdrive.remote.ui.ConfirmActivity").putExtra("cmd", cmd).setData(id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
                return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            }
        }
        Intent i = new Intent().setClassName(c, "com.overdrive.remote.widget.WidgetActionReceiver")
            .setAction("com.overdrive.remote.WIDGET_ACTION").putExtra("cmd", cmd).setData(id);
        return PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static String name(Context c) {
        try { return VehicleProfile.INSTANCE.name(c); } catch (Throwable t) { return Tr.ts("My car"); }
    }

    static Bitmap car(Context c) {
        try {
            Bitmap b = VehicleProfile.INSTANCE.image(c);
            if (b == null) return null;
            android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
            float scale = Math.min(500f / b.getWidth(), (float)Math.sqrt(.22 * dm.widthPixels * dm.heightPixels /
                ((double)b.getWidth() * b.getHeight())));
            if (scale < 1) b = Bitmap.createScaledBitmap(b, Math.max(1,(int)(scale*b.getWidth())),
                Math.max(1,(int)(scale*b.getHeight())), true);
            return b;
        } catch (Throwable t) { return null; }
    }

    static String time(CarSnapshot s) {
        if (s == null || s.getUpdatedAt() <= 0) return Tr.ts("Not synced");
        return DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(s.getUpdatedAt()));
    }

    // ---------------------------------------------------------------- per-widget look and buttons

    static final String[] COLOR_NAMES = {"Original", "App theme", "White", "Ice blue", "Warm yellow", "Wisteria purple", "Graphite", "Black", "Midnight blue",
        "Deep teal", "Emerald", "Forest", "Ocean", "Cyan night", "Indigo", "Plum", "Wine", "Crimson", "Copper",
        "Sand", "Mint", "Sky", "Rose", "Lavender", "Slate", "Custom"};
    /** top, bottom, dark text? (0 = dark background with light text) */
    static final int[][] COLORS = {
        {0, 0, 0}, {0, 0, 0},
        {0xFFF7F9FB, 0xFFEDF1F4, 1}, {0xFFE6FBFF, 0xFFCAE6FF, 1}, {0xFFFFF7D6, 0xFFFFE3A8, 1}, {0xFFF1E8FF, 0xFFD9C6F7, 1},
        {0xFF33383C, 0xFF16191B, 0}, {0xFF050505, 0xFF000000, 0}, {0xFF14233D, 0xFF0A1222, 0},
        {0xff104848,0xff062427,0}, {0xff08553e,0xff03251e,0}, {0xff2c4a30,0xff0c2014,0},
        {0xff11547a,0xff092238,0}, {0xff07333f,0xff020810,0}, {0xff393279,0xff131331,0},
        {0xff552c60,0xff24102f,0}, {0xff712541,0xff300f20,0}, {0xff952136,0xff450a18,0},
        {0xff814629,0xff341d15,0}, {0xffffedce,0xffe9cda8,1}, {0xffe2fff4,0xffa3edcf,1},
        {0xffdaf5ff,0xff95cff7,1}, {0xffffedf2,0xffffbccd,1}, {0xfff4edff,0xffcac3ff,1},
        {0xff364958,0xff101821,0}, {0xff344968,0xff101623,0}};
    static final int[] ORIGINAL = {2, 2, 6, 7, 6};
    static final String[] ACTIONS = {"none", "doors", "lock", "unlock", "climate", "find", "flash", "trunk", "sentry",
        "power", "poweron", "poweroff", "vent", "closewin", "live", "map", "refresh"};
    static final String[] ACTION_NAMES = {"None", "Lock / unlock", "Lock doors", "Unlock doors", "Climate on / off", "Find car / horn", "Flash lights", "Open trunk", "Sentry on / off",
        "Start / stop car", "Start car", "Turn car off", "Vent windows 10%", "Close windows", "Live view", "Car on map", "Refresh"};
    static final String[] ACTION_ICONS = {"", "wa_lock", "wa_lock", "wa_unlock", "wa_climate", "wa_find", "wa_flash", "wa_trunk", "wa_sentry",
        "wa_power", "wa_power", "wa_power", "wa_vent", "wa_closewin", "wa_live", "wa_map", "wa_refresh"};
    static final int[] SLOTS = {2, 4, 3, 2, 2};
    static final String[][] DEFAULT_BUTTONS = {{"none", "none"}, {"doors", "climate", "find", "trunk"}, {"doors", "climate", "find"}, {"none", "none"}, {"none", "none"}};
    /** Offered in the button picker: "doors" replaces the separate Lock and Unlock (old widgets keep working). */
    static boolean offered(String a) { return !"lock".equals(a) && !"unlock".equals(a); }

    // ---- one Lock / unlock button: the icon shows the car's state, a tap does the opposite
    static boolean doorsPending;
    static int doorsIcon;
    /** For the original widgets: turns "doors" into the action for the car's state, and remembers the state icon. */
    public static String doors(String a, CarSnapshot s, Context c) {
        if (!"doors".equals(a)) { doorsPending = false; return a; }
        boolean locked = s != null && s.getLockOverall() == 1;
        doorsIcon = drawable(c, locked ? "wa_lock" : "wa_unlock");
        doorsPending = true;
        return locked ? "unlock" : "lock";
    }
    public static int doorsIcon(int res) {
        if (!doorsPending) return res;
        doorsPending = false;
        return doorsIcon != 0 ? doorsIcon : res;
    }

    /** Widgets saved with both Lock and Unlock: merge them into one Lock / unlock button and fill the freed slot. */
    static void mergeDoors(Context c, int kind, int wid) {
        try {
            android.content.SharedPreferences p = sp(c);
            int n = SLOTS[kind], li = -1, ui = -1;
            java.util.Set<String> used = new java.util.HashSet<>();
            for (int i = 0; i < n; i++) {
                String a = button(c, kind, wid, i); used.add(a);
                if ("lock".equals(a)) li = i; else if ("unlock".equals(a)) ui = i;
            }
            if (li < 0 || ui < 0) return;
            int first = Math.min(li, ui), second = Math.max(li, ui);
            String fill = "none";
            for (String f : new String[]{"climate", "find", "trunk", "vent", "power", "flash"}) if (!used.contains(f)) { fill = f; break; }
            p.edit().putString(wid + ":b" + first, "doors").putString(wid + ":b" + second, fill).apply();
        } catch (Throwable ignored) {}
    }

    /** Same for the original widgets' saved buttons (prefs "widgetStyles", keys "<id>:action<n>"). */
    public static void mergeOriginalDoors(Context c) {
        try {
            android.content.SharedPreferences p = c.getSharedPreferences("widgetStyles", 0);
            java.util.Map<String, java.util.Map<Integer, String>> byId = new java.util.HashMap<>();
            for (java.util.Map.Entry<String, ?> e : p.getAll().entrySet()) {
                String k = e.getKey();
                int at = k.indexOf(":action");
                if (at < 0 || !(e.getValue() instanceof String)) continue;
                try {
                    int slot = Integer.parseInt(k.substring(at + 7));
                    String id = k.substring(0, at);
                    if (!byId.containsKey(id)) byId.put(id, new java.util.HashMap<Integer, String>());
                    byId.get(id).put(slot, (String) e.getValue());
                } catch (NumberFormatException ignored) {}
            }
            android.content.SharedPreferences.Editor ed = p.edit();
            for (java.util.Map.Entry<String, java.util.Map<Integer, String>> w : byId.entrySet()) {
                int li = -1, ui = -1;
                for (java.util.Map.Entry<Integer, String> s : w.getValue().entrySet()) {
                    if ("lock".equals(s.getValue())) li = s.getKey(); else if ("unlock".equals(s.getValue())) ui = s.getKey();
                }
                if (li < 0 || ui < 0) continue;
                java.util.Collection<String> used = w.getValue().values();
                String fill = "trunk";
                for (String f : new String[]{"climate", "find", "trunk", "flash", "sentry"}) if (!used.contains(f)) { fill = f; break; }
                ed.putString(w.getKey() + ":action" + Math.min(li, ui), "doors").putString(w.getKey() + ":action" + Math.max(li, ui), fill);
            }
            ed.apply();
        } catch (Throwable ignored) {}
    }

    static android.content.SharedPreferences sp(Context c) { return c.getSharedPreferences("od_w2", 0); }
    static int color(Context c, int wid) { return Math.max(0, Math.min(COLORS.length - 1, sp(c).getInt(wid + ":color", 0))); }
    static int opacity(Context c, int wid) { return Math.max(40, Math.min(255, sp(c).getInt(wid + ":opacity", 255))); }
    static String button(Context c, int kind, int wid, int i) { return sp(c).getString(wid + ":b" + i, DEFAULT_BUTTONS[kind][i]); }
    static int actionIndex(String a) { for (int i = 0; i < ACTIONS.length; i++) if (ACTIONS[i].equals(a)) return i; return 0; }

    /** Resolved colours for one widget: background ends, light/dark text, accent. */
    static final class Look {
        int top, bottom, text, sub, muted, icon, accent;
        boolean dark;
    }

    static Look lookForColor(Context c, int kind, int ci) {
        Look l = new Look();
        if (ci == 1) {
            try { Th.load(c); } catch (Throwable ignored) {}
            l.top = Th.blend(Th.BG, Th.ACCENT, 0.12f); l.bottom = Th.BG; l.dark = !Th.light(); l.accent = Th.ACCENT;
        } else {
            int[] p = COLORS[ci == 0 ? ORIGINAL[kind] : ci];
            l.top = p[0]; l.bottom = p[1]; l.dark = p[2] == 0; l.accent = l.dark ? 0xFF5EEAD4 : 0xFF1FBF5C;
        }
        if (l.dark) { l.text = 0xFFFFFFFF; l.sub = 0xFFC9CFD4; l.muted = 0xFF9BA3AB; l.icon = 0xFFE6E9EC; }
        else { l.text = 0xFF111417; l.sub = 0xFF5D6670; l.muted = 0xFF8A939C; l.icon = 0xFF111417; }
        return l;
    }

    static Bitmap background(Context c, WidLook a, Look l) { return a.backdrop(c,l); }

    static RemoteViews render(Context c, int kind, int wid, CarSnapshot s) {
        return render(c, kind, wid, s, WidLook.load(c,wid), null);
    }

    static RemoteViews render(Context c, int kind, int wid, CarSnapshot s, WidLook a, String[] draft) {
        RemoteViews v = new RemoteViews(c.getPackageName(), layout(c, LAYOUT[kind]));
        Look lk = a.resolve(c,kind);
        int bg = id(c,"w2_bg");
        if (bg != 0) v.setImageViewBitmap(bg,background(c,a,lk));
        if (draft == null) v.setOnClickPendingIntent(id(c, "w2_root"), open(c));
        Bitmap car = a.on("noCar") ? null : a.artwork(car(c));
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
        // One block of numbers per widget id (ids are unique across all widgets), like the first
        // three widgets use (20000 + id * 10). Shared numbers made one widget's button run another's command.
        int base = 40000 + wid * 10;
        switch (kind) {
            case 0:
            case 1: {
                v.setTextViewText(id(c, "w2_name"), nm);
                v.setTextColor(id(c, "w2_name"), lk.muted);
                v.setTextColor(id(c, "w2_range"), lk.text);
                v.setTextColor(id(c, "w2_unit"), lk.text);
                v.setTextColor(id(c, "w2_updated"), lk.sub);
                v.setTextColor(id(c, "w2_pct"), kind == 0 ? lk.accent : lk.sub);
                if (kind == 1) v.setTextColor(id(c, "w2_eta"), lk.muted);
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
                }
                break;
            }
            case 2: {
                v.setTextViewText(id(c, "w2_name"), nm);
                v.setTextColor(id(c, "w2_name"), lk.text);
                v.setTextColor(id(c, "w2_pct"), lk.sub);
                v.setTextViewText(id(c, "w2_pct"), Notif.join(a.on("pct") ? "" : (charging ? "⚡ " : "") + (soc >= 0 ? soc + "%" : "--"), !a.on("range") && range >= 0 ? range + " " + unit : ""));
                break;
            }
            case 3: {
                v.setTextViewText(id(c, "w2_name"), nm.toUpperCase(java.util.Locale.getDefault()));
                v.setTextColor(id(c, "w2_name"), lk.text);
                v.setTextColor(id(c, "w2_updated"), lk.muted);
                v.setTextColor(id(c, "w2_range"), lk.sub);
                v.setTextViewText(id(c, "w2_updated"), time(s));
                v.setProgressBar(id(c, "w2_bar"), 100, Math.max(0, soc), false);
                v.setTextViewText(id(c, "w2_pct"), soc >= 0 ? soc + "%" : "--");
                v.setTextColor(id(c, "w2_pct"), soc >= 0 && soc < 20 ? 0xFFFF6B6B : charging ? (lk.dark ? 0xFFFFC857 : 0xFFE08A00) : (lk.dark ? 0xFF3DDC84 : 0xFF1FA34F));
                v.setTextViewText(id(c, "w2_range"), range >= 0 ? range + " " + unit : "");
                break;
            }
            default: {
                String title;
                int col = lk.text;
                List<String> alerts = s != null ? StyleHome.alertList(c, s) : null;
                if (s == null) title = Tr.ts("NOT SYNCED");
                else if (charging) { title = Tr.ts("CHARGING") + (soc >= 0 ? "\n" + soc + "%" : ""); col = lk.dark ? 0xFFFFC857 : 0xFFE08A00; }
                else if (alerts != null && !alerts.isEmpty()) { title = Tr.ts("CHECK CAR"); col = lk.dark ? 0xFFFFB15C : 0xFFD9480F; }
                else title = Tr.ts("ALL GOOD");
                v.setTextViewText(id(c, "w2_title"), a.h < 90 ? title.replace('\n', ' ') : title.replace("ALL GOOD", "ALL\nGOOD"));
                v.setTextColor(id(c, "w2_title"), col);
                v.setTextViewText(id(c, "w2_updated"), time(s));
                v.setTextColor(id(c, "w2_updated"), lk.sub);
                v.setImageViewResource(id(c, "w2_lock"), drawable(c, locked ? "ic_lock" : "ic_unlock"));
                v.setInt(id(c, "w2_lock"), "setColorFilter", locked ? lk.sub : (lk.dark ? 0xFFFFC857 : 0xFFE08A00));
                break;
            }
        }
        buttons(c, v, kind, wid, s, lk, base, draft, a);
        a.apply(c,v,lk,kind);
        return v;
    }

    /** The widget's chosen buttons: icon, command, lit when that thing is on; hidden when set to None. */
    static void buttons(Context c, RemoteViews v, int kind, int wid, CarSnapshot s, Look lk, int base, String[] draft, WidLook design) {
        boolean any = false;
        int lock = s != null ? s.getLockOverall() : 0;
        if (draft == null) mergeDoors(c, kind, wid);
        for (int i = 0; i < SLOTS[kind]; i++) {
            int bid = id(c, "w2_b" + (i + 1));
            if (bid == 0) continue;
            String a = draft == null ? button(c, kind, wid, i) : draft[i];
            int ai = actionIndex(a);
            if (ai == 0) { v.setViewVisibility(bid, android.view.View.GONE); continue; }
            any = true;
            v.setViewVisibility(bid, android.view.View.VISIBLE);
            String icon = ACTION_ICONS[ai];
            if ("doors".equals(a)) {
                // icon = the car's state; tap = the opposite
                icon = lock == 1 ? "wa_lock" : "wa_unlock";
                a = lock == 1 ? "unlock" : "lock";
                ai = actionIndex(a);
            }
            v.setImageViewResource(bid, drawable(c, icon));
            v.setContentDescription(bid, Tr.ts(ACTION_NAMES[ai]));
            if (draft == null) v.setOnClickPendingIntent(bid, cmd(c, a, base + 1 + i, wid, i));
            boolean on = s != null && (("lock".equals(a) && lock == 2) || ("unlock".equals(a) && lock == 2)
                || ("climate".equals(a) && s.getAcOn()) || ("sentry".equals(a) && s.getSentryEnabled())
                || ("power".equals(a) && s.getAccOn()));
            int onCol = "unlock".equals(a) || "lock".equals(a) ? (lk.dark ? 0xFFFFC857 : 0xFFE08A00) : "climate".equals(a) ? (lk.dark ? 0xFF5EB8FF : 0xFF0A84FF) : lk.accent;
            v.setInt(bid, "setColorFilter", design.on("icons") ? lk.accent : on ? onCol : lk.icon);
            if (design.on("shape")) v.setInt(bid, "setBackgroundResource", design.get("shape") == 2 ? 0 :
                drawable(c, lk.dark ? "w2_square" : "w2_square_light"));
            else v.setInt(bid, "setBackgroundResource", kind == 1 ? 0 : drawable(c, lk.dark ? "w2_pill" : "w2_pill_light"));
        }
        int row = id(c, "w2_brow");
        if (row != 0) {
            v.setViewVisibility(row, any ? android.view.View.VISIBLE : android.view.View.GONE);
            if (kind == 1) v.setInt(row, "setBackgroundResource", design.on("shape") ? 0 : drawable(c, lk.dark ? "w2_btnrow_dark" : "w2_btnrow_bg"));
        }
    }

    /** Redraws one widget (after its settings change). */
    public static void redraw(Context c, int wid) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            android.appwidget.AppWidgetProviderInfo info = m.getAppWidgetInfo(wid);
            if (info == null) return;
            for (int k = 0; k < ALL.length; k++) if (ALL[k].getName().equals(info.provider.getClassName())) {
                CarSnapshot s = null;
                try { s = CarRepo.INSTANCE.cached(c); } catch (Throwable ignored) {}
                m.updateAppWidget(wid, render(c, k, wid, s));
            }
        } catch (Throwable ignored) {}
    }

    static int kindOf(Context c, int wid) {
        try {
            android.appwidget.AppWidgetProviderInfo info = AppWidgetManager.getInstance(c).getAppWidgetInfo(wid);
            if (info != null) for (int k = 0; k < ALL.length; k++) if (ALL[k].getName().equals(info.provider.getClassName())) return k;
        } catch (Throwable ignored) {}
        return -1;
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

        @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int wid, android.os.Bundle o) { redraw(c, wid); }

        @Override public void onDeleted(Context c, int[] ids) {
            android.content.SharedPreferences.Editor e = sp(c).edit();
            java.util.Set<String> keys = sp(c).getAll().keySet();
            for (int wid : ids) {
                for (String k : keys) if (k.startsWith(wid + ":")) e.remove(k);
                WidLook.file(c,wid).delete();
            }
            e.apply();
        }
    }
}
