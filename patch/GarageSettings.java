package com.overdrive.remote.alive;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** Home artwork preferences. Widgets always use the existing still picture. */
public final class GarageSettings {
    private GarageSettings() {}
    static final int[] COLORS = {0x727b86,0xe8ebef,0x18191f,0x9fa6aa,0x245794,0x8e1423,0x15524a,0xe6b744,0x18191f};
    static final int EVO_BLACK = 8;
    static final String[] NAMES = {"Graphite","Pearl white","Black","Silver","Ocean blue","Ruby red","Forest green","Sun yellow","Coxnificent Black"};
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("od_car", Context.MODE_PRIVATE); }
    static boolean enabled(Context c) {
        return prefs(c).getBoolean("home3d", !Car.imageFile(c).exists());
    }
    static int selection(Context c) {
        if (prefs(c).getBoolean("evoDecals", false) && "atto3evo".equals(VehicleStage.modelKey(c))) return EVO_BLACK;
        int i = prefs(c).getInt("paintIndex", 0);
        return i >= 0 && i < EVO_BLACK ? i : 0;
    }

    public static void add(LinearLayout parent) {
        final Context c = parent.getContext();
        final int unit = Math.round(48 * c.getResources().getDisplayMetrics().density);
        final Switch mode = new Switch(c);
        mode.setText(Tr.ts("3D car on Home"));
        mode.setTextColor(Th.TEXT);
        mode.setTextSize(16);
        mode.setChecked(enabled(c));
        mode.setMinHeight(unit);
        parent.addView(mode, new LinearLayout.LayoutParams(-1,-2));
        final TextView hint = new TextView(c);
        hint.setTextColor(Th.MUTED);
        hint.setTextSize(13);
        parent.addView(hint);
        final LinearLayout palette = new LinearLayout(c);
        palette.setOrientation(LinearLayout.VERTICAL);
        parent.addView(palette, new LinearLayout.LayoutParams(-1,-2));
        final boolean evo = "atto3evo".equals(VehicleStage.modelKey(c));
        final TextView[] chips = new TextView[evo ? COLORS.length : EVO_BLACK];
        final Runnable sync = new Runnable() {
            public void run() {
                int selected = selection(c);
                palette.setVisibility(mode.isChecked() ? View.VISIBLE : View.GONE);
                hint.setText(mode.isChecked() ? Tr.ts("3D paint") + " · " + Tr.ts(NAMES[selected])
                        : Tr.ts("Static picture on Home"));
                for (int i = 0; i < chips.length; i++) {
                    TextView chip = chips[i];
                    chip.setSelected(i == selected);
                    chip.setText((i == selected ? "\u2713" : "") + (i == EVO_BLACK ? "  " + NAMES[i] : ""));
                    chip.setContentDescription(Tr.ts(NAMES[i]));
                }
            }
        };
        for (int row = 0; row < (evo ? 3 : 2); row++) {
            LinearLayout line = new LinearLayout(c);
            palette.addView(line, new LinearLayout.LayoutParams(-1,unit));
            for (int col = 0; col < (row == 2 ? 1 : 4); col++) {
                final int index = 4*row + col;
                TextView chip = chips[index] = new TextView(c);
                chip.setGravity(Gravity.CENTER);
                chip.setTextSize(index == EVO_BLACK ? 15 : 20);
                chip.setTextColor(index==1 || index==3 || index==7 ? 0xff111111 : 0xffffffff);
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(0xff000000 | COLORS[index]);
                bg.setStroke(Math.max(1,unit/42),0x55999999);
                bg.setCornerRadius(unit/4);
                chip.setBackground(bg);
                chip.setFocusable(true);
                chip.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        SharedPreferences.Editor change = prefs(c).edit();
                        if (evo) change.putBoolean("evoDecals", index == EVO_BLACK);
                        if (index != EVO_BLACK) change.putInt("paintIndex", index);
                        change.apply();
                        sync.run();
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,-1,1f);
                lp.setMargins(unit/14,unit/10,unit/14,unit/10);
                line.addView(chip,lp);
            }
        }
        mode.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton v, boolean on) {
                prefs(c).edit().putBoolean("home3d",on).apply();
                sync.run();
            }
        });
        sync.run();
    }
}
