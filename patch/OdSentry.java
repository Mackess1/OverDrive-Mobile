package com.overdrive.remote.alive;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.MainActivity;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.pages.ClipsPage;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Sentry: its switch, then rings around the parked car with what the cameras saw in the last hour, the same
 * events as a list, and Open clip / Watch live. The side comes from the camera and the distance from
 * OverDrive's own near/far reading, so a dot is roughly where it was.
 */
final class OdSentry extends OdPage {
    static final long WINDOW = 3600 * 1000;
    Radar radar;
    TextView status, open;
    Switch toggle;
    boolean sending;
    LinearLayout list;
    final List<JSONObject> recent = new ArrayList<>();

    private final boolean tab;

    OdSentry(MainActivity h) { this(h, false); }
    OdSentry(MainActivity h, boolean tab) { super(h); this.tab = tab; }

    /** The tab's own page has no back arrow. */
    @Override public boolean isRoot() { return tab; }

    @Override public String getTitle() { return Tr.ts("Sentry"); }

    @Override void fill(LinearLayout c) {
        LinearLayout top = OdKit.panel(act, 14);
        LinearLayout line = OdKit.row(act);
        status = OdKit.body(act, "", 15, Th.SUB);
        line.addView(status, new LinearLayout.LayoutParams(0, -2, 1f));
        toggle = new Switch(act);
        toggle.setThumbTintList(android.content.res.ColorStateList.valueOf(Th.ACCENT));
        toggle.setMinimumHeight(dp(48));
        toggle.setOnClickListener(v -> turn(toggle.isChecked()));
        toggle.setContentDescription(Tr.ts("Sentry"));
        line.addView(toggle);
        top.addView(line);
        top.addView(OdKit.cap(act, "Sentry starts when you park and switch the car off."), OdKit.lpTop(act, -1, -2, 4));
        top.addView(OdKit.button(act, "Sentry settings", false, v -> act.push(CarSettings.sentry(act))), OdKit.lpTop(act, -1, -2, 10));
        c.addView(top);
        TextView around = OdKit.button(act, "Around the car", true, null);
        around.setClickable(false);
        add(OdKit.pair(act, around, OdKit.button(act, "Recordings", false, v -> pushRaw(new ClipsPage(act, false)))), 10);

        LinearLayout p = OdKit.panel(act, 14);
        radar = new Radar(act, dp(330));
        p.addView(radar);
        LinearLayout leg = OdKit.row(act);
        leg.setGravity(android.view.Gravity.CENTER);
        leg.addView(legend("Person", Th.AMBER));
        leg.addView(legend("Animal", Th.BLUE));
        leg.addView(legend("Vehicle", Th.ACCENT));
        p.addView(leg, OdKit.lpTop(act, -1, -2, 8));
        TextView n = OdKit.cap(act, "Roughly where they were: the side is the camera that saw them.");
        n.setGravity(android.view.Gravity.CENTER);
        p.addView(n, OdKit.lpTop(act, -1, -2, 8));
        p.addView(OdKit.button(act, "Live surroundings", true, v -> act.push(new OdAroundMe(act))), OdKit.lpTop(act, -1, -2, 10));
        add(p, 14);

        LinearLayout lp = OdKit.panel(act, 16);
        lp.addView(OdKit.num(act, "Last hour", 15, Th.TEXT));
        list = OdKit.col(act);
        list.addView(OdKit.body(act, "Loading…", 14, Th.SUB));
        lp.addView(list, OdKit.lpTop(act, -1, -2, 6));
        add(lp, 12);

        open = OdKit.button(act, "Open clip", true, v -> { if (!recent.isEmpty()) act.push(new OdClip(act, recent.get(0))); });
        open.setEnabled(false);
        open.setAlpha(0.5f);
        add(OdKit.pair(act, open, OdKit.button(act, "Watch live", false, v -> act.openLive(0))), 14);
        state(OdCmd.snap(act));
    }

    static View legend(Context c, String s, int color) {
        TextView t = OdKit.cap(c, "●  " + Tr.ts(s));
        android.text.SpannableString sp = new android.text.SpannableString(t.getText());
        sp.setSpan(new android.text.style.ForegroundColorSpan(color), 0, 1, 0);
        t.setText(sp);
        t.setPadding(OdKit.dp(c, 8), 0, OdKit.dp(c, 8), 0);
        return t;
    }

    View legend(String s, int color) { return legend(act, s, color); }

    void state(CarSnapshot s) {
        if (s == null || status == null) return;
        boolean rec = s.getSentryRecording(), on = s.getSentryActive() || s.getSentryEnabled();
        status.setText(Tr.ts(rec ? "Recording now" : s.getSentryActive() ? "Sentry is watching" : on ? "Sentry is on" : "Sentry is off"));
        if (!sending) toggle.setChecked(s.getSentryEnabled());
        status.setTextColor(rec ? OdKit.red() : on ? Th.ACCENT : Th.SUB);
    }

    /** Turning it off may need a yes on the car's screen; until the car agrees the switch goes back. */
    void turn(boolean on) {
        sending = true;
        toggle.setEnabled(false); // one command at a time
        CarRepo.INSTANCE.command(act, Tr.ts("Sentry"), a -> on ? a.sentryEnable() : a.sentryDisable(), (ok, msg) -> {
            sending = false;
            toggle.setEnabled(true);
            if (!ok) toggle.setChecked(!on);
            if (msg != null) say(msg);
            return kotlin.Unit.INSTANCE;
        });
    }

    @Override public void onSnapshot(CarSnapshot s) { state(s); }

    @Override public void onRefresh() { load(); }

    @Override public void onShown() { load(); }

    void load() { recent(act, j -> show(j)); }

    /** The newest recordings; also used by the Watch look. */
    static void recent(Context c, OdKit.Got g) { OdKit.get(c, "/api/recordings?page=1&pageSize=60", 20000, g); }

    /** Sentry and proximity events of the last hour, newest first. */
    static List<JSONObject> events(JSONObject j) {
        List<JSONObject> l = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (JSONObject r : CarPage.list(j == null ? null : j.optJSONArray("recordings"))) {
            String type = r.optString("type");
            long ts = r.optLong("timestamp");
            if (("sentry".equals(type) || "proximity".equals(type)) && ts > 0 && now - ts <= WINDOW) l.add(r);
        }
        return l;
    }

    void show(JSONObject j) {
        if (list == null) return;
        recent.clear();
        recent.addAll(events(j));
        radar.set(recent);
        open.setEnabled(!recent.isEmpty());
        open.setAlpha(recent.isEmpty() ? 0.5f : 1f);
        list.removeAllViews();
        if (j == null || recent.isEmpty()) { list.addView(OdKit.body(act, j == null ? "Couldn't reach the car." : "Nothing seen in the last hour.", 14, Th.SUB)); return; }
        for (int i = 0; i < Math.min(6, recent.size()); i++) list.addView(eventRow(act, recent.get(i)));
    }

    static int camIndex(JSONObject r) {
        JSONArray a = r.optJSONArray("cameras");
        String c = a == null || a.length() == 0 ? "" : a.optString(0).toLowerCase(java.util.Locale.ROOT);
        return c.startsWith("front") ? 0 : c.startsWith("right") ? 1 : c.startsWith("rear") || c.startsWith("back") ? 2 : c.startsWith("left") ? 3 : -1;
    }

    static String what(JSONObject r) {
        int p = r.optInt("personCount"), n = p > 0 ? p : 1;
        String s = p > 0 ? "Person" : r.optInt("animalCount") > 0 ? "Animal" : r.optInt("bikeCount") > 0 ? "Bike" : r.optInt("vehicleCount") > 0 ? "Vehicle" : "Movement";
        return n > 1 ? n + " " + Tr.ts("people") : Tr.ts(s);
    }

    static int color(JSONObject r) { return r.optInt("personCount") > 0 ? Th.AMBER : r.optInt("animalCount") > 0 ? Th.BLUE : Th.ACCENT; }

    static String near(JSONObject r) {
        switch (r.optString("peakProximity")) {
            case "VERY_CLOSE": return Tr.ts("Very close");
            case "CLOSE": return Tr.ts("Nearby");
            case "MID": return Tr.ts("A few metres away");
            case "FAR": return Tr.ts("Far");
            default: return "";
        }
    }

    static String side(JSONObject r) {
        int i = camIndex(r);
        return i < 0 ? "" : Tr.ts(new String[]{"front", "right side", "rear", "left side"}[i]);
    }

    /** "Person, left side · Close" */
    static String line(JSONObject r) {
        String s = side(r), n = near(r);
        return what(r) + (s.isEmpty() ? "" : ", " + s) + (n.isEmpty() ? "" : " · " + n);
    }

    static View eventRow(final MainActivity act, final JSONObject r) {
        LinearLayout row = OdKit.row(act);
        row.setMinimumHeight(OdKit.dp(act, 48));
        row.addView(OdKit.body(act, line(r), 14, Th.TEXT), new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(OdKit.body(act, r.optString("timeFormatted", r.optString("time")), 13, Th.SUB));
        row.setOnClickListener(v -> act.push(new OdClip(act, r)));
        return row;
    }

    /** Rings around the car. A dot's angle is its camera, its distance OverDrive's near/far reading. */
    static final class Radar extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int h;
        List<JSONObject> dots = new ArrayList<>();
        Radar(Context c, int h) { super(c); this.h = h; }
        void set(List<JSONObject> d) { dots = new ArrayList<>(d); setContentDescription(Tr.ts("Last hour") + ": " + d.size()); invalidate(); }
        @Override protected void onMeasure(int w, int hh) { setMeasuredDimension(MeasureSpec.getSize(w), h); }
        static float distance(String s) { return "VERY_CLOSE".equals(s) ? 0.46f : "CLOSE".equals(s) ? 0.6f : "FAR".equals(s) ? 0.96f : 0.78f; }
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - 16 * d;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d);
            for (int i = 1; i <= 3; i++) { p.setColor(Th.veil(0x3A - i * 0x0A)); c.drawCircle(cx, cy, r * (0.28f + i * 0.24f), p); }
            if (!dots.isEmpty() && camIndex(dots.get(0)) >= 0) {
                p.setStyle(Paint.Style.FILL); p.setColor(OdKit.alpha(color(dots.get(0)), 0x22));
                c.drawArc(cx - r, cy - r, cx + r, cy + r, camIndex(dots.get(0)) * 90 - 90 - 32, 64, true, p);
            }
            OdKit.carTop(c, p, cx, cy, r * 0.24f, r * 0.56f, Th.SUB);
            for (int i = Math.min(dots.size(), 24) - 1; i >= 0; i--) {
                JSONObject e = dots.get(i);
                int cam = camIndex(e);
                int seed = e.optString("filename").hashCode();
                // Spread inside the camera's own view, so two events on one side don't sit on each other.
                double a = Math.toRadians((cam < 0 ? Math.floorMod(seed, 360) : cam * 90 + Math.floorMod(seed, 61) - 30) - 90);
                float q = r * distance(e.optString("peakProximity")), x = cx + (float) Math.cos(a) * q, y = cy + (float) Math.sin(a) * q;
                p.setColor(OdKit.alpha(color(e), 0x33)); c.drawCircle(x, y, (i == 0 ? 14 : 10) * d, p);
                p.setColor(color(e)); c.drawCircle(x, y, 5.5f * d, p);
            }
            p.setColor(Th.SUB); p.setTextSize(11 * d); p.setTypeface(OdKit.font(false)); p.setTextAlign(Paint.Align.CENTER);
            c.drawText(Tr.ts("Front"), cx, 11 * d, p);
            c.drawText(Tr.ts("Rear"), cx, getHeight() - 3 * d, p);
        }
    }
}
