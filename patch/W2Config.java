package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.api.CarSnapshot;

/**
 * Settings for one widget of the second set: colour, background opacity and its buttons, with a
 * live preview. Opened when the widget is added (older Android) or from "Reconfigure" on a long press.
 */
public final class W2Config extends Activity {
    int wid, kind;
    int color, opacity;
    String[] buttons;
    FrameLayout preview;
    LinearLayout swatches, buttonRows;
    TextView opLabel;

    static final String[] KIND_NAMES = {"Range card", "Range & controls", "Quick pills", "Big battery", "Status card"};

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    TextView text(String s, float sp, int col, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(col);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return t;
    }

    TextView label(String s) {
        TextView t = text(Tr.ts(s).toUpperCase(java.util.Locale.getDefault()), 11, Th.MUTED, true);
        t.setLetterSpacing(Tr.rtl() ? 0f : 0.14f);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = dp(22); l.bottomMargin = dp(10);
        t.setLayoutParams(l);
        return t;
    }

    GradientDrawable round(int fill, float r, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(r));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Tr.init(this);
        Th.load(this);
        wid = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        // keep the widget even if this screen is closed without saving
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid));
        kind = Wid.kindOf(this, wid);
        if (wid == AppWidgetManager.INVALID_APPWIDGET_ID || kind < 0) { finish(); return; }
        color = Wid.color(this, wid);
        opacity = Wid.opacity(this, wid);
        buttons = new String[Wid.SLOTS[kind]];
        for (int i = 0; i < buttons.length; i++) buttons[i] = Wid.button(this, kind, wid, i);
        try {
            getWindow().setStatusBarColor(Th.BG);
            getWindow().setNavigationBarColor(Th.BG);
        } catch (Throwable ignored) {}

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(24), dp(20), dp(28));
        col.addView(text(Tr.ts("Widget settings"), 24, Th.TEXT, true));
        TextView sub = text(Tr.ts(KIND_NAMES[kind]), 14, Th.MUTED2, false);
        col.addView(sub);

        preview = new FrameLayout(this);
        preview.setBackground(round(Th.veil(0x0A), 22, Th.veil(0x14)));
        preview.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, dp(kind == 1 || kind == 2 ? 190 : 230));
        pl.topMargin = dp(18);
        col.addView(preview, pl);

        col.addView(label("Colour"));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        swatches = new LinearLayout(this);
        hs.addView(swatches);
        col.addView(hs);

        col.addView(label("Background opacity"));
        LinearLayout or = new LinearLayout(this);
        or.setGravity(Gravity.CENTER_VERTICAL);
        SeekBar sb = new SeekBar(this);
        sb.setMax(100 - 15);
        sb.setProgress(Math.round(opacity * 100 / 255f) - 15);
        sb.setProgressTintList(ColorStateList.valueOf(Th.ACCENT));
        sb.setThumbTintList(ColorStateList.valueOf(Th.ACCENT));
        or.addView(sb, new LinearLayout.LayoutParams(0, -2, 1f));
        opLabel = text("", 14, Th.TEXT, true);
        opLabel.setMinWidth(dp(48));
        opLabel.setGravity(Gravity.END);
        or.addView(opLabel);
        col.addView(or);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) { opacity = Math.round((p + 15) * 255 / 100f); refresh(); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });

        col.addView(label("Buttons"));
        buttonRows = new LinearLayout(this);
        buttonRows.setOrientation(LinearLayout.VERTICAL);
        buttonRows.setBackground(round(Th.veil(0x0C), 18, Th.veil(0x16)));
        col.addView(buttonRows);
        if (kind == 0 || kind >= 3) {
            TextView hint = text(Tr.ts("Set a button to None to hide it. With both set to None, the widget has no button row."), 12, Th.MUTED, false);
            hint.setPadding(dp(4), dp(8), dp(4), 0);
            col.addView(hint);
        }

        TextView save = text(Tr.ts("Save"), 16, Th.ON_ACCENT, true);
        save.setGravity(Gravity.CENTER);
        save.setPadding(dp(16), dp(15), dp(16), dp(15));
        save.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), round(Th.ACCENT, 100, 0), null));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = dp(26);
        col.addView(save, sl);
        save.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { save(); } });

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Th.BG);
        sv.setFillViewport(true);
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));
        setContentView(sv);
        refresh();
    }

    void save() {
        android.content.SharedPreferences.Editor e = Wid.sp(this).edit();
        e.putInt(wid + ":color", color).putInt(wid + ":opacity", opacity);
        for (int i = 0; i < buttons.length; i++) e.putString(wid + ":b" + i, buttons[i]);
        e.apply();
        Wid.redraw(this, wid);
        Notif.schedule(this);
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid));
        finish();
    }

    /** Applies the unsaved choices to a temporary copy and redraws the preview. */
    void refresh() {
        opLabel.setText(Math.round(opacity * 100 / 255f) + "%");
        // swatches
        swatches.removeAllViews();
        for (int i = 0; i < Wid.COLORS.length; i++) {
            final int idx = i;
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            View sw = new View(this);
            Wid.Look l = lookFor(i);
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{l.top, l.bottom});
            g.setShape(GradientDrawable.OVAL);
            g.setStroke(dp(i == color ? 3 : 1), i == color ? Th.ACCENT : Th.veil(0x33));
            sw.setBackground(g);
            cell.addView(sw, new LinearLayout.LayoutParams(dp(46), dp(46)));
            TextView t = text(Tr.ts(Wid.COLOR_NAMES[i]), 11, i == color ? Th.ACCENT : Th.MUTED2, i == color);
            t.setGravity(Gravity.CENTER);
            t.setMaxLines(2);
            cell.addView(t, new LinearLayout.LayoutParams(dp(68), -2));
            cell.setPadding(0, 0, dp(4), 0);
            cell.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { v.performHapticFeedback(1); color = idx; refresh(); } });
            swatches.addView(cell);
        }
        // button rows
        buttonRows.removeAllViews();
        for (int i = 0; i < buttons.length; i++) {
            final int slot = i;
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(16), dp(14), dp(14), dp(14));
            r.addView(text(Tr.ts("Button") + " " + (i + 1), 14, Th.MUTED2, false), new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(text(Tr.ts(Wid.ACTION_NAMES[Wid.actionIndex(buttons[i])]), 14, Th.TEXT, true));
            TextView chev = text("  ›", 18, Th.MUTED, false);
            if (Tr.rtl()) chev.setScaleX(-1f);
            r.addView(chev);
            r.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.veil(0x22)), null, round(0xFFFFFFFF, 18, 0)));
            r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { pick(slot); } });
            buttonRows.addView(r);
        }
        // live preview using the unsaved settings
        android.content.SharedPreferences p = Wid.sp(this);
        java.util.Map<String, ?> old = p.getAll();
        android.content.SharedPreferences.Editor e = p.edit();
        e.putInt(wid + ":color", color).putInt(wid + ":opacity", opacity);
        for (int i = 0; i < buttons.length; i++) e.putString(wid + ":b" + i, buttons[i]);
        e.commit();
        try {
            CarSnapshot s = null;
            try { s = CarRepo.INSTANCE.cached(this); } catch (Throwable ignored) {}
            View v = Wid.render(this, kind, wid, s).apply(this, preview);
            preview.removeAllViews();
            preview.addView(v, new FrameLayout.LayoutParams(kind == 1 || kind == 2 ? -1 : dp(170), -1, Gravity.CENTER));
        } catch (Throwable t) {
            preview.removeAllViews();
        }
        // put the saved values back until Save is tapped
        e = p.edit();
        for (String k : new String[]{"color", "opacity", "b0", "b1", "b2", "b3"}) {
            Object o = old.get(wid + ":" + k);
            if (o == null) e.remove(wid + ":" + k);
            else if (o instanceof Integer) e.putInt(wid + ":" + k, (Integer) o);
            else e.putString(wid + ":" + k, String.valueOf(o));
        }
        e.commit();
    }

    Wid.Look lookFor(int ci) {
        android.content.SharedPreferences p = Wid.sp(this);
        int was = p.getInt(wid + ":color", -1);
        p.edit().putInt(wid + ":color", ci).commit();
        Wid.Look l = Wid.look(this, kind, wid);
        if (was < 0) p.edit().remove(wid + ":color").commit(); else p.edit().putInt(wid + ":color", was).commit();
        return l;
    }

    void pick(final int slot) {
        final java.util.List<String> ids = new java.util.ArrayList<>();
        java.util.List<String> nl = new java.util.ArrayList<>();
        int sel = -1;
        for (int i = 0; i < Wid.ACTIONS.length; i++) {
            String a = Wid.ACTIONS[i];
            if (!Wid.offered(a) && !a.equals(buttons[slot])) continue;
            if (a.equals(buttons[slot])) sel = ids.size();
            ids.add(a);
            nl.add(Tr.ts(Wid.ACTION_NAMES[i]));
        }
        String[] names = nl.toArray(new String[0]);
        Tr.show(new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(Tr.ts("Button") + " " + (slot + 1))
            .setSingleChoiceItems(names, sel, new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) { buttons[slot] = ids.get(which); d.dismiss(); refresh(); } }));
    }
}
