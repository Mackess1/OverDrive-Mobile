package com.overdrive.remote.alive;

import com.overdrive.remote.MainActivity;

import org.json.JSONObject;

import java.util.List;

/** The last runs of one automation: how each ended, what started it, and each step. */
final class OdRuns extends CarPage {
    static final String[][] STATUS = {{"completed", "Worked"}, {"failed", "Failed"}, {"aborted", "Stopped"}, {"interrupted", "Interrupted"}, {"running", "Running"}, {"deferred", "Waiting"},
        {"conditions_not_met", "Conditions not met"}, {"skipped", "Skipped"}, {"ok", "Done"}, {"pending", "Waiting"}};
    static final String[][] SOURCE = {{"trigger", "By itself"}, {"steering_key", "Steering wheel key"}, {"test", "Run now"}, {"manual", "By hand"}, {"assistant", "Assistant"}, {"agent", "AI agent"}};
    static final String[][] WHY = {{"failed", "The action did not succeed."}, {"not_supported", "This control isn't available on this car right now."}, {"rate_limited", "Another command was still in progress."},
        {"vehicle_unreachable", "Couldn't reach the car."}, {"auth_required", "This needs a connected BYD account."}, {"blocked_driving", "Not allowed while the car is moving."},
        {"not_confirmed", "The car did not confirm the action."}, {"rejected", "The car rejected the command."}, {"refused", "The request was refused."}, {"not_executed", "The action could not be started."},
        {"threw", "The action stopped with an internal error."}, {"timed_out", "The wait timed out, so the remaining actions were skipped."}, {"superseded", "The automation was changed or switched off while it ran."},
        {"service_mode", "Automations are paused in Service Mode."}, {"disabled", "The automation is disabled."}, {"restarted", "OverDrive restarted before the run finished."}};
    private final String id, name;

    OdRuns(MainActivity h, String id, String name) { super(h, "Run history"); this.id = id; this.name = name; }

    @Override void load() {
        fetch("/api/automations/history/" + android.net.Uri.encode(id) + "?limit=20", d -> {
            getBody().addView(OdKit.title(c, name), OdKit.lpTop(c, -1, -2, 8));
            List<JSONObject> runs = list(d.optJSONArray("entries"));
            for (JSONObject e : runs) {
                String st = e.optString("status"), sub = date(e.optLong("at")) + " · " + Tr.ts(nameOf(SOURCE, e.optString("source")));
                int n = e.optInt("count", 1);
                if (n > 1) sub += " · ×" + n;
                sub += why(e, "\n");
                StringBuilder steps = new StringBuilder();
                for (JSONObject s : list(e.optJSONArray("steps")))
                    steps.append("\n").append(Tr.ts(OdKit.human(s.optString("type")))).append(": ").append(Tr.ts(nameOf(STATUS, s.optString("status")))).append(why(s, " · "));
                android.widget.LinearLayout p = OdKit.panel(c, 16); // a row would cut the steps off after three lines
                p.addView(OdKit.num(c, nameOf(STATUS, st), 15, bad(st) ? Th.AMBER : Th.TEXT));
                p.addView(OdKit.body(c, sub + steps, 13, Th.SUB), OdKit.lpTop(c, -1, -2, 5));
                getBody().addView(p, OdKit.lpTop(c, -1, -2, 10));
            }
            if (runs.isEmpty()) note("No runs recorded yet.");
        });
    }

    static boolean bad(String status) { return "failed".equals(status) || "aborted".equals(status) || "interrupted".equals(status); }

    /** The car's own sentence when it sent one, else the reason in words. */
    private static String why(JSONObject e, String before) {
        String m = e.optString("message"), r = e.optString("reason");
        return !m.isEmpty() ? before + m : r.isEmpty() ? "" : before + Tr.ts(nameOf(WHY, r));
    }
}
