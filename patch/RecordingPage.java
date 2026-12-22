package com.overdrive.remote.alive;

import android.view.View;

import com.overdrive.remote.MainActivity;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import kotlin.Unit;

/** Dashcam settings, saved through the same routes as OverDrive's own page so the cameras take them over straight away. */
final class RecordingPage extends CarPage {
    static final String MODE = "/api/recording/mode", QUALITY = "/api/settings/quality", SOUND = "/api/settings/audio-recording",
        OVERLAY = "/api/settings/telemetry-overlay", LAYOUT = "/api/settings/recording-layout", FRONT = "/api/oem-dashcam/config";
    static final String[][] MODES = {{"NONE", "Off"}, {"CONTINUOUS", "Always"}, {"DRIVE_MODE", "While driving"}, {"PROXIMITY_GUARD", "When something comes close"}};
    static final String[][] TIERS = {{"ECONOMY", "Economy"}, {"STANDARD", "Standard"}, {"HIGH", "High"}, {"PREMIUM", "Premium"}, {"MAX", "Maximum"}};
    static final String[][] CODECS = {{"H264", "H.264"}, {"H265", "H.265"}};
    static final String[][] LAYOUTS = {{"standard", "Four cameras in a grid"}, {"dashcam", "Front view on top"}};
    static final String[][] FRONT_MODES = {{"off", "Off"}, {"smart", "With the 360° cameras"}, {"continuous", "Always"}};

    RecordingPage(MainActivity h) { super(h, "Recording"); }

    @Override void load() {
        fetch(a -> {
            JSONObject q = a[0], mode = a[1], sound = a[2], over = a[3], lay = a[4], front = a[5];
            List<View> rows = new ArrayList<>();
            if (mode != null) rows.add(pick("Record", null, MODES, mode.optString("mode"), this::mode));
            rows.add(pick("Quality", null, TIERS, q.optString("recordingQuality"), x -> save(QUALITY, "recordingQuality", x)));
            rows.add(pick("Video format", null, CODECS, q.optString("recordingCodec"), x -> save(QUALITY, "recordingCodec", x)));
            rows.add(num("Frames per second", null, q.optInt("cameraFps", 15), "", 10, 30, x -> save(QUALITY, "cameraFps", (int) Double.parseDouble(x))));
            if (sound != null) rows.add(sw("Record sound", null, sound.optBoolean("enabled"), on -> save(SOUND, "enabled", on)));
            if (lay != null) {
                rows.add(pick("Picture layout", null, LAYOUTS, lay.optString("layout"), x -> send(LAYOUT, o("layout", x, "dashcamUseWindshield", lay.optBoolean("dashcamUseWindshield")), j -> load())));
                if (lay.optBoolean("windshieldAvailable")) rows.add(sw("Use the windscreen camera on top", null, lay.optBoolean("dashcamUseWindshield"),
                    on -> send(LAYOUT, o("layout", lay.optString("layout"), "dashcamUseWindshield", on), j -> load())));
            }
            part("360° cameras", rows);

            if (over != null) part("Speed, gear and time in the picture", Arrays.asList(
                sw("While driving", null, over.optBoolean("panoEnabled"), on -> save(OVERLAY, "panoEnabled", on)),
                sw("Sentry clips", null, over.optBoolean("surveillanceEnabled"), on -> save(OVERLAY, "surveillanceEnabled", on)),
                sw("Front camera", null, over.optBoolean("oemDashcamEnabled"), on -> save(OVERLAY, "oemDashcamEnabled", on))));

            if (front != null) part("Front camera", Arrays.asList(
                pick("While driving", null, FRONT_MODES, front.optString("recordingMode"), x -> save(FRONT, "recordingMode", x)),
                pick("While parked", null, FRONT_MODES, front.optString("surveillanceMode"), x -> save(FRONT, "surveillanceMode", x)),
                pick("Quality", null, TIERS, front.optString("recordingQuality"), x -> save(FRONT, "recordingQuality", x)),
                pick("Video format", null, CODECS, front.optString("codec"), x -> save(FRONT, "codec", x)),
                num("Frames per second", null, front.optInt("fps", 30), "", 10, 60, x -> save(FRONT, "fps", (int) Double.parseDouble(x)))));
            if (front != null && !front.optString("lastStartError").isEmpty()) note(front.optString("lastStartError"));
            button("Storage", 1, "ux_storage", () -> push(com.overdrive.remote.pages.MorePageKt.StoragePage(c)));
        }, QUALITY, "~" + MODE, "~" + SOUND, "~" + OVERLAY, "~" + LAYOUT, "~" + FRONT);
    }

    private void save(String path, String key, Object v) { send(path, o(key, v), j -> load()); }

    /** This route answers "status":"ok" instead of "success". */
    private void mode(String m) {
        post(MODE, o("mode", m), 45000, (good, msg, j) -> {
            if (j == null || !"ok".equals(j.optString("status"))) say(j == null ? msg : why(j));
            load();
            return Unit.INSTANCE;
        });
    }
}
