package com.overdrive.remote.alive;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.ux.Page;

import java.util.Locale;

/**
 * Build your own theme: background colour, gradient or photo; accent, second and highlight
 * colours; any pattern with adjustable strength; text colour; glow. A live preview at the top
 * shows every change; Apply saves it and switches the app to it.
 */
public final class CustomThemePage extends Page {
    final MainActivity act;
    ScrollView scroll;
    LinearLayout body;
    ThemePage.Prev preview;
    boolean applied;

    public CustomThemePage(MainActivity host) {
        super(host);
        act = host;
        Th.Custom.load(host);
    }

    @Override public String getTitle() { return Tr.ts("Custom theme"); }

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
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        preview = new ThemePage.Prev(act, Th.CUSTOM, true);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(dp(170), dp(210));
        pl.gravity = Gravity.CENTER_HORIZONTAL;
        pl.topMargin = dp(4); pl.bottomMargin = dp(8);
        root.addView(preview, pl);
        scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), 0, dp(16), dp(130));
        scroll.addView(body, new ViewGroup.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        compose();
        return root;
    }

    @Override public void onHidden() {
        if (!applied) Th.Custom.load(act); // drop unsaved edits
        PickActivity.onPicked = null;
    }

    void refresh() {
        final int y = scroll.getScrollY();
        body.removeAllViews();
        compose();
        preview.invalidate();
        scroll.post(new Runnable() { public void run() { scroll.scrollTo(0, y); } });
    }

    // ------------------------------------------------------------ layout

    void compose() {
        LinearLayout start = section("Start from");
        LinearLayout sr = new LinearLayout(act);
        TextView copy = pill(Tr.ts("Copy the current theme"), false);
        copy.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            Th.Custom.from(Th.current == Th.CUSTOM ? 0 : Th.current); refresh(); } });
        sr.addView(copy);
        start.addView(sr);

        // background
        LinearLayout bgS = section("Background");
        final int mode = Th.Custom.image ? 2 : Th.Custom.gradient ? 1 : 0;
        bgS.addView(segmented(new String[]{"Solid", "Gradient", "Photo"}, mode, new Pick() { public void pick(int i) {
            Th.Custom.image = i == 2;
            Th.Custom.gradient = i == 1;
            if (i == 2 && Bg.image == null) Bg.loadImage(act);
            refresh();
        } }));
        if (mode == 0) bgS.addView(colorRow("Colour", Th.Custom.top, new Pick() { public void pick(int c) { Th.Custom.top = c; Th.Custom.bottom = c; refresh(); } }));
        if (mode == 1) {
            bgS.addView(colorRow("Top", Th.Custom.top, new Pick() { public void pick(int c) { Th.Custom.top = c; refresh(); } }));
            bgS.addView(colorRow("Bottom", Th.Custom.bottom, new Pick() { public void pick(int c) { Th.Custom.bottom = c; refresh(); } }));
        }
        if (mode == 2) {
            TextView choose = pill(Tr.ts(Bg.imageFile(act).exists() ? "Change photo" : "Choose photo"), true);
            choose.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                PickActivity.onPicked = new Runnable() { public void run() { Th.Custom.image = true; refresh(); } };
                act.startActivity(new Intent(act, PickActivity.class));
            } });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
            cl.topMargin = dp(10);
            bgS.addView(choose, cl);
            bgS.addView(colorRow("Tint", Th.Custom.top, new Pick() { public void pick(int c) { Th.Custom.top = c; Th.Custom.bottom = c; refresh(); } }));
            bgS.addView(slider("Darken photo", Th.Custom.dim, 0, 90, "%", new Pick() { public void pick(int v) { Th.Custom.dim = v; preview.invalidate(); } }));
            bgS.addView(toggle("Blur photo", Th.Custom.blur, new Pick() { public void pick(int v) { Th.Custom.blur = v == 1; Bg.loadImage(act); preview.invalidate(); } }));
        }

        LinearLayout colS = section("Colours");
        colS.addView(colorRow("Accent", Th.Custom.accent, new Pick() { public void pick(int c) { Th.Custom.accent = c; refresh(); } }));
        colS.addView(colorRow("Second colour", Th.Custom.second, new Pick() { public void pick(int c) { Th.Custom.second = c; refresh(); } }));
        colS.addView(colorRow("Highlight", Th.Custom.highlight, new Pick() { public void pick(int c) { Th.Custom.highlight = c; refresh(); } }));

        LinearLayout patS = section("Pattern");
        final HorizontalScrollView hs = new HorizontalScrollView(act);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout pr = new LinearLayout(act);
        for (int i = 0; i < Bg.ALL.length; i++) {
            final int pat = Bg.ALL[i];
            boolean sel = Th.Custom.pattern == pat;
            LinearLayout tile = new LinearLayout(act);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setPadding(dp(4), dp(4), dp(4), dp(6));
            tile.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.veil(0x22)),
                ThemePage.round(sel ? ThemePage.a(Th.ACCENT, 0x1C) : 0, dp(14), dp(sel ? 2 : 1), sel ? Th.ACCENT : Th.veil(0x16)), null));
            tile.addView(new PatTile(act, pat), new LinearLayout.LayoutParams(dp(64), dp(64)));
            TextView n = text(Tr.ts(Bg.name(pat)), 11, sel ? Th.ACCENT : Th.MUTED2, true);
            n.setMaxLines(1);
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
            nl.topMargin = dp(4);
            tile.addView(n, nl);
            tile.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { Th.Custom.pattern = pat; refresh(); } });
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(dp(80), -2);
            if (i > 0) tl.setMarginStart(dp(8));
            pr.addView(tile, tl);
        }
        hs.addView(pr);
        patS.addView(hs);
        final int selIdx = indexOf(Bg.ALL, Th.Custom.pattern);
        hs.post(new Runnable() { public void run() { scrollTileIntoView(hs, selIdx); } });
        if (Th.Custom.pattern != Bg.NONE)
            patS.addView(slider("Strength", Th.Custom.strength, 20, 160, "%", new Pick() { public void pick(int v) { Th.Custom.strength = v; preview.invalidate(); } }));

        LinearLayout txS = section("Text");
        txS.addView(segmented(new String[]{"Auto", "Light text", "Dark text"}, Th.Custom.text, new Pick() { public void pick(int i) { Th.Custom.text = i; refresh(); } }));
        if (!Th.Custom.image)
            txS.addView(toggle("Soft glow", Th.Custom.orbs, new Pick() { public void pick(int v) { Th.Custom.orbs = v == 1; preview.invalidate(); } }));

        TextView apply = pill(Tr.ts("Apply theme"), true);
        apply.setTextSize(16);
        apply.setPadding(dp(18), dp(15), dp(18), dp(15));
        apply.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (Th.Custom.image && !Bg.imageFile(act).exists()) {
                Toast.makeText(act, Tr.ts("Choose a photo first"), Toast.LENGTH_SHORT).show();
                return;
            }
            applied = true;
            Th.Custom.save(act);
            Th.save(act, Th.CUSTOM);
            Hooks.reopen = Hooks.REOPEN_CUSTOM;
            Hooks.statusText = null; Hooks.statusDot = null;
            act.recreate();
        } });
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, -2);
        al.topMargin = dp(24);
        body.addView(apply, al);
    }

    static int indexOf(int[] a, int v) { for (int i = 0; i < a.length; i++) if (a[i] == v) return i; return 0; }

    void scrollTileIntoView(HorizontalScrollView hs, int i) {
        try {
            View t = ((ViewGroup) hs.getChildAt(0)).getChildAt(i);
            hs.scrollTo(Math.max(0, t.getLeft() - (hs.getWidth() - t.getWidth()) / 2), 0);
        } catch (Throwable ignored) {}
    }

    interface Pick { void pick(int v); }

    LinearLayout section(String title) {
        TextView h = text(Tr.ts(title).toUpperCase(Locale.getDefault()), 12, Th.MUTED2, true);
        h.setLetterSpacing(Tr.rtl() ? 0f : 0.12f);
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(h, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(14));
        card.setBackground(ThemePage.round(Th.CARD, dp(20), dp(1), Th.STROKE));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
        cl.topMargin = dp(8);
        box.addView(card, cl);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = dp(18);
        body.addView(box, bl);
        return card;
    }

    TextView pill(String s, boolean filled) {
        TextView t = text(s, 14, filled ? Th.ON_ACCENT : Th.ACCENT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(11), dp(16), dp(11));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.veil(0x22)),
            ThemePage.round(filled ? Th.ACCENT : 0, dp(100), filled ? 0 : dp(1), ThemePage.a(Th.ACCENT, 0x88)), null));
        return t;
    }

    View segmented(String[] labels, int sel, final Pick cb) {
        LinearLayout row = new LinearLayout(act);
        row.setPadding(dp(3), dp(3), dp(3), dp(3));
        row.setBackground(ThemePage.round(Th.veil(0x0C), dp(100), dp(1), Th.veil(0x16)));
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView t = text(Tr.ts(labels[i]), 13, i == sel ? Th.ON_ACCENT : Th.MUTED2, true);
            t.setGravity(Gravity.CENTER);
            t.setMaxLines(1);
            t.setPadding(dp(6), dp(9), dp(6), dp(9));
            if (i == sel) t.setBackground(ThemePage.round(Th.ACCENT, dp(100), 0, 0));
            t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (idx != -1) cb.pick(idx); } });
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        return row;
    }

    View colorRow(String label, final int color, final Pick cb) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(12), 0, dp(2));
        row.addView(text(Tr.ts(label), 15, Th.TEXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView hex = text(hex(color), 13, Th.MUTED2, false);
        hex.setTypeface(Typeface.MONOSPACE);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-2, -2);
        hl.setMarginEnd(dp(10));
        row.addView(hex, hl);
        View sw = new View(act);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        g.setStroke(dp(2), Th.veil(0x40));
        sw.setBackground(g);
        row.addView(sw, new LinearLayout.LayoutParams(dp(34), dp(34)));
        row.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            ColorPick.show(act, Tr.ts(label), color, new ColorPick.Done() { public void done(int c) { cb.pick(c); } });
        } });
        return row;
    }

    View slider(String label, int value, final int min, int max, final String unit, final Pick cb) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(12), 0, 0);
        LinearLayout top = new LinearLayout(act);
        top.addView(text(Tr.ts(label), 15, Th.TEXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView val = text(value + unit, 13, Th.MUTED2, false);
        top.addView(val);
        box.addView(top);
        SeekBar sb = new SeekBar(act);
        sb.setMax(max - min);
        sb.setProgress(value - min);
        sb.setProgressTintList(ColorStateList.valueOf(Th.ACCENT));
        sb.setThumbTintList(ColorStateList.valueOf(Th.ACCENT));
        sb.setProgressBackgroundTintList(ColorStateList.valueOf(Th.veil(0x40)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) { val.setText((p + min) + unit); if (user) cb.pick(p + min); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        box.addView(sb, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }

    View toggle(String label, boolean on, final Pick cb) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(12), 0, 0);
        row.addView(text(Tr.ts(label), 15, Th.TEXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
        final Switch s = new Switch(act);
        s.setChecked(on);
        s.setThumbTintList(ColorStateList.valueOf(Th.ACCENT));
        s.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton b, boolean v) { cb.pick(v ? 1 : 0); }
        });
        row.addView(s);
        return row;
    }

    static String hex(int c) { return String.format("#%06X", c & 0xFFFFFF); }

    /** A pattern sample in the custom theme's colours. */
    static final class PatTile extends View {
        final int pat;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path clip = new Path();
        PatTile(Context c, int pat) { super(c); this.pat = pat; }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            int[] pal = Th.Custom.palette();
            clip.reset();
            clip.addRoundRect(new RectF(0, 0, w, h), 10 * d, 10 * d, Path.Direction.CW);
            c.save(); c.clipPath(clip);
            p.setShader(new android.graphics.LinearGradient(0, 0, 0, h, pal[15], pal[16], android.graphics.Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p); p.setShader(null);
            Bg.base = pal[0];
            if (pat == Bg.NONE) {
                p.setColor(ThemePage.a(pal[5], 0x88)); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d);
                c.drawLine(w * 0.3f, h * 0.3f, w * 0.7f, h * 0.7f, p); p.setStyle(Paint.Style.FILL);
            } else try { Bg.draw(c, w, h, pat, pal[8], Th.Custom.second, pal[12], pal[5], 1.3f, d * 0.6f, android.os.SystemClock.uptimeMillis(), true); } catch (Throwable ignored) {}
            c.restore();
            if (Bg.animated(pat) && pat == Th.Custom.pattern) postInvalidateDelayed(40);
        }
    }

    // ------------------------------------------------------------ colour picker

    static final class ColorPick {
        interface Done { void done(int c); }

        static final int[] PRESETS = {
            0xFF000000, 0xFF1C1C22, 0xFF37474F, 0xFF9E9E9E, 0xFFF5F5F5, 0xFFFFFFFF, 0xFFF6F1E7, 0xFF795548,
            0xFFFF3B30, 0xFFFF6D00, 0xFFFFB300, 0xFFFFEB3B, 0xFFC6FF3D, 0xFF00E676, 0xFF1DE9B6, 0xFF5EEAD4,
            0xFF00E5FF, 0xFF29B6F6, 0xFF2962FF, 0xFF651FFF, 0xFFB388FF, 0xFFEA80FC, 0xFFFF4081, 0xFFFF8A80,
            0xFF0B1C22, 0xFF0A1220, 0xFF120E1E, 0xFF13231A, 0xFF1A0A1F, 0xFF24070F, 0xFF14100D, 0xFF04050C,
        };

        static void show(final android.app.Activity act, String title, int start, final Done done) {
            final float dpx = act.getResources().getDisplayMetrics().density;
            final float[] hsv = new float[3];
            Color.colorToHSV(start, hsv);
            final int[] cur = {start};
            LinearLayout box = new LinearLayout(act);
            box.setOrientation(LinearLayout.VERTICAL);
            int pad = (int) (20 * dpx);
            box.setPadding(pad, (int) (8 * dpx), pad, 0);
            final View sw = new View(act);
            final GradientDrawable swg = new GradientDrawable();
            swg.setCornerRadius(14 * dpx);
            swg.setColor(start);
            sw.setBackground(swg);
            box.addView(sw, new LinearLayout.LayoutParams(-1, (int) (54 * dpx)));
            final EditText hexE = new EditText(act);
            hexE.setText(hex(start));
            hexE.setTypeface(Typeface.MONOSPACE);
            hexE.setSingleLine(true);
            hexE.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
            hexE.setTextColor(0xFFEFEFEF);
            box.addView(hexE, new LinearLayout.LayoutParams(-1, -2));
            final SeekBar[] bars = new SeekBar[3];
            final boolean[] lock = {false};
            final Runnable fromHsv = new Runnable() { public void run() {
                cur[0] = Color.HSVToColor(hsv);
                swg.setColor(cur[0]);
                lock[0] = true; hexE.setText(hex(cur[0])); hexE.setSelection(hexE.getText().length()); lock[0] = false;
            } };
            // presets
            LinearLayout grid = new LinearLayout(act);
            grid.setOrientation(LinearLayout.VERTICAL);
            for (int r = 0; r < PRESETS.length / 8; r++) {
                LinearLayout line = new LinearLayout(act);
                for (int k = 0; k < 8; k++) {
                    final int c = PRESETS[r * 8 + k];
                    View dot = new View(act);
                    GradientDrawable g = new GradientDrawable();
                    g.setShape(GradientDrawable.OVAL);
                    g.setColor(c);
                    g.setStroke((int) dpx, 0x55FFFFFF);
                    dot.setBackground(g);
                    dot.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                        Color.colorToHSV(c, hsv);
                        bars[0].setProgress((int) hsv[0]); bars[1].setProgress((int) (hsv[1] * 100)); bars[2].setProgress((int) (hsv[2] * 100));
                        fromHsv.run();
                    } });
                    int s = (int) (28 * dpx);
                    LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, s, 1f);
                    l.setMargins((int) (3 * dpx), (int) (3 * dpx), (int) (3 * dpx), (int) (3 * dpx));
                    line.addView(dot, l);
                }
                grid.addView(line, new LinearLayout.LayoutParams(-1, -2));
            }
            LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, -2);
            gl.topMargin = (int) (6 * dpx);
            box.addView(grid, gl);
            // hue / saturation / brightness
            String[] names = {Tr.ts("Hue"), Tr.ts("Saturation"), Tr.ts("Brightness")};
            int[] maxes = {360, 100, 100};
            int[] vals = {(int) hsv[0], (int) (hsv[1] * 100), (int) (hsv[2] * 100)};
            for (int i = 0; i < 3; i++) {
                final int idx = i;
                TextView t = new TextView(act);
                t.setText(names[i]);
                t.setTextColor(0xFFBBBBBB);
                t.setTextSize(12);
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
                tl.topMargin = (int) (10 * dpx);
                box.addView(t, tl);
                SeekBar sb = new SeekBar(act);
                sb.setMax(maxes[i]);
                sb.setProgress(vals[i]);
                if (i == 0) {
                    GradientDrawable rb = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000});
                    rb.setCornerRadius(6 * dpx);
                    rb.setSize(-1, (int) (8 * dpx));
                    sb.setProgressDrawable(rb);
                }
                sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                    public void onProgressChanged(SeekBar s, int p, boolean user) {
                        if (!user) return;
                        if (idx == 0) hsv[0] = p; else if (idx == 1) hsv[1] = p / 100f; else hsv[2] = p / 100f;
                        fromHsv.run();
                    }
                    public void onStartTrackingTouch(SeekBar s) {}
                    public void onStopTrackingTouch(SeekBar s) {}
                });
                bars[i] = sb;
                box.addView(sb, new LinearLayout.LayoutParams(-1, -2));
            }
            hexE.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b, int c) {}
                public void afterTextChanged(Editable e) {
                    if (lock[0]) return;
                    String s = e.toString().trim();
                    if (!s.startsWith("#")) s = "#" + s;
                    if (s.length() != 7) return;
                    try {
                        int c = Color.parseColor(s);
                        cur[0] = c; swg.setColor(c);
                        Color.colorToHSV(c, hsv);
                        bars[0].setProgress((int) hsv[0]); bars[1].setProgress((int) (hsv[1] * 100)); bars[2].setProgress((int) (hsv[2] * 100));
                    } catch (Throwable ignored) {}
                }
            });
            ScrollView sv = new ScrollView(act);
            sv.addView(box);
            Tr.show(new AlertDialog.Builder(act, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(title)
                .setView(sv)
                .setPositiveButton(Tr.ts("Done"), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { done.done(cur[0] | 0xFF000000); } })
                .setNegativeButton(Tr.ts("Cancel"), null));
        }
    }
}
