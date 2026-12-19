package com.overdrive.remote.alive;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.view.View;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.live.PlayerActivity;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import kotlin.Unit;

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

    private void save(final JSONObject x) {
        bg(api -> {
            api.get("/api/communicate/status", 8000); // finds which of the car's addresses answers
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(api.currentBase() + path(x) + "&download=1"));
            for (Map.Entry<String, String> e : api.authHeaders().entrySet()) r.addRequestHeader(e.getKey(), e.getValue());
            String name = x.optString("name").replaceAll("[^A-Za-z0-9._-]", "_");
            r.setTitle(name).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "OverDrive/" + name);
            return ((DownloadManager) c.getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(r);
        }, (id, e) -> { say(e == null ? "Saving to Downloads/OverDrive" : "Couldn't start the download"); return Unit.INSTANCE; });
    }
}
