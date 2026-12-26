package com.overdrive.remote.alive;

import android.view.View;

import com.overdrive.remote.MainActivity;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Lets Muse, or another AI agent, connect to the car: the two switches, its tokens and what it did. */
final class MusePage extends CarPage {
    static final String ROOT = "/api/mcp/";
    static final String[][] SCOPE = {{"read", "Read only"}, {"control", "Read and control"}},
        DAYS = {{"30", "30 days"}, {"7", "7 days"}, {"90", "90 days"}, {"365", "1 year"}, {"0", "Never"}};

    MusePage(MainActivity h) { super(h, "Muse"); }

    @Override void load() {
        fetch(a -> {
            final JSONObject s = a[0], link = s.optJSONObject("endpoint");
            final String url = link == null || link.isNull("url") ? "" : link.optString("url");
            List<View> rows = new ArrayList<>();
            rows.add(sw("Allow Muse to connect", "Off turns Muse away at once. Your tokens are kept.", s.optBoolean("enabled"), b -> save("enabled", b)));
            rows.add(sw("Allow vehicle control", "Climate, Sentry, locking and more. Muse can never unlock or open the car.", s.optBoolean("allowControl"), b -> save("allowControl", b)));
            rows.add(row("Car link", url.isEmpty() ? Tr.ts("Muse needs a permanent HTTPS address: a reserved zrok share, a named Cloudflare tunnel or Tailscale.") : url, null, Th.ACCENT, null,
                url.isEmpty() ? () -> push(new ServicesPage(c)) : () -> copy(setup(url, s.optString("guideUrl")))));
            part("Muse", rows);
            if (!url.isEmpty()) note("Tap the link to copy the setup text for Muse.");
            if (s.optBoolean("lockOn")) note("Your Face ID / fingerprint lock is on. Turning these on or making a token needs it, so do that on the car's web page.");

            rows = new ArrayList<>();
            for (final JSONObject t : list(s.optJSONArray("tokens"))) {
                long end = t.optLong("expiresSec"), used = t.optLong("lastUsedSec");
                String label = t.optString("label");
                rows.add(row(label.isEmpty() ? "Muse" : label, Tr.ts(nameOf(SCOPE, t.optString("scope"))) + " · " + (end == 0 ? Tr.ts("Never expires") : Tr.ts("Expires") + " " + day(end))
                    + "\n" + (used == 0 ? Tr.ts("Not used yet") : Tr.ts("Last used") + " " + day(used)), "ux_key", () -> token(t)));
            }
            if (rows.size() < s.optInt("maxTokens", 1)) rows.add(row("New token", null, "ux_add", this::create));
            part("Tokens", rows);

            rows = new ArrayList<>();
            for (JSONObject e : list(a[1] == null ? null : a[1].optJSONArray("entries"))) {
                String tool = e.isNull("tool") ? e.optString("m") : e.optString("tool");
                rows.add(row(Tr.ts(OdKit.human(tool)), date(e.optLong("t")) + (e.isNull("label") ? "" : " · " + e.optString("label")) + (e.optBoolean("ok") ? "" : " · " + Tr.ts("Refused or failed")), null, Th.ACCENT, null, null));
            }
            part("What it did", rows);
        }, ROOT + "status", "~" + ROOT + "audit?limit=20");
    }

    private static String day(long sec) { return java.text.DateFormat.getDateInstance().format(new java.util.Date(sec * 1000)); }

    private void save(String key, boolean on) { send(ROOT + "settings", o(key, on), j -> load()); }

    private void token(final JSONObject t) {
        final boolean control = "control".equals(t.optString("scope"));
        choose(t.optString("label", "Muse"), new String[][]{{"scope", control ? "Make it read only" : "Let it control the car"}, {"revoke", "Revoke"}}, "", w -> {
            if ("scope".equals(w)) send(ROOT + "tokens/scope", o("id", t.optString("id"), "scope", control ? "read" : "control"), j -> load());
            else ask("Revoke this token?", "Whatever uses it is signed out at once.", "Revoke", true, () -> send(ROOT + "tokens/revoke", o("id", t.optString("id")), j -> load()));
        });
    }

    private void create() {
        form("New token", null, new String[][]{{"Name", "Muse", ""}}, "Next", v -> choose("What may it do?", SCOPE, "", scope -> choose("Expires", DAYS, "", days ->
            send(ROOT + "tokens", o("label", v[0].trim(), "scope", scope, "expiresInDays", Integer.parseInt(days)), j -> {
                final String secret = j.optString("token");
                Tr.show(new android.app.AlertDialog.Builder(c, THEME).setTitle("Copy the token now").setMessage(Tr.ts("It is shown only once. Paste it in Muse's secure entry page, never in a chat.") + "\n\n" + secret)
                    .setPositiveButton("Copy", (d, i) -> { SafeKeepPage.copySecret(c, secret); say("Copied"); }).setNegativeButton("Close", null).setCancelable(false));
                load();
            }))));
    }

    private void copy(String s) {
        c.getSystemService(android.content.ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText("Muse", s));
        say("Copied");
    }

    /** The same setup text as OverDrive's own page. It is for the agent, so it stays in English. */
    static String setup(String url, String guide) {
        String host = url.replaceFirst("^https?://", "").replaceFirst("/.*$", "");
        return "Connect my OverDrive car to Muse.\n- My car's stable hostname is: " + host + "\n- MCP endpoint: https://" + host + "/mcp (stateless JSON over POST, no SSE, no sessions)\n"
            + "- Auth: Bearer token. I'll paste it in your secure entry page — never ask me to put it in chat.\n- First read the guide at " + guide + " and save it as your connector doc for this car.\n"
            + "- Verify with get_health. If a reply lacks the X-OverDrive: 1 header (for example an HTML 502), the car is offline or asleep — tell me that, don't retry in a loop.\n"
            + "- Read-only tools are always available. Control tools only work if I enabled \"Allow vehicle control\" for Muse in the car and my token has the control scope; if a control call is refused, tell me why instead of retrying.";
    }
}
