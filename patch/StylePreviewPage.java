package com.overdrive.remote.alive;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.ux.Page;

/**
 * Full-screen style preview: swipe left and right through every Home style, drawn live with your
 * car's data and your theme, then tap "Use this style".
 */
public final class StylePreviewPage extends Page {
    final MainActivity act;
    final int start;
    HorizontalScrollView pager;
    LinearLayout strip;
    FrameLayout[] holders;
    boolean[] built;
    TextView name, desc, use;
    View[] dots;
    int index;

    public StylePreviewPage(MainActivity host, int start) { super(host); act = host; this.start = start; }

    @Override public String getTitle() { return Tr.ts("Preview styles"); }

    int dp(float v) { return (int) (v * act.getResources().getDisplayMetrics().density + 0.5f); }

    TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return t;
    }

    int screenW() { return act.getResources().getDisplayMetrics().widthPixels; }
    int pageW() { return screenW() - dp(64); }
    int gap() { return dp(14); }

    @Override public View build() {
        int n = Sty.NAMES.length;
        holders = new FrameLayout[n];
        built = new boolean[n];
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, dp(4), 0, dp(110));

        pager = new HorizontalScrollView(act) {
            @Override public boolean onTouchEvent(MotionEvent e) {
                boolean r = super.onTouchEvent(e);
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) settle(0);
                return r;
            }
            @Override public void fling(int vx) { settle(vx); }
        };
        pager.setHorizontalScrollBarEnabled(false);
        pager.setOverScrollMode(View.OVER_SCROLL_NEVER);
        strip = new LinearLayout(act);
        strip.setPadding(dp(32), 0, dp(32), 0);
        float h = act.getResources().getDisplayMetrics().heightPixels;
        int frameH = (int) Math.max(dp(380), Math.min(h * 0.62f, dp(640)));
        for (int i = 0; i < n; i++) {
            FrameLayout f = new FrameLayout(act) {
                @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; }
                @Override public boolean onTouchEvent(MotionEvent e) { return false; }
            };
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(28));
            g.setColor(Th.BG);
            g.setStroke(dp(1), Th.veil(0x22));
            f.setBackground(g);
            f.setOutlineProvider(new ViewOutlineProvider() {
                public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(28)); } });
            f.setClipToOutline(true);
            f.setElevation(dp(8));
            f.addView(new ThemeBg(act), new FrameLayout.LayoutParams(-1, -1));
            holders[i] = f;
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(pageW(), frameH);
            if (i > 0) l.setMarginStart(gap());
            l.topMargin = dp(10); l.bottomMargin = dp(14);
            strip.addView(f, l);
        }
        pager.addView(strip);
        col.addView(pager, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout dl = new LinearLayout(act);
        dl.setGravity(Gravity.CENTER);
        dots = new View[n];
        for (int i = 0; i < n; i++) {
            dots[i] = new View(act);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(6), dp(6));
            l.setMargins(dp(3), 0, dp(3), 0);
            dl.addView(dots[i], l);
        }
        col.addView(dl, new LinearLayout.LayoutParams(-1, -2));

        name = text("", 24, Th.TEXT, true);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, -2);
        nl.topMargin = dp(14);
        col.addView(name, nl);
        desc = text("", 13.5f, Th.MUTED2, false);
        desc.setGravity(Gravity.CENTER);
        desc.setPadding(dp(28), dp(6), dp(28), 0);
        col.addView(desc, new LinearLayout.LayoutParams(-1, -2));
        use = text("", 16, Th.ON_ACCENT, true);
        use.setGravity(Gravity.CENTER);
        use.setPadding(dp(16), dp(15), dp(16), dp(15));
        use.setElevation(dp(3));
        use.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            v.performHapticFeedback(1);
            if (index == Sty.get(act)) { act.selectTab(0); return; }
            StylePage.choose(act, index);
        } });
        LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(-1, -2);
        ul.setMargins(dp(32), dp(18), dp(32), 0);
        col.addView(use, ul);
        TextView hint = text(Tr.ts("Swipe to see each style with your car and theme"), 12, Th.MUTED, false);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.topMargin = dp(10);
        col.addView(hint, hl);

        android.widget.ScrollView sv = new android.widget.ScrollView(act);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));
        index = Math.max(0, Math.min(n - 1, start));
        select(index);
        pager.post(new Runnable() { public void run() { pager.scrollTo(index * (pageW() + gap()), 0); } });
        return sv;
    }

    void settle(int vx) {
        int pw = pageW() + gap();
        float pos = pager.getScrollX() / (float) pw;
        int to = Math.abs(vx) > 700 ? (vx > 0 ? (int) Math.floor(pos) + 1 : (int) Math.ceil(pos) - 1) : Math.round(pos);
        to = Math.max(0, Math.min(Sty.NAMES.length - 1, to));
        pager.smoothScrollTo(to * pw, 0);
        if (to != index) { pager.performHapticFeedback(1); select(to); }
    }

    void select(int i) {
        index = i;
        // keep only the neighbours built, so animated previews don't pile up
        for (int k = 0; k < holders.length; k++) if (built[k] && Math.abs(k - i) > 1) {
            while (holders[k].getChildCount() > 1) holders[k].removeViewAt(1);
            built[k] = false;
        }
        for (int k = i - 1; k <= i + 1; k++) ensure(k);
        name.setText(Tr.ts(Sty.NAMES[i]));
        desc.setText(Tr.ts(Sty.DESCS[i]));
        boolean cur = i == Sty.get(act);
        use.setText(cur ? "✓  " + Tr.ts("Current style") + " · " + Tr.ts("Go to Home") : Tr.ts("Use this style"));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(100));
        g.setColor(cur ? Th.veil(0x14) : Th.ACCENT);
        if (cur) g.setStroke(dp(1), Th.ACCENT);
        use.setTextColor(cur ? Th.ACCENT : Th.ON_ACCENT);
        use.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), g, null));
        for (int k = 0; k < dots.length; k++) {
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(dp(4));
            d.setColor(k == i ? Th.ACCENT : Th.veil(0x33));
            dots[k].setBackground(d);
            LinearLayout.LayoutParams l = (LinearLayout.LayoutParams) dots[k].getLayoutParams();
            l.width = dp(k == i ? 16 : 6);
            dots[k].setLayoutParams(l);
        }
    }

    /** Builds the live preview of style i (once), scaled down to fit its card. */
    void ensure(int i) {
        if (i < 0 || i >= holders.length || built[i]) return;
        built[i] = true;
        FrameLayout f = holders[i];
        View content;
        try {
            if (i == Sty.CLASSIC) content = null;
            else content = StyleHome.forPreview(act, i).build();
        } catch (Throwable t) { content = null; }
        if (content == null) {
            f.addView(new Sty.Prev(act, i), new FrameLayout.LayoutParams(-1, -1));
            return;
        }
        float scale = pageW() / (float) screenW();
        int fullH = (int) (((LinearLayout.LayoutParams) f.getLayoutParams()).height / scale);
        // top bar look-alike, so the preview reads like the app
        LinearLayout inner = new LinearLayout(act);
        inner.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(act);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(20), dp(18), dp(20), dp(8));
        String title;
        try { title = com.overdrive.remote.VehicleProfile.INSTANCE.name(act); } catch (Throwable t) { title = Tr.ts("My car"); }
        bar.addView(text(title, 20, Th.TEXT, true), new LinearLayout.LayoutParams(0, -2, 1f));
        inner.addView(bar);
        inner.addView(content, new LinearLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(screenW(), fullH);
        inner.setPivotX(0); inner.setPivotY(0);
        inner.setScaleX(scale); inner.setScaleY(scale);
        f.addView(inner, l);
        inner.setAlpha(0f);
        inner.animate().alpha(1f).setDuration(350).start();
    }

    /** The current theme's background, as on Home. */
    static final class ThemeBg extends View {
        ThemeBg(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            try { Bg.paintTheme(c, getWidth(), getHeight(), Th.current, d, 0, true, true); } catch (Throwable e) { c.drawColor(Th.BG); }
        }
    }
}
