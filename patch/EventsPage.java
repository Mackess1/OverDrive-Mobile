package com.overdrive.remote.alive;

import android.view.View;

import com.overdrive.remote.MainActivity;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Event recordings: the 360° and front-camera videos of one event together, each opening the recording screen. */
final class EventsPage extends CarPage {
    static final String[][] KINDS = {{"", "Everything"}, {"sentry", "Sentry events"}, {"proximity", "Proximity alerts"}, {"normal", "Drives"}, {"replay", "Clips you save"}};
    private String kind = "";
    private int pages = 1;
    private final List<JSONObject> got = new ArrayList<>();

    EventsPage(MainActivity h) { super(h, "Event recordings"); }

    @Override public void onRefresh() { pages = 1; load(); }

    @Override void load() {
        final int page = pages;
        fetch("/api/recordings?page=" + page + "&pageSize=20&group=event" + (kind.isEmpty() ? "" : "&type=" + kind), d -> {
            if (page == 1) got.clear();
            List<JSONObject> l = list(d.optJSONArray("recordings"));
            got.addAll(l);
            List<View> top = new ArrayList<>();
            top.add(pick("Show", null, KINDS, kind, x -> { kind = x; pages = 1; load(); }));
            part("Recordings", top);
            String day = null;
            List<View> rows = new ArrayList<>();
            for (final JSONObject r : got) {
                String on = r.optString("dateFormatted");
                if (!on.equals(day)) { if (day != null) part(day, rows); day = on; rows = new ArrayList<>(); }
                boolean both = r.optJSONArray("partners") != null && r.optJSONArray("partners").length() > 0;
                String type = r.optString("type"), what = "normal".equals(type) ? Tr.ts("Drive") : "replay".equals(type) ? Tr.ts("Saved clip") : OdSentry.line(r);
                rows.add(row(what, r.optString("timeFormatted") + " · " + r.optString("sizeFormatted") + (both ? " · " + Tr.ts("360° and front camera") : ""), "ic_play",
                    "normal".equals(type) ? Th.BLUE : "replay".equals(type) ? Th.ACCENT : OdSentry.color(r), null, () -> push(new OdClip(c, r))));
            }
            if (day != null) part(day, rows);
            if (got.isEmpty()) note("No recordings of this kind.");
            if (l.size() >= 20) button("Show more", 1, null, () -> { pages = page + 1; load(); });
        });
    }
}
