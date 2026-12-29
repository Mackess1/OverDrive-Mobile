package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.Dialog;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.widget.BatteryWidget;
import com.overdrive.remote.widget.ControlsWidget;
import com.overdrive.remote.widget.StatusWidget;
import com.overdrive.remote.widget.WidgetStyle;
import com.overdrive.remote.widget.Widgets;

import static com.overdrive.remote.alive.OdKit.*;

/** One draft per screen. Only Save writes widget settings. */
public final class W2Config extends Activity {
    static final String[] KIND_NAMES = {"Range card", "Range & controls", "Quick pills", "Big battery", "Status card", "Charging card"};
    int wid, kind, color, opacity, layout;
    WidgetStyle style;
    String[] buttons, colors;
    CarSnapshot snapshot;
    FrameLayout preview;
    GridLayout swatches;
    LinearLayout buttonRows;
    TextView opLabel;

    int dp(float n) { return OdKit.dp(this, n); }

    boolean loadWidget() {
        kind = Wid.kindOf(this, wid);
        if (kind >= 0) {
            colors = Wid.COLOR_NAMES;
            color = Wid.color(this, wid);
            opacity = Wid.opacity(this, wid);
            buttons = new String[Wid.SLOTS[kind]];
            for (int i = 0; i < buttons.length; i++) buttons[i] = Wid.button(this, kind, wid, i);
        } else {
            String name = ControlsWidget.class.getName();
            if (wid != 0) {
                AppWidgetProviderInfo info = AppWidgetManager.getInstance(this).getAppWidgetInfo(wid);
                if (info == null) return false;
                name = info.provider.getClassName();
            }
            boolean battery = BatteryWidget.class.getName().equals(name);
            if (battery) layout = Wid.layout(this, "widget_battery");
            else if (ControlsWidget.class.getName().equals(name)) layout = Wid.layout(this, "widget_controls");
            else if (StatusWidget.class.getName().equals(name)) layout = Wid.layout(this, "widget_status");
            else return false;
            style = new WidgetStyle(this, wid);
            colors = WidgetStyle.Companion.getColorNames();
            color = Math.max(0, Math.min(colors.length - 1, style.getColor()));
            opacity = style.getOpacity();
            buttons = new String[battery ? 0 : 4];
            for (int i = 0; i < buttons.length; i++) buttons[i] = style.action(i);
        }
        return true;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Tr.init(this);
        Th.load(this);
        wid = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
        if (wid < 0 || !loadWidget()) { finish(); return; }
        // Keep newly added widgets even when the draft is discarded.
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid));
        try { snapshot = CarRepo.INSTANCE.cached(this); } catch (Throwable ignored) {}
        getWindow().setStatusBarColor(Th.BG);
        getWindow().setNavigationBarColor(Th.BG);
        LinearLayout root = col(this);
        root.setLayoutDirection(Tr.rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        root.setBackgroundColor(Th.BG);
        root.setPadding(dp(16), dp(12), dp(16), dp(10));
        root.addView(num(this, Tr.ts("Widget settings"), 23, Th.TEXT));
        root.addView(cap(this, Tr.ts(kind >= 0 ? KIND_NAMES[kind] : wid == 0
            ? "Defaults for widgets without individual settings" : "Customize this widget")), lpTop(this, -1, -2, 3));

        preview = new FrameLayout(this);
        preview.setBackground(border(Th.SURFACE, Th.STROKE));
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        int height = Math.min(wide() ? 184 : 220, getResources().getConfiguration().screenHeightDp / 3);
        root.addView(preview, lpTop(this, -1, dp(height), 10));
        preview.addOnLayoutChangeListener((v, l, t, r, bottom, ol, ot, or, ob) -> {
            if (r - l != or - ol || bottom - t != ob - ot) preview.post(this::refresh);
        });

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = col(this);
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout palette = card(content, "Colour");
        swatches = new GridLayout(this);
        swatches.setColumnCount(Math.max(3, (getResources().getConfiguration().screenWidthDp - 64) / 76));
        palette.addView(swatches, lpTop(this, -1, -2, 2));
        for (int i = 0; i < colors.length; i++) addSwatch(i);
        selectColor(color);

        LinearLayout alpha = card(content, "Background opacity");
        LinearLayout controls = row(this);
        SeekBar slider = new SeekBar(this);
        slider.setContentDescription(Tr.ts("Background opacity"));
        int min = style == null ? 16 : 0;
        slider.setMax(100 - min);
        slider.setProgress(percent() - min);
        slider.setProgressTintList(ColorStateList.valueOf(Th.ACCENT));
        slider.setThumbTintList(ColorStateList.valueOf(Th.ACCENT));
        controls.addView(slider, new LinearLayout.LayoutParams(0, dp(48), 1));
        opLabel = num(this, "", 16, Th.ACCENT);
        opLabel.setGravity(Gravity.END);
        opLabel.setMinWidth(dp(54));
        controls.addView(opLabel);
        alpha.addView(controls);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (!user) return;
                opacity = style != null ? p : p == 0 ? 40 : Math.round((p + min) * 255 / 100f);
                refresh();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });

        if (buttons.length > 0) {
            buttonRows = card(content, "Buttons");
            for (int i = 0; i < buttons.length; i++) addButton(i);
            if (kind == 0 || kind >= 3)
                buttonRows.addView(cap(this, Tr.ts("Set a button to None to hide it. With both set to None, the widget has no button row.")),
                    lpTop(this, -1, -2, 8));
        }
        LinearLayout footer = row(this);
        footer.addView(button(this, Tr.ts("Cancel"), false, v -> finish()), weight(this, 0));
        footer.addView(button(this, Tr.ts("Save"), true, v -> save()), weight(this, 12));
        root.addView(footer, lpTop(this, -1, -2, 10));
        setContentView(root);
        Insets.fit(this);
    }

    GradientDrawable border(int fill, int stroke) {
        GradientDrawable g = outline(this, fill, stroke, 20);
        g.setStroke(1, stroke);
        return g;
    }

    LinearLayout card(LinearLayout parent, String title) {
        LinearLayout card = panel(this, 16);
        card.setBackground(border(Th.CARD, Th.STROKE));
        card.addView(num(this, Tr.ts(title), 16, Th.TEXT));
        parent.addView(card, lpTop(this, -1, -2, 12));
        return card;
    }

    void addSwatch(int i) {
        LinearLayout cell = col(this);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        int[] stops;
        if (style != null) stops = WidgetStyle.Companion.getPalettes()[i];
        else {
            Wid.Look look = Wid.lookForColor(this, kind, i);
            stops = new int[]{look.top, look.bottom};
        }
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, stops);
        g.setShape(GradientDrawable.OVAL);
        View dot = new View(this);
        dot.setBackground(g);
        cell.addView(dot, dp(46), dp(46));
        String name = Tr.ts(colors[i]);
        TextView label = cap(this, name);
        label.setGravity(Gravity.CENTER);
        cell.addView(label, lpTop(this, -1, -2, 6));
        cell.setContentDescription(name);
        cell.setFocusable(true);
        cell.setOnClickListener(v -> { selectColor(i); refresh(); });
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
            GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.topMargin = dp(10);
        swatches.addView(cell, lp);
    }

    void selectColor(int index) {
        color = index;
        for (int i = 0; i < colors.length; i++) {
            LinearLayout cell = (LinearLayout) swatches.getChildAt(i);
            boolean selected = i == color;
            cell.setSelected(selected);
            GradientDrawable g = (GradientDrawable) cell.getChildAt(0).getBackground();
            g.setStroke(selected ? dp(3) : 1, selected ? Th.ACCENT : Th.STROKE);
            ((TextView) cell.getChildAt(1)).setTextColor(selected ? Th.ACCENT : Th.SUB);
        }
    }

    String slotName(int slot) { return Tr.ts("Button") + " " + (slot + 1); }

    ImageView icon(int index) {
        ImageView image = new ImageView(this);
        image.setImageResource(index == 0 ? android.R.drawable.ic_menu_close_clear_cancel
            : Wid.drawable(this, Wid.ACTION_ICONS[index]));
        image.setColorFilter(Th.ACCENT);
        return image;
    }

    void addButton(int slot) {
        int index = Wid.actionIndex(buttons[slot]);
        String name = Tr.ts(Wid.ACTION_NAMES[index]);
        LinearLayout line = row(this);
        line.setMinimumHeight(dp(60));
        line.setFocusable(true);
        line.setContentDescription(slotName(slot) + ", " + name);
        ImageView image = icon(index);
        image.setBackground(box(this, Th.CARD_HI, 20));
        image.setPadding(dp(9), dp(9), dp(9), dp(9));
        line.addView(image, dp(40), dp(40));
        LinearLayout labels = col(this);
        labels.addView(cap(this, slotName(slot)));
        labels.addView(body(this, name, 15, Th.TEXT));
        line.addView(labels, weight(this, 12));
        TextView arrow = body(this, "\u203a", 24, Th.SUB);
        arrow.setTextDirection(View.TEXT_DIRECTION_LTR);
        arrow.setScaleX(Tr.rtl() ? -1 : 1);
        line.addView(arrow);
        line.setOnClickListener(v -> pick(slot));
        buttonRows.addView(line, slot + 1, lpTop(this, -1, -2, 4));
    }

    void pick(int slot) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = panel(this, 16);
        sheet.setLayoutDirection(Tr.rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        sheet.addView(num(this, slotName(slot), 19, Th.TEXT));
        ScrollView scroll = new ScrollView(this);
        LinearLayout grid = col(this);
        scroll.addView(grid);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1));
        sheet.addView(button(this, Tr.ts("Cancel"), false, v -> dialog.dismiss()), lpTop(this, -1, -2, 12));
        int width = Math.min(480, getResources().getConfiguration().screenWidthDp - 32);
        int columns = width >= 340 ? 3 : 2;
        LinearLayout line = null;
        for (int i = 0; i < Wid.ACTIONS.length; i++) {
            String action = Wid.ACTIONS[i];
            boolean selected = action.equals(buttons[slot]);
            if (!selected && (style == null ? !Wid.offered(action) : "none".equals(action) || "refresh".equals(action) || !Wid.offered(action))) continue;
            if (line == null || line.getChildCount() == columns) {
                line = row(this);
                grid.addView(line, lpTop(this, -1, -2, 8));
            }
            LinearLayout tile = col(this);
            tile.setGravity(Gravity.CENTER);
            tile.setMinimumHeight(dp(92));
            tile.setPadding(dp(4), dp(10), dp(4), dp(10));
            tile.setBackground(border(selected ? Th.blend(Th.CARD, Th.ACCENT, .16f) : Th.SURFACE,
                selected ? Th.ACCENT : Th.STROKE));
            tile.addView(icon(i), dp(26), dp(26));
            String name = Tr.ts(Wid.ACTION_NAMES[i]);
            TextView label = cap(this, name, selected ? Th.ACCENT : Th.TEXT);
            label.setGravity(Gravity.CENTER);
            tile.addView(label, lpTop(this, -1, -2, 6));
            tile.setContentDescription(name);
            tile.setSelected(selected);
            tile.setFocusable(true);
            tile.setOnClickListener(v -> {
                buttons[slot] = action;
                dialog.dismiss();
                buttonRows.removeViewAt(slot + 1);
                addButton(slot);
                refresh();
            });
            LinearLayout.LayoutParams lp = weight(this, line.getChildCount() == 0 ? 0 : 8);
            lp.height = -1;
            line.addView(tile, lp);
        }
        if (line != null) while (line.getChildCount() < columns) line.addView(new View(this), weight(this, 8));
        dialog.setContentView(sheet);
        dialog.getWindow().setBackgroundDrawable(box(this, Th.CARD, 20));
        dialog.show();
        dialog.getWindow().setLayout(dp(width), -2);
    }

    int percent() { return style == null ? Math.round(opacity * 100 / 255f) : opacity; }
    boolean wide() { return kind == 1 || kind == 2 || kind == 5 || (style != null && buttons.length > 0); }

    // WidgetStyle reads widgetStyles directly. Give the original renderer a read-only
    // draft and a private request-code range so its PendingIntents cannot replace live ones.
    RemoteViews originalPreview() {
        final int previewId = -10000;
        java.util.Map<String, Object> values = new java.util.HashMap<>();
        values.put(previewId + ":color", color);
        values.put(previewId + ":opacity", opacity);
        for (int i = 0; i < buttons.length; i++) values.put(previewId + ":action" + i, buttons[i]);
        SharedPreferences draft = (SharedPreferences) java.lang.reflect.Proxy.newProxyInstance(
            getClassLoader(), new Class<?>[]{SharedPreferences.class}, (proxy, method, args) -> {
                if ("getInt".equals(method.getName()) || "getString".equals(method.getName()))
                    return values.containsKey(args[0]) ? values.get(args[0]) : args[1];
                throw new UnsupportedOperationException(method.getName());
            });
        Context context = new ContextWrapper(this) {
            @Override public SharedPreferences getSharedPreferences(String name, int mode) {
                return "widgetStyles".equals(name) ? draft : super.getSharedPreferences(name, mode);
            }
        };
        return Widgets.INSTANCE.render(context, snapshot, previewId, layout);
    }

    void refresh() {
        opLabel.setText(percent() + "%");
        try {
            RemoteViews views = style != null ? originalPreview()
                : Wid.render(this, kind, wid, snapshot, color, opacity, buttons);
            View widget = views.apply(this, preview);
            int w = wide() ? Math.max(dp(300), preview.getWidth() - dp(24)) : dp(170);
            int h = dp(wide() ? 160 : 196);
            float scale = Math.min(1f, Math.min((preview.getWidth() - dp(16)) / (float) w,
                (preview.getHeight() - dp(16)) / (float) h));
            widget.setScaleX(scale);
            widget.setScaleY(scale);
            preview.removeAllViews();
            preview.addView(widget, new FrameLayout.LayoutParams(w, h, Gravity.CENTER));
            // Consume touches before RemoteViews can launch a real command.
            View shield = new View(this);
            shield.setClickable(true);
            preview.addView(shield, -1, -1);
            preview.setDescendantFocusability(FrameLayout.FOCUS_BLOCK_DESCENDANTS);
        } catch (RuntimeException error) {
            android.util.Log.w("W2Config", "Preview", error);
            preview.removeAllViews();
        }
    }

    void save() {
        if (style != null) {
            style.setColor(color);
            style.setOpacity(opacity);
            for (int i = 0; i < buttons.length; i++) style.action(i, buttons[i]);
            Widgets.INSTANCE.updateAll(this);
        } else {
            SharedPreferences.Editor e = Wid.sp(this).edit();
            e.putInt(wid + ":color", color).putInt(wid + ":opacity", opacity);
            for (int i = 0; i < buttons.length; i++) e.putString(wid + ":b" + i, buttons[i]);
            e.apply();
            Wid.redraw(this, wid);
        }
        Notif.schedule(this);
        finish();
    }
}
