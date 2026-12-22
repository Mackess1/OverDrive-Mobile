package com.overdrive.remote.alive;

import android.content.Intent;
import android.net.Uri;
import android.view.View;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.live.PlayerActivity;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Factory dashcam: the recordings BYD's own camera keeps on the microSD card. */
final class DvrPage extends CarPage {
    private int shown = 60;

    DvrPage(MainActivity h) { super(h, "Factory dashcam"); }

    @Override void load() {
        fetch("/api/factory-dvr", d -> {
            List<JSONObject> v = list(d.optJSONArray("videos"));
            if (!d.optBoolean("found")) { note("No BYD dashcam folder was found. Check the microSD card in the car."); return; }
            if (v.isEmpty()) { note("No BYD dashcam videos were found."); return; }
            List<View> rows = new ArrayList<>();
            for (final JSONObject x : v.subList(0, Math.min(shown, v.size()))) {
                final String name = x.optString("name"), when = date(x.optLong("modified"));
                rows.add(row(name, when + " · " + bytes(x.optDouble("bytes", 0)), "ic_play", () ->
                    choose(name, new String[][]{{"play", "Play"}, {"save", "Save to phone"}}, "", w -> { if ("play".equals(w)) play(x, when); else save(x); })));
            }
            part("Recordings", rows);
            if (v.size() > shown) button("Show more", 1, null, () -> { shown += 60; load(); });
            if (d.optBoolean("limited")) note("The car lists only the newest recordings.");
        });
    }

    private static String path(JSONObject x) { return "/api/factory-dvr/file?id=" + Uri.encode(x.optString("id")); }

    private void play(JSONObject x, String when) {
        ClipPlayer.note(o("videoUrl", path(x), "type", "oemDashcam")); // one camera, so no camera picker
        c.startActivity(new Intent(c, PlayerActivity.class).putExtra("path", path(x)).putExtra("title", x.optString("name") + " · " + when));
    }

    private void save(JSONObject x) { OdKit.save(c, path(x) + "&download=1", x.optString("name")); }
}
