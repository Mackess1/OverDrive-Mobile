package com.overdrive.remote.alive;

import com.overdrive.remote.api.CarSnapshot;
import java.util.Map;
import java.util.WeakHashMap;
import org.json.JSONArray;
import org.json.JSONObject;

/** Retain only opening states for the exact live snapshot. Never infer from lock commands. */
public final class PanelState {
    private static final String[] SIDES = {"lf","rf","lr","rr"};
    private static final Map<CarSnapshot,PanelState> states = new WeakHashMap<CarSnapshot,PanelState>();
    private final boolean[] doors = new boolean[4];
    private final double[] windows = new double[4];
    private boolean trunk;

    public static synchronized void capture(CarSnapshot snapshot, JSONObject raw) {
        if (snapshot == null || raw == null) return;
        states.put(snapshot, new PanelState(raw, snapshot.getWindowsPercent()));
    }

    private static boolean open(JSONObject obj, String key) {
        return obj != null && obj.optBoolean(key, false);
    }

    PanelState(JSONObject raw, Map values) {
        JSONObject physical = raw.optJSONObject("doorOpen");
        JSONObject percent = raw.optJSONObject("windows");
        JSONObject coarse = raw.optJSONObject("windowOpen");
        for (int i = 0; i < SIDES.length; i++) {
            String key = SIDES[i];
            doors[i] = open(physical, key);
            Object cached = values == null ? null : values.get(key);
            double fallback = cached instanceof Number ? ((Number)cached).doubleValue() : -1;
            double v = percent == null ? fallback : percent.optDouble(key, fallback);
            // A small visible gap indicates open when the head unit has no exact percentage.
            windows[i] = v >= 0 && v <= 100 ? v / 100.0 : open(coarse, key) ? 0.15 : 0;
        }
        trunk = physical != null && physical.has("trunk") ? open(physical,"trunk") :
                open(raw.optJSONObject("trunk"),"open");
    }

    static synchronized boolean doorOpen(CarSnapshot snapshot) {
        PanelState p = states.get(snapshot);
        return p != null && (p.doors[0] || p.doors[1] || p.doors[2] || p.doors[3]);
    }

    static synchronized void encode(CarSnapshot snapshot, JSONObject target) throws Exception {
        PanelState p = states.get(snapshot);
        if (p == null) p = new PanelState(new JSONObject(), snapshot.getWindowsPercent());
        target.put("doors", new JSONArray(p.doors)).put("trunk",p.trunk).put("windows",new JSONArray(p.windows));
    }
}
