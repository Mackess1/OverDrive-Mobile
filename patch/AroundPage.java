package com.overdrive.remote.alive;

import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.overdrive.remote.MainActivity;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Around my car: the cars OverDrive saw parked beside yours, in 3D, for this parking or an earlier one. */
final class AroundPage extends CarPage {
    private static final String ROOT = "/api/parking/";
    private String chosen = "";

    AroundPage(MainActivity h) { super(h, "Around my car"); }

    @Override void load() {
        fetch(a -> {
            final JSONObject status = a[0];
            final List<JSONObject> past = a[1] == null ? new ArrayList<>() : list(a[1].optJSONArray("sessions"));
            JSONObject s = status.optJSONObject("current");
            if (s == null) s = status.optJSONObject("latest");
            final String id = !chosen.isEmpty() ? chosen : s == null ? "" : s.optString("sessionId");
            if (id.isEmpty()) {
                note(status.optBoolean("enabled") ? "Nothing yet. It starts the next time you park." : "Turn on Remember parked cars, and OverDrive remembers the cars parked beside yours from the next time you park.");
                history(status);
                return;
            }
            fetch(ROOT + "sessions/" + android.net.Uri.encode(id), d -> show(status, past, id, d));
        }, ROOT + "status", "~" + ROOT + "sessions?limit=20");
    }

    private void show(JSONObject status, final List<JSONObject> past, final String id, JSONObject d) throws JSONException {
        JSONObject s = d.getJSONObject("session");
        List<JSONObject> near = new ArrayList<>();
        for (JSONObject n : list(d.optJSONArray("neighbours"))) if (Around.parked(n)) near.add(n);

        final Stage stage = new Stage(Around.cars(near));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(340));
        lp.topMargin = dp(8);
        getBody().addView(stage, lp);
        note(Tr.ts(s.optBoolean("open") ? "Parked now" : "Earlier parking") + " · " + when(s));
        button("From above", 1, "ux_eye", () -> stage.run("window.fromAbove&&window.fromAbove()"));

        List<View> rows = new ArrayList<>();
        for (JSONObject n : near) rows.add(row(Tr.ts(Around.SIDES[Around.side(n)]) + " · " + Tr.ts("BIKE".equals(n.optString("classGroup")) ? "Bike" : "Car"), story(n), "ic_car", null));
        part("Beside your car", rows);
        if (rows.isEmpty()) note("OverDrive saw no cars parked beside yours.");
        note("Places are approximate and come from what the cameras saw. This isn't live, so don't use it to judge space.");

        if (past.size() > 1) {
            final String[][] o = new String[past.size()][];
            for (int i = 0; i < o.length; i++) o[i] = new String[]{ past.get(i).optString("sessionId"), when(past.get(i)) };
            List<View> other = new ArrayList<>();
            other.add(row("Choose another time", null, "ux_clock", () -> choose(Tr.ts("Choose another time"), o, id, x -> { chosen = x; load(); })));
            part("Parking history", other);
        }
        history(status);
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
        private final JSONArray cars;
        private WebView web;

        Stage(JSONArray cars) {
            super(c);
            this.cars = cars;
            setBackground(OdKit.outline(c, Th.CARD, Th.STROKE, 20));
            setClipToOutline(true);
        }

        void run(String js) { if (web != null) web.evaluateJavascript(js, null); }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (web != null) return;
            try {
                web = new WebView(c);
                web.setBackgroundColor(Color.TRANSPARENT);
                web.setContentDescription(Tr.ts("Your car and the cars parked beside it"));
                web.getSettings().setJavaScriptEnabled(true);
                web.getSettings().setAllowFileAccess(false);
                web.getSettings().setAllowContentAccess(false);
                web.setWebViewClient(new VehicleStage.LocalAssets(c));
                web.setWebChromeClient(new WebChromeClient() {
                    @Override public void onReceivedTitle(WebView v, String title) {
                        if (v != web) return;
                        if ("around-failed".equals(title)) { drop(); setVisibility(GONE); }
                        else if ("around-ready".equals(title))
                            run("window.showCars(" + o("paint", GarageSettings.color(c, GarageSettings.selection(c)), "cars", cars) + ")");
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

        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); drop(); }

        private void drop() {
            if (web == null) return;
            WebView w = web;
            web = null;
            removeView(w);
            w.destroy();
        }
    }
}
