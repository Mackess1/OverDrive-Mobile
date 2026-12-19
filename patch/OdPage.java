package com.overdrive.remote.alive;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.ux.Page;

import org.json.JSONObject;

import kotlin.Unit;

/** Base for the 4.0 pages: a scrolling column with the usual padding. */
abstract class OdPage extends Page {
    final MainActivity act;
    LinearLayout col;

    OdPage(MainActivity host) { super(host); act = host; }

    abstract void fill(LinearLayout col);

    int dp(float v) { return OdKit.dp(act, v); }

    @Override public View build() {
        ScrollView s = new ScrollView(act);
        s.setFillViewport(true);
        s.setVerticalScrollBarEnabled(false);
        col = OdKit.col(act);
        col.setPadding(dp(18), dp(8), dp(18), dp(28));
        s.addView(col, new ScrollView.LayoutParams(-1, -2));
        try { fill(col); } catch (RuntimeException t) { col.addView(OdKit.body(act, "Couldn't show this page.", 14, Th.SUB)); }
        return s;
    }

    void add(View v, float topDp) { col.addView(v, OdKit.lpTop(act, -1, -2, topDp)); }

    void say(String s) { Tr.makeText(act, s, 1).show(); }

    /** Sends a change; a refusal is shown in the car's words. */
    void send(String path, JSONObject body, final OdKit.Got ok) {
        post(path, body, 45000, (good, msg, j) -> {
            if (good && (j == null || j.optBoolean("success", true))) ok.got(j); else say(j == null ? msg : CarPage.why(j));
            return Unit.INSTANCE;
        });
    }

    /** Opens an original app page without the 4.0 swap. */
    void pushRaw(Page p) { Od4.raw = true; try { act.push(p); } finally { Od4.raw = false; } }
}
