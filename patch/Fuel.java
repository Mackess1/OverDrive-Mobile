package com.overdrive.remote.alive;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.overdrive.remote.api.CarSnapshot;

import org.json.JSONObject;

/** Fuel level and fuel-only range of plug-in hybrids. Hidden on electric cars. */
final class Fuel extends LinearLayout {
    static SharedPreferences sp() { return Units.app == null ? null : Units.app.getSharedPreferences("od_fuel", 0); }

    /** True once the car has said it is a DM-i since the app opened. A saved level alone never shows the bar. */
    static volatile boolean dmi;

    final StyleHome.Bar bar;
    final TextView value;

    Fuel(Context c) {
        super(c);
        setGravity(Gravity.CENTER_VERTICAL);
        addView(text(c, Tr.ts("Fuel"), Th.MUTED2));
        bar = new StyleHome.Bar(c, 8);
        LayoutParams lp = new LayoutParams(0, (int) Hooks.dp(this, 8), 1f);
        lp.setMarginStart((int) Hooks.dp(this, 10));
        lp.setMarginEnd((int) Hooks.dp(this, 10));
        addView(bar, lp);
        value = text(c, "", Th.TEXT);
        addView(value);
        setVisibility(GONE);
    }

    static TextView text(Context c, String s, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(13);
        t.setTextColor(color);
        return t;
    }

    void update(CarSnapshot s) {
        SharedPreferences p = sp();
        int pct = p == null || !dmi ? -1 : p.getInt("pct", -1), km = p == null ? -1 : p.getInt("km", -1);
        setVisibility(pct < 0 ? View.GONE : View.VISIBLE);
        if (pct < 0) return;
        bar.set(pct, pct <= 15 ? 0xFFFF6B6B : pct <= 30 ? Th.AMBER : Th.ACCENT, false);
        long d = Units.miles(s) ? Math.round(km * 0.621371) : km;
        value.setText(pct + "%" + (km > 0 ? " · " + d + " " + Units.distUnit(s) : ""));
    }
}
