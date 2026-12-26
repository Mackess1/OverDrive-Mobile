package com.overdrive.remote.alive;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The parts of a clip its event file marks, worked out the way OverDrive's own player does. No Android classes, so it can be checked off a phone. */
final class ClipMarks {
    private ClipMarks() {}

    private static final List<String> KINDS = Arrays.asList("motion", "person", "car", "bike", "animal");

    /** {start, end} in ms of the video, in order and joined where they touch. */
    static int[][] of(JSONObject j, int duration) {
        JSONArray ev = j == null ? null : j.optJSONArray("events");
        if (ev == null || duration <= 0) return new int[0][];
        double total = j.optDouble("durationMs", 0);
        if (!(total > 0)) total = duration;
        double k = duration / total;
        List<int[]> l = new ArrayList<>();
        for (int i = 0; i < ev.length(); i++) {
            JSONObject e = ev.optJSONObject(i);
            if (e == null || !KINDS.contains(e.optString("type").toLowerCase(java.util.Locale.ROOT))) continue;
            double a = e.optDouble("start"), b = e.optDouble("end");
            if (!(a >= 0 && a < total && b >= a)) continue;
            if (a == b) point(l, a * k, duration); else add(l, a * k, b * k, duration);
        }
        if (l.isEmpty()) return new int[0][];
        // a single moment alone never makes a clip skip, so these only join real ones
        if (j.optDouble("requestedPreRecordMs", 0) > 0 && j.optDouble("preRecordMs", -1) >= 0 && j.optDouble("preRecordMs") <= total) point(l, j.optDouble("preRecordMs") * k, duration);
        JSONArray d = j.optJSONArray("deterrents");
        for (int i = 0; d != null && i < d.length(); i++) {
            JSONObject e = d.optJSONObject(i);
            double t = e == null ? -1 : e.optDouble("tMs", -1);
            if (t >= 0 && t <= total && Arrays.asList("cloud", "screen").contains(e.optString("type"))) point(l, t * k, duration);
        }
        l.sort((x, y) -> x[0] - y[0]);
        List<int[]> r = new ArrayList<>();
        for (int[] x : l) {
            int[] last = r.isEmpty() ? null : r.get(r.size() - 1);
            if (last != null && x[0] <= last[1]) last[1] = Math.max(last[1], x[1]); else r.add(x);
        }
        return r.toArray(new int[0][]);
    }

    private static void point(List<int[]> l, double at, int max) { add(l, at - 1000, at + 1000, max); }

    private static void add(List<int[]> l, double a, double b, int max) {
        int x = (int) Math.max(0, a), y = (int) Math.min(max, b);
        if (y > x) l.add(new int[]{x, y});
    }

    /** The moment that is playing at this time or comes next; -1 after the last. */
    static int next(int[][] m, int at) {
        for (int i = 0; i < m.length; i++) if (at < m[i][1]) return i;
        return -1;
    }
}
