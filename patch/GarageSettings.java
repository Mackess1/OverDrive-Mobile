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
    static final int EVO_BLACK = 8, CUSTOM = 9;
    static final String[] NAMES = {"Graphite","Pearl white","Black","Silver","Ocean blue","Ruby red","Forest green","Sun yellow","Coxnificent Black"};
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("od_car", Context.MODE_PRIVATE); }
    static boolean enabled(Context c) {
        return prefs(c).getBoolean("home3d", !Car.imageFile(c).exists());
    }
    static int selection(Context c) {
        if (prefs(c).getBoolean("evoDecals", false) && "atto3evo".equals(VehicleStage.modelKey(c))) return EVO_BLACK;
        int i = prefs(c).getInt("paintIndex", 0);
        if (i == CUSTOM && prefs(c).contains("paintCustom")) return CUSTOM;
        return i >= 0 && i < EVO_BLACK ? i : 0;
    }
    static int color(Context c, int selected) {
        return selected == CUSTOM ? prefs(c).getInt("paintCustom", COLORS[0]) & 0xFFFFFF : COLORS[selected];
    }
    /** "#2C5D8A", "2c5d8a" or "#2C5D8A " as RGB, or -1 if it isn't a 6-digit colour code. */
    static int parse(String s) {
        s = s == null ? "" : s.trim();
        if (s.startsWith("#")) s = s.substring(1);
        return s.matches("[0-9a-fA-F]{6}") ? Integer.parseInt(s, 16) : -1;
    }
    static String hex(int rgb) { return String.format(java.util.Locale.ROOT, "#%06X", rgb & 0xFFFFFF); }
    static boolean light(int rgb) {
        return 0.299 * (rgb >> 16 & 255) + 0.587 * (rgb >> 8 & 255) + 0.114 * (rgb & 255) > 150;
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
        final TextView[] chips = new TextView[CUSTOM + 1];
        final Runnable sync = new Runnable() {
            public void run() {
                int selected = selection(c);
                palette.setVisibility(mode.isChecked() ? View.VISIBLE : View.GONE);
                hint.setText(mode.isChecked() ? Tr.ts("3D paint") + " · "
                        + (selected == CUSTOM ? hex(color(c, CUSTOM)) : Tr.ts(NAMES[selected]))
                        : Tr.ts("Static picture on Home"));
                for (int i = 0; i < chips.length; i++) {
                    TextView chip = chips[i];
                    if (chip == null) continue;
                    chip.setSelected(i == selected);
                    String mark = i == selected ? "\u2713" : "";
                    if (i == CUSTOM) {
                        boolean set = prefs(c).contains("paintCustom");
                        int rgb = color(c, CUSTOM);
                        ((GradientDrawable) chip.getBackground()).setColor(set ? 0xff000000 | rgb : Th.CARD);
                        chip.setTextColor(set && light(rgb) ? 0xff111111 : set ? 0xffffffff : Th.TEXT);
                        chip.setText(mark + (mark.isEmpty() ? "" : "  ") + Tr.ts("Custom colour") + (set ? "  " + hex(rgb) : ""));
                        chip.setContentDescription(Tr.ts("Custom colour") + (set ? " " + hex(rgb) : ""));
                    } else {
                        chip.setText(mark + (i == EVO_BLACK ? "  " + NAMES[i] : ""));
                        chip.setContentDescription(Tr.ts(NAMES[i]));
                    }
                }
            }
        };
        for (int row = 0; row < (evo ? 4 : 3); row++) {
            LinearLayout line = new LinearLayout(c);
            palette.addView(line, new LinearLayout.LayoutParams(-1,unit));
            for (int col = 0; col < (row >= 2 ? 1 : 4); col++) {
                final int index = row < 2 ? 4*row + col : row == 2 && evo ? EVO_BLACK : CUSTOM;
                TextView chip = chips[index] = new TextView(c);
                chip.setGravity(Gravity.CENTER);
                chip.setTextSize(index >= EVO_BLACK ? 15 : 20);
                chip.setTextColor(index==1 || index==3 || index==7 ? 0xff111111 : 0xffffffff);
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(0xff000000 | (index == CUSTOM ? 0 : COLORS[index]));
                bg.setStroke(Math.max(1,unit/42),0x55999999);
                bg.setCornerRadius(unit/4);
                chip.setBackground(bg);
                chip.setFocusable(true);
                chip.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        if (index == CUSTOM) { askCustom(c, sync); return; }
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

    /** Asks for the car's colour code, for example #2C5D8A, and shows it while typing. */
    static void askCustom(final Context c, final Runnable sync) {
        final android.widget.EditText in = new android.widget.EditText(c);
        in.setSingleLine(true);
        in.setHint("#2C5D8A");
        in.setTextColor(Th.TEXT);
        in.setHintTextColor(Th.MUTED);
        in.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        if (prefs(c).contains("paintCustom")) in.setText(hex(color(c, CUSTOM)));
        final View swatch = new View(c);
        final GradientDrawable sw = new GradientDrawable();
        sw.setCornerRadius(OdKit.dp(c, 10));
        sw.setStroke(Math.max(1, OdKit.dp(c, 1)), 0x55999999);
        swatch.setBackground(sw);
        final Runnable show = new Runnable() { public void run() {
            int rgb = parse(in.getText().toString());
            sw.setColor(rgb < 0 ? Th.CARD : 0xff000000 | rgb);
        } };
        in.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
            public void onTextChanged(CharSequence s, int a, int b, int n) { show.run(); }
            public void afterTextChanged(android.text.Editable e) {}
        });
        show.run();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = OdKit.dp(c, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        TextView note = new TextView(c);
        note.setText(Tr.ts("Type your car's colour code, for example #2C5D8A."));
        note.setTextColor(Th.MUTED);
        note.setTextSize(13);
        box.addView(note);
        box.addView(in, new LinearLayout.LayoutParams(-1, -2));
        box.addView(swatch, new LinearLayout.LayoutParams(-1, OdKit.dp(c, 44)));
        final android.app.AlertDialog d = Tr.show(new android.app.AlertDialog.Builder(c, CarPage.THEME)
                .setTitle(Tr.ts("Custom colour")).setView(box)
                .setNegativeButton(Tr.ts("Cancel"), null).setPositiveButton(Tr.ts("Save"), null));
        // Replaces the default click so a wrong code keeps the dialog open.
        d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                int rgb = parse(in.getText().toString());
                if (rgb < 0) { in.setError(Tr.ts("Use 6 digits, like #2C5D8A")); return; }
                SharedPreferences.Editor change = prefs(c).edit().putInt("paintCustom", rgb).putInt("paintIndex", CUSTOM);
                if ("atto3evo".equals(VehicleStage.modelKey(c))) change.putBoolean("evoDecals", false);
                change.apply();
                sync.run();
                d.dismiss();
            }
        });
    }
}
