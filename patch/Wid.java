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
 * The second set of home-screen widgets: Range card, Range & controls, Quick pills, Big battery,
 * Status card and Charging card. Filled from the latest car data on every refresh (Notif.onSnapshot) and when
 * Android asks; buttons reuse the original widgets' commands (and unlock confirmation).
 */
public final class Wid {
    private Wid() {}

    static final Class<?>[] ALL = {W2Range.class, W2RangeCtl.class, W2Pills.class, W2Battery.class, W2Status.class, W2Charge.class};
    static final String[] LAYOUT = {"w2_range", "w2_rangectl", "w2_pills", "w2_battery", "w2_status", "w2_charge"};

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
        if ("power".equals(cmd) || "poweron".equals(cmd) || "poweroff".equals(cmd) || "wifi".equals(cmd)) {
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

    // ---------------------------------------------------------------- per-widget look and buttons

    static final String[] COLOR_NAMES = {"Original", "App theme", "White", "Ice blue", "Warm yellow", "Wisteria purple", "Graphite", "Black", "Midnight blue",
        "Deep teal", "Emerald", "Forest", "Ocean", "Cyan night", "Indigo", "Plum", "Wine", "Crimson", "Copper"};
    /** top, bottom, dark text? (0 = dark background with light text) */
    static final int[][] COLORS = {
        {0, 0, 0}, {0, 0, 0},
        {0xFFF7F9FB, 0xFFEDF1F4, 1}, {0xFFE6FBFF, 0xFFCAE6FF, 1}, {0xFFFFF7D6, 0xFFFFE3A8, 1}, {0xFFF1E8FF, 0xFFD9C6F7, 1},
        {0xFF33383C, 0xFF16191B, 0}, {0xFF050505, 0xFF000000, 0}, {0xFF14233D, 0xFF0A1222, 0},
        {0xFF104848, 0xFF062427, 0}, {0xFF08553E, 0xFF03251E, 0}, {0xFF2C4A30, 0xFF0C2014, 0}, {0xFF11547A, 0xFF092238, 0}, {0xFF07333F, 0xFF020810, 0},
        {0xFF393279, 0xFF131331, 0}, {0xFF552C60, 0xFF24102F, 0}, {0xFF712541, 0xFF300F20, 0}, {0xFF952136, 0xFF450A18, 0}, {0xFF814629, 0xFF341D15, 0}};
    static final int[] ORIGINAL = {2, 2, 6, 7, 6, 7};

    // ---- the three original widgets: their four light colours, then the ten dark ones above
    static final int FIRST_DARK = 9, ORIGINAL_LIGHT = 4;
    public static String[] originalNames(String[] own) {
        String[] all = java.util.Arrays.copyOf(own, own.length + COLORS.length - FIRST_DARK);
        System.arraycopy(COLOR_NAMES, FIRST_DARK, all, own.length, COLORS.length - FIRST_DARK);
        return all;
    }
    public static int[][] originalPalettes(int[][] own) {
        int[][] all = java.util.Arrays.copyOf(own, own.length + COLORS.length - FIRST_DARK);
        for (int i = FIRST_DARK; i < COLORS.length; i++) all[own.length + i - FIRST_DARK] = new int[]{COLORS[i][0], COLORS[i][1]};
        return all;
    }
    /** Their layouts have dark text: turn it light, and the button tiles solid, on a dark colour. */
    public static void originalText(Context c, RemoteViews v, com.overdrive.remote.widget.WidgetStyle style) {
        if (style.getColor() < ORIGINAL_LIGHT) return;
        for (String n : new String[]{"car_name", "range", "soc"}) v.setTextColor(id(c, n), 0xFFFFFFFF);
        v.setTextColor(id(c, "btn_refresh"), 0xFFC9CFD4);
        v.setInt(id(c, "widget_settings"), "setColorFilter", 0xFFE6E9EC);
        if (v.getLayoutId() == layout(c, "widget_battery")) return;
        for (int i = 0; i < 4; i++) v.setInt(id(c, "action_" + i), "setBackgroundResource", drawable(c, "widget_tile_solid"));
    }
    static final String[] ACTIONS = {"none", "doors", "lock", "unlock", "climate", "find", "flash", "trunk", "sentry",
        "power", "poweron", "poweroff", "vent", "closewin", "wifi", "live", "map", "refresh"};
    static final String[] ACTION_NAMES = {"None", "Lock / unlock", "Lock doors", "Unlock doors", "Climate on / off", "Find car / horn", "Flash lights", "Open trunk", "Sentry on / off",
        "Start / stop car", "Start car", "Turn car off", "Vent windows 10%", "Close windows", "Car Wi-Fi on / off", "Live view", "Car on map", "Refresh"};
    static final String[] ACTION_ICONS = {"", "wa_lock", "wa_lock", "wa_unlock", "wa_climate", "wa_find", "wa_flash", "wa_trunk", "wa_sentry",
        "wa_power", "wa_power", "wa_power", "wa_vent", "wa_closewin", "ux_wifi", "wa_live", "wa_map", "wa_refresh"};
    static final int[] SLOTS = {2, 4, 3, 2, 2, 2};
    static final String[][] DEFAULT_BUTTONS = {{"none", "none"}, {"doors", "climate", "find", "trunk"}, {"doors", "climate", "find"}, {"none", "none"}, {"none", "none"}, {"none", "none"}};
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
    /** A colour that only 4.2.0 had falls back to Original. */
    static int color(Context c, int wid) { int i = sp(c).getInt(wid + ":color", 0); return i < 0 || i >= COLORS.length ? 0 : i; }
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

    /** Rounded background in the widget's colour and opacity, sized to the widget. */
    static Bitmap background(Context c, int wid, Look l, int alpha) {
        float d = c.getResources().getDisplayMetrics().density;
        int wDp = 260, hDp = 130;
        try {
            android.os.Bundle o = AppWidgetManager.getInstance(c).getAppWidgetOptions(wid);
            if (o != null) {
                int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0), h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
                if (w > 40) wDp = w;
                if (h > 40) hDp = h;
            }
        } catch (Throwable ignored) {}
        float q = Math.min(1.5f, d);
        int w = Math.max(40, (int) (wDp * q)), h = Math.max(40, (int) (hDp * q));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(b);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setShader(new android.graphics.LinearGradient(0, 0, 0, h, l.top, l.bottom, android.graphics.Shader.TileMode.CLAMP));
        p.setAlpha(alpha);
        float r = 24 * q;
        cv.drawRoundRect(new android.graphics.RectF(0, 0, w, h), r, r, p);
        return b;
    }

    static RemoteViews render(Context c, int kind, int wid, CarSnapshot s) {
        return render(c, kind, wid, s, color(c, wid), opacity(c, wid), null);
    }

    /** Minutes until the battery is full, from how fast this charge has gone so far; 0 when that isn't known yet. */
    static long left(Context c, CarSnapshot s) {
        if (s == null || !s.getCharging() || s.getSoc() == null) return 0;
        android.content.SharedPreferences p = c.getSharedPreferences("od_notif", 0);
        int soc = (int) Math.round(s.getSoc()), start = p.getInt("startSoc", -1);
        long mins = (System.currentTimeMillis() - p.getLong("startAt", 0)) / 60000;
        if (start < 0 || soc <= start || soc >= 100 || mins < 5) return 0;
        long left = Math.round((100 - soc) / ((soc - start) / (double) mins));
        return left < 48 * 60 ? left : 0;
    }

    private static String time(Context c, long at) { return android.text.format.DateFormat.getTimeFormat(c).format(new Date(at)); }

    // A non-null draft renders a preview without migrations or live button intents.
    static RemoteViews render(Context c, int kind, int wid, CarSnapshot s, int color, int opacity, String[] draft) {
        RemoteViews v = new RemoteViews(c.getPackageName(), layout(c, LAYOUT[kind]));
        Look lk = lookForColor(c, kind, color);
        try { v.setImageViewBitmap(id(c, "w2_bg"), background(c, wid, lk, opacity)); } catch (Throwable ignored) {}
        if (draft == null) v.setOnClickPendingIntent(id(c, "w2_root"), open(c));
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
                    long left = left(c, s);
                    String eta = left > 0 ? Tr.ts("Full in about") + " " + Notif.duration(left * 60000L) : "";
                    v.setTextViewText(id(c, "w2_eta"), eta);
                }
                break;
            }
            case 2: {
                v.setTextViewText(id(c, "w2_name"), nm);
                v.setTextColor(id(c, "w2_name"), lk.text);
                v.setTextColor(id(c, "w2_pct"), lk.sub);
                v.setTextViewText(id(c, "w2_pct"), Notif.join((charging ? "⚡ " : "") + (soc >= 0 ? soc + "%" : "--"), range >= 0 ? range + " " + unit : ""));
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
            case 5: {
                // Charging: when it will be full, or the power until that can be worked out. Otherwise the temperature inside, so the space is never empty.
                long left = left(c, s);
                Double in = s == null ? null : s.getInsideTempC();
                int lit = lk.dark ? 0xFF4FC3F7 : 0xFF0277BD;
                v.setTextViewText(id(c, "w2_name"), nm);
                v.setTextViewText(id(c, "w2_updated"), time(s));
                v.setTextViewText(id(c, "w2_pct"), soc >= 0 ? soc + "%" : "--");
                v.setTextViewText(id(c, "w2_unit"), s == null ? Tr.ts("Not synced") : Tr.ts(charging ? "Charging" : s.getAccOn() ? "Car on" : "Parked"));
                v.setTextViewText(id(c, "w2_range"), rng + " " + unit);
                v.setTextViewText(id(c, "w2_title"), left > 0 ? time(c, System.currentTimeMillis() + left * 60000L) : charging ? OdKit.fmt1(s.getChargingKw()) + " kW" : in == null ? "--" : Units.tempU(in));
                v.setTextViewText(id(c, "w2_eta"), Tr.ts(left > 0 ? "Full at about" : charging ? "Charging power" : "Inside"));
                v.setProgressBar(id(c, "w2_bar"), 100, Math.max(0, soc), false);
                for (String n : new String[]{"w2_name", "w2_range", "w2_title"}) v.setTextColor(id(c, n), lk.text);
                for (String n : new String[]{"w2_updated", "w2_unit", "w2_eta"}) v.setTextColor(id(c, n), lk.sub);
                v.setTextColor(id(c, "w2_pct"), soc >= 0 && soc < 20 ? lk.dark ? 0xFFFF6B6B : 0xFFC62828 : lit);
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
                v.setTextViewText(id(c, "w2_title"), title.replace("ALL GOOD", "ALL\nGOOD"));
                v.setTextColor(id(c, "w2_title"), col);
                v.setTextViewText(id(c, "w2_updated"), time(s));
                v.setTextColor(id(c, "w2_updated"), lk.sub);
                v.setImageViewResource(id(c, "w2_lock"), drawable(c, locked ? "ic_lock" : "ic_unlock"));
                v.setInt(id(c, "w2_lock"), "setColorFilter", locked ? lk.sub : (lk.dark ? 0xFFFFC857 : 0xFFE08A00));
                break;
            }
        }
        buttons(c, v, kind, wid, s, lk, base, draft);
        return v;
    }

    /** The widget's chosen buttons: icon, command, lit when that thing is on; hidden when set to None. */
    static void buttons(Context c, RemoteViews v, int kind, int wid, CarSnapshot s, Look lk, int base, String[] draft) {
        boolean any = false;
        int lock = s != null ? s.getLockOverall() : 0;
        if (draft == null) mergeDoors(c, kind, wid);
        for (int i = 0; i < SLOTS[kind]; i++) {
            int bid = id(c, "w2_b" + (i + 1));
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
                || ("power".equals(a) && OdCmd.started(c, s)));
            int onCol = "unlock".equals(a) || "lock".equals(a) ? (lk.dark ? 0xFFFFC857 : 0xFFE08A00) : "climate".equals(a) ? (lk.dark ? 0xFF5EB8FF : 0xFF0A84FF) : lk.accent;
            v.setInt(bid, "setColorFilter", on ? onCol : lk.icon);
            if (kind != 1) v.setInt(bid, "setBackgroundResource", drawable(c, lk.dark ? "w2_pill" : "w2_pill_light"));
        }
        int row = id(c, "w2_brow");
        if (row != 0) {
            v.setViewVisibility(row, any ? android.view.View.VISIBLE : android.view.View.GONE);
            if (kind == 1) v.setInt(row, "setBackgroundResource", drawable(c, lk.dark ? "w2_btnrow_dark" : "w2_btnrow_bg"));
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
            for (int wid : ids) for (String k : new String[]{"color", "opacity", "b0", "b1", "b2", "b3"}) e.remove(wid + ":" + k);
            e.apply();
        }
    }
}
