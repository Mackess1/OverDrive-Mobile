package com.overdrive.remote.alive;

import android.app.AlertDialog;
import android.net.Uri;
import android.view.View;

import com.overdrive.remote.MainActivity;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import kotlin.Unit;

/** SafeKeep: backs clips, trips and settings up from the car to your own storage. */
final class SafeKeepPage extends CarPage {
    /** id, name, what it is, default rule */
    static final String[][] LANES = {
        {"evidence", "Events & saved clips", "Sentry events, proximity alerts and clips you save", "wifi_any"},
        {"archive", "Dashcam recordings", "Everything you drive, about 1.3 GB an hour. Best for a NAS on home Wi-Fi", "wifi_home"},
        {"trips", "Trip history", "Trip summaries and GPS tracks", "wifi_any"},
        {"tripExports", "Trip GPX files", "A track per trip that opens in any maps app", "wifi_any"},
        {"settings", "Settings backup", "Your OverDrive settings, without passwords or keys", "wifi_any"}};
    static final String[][] RULES = {{"wifi_any", "Any Wi-Fi"}, {"wifi_home", "Home Wi-Fi, parked"}, {"wifi_or_mobile", "Wi-Fi + mobile data"},
        {"home_charging", "Home, while charging"}, {"home_night", "Home, overnight"}, {"manual", "Only when I ask"}, {"custom", "Custom…"}};
    static final String[][] TYPES = {{"gdrive", "Google Drive"}, {"onedrive", "OneDrive"}, {"dropbox", "Dropbox"}, {"nextcloud", "Nextcloud"},
        {"webdav", "WebDAV"}, {"smb", "Network folder (SMB)"}, {"sftp", "SFTP"}, {"s3", "S3 storage"}};
    static final String[][] BACKFILL = {{"0", "None"}, {"1", "1 day"}, {"7", "7 days"}, {"30", "30 days"}};
    static final String[][] PAUSE = {{"60", "Pause for 1 hour"}, {"480", "Pause for 8 hours"}, {"1440", "Pause for 24 hours"}, {"0", "Pause until resumed"}};
    static final String[][] WHY = {{"offline", "No internet connection"}, {"waiting_wifi", "Waiting for Wi-Fi"}, {"waiting_home_wifi", "Waiting for home Wi-Fi"},
        {"waiting_lan", "Waiting for home Wi-Fi"}, {"hotspot_is_mobile", "On a phone hotspot, which counts as mobile data"}, {"waiting_parked", "Waiting until the car is parked"},
        {"waiting_driving", "Waiting until the car is driving"}, {"waiting_charging", "Waiting for charging"}, {"outside_window", "Outside the upload time window"},
        {"manual_only", "Uploads only when you ask"}, {"conditions_not_met", "Waiting for your custom conditions"}, {"clock_not_set", "Waiting for the car clock to be set"},
        {"low_12v", "Paused to protect the 12 V battery"}, {"parked_time_cap", "Parked upload time used up for this stop"}, {"too_hot", "Paused: the head unit is hot"},
        {"recorder_busy", "Paused: the recorder needs the card"}, {"event_recording", "Paused while an event is recording"}, {"live_view", "Paused while live view is open"},
        {"mobile_cap", "Monthly mobile data allowance used"}, {"paused_by_user", "Paused by you"}, {"backoff", "Retrying shortly"}, {"rate_limited", "The storage asked to slow down"},
        {"needs_auth", "Sign-in expired. Reconnect the storage"}, {"dest_needs_auth", "Sign-in expired. Reconnect the storage"}, {"auth_expired", "Sign-in expired. Reconnect the storage"},
        {"quota_full", "Storage is full"}, {"dest_quota_full", "Storage is full"}, {"network", "Could not reach the storage"}, {"timeout", "The storage did not answer in time"},
        {"permanent", "The storage refused the test file"}, {"clock_skew", "The car clock is wrong, so the storage refused"}, {"destination_unavailable", "Storage settings need attention"},
        {"oauth_app_missing", "No sign-in app is set up for this provider"}, {"access_denied", "Access was declined"}, {"link_in_progress", "Sign-in is already in progress"},
        {"link_expired", "This sign-in has expired. Start again"}, {"code_required", "Paste the code first"}, {"server_url_required", "Enter your server address"}};

    private JSONObject cfg = new JSONObject(), status = new JSONObject(), apps = new JSONObject();
    private int linkRun;

    SafeKeepPage(MainActivity h) { super(h, "SafeKeep"); }

    private static String err(JSONObject j) {
        if (j == null) return "Couldn't reach the car";
        String code = j.optString("error"), n = nameOf(WHY, code);
        if (!n.equals(code)) return n;
        return code.startsWith("provider_error:") ? code.substring(15) : why(o("message", j.optString("message", code)));
    }

    @Override void load() {
        fetch(a -> {
            status = a[0];
            cfg = a[1].optJSONObject("config") == null ? new JSONObject() : a[1].getJSONObject("config");
            apps = a[1].optJSONObject("oauthApps") == null ? new JSONObject() : a[1].getJSONObject("oauthApps");
            final boolean on = status.optBoolean("enabled");
            List<View> rows = new ArrayList<>();
            rows.add(sw("SafeKeep", "Copies clips and trips from the car to your own storage", on, x -> send("/api/safekeep/enable", o("enabled", x), j -> load())));
            part("Backup", rows);
            if (on) overview();
            storage(on);
            if (on) { lanes(); limits(); more(); }
        }, "/api/safekeep/status", "/api/safekeep/config");
    }

    // ------------------------------------------------------------ now

    private void overview() {
        List<View> rows = new ArrayList<>();
        String st = status.optString("state"), why = status.isNull("reason") ? "" : status.optString("reason");
        rows.add(row("uploading".equals(st) ? "Uploading" : "paused".equals(st) ? "Paused" : "waiting".equals(st) ? "Waiting" : "Up to date",
            !why.isEmpty() ? nameOf(WHY, why) : status.optLong("lastOkAt") > 0 ? Tr.ts("Last upload") + " " + date(status.optLong("lastOkAt")) : null, "ux_cloud", "waiting".equals(st) || "paused".equals(st) ? WARN : Th.ACCENT, null, null));
        for (JSONObject x : list(status.optJSONArray("current"))) {
            long size = x.optLong("size"), sent = x.optLong("sent");
            rows.add(row(x.optString("name"), bytes(sent) + " / " + bytes(size), "ux_storage", Th.ACCENT, size > 0 ? Math.min(100, sent * 100 / size) + "%" : null, null));
        }
        JSONObject b = status.optJSONObject("backlog");
        if (b != null) for (String[] l : LANES) {
            JSONObject x = b.optJSONObject(l[0]);
            if (x == null || x.optInt("count") + x.optInt("failed") == 0) continue;
            rows.add(row(l[1], x.optInt("count") + " " + Tr.ts("waiting") + " · " + bytes(x.optDouble("bytes", 0)), null, x.optInt("failed") > 0 ? WARN : Th.ACCENT,
                x.optInt("failed") > 0 ? x.optInt("failed") + " " + Tr.ts("failed") : null, null));
        }
        JSONObject m = status.optJSONObject("mobile");
        if (m != null) rows.add(info("Mobile data used", bytes(m.optDouble("usedBytes", 0)) + " / " + m.optInt("capMb") + " MB"));
        rows.add(row("Upload list", "Waiting, failed and saved", "ux_list", this::queue));
        part("Now", rows);
        if (status.optBoolean("paused")) button("Resume", 0, "ic_play", () -> send("/api/safekeep/resume", new JSONObject(), j -> load()));
        else {
            button("Upload now", 0, "ux_cloud", () -> send("/api/safekeep/run", new JSONObject(), j -> { say("Checking for uploads now"); load(); }));
            button("Pause", 1, "ic_stop", () -> choose("Pause", PAUSE, "", x -> send("/api/safekeep/pause", o("minutes", Integer.parseInt(x)), j -> load())));
        }
    }

    private void queue() {
        choose("Upload list", new String[][]{{"", "Waiting"}, {"FAILED", "Failed"}, {"DONE", "Saved"}}, "-", s -> push(new Queue(c, s)));
    }

    static final class Queue extends CarPage {
        private final String state;
        Queue(MainActivity h, String state) { super(h, state.isEmpty() ? "Waiting" : "FAILED".equals(state) ? "Failed" : "Saved"); this.state = state; }
        @Override void load() {
            fetch("/api/safekeep/queue?limit=100&state=" + state, d -> {
                List<View> rows = new ArrayList<>();
                for (final JSONObject x : list(d.optJSONArray("items"))) {
                    String e = x.optString("error");
                    rows.add(row(x.optString("name"), Tr.ts(nameOf(LANES, x.optString("lane"))) + " · " + bytes(x.optDouble("size", 0)) + (e.isEmpty() ? "" : " · " + e), null,
                        "DONE".equals(state) ? null : () -> choose(x.optString("name"), new String[][]{{"retry", "Try again now"}, {"skip", "Don't upload this"}}, "", w ->
                            send("/api/safekeep/queue/" + w, o("id", x.optLong("id")), j -> load()))));
                }
                if (rows.isEmpty()) note("Nothing here.");
                part("Files", rows);
                if ("FAILED".equals(state) && !rows.isEmpty()) button("Try them all again", 0, "ic_refresh", () -> send("/api/safekeep/queue/retry", o("all", true), j -> load()));
            });
        }
    }

    // ------------------------------------------------------------ storage

    private List<JSONObject> dests() { return list(cfg.optJSONArray("destinations")); }

    private void storage(boolean on) {
        List<View> rows = new ArrayList<>();
        for (final JSONObject d : dests()) {
            final String id = d.optString("id");
            JSONObject s = new JSONObject();
            for (JSONObject x : list(status.optJSONArray("destinations"))) if (id.equals(x.optString("id"))) s = x;
            JSONObject q = s.optJSONObject("quota");
            String st = s.optString("state");
            boolean bad = "needs_auth".equals(st) || "quota_full".equals(st) || "error".equals(st);
            String sub = bad ? nameOf(WHY, st) : Tr.ts(nameOf(TYPES, d.optString("type"))) + (q == null ? "" : " · " + bytes(q.optDouble("used", 0)) + " / " + bytes(q.optDouble("total", 0)));
            rows.add(row(d.optString("name", id), sub, "ux_storage", bad ? WARN : Th.ACCENT, d.optBoolean("enabled", true) ? null : Tr.ts("Off"), () -> dest(d)));
        }
        if (on) rows.add(row("Connect storage", "Google Drive, OneDrive, Dropbox, a NAS and more", "ux_add", () -> choose("Connect storage", TYPES, "", t -> connect(t, null))));
        part("Storage", rows);
        if (!on) note("Turn SafeKeep on to connect storage.");
    }

    static final String[][] LAYOUT = {{"human", "Folders by date"}, {"flat", "Three folders, no dates (OverDrive 73.5 or newer)"}, {"machine", "Compact, for storage rules"}};

    /** Copies a secret without Android showing it in the clipboard preview. */
    static void copySecret(android.content.Context c, String secret) {
        android.content.ClipData d = android.content.ClipData.newPlainText("key", secret);
        android.os.PersistableBundle x = new android.os.PersistableBundle();
        x.putBoolean("android.content.extra.IS_SENSITIVE", true);
        d.getDescription().setExtras(x);
        c.getSystemService(android.content.ClipboardManager.class).setPrimaryClip(d);
    }

    private static boolean oauth(String t) { return "gdrive".equals(t) || "onedrive".equals(t) || "dropbox".equals(t); }

    private void dest(final JSONObject d) {
        final String id = d.optString("id"), type = d.optString("type");
        JSONObject p = d.optJSONObject("params");
        final boolean nc = p != null && "nextcloud".equals(p.optString("mode"));
        final boolean en = d.optBoolean("enabled", true);
        List<String[]> l = new ArrayList<>();
        l.add(new String[]{"test", "Test the connection"});
        l.add(oauth(type) || nc ? new String[]{"relink", "Sign in again"} : new String[]{"edit", "Edit connection"});
        l.add(new String[]{"name", "Rename"});
        JSONObject en0 = d.optJSONObject("encryption");
        final boolean locked = en0 != null && "age".equals(en0.optString("mode")) && en0.optJSONArray("recipients") != null && en0.optJSONArray("recipients").length() > 0;
        l.add(new String[]{"encrypt", locked ? "Encryption is on" : "Encrypt backups"});
        final boolean only = d.optBoolean("videosOnly");
        l.add(new String[]{"videos", only ? "Send photos and event details too" : "Send only the videos"});
        l.add(new String[]{"layout", "Folder layout"});
        l.add(new String[]{"on", en ? "Turn off" : "Turn on"});
        l.add(new String[]{"remove", "Remove"});
        choose(d.optString("name", id), l.toArray(new String[0][]), "", w -> {
            switch (w) {
                case "test": test(id); break;
                case "relink": connect(nc ? "nextcloud" : type, d); break;
                case "edit": connect(type, d); break;
                case "name": form("Rename", null, new String[][]{{"Name", d.optString("name"), ""}}, "Save", v -> {
                    if (!v[0].trim().isEmpty()) send("/api/safekeep/dest/update", o("id", id, "name", v[0].trim()), j -> load()); }); break;
                case "encrypt": encrypt(id, locked); break;
                case "videos": send("/api/safekeep/dest/update", o("id", id, "videosOnly", !only), j -> get("/api/safekeep/config", (cf, e) -> {
                    // an older OverDrive answers "success" without keeping it
                    for (JSONObject x : list(cf == null ? null : (cf.has("config") ? cf.optJSONObject("config") : cf).optJSONArray("destinations")))
                        if (id.equals(x.optString("id"))) say(x.optBoolean("videosOnly") == only ? "Update OverDrive in the car to use this" : only ? "New uploads include photos and event details" : "New uploads send only the videos");
                    load();
                    return Unit.INSTANCE;
                })); break;
                case "layout": choose("Folder layout", LAYOUT, d.optString("layout", "s3".equals(type) ? "machine" : "human"), x -> send("/api/safekeep/dest/update", o("id", id, "layout", x), j -> load())); break;
                case "on": send("/api/safekeep/dest/update", o("id", id, "enabled", !en), j -> load()); break;
                default: ask("Remove this storage?", "Uploads to it stop. Files already there stay where they are.", "Remove", true, () -> send("/api/safekeep/dest/remove", o("id", id), j -> load()));
            }
        });
    }

    // ---- encrypted backups: the car keeps only the public key, so the secret one has to be saved by you

    private void encrypt(final String id, boolean on) {
        choose("Encrypt backups", on ? new String[][]{{"new", "Make a new key"}, {"own", "Use my own public key"}, {"off", "Turn encryption off"}}
            : new String[][]{{"new", "Make a new key"}, {"own", "Use my own public key"}}, "", w -> {
            if ("off".equals(w)) ask("Turn encryption off?", "New backups to this storage can be opened by anyone who can reach it. Older ones still need your secret key.", "Turn encryption off", true,
                () -> send("/api/safekeep/dest/update", o("id", id, "encryption", o("mode", "off")), j -> load()));
            else if ("own".equals(w)) form("Use my own public key", "Keep the matching secret key safe. Without it, encrypted backups can never be opened.", new String[][]{{"Public key (age1…)", "", ""}}, "Save", v -> {
                if (v[0].trim().startsWith("age1")) lock(id, v[0].trim()); else say("A public key starts with age1"); });
            else call("/api/safekeep/keys/generate", new JSONObject(), r -> { if (r.optBoolean("success")) kit(id, r.optString("identity"), r.optString("recipient")); else say(err(r)); });
        });
    }

    private void lock(String id, String key) {
        send("/api/safekeep/dest/update", o("id", id, "encryption", o("mode", "age", "recipients", new JSONArray().put(key))), j -> { say("New backups to this storage are encrypted"); load(); });
    }

    /** The secret key is shown once. Neither the car nor this app keeps it, so encryption only starts once it is said to be saved. */
    private void kit(final String id, final String secret, final String key) {
        android.widget.LinearLayout box = new android.widget.LinearLayout(c);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(10), dp(22), dp(6));
        box.addView(com.overdrive.remote.ux.KitKt.text(c, "This is your secret key. It is shown once and kept nowhere. Without it, encrypted backups can never be opened. Save it in a password manager or print it.", 13.5f, Th.SUB, 0));
        android.widget.TextView t = com.overdrive.remote.ux.KitKt.text(c, secret, 13.5f, Th.TEXT, 0);
        t.setTypeface(android.graphics.Typeface.MONOSPACE);
        t.setPadding(0, dp(14), 0, dp(14));
        box.addView(t);
        box.addView(OdKit.pair(c, OdKit.button(c, "Copy", false, v -> copySecret(c, secret)), OdKit.button(c, "Save as a file", false, v -> OdKit.share(c, "overdrive-safekeep-key.txt", "text/plain", s ->
            s.write(("# OverDrive SafeKeep recovery key. Keep this private.\n# public key: " + key + "\n" + secret + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8))))));
        final android.widget.CheckBox saved = new android.widget.CheckBox(c);
        saved.setText(Tr.ts("I have saved my secret key"));
        saved.setTextColor(Th.TEXT);
        saved.setMinHeight(dp(48));
        box.addView(saved);
        final AlertDialog a = Tr.show(new AlertDialog.Builder(c, THEME).setTitle("Your secret key").setView(box).setCancelable(false).setNegativeButton("Cancel", null).setPositiveButton("Encrypt backups", null));
        View yes = a.getButton(AlertDialog.BUTTON_POSITIVE);
        if (yes != null) yes.setOnClickListener(v -> { if (!saved.isChecked()) { say("Save the key first, then tick the box"); return; } a.dismiss(); lock(id, key); });
    }

    /** Posts and always hands back the answer, refused or not (null when the car didn't answer). */
    private void call(String path, JSONObject b, final J done) {
        post(path, b, 60000, (ok, m, j) -> {
            try { done.on(j == null ? o("success", false, "message", m) : j); } catch (JSONException e) { load(); }
            return Unit.INSTANCE;
        });
    }

    private void test(final String id) {
        say("Writing a small test file…");
        call("/api/safekeep/dest/test", o("id", id), r -> {
            JSONObject d = new JSONObject(), x = r.optJSONObject("result");
            for (JSONObject y : dests()) if (id.equals(y.optString("id"))) d = y;
            if (r.optBoolean("success") && x != null && x.has("hostKey") && !x.optBoolean("hostKeyPinned")) {
                ask(x.optBoolean("hostKeyChanged") ? "The server's key has changed" : "Trust this server?",
                    Tr.ts(x.optBoolean("hostKeyChanged") ? "This is expected only if the server was reinstalled. Trust it only if the key matches your server:" : "Trust it only if this key matches your server:") + "\n\n" + x.optString("hostKey"),
                    "Trust", x.optBoolean("hostKeyChanged"), () -> send("/api/safekeep/dest/update", o("id", id, "params", o("hostKeySha256", x.optString("hostKey"), "hostKeyBlob", x.optString("hostKeyBlob"))), j -> test(id)));
                return;
            }
            JSONObject p = d.optJSONObject("params");
            String url = p == null ? "" : p.optString("url", p.optString("endpoint"));
            if (!r.optBoolean("success") && !url.isEmpty() && r.optString("message").matches("(?is).*(SSLHandshake|Trust anchor|CertPath|certificate|PKIX|hostname).*")) { certificate(id, url, d.optString("proxyMode", "auto")); return; }
            say(r.optBoolean("success") ? "Works. A test file was written and removed." : err(r));
            load();
        });
    }

    private void certificate(final String id, String url, String proxy) {
        call("/api/safekeep/dest/cert", o("url", url, "proxyMode", proxy), k -> {
            if (!k.optBoolean("success")) { say(err(k)); return; }
            ask("Trust this certificate?", Tr.ts("The car doesn't know this server's certificate, which is common for a home NAS. Trust it only if the fingerprint matches your server:")
                + "\n\n" + k.optString("subject") + "\nSHA-256 " + k.optString("sha256"), "Trust", false,
                () -> send("/api/safekeep/dest/update", o("id", id, "params", o("certSha256", k.optString("sha256"))), j -> test(id)));
        });
    }

    /** New storage, or old: the one being changed. */
    private void connect(final String type, final JSONObject old) {
        JSONObject p = old == null || old.optJSONObject("params") == null ? new JSONObject() : old.optJSONObject("params");
        String user = old == null ? "" : old.optString("username", p.optString("username")), name = nameOf(TYPES, type);
        String msg = old == null ? null : "Enter the sign-in details again. The connection is tested before it is saved.";
        final String relink = old == null ? null : old.optString("id");
        switch (type) {
            case "gdrive": case "onedrive": case "dropbox": {
                final boolean need = relink == null && !apps.optBoolean(type);
                if (!need) { JSONObject x = o("proxyMode", "auto"); if (relink != null) put(x, "relinkId", relink); link(type, x); return; }
                boolean g = "gdrive".equals(type);
                form(name, "This OverDrive build has no sign-in app for this provider, so it needs your own.", g ? new String[][]{{"Client ID", "", ""}, {"Client secret", "", "secret"}}
                    : new String[][]{{"dropbox".equals(type) ? "App key" : "Client ID", "", ""}}, "Continue", v -> {
                    if (v[0].trim().isEmpty()) { say("Enter a client ID"); return; }
                    link(type, o("proxyMode", "auto", "app", o("clientId", v[0].trim(), "clientSecret", v.length > 1 ? v[1].trim() : "")));
                });
                return;
            }
            case "nextcloud":
                form(name, null, new String[][]{{"Server address (https://…)", p.optString("url").split("/remote\\.php")[0], "url"}}, "Continue", v -> {
                    JSONObject x = o("server", v[0].trim(), "proxyMode", "auto");
                    if (relink != null) put(x, "relinkId", relink);
                    link("nextcloud", x);
                });
                return;
            case "webdav":
                form(name, msg, new String[][]{{"WebDAV address (https://nas:5006/folder)", p.optString("url"), "url"}, {"Username", user, ""}, {"Password or app password", "", "secret"}}, "Save & test", v -> {
                    if (!v[0].trim().matches("(?i)https?://.+")) { say("Enter an address starting with https://"); return; }
                    add(type, old, o("url", v[0].trim(), "username", v[1].trim()), o("username", v[1].trim(), "password", v[2]));
                });
                return;
            case "smb":
                form(name, msg, new String[][]{{"Host (NAS address)", p.optString("host"), ""}, {"Port", String.valueOf(p.optInt("port", 445)), "num"}, {"Share name (e.g. backups)", p.optString("share"), ""},
                    {"Folder within share (optional)", p.optString("rootPath"), ""}, {"Domain or workgroup (optional)", old == null ? "" : old.optString("domain"), ""}, {"Username", user, ""}, {"Password", "", "secret"}}, "Save & test", v -> {
                    int port = port(v[1]);
                    if (v[0].trim().isEmpty() || v[2].trim().isEmpty() || v[5].trim().isEmpty() || port < 0) { say("Enter a host, valid port, share and username"); return; }
                    add(type, old, o("host", v[0].trim(), "port", port, "share", v[2].trim(), "rootPath", v[3].trim()), o("username", v[5].trim(), "domain", v[4].trim(), "password", v[6]));
                });
                return;
            case "sftp":
                form(name, msg, new String[][]{{"Host (NAS address)", p.optString("host"), ""}, {"Port", String.valueOf(p.optInt("port", 22)), "num"}, {"Username", user, ""}, {"Password (or use a key below)", "", "secret"},
                    {"Private key (RSA or ECDSA, optional)", "", "long"}, {"Key passphrase (optional)", "", "secret"}, {"Folder on the server (e.g. /volume1/dashcam)", p.optString("rootPath"), ""}}, "Save & test", v -> {
                    int port = port(v[1]);
                    if (v[0].trim().isEmpty() || port < 0) { say("Enter a host and a valid port"); return; }
                    JSONObject s = o("username", v[2].trim());
                    if (!v[3].isEmpty()) put(s, "password", v[3]);
                    if (!v[4].trim().isEmpty()) { put(s, "privateKey", v[4].trim()); put(s, "passphrase", v[5]); }
                    add(type, old, o("host", v[0].trim(), "port", port, "rootPath", v[6].trim()), s);
                });
                return;
            default:
                form(name, msg == null ? "Works with Cloudflare R2, Backblaze B2, Amazon S3, Wasabi, MinIO and others. Use a key limited to this one bucket." : msg,
                    new String[][]{{"Endpoint URL", p.optString("endpoint"), "url"}, {"Region", p.optString("region", "us-east-1"), ""}, {"Bucket", p.optString("bucket"), ""},
                    {"Folder prefix (optional)", p.optString("prefix"), ""}, {"Access key ID", "", ""}, {"Secret access key", "", "secret"}}, "Save & test", v -> {
                    if (!v[0].trim().matches("(?i)https?://.+") || v[2].trim().isEmpty()) { say("Enter the endpoint URL and bucket"); return; }
                    // Amazon is the one provider that wants the bucket in the host name.
                    boolean aws = v[0].contains("amazonaws.com");
                    add("s3", old, o("endpoint", v[0].trim(), "region", v[1].trim().isEmpty() ? "us-east-1" : v[1].trim(), "bucket", v[2].trim(), "prefix", v[3].trim(), "pathStyle", p.optBoolean("pathStyle", !aws),
                        "writeOnly", p.optBoolean("writeOnly"), "provider", p.optString("provider", aws ? "aws" : "custom")), o("accessKeyId", v[4].trim(), "secretAccessKey", v[5]));
                });
        }
    }

    private static void put(JSONObject j, String k, Object v) { try { j.put(k, v); } catch (JSONException e) { throw new IllegalArgumentException(e); } }
    private static int port(String s) { try { int n = Integer.parseInt(s.trim()); return n > 0 && n < 65536 ? n : -1; } catch (NumberFormatException e) { return -1; } }

    private void add(final String type, final JSONObject old, JSONObject params, JSONObject secrets) {
        JSONObject b = o("type", type, "proxyMode", "smb".equals(type) ? "direct" : old == null ? "auto" : old.optString("proxyMode", "auto"), "params", params, "secrets", secrets);
        if (old != null) put(b, "id", old.optString("id"));
        submit(old != null, b);
    }
    private void submit(final boolean edit, final JSONObject b) {
        call(edit ? "/api/safekeep/dest/reconfigure" : "/api/safekeep/dest/add", b, r -> {
            final JSONObject t = r.optJSONObject("trust");
            if (edit && t != null) { // the car asks before it trusts a key or certificate it hasn't seen
                ask(t.optBoolean("changed") ? "The server's key has changed" : "Trust this server?", Tr.ts("Trust it only if this key matches your server:") + "\n\n" + t.optString("subject") + "\n"
                    + t.optString("hostKeySha256", t.optString("certSha256")), "Trust", t.optBoolean("changed"), () -> { put(b, "trust", t); submit(true, b); });
                return;
            }
            if (!r.optBoolean("success")) { say(err(r)); return; }
            if (edit) { say("Saved"); load(); } else test(r.optString("id"));
        });
    }

    // ---- sign-in with a provider: this phone opens the page, the car waits for the approval

    private void link(final String type, JSONObject params) {
        call("/api/safekeep/link/start", o("type", type, "params", params), r -> {
            if (!r.optBoolean("success")) { say(err(r)); return; }
            final String id = r.optString("linkId"), url = r.optString("verifyUrl"), code = r.optString("userCode");
            final int run = ++linkRun;
            if ("paste".equals(r.optString("mode"))) {
                openLink(url);
                form(nameOf(TYPES, type), "Allow SafeKeep in the browser, then paste the code here.", new String[][]{{"Code", "", ""}}, "Connect", v ->
                    call("/api/safekeep/link/finish", o("id", id, "code", v[0].trim()), f -> { if (f.optBoolean("success")) test(f.optString("destId")); else { say(err(f)); cancel(id); } }));
                return;
            }
            final AlertDialog d = Tr.show(new AlertDialog.Builder(c, THEME).setTitle(nameOf(TYPES, type))
                .setMessage(code.isEmpty() ? Tr.ts("Open the sign-in page and approve SafeKeep. This closes by itself when the car is connected.")
                    : Tr.ts("Open the sign-in page and enter this code. This closes by itself when the car is connected.") + "\n\n" + code)
                .setPositiveButton("Open sign-in page", null).setNegativeButton("Cancel", (x, w) -> { linkRun++; cancel(id); }).setCancelable(false));
            View open = d.getButton(AlertDialog.BUTTON_POSITIVE);
            if (open != null) open.setOnClickListener(v -> { // stays open, so the code is there when you come back
                if (!code.isEmpty()) ((android.content.ClipboardManager) c.getSystemService(android.content.Context.CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("code", code));
                openLink(url);
            });
            poll(run, id, d);
        });
    }
    private void cancel(String id) { call("/api/safekeep/link/cancel", o("id", id), j -> load()); }

    private void poll(final int run, final String id, final AlertDialog d) {
        getBody().postDelayed(() -> {
            if (run != linkRun || !getAlive()) { if (d.isShowing()) d.dismiss(); return; }
            get("/api/safekeep/link/status?id=" + Uri.encode(id), (j, e) -> {
                if (run != linkRun) return Unit.INSTANCE;
                String s = j == null ? "pending" : j.optString("state"); // a dropped poll isn't an answer: the code expires by itself
                if ("pending".equals(s)) { poll(run, id, d); return Unit.INSTANCE; }
                d.dismiss();
                if ("done".equals(s)) test(j.optString("destId")); else say("expired".equals(s) ? "The code expired. Try again." : err(j));
                return Unit.INSTANCE;
            });
        }, 3000);
    }

    // ------------------------------------------------------------ what & when

    private void lanes() {
        for (final String[] l : LANES) {
            JSONObject r = null;
            for (JSONObject x : list(cfg.optJSONArray("routes"))) if (l[0].equals(x.optString("lane"))) r = x;
            final JSONObject route = r;
            List<View> rows = new ArrayList<>();
            rows.add(sw("Back this up", l[2], route != null, on -> {
                if (!on) { saveRoute(l[0], null); return; }
                if (dests().isEmpty()) { say("Connect storage first"); load(); return; }
                saveRoute(l[0], o("lane", l[0], "dest", new JSONArray().put(dests().get(0).optString("id")), "rule", o("preset", l[3]), "backfillDays", "evidence".equals(l[0]) ? 7 : 0));
            }));
            if (route != null) {
                final List<String> to = strings(route.optJSONArray("dest"));
                StringBuilder names = new StringBuilder();
                for (JSONObject d : dests()) if (to.contains(d.optString("id"))) names.append(names.length() > 0 ? ", " : "").append(d.optString("name"));
                rows.add(row("Send to", names.toString(), null, () -> sendTo(l[0], route, to)));
                JSONObject rule = route.optJSONObject("rule");
                String preset = rule == null ? l[3] : rule.optString("preset", l[3]);
                final boolean snap = rule != null && rule.optJSONObject("network") != null && "snapshots".equals(rule.optJSONObject("network").optString("mobile"));
                rows.add(row("When", null, null, Th.ACCENT, Tr.ts("custom".equals(preset) ? "Custom" : nameOf(RULES, preset)), () ->
                    choose("When", RULES, preset, x -> { if ("custom".equals(x)) { push(new SafeKeepRule(c, rule, n -> { put(route, "rule", n); saveRoute(l[0], route); })); return; } JSONObject n = o("preset", x); if (snap) put(n, "network", o("mobile", "snapshots")); put(route, "rule", n); saveRoute(l[0], route); })));
                if ("evidence".equals(l[0])) {
                    for (final String[] k : new String[][]{{"includeSentry", "Sentry events"}, {"includeSentryThumbnails", "Sentry event photos"}, {"includeProximity", "Proximity alerts"}, {"includeReplay", "Clips you save"}})
                        rows.add(sw(k[1], null, route.optBoolean(k[0], true), on -> { put(route, k[0], on); saveRoute(l[0], route); }));
                    if (!"custom".equals(preset) && !"manual".equals(preset) && !"wifi_or_mobile".equals(preset))
                        rows.add(sw("Send snapshots over mobile data", "Only the small event files; videos wait", snap, on -> { put(route, "rule", o("preset", preset, "network", o("mobile", on ? "snapshots" : "off"))); saveRoute(l[0], route); }));
                }
                if ("archive".equals(l[0])) rows.add(sw("Include the windscreen camera", null, route.optBoolean("includeOemDashcam", true), on -> { put(route, "includeOemDashcam", on); saveRoute(l[0], route); }));
                if ("evidence".equals(l[0]) || "archive".equals(l[0])) rows.add(pick("Also back up existing clips from the last", null, BACKFILL, String.valueOf(route.optInt("backfillDays")),
                    x -> { put(route, "backfillDays", Integer.parseInt(x)); saveRoute(l[0], route); }));
            }
            part(l[1], rows);
        }
    }

    private void sendTo(final String lane, final JSONObject route, final List<String> to) {
        final List<JSONObject> d = dests();
        String[] n = new String[d.size()];
        final boolean[] on = new boolean[n.length];
        for (int i = 0; i < n.length; i++) { n[i] = d.get(i).optString("name"); on[i] = to.contains(d.get(i).optString("id")); }
        Tr.show(new AlertDialog.Builder(c, THEME).setTitle("Send to").setMultiChoiceItems(n, on, (x, i, v) -> on[i] = v).setNegativeButton("Cancel", null).setPositiveButton("Save", (x, w) -> {
            JSONArray a = new JSONArray();
            for (int i = 0; i < on.length; i++) if (on[i]) a.put(d.get(i).optString("id"));
            if (a.length() == 0) { say("Choose at least one"); return; }
            put(route, "dest", a);
            saveRoute(lane, route);
        }));
    }

    /** The car stores the whole list, so the others are sent back as they came. r null removes the lane. */
    private void saveRoute(String lane, JSONObject r) {
        JSONArray a = new JSONArray();
        for (JSONObject x : list(cfg.optJSONArray("routes"))) if (!lane.equals(x.optString("lane"))) a.put(x);
        if (r != null) a.put(r);
        send("/api/safekeep/config", o("routes", a), j -> load());
    }

    // ------------------------------------------------------------ check, restore, webhooks

    private void more() {
        List<View> rows = new ArrayList<>();
        rows.add(row("Check my rules now", "Shows what would upload right now. Nothing is sent.", "ux_check", () -> call("/api/safekeep/dryrun", new JSONObject(), r -> {
            if (!r.optBoolean("success")) { say(err(r)); return; }
            StringBuilder b = new StringBuilder();
            for (JSONObject x : list(r.optJSONArray("routes")))
                b.append(b.length() > 0 ? "\n\n" : "").append(Tr.ts(nameOf(LANES, x.optString("lane")))).append(Tr.rtl() ? " ← " : " → ").append(x.optString("destName")).append("\n")
                    .append(Tr.ts(x.optBoolean("mediaAllowed") ? "Uploads now" : x.optBoolean("smallAllowed") ? "Snapshots only" : nameOf(WHY, x.optString("reason"))));
            tell("Check my rules now", b.length() == 0 ? "Nothing is set to back up yet." : b.toString());
        })));
        rows.add(row("Back up past trips", null, "ux_route", () -> choose("Back up past trips", new String[][]{{"30", "30 days"}, {"90", "90 days"}, {"365", "1 year"}, {"0", "All"}}, "", x ->
            send("/api/safekeep/backfill/trips", o("days", Integer.parseInt(x)), j -> say("Past trips are being queued")))));
        rows.add(row("Restore trips", "Adds trips from your storage that the car no longer has", "ux_download", () -> from(d -> key(d, k -> {
            say("Downloading trips…");
            call("/api/safekeep/restore/trips", o("dest", d, "identity", k), r -> {
                if (!r.optBoolean("success")) { say(err(r)); return; }
                tell("Restore trips", Tr.ts("Found") + ": " + r.optInt("found") + "\n" + Tr.ts("Added") + ": " + r.optInt("imported") + "\n" + Tr.ts("Failed") + ": " + r.optInt("failed"));
            });
        }))));
        rows.add(row("Restore settings", "Puts back the newest settings backup", "ux_settings", () -> from(this::settings)));
        part("Check & restore", rows);

        rows = new ArrayList<>();
        final JSONArray hooks = cfg.optJSONArray("webhooks") == null ? new JSONArray() : cfg.optJSONArray("webhooks");
        for (final JSONObject h : list(hooks)) {
            String ev = String.valueOf(h.optJSONArray("events"));
            rows.add(row(h.optString("url"), Tr.ts(!ev.contains("evidence.saved") ? "Trip finished" : ev.contains("trip.finished") ? "Trip finished and clip saved" : "Clip saved"), "ux_link", () ->
                ask("Remove this webhook?", h.optString("url"), "Remove", true, () -> {
                    JSONArray a = new JSONArray();
                    for (JSONObject x : list(hooks)) if (x != h) a.put(x);
                    send("/api/safekeep/config", o("webhooks", a), j -> load());
                })));
        }
        rows.add(row("Add a webhook", "Sends a JSON message when a trip ends or a clip is saved", "ux_add", () ->
            choose("Send a message when", new String[][]{{"trip.finished evidence.saved", "Trip finished and clip saved"}, {"trip.finished", "Trip finished"}, {"evidence.saved", "Clip saved"}}, "", ev ->
                form("Add a webhook", null, new String[][]{{"Address (https://…)", "", "url"}, {"Signing secret (optional)", "", "secret"}}, "Add", v -> {
                    if (!v[0].trim().matches("(?i)https?://.+")) { say("Enter an address starting with https://"); return; }
                    JSONObject h = o("url", v[0].trim(), "events", new JSONArray(java.util.Arrays.asList(ev.split(" "))));
                    if (!v[1].isEmpty()) put(h, "secret", v[1]);
                    JSONArray a = new JSONArray();
                    for (JSONObject x : list(hooks)) a.put(x);
                    send("/api/safekeep/config", o("webhooks", a.put(h)), j -> load());
                }))));
        part("Webhooks", rows);
    }

    private void tell(String t, String msg) { Tr.show(new AlertDialog.Builder(c, THEME).setTitle(t).setMessage(msg).setPositiveButton("OK", null)); }

    /** Picks the storage to restore from. Write-only storage can't be read back. */
    private void from(S s) {
        List<String[]> l = new ArrayList<>();
        for (JSONObject d : dests()) if (d.optJSONObject("params") == null || !d.optJSONObject("params").optBoolean("writeOnly")) l.add(new String[]{d.optString("id"), d.optString("name")});
        if (l.isEmpty()) say("Connect storage first"); else if (l.size() == 1) s.on(l.get(0)[0]); else choose("Restore from", l.toArray(new String[0][]), "", s);
    }
    /** Asks for the secret key only when this storage is encrypted. */
    private void key(String dest, final S s) {
        for (JSONObject d : dests()) if (dest.equals(d.optString("id")) && d.optJSONObject("encryption") != null) {
            form("Secret key", "Only encrypted backups need this. Leave it empty if yours aren't.", new String[][]{{"Secret key", "", "secret"}}, "Continue", v -> s.on(v[0].trim()));
            return;
        }
        s.on("");
    }
    private void settings(final String dest) {
        call("/api/safekeep/restore/list", o("dest", dest, "what", "settings"), l -> {
            if (!l.optBoolean("success")) { say(err(l)); return; }
            final List<JSONObject> f = list(l.optJSONArray("files"));
            if (f.isEmpty()) { say("No settings backups found there."); return; }
            key(dest, k -> {
                final JSONObject b = o("dest", dest, "ref", f.get(0).optString("ref"), "name", f.get(0).optString("name"), "identity", k, "apply", false);
                call("/api/safekeep/restore/settings", b, p -> { // the car checks the file first and changes nothing
                    if (!p.optBoolean("success")) { say(err(p)); return; }
                    StringBuilder w = new StringBuilder();
                    for (String x : strings(p.optJSONArray("warnings"))) w.append("\n").append(x);
                    ask("Replace the car's settings?", Tr.ts("This replaces the car's current OverDrive settings. SafeKeep's own setup and your passwords stay as they are.") + "\n\n" + f.get(0).optString("name") + w, "Restore", true, () -> {
                        put(b, "apply", true);
                        call("/api/safekeep/restore/settings", b, a -> tell("Restore settings", !a.optBoolean("success") ? err(a)
                            : a.optBoolean("restartRequired") ? "Settings restored. Restart OverDrive on the car to finish." : "Settings restored."));
                    });
                });
            });
        });
    }

    // ------------------------------------------------------------ limits

    private void limit(String group, String key, Object v) {
        JSONObject g = cfg.optJSONObject(group);
        if (g == null) g = new JSONObject();
        put(g, key, v);
        send("/api/safekeep/config", o(group, g), j -> load());
    }
    private View number(String key, String t, String sub, double def, String unit, double min, double max, final boolean whole) {
        JSONObject l = cfg.optJSONObject("limits");
        return num(t, sub, l == null ? def : l.optDouble(key, def), unit, min, max, s -> { double n = Double.parseDouble(s); limit("limits", key, whole ? (Object) (int) Math.round(n) : (Object) n); });
    }

    private void limits() {
        final JSONObject l = cfg.optJSONObject("limits") == null ? new JSONObject() : cfg.optJSONObject("limits"), n = cfg.optJSONObject("notify") == null ? new JSONObject() : cfg.optJSONObject("notify");
        List<View> rows = new ArrayList<>();
        final List<String> home = strings(l.optJSONArray("homeSsids"));
        for (final String s : home) rows.add(row(s, "Home network", "ux_wifi", Th.ACCENT, null, () -> ask("Remove this home network?", s, "Remove", true, () -> {
            List<String> k = new ArrayList<>(home); k.remove(s); limit("limits", "homeSsids", new JSONArray(k)); })));
        rows.add(row("Add a home network", "Used by the Home Wi-Fi rules", "ux_add", () -> {
            JSONObject net = status.optJSONObject("network");
            form("Add a home network", null, new String[][]{{"Wi-Fi name", net != null && "wifi".equals(net.optString("transport")) && !net.optBoolean("phoneHotspot") ? net.optString("ssid") : "", ""}}, "Add", v -> {
                String s = v[0].trim();
                if (!s.isEmpty() && !home.contains(s)) { List<String> k = new ArrayList<>(home); k.add(s); limit("limits", "homeSsids", new JSONArray(k)); }
            });
        }));
        part("Home Wi-Fi", rows);

        rows = new ArrayList<>();
        rows.add(number("mobileCapMb", "Mobile data a month", "0 = no mobile data", 500, "MB", 0, 1000000, true));
        rows.add(number("mobileResetDay", "Allowance starts again on day", null, 1, "", 1, 28, true));
        rows.add(number("drivingMaxMbps", "Speed while driving", "0 = no limit", 2, "Mbps", 0, 1000, false));
        rows.add(number("mobileMaxMbps", "Speed on mobile data", "0 = no limit", 1, "Mbps", 0, 1000, false));
        rows.add(number("wifiMaxMbps", "Speed on Wi-Fi", "0 = no limit", 0, "Mbps", 0, 1000, false));
        rows.add(number("parkedMaxMinutes", "Longest upload while parked", "No limit while charging", 60, "min", 0, 10000, true));
        rows.add(num("Stop when the 12 V battery drops to", null, l.optInt("min12vDeci", 122) / 10.0, "V", 11.8, 13.5, s -> limit("limits", "min12vDeci", (int) Math.round(Double.parseDouble(s) * 10))));
        rows.add(pick("Uploads at once", null, new String[][]{{"1", "1"}, {"2", "2"}}, String.valueOf(l.optInt("maxConcurrent", 2)), x -> limit("limits", "maxConcurrent", Integer.parseInt(x))));
        rows.add(number("pinMaxGb", "Space to hold clips waiting to upload", null, 4, "GB", 0.5, 64, false));
        rows.add(number("lockMaxGb", "Space for locked clips", null, 8, "GB", 0.5, 128, false));
        rows.add(sw("Pause while live view is open", null, l.optBoolean("pauseForLiveView", true), x -> limit("limits", "pauseForLiveView", x)));
        part("Limits", rows);

        rows = new ArrayList<>();
        for (final String[] k : new String[][]{{"needsAuth", "Sign-in expired"}, {"quota", "Storage is full"}, {"mobileCap", "Mobile data used up"}, {"evidenceSaved", "An event was saved"}})
            rows.add(sw(k[1], null, n.optBoolean(k[0], !"evidenceSaved".equals(k[0])), x -> limit("notify", k[0], x)));
        part("Tell me when", rows);
        rows = new ArrayList<>();
        final String car = cfg.optString("vehicleName", "My Car");
        rows.add(row("Folder name for this car", null, null, Th.ACCENT, car, () -> form("Folder name for this car", null, new String[][]{{"Name", car, ""}}, "Save", v -> {
            if (!v[0].trim().isEmpty()) send("/api/safekeep/config", o("vehicleName", v[0].trim()), j -> load()); })));
        part("Name", rows);
    }
}
