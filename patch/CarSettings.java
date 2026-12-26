package com.overdrive.remote.alive;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.pages.Act;
import com.overdrive.remote.pages.ConfigPage;
import com.overdrive.remote.pages.Save;
import com.overdrive.remote.pages.Src;
import com.overdrive.remote.ux.Page;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The original settings pages, with each setting read from where OverDrive keeps it. Some asked an address that only takes
 * saves, so they showed an error, and some offered values OverDrive answers "success" to without saving them. Here only
 * what OverDrive saves can be changed; the rest is shown as information.
 */
final class CarSettings {
    private CarSettings() {}

    private static final Set<String> NONE = Collections.emptySet();

    /** The corrected page for one of the original ones, or null. */
    static Page fix(MainActivity m, String title) {
        if (is(title, "Sentry & surveillance")) return new OdSentry(m);
        if (is(title, "Recording")) return new RecordingPage(m);
        if (is(title, "Telegram")) {
            String get = "/api/telegram/status";
            return page(m, "Telegram", "Alerts and remote commands through your Telegram bot.", "ux_send",
                edit("Preferences", get, "/api/telegram/preferences", null, TELEGRAM), show("Bot status", get, null, TELEGRAM));
        }
        if (is(title, "Assistant settings")) {
            String get = "/api/genai/config";
            Set<String> all = new HashSet<>(ASSISTANT);
            all.addAll(INSIGHTS);
            return new ConfigPage(m, "Assistant settings", "AI provider, model and routines used by the assistant.", Arrays.asList(
                edit("Configuration", get, get, null, ASSISTANT),
                edit("Insights", get, "/api/genai/insights/settings", null, INSIGHTS),
                show("Status", "/api/genai/status", null, all)),
                Collections.singletonList(new Act("Test provider", "/api/genai/test", new org.json.JSONObject(), null, 1, "ux_spark", "POST")), "ux_spark", Th.ACCENT);
        }
        if (is(title, "BYD cloud")) return new CloudPage(m);
        if (is(title, "Network & hotspot")) return new HotspotPage(m);
        if (is(title, "A Better Routeplanner")) return page(m, "A Better Routeplanner", "Live telemetry to ABRP for accurate route planning.", "ux_route",
            edit("Settings", "/api/abrp/config", "/api/abrp/config", null, ABRP), show("Status", "/api/abrp/status", null, NONE));
        if (is(title, "Trip settings")) return page(m, "Trip settings", null, "ux_route",
            edit("Trips", "/api/trips/config", "/api/trips/config", null, TRIPS), show("Storage", "/api/trips/storage", null, NONE));
        if (is(title, "Charging settings")) return page(m, "Charging settings", null, "ic_bolt",
            edit("Charging", "/api/charging/config", "/api/charging/config", null, CHARGING));
        if (is(title, "Parking settings")) return parking(m);
        return null;
    }

    /** What Sentry looks for and does. Turning it on or off is on the Sentry page itself. */
    static Page sentry(MainActivity m) {
        String at = "/api/surveillance/config";
        return page(m, "Sentry settings", "Sentry watches the cameras while parked and records anything that comes close.", "ux_shield",
            edit("Sentry settings", at, at, "config", SENTRY), show("Status", "/api/surveillance/status", "status", set("enabled")));
    }

    /** Whether each parking is remembered, and what is kept about it. */
    static Page parking(MainActivity m) {
        String at = "/api/parking/config";
        return page(m, "Parking settings", null, "ux_parking", edit("Parking", at, at, "config", set("enabled", "snapshots", "neighbours", "signage", "retentionDays", "storageCapMb", "endTrigger")));
    }

    private static boolean is(String title, String name) { return name.equals(title) || Tr.ts(name).equals(title); }

    private static Page page(MainActivity m, String title, String about, String icon, Src... parts) {
        return new ConfigPage(m, title, about, Arrays.asList(parts), Collections.<Act>emptyList(), icon, Th.ACCENT);
    }
    private static List<String> inside(String key) { return key == null ? Collections.<String>emptyList() : Collections.singletonList(key); }
    private static Src edit(String title, String get, String save, String key, Set<String> only) {
        return new Src(title, get, new Save.Patch(save, "POST"), inside(key), only, NONE, true);
    }
    private static Src show(String title, String get, String key, Set<String> without) {
        return new Src(title, get, Save.None.INSTANCE, inside(key), null, without, true);
    }
    private static Set<String> set(String... keys) { return new HashSet<>(Arrays.asList(keys)); }

    // What each save route of OverDrive 74.0 reads. Lists and drawn zones are left to OverDrive's own page.
    static final Set<String> TELEGRAM = set("videoUploads", "autoStartAccOff", "criticalAlerts", "connectivityUpdates", "motionText", "tyreAlerts", "loginAlerts", "parkingMessages", "splitLargeVideos");
    static final Set<String> ASSISTANT = set("enabled", "provider", "baseUrl", "model", "maxOutputTokens", "realtimeModel", "realtimeFallbackModel", "realtimeVoice", "routineLearningEnabled", "geminiTextGroundingEnabled");
    static final Set<String> INSIGHTS = set("insightSchedule", "insightHour", "insightMinute", "insightDay", "insightMode", "insightDashboard", "insightNotifications");
    static final Set<String> ABRP = set("token", "enabled", "car_model", "change_only", "min_interval_seconds", "max_interval_seconds", "gate_on_app", "app_package", "app_active_mode", "app_grace_seconds");
    static final Set<String> TRIPS = set("enabled", "currency", "electricityRate", "tankCapacityL", "fuelPricePerL", "fuelUnit", "distanceUnit");
    static final Set<String> CHARGING = set("enabled", "currency", "electricityRate", "dcRate", "fastSampleSec");
    static final Set<String> SENTRY = set("accOffMode", "aiConfidence", "approachTrigger", "armMode", "bluetoothKeepAlive", "cameraFront", "cameraLeft", "cameraRear", "cameraRight",
        "criticalDwell", "detectAnimal", "detectBike", "detectCar", "detectPerson", "detectionZone", "deterrentAction", "deterrentCooldownSeconds", "deterrentScheduleEnabled",
        "deterrentScheduleStartMin", "deterrentScheduleEndMin", "deterrentTrigger", "deterrentZone", "di5CloudKeepAlive", "di5ParkedKeepAlive", "discardEmptyBrightMotionEvents",
        "discardEmptyMotionAtNight", "environmentPreset", "flashImmunity", "impactDetection", "impactDeterrentAction", "impactSensitivity", "keepUsbPowerOnAccOff", "loiteringTime",
        "lowSocCutoffPercent", "minObjectSize", "mobileDataKeepAlive", "motionHeatmap", "motionSalienceEnabled", "nightMode", "operatingMode", "postParkVigilanceEnabled", "postRecordSeconds",
        "preRecordSeconds", "scheduleEnabled", "screenDeterrentDurationSeconds", "screenDeterrentEnabled", "screenDeterrentMessage", "screenDeterrentTrigger", "screenDeterrentZone",
        "sensitivityLevel", "shadowFilter", "telegramAlerts", "telegramCritical", "telegramNotices", "telegramSendStartPing");
}
