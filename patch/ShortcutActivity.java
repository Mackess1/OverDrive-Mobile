package com.overdrive.remote.alive;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.widget.Widgets;

/**
 * Long-press the app icon: Lock car, Climate, Live view, Find my car. Commands run without opening
 * the app (like a widget button); Live view and Find my car open the app on that screen.
 * Not exported: only the launcher (on the app's behalf) can start it.
 */
public final class ShortcutActivity extends Activity {
    /** Screen to open once MainActivity is in front ("live" or "map"); consumed by {@link #consume}. */
    static String pending;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Uri u = getIntent() == null ? null : getIntent().getData();
        String what = u == null ? "" : u.getLastPathSegment();
        if (what == null) what = "";
        try {
            if ("lock".equals(what) || "climate".equals(what) || "find".equals(what)) {
                Widgets.INSTANCE.run(getApplicationContext(), what);
            } else if ("live".equals(what) || "map".equals(what)) {
                pending = what;
                Intent i = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(i);
            }
        } catch (Throwable ignored) {}
        finish();
        overridePendingTransition(0, 0);
    }

    /** Called when the app comes to the front. */
    static void consume(final Activity a) {
        final String p = pending;
        if (p == null || !(a instanceof MainActivity)) return;
        pending = null;
        final MainActivity m = (MainActivity) a;
        a.getWindow().getDecorView().postDelayed(new Runnable() { public void run() {
            try {
                if ("live".equals(p)) m.openLive(0);
                else { m.selectTab(0); m.push(new FindCarPage(m)); }
            } catch (Throwable ignored) {}
        } }, 350);
    }
}
