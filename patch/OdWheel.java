package com.overdrive.remote.alive;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.overdrive.remote.MainActivity;

/**
 * Command wheel: a round button at the bottom of Home. Hold it, slide to a command, let go to send;
 * let go in the middle to cancel. A plain tap (and TalkBack) opens the same commands as a list.
 * Unlock, boot and vent keep their usual confirmations.
 */
final class OdWheel {
    private OdWheel() {}

    /** Left to right along the arc. */
    static final String[] NAMES = {"Lock", "Unlock", "Climate", "Vent windows", "Open boot", "Live view"},
        ICONS = {"ic_lock", "ic_unlock", "ic_climate", "ic_window", "ux_trunk", "ic_camera"};
    static View navBar;

    /** Space Home leaves at its end so the button covers nothing. */
    static int room(Context c) { return Od4.wheelOn(c) ? OdKit.dp(c, 76) : 0; }

    static void run(MainActivity m, int i) {
        switch (i) {
            case 0: OdCmd.lock(m); break;
            case 1: OdCmd.unlock(m); break;
            case 2: OdCmd.climate(m); break;
            case 3: OdCmd.vent(m); break;
            case 4: OdCmd.trunk(m); break;
            case 5: m.openLive(0); break;
            default: break;
        }
    }

    static void install(View root) {
        if (!(root.getContext() instanceof MainActivity)) return;
        final MainActivity m = (MainActivity) root.getContext();
        final FrameLayout content = m.findViewById(android.R.id.content);
        if (content == null || content.findViewWithTag("od_wheel") != null) return;
        final Wheel wheel = new Wheel(m);
        wheel.setVisibility(View.GONE);
        final ImageView knob = new ImageView(m);
        knob.setTag("od_wheel");
        knob.setImageResource(id(m, "ux_apps"));
        knob.setImageTintList(android.content.res.ColorStateList.valueOf(Th.ON_ACCENT));
        knob.setPadding(OdKit.dp(m, 16), OdKit.dp(m, 16), OdKit.dp(m, 16), OdKit.dp(m, 16));
        knob.setBackground(OdKit.box(m, Th.ACCENT, 99));
        knob.setContentDescription(Tr.ts("Quick commands"));
        knob.setElevation(OdKit.dp(m, 4));
        content.addView(wheel, new FrameLayout.LayoutParams(-1, -1));
        final FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(OdKit.dp(m, 56), OdKit.dp(m, 56), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        content.addView(knob, lp);
        knob.setOnClickListener(v -> {
            String[] n = new String[NAMES.length];
            for (int i = 0; i < n.length; i++) n[i] = Tr.ts(NAMES[i]);
            Tr.show(new android.app.AlertDialog.Builder(m, CarPage.THEME).setTitle(Tr.ts("Quick commands")).setItems(n, (d, i) -> run(m, i)).setNegativeButton(Tr.ts("Cancel"), null));
        });
        knob.setOnTouchListener(new View.OnTouchListener() {
            boolean open;
            final Runnable show = () -> {
                open = true;
                int[] a = new int[2], b = new int[2];
                knob.getLocationOnScreen(a);
                content.getLocationOnScreen(b);
                wheel.open(a[0] - b[0] - content.getPaddingLeft() + knob.getWidth() / 2f, a[1] - b[1] - content.getPaddingTop() + knob.getHeight() / 2f);
                knob.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            };
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: open = false; v.postDelayed(show, 180); return true;
                    case MotionEvent.ACTION_MOVE: if (open) wheel.move(e.getX() - v.getWidth() / 2f, e.getY() - v.getHeight() / 2f); return true;
                    case MotionEvent.ACTION_UP:
                        v.removeCallbacks(show);
                        wheel.setVisibility(View.GONE);
                        if (open) run(m, wheel.sel); else v.performClick();
                        return true;
                    case MotionEvent.ACTION_CANCEL: v.removeCallbacks(show); wheel.setVisibility(View.GONE); return true;
                    default: return true;
                }
            }
        });
        content.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            int vis = Od4.wheelOn(m) && MainActivity.access$getTab$p(m) == 0 && MainActivity.od$depth(m) <= 1 ? View.VISIBLE : View.GONE;
            if (knob.getVisibility() != vis) knob.setVisibility(vis);
            int want = (navBar != null && navBar.getHeight() > 0 ? navBar.getHeight() : OdKit.dp(m, 76)) + OdKit.dp(m, 10);
            if (lp.bottomMargin != want) { lp.bottomMargin = want; knob.setLayoutParams(lp); }
        });
    }

    static int id(Context c, String n) { return c.getResources().getIdentifier(n, "drawable", c.getPackageName()); }

    /**
     * Which command the finger is on, from its offset to the middle of the button: -1 near the middle
     * or below it, else 0…n-1 left to right over the half circle above. Check: Od4Check.
     */
    static int pick(float dx, float dy, float dead, int n) {
        if (dx * dx + dy * dy < dead * dead || dy > dead) return -1;
        double a = Math.atan2(Math.max(0, -dy), -dx) / Math.PI; // 0 left, 0.5 straight up, 1 right
        return Math.max(0, Math.min(n - 1, (int) (a * n)));
    }

    static final class Wheel extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Drawable[] icons = new Drawable[NAMES.length];
        float cx, cy;
        int sel = -1;

        Wheel(Context c) {
            super(c);
            setElevation(OdKit.dp(c, 3));
            for (int i = 0; i < icons.length; i++) { Drawable d = c.getDrawable(id(c, ICONS[i])); icons[i] = d == null ? null : d.mutate(); }
        }

        void open(float x, float y) { cx = x; cy = y; sel = -1; setVisibility(VISIBLE); invalidate(); }

        void move(float dx, float dy) {
            int s = pick(dx, dy, OdKit.dp(getContext(), 36), NAMES.length);
            if (s == sel) return;
            sel = s;
            if (s >= 0) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, r = Math.min(getWidth() / 2f - 38 * d, 150 * d);
            c.drawColor(OdKit.alpha(Th.BG, 0xD9));
            for (int i = 0; i < icons.length; i++) {
                double a = Math.PI * (i + 0.5) / icons.length;
                float x = cx - (float) Math.cos(a) * r, y = cy - (float) Math.sin(a) * r, q = (i == sel ? 33 : 27) * d;
                p.setStyle(Paint.Style.FILL);
                p.setColor(i == sel ? Th.ACCENT : OdKit.alpha(Th.BG, 0xFF));
                c.drawCircle(x, y, q, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f * d); p.setColor(i == sel ? Th.ACCENT : Th.veil(0x40));
                c.drawCircle(x, y, q, p);
                if (icons[i] == null) continue;
                int h = (int) (12 * d);
                icons[i].setTint(i == sel ? Th.ON_ACCENT : Th.TEXT);
                icons[i].setBounds((int) x - h, (int) y - h, (int) x + h, (int) y + h);
                icons[i].draw(c);
            }
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(OdKit.font(true)); p.setTextSize(22 * d); p.setColor(Th.TEXT);
            c.drawText(Tr.ts(sel < 0 ? "Slide to a command" : NAMES[sel]), cx, cy - r - 78 * d, p);
            p.setTypeface(OdKit.font(false)); p.setTextSize(13 * d); p.setColor(Th.SUB);
            c.drawText(Tr.ts(sel < 0 ? "Let go here to cancel" : "Let go to send"), cx, cy - r - 54 * d, p);
        }
    }
}
