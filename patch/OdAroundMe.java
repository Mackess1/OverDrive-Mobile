package com.overdrive.remote.alive;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Live surroundings: the car from above with what is around it right now.
 *
 * Two feeds the car already serves, neither used by the app before:
 *  - GET /api/adas/objects: the radar objects the launcher's traffic view draws (car / truck /
 *    two-wheeler / pedestrian at rightM / forwardM). Ignition-on only; each poll keeps the
 *    reports on for a 10-second lease, so polling once a second while this page is open is
 *    what keeps them coming. The axes follow the car API (right and forward positive); the
 *    car side calls the signs and origin unverified, so positions may need an on-car check.
 *  - GET /api/parking/current then /api/parking/sessions/{id}: Parking Intelligence neighbours
 *    for the parked session (side, kind, status, last seen). The parking sensors and the ADAS
 *    reports are unpowered while parked, so the parked picture is camera detection, not a
 *    live sensor view, and neighbour distance is a rough ring, never metres.
 * Sentry dots from the last hour sit underneath both, as on the Sentry page.
 */
final class OdAroundMe extends OdPage {
    private static final long POLL_MS = 1000;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<JSONObject> objects = new ArrayList<>();
    private final List<JSONObject> neighbours = new ArrayList<>();
    private final List<JSONObject> dots = new ArrayList<>();
    private AroundView view;
    private TextView status;
    private LinearLayout list;
    private boolean shown, polling, adasKnown, adasSupported, adasActive, adasFailed, parkingKnown, parkingEnabled;

    OdAroundMe(MainActivity h) { super(h); }

    @Override public String getTitle() { return Tr.ts("Live surroundings"); }

    @Override void fill(LinearLayout c) {
        LinearLayout p = OdKit.panel(act, 14);
        status = OdKit.body(act, "Loading…", 15, Th.SUB);
        p.addView(status);
        view = new AroundView(act, dp(380));
        p.addView(view, OdKit.lpTop(act, -1, -2, 8));
        LinearLayout leg = OdKit.row(act);
        leg.setGravity(android.view.Gravity.CENTER);
        leg.addView(OdSentry.legend(act, "Vehicle", Th.ACCENT));
        leg.addView(OdSentry.legend(act, "Person", Th.AMBER));
        leg.addView(OdSentry.legend(act, "Animal", Th.BLUE));
        p.addView(leg, OdKit.lpTop(act, -1, -2, 8));
        TextView n = OdKit.cap(act, "With the car on, shapes are the radar objects around you. Parked, they are what the cameras found nearby — the sensors are off while parked, so it is not a live sensor view.");
        n.setGravity(android.view.Gravity.CENTER);
        p.addView(n, OdKit.lpTop(act, -1, -2, 8));
        add(p, 4);

        LinearLayout lp = OdKit.panel(act, 16);
        lp.addView(OdKit.num(act, "Live surroundings", 15, Th.TEXT));
        list = OdKit.col(act);
        list.addView(OdKit.body(act, "Loading…", 14, Th.SUB));
        lp.addView(list, OdKit.lpTop(act, -1, -2, 6));
        add(lp, 12);

        add(OdKit.button(act, "Watch live", false, v -> act.openLive(0)), 14);
    }

    @Override public void onShown() { shown = true; loadParked(); loadDots(); poll(); }
    @Override public void onHidden() { shown = false; main.removeCallbacksAndMessages(null); }
    @Override public void onRefresh() { loadParked(); loadDots(); poll(); }

    /** One ADAS poll, then the next a second later while the page is open (the lease is 10 s). */
    private void poll() {
        if (!shown || polling) return;
        polling = true;
        OdKit.get(act, "/api/adas/objects", 8000, j -> {
            polling = false;
            if (j == null) {
                // Unreachable, or an OverDrive too old for this endpoint: never leave
                // stale objects looking live.
                adasFailed = true;
                adasActive = false;
                objects.clear();
            } else {
                adasFailed = false;
                adasKnown = true;
                adasSupported = j.optBoolean("supported");
                adasActive = j.optBoolean("active");
                objects.clear();
                JSONArray a = j.optJSONArray("objects");
                if (a != null) for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o != null) objects.add(o);
                }
            }
            show();
            if (shown) main.postDelayed(this::poll, POLL_MS);
        });
    }

    /** Parked neighbours: the current session only (never latest, which is the last stop), then its detail. */
    private void loadParked() {
        OdKit.get(act, "/api/parking/current", 20000, j -> {
            if (j == null) { show(); return; }
            parkingKnown = true;
            parkingEnabled = j.optBoolean("enabled");
            JSONObject s = j.optJSONObject("current");
            String id = s == null ? "" : s.optString("sessionId");
            if (id.isEmpty()) { neighbours.clear(); show(); return; }
            OdKit.get(act, "/api/parking/sessions/" + id, 20000, d -> {
                neighbours.clear();
                JSONArray a = d == null ? null : d.optJSONArray("neighbours");
                if (a != null) for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o != null) neighbours.add(o);
                }
                show();
            });
        });
    }

    private void loadDots() {
        OdSentry.recent(act, j -> { dots.clear(); dots.addAll(OdSentry.events(j)); show(); });
    }

    private void show() {
        if (view == null || status == null) return;
        view.set(objects, neighbours, dots);
        status.setText(statusLine());
        list.removeAllViews();
        boolean any = false;
        for (JSONObject o : objects) { list.addView(row(objectLine(o), "")); any = true; }
        for (JSONObject o : neighbours) { list.addView(row(neighbourLine(o), ago(o.optLong("lastSeenMs")))); any = true; }
        if (!any) list.addView(OdKit.body(act, emptyLine(), 14, Th.SUB));
    }

    private View row(String text, String right) {
        LinearLayout r = OdKit.row(act);
        r.setMinimumHeight(dp(40));
        r.addView(OdKit.body(act, text, 14, Th.TEXT), new LinearLayout.LayoutParams(0, -2, 1f));
        if (!right.isEmpty()) r.addView(OdKit.body(act, right, 13, Th.SUB));
        return r;
    }

    private String statusLine() {
        if (!adasKnown && !adasFailed && !parkingKnown) return Tr.ts("Loading…");
        if (adasFailed && neighbours.isEmpty()) return Tr.ts("Couldn't reach the car");
        if (adasActive) return Tr.ts(objects.size() == 1 ? "1 object around you" : "Objects around you") +
            (objects.size() == 1 ? "" : ": " + objects.size());
        if (!neighbours.isEmpty()) return Tr.ts("Parked — neighbours the cameras found");
        if (adasKnown && !adasSupported) return Tr.ts("This car does not report objects around it");
        if (parkingKnown && !parkingEnabled) return Tr.ts("Parking Intelligence is off in OverDrive");
        return Tr.ts("Nothing around the car right now");
    }

    private String emptyLine() {
        if (adasFailed) return "Couldn't reach the car, or it needs a newer OverDrive. Parked neighbours still show here when Parking Intelligence has found any.";
        if (adasActive) return "The radar sees nothing around you right now.";
        if (parkingKnown && !parkingEnabled) return "Turn on Parking Intelligence in OverDrive and arm Sentry, and parked neighbours will show here.";
        return "Nothing seen around the car. With the car on, radar objects appear here as they are reported.";
    }

    static String typeName(String type) {
        switch (type == null ? "" : type.toLowerCase(Locale.ROOT)) {
            case "car": return Tr.ts("Car");
            case "truck": return Tr.ts("Truck");
            case "two_wheeler": case "two-wheeler": case "motorcycle": return Tr.ts("Two-wheeler");
            case "pedestrian": return Tr.ts("Pedestrian");
            case "vehicle": return Tr.ts("Vehicle");
            case "bike": return Tr.ts("Bike");
            case "person": return Tr.ts("Person");
            case "animal": return Tr.ts("Animal");
            default: return Tr.ts("Vehicle");
        }
    }

    /** "Car, 8.0 m ahead, 1.5 m right" — metres are the car's own reading. */
    static String objectLine(JSONObject o) {
        double f = o.optDouble("forwardM"), r = o.optDouble("rightM");
        String s = typeName(o.optString("type")) + ", " + metres(Math.abs(f)) + " " +
            Tr.ts(f >= 0 ? "ahead" : "behind");
        if (Math.abs(r) >= 0.5) s += ", " + metres(Math.abs(r)) + " " + Tr.ts(r > 0 ? "right" : "left");
        return s;
    }

    private static String metres(double m) { return String.format(Locale.ROOT, "%.1f m", m); }

    /** "Vehicle, left side · still there" */
    static String neighbourLine(JSONObject o) {
        String side = Tr.ts(new String[]{"front", "right side", "rear", "left side"}[
            Math.max(0, Math.min(3, o.optInt("side")))]);
        return typeName(o.optString("classGroup")) + ", " + side + " · " + statusName(o.optString("status"));
    }

    static String statusName(String s) {
        switch (s == null ? "" : s) {
            case "STILL_THERE": case "PRESENT_ON_ARRIVAL": return Tr.ts("still there");
            case "ARRIVED": return Tr.ts("arrived after you");
            case "DEPARTED": return Tr.ts("departed");
            case "LEFT_UNKNOWN": return Tr.ts("gone");
            case "PASSED": return Tr.ts("passed by");
            default: return Tr.ts("seen nearby");
        }
    }

    private static String ago(long ms) {
        if (ms <= 0) return "";
        return android.text.format.DateUtils.getRelativeTimeSpanString(
            ms, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString();
    }

    static boolean gone(JSONObject o) {
        String s = o.optString("status");
        return "DEPARTED".equals(s) || "LEFT_UNKNOWN".equals(s) || "PASSED".equals(s);
    }

    static int typeColor(String type) {
        switch (type == null ? "" : type.toLowerCase(Locale.ROOT)) {
            case "pedestrian": case "person": return Th.AMBER;
            case "animal": return Th.BLUE;
            default: return Th.ACCENT;
        }
    }

    /**
     * Top-down view. The outer ring is 20 m for radar objects (further ones sit on the ring);
     * parked neighbours and Sentry dots use rough rings inside it, as their distance is not metric.
     */
    static final class AroundView extends View {
        private static final float RANGE_M = 20f;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int h;
        List<JSONObject> objects = new ArrayList<>(), neighbours = new ArrayList<>(), dots = new ArrayList<>();

        AroundView(Context c, int h) { super(c); this.h = h; }

        void set(List<JSONObject> o, List<JSONObject> n, List<JSONObject> d) {
            objects = new ArrayList<>(o); neighbours = new ArrayList<>(n); dots = new ArrayList<>(d);
            setContentDescription(Tr.ts("Live surroundings") + ": " + (o.size() + n.size()));
            invalidate();
        }

        @Override protected void onMeasure(int w, int hh) { setMeasuredDimension(MeasureSpec.getSize(w), h); }

        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - 16 * d;
            float ppm = r / RANGE_M;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d);
            for (float m : new float[]{5, 10, 20}) {
                p.setColor(Th.veil(0x2A)); c.drawCircle(cx, cy, m * ppm, p);
            }
            p.setStyle(Paint.Style.FILL); p.setColor(Th.SUB);
            p.setTextSize(10 * d); p.setTypeface(OdKit.font(false)); p.setTextAlign(Paint.Align.LEFT);
            for (float m : new float[]{5, 10, 20}) c.drawText((int) m + " m", cx + 4 * d, cy - m * ppm + 11 * d, p);

            // Sentry dots underneath, same placing as the Sentry page.
            for (int i = Math.min(dots.size(), 24) - 1; i >= 0; i--) {
                JSONObject e = dots.get(i);
                int cam = OdSentry.camIndex(e);
                int seed = e.optString("filename").hashCode();
                double a = Math.toRadians((cam < 0 ? Math.floorMod(seed, 360)
                    : cam * 90 + Math.floorMod(seed, 61) - 30) - 90);
                float q = r * OdSentry.Radar.distance(e.optString("peakProximity")) * 0.8f;
                float x = cx + (float) Math.cos(a) * q, y = cy + (float) Math.sin(a) * q;
                p.setColor(OdKit.alpha(OdSentry.color(e), 0x33)); c.drawCircle(x, y, 10 * d, p);
                p.setColor(OdSentry.color(e)); c.drawCircle(x, y, 4.5f * d, p);
            }

            // Parked neighbours on their side; bbox centre spreads them along that side.
            for (JSONObject o : neighbours) {
                JSONObject box = o.optJSONObject("bbox");
                double lat = box == null ? 0 : (box.optDouble("cx", 0.5) - 0.5) * 50;
                double a = Math.toRadians(o.optInt("side") * 90 + lat - 90);
                float q = r * ("VERY_CLOSE".equals(o.optString("proximity")) ? 0.34f
                    : "CLOSE".equals(o.optString("proximity")) ? 0.46f : 0.58f);
                float x = cx + (float) Math.cos(a) * q, y = cy + (float) Math.sin(a) * q;
                int color = typeColor(o.optString("classGroup"));
                if (gone(o)) color = OdKit.alpha(color, 0x55);
                sprite(c, x, y, (float) Math.toDegrees(a) + 90, o.optString("classGroup"), color, d);
            }

            OdKit.carTop(c, p, cx, cy, 2.0f * ppm, 4.8f * ppm, Th.SUB);

            // Radar objects at their metre positions, clamped to the outer ring.
            for (JSONObject o : objects) {
                float x = (float) o.optDouble("rightM"), y = (float) o.optDouble("forwardM");
                float dist = (float) Math.hypot(x, y);
                if (dist > RANGE_M) { x *= RANGE_M / dist; y *= RANGE_M / dist; }
                sprite(c, cx + x * ppm, cy - y * ppm, 0, o.optString("type"),
                    typeColor(o.optString("type")), d);
            }

            p.setColor(Th.SUB); p.setTextSize(11 * d); p.setTextAlign(Paint.Align.CENTER);
            c.drawText(Tr.ts("Front"), cx, 11 * d, p);
            c.drawText(Tr.ts("Rear"), cx, getHeight() - 3 * d, p);
        }

        /** A vehicle from above, sized by kind; people and animals are dots. */
        private void sprite(Canvas c, float x, float y, float degrees, String type, int color, float d) {
            String t = type == null ? "" : type.toLowerCase(Locale.ROOT);
            p.setStyle(Paint.Style.FILL);
            if (t.contains("pedestrian") || t.contains("person") || t.contains("animal")) {
                p.setColor(OdKit.alpha(color, 0x33)); c.drawCircle(x, y, 12 * d, p);
                p.setColor(color); c.drawCircle(x, y, 5.5f * d, p);
                return;
            }
            float w = t.contains("bike") || t.contains("two") || t.contains("motor") ? 9 * d : 17 * d;
            float len = t.contains("truck") ? 40 * d : t.contains("bike") || t.contains("two") ? 20 * d : 30 * d;
            c.save();
            c.translate(x, y);
            c.rotate(degrees);
            p.setColor(OdKit.alpha(color, 0x33));
            c.drawRoundRect(-w / 2 - 4 * d, -len / 2 - 4 * d, w / 2 + 4 * d, len / 2 + 4 * d, w * 0.4f, w * 0.4f, p);
            p.setColor(color);
            c.drawRoundRect(-w / 2, -len / 2, w / 2, len / 2, w * 0.38f, w * 0.38f, p);
            p.setColor(Th.light() ? 0xFFFFFFFF : OdKit.alpha(Th.BG, 0xFF));
            c.drawRoundRect(-w * 0.37f, -len * 0.31f, w * 0.37f, -len * 0.11f, w * 0.15f, w * 0.15f, p);
            c.restore();
        }
    }
}
