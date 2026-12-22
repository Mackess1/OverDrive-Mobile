package com.overdrive.remote.alive;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Turns OverDrive's list of parked neighbours into places around the car. Plain data, so it can be checked off the phone. */
final class Around {
    private Around() {}

    static final String[] SIDES = {"Front", "Right", "Rear", "Left"};

    /** Parked beside you, not something that only passed by. */
    static boolean parked(JSONObject n) { return "NEIGHBOUR".equals(n.optString("kind")) && side(n) >= 0; }
    static int side(JSONObject n) { int s = n.optInt("side", -1); return s < 4 ? s : -1; }

    /** Still there as far as OverDrive knows. A finished session calls every car that never left STILL_THERE. */
    static boolean there(JSONObject n) {
        String s = n.optString("status");
        return n.optLong("departedMs") <= 0 && ("PRESENT_ON_ARRIVAL".equals(s) || "ARRIVED".equals(s) || "STILL_THERE".equals(s));
    }

    /** OverDrive looks for neighbours only through Sentry; false when it says Sentry never got to look. */
    static boolean watched(JSONObject session) {
        String s = session.optString("sentryState", "unknown");
        return "armed".equals(s) || "unknown".equals(s);
    }

    /**
     * What the car's radar reports now, as {id, x, z, there, kind}, or null when OverDrive isn't giving live objects.
     * shortcut: OverDrive's directions and zero point are used as sent; correct them here once seen on a car.
     */
    static JSONArray live(JSONObject reply) throws JSONException {
        if (reply == null || !reply.optBoolean("success") || !reply.optBoolean("supported") || !reply.optBoolean("active")) return null;
        JSONArray in = reply.optJSONArray("objects"), out = new JSONArray();
        for (int i = 0; in != null && i < in.length(); i++) {
            JSONObject t = in.optJSONObject(i);
            if (t == null) continue;
            double x = t.optDouble("rightM"), z = -t.optDouble("forwardM");
            if (!(Math.abs(x) <= 8 && Math.abs(z) <= 15)) continue; // also leaves out missing numbers
            out.put(new JSONObject().put("id", t.optString("slot")).put("x", x).put("z", z).put("there", true).put("kind", t.optString("type")));
        }
        return out;
    }

    /** {x to the right, z to the rear, there, bike} in metres. A car that left shows only where nothing stands now. */
    static JSONArray cars(List<JSONObject> neighbours) throws JSONException {
        JSONArray out = new JSONArray();
        for (int side = 0; side < 4; side++) {
            List<JSONObject> now = new ArrayList<>(), gone = new ArrayList<>();
            for (JSONObject n : neighbours) if (parked(n) && side(n) == side) (there(n) ? now : gone).add(n);
            if (now.isEmpty() && !gone.isEmpty()) now.add(gone.get(gone.size() - 1));
            final boolean beside = side % 2 == 1;
            final int s = side;
            java.util.Collections.sort(now, (a, b) -> Double.compare(along(a, s), along(b, s)));
            double[] at = new double[now.size()];
            double gap = beside ? 5 : 2.4, shift = 0;
            for (int i = 0; i < at.length; i++) {
                double want = along(now.get(i), side);
                at[i] = i == 0 ? want : Math.max(want, at[i - 1] + gap);
                shift += (at[i] - want) / at.length;
            }
            for (int i = 0; i < at.length; i++) {
                JSONObject n = now.get(i);
                double p = at[i] - shift;
                out.put(new JSONObject().put("x", beside ? (side == 1 ? 2.65 : -2.65) : p).put("z", beside ? p : side == 0 ? -5.4 : 5.4)
                    .put("there", there(n)).put("bike", "BIKE".equals(n.optString("classGroup"))));
            }
        }
        return out;
    }

    /**
     * Metres along that side (to the rear beside the car, to the right in front and behind), from where the box sits in
     * the camera's picture. The lens is an equidistant fisheye with a focal length of about 0.231 picture widths.
     * Pictures run rear to front on the left camera and front to rear on the right one; the rear camera's runs right to left.
     */
    static double along(JSONObject n, int side) {
        JSONObject b = n.optJSONObject("bbox");
        double u = b == null ? 0.5 : b.optDouble("cx", 0.5);
        if (!(u >= 0 && u <= 1)) u = 0.5;
        double t = Math.max(-1.05, Math.min(1.05, (u - 0.5) / 0.231));
        if (side == 2 || side == 3) t = -t;
        return Math.tan(t) * 2 - (side % 2 == 1 ? 0.6 : 0); // the side cameras are 0.6 m ahead of the middle
    }
}
