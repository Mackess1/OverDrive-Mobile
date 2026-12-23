package com.overdrive.remote.alive;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.TextView;

import com.overdrive.remote.pages.ClimatePage;

import java.lang.reflect.Method;

/** The three buttons under the temperature on Climate (Cool, Comfort, Warm): hold one to change its name and temperature. */
public final class ClimatePresets {
    private ClimatePresets() {}

    /** The range Climate itself accepts. */
    static final int MIN = 17, MAX = 33;
    private static final String[] NAMES = {"Cool", "Comfort", "Warm"};
    private static final int[] TEMPS = {18, 22, 26};

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("od_ui", 0); }
    static String name(Context c, int i) { String s = sp(c).getString("presetName" + i, ""); return s.isEmpty() ? Tr.ts(NAMES[i]) : s; }
    static int temp(Context c, int i) { return clamp(sp(c).getInt("presetTemp" + i, TEMPS[i])); }
    static int clamp(int t) { return Math.max(MIN, Math.min(MAX, t)); }

    /** ClimatePage.dialCard, for each button before it goes into its row. */
    public static void chip(final ClimatePage page, final LinearLayout row, View v) {
        final int i = row.getChildCount();
        if (i >= NAMES.length || !(v instanceof TextView)) return;
        final TextView b = (TextView) v;
        final Context c = b.getContext();
        label(b, i);
        b.setOnClickListener(x -> {
            try {
                Method set = ClimatePage.class.getDeclaredMethod("setTemp", int.class);
                set.setAccessible(true);
                set.invoke(page, temp(c, i));
            } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        });
        b.setOnLongClickListener(x -> { edit(b, i); return true; });
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (i == NAMES.length - 1) row.post(() -> {
            // Long names share the width instead of pushing the last button off the card.
            for (int k = 0; k < row.getChildCount(); k++) ((LinearLayout.LayoutParams) row.getChildAt(k).getLayoutParams()).weight = 1;
            ViewGroup card = (ViewGroup) row.getParent();
            if (card == null) return;
            TextView hint = OdKit.cap(c, "Hold a button to change it.");
            hint.setGravity(Gravity.CENTER);
            card.addView(hint, card.indexOfChild(row) + 1, OdKit.lpTop(c, -1, -2, 8));
        });
    }

    /** In °C, like the big temperature on this page. */
    private static void label(TextView b, int i) { b.setText(name(b.getContext(), i) + " " + temp(b.getContext(), i) + "°"); }

    private static void edit(final TextView b, final int i) {
        final Context c = b.getContext();
        LinearLayout l = OdKit.col(c);
        l.setPadding(OdKit.dp(c, 22), OdKit.dp(c, 8), OdKit.dp(c, 22), 0);
        final EditText name = new EditText(c);
        name.setSingleLine(true);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});
        name.setHint(Tr.ts("Name"));
        name.setText(name(c, i));
        l.addView(name);
        final NumberPicker t = new NumberPicker(c);
        String[] shown = new String[MAX - MIN + 1];
        for (int k = 0; k < shown.length; k++) shown[k] = (MIN + k) + "°";
        t.setMinValue(MIN);
        t.setMaxValue(MAX);
        t.setDisplayedValues(shown);
        t.setWrapSelectorWheel(false);
        t.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS); // turn it, don't type
        t.setValue(temp(c, i));
        l.addView(t, OdKit.lpTop(c, -1, -2, 8));
        Tr.show(new AlertDialog.Builder(c, CarPage.THEME).setTitle("Change this button").setView(l)
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Reset", (d, w) -> {
                sp(c).edit().remove("presetName" + i).remove("presetTemp" + i).apply();
                label(b, i);
            })
            .setPositiveButton("Save", (d, w) -> {
                String s = name.getText().toString().trim();
                // An untouched name keeps following the app's language.
                sp(c).edit().putString("presetName" + i, s.equals(Tr.ts(NAMES[i])) ? "" : s).putInt("presetTemp" + i, t.getValue()).apply();
                label(b, i);
            }));
    }
}
