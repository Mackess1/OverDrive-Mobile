package com.overdrive.remote.alive;

import com.overdrive.remote.MainActivity;

import org.json.JSONObject;

import java.util.Arrays;
import java.util.Collections;

/** The car's link to the BYD account. Signing in with a password stays on OverDrive's own page. */
final class CloudPage extends CarPage {
    private static final String ROOT = "/api/bydcloud/";

    CloudPage(MainActivity h) { super(h, "BYD cloud"); }

    @Override void load() {
        fetch(ROOT + "status", j -> {
            JSONObject s = j.getJSONObject("status"), push = s.optJSONObject("cloudPush");
            boolean linked = s.optBoolean("configured"), elsewhere = s.optBoolean("signedOutElsewhere");
            part("Status", Arrays.asList(
                info("BYD account", linked ? s.optString("username") : Tr.ts("Not set up")),
                info("Checked", Tr.ts(s.optBoolean("verified") ? "Yes" : "No")),
                info("Region", s.optString("region"))));
            if (!linked) { note("Sign in to your BYD account on OverDrive's page in the car first."); return; }
            if (elsewhere) note("Another device, such as the BYD app, signed OverDrive out.");
            part("Settings", Collections.singletonList(sw("Fill in missing data from BYD", "Adds what BYD's servers know to what the car reports itself",
                push != null && push.optBoolean("cloudDataMerge"), on -> send(ROOT + "settings", o("cloudDataMerge", on), x -> say("Saved")))));
            button("Test connection", 1, "ux_cloud", () -> send(ROOT + "test", new JSONObject(), x -> { say("The connection works."); load(); }));
            if (elsewhere) button("Sign in again", 1, "ic_refresh", () -> send(ROOT + "signin-again", new JSONObject(), x -> load()));
        });
    }
}
