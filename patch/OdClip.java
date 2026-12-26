package com.overdrive.remote.alive;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import kotlin.Unit;

/**
 * One recording: what set it off and when it was in view, then play, share, keep, save the cameras
 * as one video, or delete. An event's front-camera video sits next to the 360° one.
 * OverDrive doesn't store where in the picture something was, so nothing is drawn on the video.
 */
final class OdClip extends OdPage {
    static final String[][] CAMS = {{"", "All cameras in one video"}, {"front", "Front"}, {"right", "Right"}, {"rear", "Rear"}, {"left", "Left"}};
    final JSONObject rec;
    final JSONObject front;
    Tape tape;
    LinearLayout seen;
    TextView keep, one;
    boolean kept;

    OdClip(MainActivity h, JSONObject rec) {
        super(h);
        this.rec = rec;
        JSONArray p = rec.optJSONArray("partners");
        front = p == null ? null : p.optJSONObject(0);
    }

    @Override public String getTitle() { return Tr.ts("Recording"); }

    String s(String k) { return rec.isNull(k) ? "" : rec.optString(k); }

    @Override void fill(LinearLayout c) {
        String place = s("place"), size = s("sizeFormatted");
        c.addView(OdKit.title(act, OdSentry.what(rec) + (OdSentry.side(rec).isEmpty() ? "" : ", " + OdSentry.side(rec))));
        c.addView(OdKit.cap(act, s("dateFormatted") + " · " + s("timeFormatted") + (size.isEmpty() ? "" : " · " + size) + (place.isEmpty() ? "" : " · " + place)));
        if (!OdSentry.near(rec).isEmpty()) {
            LinearLayout chips = OdKit.row(act);
            chips.addView(OdKit.tag(act, OdSentry.near(rec), Th.AMBER, OdKit.alpha(Th.AMBER, 0x22)));
            add(chips, 10);
        }
        TextView play = OdKit.button(act, front == null ? "Play" : "Play 360°", true, v -> play(rec));
        add(front == null ? play : OdKit.pair(act, play, OdKit.button(act, "Play front camera", false, v -> play(front))), 16);

        LinearLayout tp = OdKit.panel(act, 16);
        tp.addView(OdKit.num(act, "What was seen, and when", 15, Th.TEXT));
        tape = new Tape(act);
        tp.addView(tape, OdKit.lpTop(act, -1, dp(22), 12));
        seen = OdKit.col(act);
        seen.addView(OdKit.body(act, "Loading…", 14, Th.SUB));
        tp.addView(seen, OdKit.lpTop(act, -1, -2, 8));
        add(tp, 14);

        keep = OdKit.tint(OdKit.button(act, "Keep", false, v -> keep()), Th.AMBER);
        add(OdKit.pair(act, OdKit.button(act, "Download", true, v -> save()), OdKit.button(act, "Share clip", false, v -> share())), 14);
        add(keep, 12);
        add(OdKit.cap(act, "A kept clip isn't deleted when the car makes space. This uses SafeKeep."), 8);
        if (s("id").matches("[a-fA-F0-9]{32}")) {
            one = OdKit.button(act, "Make a video to share", false, v -> CarPage.choose(act, "Which cameras?", CAMS, "", this::one));
            add(one, 12);
            get("/api/recordings/dashcam-view/export", (j, e) -> { job(j == null ? null : j.optJSONObject("job")); return Unit.INSTANCE; });
        }
        add(OdKit.tint(OdKit.button(act, "Delete", false, v -> confirm("Delete this recording?", "It is removed from the car and can't be restored.", "Delete", true, () -> { delete(); return Unit.INSTANCE; })), OdKit.red()), 12);

        String ev = s("eventUrl");
        if (ev.isEmpty()) show(null); else OdKit.get(act, ev, 15000, this::show);
        post("/api/safekeep/clips", CarPage.o("files", names()), 10000, (ok, m, j) -> {
            JSONObject st = j == null ? null : j.optJSONObject("states");
            st = st == null ? null : st.optJSONObject(s("filename"));
            kept(st != null && st.optBoolean("locked"));
            return Unit.INSTANCE;
        });
    }

    JSONArray names() {
        JSONArray a = new JSONArray().put(s("filename"));
        if (front != null) a.put(front.optString("filename"));
        return a;
    }

    void play(JSONObject x) {
        ClipPlayer.note(x);
        act.startActivity(new Intent(act, com.overdrive.remote.live.PlayerActivity.class)
            .putExtra("path", x.optString("videoUrl")).putExtra("title", OdSentry.what(rec) + " · " + s("timeFormatted")));
    }

    /** The clip, and the front camera's video when the event has one. */
    void save() {
        if (s("videoUrl").isEmpty()) { say("This clip has no video yet"); return; }
        OdKit.save(act, s("videoUrl"), s("filename"));
        if (front != null && !front.optString("videoUrl").isEmpty()) OdKit.save(act, front.optString("videoUrl"), front.optString("filename"));
    }

    void share() {
        final String url = s("videoUrl");
        if (url.isEmpty()) { say("This clip has no video yet"); return; }
        OdKit.share(act, s("filename").replaceAll("[^A-Za-z0-9._-]", "_"), "video/mp4", o -> OdKit.download(act, url, o));
    }

    void kept(boolean on) { kept = on; keep.setText(Tr.ts(on ? "Kept. Tap to undo" : "Keep")); }

    void keep() {
        final boolean on = !kept;
        send("/api/safekeep/lock-clips", CarPage.o("files", names(), "locked", on), j -> { kept(on); say(on ? "This clip is kept" : "This clip can be deleted automatically again"); });
    }

    /** The car builds the video itself; this follows its progress while the page is open. */
    void one(String cam) {
        JSONObject b = CarPage.o("id", s("id"), "layout", !cam.isEmpty() ? "camera" : front == null ? "grid" : "dashcam", "audio", true);
        try { if (!cam.isEmpty()) b.put("camera", cam); } catch (org.json.JSONException never) { /* the name isn't null */ }
        send("/api/recordings/dashcam-view/export", b, j -> { say("The car is making the video"); poll(); });
    }

    void poll() {
        one.postDelayed(() -> { if (getAlive()) get("/api/recordings/dashcam-view/export", (j, e) -> { job(j == null ? null : j.optJSONObject("job")); return Unit.INSTANCE; }); }, 3000);
    }

    void job(JSONObject j) {
        if (one == null || j == null || !s("id").equalsIgnoreCase(j.optString("sourceId"))) return;
        String st = j.optString("state");
        final String url = j.optString("videoUrl");
        boolean run = "running".equals(st);
        one.setEnabled(!run);
        one.setText(run ? Tr.ts("Making the video") + " · " + (int) (j.optDouble("progress", 0) * 100) + "%" : Tr.ts("done".equals(st) ? "Share the one video" : "Make a video to share"));
        if (run) poll();
        else if ("done".equals(st) && !url.isEmpty()) one.setOnClickListener(v -> OdKit.share(act, "OverDrive_" + s("id") + ".mp4", "video/mp4", o -> OdKit.download(act, url, o)));
        else if ("failed".equals(st)) say("The car couldn't make that video");
    }

    void delete() {
        send("/api/recordings/batch-delete", CarPage.o("filenames", names()), j -> {
            if (j != null && j.optInt("deleted", 1) == 0) { say("The car couldn't delete it"); return; }
            say("Deleted");
            act.pop();
        });
    }

    static int colorFor(String type) {
        return "person".equals(type) ? Th.AMBER : "animal".equals(type) ? Th.BLUE : "car".equals(type) || "bike".equals(type) ? Th.ACCENT : Th.veil(0x55);
    }

    void show(JSONObject j) {
        seen.removeAllViews();
        if (j == null) { seen.addView(OdKit.body(act, "No detail saved for this clip.", 14, Th.SUB)); return; }
        List<JSONObject> ev = CarPage.list(j.optJSONArray("events"));
        long end = Math.max(1, j.optLong("durationMs"));
        for (JSONObject e : ev) end = Math.max(end, e.optLong("end"));
        for (JSONObject e : ev) tape.segs.add(new int[]{(int) (e.optLong("start") * 10000 / end), (int) (e.optLong("end") * 10000 / end), colorFor(e.optString("type"))});
        tape.invalidate();
        for (JSONObject a : CarPage.list(j.optJSONArray("actors"))) {
            if (a.optBoolean("isStaticForTimeline")) continue;
            LinearLayout row = OdKit.row(act);
            row.setMinimumHeight(dp(40));
            long at = a.optLong("firstSeenMs", -1);
            String cam = a.optString("peakCamera"), near = OdSentry.near(a);
            row.addView(OdKit.body(act, at < 0 ? "–" : at / 60000 + ":" + String.format(java.util.Locale.US, "%02d", at / 1000 % 60), 13, Th.SUB), new LinearLayout.LayoutParams(dp(48), -2));
            row.addView(OdKit.body(act, Tr.ts(OdKit.human(a.optString("class", a.optString("classGroup")))) + (cam.isEmpty() ? "" : " · " + Tr.ts(OdKit.human(cam))), 14, Th.TEXT), new LinearLayout.LayoutParams(0, -2, 1f));
            if (!near.isEmpty()) row.addView(OdKit.cap(act, near));
            seen.addView(row);
        }
        if (seen.getChildCount() == 0) seen.addView(OdKit.body(act, "Only parked things or movement were seen.", 14, Th.SUB));
    }

    static final class Tape extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final List<int[]> segs = new ArrayList<>();
        Tape(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            p.setColor(Th.veil(0x18)); c.drawRoundRect(0, h * 0.3f, w, h * 0.7f, h, h, p);
            for (int[] s : segs) {
                p.setColor(s[2]);
                float x = Math.max(0, Math.min(w - 5 * d, s[0] * w / 10000));
                c.drawRoundRect(x, 0, Math.max(x + 5 * d, Math.min(w, s[1] * w / 10000)), h, 3 * d, 3 * d, p);
            }
        }
    }
}
