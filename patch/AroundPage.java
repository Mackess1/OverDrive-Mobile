package com.overdrive.remote.alive;

import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.ux.KitKt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import kotlin.Unit;

/** Around my car, in 3D: live from the car's radar while the car is on, otherwise the cars OverDrive saw parked beside it. */
final class AroundPage extends CarPage {
    private static final String ROOT = "/api/parking/";
    private String chosen = "";

    private final boolean tab;

    AroundPage(MainActivity h) { this(h, false); }
    AroundPage(MainActivity h, boolean tab) { super(h, "Around my car"); this.tab = tab; }

    @Override public boolean isRoot() { return tab; }

    // As a tab the page is kept, so it asks again each time it comes back.
    private boolean left;
    @Override public void onHidden() { super.onHidden(); left = true; }
    @Override public void onShown() { super.onShown(); if (left) { left = false; load(); } }

    @Override void load() {
        fetch(a -> {
            final JSONObject status = a[0];
            final List<JSONObject> past = a[1] == null ? new ArrayList<>() : list(a[1].optJSONArray("sessions"));
            if (status == null) { // the live picture doesn't need it
                Stage stage = stage(new JSONArray());
                int from = getBody().getChildCount();
                note("Couldn't read the parked cars from OverDrive.");
                stage.parkedOnly(from);
                return;
            }
            JSONObject s = status.optJSONObject("current");
            if (s == null) s = status.optJSONObject("latest");
            final String id = !chosen.isEmpty() ? chosen : s == null ? "" : s.optString("sessionId");
            if (id.isEmpty()) {
                Stage stage = stage(new JSONArray());
                int from = getBody().getChildCount();
                note(status.optBoolean("enabled") ? "Nothing yet. It starts the next time you park." : "Turn on Remember parked cars, and OverDrive remembers the cars parked beside yours from the next time you park.");
                sentry();
                stage.parkedOnly(from);
                history(status);
                return;
            }
            fetch(ROOT + "sessions/" + android.net.Uri.encode(id), d -> show(status, past, id, d));
        }, "~" + ROOT + "status", "~" + ROOT + "sessions?limit=20");
    }

    private void show(JSONObject status, final List<JSONObject> past, final String id, JSONObject d) throws JSONException {
        JSONObject s = d.getJSONObject("session");
        List<JSONObject> near = new ArrayList<>();
        for (JSONObject n : list(d.optJSONArray("neighbours"))) if (Around.parked(n)) near.add(n);

        Stage stage = stage(Around.cars(near));
        int from = getBody().getChildCount();
        note(Tr.ts(s.optBoolean("open") ? "Parked now" : "Earlier parking") + " · " + when(s));

        List<View> rows = new ArrayList<>();
        for (JSONObject n : near) rows.add(row(Tr.ts(Around.SIDES[Around.side(n)]) + " · " + Tr.ts("BIKE".equals(n.optString("classGroup")) ? "Bike" : "Car"), story(n), "ic_car", null));
        part("Beside your car", rows);
        if (rows.isEmpty()) note(Around.watched(s) ? "OverDrive saw no cars parked beside yours." : "Sentry wasn't watching, so OverDrive didn't look for cars. Turn Sentry on, then park and lock the car.");
        if (rows.isEmpty()) sentry();
        note("Places are approximate and come from what the cameras saw. This isn't live, so don't use it to judge space.");
        stage.parkedOnly(from);

        if (!past.isEmpty()) {
            final String[][] o = new String[past.size() + 1][];
            o[0] = new String[]{ "", "Now" };
            for (int i = 1; i < o.length; i++) o[i] = new String[]{ past.get(i - 1).optString("sessionId"), when(past.get(i - 1)) };
            List<View> other = new ArrayList<>();
            other.add(row("Choose another time", null, "ux_clock", () -> choose(Tr.ts("Choose another time"), o, chosen, x -> { chosen = x; load(); })));
            part("Parking history", other);
        }
        history(status);
    }

    /** The picture, the line under it while it is live, and its button. */
    private Stage stage(JSONArray cars) {
        final Stage stage = new Stage(cars);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(340));
        lp.topMargin = dp(8);
        getBody().addView(stage, lp);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = dp(10);
        getBody().addView(stage.now, np);
        button("From above", 1, "ux_eye", () -> stage.run("window.fromAbove&&window.fromAbove()"));
        return stage;
    }

    /** OverDrive sees parked cars only through Sentry. */
    private void sentry() {
        com.overdrive.remote.api.CarSnapshot s = OdCmd.snap(c);
        if (s == null || s.getSentryEnabled()) return;
        note("Sentry is off");
        button("Open Sentry", 1, "ux_shield", () -> c.push(new OdSentry(c)));
    }

    private void history(JSONObject status) {
        List<View> l = new ArrayList<>();
        l.add(sw("Remember parked cars", "OverDrive saves this while Sentry is on", status.optBoolean("enabled"),
            on -> send(ROOT + "config", o("enabled", on), j -> load())));
        part("On the car", l);
    }

    private static String when(JSONObject s) {
        JSONObject p = s.optJSONObject("place");
        String at = p == null ? "" : p.optString("short");
        return date(s.optLong("startedMs")) + (at.isEmpty() ? "" : " · " + at);
    }

    /** What happened to that car, with the time when OverDrive knows it. */
    private static String story(JSONObject n) {
        String s = n.optString("status"), t;
        long arrived = n.optLong("arrivedMs"), left = n.optLong("departedMs");
        if (Around.there(n)) t = arrived > 0 ? Tr.ts("Arrived") + " " + date(arrived) : Tr.ts("Already there when you parked");
        else t = left > 0 ? Tr.ts("Drove off") + " " + date(left) : Tr.ts("Left, time unknown");
        return n.optBoolean("confirmed", true) ? t : t + " · " + Tr.ts("not certain");
    }

    /** The 3D picture. The page is made when it comes on screen and thrown away when it leaves. */
    private final class Stage extends FrameLayout {
        final TextView now = KitKt.text(c, "", 13f, Th.MUTED2, 0);
        private final List<View> parked = new ArrayList<>();
        private final JSONArray cars;
        private JSONArray live;
        private WebView web;
        private boolean ready;
        private int quiet; // answers in a row without live objects
        private final Runnable ask = this::ask, stale = () -> live(null);

        Stage(JSONArray cars) {
            super(c);
            this.cars = cars;
            now.setVisibility(GONE);
            setBackground(OdKit.outline(c, Th.CARD, Th.STROKE, 20));
            setClipToOutline(true);
        }

        /** The page's views from this one on are about the parking, so they hide while the picture is live. */
        void parkedOnly(int from) { for (int i = from; i < getBody().getChildCount(); i++) parked.add(getBody().getChildAt(i)); }

        /** Asks for the radar's objects, about once a second while they come. Not for an earlier parking, or with the page out of sight. */
        private void ask() {
            if (!chosen.isEmpty()) return;
            if (!isShown() || getWindowVisibility() != VISIBLE) { again(1000); return; }
            get("/api/adas/objects", (j, e) -> {
                if (!isAttachedToWindow()) return Unit.INSTANCE;
                if (j != null && j.optBoolean("success") && !j.optBoolean("supported")) {
                    why("OverDrive can't read this car's radar yet, so there is no live view. Below are the cars Sentry saw while parked.");
                    return Unit.INSTANCE;
                }
                try {
                    JSONArray l = Around.live(j);
                    if (l != null || j != null) live(l);
                    quiet = l != null ? 0 : quiet + 1;
                    // The first answers after a pause can be empty although the car is on.
                    if (l == null && j == null) why(e != null && e.contains("404") ? "The live view needs OverDrive 73.2 or newer." : "No live answer from the car.");
                    else if (quiet > 2) why("The live view starts when the car is on.");
                    again(l != null ? 1000 : j != null ? 3000 : 10000);
                } catch (JSONException x) { again(10000); }
                return Unit.INSTANCE;
            });
        }

        /** Says why nothing is live, unless something still is. */
        private void why(String s) { if (live == null) { now.setText(Tr.ts(s)); now.setVisibility(VISIBLE); } }

        private void again(long ms) { removeCallbacks(ask); postDelayed(ask, ms); }

        /** Null goes back to the parked cars; so does an answer that is too old to call live. */
        private void live(JSONArray l) {
            removeCallbacks(stale);
            if (l != null) postDelayed(stale, 5000);
            if (l == null && live == null) return;
            live = l;
            now.setVisibility(l == null ? GONE : VISIBLE);
            if (l != null) now.setText(Tr.ts(l.length() == 0 ? "Live: the car's radar sees nothing close by." : "Live from the car's radar. Places are approximate, so don't use this to judge space."));
            for (View v : parked) v.setVisibility(l == null ? VISIBLE : GONE);
            paint();
        }

        private void paint() {
            if (ready) run((live == null ? "window.showCars(" : "window.liveCars(") + o("paint", GarageSettings.color(c, GarageSettings.selection(c)), "cars", live == null ? cars : live) + ")");
        }

        void run(String js) { if (web != null) web.evaluateJavascript(js, null); }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            again(0);
            if (web != null) return;
            try {
                web = new WebView(c);
                web.setBackgroundColor(Color.TRANSPARENT);
                web.setContentDescription(Tr.ts("Your car and what is around it"));
                web.getSettings().setJavaScriptEnabled(true);
                web.getSettings().setAllowFileAccess(false);
                web.getSettings().setAllowContentAccess(false);
                web.setWebViewClient(new VehicleStage.LocalAssets(c));
                web.setWebChromeClient(new WebChromeClient() {
                    @Override public void onReceivedTitle(WebView v, String title) {
                        if (v != web) return;
                        if ("around-failed".equals(title)) { drop(); setVisibility(GONE); }
                        else if ("around-ready".equals(title)) { ready = true; paint(); }
                    }
                });
                // Dragging turns the picture instead of scrolling the page.
                web.setOnTouchListener((v, e) -> {
                    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) v.getParent().requestDisallowInterceptTouchEvent(true);
                    return false;
                });
                addView(web, new LayoutParams(-1, -1));
                web.loadUrl(VehicleStage.ORIGIN + "around.html#" + VehicleStage.modelId(c));
            } catch (RuntimeException e) { drop(); setVisibility(GONE); }
        }

        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); removeCallbacks(ask); removeCallbacks(stale); drop(); }

        private void drop() {
            if (web == null) return;
            WebView w = web;
            web = null;
            ready = false;
            removeView(w);
            w.destroy();
        }
    }
}
