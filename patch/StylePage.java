package com.overdrive.remote.alive;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.ux.Page;

/** Home style picker: a live preview of each layout in your theme; tap to use it. */
public final class StylePage extends Page {
    final MainActivity act;
    final int startScroll;
    ScrollView scroll;

    public StylePage(MainActivity host) { this(host, 0); }
    public StylePage(MainActivity host, int y) { super(host); act = host; startScroll = y; }

    @Override public String getTitle() { return Tr.ts("Home style"); }

    int dp(float v) { return (int) (v * act.getResources().getDisplayMetrics().density + 0.5f); }

    TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return t;
    }

    @Override public View build() {
        scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(6), dp(16), dp(120));
        TextView intro = text(Tr.ts("Styles change the layout of Home. Themes change the colours: every style works with every theme."), 13.5f, Th.MUTED2, false);
        col.addView(intro, new LinearLayout.LayoutParams(-1, -2));
        int cur = Sty.get(act);
        for (int i = 0; i < Sty.NAMES.length; i += 2) {
            LinearLayout line = new LinearLayout(act);
            line.setBaselineAligned(false);
            for (int k = 0; k < 2; k++) {
                View cell = i + k < Sty.NAMES.length ? card(i + k, cur) : new View(act);
                LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
                if (k == 1) cl.setMarginStart(dp(12));
                line.addView(cell, cl);
            }
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, -2);
            ll.topMargin = dp(i == 0 ? 16 : 12);
            col.addView(line, ll);
        }
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));
        scroll.post(new Runnable() { public void run() { scroll.scrollTo(0, startScroll); } });
        return scroll;
    }

    View card(final int idx, int cur) {
        boolean sel = idx == cur;
        LinearLayout c = new LinearLayout(act);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(8), dp(8), dp(8), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(20));
        g.setColor(sel ? ((Th.ACCENT & 0x00FFFFFF) | 0x1C000000) : Th.veil(0x0A));
        g.setStroke(dp(sel ? 2 : 1), sel ? Th.ACCENT : Th.veil(0x1A));
        c.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.veil(0x22)), g, null));
        c.addView(new Sty.Prev(act, idx), new LinearLayout.LayoutParams(-1, dp(250)));
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(text(Tr.ts(Sty.NAMES[idx]), 15, sel ? Th.ACCENT : Th.TEXT, true), new LinearLayout.LayoutParams(0, -2, 1f));
        if (sel) row.addView(text("✓", 15, Th.ACCENT, true));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.topMargin = dp(10);
        rl.setMarginStart(dp(4)); rl.setMarginEnd(dp(4));
        c.addView(row, rl);
        TextView d = text(Tr.ts(Sty.DESCS[idx]), 12, Th.MUTED, false);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2);
        dl.topMargin = dp(4);
        dl.setMarginStart(dp(4)); dl.setMarginEnd(dp(4));
        c.addView(d, dl);
        c.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (idx == Sty.get(act)) return;
            v.performHapticFeedback(1);
            Sty.set(act, idx);
            Hooks.reopen = Hooks.REOPEN_STYLES;
            Hooks.reopenScroll = scroll.getScrollY();
            Hooks.statusText = null; Hooks.statusDot = null;
            act.recreate();
        } });
        return c;
    }
}
