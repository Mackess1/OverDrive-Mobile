package com.overdrive.remote.alive;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.ux.KitKt;
import com.overdrive.remote.ux.ScrollPage;
import com.overdrive.remote.ux.ViewsKt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import kotlin.Unit;

/** Base of the native screens for the car's web pages: loading, saving, and the rows they share. */
abstract class CarPage extends ScrollPage {
    interface J { void on(JSONObject j) throws JSONException; }
    interface JJ { void on(JSONObject[] j) throws JSONException; }
    interface S { void on(String s); }
    interface B { void on(boolean b); }
    interface N { void on(int n); }
    interface F { void on(String[] v); }

    static final int WARN = 0xFFFFC857, BAD = 0xFFF87171, THEME = 0x1030226;

    final MainActivity c;
    private final String title;
    private int gen;

    CarPage(MainActivity host, String title) { super(host); c = host; this.title = title; }

    @Override public String getTitle() { return Tr.ts(title); }
    @Override public void compose() { load(); }
    @Override public void onRefresh() { load(); }

    /** Asks the car and draws the page. */
    abstract void load();

    /** Reads the paths in turn, then draws once. The old contents stay up while a refresh is out.
     *  A path starting with ~ is optional: its answer is null when the car can't give it. */
    void fetch(final JJ draw, String... paths) {
        if (getBody().getChildCount() == 0) getBody().addView(loading());
        next(draw, paths, new JSONObject[paths.length], 0, ++gen);
    }
    void fetch(String path, final J draw) { fetch(a -> draw.on(a[0]), path); }

    private void next(final JJ draw, final String[] paths, final JSONObject[] got, final int i, final int mine) {
        final boolean opt = paths[i].startsWith("~");
        get(opt ? paths[i].substring(1) : paths[i], (j, e) -> {
            if (mine != gen) return Unit.INSTANCE;
            String err = j == null ? (e == null ? "Failed" : e) : j.has("success") && !j.optBoolean("success") ? why(j) : null;
            got[i] = err == null ? j : null;
            if (opt) err = null;
            if (err == null && i + 1 < paths.length) { next(draw, paths, got, i + 1, mine); return Unit.INSTANCE; }
            final int y = getScroll().getScrollY();
            getBody().removeAllViews();
            if (err == null) {
                try { draw.on(got); } catch (JSONException | RuntimeException x) { getBody().removeAllViews(); err = "The car sent something this version can't read."; }
            }
            if (err != null) getBody().addView(errorView(err, () -> { getBody().removeAllViews(); load(); return Unit.INSTANCE; }));
            else getScroll().post(() -> getScroll().scrollTo(0, y));
            return Unit.INSTANCE;
        });
    }

    static String why(JSONObject j) {
        String s = j.optString("reason", j.optString("message", j.optString("error")));
        return s.isEmpty() || "null".equals(s) ? "Failed" : s;
    }

    /** Sends a change. A refusal is shown and the page reloaded, so it never shows a value the car didn't take. */
    void send(String path, JSONObject body, final J ok) {
        post(path, body, 45000, (good, msg, j) -> {
            if (!good) { say(j == null ? msg : why(j)); load(); return Unit.INSTANCE; }
            try { if (ok != null) ok.on(j); } catch (JSONException x) { load(); }
            return Unit.INSTANCE;
        });
    }

    void say(String s) { Tr.makeText(c, s, Toast.LENGTH_LONG).show(); }

    static JSONObject o(Object... kv) {
        JSONObject j = new JSONObject();
        try { for (int i = 0; i < kv.length; i += 2) j.put((String) kv[i], kv[i + 1]); } catch (JSONException e) { throw new IllegalArgumentException(e); }
        return j;
    }

    static List<JSONObject> list(JSONArray a) {
        List<JSONObject> l = new ArrayList<>();
        if (a != null) for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i) != null) l.add(a.optJSONObject(i));
        return l;
    }

    static List<String> strings(JSONArray a) {
        List<String> l = new ArrayList<>();
        if (a != null) for (int i = 0; i < a.length(); i++) l.add(a.optString(i));
        return l;
    }

    static String bytes(double n) { return com.overdrive.remote.ux.Fmt.INSTANCE.bytes(n); }
    static String date(long ms) { return ms <= 0 ? "—" : java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(new java.util.Date(ms)); }

    int dp(float v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }

    // ------------------------------------------------------------ rows

    void part(String name, List<? extends View> rows) {
        if (!rows.isEmpty()) section(name, KitKt.group(c, rows.toArray(new View[0])), 22);
    }

    View row(String t, String sub, String icon, int tint, String trail, final Runnable tap) {
        return KitKt.row(c, t, sub, icon, tint, trail, tap != null, tap == null ? null : () -> { tap.run(); return Unit.INSTANCE; });
    }
    View row(String t, String sub, String icon, Runnable tap) { return row(t, sub, icon, Th.ACCENT, null, tap); }
    View info(String t, String v) { return row(t, null, null, Th.ACCENT, v, null); }

    View sw(String t, String sub, boolean on, final B b) {
        return ViewsKt.switchRow(c, t, sub, on, null, Th.ACCENT, x -> { b.on(x); return Unit.INSTANCE; });
    }

    void note(String s) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        getBody().addView(KitKt.text(c, s, 13f, Th.MUTED2, 0), lp);
    }

    /** style: 0 main, 1 quiet, 2 dangerous. */
    void button(String s, int style, String icon, final Runnable r) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        getBody().addView(KitKt.button(c, s, style, icon, () -> { r.run(); return Unit.INSTANCE; }), lp);
    }

    void ask(String t, String msg, String yes, boolean danger, final Runnable r) {
        confirm(t, msg, yes, danger, () -> { r.run(); return Unit.INSTANCE; });
    }

    static String nameOf(String[][] opts, String id) {
        for (String[] p : opts) if (p[0].equals(id)) return p[1];
        return id;
    }

    /** A row that shows the current choice and opens the list. opts: {id, name}. */
    View pick(final String t, String sub, final String[][] opts, final String cur, final S s) {
        return row(t, sub, null, Th.ACCENT, Tr.ts(nameOf(opts, cur)), () -> choose(t, opts, cur, s));
    }

    void choose(String t, final String[][] opts, String cur, final S s) {
        String[] names = new String[opts.length];
        int at = -1;
        for (int i = 0; i < opts.length; i++) { names[i] = Tr.ts(opts[i][1]); if (opts[i][0].equals(cur)) at = i; }
        AlertDialog.Builder b = new AlertDialog.Builder(c, THEME).setTitle(t).setNegativeButton("Cancel", null);
        if (at < 0) b.setItems(names, (d, i) -> s.on(opts[i][0]));
        else b.setSingleChoiceItems(names, at, (d, i) -> { d.dismiss(); s.on(opts[i][0]); });
        Tr.show(b);
    }

    /** A row that opens a number box. Out-of-range numbers are refused, not changed. */
    View num(final String t, String sub, final double v, String unit, final double min, final double max, final S s) {
        final String cur = v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
        return row(t, sub, null, Th.ACCENT, unit.isEmpty() ? cur : cur + " " + unit, () ->
            form(t, null, new String[][]{{t, cur, "num"}}, "Save", x -> {
                double n;
                try { n = Double.parseDouble(x[0].trim().replace(',', '.')); } catch (NumberFormatException e) { n = Double.NaN; }
                if (!(n >= min && n <= max)) { say("That number is out of range."); return; }
                s.on(x[0].trim().replace(',', '.'));
            }));
    }

    /** A slider under a label that shows its value; saves when the finger lifts. */
    View slide(String t, int min, int max, final int step, int v, final String unit, final N n) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(10));
        final String label = Tr.ts(t);
        final android.widget.TextView l = KitKt.text(c, label + "  ·  " + v + unit, 15f, Th.TEXT, 0);
        android.widget.SeekBar sb = ViewsKt.slider(c, min, max, v, Th.ACCENT,
            x -> { l.setText(label + "  ·  " + Math.round(x / (float) step) * step + unit); return Unit.INSTANCE; },
            x -> { n.on(Math.round(x / (float) step) * step); return Unit.INSTANCE; });
        sb.setContentDescription(label);
        box.addView(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        box.addView(sb, lp);
        return box;
    }

    /** A dialog with text boxes: {label, value, "" | secret | num | url | long}. */
    void form(String t, String msg, final String[][] fields, String yes, final F f) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(10), dp(22), dp(6));
        if (msg != null) box.addView(KitKt.text(c, msg, 13.5f, Th.SUB, 0));
        final EditText[] in = new EditText[fields.length];
        for (int i = 0; i < in.length; i++) {
            String kind = fields[i][2];
            if (in.length > 1) {
                LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
                cl.topMargin = dp(12);
                box.addView(KitKt.text(c, fields[i][0], 12.5f, Th.MUTED, 0), cl);
            }
            in[i] = KitKt.field(c, Tr.ts(fields[i][0]), fields[i][1], "secret".equals(kind), "num".equals(kind));
            if ("url".equals(kind)) in[i].setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            if ("long".equals(kind)) {
                in[i].setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
                in[i].setMaxLines(6);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(6);
            box.addView(in[i], lp);
        }
        ScrollView sv = new ScrollView(c);
        sv.addView(box);
        Tr.show(new AlertDialog.Builder(c, THEME).setTitle(t).setView(sv).setNegativeButton("Cancel", null)
            .setPositiveButton(yes, (d, w) -> {
                String[] v = new String[in.length];
                for (int i = 0; i < v.length; i++) v[i] = in[i].getText().toString();
                f.on(v);
            }));
    }

    /** Web links only: the address can come from a server. */
    void openLink(String url) {
        if (url == null || !url.matches("(?i)https?://.+")) { say("That link isn't valid."); return; }
        try { c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (RuntimeException e) { say("No browser found"); }
    }

    void web(String path) {
        c.startActivity(new Intent(c, com.overdrive.remote.WebFeaturesActivity.class).putExtra("page", path));
    }
}
