package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.Dialog;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;
import java.util.Arrays;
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
import android.widget.HorizontalScrollView;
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
    static final String[] KIND_NAMES = {"Range card", "Range & controls", "Quick pills", "Big battery", "Status card"};
    int wid, kind, color, opacity, layout;
    WidgetStyle style;
    String[] buttons, colors;
    CarSnapshot snapshot;
    FrameLayout preview;
    LinearLayout swatches, buttonRows;
    static final String[] TABS = {"Style","Artwork","Text","Clock & date","Colour","Border","Layout","Buttons"};
    static final String[] SIZE = {"Small","Medium","Large","Compact"};
    static final int[][] DIMS = {{170,170,2,2},{360,170,4,2},{360,360,4,4},{360,76,4,1}};
    static final int[] ICONS = {android.R.drawable.ic_menu_gallery, android.R.drawable.ic_menu_camera,
        android.R.drawable.ic_menu_edit, android.R.drawable.ic_menu_recent_history, android.R.drawable.ic_menu_manage,
        android.R.drawable.ic_menu_crop, android.R.drawable.ic_menu_sort_by_size, android.R.drawable.ic_menu_preferences};
    final String[] scale = {"Small","Normal","Large"};
    WidLook draft, saved;
    int size, tab, oldColor, oldOpacity;
    String[] oldButtons;
    TextView state, saveButton, dimensions;
    LinearLayout options;
    Flow sizes, tabs;
    boolean copy;
    String widgetName;


    int dp(float n) { return OdKit.dp(this, n); }

    boolean loadWidget() {
        kind = Wid.kindOf(this, wid);
        if (kind >= 0) {
            widgetName = KIND_NAMES[kind];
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
            widgetName = wid == 0 ? "Widget defaults" : battery ? "Battery" :
                StatusWidget.class.getName().equals(name) ? "Status" : "Controls";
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
        draft = WidLook.load(this,wid);
        saved = new WidLook();
        saved.values.putAll(draft.values);
        saved.title = draft.title;
        saved.line = draft.line;
        saved.photo = draft.photo;
        oldColor = color;
        oldOpacity = opacity;
        oldButtons = buttons.clone();
        tab = style == null ? 0 : 4;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < DIMS.length; i++) {
            double distance = Math.hypot(DIMS[i][0]-draft.w,DIMS[i][1]-draft.h);
            if (distance < best) { best = distance; size = i; }
        }
        LinearLayout header = row(this);
        header.addView(roundButton("\u00d7","Close",v -> close()),dp(48),dp(48));
        LinearLayout titles = col(this);
        titles.addView(cap(this,Tr.ts("EDITING")));
        titles.addView(num(this,Tr.ts(widgetName),16,Th.TEXT));
        state = cap(this,"",Th.ACCENT);
        titles.addView(state);
        header.addView(titles,weight(this,10));
        header.addView(roundButton("\u2022\u2022\u2022","More options",this::menu),dp(48),dp(48));
        saveButton = button(this,Tr.ts("Save"),true,v -> save());
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2,-2);
        sl.setMarginStart(dp(6));
        header.addView(saveButton,sl);
        root.addView(header);
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = col(this);
        scroll.addView(content);
        // Keep the preview in sight while editing. On short screens let it scroll
        // with the controls so the header cannot crowd the options off screen.
        android.content.res.Configuration cfg = getResources().getConfiguration();
        LinearLayout top = cfg.screenHeightDp >= 620 && cfg.fontScale <= 1.3f && cfg.screenWidthDp >= 320 ? root : content;
        sizes = new Flow();
        top.addView(sizes,lpTop(this,-1,-2,12));
        preview = new FrameLayout(this);
        preview.setBackground(border(Th.SURFACE,Th.STROKE));
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        top.addView(preview,lpTop(this,-1,dp(180),8));
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        preview.addOnLayoutChangeListener((v,l,t,r,bottom,ol,ot,or,ob) -> {
            if (r-l != or-ol || bottom-t != ob-ot) preview.post(this::refresh);
        });
        dimensions = body(this,"",14,Th.TEXT);
        content.addView(dimensions,lpTop(this,-1,-2,10));
        content.addView(cap(this,Tr.ts("Your launcher sets the exact size; the design adapts to it.")),lpTop(this,-1,-2,4));
        tabs = new Flow();
        content.addView(tabs,lpTop(this,-1,-2,14));
        options = panel(this,14);
        content.addView(options,lpTop(this,-1,-2,12));
        setContentView(root);
        Insets.fit(this);
        setSize(size);
        showTab(tab);
    }

    TextView roundButton(String symbol, String description, View.OnClickListener click) {
        TextView t = body(this,Tr.ts(symbol),symbol.length() == 1 ? 26 : 14,Th.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(box(this,Th.CARD_HI,30));
        t.setContentDescription(Tr.ts(description));
        t.setOnClickListener(click);
        return t;
    }

    boolean dirty() {
        return copy || oldColor != color || oldOpacity != opacity || !Arrays.equals(oldButtons,buttons)
            || !draft.values.equals(saved.values) || draft.photo != saved.photo
            || !draft.title.equals(saved.title) || !draft.line.equals(saved.line);
    }

    @Override public void onBackPressed() { close(); }

    void close() {
        if (!dirty()) { finish(); return; }
        Tr.show(new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert).setTitle(Tr.ts("Discard changes?"))
            .setNegativeButton(Tr.ts("Cancel"),null).setPositiveButton(Tr.ts("Discard"),(d,i) -> finish()));
    }

    void menu(View anchor) {
        android.widget.PopupMenu menu = new android.widget.PopupMenu(this,anchor);
        menu.getMenu().add(Tr.ts("Reset to original")).setOnMenuItemClickListener(item -> {
            copy = false;
            if (style == null) {
                draft = new WidLook();
                buttons = Wid.DEFAULT_BUTTONS[kind].clone();
                color = 0;
                opacity = 255;
            } else {
                color = 0;
                opacity = 100;
                for (int i = 0; i < buttons.length; i++) buttons[i] = (String) WidgetStyle.Companion.getDefaults().get(i);
            }
            showTab(tab);
            return true;
        });
        if (style == null) menu.getMenu().add(Tr.ts("Copy look to all widgets")).setCheckable(true).setChecked(copy)
            .setOnMenuItemClickListener(item -> { copy = !copy; refresh(); return true; });
        menu.show();
    }

    // Measure the translated chips, including their icons, before wrapping each row.
    final class Flow extends ViewGroup {
        Flow() { super(W2Config.this); }
        int arrange(int width, boolean layout) {
            int x = 0, y = 0, height = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (!layout) child.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.AT_MOST),
                    MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
                int w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
                if (x > 0 && x+w > width) { x = 0; y += height + dp(5); height = 0; }
                int left = Tr.rtl() ? width-x-w : x;
                if (layout) child.layout(left,y,left+w,y+h);
                x += w + dp(6);
                height = Math.max(height,h);
            }
            return y+height;
        }
        @Override protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            setMeasuredDimension(width,arrange(width,false));
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b) { arrange(r-l,true); }
    }

    TextView chip(Flow flow, String name, boolean active, int icon, Runnable tap) {
        TextView t = button(this,Tr.ts(name),active,v -> tap.run());
        t.setSelected(active);
        t.setContentDescription(Tr.ts(name));
        t.setMinWidth(dp(48));
        t.setPadding(dp(13),dp(6),dp(13),dp(6));
        t.setTextSize(13);
        if (!active) t.setBackground(outline(this,Th.CARD_HI,Th.STROKE,30));
        if (icon != 0) {
            android.graphics.drawable.Drawable d = getDrawable(icon).mutate();
            d.setBounds(0,0,dp(18),dp(18));
            d.setTint(t.getCurrentTextColor());
            t.setCompoundDrawablesRelative(d,null,null,null);
            t.setCompoundDrawablePadding(dp(5));
        }
        flow.addView(t);
        return t;
    }

    void setSize(int i) {
        size = i;
        sizes.removeAllViews();
        for (int j = 0; j < SIZE.length; j++) {
            final int n = j;
            TextView t = chip(sizes,SIZE[j],i == j,0,() -> setSize(n));
            GradientDrawable shape = outline(this,0,t.getCurrentTextColor(),2);
            shape.setBounds(0,0,dp(n == 0 ? 12 : 17),dp(n == 3 ? 6 : n == 2 ? 17 : 12));
            t.setCompoundDrawablesRelative(shape,null,null,null);
            t.setCompoundDrawablePadding(dp(6));
        }
        int[] a = DIMS[i];
        dimensions.setText(String.format(Tr.ts("About %1$d x %2$d dp · %3$d x %4$d cells"),a[0],a[1],a[2],a[3]));
        preview.getLayoutParams().height = dp(Math.min(Math.min(270,getResources().getConfiguration().screenHeightDp / 3),a[1]+16));
        preview.requestLayout();
        refresh();
    }

    void showTab(int index) {
        tab = index;
        tabs.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            if (style != null && i != 4 && i != 7 || i == 7 && buttons.length == 0) continue;
            final int n = i;
            chip(tabs,TABS[i],i == tab,ICONS[i],() -> showTab(n));
        }
        rebuild();
    }

    void label(String name) {
        options.addView(num(this,Tr.ts(name),15,Th.TEXT),lpTop(this,-1,-2,options.getChildCount() == 0 ? 0 : 16));
    }

    void choices(String name, String key, String... names) {
        label(name);
        Flow flow = new Flow();
        options.addView(flow,lpTop(this,-1,-2,8));
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            TextView t = chip(flow,names[i],draft.get(key) == n,0,() -> { draft.set(key,n); rebuild(); });
            if ("accent".equals(key) && n > 0 && n < names.length-1) {
                GradientDrawable dot = outline(this,WidLook.INK[n],Th.STROKE,10);
                dot.setBounds(0,0,dp(15),dp(15));
                t.setCompoundDrawablesRelative(dot,null,null,null);
                t.setCompoundDrawablePadding(dp(6));
            }
        }
    }

    void toggle(String name, String key, boolean inverted) {
        android.widget.Switch t = new android.widget.Switch(this);
        t.setText(Tr.ts(name));
        t.setTextColor(Th.TEXT);
        t.setTextSize(15);
        t.setMinHeight(dp(52));
        t.setChecked(draft.on(key) != inverted);
        t.setOnCheckedChangeListener((v,value) -> {
            draft.set(key,value != inverted ? 1 : 0);
            refresh();
        });
        options.addView(t,-1,-2);
    }

    String sliderLabel(String name, String key, int value) {
        return Tr.ts(name) + "   " + ("radius".equals(key) ? String.format(Tr.ts("%d dp"),value) : value + "%");
    }

    void slider(String name, String key, int min, int max, int value) {
        TextView title = body(this,"",15,Th.TEXT);
        options.addView(title,lpTop(this,-1,-2,14));
        SeekBar bar = new SeekBar(this);
        bar.setMax(max-min);
        bar.setProgress(value-min);
        bar.setContentDescription(Tr.ts(name));
        bar.setProgressTintList(ColorStateList.valueOf(Th.ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(Th.ACCENT));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar v,int p,boolean user) {
                title.setText(sliderLabel(name,key,p+min));
                if (!user) return;
                if ("opacity".equals(key)) opacity = style != null ? p : p == 0 ? 40 : Math.round((p+min)*2.55f);
                else draft.set(key,p+min);
                refresh();
            }
            public void onStartTrackingTouch(SeekBar v) {}
            public void onStopTrackingTouch(SeekBar v) {}
        });
        title.setText(sliderLabel(name,key,value));
        options.addView(bar,-1,dp(48));
    }

    void custom(String name, String key) {
        TextView t = button(this,Tr.ts(name),false,v ->
            CustomThemePage.ColorPick.show(this,Tr.ts(name),draft.get(key),c -> { draft.set(key,c); rebuild(); }));
        t.setBackground(outline(this,Th.SURFACE,draft.get(key),30));
        options.addView(t,lpTop(this,-1,-2,8));
    }

    void field(String name, boolean first) {
        label(name);
        EditText t = new EditText(this);
        t.setSingleLine();
        t.setTextColor(Th.TEXT);
        t.setHintTextColor(Th.SUB);
        t.setTextSize(16);
        t.setContentDescription(Tr.ts(name));
        t.setHint(Tr.ts(first ? "Car name" : "Default"));
        t.setBackground(outline(this,Th.SURFACE,Th.STROKE,14));
        t.setPadding(dp(14),0,dp(14),0);
        t.setText(first ? draft.title : draft.line);
        t.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(48)});
        t.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int a,int b,int c) {}
            public void onTextChanged(CharSequence s,int a,int b,int c) {}
            public void afterTextChanged(android.text.Editable s) {
                if (first) draft.title = s.toString(); else draft.line = s.toString();
                refresh();
            }
        });
        options.addView(t,lpTop(this,-1,dp(52),8));
    }

    void rebuild() {
        options.removeAllViews();
        switch (tab) {
            case 0:
                label("Style");
                LinearLayout line = null;
                for (int i = 0; i < WidLook.STYLES.length; i++) {
                    if (i%2 == 0) {
                        line = row(this);
                        options.addView(line,lpTop(this,-1,-2,10));
                    }
                    final int n = i;
                    WidLook sample = new WidLook();
                    sample.preset(i);
                    sample.w = 156; sample.h = 78;
                    Wid.Look l = sample.resolve(this,kind);
                    TextView tile = num(this,Tr.ts(WidLook.STYLES[i]),14,l.text);
                    tile.setGravity(Gravity.CENTER);
                    tile.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(),sample.backdrop(this,l)));
                    tile.setSelected(draft.get("style") == i);
                    tile.setContentDescription(tile.getText());
                    tile.setMinHeight(dp(76));
                    if (tile.isSelected()) tile.setForeground(outline(this,0,Th.ACCENT,20));
                    tile.setOnClickListener(v -> {
                        draft.preset(n);
                        color = draft.get("color");
                        opacity = draft.get("opacity");
                        rebuild();
                    });
                    line.addView(tile,weight(this,i%2 == 0 ? 0 : 10));
                }
                break;
            case 1:
                toggle("Car picture","noCar",true);
                choices("Car size","carSize",scale);
                toggle("Car reflection","reflection",false);
                label("Background photo");
                options.addView(button(this,Tr.ts("Choose photo"),false,v -> {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
                    try { startActivityForResult(intent,42); }
                    catch (android.content.ActivityNotFoundException e) { error("Could not open photo"); }
                }),lpTop(this,-1,-2,8));
                if (draft.photo != null) {
                    options.addView(button(this,Tr.ts("Remove photo"),false,v -> { draft.photo = null; rebuild(); }),lpTop(this,-1,-2,8));
                    slider("Darken photo","darken",0,100,draft.get("darken"));
                }
                break;
            case 2:
                field("Custom title",true);
                field("Second line",false);
                choices("Text colour","textColor","Auto","Light","Dark","Accent");
                choices("Text size","textSize",scale);
                break;
            case 3:
                toggle("Show clock","clock",false);
                toggle("Show date","date",false);
                break;
            case 4:
                label("Colour");
                HorizontalScrollView strip = new HorizontalScrollView(this);
                swatches = row(this);
                strip.addView(swatches);
                options.addView(strip,lpTop(this,-1,-2,12));
                for (int i = 0; i < colors.length; i++) addSwatch(i);
                selectColor(color);
                strip.post(() -> {
                    View cell = strip.getChildAt(0) == swatches ? swatches.getChildAt(color) : null;
                    if (cell != null) strip.scrollTo(cell.getLeft()-(strip.getWidth()-cell.getWidth())/2,0);
                });
                if (style == null && color == colors.length-1) {
                    custom("Top colour","top");
                    custom("Bottom colour","bottom");
                }
                slider("Background opacity","opacity",style == null ? 16 : 0,100,percent());
                if (style == null) {
                    choices("Accent","accent",WidLook.ACCENTS);
                    if (draft.get("accent") == WidLook.INK.length-1) custom("Custom accent","ink");
                }
                break;
            case 5:
                choices("Border","border","None","Thin","Bold","Glow");
                choices("Border colour","edge","Accent","White","Black","Custom");
                if (draft.get("edge") == 3) custom("Custom border colour","stroke");
                slider("Corner radius","radius",0,32,draft.get("radius"));
                break;
            case 6:
                if (kind != 4) {
                    toggle("Car name","name",true);
                    toggle("Range","range",true);
                    toggle("Battery %","pct",true);
                    if (kind != 2) toggle("Battery bar","bar",true);
                }
                if (kind != 2) toggle("Updated time","updated",true);
                choices("Padding","padding","Compact","Normal","Roomy");
                break;
            case 7:
                label("Buttons");
                buttonRows = options;
                for (int i = 0; i < buttons.length; i++) addButton(i);
                if (style == null) {
                    choices("Button shape","shape","Pill","Square","No background");
                    choices("Button icon colour","icons","Auto","Accent");
                }
                break;
        }
        refresh();
    }

    void error(String message) { Toast.makeText(this,Tr.ts(message),Toast.LENGTH_SHORT).show(); }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request != 42 || result != RESULT_OK || data == null || data.getData() == null) return;
        android.net.Uri uri = data.getData();
        WidLook target = draft;
        new Thread(() -> {
            try {
                Bitmap photo = PickActivity.read(this, uri, 800);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || draft != target) return;
                    draft.photo = photo;
                    rebuild();
                });
            } catch (Exception e) { runOnUiThread(() -> error("Could not open photo")); }
        }).start();
    }

    GradientDrawable border(int fill, int stroke) {
        GradientDrawable g = outline(this, fill, stroke, 20);
        g.setStroke(1, stroke);
        return g;
    }

    void addSwatch(int i) {
        LinearLayout cell = col(this);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        int[] stops;
        if (style != null) stops = WidgetStyle.Companion.getPalettes()[i];
        else if (i == colors.length-1) stops = new int[]{draft.get("top"),draft.get("bottom")};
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
        cell.setOnClickListener(v -> { color = i; rebuild(); });
        swatches.addView(cell, dp(76), -1);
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
        TextView arrow = body(this, Tr.ts("\u203a"), 24, Th.SUB);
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
        if (style == null) {
            draft.set("color",color);
            draft.set("opacity",opacity);
        }
        boolean changed = dirty();
        state.setText(Tr.ts(changed ? "Not saved yet" : "Saved"));
        state.setTextColor(changed ? Th.SUB : Th.ACCENT);
        saveButton.setEnabled(changed);
        saveButton.setAlpha(changed ? 1 : .45f);
        if (preview.getWidth() < dp(20) || preview.getHeight() < dp(20)) return;
        draft.w = DIMS[size][0];
        draft.h = DIMS[size][1];
        try {
            RemoteViews views = style != null ? originalPreview()
                : Wid.render(this, kind, wid, snapshot, draft, buttons);
            View widget = views.apply(this, preview);
            int w = dp(draft.w), h = dp(draft.h);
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
            if (copy) {
                AppWidgetManager m = AppWidgetManager.getInstance(this);
                for (Class<?> provider : Wid.ALL) {
                    for (int id : m.getAppWidgetIds(new android.content.ComponentName(this,provider))) {
                        if (id == wid) continue;
                        if (!draft.save(this,id,true,true)) { error("Could not save photo"); return; }
                        Wid.redraw(this,id);
                    }
                }
            }
            if (!draft.save(this,wid,false,draft.photo != saved.photo)) { error("Could not save photo"); return; }
            SharedPreferences.Editor e = Wid.sp(this).edit();
            for (int i = 0; i < buttons.length; i++) e.putString(wid + ":b" + i, buttons[i]);
            e.apply();
            Wid.redraw(this,wid);
        }
        Notif.schedule(this);
        finish();
    }
}
