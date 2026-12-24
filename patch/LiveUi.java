package com.overdrive.remote.alive;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Live view's controls: Cameras, Aerial or 3D, and for the cameras a small car with a button on each side. Tapping a
 * camera in the four-way picture opens it, tapping it again goes back, and full screen hides everything else. It sits
 * on top of the original screen, which still does the streaming; if anything here fails, the original buttons stay.
 */
final class LiveUi {
    private LiveUi() {}

    private static final int PANEL = 0xFF14181B, LINE = 0x24FFFFFF, KEY = 0xFF22282C, SOFT = 0xB3FFFFFF;
    private static final String[] CAMS = {"All", "Front", "Right", "Rear", "Left"};
    /** The four-way picture: front, right / rear, left. */
    private static final int[] QUARTER = {1, 2, 3, 4};

    private static Ui ui;

    static void attach(Activity a) {
        ui = null;
        try { ui = new Ui(a); } catch (ReflectiveOperationException | RuntimeException keepOriginal) { /* its buttons still work */ }
    }

    /** The screen changed to another view. */
    static void chosen(int mode) { if (ui != null) { ui.mode = mode; ui.build(); } }

    /** The camera to open for a tap at x, y (0 to 1) while mode is shown. */
    static int tapped(int mode, float x, float y) {
        if (mode == 0) return QUARTER[(y < 0.5f ? 0 : 2) + (x < 0.5f ? 0 : 1)];
        return mode < QUARTER.length + 1 ? 0 : mode;
    }

    private static final class Ui {
        final Activity a;
        final View header;
        final FrameLayout box;
        final LinearLayout root, panel;
        final TextView exit;
        final View corners;
        final Method go;
        int mode;
        boolean wide, full;

        @SuppressLint("ClickableViewAccessibility")
        Ui(Activity a) throws ReflectiveOperationException {
            this.a = a;
            mode = ((Integer) read("mode"));
            go = a.getClass().getDeclaredMethod("switchMode", int.class);
            go.setAccessible(true);
            View frame = (View) read("frame");
            final TextView status = (TextView) read("status");
            box = (FrameLayout) frame.getParent();
            root = (LinearLayout) box.getParent();
            View chips = (View) ((View) read("chips")).getParent();
            header = root.getChildAt(0);

            View close = ((ViewGroup) header).getChildAt(0);
            close.setBackground(OdKit.box(a, KEY, 99));
            close.setContentDescription(Tr.ts("Close"));
            corners = new Corners(a);
            corners.setBackground(OdKit.box(a, KEY, 99));
            corners.setContentDescription(Tr.ts("Full screen"));
            corners.setOnClickListener(v -> full(true));
            ((ViewGroup) header).addView(corners, new LinearLayout.LayoutParams(dp(44), dp(44)));

            // Waiting, or what went wrong, in the middle of the picture.
            final LinearLayout wait = OdKit.col(a);
            wait.setGravity(Gravity.CENTER);
            wait.addView(new ProgressBar(a), new LinearLayout.LayoutParams(dp(40), dp(40)));
            final TextView says = OdKit.body(a, status.getText().toString(), 14, SOFT);
            says.setGravity(Gravity.CENTER);
            says.setPadding(dp(24), dp(12), dp(24), 0);
            wait.addView(says);
            // The original activity owns the stream. Never open a parallel socket.
            final TextView retry = key("Reconnect", false);
            retry.setVisibility(View.GONE);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-2, dp(48));
            rp.topMargin = dp(12);
            wait.addView(retry, rp);
            final Runnable offerRetry = () -> {
                if (wait.isAttachedToWindow() && wait.getVisibility() == View.VISIBLE)
                    retry.setVisibility(View.VISIBLE);
            };
            retry.setOnClickListener(v -> {
                if (!v.isEnabled() || !v.isAttachedToWindow() || !a.hasWindowFocus()
                        || a.isFinishing() || a.isDestroyed() || ui != this) return;
                v.setEnabled(false);
                // The new screen reads its view from the intent, and would keep full screen's sideways lock.
                a.getIntent().putExtra("mode", mode);
                full(false);
                a.recreate();
            });
            wait.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                public void onViewAttachedToWindow(View v) {
                    if (wait.getVisibility() == View.VISIBLE) wait.postDelayed(offerRetry, 8000);
                }
                public void onViewDetachedFromWindow(View v) { wait.removeCallbacks(offerRetry); }
            });
            boolean initiallyLive = status.length() > 0 && status.getText().charAt(0) == '●';
            wait.setVisibility(initiallyLive ? View.GONE : View.VISIBLE);
            if (!initiallyLive && wait.isAttachedToWindow()) wait.postDelayed(offerRetry, 8000);
            box.addView(wait, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
            status.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int b, int c, int d) {}
                @Override public void onTextChanged(CharSequence s, int b, int c, int d) {}
                @Override public void afterTextChanged(Editable s) {
                    boolean live = s.length() > 0 && s.charAt(0) == '●';
                    boolean wasLive = wait.getVisibility() == View.GONE;
                    wait.setVisibility(live ? View.GONE : View.VISIBLE);
                    if (live) {
                        wait.removeCallbacks(offerRetry);
                        retry.setVisibility(View.GONE);
                    } else if (wasLive && wait.isAttachedToWindow()) {
                        wait.postDelayed(offerRetry, 8000);
                    }
                    if (!live) says.setText(s.toString());
                }
            });

            exit = key("Exit full screen", false);
            exit.setOnClickListener(v -> full(false));
            exit.setVisibility(View.GONE);
            FrameLayout.LayoutParams ep = new FrameLayout.LayoutParams(-2, dp(44), Gravity.BOTTOM | Gravity.END);
            ep.setMargins(0, 0, dp(14), dp(14));
            box.addView(exit, ep);

            frame.setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == MotionEvent.ACTION_UP && e.getEventTime() - e.getDownTime() < 400) go(tapped(mode, e.getX() / v.getWidth(), e.getY() / v.getHeight()));
                return true;
            });

            panel = OdKit.col(a);
            panel.setBackground(OdKit.outline(a, PANEL, LINE, 24));
            panel.setPadding(dp(10), dp(10), dp(10), dp(10));
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
            pp.setMargins(dp(12), dp(12), dp(12), dp(6));
            root.addView(panel, pp);
            root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                boolean w = r - l > b - t;
                if (w != wide) { wide = w; root.post(this::build); }
            });
            build();
            chips.setVisibility(View.GONE);
        }

        Object read(String name) throws ReflectiveOperationException {
            Field f = a.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(a);
        }

        int dp(float v) { return OdKit.dp(a, v); }

        void go(int to) {
            if (to == mode) return;
            try { go.invoke(a, to); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        }

        /** Upright: the three views, then the car with its cameras. On its side: everything in one row, to leave room. */
        void build() {
            panel.removeAllViews();
            boolean cams = Aerial.view(mode) == mode;
            LinearLayout views = OdKit.row(a);
            views.setBackground(OdKit.box(a, 0xFF0B0E10, 99));
            views.setPadding(dp(4), dp(4), dp(4), dp(4));
            tab(views, "Cameras", cams, 0);
            tab(views, "Aerial", mode == Aerial.MODE, Aerial.MODE);
            tab(views, "3D beta", mode == Aerial.MODE3D, Aerial.MODE3D);
            if (wide) {
                LinearLayout line = OdKit.row(a);
                line.addView(views, new LinearLayout.LayoutParams(0, -2, 1f));
                if (cams) for (int i = 0; i < CAMS.length; i++) {
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(48));
                    p.setMarginStart(dp(6));
                    line.addView(cam(i), p);
                }
                panel.addView(line);
                return;
            }
            panel.addView(views);
            if (!cams) return;
            FrameLayout pad = new FrameLayout(a);
            pad.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // the car's left stays on the left
            at(pad, cam(1), 100, 48, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            at(pad, cam(4), 100, 48, Gravity.CENTER_VERTICAL | Gravity.LEFT);
            at(pad, cam(2), 100, 48, Gravity.CENTER_VERTICAL | Gravity.RIGHT);
            at(pad, cam(3), 100, 48, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            CarKey car = new CarKey(a, mode);
            car.setContentDescription(Tr.ts("All cameras"));
            car.setSelected(mode == 0);
            car.setOnClickListener(v -> go(0));
            at(pad, car, 104, 92, Gravity.CENTER);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Math.min(dp(320), a.getResources().getDisplayMetrics().widthPixels - dp(44)), dp(200));
            p.gravity = Gravity.CENTER_HORIZONTAL;
            p.topMargin = dp(12);
            p.bottomMargin = dp(4);
            panel.addView(pad, p);
        }

        void at(FrameLayout pad, View v, int w, int h, int gravity) { pad.addView(v, new FrameLayout.LayoutParams(dp(w), dp(h), gravity)); }

        TextView key(String label, boolean on) {
            TextView t = OdKit.body(a, Tr.ts(label), 14, on ? Th.ON_ACCENT : 0xFFFFFFFF);
            t.setTypeface(OdKit.font(false));
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setPadding(dp(14), 0, dp(14), 0);
            t.setBackground(on ? OdKit.box(a, Th.ACCENT, 99) : OdKit.outline(a, KEY, LINE, 99));
            t.setSelected(on);
            return t;
        }

        TextView cam(int i) {
            TextView t = key(CAMS[i], mode == i);
            t.setOnClickListener(v -> go(i));
            return t;
        }

        void tab(LinearLayout row, String label, boolean on, int to) {
            TextView t = key(label, on);
            t.setPadding(dp(wide ? 14 : 4), 0, dp(wide ? 14 : 4), 0);
            if (!on) { t.setBackground(null); t.setTextColor(SOFT); }
            t.setOnClickListener(v -> { if (!on) go(to); });
            row.addView(t, new LinearLayout.LayoutParams(0, dp(44), 1f));
        }

        @SuppressWarnings("deprecation")
        void full(boolean on) {
            full = on;
            header.setVisibility(on ? View.GONE : View.VISIBLE);
            panel.setVisibility(on ? View.GONE : View.VISIBLE);
            exit.setVisibility(on ? View.VISIBLE : View.GONE);
            // The cameras are wide, so they fill the screen on its side. Seen from above, the car is long.
            a.setRequestedOrientation(on && Aerial.view(mode) == mode ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            View d = a.getWindow().getDecorView();
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController k = d.getWindowInsetsController();
                if (k == null) return;
                k.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                if (on) k.hide(WindowInsets.Type.systemBars()); else k.show(WindowInsets.Type.systemBars());
            } else d.setSystemUiVisibility(on ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
        }
    }

    /** The car from above; the side being shown lights up, or the whole car for all four. */
    private static final class CarKey extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int mode;
        CarKey(Context c, int mode) { super(c); this.mode = mode; }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), x = w / 2, y = h / 2, carW = h * 0.46f, carH = h * 0.94f;
            if (mode > 0) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(OdKit.alpha(Th.ACCENT, 0x55));
                c.drawArc(x - w / 2, y - w / 2, x + w / 2, y + w / 2, (mode - 1) * 90 - 90 - 38, 76, true, p);
            }
            OdKit.carTop(c, p, x, y, carW, carH, mode == 0 ? Th.ACCENT : 0xFFB8C0C6);
        }
    }

    /** Four corners: full screen. */
    private static final class Corners extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Corners(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            float s = getWidth(), in = s * 0.32f, out = s - in, l = s * 0.12f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s * 0.045f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFFFFFFFF);
            Path q = new Path();
            for (int i = 0; i < 4; i++) {
                float x = i % 2 == 0 ? in : out, y = i < 2 ? in : out, dx = i % 2 == 0 ? l : -l, dy = i < 2 ? l : -l;
                q.moveTo(x + dx, y); q.lineTo(x, y); q.lineTo(x, y + dy);
            }
            c.drawPath(q, p);
        }
    }
}
