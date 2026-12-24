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
        int n = Sty.ORDER.length;
        holders = new FrameLayout[n];
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, dp(4), 0, dp(110));

        pager = new HorizontalScrollView(act) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) down(e);
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) down(e);
                flung = false;
                boolean r = super.onTouchEvent(e);
                if ((a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) && !flung) settle(0);
                return r;
            }
            @Override public void fling(int vx) { flung = true; settle(vx); }
        };
        pager.setHorizontalScrollBarEnabled(false);
        pager.setOverScrollMode(View.OVER_SCROLL_NEVER);
        strip = new LinearLayout(act);
        // Scroll positions are worked out from the left, so cards run left to right in every language.
        pager.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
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
        dl.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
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
            int style = Sty.ORDER[index];
            if (style != Sty.get(act)) StylePage.choose(act, style);
            else if (style == Sty.CUSTOM) { editing = true; push(new MyHomeEdit(act)); }
            else act.selectTab(0);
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
        index = Sty.position(start);
        select(index);
        pager.post(new Runnable() { public void run() { pager.scrollTo(index * (pageW() + gap()), 0); goLive(index); } });
        return sv;
    }

    boolean flung;
    int downIndex;

    void down(MotionEvent e) {
        if (glide != null) glide.cancel();
        downIndex = Math.round(pager.getScrollX() / (float) (pageW() + gap()));
    }

    void settle(int vx) {
        int pw = pageW() + gap();
        float moved = (pager.getScrollX() - downIndex * pw) / (float) pw;
        int to = downIndex;
        if (vx > 300 || (vx == 0 && moved > 0.18f)) to = downIndex + 1;
        else if (vx < -300 || (vx == 0 && moved < -0.18f)) to = downIndex - 1;
        else if (vx != 0) to = Math.round(pager.getScrollX() / (float) pw);
        to = Math.max(0, Math.min(Sty.ORDER.length - 1, to));
        final int target = to * pw;
        // eased glide to the card, instead of HorizontalScrollView's fixed snap
        if (glide != null) glide.cancel();
        glide = android.animation.ValueAnimator.ofInt(pager.getScrollX(), target);
        glide.setDuration(Math.max(180, Math.min(420, Math.abs(target - pager.getScrollX()) / 3)));
        glide.setInterpolator(new android.view.animation.DecelerateInterpolator(2.2f));
        glide.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(android.animation.ValueAnimator a) { pager.scrollTo((Integer) a.getAnimatedValue(), 0); } });
        final int ti = to;
        glide.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { goLive(ti); } });
        glide.start();
        if (to != index) { pager.performHapticFeedback(1); select(to); }
    }

    android.animation.ValueAnimator glide;
    int live = -1;
    View liveView;
    final android.util.SparseArray<android.graphics.Bitmap> shots = new android.util.SparseArray<android.graphics.Bitmap>();

    /** Updates the name, description, button and dots; prepares still images around the card. */
    boolean editing;
    @Override public void onShown() {
        if (!editing) return;
        editing = false;
        int pos = Sty.position(Sty.CUSTOM);
        shots.remove(pos);
        live = -1;
        goLive(index);
        queue(pos);
    }

    void select(int i) {
        index = i;
        int style = Sty.ORDER[i];
        name.setText(Tr.ts(Sty.NAMES[style]));
        desc.setText(Tr.ts(Sty.DESCS[style]));
        boolean cur = style == Sty.get(act);
        use.setText(cur && style == Sty.CUSTOM ? Tr.ts("Edit") : cur ? "✓  " + Tr.ts("Current style") + " · " + Tr.ts("Go to Home") : Tr.ts("Use this style"));
        use.setContentDescription(use.getText());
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
        // free far-away images, then make the near ones one per frame so swiping never stalls
        for (int k = 0; k < holders.length; k++) if (Math.abs(k - i) > 2 && shots.get(k) != null) {
            for (int c = holders[k].getChildCount() - 1; c >= 1; c--) if (holders[k].getChildAt(c) != liveView) holders[k].removeViewAt(c);
            shots.remove(k);
        }
        queue(i); queue(i + 1); queue(i - 1); queue(i + 2); queue(i - 2);
    }

    final java.util.ArrayList<Integer> pending = new java.util.ArrayList<Integer>();
    boolean pumping;

    void queue(int k) {
        if (k < 0 || k >= holders.length || shots.get(k) != null || pending.contains(k)) return;
        pending.add(k);
        if (!pumping) { pumping = true; pager.postOnAnimation(pump); }
    }

    final Runnable pump = new Runnable() { public void run() {
        if (pending.isEmpty() || glideRunning()) {
            if (pending.isEmpty()) { pumping = false; return; }
            pager.postDelayed(this, 60); return;
        }
        int k = pending.remove(0);
        if (shots.get(k) == null && Math.abs(k - index) <= 2) shoot(k);
        pager.postOnAnimation(this);
    } };

    boolean glideRunning() { return glide != null && glide.isRunning(); }

    /** Most styles only add their tiles once there is car data, so without any they would look empty. */
    boolean hasData() {
        try { return com.overdrive.remote.CarRepo.INSTANCE.cached(act) != null; } catch (Throwable t) { return false; }
    }

    /** The page for style i: a live StyleHome view (or the schematic for Classic, or before any car data has arrived). */
    View makeContent(int position) {
        int i = Sty.ORDER[position];
        View content = null;
        try { if (i == Sty.CUSTOM || i != Sty.CLASSIC && hasData()) content = Sty.previewView(act, i); } catch (Throwable t) { content = null; }
        if (content == null) return new Sty.Prev(act, i);
        LinearLayout inner = new LinearLayout(act);
        inner.setOrientation(LinearLayout.VERTICAL);
        // The pager is left to right; the preview itself reads the way Home does.
        inner.setLayoutDirection(act.getWindow().getDecorView().getLayoutDirection());
        LinearLayout bar = new LinearLayout(act);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(20), dp(18), dp(20), dp(8));
        String title;
        try { title = com.overdrive.remote.VehicleProfile.INSTANCE.name(act); } catch (Throwable t) { title = Tr.ts("My car"); }
        bar.addView(text(title, 20, Th.TEXT, true), new LinearLayout.LayoutParams(0, -2, 1f));
        inner.addView(bar);
        inner.addView(content, new LinearLayout.LayoutParams(-1, -1));
        return inner;
    }

    int frameH() { return ((LinearLayout.LayoutParams) holders[0].getLayoutParams()).height; }

    /** Draws style i once into a half-resolution still image for smooth swiping. */
    void shoot(int i) {
        try {
            View v = makeContent(i);
            float scale = pageW() / (float) screenW();
            int fw = screenW(), fh = (int) (frameH() / scale);
            boolean prev = v instanceof Sty.Prev;
            if (prev) { fw = pageW(); fh = frameH(); }
            v.measure(View.MeasureSpec.makeMeasureSpec(fw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(fh, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, fw, fh);
            float q = 0.5f;
            android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(Math.max(1, (int) (pageW() * q)), Math.max(1, (int) (frameH() * q)), android.graphics.Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.scale(q, q);
            float d = act.getResources().getDisplayMetrics().density;
            try { Bg.paintTheme(c, pageW(), frameH(), Th.current, d, 0, true, true); } catch (Throwable e) { c.drawColor(Th.BG); }
            if (!prev) c.scale(scale, scale);
            v.draw(c);
            shots.put(i, b);
            android.widget.ImageView iv = new android.widget.ImageView(act);
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
            iv.setImageBitmap(b);
            FrameLayout f = holders[i];
            for (int k = f.getChildCount() - 1; k >= 1; k--) if (f.getChildAt(k) != liveView) f.removeViewAt(k);
            f.addView(iv, 1, new FrameLayout.LayoutParams(-1, -1));
            if (i == live && liveView != null) iv.setVisibility(View.INVISIBLE);
        } catch (Throwable ignored) {}
    }

    /** Shows or hides the still image of card i, so it never shows through the live view on top of it. */
    void still(int i, boolean show) {
        if (i < 0) return;
        FrameLayout f = holders[i];
        for (int k = 1; k < f.getChildCount(); k++)
            if (f.getChildAt(k) instanceof android.widget.ImageView) f.getChildAt(k).setVisibility(show ? View.VISIBLE : View.INVISIBLE);
    }

    /** When the swipe stops, the card in front comes alive (animations running); the others stay still. */
    void goLive(final int i) {
        if (live == i) return;
        still(live, true);
        if (liveView != null && liveView.getParent() != null) ((ViewGroup) liveView.getParent()).removeView(liveView);
        liveView = null;
        live = i;
        View v = makeContent(i);
        FrameLayout f = holders[i];
        if (v instanceof Sty.Prev) { f.addView(v, new FrameLayout.LayoutParams(-1, -1)); liveView = v; return; }
        float scale = pageW() / (float) screenW();
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(screenW(), (int) (frameH() / scale));
        v.setPivotX(0); v.setPivotY(0);
        v.setScaleX(scale); v.setScaleY(scale);
        v.setAlpha(0f);
        f.addView(v, l);
        v.animate().alpha(1f).setDuration(220).withEndAction(new Runnable() { public void run() { if (live == i) still(i, false); } }).start();
        liveView = v;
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
