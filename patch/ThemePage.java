package com.overdrive.remote.alive;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.ux.Page;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Its own page for themes: a row of category tabs at the top (tap to jump; it follows as you
 * scroll), the Custom theme first, then every group as a two-column grid of live previews.
 * Picking one applies it straight away and comes back here.
 */
public final class ThemePage extends Page {
    final MainActivity act;
    final int startScroll;
    ScrollView scroll;
    LinearLayout chipRow;
    HorizontalScrollView chipScroll;
    final List<View> headers = new ArrayList<View>();
    final List<TextView> chips = new ArrayList<TextView>();
    int selChip = -1;

    public ThemePage(MainActivity host) { this(host, 0); }

    public ThemePage(MainActivity host, int scrollY) {
        super(host);
        act = host;
        startScroll = scrollY;
    }

    @Override public String getTitle() { return Tr.ts("Theme"); }

    int dp(float v) { return (int) (v * act.getResources().getDisplayMetrics().density + 0.5f); }

    static int a(int c, int alpha) { return (c & 0x00FFFFFF) | (alpha << 24); }

    TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return t;
    }

    static GradientDrawable round(int fill, float r, int strokeW, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(r);
        if (strokeW > 0) g.setStroke(strokeW, stroke);
        return g;
    }

    @Override public View build() {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);

        // ---- category tabs
        chipScroll = new HorizontalScrollView(act);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipRow = new LinearLayout(act);
        chipRow.setPadding(dp(16), dp(6), dp(16), dp(10));
        chipScroll.addView(chipRow);
        root.addView(chipScroll, new LinearLayout.LayoutParams(-1, -2));

        // ---- content
        scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        final LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(4), dp(16), dp(120));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        // shortcut to the Home style picker (layouts live beside the colours)
        LinearLayout sty = Hooks.navRow(act, new Sty.Prev(act, Sty.get(act)), Tr.ts("Home style") + ": " + Tr.ts(Sty.NAMES[Sty.get(act)]),
            Tr.ts("Change the layout of Home"));
        sty.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { push(new StylePage(act)); } });
        col.addView(sty, new LinearLayout.LayoutParams(-1, -2));
        addChip(Tr.ts("Custom"), 0);
        View customHead = header(Tr.ts("Custom"), "");
        col.addView(customHead);
        headers.add(customHead);
        col.addView(customCard(), new LinearLayout.LayoutParams(-1, -2));

        for (int gi = 0; gi < Th.GROUPS.length; gi++) {
            String title = Tr.ts((String) Th.GROUPS[gi][0]);
            int[] ids = (int[]) Th.GROUPS[gi][1];
            addChip(title, gi + 1);
            View h = header(title, String.valueOf(ids.length));
            col.addView(h);
            headers.add(h);
            for (int i = 0; i < ids.length; i += 2) {
                LinearLayout line = new LinearLayout(act);
                line.setBaselineAligned(false);
                for (int k = 0; k < 2; k++) {
                    View cell = i + k < ids.length ? card(ids[i + k]) : new View(act);
                    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
                    if (k == 1) cl.setMarginStart(dp(10));
                    line.addView(cell, cl);
                }
                LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, -2);
                if (i > 0) ll.topMargin = dp(10);
                col.addView(line, ll);
            }
        }

        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            public void onScrollChange(View v, int x, int y, int ox, int oy) { followScroll(y); }
        });
        scroll.post(new Runnable() { public void run() {
            scroll.scrollTo(0, startScroll);
            followScroll(startScroll);
        } });
        selectChip(0);
        return root;
    }

    // ------------------------------------------------------------ tabs

    void addChip(String label, final int index) {
        TextView c = text(label, 13.5f, Th.MUTED2, true);
        c.setPadding(dp(14), dp(8), dp(14), dp(8));
        c.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                selectChip(index);
                if (index < headers.size()) scroll.smoothScrollTo(0, Math.max(0, headers.get(index).getTop() - dp(4)));
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        if (!chips.isEmpty()) lp.setMarginStart(dp(8));
        chipRow.addView(c, lp);
        chips.add(c);
    }

    void selectChip(int i) {
        if (i == selChip || i < 0 || i >= chips.size()) return;
        selChip = i;
        for (int k = 0; k < chips.size(); k++) {
            TextView c = chips.get(k);
            boolean on = k == i;
            c.setTextColor(on ? Th.ON_ACCENT : Th.MUTED2);
            c.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.veil(0x22)),
                round(on ? Th.ACCENT : Th.veil(0x0C), dp(100), on ? 0 : dp(1), Th.veil(0x1C)), null));
        }
        final TextView c = chips.get(i);
        chipScroll.post(new Runnable() { public void run() {
            int target = c.getLeft() - (chipScroll.getWidth() - c.getWidth()) / 2;
            chipScroll.smoothScrollTo(Math.max(0, target), 0);
        } });
    }

    void followScroll(int y) {
        int sel = 0;
        for (int k = 0; k < headers.size(); k++) if (headers.get(k).getTop() - dp(40) <= y) sel = k;
        if (scroll.getChildAt(0) != null && y + scroll.getHeight() >= scroll.getChildAt(0).getHeight() - dp(8)) sel = headers.size() - 1;
        selectChip(sel);
    }

    View header(String title, String count) {
        LinearLayout h = new LinearLayout(act);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(2), dp(18), dp(2), dp(10));
        TextView t = text(title.toUpperCase(Locale.getDefault()), 12, Th.MUTED2, true);
        t.setLetterSpacing(Tr.rtl() ? 0f : 0.12f);
        h.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (!count.isEmpty()) h.addView(text(count, 12, Th.MUTED, false));
        return h;
    }

    // ------------------------------------------------------------ cards

    View card(final int idx) {
        boolean sel = Th.current == idx;
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(7), dp(7), dp(7), dp(10));
        card.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.veil(0x22)),
            round(sel ? a(Th.ACCENT, 0x1C) : Th.veil(0x0A), dp(18), dp(sel ? 2 : 1), sel ? Th.ACCENT : Th.veil(0x1A)), null));
        Prev p = new Prev(act, idx, sel);
        card.addView(p, new LinearLayout.LayoutParams(-1, dp(112)));
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = text(Th.nameOf(idx), 13.5f, sel ? Th.ACCENT : Th.TEXT, true);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        if (Bg.animated(Th.patternOf(idx))) {
            TextView live = text("●", 9, Th.GOLD, false);
            live.setAlpha(0.9f);
            row.addView(live);
        }
        if (sel) {
            TextView tick = text("✓", 15, Th.ACCENT, true);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
            tl.setMarginStart(dp(4));
            row.addView(tick, tl);
        }
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, -2);
        nl.topMargin = dp(8);
        nl.setMarginStart(dp(4)); nl.setMarginEnd(dp(4));
        card.addView(row, nl);
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (Th.current == idx) return;
                v.performHapticFeedback(1);
                apply(idx);
            }
        });
        return card;
    }

    View customCard() {
        boolean sel = Th.current == Th.CUSTOM;
        LinearLayout card = new LinearLayout(act);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(8), dp(8), dp(14), dp(8));
        card.setBackground(round(sel ? a(Th.ACCENT, 0x1C) : Th.veil(0x0A), dp(20), dp(sel ? 2 : 1), sel ? Th.ACCENT : Th.veil(0x1A)));
        Prev p = new Prev(act, Th.CUSTOM, true);
        card.addView(p, new LinearLayout.LayoutParams(dp(120), dp(150)));
        LinearLayout info = new LinearLayout(act);
        info.setOrientation(LinearLayout.VERTICAL);
        info.addView(text(Tr.ts("Custom theme"), 16, Th.TEXT, true));
        TextView sub = text(Tr.ts("Your own colours, pattern or photo"), 12.5f, Th.MUTED2, false);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2);
        sl.topMargin = dp(4);
        info.addView(sub, sl);
        LinearLayout btns = new LinearLayout(act);
        TextView edit = pill(Tr.ts("Edit"), false);
        edit.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { push(new CustomThemePage(act)); }
        });
        btns.addView(edit);
        if (!sel) {
            TextView use = pill(Tr.ts("Use"), true);
            use.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { apply(Th.CUSTOM); } });
            LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(-2, -2);
            ul.setMarginStart(dp(8));
            btns.addView(use, ul);
        } else {
            TextView inUse = text("✓ " + Tr.ts("In use"), 13, Th.ACCENT, true);
            inUse.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(-2, -1);
            ul.setMarginStart(dp(10));
            btns.addView(inUse, ul);
        }
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2);
        bl.topMargin = dp(12);
        info.addView(btns, bl);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(0, -2, 1f);
        il.setMarginStart(dp(14));
        card.addView(info, il);
        return card;
    }

    TextView pill(String s, boolean filled) {
        TextView t = text(s, 14, filled ? Th.ON_ACCENT : Th.ACCENT, true);
        t.setPadding(dp(18), dp(9), dp(18), dp(9));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.veil(0x22)),
            round(filled ? Th.ACCENT : 0, dp(100), filled ? 0 : dp(1), a(Th.ACCENT, 0x88)), null));
        return t;
    }

    void apply(int idx) {
        Th.save(act, idx);
        Hooks.reopen = Hooks.REOPEN_THEMES;
        Hooks.reopenScroll = scroll != null ? scroll.getScrollY() : 0;
        Hooks.statusText = null; Hooks.statusDot = null;
        act.recreate();
    }

    // ------------------------------------------------------------ preview

    /** A tiny phone screen in the theme: its background, pattern, a card, a button and the nav bar. */
    public static final class Prev extends View {
        final int idx;
        final boolean live;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path clip = new Path();
        final RectF r = new RectF();

        public Prev(Context c, int idx, boolean live) {
            super(c);
            this.idx = idx;
            this.live = live;
            setLayerType(LAYER_TYPE_HARDWARE, null);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            if (w <= 0 || h <= 0) return;
            int[] pal = Th.palette(idx);
            clip.reset();
            r.set(0, 0, w, h);
            clip.addRoundRect(r, 12 * d, 12 * d, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            try { Bg.paintTheme(c, w, h, idx, d * 0.55f, SystemClock.uptimeMillis(), !live, true); }
            catch (Throwable e) { c.drawColor(pal[0]); }
            // top bar text
            p.setShader(null);
            p.setColor(a(pal[5], 0xCC));
            r.set(9 * d, 9 * d, w * 0.42f, 14 * d); c.drawRoundRect(r, 3 * d, 3 * d, p);
            p.setColor(a(pal[8], 0xFF)); c.drawCircle(w - 22 * d, 11.5f * d, 2.6f * d, p);
            p.setColor(a(pal[5], 0x55));
            r.set(w - 18 * d, 9.5f * d, w - 9 * d, 13.5f * d); c.drawRoundRect(r, 2 * d, 2 * d, p);
            // card with three dots
            float cy = h * 0.30f;
            r.set(9 * d, cy, w - 9 * d, cy + h * 0.24f);
            p.setColor(a(pal[2], 0xE0)); c.drawRoundRect(r, 8 * d, 8 * d, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(pal[4]); c.drawRoundRect(r, 8 * d, 8 * d, p);
            p.setStyle(Paint.Style.FILL);
            int[] dots = {pal[8], Th.secondOf(idx), pal[12]};
            for (int k = 0; k < 3; k++) { p.setColor(dots[k]); c.drawCircle(r.left + (12 + k * 11) * d, r.centerY(), 3.6f * d, p); }
            p.setColor(a(pal[5], 0x66));
            RectF ln = new RectF(r.left + 46 * d, r.centerY() - 2 * d, r.right - 10 * d, r.centerY() + 2 * d);
            if (ln.width() > 0) c.drawRoundRect(ln, 2 * d, 2 * d, p);
            // accent button
            float by = cy + h * 0.24f + 8 * d;
            r.set(9 * d, by, w * 0.55f, by + 12 * d);
            p.setColor(pal[8]); c.drawRoundRect(r, 6 * d, 6 * d, p);
            // glass nav with the highlight dot
            r.set(7 * d, h - 20 * d, w - 7 * d, h - 6 * d);
            p.setColor(pal[13]); c.drawRoundRect(r, 7 * d, 7 * d, p);
            p.setColor(pal[12]); c.drawCircle(r.left + r.width() / 10, r.centerY(), 2.6f * d, p);
            p.setColor(a(pal[6], 0xAA));
            for (int k = 1; k < 5; k++) c.drawCircle(r.left + r.width() * (2 * k + 1) / 10, r.centerY(), 2.2f * d, p);
            c.restore();
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(pal[4]);
            r.set(0.5f * d, 0.5f * d, w - 0.5f * d, h - 0.5f * d); c.drawRoundRect(r, 12 * d, 12 * d, p);
            p.setStyle(Paint.Style.FILL);
            if (live && Bg.animated(Th.patternOf(idx))) postInvalidateOnAnimation();
        }
    }
}
