package com.overdrive.remote.alive;

import android.content.SharedPreferences;

import com.overdrive.remote.api.Api;

import org.json.JSONObject;

/** The range OverDrive predicts from your own trips, shown instead of the car's if chosen in Units. Electric range only. */
public final class Predicted {
    private Predicted() {}

    static long last;

    static boolean on() { return "predicted".equals(Units.get("range")); }

    /** Called on the network thread with each /status reply, before the snapshot is shown. At most one request a minute. */
    public static void fetch(Api api) {
        long now = System.currentTimeMillis();
        if (!on() || Math.abs(now - last) < 60000) return;
        last = now;
        int km = -1;
        try { km = parse(api.get("/api/trips/range", 8000)); } catch (Throwable ignored) {}
        SharedPreferences p = Units.sp();
        if (p != null) p.edit().putInt("predictedKm", km).apply();
    }

    /** -1 until the car has learned enough. */
    static int parse(JSONObject j) {
        JSONObject r = j == null || !j.optBoolean("success") ? null : j.optJSONObject("range");
        double km = r == null ? 0 : r.optDouble("predictedRangeKm", r.optDouble("predicted_range_km", 0));
        return km >= 0.5 && km < 2000 ? (int) Math.round(km) : -1;
    }

    /** Called by CarSnapshot.getRangeKm, so every screen, widget and notification shows the same number. */
    public static Integer range(Integer car) {
        if (car == null || !on()) return car;
        int km = Units.sp().getInt("predictedKm", -1);
        return km > 0 ? Integer.valueOf(km) : car;
    }
}
