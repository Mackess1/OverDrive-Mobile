package com.overdrive.remote.alive;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsSeekBar;
import android.widget.HorizontalScrollView;

import com.overdrive.remote.MainActivity;

/**
 * Swipe left or right anywhere on a tab's main page to move to the next or previous tab
 * (Home, Controls, Climate, Clips). Called from MainActivity.dispatchTouchEvent before the views see
 * the event. Sideways scrollers, sliders and maps keep their own swipes.
 */
public final class Swipe {
    private Swipe() {}

    static float x0, y0;
    static long t0;
    static boolean tracking;

    static final int LAST_TAB = 3; // tab 4 is More, which opens a pop-up

    public static boolean enabled(MainActivity m) { return m.getSharedPreferences("od_ui", 0).getBoolean("swipeTabs", true); }
    public static void setEnabled(MainActivity m, boolean on) { m.getSharedPreferences("od_ui", 0).edit().putBoolean("swipeTabs", on).apply(); }

    /** Never consumes; on a recognised swipe it turns the event into a cancel and switches tab. */
    public static void handle(final MainActivity m, MotionEvent e) {
        try {
            float d = m.getResources().getDisplayMetrics().density;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    x0 = e.getRawX(); y0 = e.getRawY(); t0 = e.getEventTime();
                    float w = m.getResources().getDisplayMetrics().widthPixels;
                    tracking = enabled(m) && x0 > 24 * d && x0 < w - 24 * d
                        && MainActivity.od$depth(m) <= 1
                        && !blocked(m.getWindow().getDecorView(), (int) x0, (int) y0);
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                    tracking = false;
                    break;
                case MotionEvent.ACTION_UP:
                    if (!tracking) break;
                    tracking = false;
                    float dx = e.getRawX() - x0, dy = e.getRawY() - y0;
                    long dt = e.getEventTime() - t0;
                    if (Math.abs(dx) < 70 * d || Math.abs(dx) < Math.abs(dy) * 1.8f || dt > 700) break;
                    boolean next = dx < 0;
                    if (Tr.rtl()) next = !next;
                    int tab = MainActivity.access$getTab$p(m);
                    final int to = tab + (next ? 1 : -1);
                    if (tab > LAST_TAB || to < 0 || to > LAST_TAB) break;
                    final boolean fromRight = to > tab;
                    e.setAction(MotionEvent.ACTION_CANCEL);
                    m.getWindow().getDecorView().performHapticFeedback(1);
                    m.getWindow().getDecorView().post(new Runnable() { public void run() {
                        try { m.selectTab(to); slideIn(m, fromRight); } catch (Throwable ignored) {}
                    } });
                    break;
                case MotionEvent.ACTION_CANCEL:
                    tracking = false;
                    break;
            }
        } catch (Throwable ignored) { tracking = false; }
    }

    /** The new tab's page slides in from the side it came from. */
    static void slideIn(MainActivity m, boolean fromRight) {
        View content = m.findViewById(android.R.id.content);
        if (!(content instanceof ViewGroup)) return;
        View page = deepestPage((ViewGroup) content);
        if (page == null) return;
        float d = m.getResources().getDisplayMetrics().density;
        boolean rtl = Tr.rtl();
        page.setTranslationX((fromRight ^ rtl ? 1 : -1) * 60 * d);
        page.setAlpha(0.3f);
        page.animate().translationX(0).alpha(1f).setDuration(260)
            .setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f)).start();
    }

    /** The scrolling page view inside the activity's content frame (first vertical ScrollView found). */
    static View deepestPage(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE) continue;
            if (c instanceof android.widget.ScrollView || c instanceof android.widget.ListView) return c;
            if (c instanceof ViewGroup) { View r = deepestPage((ViewGroup) c); if (r != null) return r; }
        }
        return null;
    }

    static final int[] loc = new int[2];

    /** True if something under the finger handles sideways drags itself. */
    static boolean blocked(View v, int x, int y) {
        if (v.getVisibility() != View.VISIBLE) return false;
        v.getLocationOnScreen(loc);
        if (x < loc[0] || y < loc[1] || x >= loc[0] + v.getWidth() || y >= loc[1] + v.getHeight()) return false;
        if (v instanceof HorizontalScrollView || v instanceof AbsSeekBar
            || v instanceof android.webkit.WebView || v instanceof android.view.TextureView || v instanceof android.view.SurfaceView
            || v instanceof StyleX.Slide || v instanceof FindCarPage.MapView || "od_wheel".equals(v.getTag())
            || (v.canScrollHorizontally(1) || v.canScrollHorizontally(-1))) return true;
        String n = v.getClass().getName();
        if (n.contains("ViewPager") || n.contains("RecyclerView") && v.canScrollHorizontally(1) || n.contains("Slider") || n.contains("Map")) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) if (blocked(g.getChildAt(i), x, y)) return true;
        }
        return false;
    }
}
