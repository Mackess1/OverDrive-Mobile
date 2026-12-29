package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * App translations: English (built in), Spanish, French, Arabic, Portuguese and Hebrew.
 *
 * The app's text is written in English in its code, so translation happens on screen: every
 * TextView is checked as layouts change and known English text is swapped for the chosen language.
 * Toasts, dialogs and widget text are routed through here by the patch. Arabic and Hebrew also flip
 * the layout right-to-left. Strings are in assets/i18n.json.
 */
public final class Tr {
    private Tr() {}

    public static final String[] CODES = {"", "en", "es", "fr", "ar", "pt", "he"};
    public static final String[] NAMES = {"System default", "English", "Español", "Français", "العربية", "Português", "עברית"};

    static Context app;
    static String lang = "";
    // Filled off to the side and swapped in whole: screens, widgets and services read them while a language loads.
    static volatile Map<String, String> map = new HashMap<String, String>();
    static volatile List<String> frags = new ArrayList<String>();
    static volatile Map<String, String> cache = new java.util.concurrent.ConcurrentHashMap<String, String>();
    static boolean loaded;

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_lang", Context.MODE_PRIVATE); }

    public static void init(Context c) {
        Units.init(c);
        if (c == null) return;
        app = c.getApplicationContext();
        try { lang = sp(app).getString("lang", ""); } catch (Throwable t) { lang = ""; }
        load();
    }

    /** The language actually in use: the chosen one, or the phone's language if supported. */
    public static String effective() {
        if (lang != null && !lang.isEmpty()) return lang;
        String sys = Locale.getDefault().getLanguage();
        if ("iw".equals(sys)) sys = "he"; // Android's older code for Hebrew
        if ("es".equals(sys) || "fr".equals(sys) || "ar".equals(sys) || "pt".equals(sys) || "he".equals(sys)) return sys;
        return "en";
    }

    public static boolean rtl() { String l = effective(); return "ar".equals(l) || "he".equals(l); }

    public static void setLang(Context c, String code) {
        sp(c).edit().putString("lang", code).apply();
        lang = code;
        load();
    }

    static synchronized void load() {
        loaded = true;
        String l = effective();
        Map<String, String> map = new HashMap<String, String>();
        List<String> frags = new ArrayList<String>();
        if ("en".equals(l) || app == null) { use(map, frags); return; }
        try {
            InputStream in = app.getAssets().open("i18n.json");
            byte[] buf = new byte[in.available()];
            int off = 0, n;
            while (off < buf.length && (n = in.read(buf, off, buf.length - off)) > 0) off += n;
            in.close();
            JSONObject all = new JSONObject(new String(buf, 0, off, "UTF-8"));
            Iterator<String> keys = all.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                String v = all.getJSONObject(k).optString(l, "");
                if (v.isEmpty()) continue;
                map.put(k, v);
                // Section headings are put in capitals before they get here ("LIGHTS & SIGNALS").
                String caps = k.toUpperCase(Locale.ROOT);
                if (!caps.equals(k) && !all.has(caps) && (!map.containsKey(caps) || Character.isUpperCase(k.charAt(0))))
                    map.put(caps, v.toUpperCase(new Locale(l)));
                // Fragments are pieces the app joins with live values ("Fan " + 3, 45 + "% open"),
                // and multi-word phrases. Single words are only replaced when they are the whole text.
                char a = k.charAt(0), z = k.charAt(k.length() - 1);
                boolean edge = !Character.isLetterOrDigit(a) || !Character.isLetterOrDigit(z);
                if (k.length() >= 3 && (edge || k.trim().indexOf(' ') > 0)) frags.add(k);
            }
            Collections.sort(frags, new Comparator<String>() {
                public int compare(String x, String y) { return y.length() - x.length(); }
            });
        } catch (Throwable ignored) {}
        use(map, frags);
    }

    private static void use(Map<String, String> words, List<String> pieces) {
        frags = pieces;
        cache = new java.util.concurrent.ConcurrentHashMap<String, String>();
        map = words;
    }

    static boolean letter(char c) { return Character.isLetter(c); }

    /** Translates English UI text; anything unknown is returned unchanged. */
    public static CharSequence t(CharSequence cs) {
        Map<String, String> map = Tr.map, cache = Tr.cache;
        if (cs == null || map.isEmpty()) return cs;
        String s = cs.toString();
        if (s.isEmpty()) return cs;
        String hit = map.get(s);
        if (hit != null) return hit;
        String c = cache.get(s);
        if (c != null) return c.equals(s) ? cs : c;
        String out = "he".equals(effective()) ? hebrewAgo(s) : s;
        for (String k : frags) {
            int i = map.containsKey(k) ? out.indexOf(k) : -1;
            while (i >= 0) {
                boolean okL = i == 0 || !letter(out.charAt(i - 1)) || !letter(k.charAt(0));
                int e = i + k.length();
                boolean okR = e >= out.length() || !letter(out.charAt(e)) || !letter(k.charAt(k.length() - 1));
                if (okL && okR) {
                    String v = map.get(k);
                    out = out.substring(0, i) + v + out.substring(e);
                    i = out.indexOf(k, i + v.length());
                } else i = out.indexOf(k, i + 1);
            }
        }
        if (out.startsWith("→ ") && rtl()) out = "←" + out.substring(1); // window slider: "→ 50%"
        if (cache.size() > 2000) cache.clear();
        cache.put(s, out);
        return out.equals(s) ? cs : out;
    }

    private static final Pattern AGO = Pattern.compile("\\b(\\d+) ?(s|min|m|h|d) ago\\b");

    /** Hebrew puts "ago" before the number, so "5 min ago" can't be translated by swapping its ending. */
    static String hebrewAgo(String s) {
        if (!s.contains(" ago")) return s;
        Matcher m = AGO.matcher(s);
        StringBuffer b = new StringBuffer();
        while (m.find()) {
            String n = m.group(1), u = m.group(2);
            boolean one = "1".equals(n), two = "2".equals(n);
            String when = "d".equals(u) ? one ? "יום" : two ? "יומיים" : n + " ימים"
                : "h".equals(u) ? one ? "שעה" : two ? "שעתיים" : n + " שעות"
                : "s".equals(u) ? n + " שנ׳" : one ? "דקה" : n + " דק׳";
            m.appendReplacement(b, "לפני " + when);
        }
        return m.appendTail(b).toString();
    }

    public static String ts(String s) { CharSequence r = t(s); return r == null ? null : r.toString(); }

    // ------------------------------------------------------------ on-screen translation

    static final int TAG = 0x7f0f0f1e;

    static void walk(View v) {
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            if (!(tv instanceof EditText)) {
                CharSequence cur = tv.getText();
                // "MQTT" or "English" on its own would otherwise line up on the left.
                if (rtl() && tv.getTextAlignment() == View.TEXT_ALIGNMENT_GRAVITY
                    && (tv.getGravity() & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK) == Gravity.START)
                    tv.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                // Right-to-left text mirrors "›" by itself, which would undo the flip its row already gives it.
                if (rtl() && cur != null && cur.length() == 1 && (cur.charAt(0) == '›' || cur.charAt(0) == '‹'))
                    tv.setTextDirection(View.TEXT_DIRECTION_LTR);
                if (cur != null && cur.length() > 0 && !(cur.toString().equals(tv.getTag(TAG)))) {
                    CharSequence tr = t(cur);
                    if (tr != cur && !tr.toString().equals(cur.toString())) tv.setText(tr);
                    tv.setTag(TAG, tv.getText().toString());
                }
            }
            CharSequence hint = tv.getHint();
            if (hint != null && hint.length() > 0) {
                CharSequence th = t(hint);
                if (th != hint && !th.toString().equals(hint.toString())) tv.setHint(th);
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            boolean row = g instanceof LinearLayout && ((LinearLayout) g).getOrientation() == LinearLayout.HORIZONTAL
                && g.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (row) mirror(g.getChildAt(i));
                walk(g.getChildAt(i));
            }
        }
    }

    /** The app's own rows space their icons with left/right margins, which don't flip by themselves. */
    static void mirror(View v) {
        if (!(v.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        ViewGroup.MarginLayoutParams p = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
        if (p.isMarginRelative() || p.leftMargin == p.rightMargin) return;
        p.setMarginStart(p.leftMargin);
        p.setMarginEnd(p.rightMargin);
        v.setLayoutParams(p);
    }

    /** Keeps everything under [root] translated as screens are built and change. */
    static void watch(final View root) {
        if (root == null) return;
        // Set both ways: changing the language keeps the same window.
        root.setLayoutDirection(rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        if (root.getTag(TAG + 1) != null) return;
        root.setTag(TAG + 1, Boolean.TRUE);
        final boolean[] pending = {false};
        final Runnable run = new Runnable() { public void run() { pending[0] = false; if (!map.isEmpty()) walk(root); } };
        root.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            public void onGlobalLayout() {
                if (map.isEmpty() || pending[0]) return;
                pending[0] = true;
                root.post(run);
            }
        });
        root.post(run);
    }

    public static void attach(Activity a) {
        if (!loaded) init(a);
        Window w = a.getWindow();
        if (w != null) watch(w.getDecorView());
    }

    // ------------------------------------------------------------ routed by the patch

    public static Toast makeText(Context c, CharSequence s, int d) {
        if (!loaded) init(c);
        return Toast.makeText(c, t(s), d);
    }

    public static AlertDialog show(AlertDialog.Builder b) {
        AlertDialog d = b.create();
        Dlg.prepare(d);
        if (d.getWindow() != null) watch(d.getWindow().getDecorView());
        d.show();
        return d;
    }

    public static AlertDialog create(AlertDialog.Builder b) {
        AlertDialog d = b.create();
        Dlg.prepare(d);
        if (d.getWindow() != null) watch(d.getWindow().getDecorView());
        return d;
    }

    public static void rvText(RemoteViews rv, int id, CharSequence s) {
        if (!loaded && app != null) init(app);
        rv.setTextViewText(id, t(s));
    }
}
