package com.overdrive.remote.alive;

import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.location.Address;
import android.location.Geocoder;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.MainActivity;
import com.overdrive.remote.Prefs;
import com.overdrive.remote.VehicleProfile;
import com.overdrive.remote.api.Api;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.pages.ChargingPage;
import com.overdrive.remote.pages.MorePageKt;
import com.overdrive.remote.pages.TripsPage;
import com.overdrive.remote.ux.Page;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import kotlin.jvm.functions.Function2;

/**
 * Home in the Hero and Cards styles (Sty). Same car data, commands and confirmations as the
 * Classic dashboard (Dash1); only the layout differs.
 *  Hero: PARKED / CHARGING / CAR ON title, the car on a glowing ring with a lock badge, the address,
 *        a battery card (range, or time to full while charging) and a row of round controls.
 *  Cards: range first, battery bar, the car, address, alerts, a Quick control card, A/C and Seats cards.
 */
public final class StyleHome extends Page {
    final MainActivity act;
    final int style;
    CarSnapshot snap;
    boolean shown, refreshing;
    int ticks;

    // shared
    ImageView carImage;
    TextView addressText;
    LinearLayout alertBox, statusBox;
    ValueAnimator hover;
    View tickHost;
    // hero
    TextView title, socBig, rightLabel, rightBig, chargeLine;
    Ring ring;
    FrameLayout badge;
    ImageView badgeIcon;
    Bar bar;
    LinearLayout controls;
    ScrollView scroll;
    View statusCard;
    // cards
    TextView rangeBig, rangeUnit, socSmall, acTemp, acSub, seatSub;
    Bar miniBar;
    android.widget.Switch acSwitch;
    LinearLayout quick;
    View[] seatCells = new View[4];
    // tesla / byd / sport
    TextView bigRange, subStatus, pctOnCar, greet, acTempBig;
    BatteryIcon batIcon;
    LinearLayout rowsBox, statsRow, sideRow;
    FrameLayout bigBtn;
    ImageView bigBtnIcon;
    TextView bigBtnText, alertChip;
    View acPower;

    StyleX x;
    final List<View> anchors = new ArrayList<View>();
    final List<Float> anchorFy = new ArrayList<Float>();
    final View.OnLayoutChangeListener relayout = new View.OnLayoutChangeListener() {
        public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) { placeAnchors(); }
    };

    /** Keep v centred on the drawn car (fy = how far down the car, 0.5 = middle), whatever picture is used. */
    void anchor(View v, float fy) {
        anchors.add(v); anchorFy.add(fy);
        v.addOnLayoutChangeListener(relayout);
        if (carImage != null) { carImage.removeOnLayoutChangeListener(relayout); carImage.addOnLayoutChangeListener(relayout); }
    }

    void placeAnchors() {
        if (carImage == null || anchors.isEmpty()) return;
        android.graphics.drawable.Drawable d = carImage.getDrawable();
        if (d == null || carImage.getWidth() == 0) return;
        RectF r = new RectF(0, 0, Math.max(1, d.getIntrinsicWidth()), Math.max(1, d.getIntrinsicHeight()));
        carImage.getImageMatrix().mapRect(r);
        View slot = carImage.getParent() instanceof VehicleStage ? (View)carImage.getParent() : carImage;
        float cx = slot.getLeft() + carImage.getPaddingLeft() + r.centerX();
        float top = slot.getTop() + carImage.getPaddingTop() + r.top + carImage.getTranslationY();
        for (int i = 0; i < anchors.size(); i++) {
            View v = anchors.get(i);
            if (v.getWidth() == 0) continue;
            v.setX(cx - v.getWidth() / 2f);
            v.setY(top + r.height() * anchorFy.get(i) - v.getHeight() / 2f);
        }
    }

    /** True when built only as a preview on the style picker: no status changes, no refreshes. */
    boolean preview;
    boolean entered;
    LinearLayout rootCol;

    public StyleHome(MainActivity host, int style) {
        super(host);
        act = host;
        this.style = style;
        Th.load(host);
    }

    static StyleHome forPreview(MainActivity host, int style) { StyleHome h = new StyleHome(host, style); h.preview = true; return h; }

    /** Sections slide up and fade in one after another. */
    void entrance() {
        if (entered || rootCol == null) return;
        entered = true;
        for (int i = 0; i < rootCol.getChildCount(); i++) {
            View v = rootCol.getChildAt(i);
            v.setAlpha(0f);
            v.setTranslationY(dp(22));
            v.animate().alpha(1f).translationY(0).setStartDelay(40L * Math.min(i, 10)).setDuration(420)
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
        }
        if (carImage != null) {
            carImage.setScaleX(0.94f); carImage.setScaleY(0.94f);
            carImage.animate().scaleX(1f).scaleY(1f).setDuration(700).setInterpolator(new DecelerateInterpolator(2f)).start();
        }
    }

    /** Counts a number up (or down) to its new value: prefix + n + suffix. */
    void count(final TextView t, final int to, final String prefix, final String suffix) {
        if (t == null) return;
        if (to < 0) { t.setText("--"); t.setTag(null); return; }
        Object tag = t.getTag();
        int from = tag instanceof Integer ? (Integer) tag : (preview ? to : Math.max(0, to - Math.max(8, to / 4)));
        t.setTag(to);
        if (from == to) { t.setText(prefix + to + suffix); return; }
        ValueAnimator va = ValueAnimator.ofInt(from, to);
        va.setDuration(Math.min(1100, 300 + Math.abs(to - from) * 12));
        va.setInterpolator(new DecelerateInterpolator(1.8f));
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) { t.setText(prefix + a.getAnimatedValue() + suffix); } });
        va.start();
    }

    @Override public String getTitle() {
        try { return VehicleProfile.INSTANCE.name(act); } catch (Throwable t) { return "My car"; }
    }

    @Override public boolean isRoot() { return true; }

    // ------------------------------------------------------------ helpers

    int dp(float v) { return (int) (v * act.getResources().getDisplayMetrics().density + 0.5f); }

    int icon(String name) {
        int id = act.getResources().getIdentifier(name, "drawable", act.getPackageName());
        return id != 0 ? id : act.getResources().getIdentifier("ic_car", "drawable", act.getPackageName());
    }

    TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return t;
    }

    TextView label(String s) {
        TextView t = text(Tr.ts(s).toUpperCase(Locale.getDefault()), 11, Th.MUTED, true);
        t.setLetterSpacing(Tr.rtl() ? 0f : 0.14f);
        return t;
    }

    static int a(int c, int alpha) { return (c & 0x00FFFFFF) | (alpha << 24); }

    GradientDrawable round(int fill, float r, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(r));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    RippleDrawable press(GradientDrawable base) {
        return new RippleDrawable(ColorStateList.valueOf(a(Th.ACCENT, 0x33)), base, null);
    }

    LinearLayout.LayoutParams lp(int w, int h, int top, int bottom, int start, int end, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(0, dp(top), 0, dp(bottom));
        p.setMarginStart(dp(start)); p.setMarginEnd(dp(end));
        return p;
    }

    LinearLayout vbox() { LinearLayout l = new LinearLayout(act); l.setOrientation(LinearLayout.VERTICAL); return l; }

    LinearLayout hbox() {
        LinearLayout l = new LinearLayout(act);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** Card fill: white on light themes, a translucent tint on dark ones. */
    int cardFill() { return Th.light() ? 0xFFFFFFFF : Th.veil(0x12); }

    LinearLayout card(int pad, float radius) {
        LinearLayout c = vbox();
        c.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        c.setBackground(round(cardFill(), radius, Th.light() ? 0 : Th.veil(0x1C)));
        if (Th.light()) c.setElevation(dp(2));
        return c;
    }

    void toast(String s) { Tr.makeText(act, s, Toast.LENGTH_SHORT).show(); }

    interface Cmd { JSONObject run(Api a); }

    void send(final String label, final Cmd cmd) {
        toast(label + "…");
        CarRepo.INSTANCE.command(act, label, new Function1<Api, JSONObject>() {
            public JSONObject invoke(Api a) { return cmd.run(a); }
        }, new Function2<Boolean, String, Unit>() {
            public Unit invoke(Boolean ok, String msg) { toast(msg); return Unit.INSTANCE; }
        });
    }

    void confirm(String t, String msg, String yes, final Runnable r) {
        Tr.show(new AlertDialog.Builder(act, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(t).setMessage(msg)
            .setPositiveButton(yes, new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) { r.run(); } })
            .setNegativeButton("Cancel", null));
    }

    // ------------------------------------------------------------ actions

    void toggleLock() {
        boolean locked = snap != null && snap.getLockOverall() == 1;
        if (!locked) { send("Lock", new Cmd() { public JSONObject run(Api a) { return a.lock(); } }); return; }
        Runnable go = new Runnable() { public void run() { send("Unlock", new Cmd() { public JSONObject run(Api a) { return a.unlock(); } }); } };
        if (new Prefs(act).getConfirmUnlock()) Auth.unlock(act, go, new Runnable() { public void run() { confirm("Unlock the car?", "All doors will unlock.", "Unlock", go); } }); else go.run();
    }

    void toggleClimate() {
        final boolean on = snap != null && snap.getAcOn();
        final int t = new Prefs(act).getClimateTemp();
        send(on ? "Climate off" : "Climate " + Units.temp(t), new Cmd() { public JSONObject run(Api a) { return on ? a.climateOff() : a.climateOn(t); } });
    }

    /** Moves the saved climate target one step, within what the car accepts, and returns it. */
    static int stepTemp(android.content.Context c, int delta) {
        Prefs p = new Prefs(c);
        int t = Math.max(16, Math.min(32, p.getClimateTemp() + delta));
        p.setClimateTemp(t);
        return t;
    }

    /** Shows the saved target; it may have been changed on the Climate page. */
    void showTemp() {
        int t = new Prefs(act).getClimateTemp();
        if (acTemp != null) acTemp.setText(Units.temp(t));
        if (acTempBig != null) acTempBig.setText(Units.tempU(t));
    }

    void setTemp(int delta) {
        final int t = stepTemp(act, delta);
        showTemp();
        if (style == Sty.RINGS && snap != null) apply(snap, false); // the comfort ring depends on the target
        if (snap != null && snap.getAcOn())
            send("Climate " + Units.temp(t), new Cmd() { public JSONObject run(Api a) { return a.climateTemp(t); } });
    }

    void trunk() {
        confirm("Open the trunk?", "The tailgate will open.", "Open", new Runnable() { public void run() {
            send("Trunk", new Cmd() { public JSONObject run(Api a) { return a.trunk("open"); } }); } });
    }

    void closeWindows() { send("Close windows", new Cmd() { public JSONObject run(Api a) { return a.windows(0, 2); } }); }

    void flash() { send("Find car", new Cmd() { public JSONObject run(Api a) { return a.findCar(); } }); }

    void batteryHeat() { send("Battery preheat on", new Cmd() { public JSONObject run(Api a) { return a.batteryHeat(true); } }); }

    void findCar() { push(new FindCarPage(act)); }

    // ------------------------------------------------------------ build

    @Override public View build() {
        if (!preview) {
            Hooks.onStatusTap = new Runnable() { public void run() { toast("Refreshing…"); refresh(); } };
            Hooks.status("Connecting…", Th.MUTED2);
        }
        LinearLayout col = vbox();
        rootCol = col;
        col.setPadding(dp(18), dp(6), dp(18), dp(28) + (preview ? 0 : OdWheel.room(act)));
        tickHost = col;
        if (style >= Sty.GAUGE) {
            x = new StyleX(this);
            x.build(col);
            if (x.below()) buildBelow(col); else if (x.explore()) buildExplore(col);
        } else {
            if (style == Sty.HERO) buildHero(col);
            else if (style == Sty.CARDS) buildCards(col);
            else if (style == Sty.TESLA) buildTesla(col);
            else if (style == Sty.BYD) buildByd(col);
            else buildSport(col);
            if (style != Sty.TESLA) buildBelow(col);
        }
        fuel = new Fuel(act);
        col.addView(fuel, 0, lp(-1, -2, 4, 4, 0, 0, 0));
        CarSnapshot cached = null;
        try { cached = CarRepo.INSTANCE.cached(act); } catch (Throwable ignored) {}
        if (cached != null) apply(cached, false);
        scroll = new ScrollView(act);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));
        return scroll;
    }

    void buildHero(LinearLayout col) {
        title = text("PARKED", 40, Th.TEXT, true);
        title.setLetterSpacing(Tr.rtl() ? 0f : 0.03f);
        title.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        LinearLayout trow = hbox();
        trow.addView(title, lp(0, -2, 0, 0, 0, 0, 1f));
        badge = new FrameLayout(act);
        badgeIcon = new ImageView(act);
        badge.addView(badgeIcon, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        badge.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { v.performHapticFeedback(1); toggleLock(); } });
        trow.addView(badge, new LinearLayout.LayoutParams(dp(50), dp(50)));
        // title and lock button are kept for applyHero but not shown: the top bar already shows the
        // state, and the first round control is the lock
        TextView chip = text(Tr.ts("Vehicle status") + "  ›", 13, Th.SUB, false);
        chip.setPadding(dp(14), dp(9), dp(14), dp(9));
        chip.setBackground(press(round(Th.veil(0x10), 100, Th.veil(0x1C))));


        FrameLayout stage = new FrameLayout(act);
        ring = new Ring(act);
        FrameLayout.LayoutParams rl = new FrameLayout.LayoutParams(-1, dp(70), Gravity.BOTTOM);
        rl.leftMargin = dp(8); rl.rightMargin = dp(8); rl.bottomMargin = dp(6);
        stage.addView(ring, rl);
        carImage = new ImageView(act);
        carImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, dp(180), Gravity.TOP);
        cl.topMargin = dp(16);
        stage.addView(preview ? carImage : new VehicleStage(carImage), cl);
        col.addView(stage, lp(-1, dp(244), 4, 0, 0, 0, 0));

        col.addView(addressRow(false), lp(-1, -2, 0, 0, 0, 0, 0));
        alertBox = vbox();
        col.addView(alertBox, lp(-1, -2, 0, 0, 0, 0, 0));

        LinearLayout bc = card(18, 26);
        LinearLayout top = hbox();
        top.setGravity(Gravity.BOTTOM);
        top.setBaselineAligned(false);
        LinearLayout left = vbox();
        left.addView(label("Battery"));
        socBig = text("--", 44, Th.TEXT, true);
        left.addView(socBig, lp(-2, -2, 6, 0, 0, 0, 0));
        top.addView(left, lp(0, -2, 0, 0, 0, 0, 1f));
        LinearLayout right = vbox();
        right.setGravity(Gravity.END);
        rightLabel = label("Remaining range");
        rightLabel.setGravity(Gravity.END);
        right.addView(rightLabel);
        rightBig = text("--", 44, Th.TEXT, true);
        rightBig.setGravity(Gravity.END);
        right.addView(rightBig, lp(-2, -2, 6, 0, 0, 0, 0));
        top.addView(right);
        bc.addView(top);
        bar = new Bar(act, 16);
        bc.addView(bar, lp(-1, dp(16), 14, 0, 0, 0, 0));
        chargeLine = text("", 12.5f, Th.SUB, false);
        bc.addView(chargeLine, lp(-1, -2, 10, 0, 0, 0, 0));
        col.addView(bc, lp(-1, -2, 16, 0, 0, 0, 0));

        controls = new LinearLayout(act);
        controls.setBaselineAligned(false);
        col.addView(controls, lp(-1, -2, 18, 0, 0, 0, 0));
        addTempRow(col, 10);
    }

    void buildCards(LinearLayout col) {
        LinearLayout r = hbox();
        r.setGravity(Gravity.BOTTOM);
        r.setBaselineAligned(false);
        rangeBig = text("--", 56, Th.TEXT, true);
        rangeBig.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        r.addView(rangeBig);
        rangeUnit = text("km", 20, Th.TEXT, true);
        r.addView(rangeUnit, lp(-2, -2, 0, 6, 6, 0, 0));
        r.addView(text(Tr.ts("Range"), 14, Th.ACCENT, true), lp(-2, -2, 0, 7, 8, 0, 0));
        col.addView(r, lp(-1, -2, 6, 0, 0, 0, 0));
        LinearLayout b = hbox();
        ImageView bolt = new ImageView(act);
        bolt.setImageResource(icon("ic_bolt"));
        bolt.setImageTintList(ColorStateList.valueOf(Th.ACCENT));
        b.addView(bolt, new LinearLayout.LayoutParams(dp(16), dp(16)));
        miniBar = new Bar(act, 8);
        b.addView(miniBar, lp(dp(120), dp(8), 0, 0, 8, 10, 0));
        socSmall = text("--", 14, Th.SUB, true);
        b.addView(socSmall);
        col.addView(b, lp(-1, -2, 10, 0, 0, 0, 0));

        FrameLayout stage = new FrameLayout(act);
        View shadow = new View(act) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float w = getWidth(), h = getHeight();
                p.setShader(new RadialGradient(w / 2, h / 2, w / 2, Th.light() ? 0x33000000 : 0x55000000, 0, Shader.TileMode.CLAMP));
                c.save(); c.scale(1f, h / w, w / 2, h / 2); c.drawCircle(w / 2, h / 2, w / 2, p); c.restore();
            }
        };
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, dp(36), Gravity.BOTTOM);
        sl.leftMargin = dp(40); sl.rightMargin = dp(40);
        stage.addView(shadow, sl);
        carImage = new ImageView(act);
        carImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        stage.addView(preview ? carImage : new VehicleStage(carImage), new FrameLayout.LayoutParams(-1, dp(188), Gravity.TOP));
        col.addView(stage, lp(-1, dp(206), 6, 0, 0, 0, 0));

        col.addView(addressRow(true), lp(-1, -2, 2, 0, 0, 0, 0));
        alertBox = vbox();
        col.addView(alertBox, lp(-1, -2, 0, 0, 0, 0, 0));

        LinearLayout q = card(14, 22);
        LinearLayout qh = hbox();
        qh.addView(text(Tr.ts("Quick control"), 17, Th.TEXT, true), lp(0, -2, 0, 0, 0, 0, 1f));
        TextView more = text(Tr.ts("More"), 13.5f, Th.ACCENT, true);
        more.setPadding(dp(10), dp(8), dp(4), dp(8));
        more.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { act.selectTab(1); } });
        qh.addView(more);
        q.addView(qh);
        quick = new LinearLayout(act);
        quick.setBaselineAligned(false);
        q.addView(quick, lp(-1, -2, 10, 0, 0, 0, 0));
        col.addView(q, lp(-1, -2, 14, 0, 0, 0, 0));

        LinearLayout two = new LinearLayout(act);
        two.setBaselineAligned(false);
        // A/C card
        LinearLayout ac = card(14, 22);
        LinearLayout ah = hbox();
        ah.addView(text(Tr.ts("A/C"), 15, Th.TEXT, true), lp(0, -2, 0, 0, 0, 0, 1f));
        acSwitch = new android.widget.Switch(act);
        acSwitch.setThumbTintList(ColorStateList.valueOf(Th.ACCENT));
        acSwitch.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { toggleClimate(); } });
        hold(act, acSwitch, "ic_climate");
        hold(act, ac, "ic_climate");
        ah.addView(acSwitch);
        ac.addView(ah);
        LinearLayout tr = hbox();
        acTemp = text(Units.temp(new Prefs(act).getClimateTemp()), 32, Th.TEXT, true);
        tr.addView(acTemp, lp(0, -2, 0, 0, 0, 0, 1f));
        ac.addView(tr, lp(-1, -2, 8, 0, 0, 0, 0));
        ac.addView(stepRow(), lp(-1, -2, 8, 0, 0, 0, 0));
        acSub = text("", 12, Th.MUTED, false);
        ac.addView(acSub, lp(-1, -2, 6, 0, 0, 0, 0));
        two.addView(ac, lp(0, -1, 0, 0, 0, 6, 1f));
        // Seats card
        LinearLayout seats = card(14, 22);
        seats.addView(text(Tr.ts("Seats"), 15, Th.TEXT, true));
        LinearLayout grid = vbox();
        for (int row = 0; row < 2; row++) {
            LinearLayout line = new LinearLayout(act);
            for (int k = 0; k < 2; k++) {
                View cell = new View(act);
                seatCells[row * 2 + k] = cell;
                line.addView(cell, lp(0, dp(24), 0, 0, k == 0 ? 0 : 6, 0, 1f));
            }
            grid.addView(line, lp(-1, -2, row == 0 ? 10 : 6, 0, 0, 0, 0));
        }
        seats.addView(grid);
        seatSub = text("", 12, Th.MUTED, false);
        seats.addView(seatSub, lp(-1, -2, 8, 0, 0, 0, 0));
        seats.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { act.selectTab(2); } });
        two.addView(seats, lp(0, -1, 0, 0, 6, 0, 1f));
        col.addView(two, lp(-1, -2, 12, 0, 0, 0, 0));
    }

    /** Height (and, side by side with other controls, width) of the climate - and + buttons, in dp. */
    static final int STEP = 48;

    /** Climate - and + sharing the full width equally, for cards too narrow to fit them beside the temperature. */
    LinearLayout stepRow() {
        LinearLayout r = hbox();
        r.addView(stepper("−", -1), lp(0, dp(STEP), 0, 0, 0, 0, 1f));
        r.addView(stepper("+", 1), lp(0, dp(STEP), 0, 0, 8, 0, 1f));
        return r;
    }

    /** -, target temperature and +, for styles that have no climate card. */
    LinearLayout tempRow(float radius, Typeface face) {
        LinearLayout r = hbox();
        TextView minus = stepper("−", -1), plus = stepper("+", 1);
        minus.setBackground(press(round(Th.veil(0x12), radius, 0)));
        plus.setBackground(press(round(Th.veil(0x12), radius, 0)));
        acTemp = text(Units.temp(new Prefs(act).getClimateTemp()), 20, Th.TEXT, true);
        if (face != null) acTemp.setTypeface(face);
        acTemp.setGravity(Gravity.CENTER);
        r.addView(minus, lp(0, dp(STEP), 0, 0, 0, 0, 1f));
        r.addView(acTemp, lp(dp(76), -2, 0, 0, 0, 0, 0));
        r.addView(plus, lp(0, dp(STEP), 0, 0, 0, 0, 1f));
        hold(act, r, "ic_climate");
        return r;
    }

    /** tempRow at a fixed width in the middle, under round buttons. */
    void addTempRow(LinearLayout col, int top) {
        LinearLayout.LayoutParams p = lp(dp(220), -2, top, 0, 0, 0, 0);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(tempRow(100, null), p);
    }

    /** Long-press opens the page a button belongs to. Returning true means letting go never also presses it. */
    static void hold(final MainActivity act, View v, final String ic) {
        final boolean sentry = "ic_shield".equals(ic);
        final int tab = "ic_climate".equals(ic) || "ic_power".equals(ic) ? 2
            : java.util.Arrays.asList("ic_lock", "ic_unlock", "ux_trunk", "ic_up", "ic_down", "ic_window", "ux_horn", "ic_light", "ic_flame").contains(ic) ? 1 : -1;
        if (!sentry && tab < 0) return; // a tap already opens the page
        v.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View x) {
            if (sentry) act.push(MorePageKt.SentryPage(act)); else act.selectTab(tab);
            return true;
        } });
    }

    /** One climate button. The caller must give both buttons of a pair the same size. */
    TextView stepper(String s, final int delta) {
        TextView t = text(s, 22, Th.TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(press(round(Th.veil(0x12), 100, 0)));
        t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { setTemp(delta); } });
        hold(act, t, "ic_climate");
        return t;
    }

    View addressRow(boolean centered) {
        LinearLayout r = hbox();
        r.setPadding(0, dp(8), 0, dp(8));
        if (centered) r.setGravity(Gravity.CENTER);
        ImageView pin = new ImageView(act);
        pin.setImageResource(icon("ic_pin"));
        pin.setImageTintList(ColorStateList.valueOf(Th.ACCENT));
        if (!centered) r.addView(pin, new LinearLayout.LayoutParams(dp(16), dp(16)));
        addressText = text(Tr.ts("Location unavailable"), 13, Th.SUB, false);
        addressText.setMaxLines(1);
        addressText.setEllipsize(TextUtils.TruncateAt.END);
        r.addView(addressText, centered ? lp(-2, -2, 0, 0, 0, 0, 0) : lp(0, -2, 0, 0, 8, 0, 1f));
        if (centered) {
            ImageView nav = new ImageView(act);
            nav.setImageResource(icon("ux_send"));
            nav.setImageTintList(ColorStateList.valueOf(Th.ACCENT));
            r.addView(nav, lp(dp(14), dp(14), 0, 0, 8, 0, 0));
        } else {
            TextView chev = text("›", 18, Th.MUTED, false);
            if (Tr.rtl()) chev.setScaleX(-1f);
            r.addView(chev);
        }
        r.setBackground(press(round(0, 12, 0)));
        r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { findCar(); } });
        return r;
    }

    /** Below the main part: Explore links only (the old Status card repeated what's already shown). */
    void buildBelow(LinearLayout col) {
        buildExplore(col);
    }

    void buildStatusCard(LinearLayout col) {
        LinearLayout st = card(16, 22);
        st.addView(label("Status"), lp(-1, -2, 0, 6, 0, 0, 0));
        statusBox = vbox();
        st.addView(statusBox);
        statusCard = st;
        col.addView(st, lp(-1, -2, 22, 0, 0, 0, 0));
        buildExplore(col);
    }

    void buildExplore(LinearLayout col) {
        LinearLayout ex = card(12, 22);
        ex.addView(row("ic_camera", "Live view", Th.AMBER, new Runnable() { public void run() { act.openLive(0); } }));
        ex.addView(powerRow());
        ex.addView(row("ux_battery", "Battery health", 0xFFB9A4FF, new Runnable() { public void run() { push(MorePageKt.BatteryPage(act)); } }));
        ex.addView(row("ic_bolt", "Charging", Th.ACCENT, new Runnable() { public void run() { push(new ChargingPage(act)); } }));
        ex.addView(row("ux_route", "Trips", Th.BLUE, new Runnable() { public void run() { push(new TripsPage(act)); } }));
        ex.addView(row("ux_shield", "Sentry & surveillance", 0xFFFF8A80, new Runnable() { public void run() { push(MorePageKt.SentryPage(act)); } }));
        col.addView(ex, lp(-1, -2, 12, 0, 0, 0, 0));
    }

    /** Start or turn off the car (parked only). Always asks for fingerprint, face, PIN or pattern. */
    View powerRow() {
        boolean on = false;
        try { com.overdrive.remote.api.CarSnapshot s = CarRepo.INSTANCE.cached(act); on = s != null && s.getAccOn(); } catch (Throwable ignored) {}
        final boolean wasOn = on;
        return row("wa_power", on ? "Turn car off" : "Start car", Th.ACCENT, new Runnable() { public void run() {
            Auth.confirm(act, wasOn ? "Turn your car off" : "Start your car",
                wasOn ? "Confirm it's you to switch the car off" : "Confirm it's you to switch the car on",
                new Runnable() { public void run() {
                    send(wasOn ? "Turning off" : "Starting", new Cmd() { public JSONObject run(Api a) {
                        return a.post(wasOn ? "/api/vehicle/power-off" : "/api/vehicle/power-on", new JSONObject(), 60000);
                    } });
                } });
        } });
    }

    View row(String ic, String t, int color, final Runnable click) {
        LinearLayout r = hbox();
        r.setPadding(dp(4), dp(10), dp(4), dp(10));
        ImageView iv = new ImageView(act);
        iv.setImageResource(icon(ic));
        iv.setImageTintList(ColorStateList.valueOf(color));
        GradientDrawable o = new GradientDrawable();
        o.setShape(GradientDrawable.OVAL);
        o.setColor(a(color, 0x24));
        iv.setBackground(o);
        iv.setPadding(dp(8), dp(8), dp(8), dp(8));
        r.addView(iv, new LinearLayout.LayoutParams(dp(36), dp(36)));
        r.addView(text(Tr.ts(t), 15, Th.TEXT, true), lp(0, -2, 0, 0, 14, 0, 1f));
        TextView chev = text("›", 22, Th.MUTED, false);
        if (Tr.rtl()) chev.setScaleX(-1f);
        r.addView(chev);
        r.setBackground(press(round(0, 14, 0)));
        r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { click.run(); } });
        return r;
    }

    View statusRow(String ic, String lbl, String value, int color) {
        LinearLayout row = hbox();
        row.setPadding(0, dp(7), 0, dp(7));
        ImageView iv = new ImageView(act);
        iv.setImageResource(icon(ic));
        int tint = color == Th.TEXT ? Th.ACCENT : color;
        iv.setImageTintList(ColorStateList.valueOf(tint));
        GradientDrawable o = new GradientDrawable();
        o.setShape(GradientDrawable.OVAL);
        o.setColor(a(tint, 0x24));
        iv.setBackground(o);
        iv.setPadding(dp(8), dp(8), dp(8), dp(8));
        row.addView(iv, new LinearLayout.LayoutParams(dp(34), dp(34)));
        row.addView(text(Tr.ts(lbl), 14, Th.MUTED2, false), lp(0, -2, 0, 0, 12, 8, 1f));
        TextView v = text(value, 14, color, true);
        v.setGravity(Gravity.END);
        v.setMaxWidth((int) (act.getResources().getDisplayMetrics().widthPixels * 0.55f));
        row.addView(v);
        return row;
    }

    /** Round control: circle with icon, label below; lit when active. */
    View circle(String ic, String lbl, boolean on, int color, final Runnable click) {
        LinearLayout b = vbox();
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout c = new FrameLayout(act);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(on ? a(color, 0x2A) : Th.veil(0x0E));
        g.setStroke(dp(1), on ? a(color, 0xB0) : Th.veil(0x2A));
        c.setBackground(new RippleDrawable(ColorStateList.valueOf(a(color, 0x44)), g, null));
        if (on) c.setElevation(dp(3));
        ImageView iv = new ImageView(act);
        iv.setImageResource(icon(ic));
        iv.setImageTintList(ColorStateList.valueOf(on ? color : Th.SUB));
        c.addView(iv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        b.addView(c, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView t = text(Tr.ts(lbl), 11.5f, on ? color : Th.SUB, on);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        t.setAutoSizeTextTypeUniformWithConfiguration(9, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        b.addView(t, lp(-1, dp(30), 8, 0, 0, 0, 0));
        c.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            v.performHapticFeedback(1);
            v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(80).withEndAction(new Runnable() { public void run() {
                c.animate().scaleX(1f).scaleY(1f).setDuration(160).start(); } }).start();
            click.run(); } });
        hold(act, c, ic);
        return b;
    }

    /** Square quick-control tile (Cards style). */
    View tile(String ic, String desc, boolean on, int color, final Runnable click) {
        FrameLayout t = new FrameLayout(act);
        t.setBackground(press(round(on ? a(color, 0x26) : Th.veil(0x0C), 16, 0)));
        t.setContentDescription(Tr.ts(desc));
        ImageView iv = new ImageView(act);
        iv.setImageResource(icon(ic));
        iv.setImageTintList(ColorStateList.valueOf(on ? color : Th.TEXT));
        t.addView(iv, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { v.performHapticFeedback(1); click.run(); } });
        hold(act, t, ic);
        return t;
    }

    // ------------------------------------------------------------ Tesla style

    void buildTesla(LinearLayout col) {
        LinearLayout top = vbox();
        top.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout r = hbox();
        r.setGravity(Gravity.CENTER);
        batIcon = new BatteryIcon(act);
        r.addView(batIcon, new LinearLayout.LayoutParams(dp(34), dp(16)));
        bigRange = text("--", 30, Th.TEXT, false);
        r.addView(bigRange, lp(-2, -2, 0, 0, 10, 0, 0));
        top.addView(r);
        subStatus = text("", 14, Th.MUTED2, false);
        top.addView(subStatus, lp(-2, -2, 6, 0, 0, 0, 0));
        col.addView(top, lp(-1, -2, 8, 0, 0, 0, 0));
        carImage = new ImageView(act);
        carImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        col.addView(preview ? carImage : new VehicleStage(carImage), lp(-1, dp(190), 6, 0, 0, 0, 0));
        sideRow = hbox();
        sideRow.setGravity(Gravity.CENTER);
        col.addView(sideRow, lp(-1, -2, 4, 0, 0, 0, 0));
        addTempRow(col, 16);
        rowsBox = vbox();
        col.addView(rowsBox, lp(-1, -2, 18, 0, 0, 0, 0));
    }

    View outline(String ic, String desc, boolean on, int color, final Runnable click) {
        FrameLayout c = new FrameLayout(act);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(on ? a(color, 0x22) : 0);
        g.setStroke(dp(1.5f), on ? color : Th.veil(0x55));
        c.setBackground(new RippleDrawable(ColorStateList.valueOf(a(color, 0x44)), g, null));
        c.setContentDescription(Tr.ts(desc));
        ImageView iv = new ImageView(act);
        iv.setImageResource(icon(ic));
        iv.setImageTintList(ColorStateList.valueOf(on ? color : Th.TEXT));
        c.addView(iv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        c.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { v.performHapticFeedback(1); click.run(); } });
        hold(act, c, ic);
        return c;
    }

    View listRow(String ic, String t, String sub, final Runnable click) {
        LinearLayout r = hbox();
        r.setPadding(dp(4), dp(14), dp(4), dp(14));
        ImageView iv = new ImageView(act);
        iv.setImageResource(icon(ic));
        iv.setImageTintList(ColorStateList.valueOf(Th.MUTED2));
        r.addView(iv, new LinearLayout.LayoutParams(dp(20), dp(20)));
        LinearLayout tx = vbox();
        TextView a1 = text(Tr.ts(t).toUpperCase(Locale.getDefault()), 14, Th.TEXT, true);
        a1.setLetterSpacing(Tr.rtl() ? 0f : 0.08f);
        tx.addView(a1);
        if (sub != null && !sub.isEmpty()) tx.addView(text(sub, 12, Th.MUTED, false), lp(-2, -2, 4, 0, 0, 0, 0));
        r.addView(tx, lp(0, -2, 0, 0, 18, 0, 1f));
        TextView chev = text("›", 20, Th.MUTED, false);
        if (Tr.rtl()) chev.setScaleX(-1f);
        r.addView(chev);
        r.setBackground(press(round(0, 10, 0)));
        r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { click.run(); } });
        return r;
    }

    View divider() {
        View v = new View(act);
        v.setBackgroundColor(Th.veil(0x14));
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1, dp(0.7f))));
        return v;
    }

    void applyTesla(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        batIcon.set(soc, charging);
        if (range >= 0) count(bigRange, range, "", " " + unit(s)); else count(bigRange, soc, "", "%");
        boolean locked = lk == 1;
        subStatus.setText(range >= 0 && soc >= 0 ? soc + "%" : "");
        subStatus.setVisibility(range >= 0 && soc >= 0 ? View.VISIBLE : View.GONE);
        sideRow.removeAllViews();
        sideRow.addView(outline("ic_climate", "A/C", s.getAcOn(), Th.BLUE, new Runnable() { public void run() { toggleClimate(); } }), lp(dp(52), dp(52), 0, 0, 0, 0, 0));
        sideRow.addView(outline("ux_trunk", "Trunk", false, Th.ACCENT, new Runnable() { public void run() { trunk(); } }), lp(dp(52), dp(52), 0, 0, 22, 0, 0));
        sideRow.addView(outline(locked ? "ic_lock" : "ic_unlock", locked ? "Unlock" : "Lock", !locked, Th.AMBER, new Runnable() { public void run() { toggleLock(); } }), lp(dp(52), dp(52), 0, 0, 22, 0, 0));
        rowsBox.removeAllViews();
        Double cab = s.getInsideTempC();
        rowsBox.addView(listRow("ic_climate", "Climate", Notif.join(s.getAcOn() ? Tr.ts("On") : Tr.ts("Off"), cab != null ? Tr.ts("Cabin") + " " + Units.tempU(cab) : ""), new Runnable() { public void run() { act.selectTab(2); } }));
        rowsBox.addView(divider());
        boolean wOpen = false;
        Map wm = s.getWindowsPercent();
        if (wm != null) for (Object v : wm.values()) if (v instanceof Number && ((Number) v).intValue() > 0) wOpen = true;
        rowsBox.addView(listRow("ic_tune", "Controls", Tr.ts("Windows") + " " + Tr.ts(wOpen ? "Open" : "Closed").toLowerCase(Locale.getDefault()), new Runnable() { public void run() { act.selectTab(1); } }));
        rowsBox.addView(divider());
        String ch = charging && s.getChargingKw() > 0.05 ? String.format(Locale.getDefault(), "%.1f kW", s.getChargingKw()) : charging ? Tr.ts("Charging") : Tr.ts("Not charging");
        rowsBox.addView(listRow("ic_bolt", "Charging", ch, new Runnable() { public void run() { push(new ChargingPage(act)); } }));
        rowsBox.addView(divider());
        final View locRow = listRow("ic_pin", "Location", "", new Runnable() { public void run() { findCar(); } });
        rowsBox.addView(locRow);
        teslaLoc = (LinearLayout) ((LinearLayout) locRow).getChildAt(1);
        rowsBox.addView(divider());
        rowsBox.addView(listRow("ic_camera", "Live view", "", new Runnable() { public void run() { act.openLive(0); } }));
        rowsBox.addView(divider());
        String sen = s.getSentryRecording() ? "Recording" : s.getSentryEnabled() ? "Armed" : "Off";
        rowsBox.addView(listRow("ic_shield", "Sentry", Tr.ts(sen), new Runnable() { public void run() { push(MorePageKt.SentryPage(act)); } }));
        rowsBox.addView(divider());
        rowsBox.addView(listRow("ux_route", "Trips", "", new Runnable() { public void run() { push(new TripsPage(act)); } }));
        rowsBox.addView(divider());
        rowsBox.addView(listRow("ux_battery", "Battery health", "", new Runnable() { public void run() { push(MorePageKt.BatteryPage(act)); } }));
        teslaAddress(s);
    }

    LinearLayout teslaLoc;

    void teslaAddress(CarSnapshot s) {
        final Double lat = s.getLat(), lng = s.getLng();
        if (lat == null || lng == null || teslaLoc == null) return;
        final String key = String.format(Locale.ROOT, "%.4f,%.4f", lat, lng);
        final TextView sub = text("", 12, Th.MUTED, false);
        teslaLoc.addView(sub, lp(-2, -2, 4, 0, 0, 0, 0));
        String known = ADDR.get(key);
        if (known != null) { sub.setText(known); return; }
        new Thread(new Runnable() { public void run() {
            final String a = lookup(act, lat, lng);
            if (a == null) return;
            ADDR.put(key, a);
            sub.post(new Runnable() { public void run() { sub.setText(a); } });
        } }).start();
    }

    // ------------------------------------------------------------ BYD style

    void buildByd(LinearLayout col) {
        LinearLayout r = hbox();
        r.setGravity(Gravity.BOTTOM);
        r.setBaselineAligned(false);
        bigRange = text("--", 64, Th.TEXT, false);
        bigRange.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        r.addView(bigRange);
        LinearLayout side = vbox();
        subStatus = text("", 12, Th.ACCENT, false);
        side.addView(subStatus);
        rangeUnit = text("KM", 14, Th.TEXT, true);
        side.addView(rangeUnit, lp(-2, -2, 4, 0, 0, 0, 0));
        r.addView(side, lp(0, -2, 0, 8, 10, 0, 1f));
        alertChip = text("", 11.5f, 0xFFFF6B6B, true);
        alertChip.setPadding(dp(10), dp(6), dp(10), dp(6));
        alertChip.setBackground(round(0x26FF6B6B, 100, 0));
        alertChip.setVisibility(View.GONE);
        alertChip.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (snap != null) showAlerts(alertList(act, snap)); } });
        r.addView(alertChip, lp(-2, -2, 0, 16, 0, 0, 0));
        col.addView(r, lp(-1, -2, 4, 0, 0, 0, 0));
        FrameLayout stage = new FrameLayout(act);
        View disc = new View(act) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float w = getWidth(), h = getHeight();
                float br = 0.7f + 0.3f * (float) Math.sin(SystemClock.uptimeMillis() / 900.0);
                p.setShader(new RadialGradient(w / 2, h * 0.62f, w * 0.55f, new int[]{a(Th.BLUE, (int) (0x48 * br)), a(Th.BLUE, (int) (0x18 * br)), 0}, new float[]{0, 0.6f, 1}, Shader.TileMode.CLAMP));
                c.save(); c.scale(1f, 0.42f, w / 2, h * 0.62f); c.drawCircle(w / 2, h * 0.62f, w * 0.55f, p); c.restore();
                p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(getResources().getDisplayMetrics().density * 1.2f);
                p.setColor(a(Th.BLUE, 0x55));
                RectF o = new RectF(w * 0.06f, h * 0.62f - w * 0.2f, w * 0.94f, h * 0.62f + w * 0.2f);
                c.drawOval(o, p); p.setStyle(Paint.Style.FILL);
                if (isShown()) postInvalidateDelayed(50);
            }
        };
        stage.addView(disc, new FrameLayout.LayoutParams(-1, -1));
        carImage = new ImageView(act);
        carImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, dp(170), Gravity.TOP);
        cl.topMargin = dp(10);
        stage.addView(preview ? carImage : new VehicleStage(carImage), cl);
        pctOnCar = text("", 26, Th.ACCENT, true);
        pctOnCar.setGravity(Gravity.CENTER);
        pctOnCar.setPadding(dp(16), dp(7), dp(16), dp(7));
        pctOnCar.setElevation(dp(6));
        pctOnCar.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { push(new ChargingPage(act)); } });
        col.addView(stage, lp(-1, dp(205), 0, 0, 0, 0, 0));
        LinearLayout pr = hbox();
        pr.setGravity(Gravity.CENTER);
        pr.addView(pctOnCar);
        col.addView(pr, lp(-1, -2, -4, 6, 0, 0, 0));
        col.addView(addressRow(true), lp(-1, -2, 4, 0, 0, 0, 0));
        greet = text("", 14, Th.MUTED2, false);
        greet.setGravity(Gravity.CENTER);
        greet.setVisibility(View.GONE);
        col.addView(greet, lp(-1, -2, 0, 0, 0, 0, 0));
        sideRow = new LinearLayout(act);
        sideRow.setBaselineAligned(false);
        col.addView(sideRow, lp(-1, -2, 16, 0, 0, 0, 0));
        LinearLayout ac = card(16, 18);
        LinearLayout ah = hbox();
        LinearLayout at = vbox();
        acTempBig = text(Units.tempU(new Prefs(act).getClimateTemp()), 26, Th.TEXT, false);
        at.addView(acTempBig);
        acSub = text(Tr.ts("A/C temperature"), 12.5f, Th.MUTED, false);
        at.addView(acSub, lp(-2, -2, 4, 0, 0, 0, 0));
        ah.addView(at, lp(0, -2, 0, 0, 0, 0, 1f));
        ah.addView(stepper("−", -1), lp(dp(STEP), dp(STEP), 0, 0, 0, 0, 0));
        ah.addView(stepper("+", 1), lp(dp(STEP), dp(STEP), 0, 0, 8, 10, 0));
        FrameLayout pw = new FrameLayout(act);
        ImageView pi = new ImageView(act);
        pi.setImageResource(icon("ic_power"));
        pw.addView(pi, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        pw.setContentDescription(Tr.ts("A/C"));
        pw.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { v.performHapticFeedback(1); toggleClimate(); } });
        hold(act, pw, "ic_climate");
        hold(act, ac, "ic_climate");
        acPower = pw;
        ah.addView(pw, new LinearLayout.LayoutParams(dp(44), dp(44)));
        ac.addView(ah);
        col.addView(ac, lp(-1, -2, 18, 0, 0, 0, 0));
        rowsBox = card(4, 18);
        col.addView(rowsBox, lp(-1, -2, 12, 0, 0, 0, 0));
    }

    Fuel fuel;

    void showAlerts(List<String> list) {
        if (list.isEmpty()) return;
        StringBuilder b = new StringBuilder();
        for (String x : list) { if (b.length() > 0) b.append('\n'); b.append("• ").append(x); }
        Tr.show(new AlertDialog.Builder(act, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(Tr.ts("Vehicle status")).setMessage(b.toString()).setPositiveButton(Tr.ts("Close"), null));
    }

    void applyByd(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        count(bigRange, range, "", "");
        rangeUnit.setText(unit(s).toUpperCase(Locale.ROOT));
        String eta = charging ? eta(s, soc) : "";
        subStatus.setText(charging ? (eta.isEmpty() ? Tr.ts("Charging") : Tr.ts("Time remaining") + " " + eta) : "");
        subStatus.setVisibility(charging ? View.VISIBLE : View.GONE);
        pctOnCar.setText(soc >= 0 ? (charging ? "⚡ " : "") + soc + "%" : "--");
        int pc = charging ? Th.AMBER : soc >= 0 && soc < 20 ? 0xFFFF6B6B : Th.ACCENT;
        pctOnCar.setTextColor(pc);
        pctOnCar.setBackground(round((Th.BG & 0x00FFFFFF) | 0xC8000000, 100, a(pc, 0x99)));
        greet.setText(Tr.ts(charging ? "Charging" : s.getAccOn() ? "Driving" : "Parked"));
        List<String> al = alertList(act, s);
        alertChip.setVisibility(al.isEmpty() ? View.GONE : View.VISIBLE);
        if (!al.isEmpty()) alertChip.setText("⚠ " + (al.size() == 1 ? al.get(0) : al.size() + " " + Tr.ts("alerts")));
        boolean locked = lk == 1;
        sideRow.removeAllViews();
        sideRow.addView(circle("ic_lock", "Lock", locked, Th.ACCENT, new Runnable() { public void run() { send("Lock", new Cmd() { public JSONObject run(Api a) { return a.lock(); } }); } }), new LinearLayout.LayoutParams(0, -2, 1f));
        sideRow.addView(circle("ic_unlock", "Unlock", !locked && lk == 2, Th.AMBER, new Runnable() { public void run() {
            Runnable go = new Runnable() { public void run() { send("Unlock", new Cmd() { public JSONObject run(Api a) { return a.unlock(); } }); } };
            if (new Prefs(act).getConfirmUnlock()) Auth.unlock(act, go, new Runnable() { public void run() { confirm("Unlock the car?", "All doors will unlock.", "Unlock", go); } }); else go.run(); } }), new LinearLayout.LayoutParams(0, -2, 1f));
        sideRow.addView(circle("ux_horn", "Horn", false, Th.ACCENT, new Runnable() { public void run() { flash(); } }), new LinearLayout.LayoutParams(0, -2, 1f));
        sideRow.addView(circle("ic_light", "Flash lights", false, Th.ACCENT, new Runnable() { public void run() {
            send("Flash lights", new Cmd() { public JSONObject run(Api a) { return a.flash(); } }); } }), new LinearLayout.LayoutParams(0, -2, 1f));
        GradientDrawable pg = new GradientDrawable();
        pg.setCornerRadius(dp(12));
        pg.setColor(s.getAcOn() ? Th.ACCENT : Th.veil(0x14));
        acPower.setBackground(pg);
        ((ImageView) ((FrameLayout) acPower).getChildAt(0)).setImageTintList(ColorStateList.valueOf(s.getAcOn() ? Th.ON_ACCENT : Th.TEXT));
        Double cab = s.getInsideTempC();
        acSub.setText(Notif.join(Tr.ts("A/C temperature"), cab != null ? Tr.ts("Cabin") + " " + Units.temp(cab) : ""));
        rowsBox.removeAllViews();
        boolean anyOpen = false;
        Map w = s.getWindowsPercent();
        if (w != null) for (Object v : w.values()) if (v instanceof Number && ((Number) v).intValue() > 0) anyOpen = true;
        rowsBox.addView(bydRow("ic_window", "Door and window states", anyOpen ? Tr.ts("Window open") : locked ? Tr.ts("Normal") : Tr.ts("Unlocked"), new Runnable() { public void run() { act.selectTab(1); } }));
        List<Integer> heat = null, cool = null;
        try { heat = s.getSeatHeat(); cool = s.getSeatCool(); } catch (Throwable ignored) {}
        boolean ht = false, cl = false;
        if (heat != null) for (Integer x : heat) if (x != null && x > 0) ht = true;
        if (cool != null) for (Integer x : cool) if (x != null && x > 0) cl = true;
        rowsBox.addView(bydRow("ux_seat", "Seat", ht ? Tr.ts("Heating on") : cl ? Tr.ts("Ventilation on") : Tr.ts("Off"), new Runnable() { public void run() { act.selectTab(2); } }));
        boolean tyreLow = false;
        for (String x : al) if (x.startsWith(Tr.ts("Low tyre pressure"))) tyreLow = true;
        final List<String> alf = al;
        rowsBox.addView(bydRow("ic_tyre", "Tyre pressure", tyreLow ? Tr.ts("Low tyre pressure") : Tr.ts("Normal"), new Runnable() { public void run() { showAlerts(alf); } }));
        rowsBox.addView(bydRow("ic_shield", "Sentry", Tr.ts(s.getSentryRecording() ? "Recording" : s.getSentryEnabled() ? "Armed" : "Off"), new Runnable() { public void run() { push(MorePageKt.SentryPage(act)); } }));
    }

    View bydRow(String ic, String t, String sub, Runnable click) {
        View v = listRow(ic, t, sub, click);
        // BYD rows keep normal case
        TextView title = (TextView) ((LinearLayout) ((LinearLayout) v).getChildAt(1)).getChildAt(0);
        title.setText(Tr.ts(t));
        title.setLetterSpacing(0f);
        title.setTextSize(15);
        ((LinearLayout) v).setPadding(dp(12), dp(14), dp(12), dp(14));
        return v;
    }

    // ------------------------------------------------------------ Sport style

    void buildSport(LinearLayout col) {
        greet = text("", 26, Th.TEXT, true);
        greet.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        col.addView(greet, lp(-1, -2, 6, 0, 0, 0, 0));
        col.addView(addressRow(false), lp(-1, -2, 0, 0, 0, 0, 0));
        alertBox = vbox();
        col.addView(alertBox, lp(-1, -2, 0, 0, 0, 0, 0));
        FrameLayout stage = new FrameLayout(act);
        ring = new Ring(act);
        FrameLayout.LayoutParams rl = new FrameLayout.LayoutParams(-1, dp(60), Gravity.TOP);
        rl.topMargin = dp(150); rl.leftMargin = dp(4); rl.rightMargin = dp(4);
        stage.addView(ring, rl);
        carImage = new ImageView(act);
        carImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        stage.addView(preview ? carImage : new VehicleStage(carImage), new FrameLayout.LayoutParams(-1, dp(190), Gravity.TOP));
        reflection = new ImageView(act);
        reflection.setScaleType(ImageView.ScaleType.FIT_CENTER);
        reflection.setScaleY(-1f);
        reflection.setAlpha(0.18f);
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(-1, dp(190), Gravity.TOP);
        fl.topMargin = dp(176);
        stage.addView(reflection, fl);
        View fade = new View(act);
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0, Th.BG}));
        FrameLayout.LayoutParams fdl = new FrameLayout.LayoutParams(-1, dp(80), Gravity.TOP);
        fdl.topMargin = dp(196);
        stage.addView(fade, fdl);
        col.addView(stage, lp(-1, dp(270), 4, 0, 0, 0, 0));
        statsRow = new LinearLayout(act);
        statsRow.setBaselineAligned(false);
        col.addView(statsRow, lp(-1, -2, 0, 0, 0, 0, 0));
        sideRow = hbox();
        sideRow.setGravity(Gravity.CENTER);
        col.addView(sideRow, lp(-1, -2, 22, 0, 0, 0, 0));
        addTempRow(col, 18);
    }

    ImageView reflection;
    Pulsar pulsar;

    LinearLayout stat(String value, String lbl, String ic) {
        LinearLayout b = vbox();
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView iv = new ImageView(act);
        iv.setImageResource(icon(ic));
        iv.setImageTintList(ColorStateList.valueOf(Th.ACCENT));
        b.addView(iv, new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView v = text(value, 24, Th.TEXT, true);
        b.addView(v, lp(-2, -2, 8, 0, 0, 0, 0));
        TextView l = text(Tr.ts(lbl).toUpperCase(Locale.getDefault()), 10.5f, Th.MUTED, true);
        l.setLetterSpacing(Tr.rtl() ? 0f : 0.12f);
        b.addView(l, lp(-2, -2, 4, 0, 0, 0, 0));
        return b;
    }

    void applySport(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        int hr = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        greet.setText(Tr.ts(hr < 12 ? "Good morning" : hr < 18 ? "Good afternoon" : "Good evening"));
        ring.color = charging ? Th.AMBER : Th.ACCENT;
        Bitmap art = null;
        try { art = VehicleProfile.INSTANCE.image(act); } catch (Throwable ignored) {}
        if (art != null) reflection.setImageBitmap(art); else reflection.setImageResource(icon("ic_car"));
        statsRow.removeAllViews();
        Double cab = s.getInsideTempC();
        statsRow.addView(stat(cab != null ? Units.temp(cab) : "--", "Cabin", "ic_temp"), new LinearLayout.LayoutParams(0, -2, 1f));
        statsRow.addView(stat(range >= 0 ? range + "" : "--", unit(s).equals("mi") ? "Miles" : "Range km", "ux_route"), new LinearLayout.LayoutParams(0, -2, 1f));
        statsRow.addView(stat(soc >= 0 ? soc + "%" : "--", charging ? "Charging" : "Battery", "ic_bolt"), new LinearLayout.LayoutParams(0, -2, 1f));
        boolean locked = lk == 1;
        sideRow.removeAllViews();
        sideRow.addView(outline(locked ? "ic_lock" : "ic_unlock", locked ? "Unlock" : "Lock", !locked, Th.AMBER, new Runnable() { public void run() { toggleLock(); } }), lp(dp(54), dp(54), 0, 0, 0, 0, 0));
        FrameLayout big = new FrameLayout(act);
        pulsar = new Pulsar(act, s.getAcOn() ? Th.BLUE : Th.ACCENT);
        big.addView(pulsar, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout inner = vbox();
        inner.setGravity(Gravity.CENTER);
        ImageView iv = new ImageView(act);
        iv.setImageResource(icon(s.getAcOn() ? "ic_stop" : "ic_power"));
        iv.setImageTintList(ColorStateList.valueOf(s.getAcOn() ? Th.BLUE : Th.ACCENT));
        inner.addView(iv, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView t1 = text(Tr.ts("Climate").toUpperCase(Locale.getDefault()), 11, Th.TEXT, true);
        t1.setLetterSpacing(Tr.rtl() ? 0f : 0.14f);
        inner.addView(t1, lp(-2, -2, 6, 0, 0, 0, 0));
        TextView t2 = text(Tr.ts(s.getAcOn() ? "Stop" : "Start").toUpperCase(Locale.getDefault()), 11, Th.MUTED2, true);
        t2.setLetterSpacing(Tr.rtl() ? 0f : 0.14f);
        inner.addView(t2, lp(-2, -2, 2, 0, 0, 0, 0));
        big.addView(inner, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        big.setContentDescription(Tr.ts(s.getAcOn() ? "Climate off" : "Climate on"));
        big.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { v.performHapticFeedback(1); toggleClimate(); } });
        hold(act, big, "ic_climate");
        sideRow.addView(big, lp(dp(128), dp(128), 0, 0, 26, 26, 0));
        sideRow.addView(outline("ux_horn", "Horn", false, Th.ACCENT, new Runnable() { public void run() { flash(); } }), lp(dp(54), dp(54), 0, 0, 0, 0, 0));
    }

    // ------------------------------------------------------------ lifecycle

    final Runnable tick = new Runnable() {
        public void run() {
            if (!shown) return;
            if (++ticks % 2 == 0 && !refreshing) refresh();
            tickHost.postDelayed(this, 15000);
        }
    };

    void refresh() {
        if (refreshing) return;
        refreshing = true;
        CarRepo.INSTANCE.refresh(act, new Function2<CarSnapshot, Exception, Unit>() {
            public Unit invoke(CarSnapshot s, Exception e) {
                refreshing = false;
                if (e != null) {
                    Hooks.status("Offline", Th.AMBER);
                    toast(e.getMessage() != null ? e.getMessage() : "Couldn't reach the car");
                } else if (s != null) apply(s, true);
                return Unit.INSTANCE;
            }
        });
    }

    @Override public void onShown() {
        if (shown) return;
        shown = true;
        showTemp();
        entrance();
        startHover();
        tickHost.removeCallbacks(tick);
        tickHost.postDelayed(tick, 15000);
        refresh();
    }

    @Override public void onHidden() {
        shown = false;
        if (tickHost != null) tickHost.removeCallbacks(tick);
        if (hover != null) { hover.cancel(); hover = null; }
        if (carImage != null) carImage.setTranslationY(0);
    }

    @Override public void onRefresh() { refresh(); }

    @Override public void onSnapshot(CarSnapshot s) { if (s != null) apply(s, true); }

    void startHover() {
        if (hover != null) hover.cancel();
        final float d = dp(style == Sty.HERO ? 5 : 3);
        hover = ValueAnimator.ofFloat(0f, 1f);
        hover.setDuration(4200);
        hover.setRepeatCount(ValueAnimator.INFINITE);
        hover.setRepeatMode(ValueAnimator.REVERSE);
        hover.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        if (x != null && !x.hovers()) { hover = null; return; }
        hover.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator x) { if (carImage != null) { carImage.setTranslationY(-d * (Float) x.getAnimatedValue()); placeAnchors(); } }
        });
        hover.start();
    }

    // ------------------------------------------------------------ data

    static String unit(CarSnapshot s) { return Units.distUnit(s); }

    static int rangeIn(CarSnapshot s) {
        return Units.range(s);
    }

    void apply(CarSnapshot s, boolean animate) {
        snap = s;
        if (!preview) Hooks.status(s.getCharging() ? "Charging" : s.getAccOn() ? "Car on" : "Parked",
            System.currentTimeMillis() - s.getUpdatedAt() < 120000 ? Th.ACCENT : Th.MUTED2);
        Bitmap art = null;
        try { art = VehicleProfile.INSTANCE.image(act); } catch (Throwable ignored) {}
        if (art != null) carImage.setImageBitmap(art); else carImage.setImageResource(icon("ic_car"));
        VehicleStage.bind(carImage, s, reflection);
        carImage.post(new Runnable() { public void run() { placeAnchors(); } });
        Double socD = s.getSoc();
        int soc = socD == null ? -1 : (int) Math.round(socD);
        int range = rangeIn(s);
        boolean charging = s.getCharging();
        int lk = s.getLockOverall();
        if (x != null) x.apply(s, soc, range, charging, lk);
        else if (style == Sty.HERO) applyHero(s, soc, range, charging, lk);
        else if (style == Sty.CARDS) applyCards(s, soc, range, charging, lk);
        else if (style == Sty.TESLA) applyTesla(s, soc, range, charging, lk);
        else if (style == Sty.BYD) applyByd(s, soc, range, charging, lk);
        else applySport(s, soc, range, charging, lk);
        showTemp();
        fuel.update(s);
        if (addressText != null) address(s);
        if (alertBox != null) alerts(s);
        if (statusBox != null) status(s);
    }

    void applyHero(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        int warm = Th.AMBER;
        title.setText(Tr.ts(charging ? "CHARGING" : s.getAccOn() ? "CAR ON" : "PARKED"));
        ring.color = charging ? warm : Th.ACCENT;
        ring.invalidate();
        boolean locked = lk == 1;
        int bc = charging ? warm : locked ? Th.ACCENT : warm;
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor((Th.BG & 0x00FFFFFF) | 0xC0000000);
        bg.setStroke(dp(1), a(bc, 0x99));
        badge.setBackground(bg);
        badge.setElevation(dp(6));
        badgeIcon.setImageResource(icon(charging ? "ic_bolt" : locked ? "ic_lock" : "ic_unlock"));
        badgeIcon.setImageTintList(ColorStateList.valueOf(bc));
        badge.setContentDescription(Tr.ts(locked ? "Locked" : "Unlocked"));
        count(socBig, soc, "", "%");
        bar.set(soc, charging ? warm : Th.ACCENT, charging);
        if (charging) {
            rightLabel.setText(Tr.ts("Full in about").toUpperCase(Locale.getDefault()));
            String eta = eta(s, soc);
            rightBig.setTag(null);
            rightBig.setText(eta.isEmpty() ? "--" : eta);
            String kw = s.getChargingKw() > 0.05 ? String.format(Locale.getDefault(), "%.1f kW", s.getChargingKw()) : "";
            chargeLine.setText(Notif.join(kw, added(soc), range >= 0 ? range + " " + unit(s) + " " + Tr.ts("range") : ""));
            chargeLine.setVisibility(View.VISIBLE);
        } else {
            rightLabel.setText(Tr.ts("Remaining range").toUpperCase(Locale.getDefault()));
            count(rightBig, range, "", " " + unit(s));
            chargeLine.setVisibility(View.GONE);
        }
        controls.removeAllViews();
        List<View> cs = new ArrayList<View>();
        if (charging) {
            cs.add(circle("ic_bolt", "Charging", true, warm, new Runnable() { public void run() { push(new ChargingPage(act)); } }));
            cs.add(circle("ic_climate", "A/C", s.getAcOn(), Th.BLUE, new Runnable() { public void run() { toggleClimate(); } }));
            cs.add(circle("ic_flame", "Heat battery", false, warm, new Runnable() { public void run() { batteryHeat(); } }));
            cs.add(circle(locked ? "ic_lock" : "ic_unlock", locked ? "Locked" : "Unlocked", true, locked ? Th.ACCENT : warm, new Runnable() { public void run() { toggleLock(); } }));
            cs.add(circle("ux_horn", "Horn", false, Th.ACCENT, new Runnable() { public void run() { flash(); } }));
        } else {
            cs.add(circle(locked ? "ic_lock" : "ic_unlock", locked ? "Locked" : "Unlocked", true, locked ? Th.ACCENT : warm, new Runnable() { public void run() { toggleLock(); } }));
            cs.add(circle("ic_climate", "A/C", s.getAcOn(), Th.BLUE, new Runnable() { public void run() { toggleClimate(); } }));
            cs.add(circle("ic_window", "Close windows", false, Th.ACCENT, new Runnable() { public void run() { closeWindows(); } }));
            cs.add(circle("ux_trunk", "Trunk", false, Th.ACCENT, new Runnable() { public void run() { trunk(); } }));
            cs.add(circle("ux_horn", "Horn", false, Th.ACCENT, new Runnable() { public void run() { flash(); } }));
        }
        for (View v : cs) controls.addView(v, new LinearLayout.LayoutParams(0, -2, 1f));
    }

    void applyCards(CarSnapshot s, int soc, int range, boolean charging, int lk) {
        count(rangeBig, range, "", "");
        rangeUnit.setText(unit(s));
        miniBar.set(soc, charging ? Th.AMBER : Th.ACCENT, charging);
        String kw = charging && s.getChargingKw() > 0.05 ? String.format(Locale.getDefault(), " · ⚡ %.1f kW", s.getChargingKw()) : charging ? " · " + Tr.ts("Charging") : "";
        socSmall.setText((soc >= 0 ? soc + "%" : "--") + kw);
        socSmall.setTextColor(charging ? Th.AMBER : Th.SUB);
        boolean locked = lk == 1;
        quick.removeAllViews();
        quick.addView(tile(locked ? "ic_lock" : "ic_unlock", locked ? "Unlock" : "Lock", true, locked ? Th.ACCENT : Th.AMBER, new Runnable() { public void run() { toggleLock(); } }), lp(0, dp(58), 0, 0, 0, 0, 1f));
        quick.addView(tile("ux_trunk", "Trunk", false, Th.ACCENT, new Runnable() { public void run() { trunk(); } }), lp(0, dp(58), 0, 0, 8, 0, 1f));
        quick.addView(tile("ux_horn", "Find car", false, Th.ACCENT, new Runnable() { public void run() { flash(); } }), lp(0, dp(58), 0, 0, 8, 0, 1f));
        quick.addView(tile("ic_window", "Close windows", false, Th.ACCENT, new Runnable() { public void run() { closeWindows(); } }), lp(0, dp(58), 0, 0, 8, 0, 1f));
        acSwitch.setChecked(s.getAcOn());
        Double cab = s.getInsideTempC();
        Integer fan = s.getFanLevel();
        acSub.setText(Notif.join(cab != null ? Tr.ts("Cabin") + " " + Units.temp(cab) : "", s.getAcOn() && fan != null ? Tr.ts("Fan") + " " + fan : ""));
        List<Integer> heat = null, cool = null;
        try { heat = s.getSeatHeat(); cool = s.getSeatCool(); } catch (Throwable ignored) {}
        String on = "";
        String[] names = {"Driver", "Passenger", "Rear L", "Rear R"};
        for (int i = 0; i < 4; i++) {
            int h = heat != null && i < heat.size() && heat.get(i) != null ? heat.get(i) : 0;
            int c = cool != null && i < cool.size() && cool.get(i) != null ? cool.get(i) : 0;
            int col = h > 0 ? 0xFFFF8A3D : c > 0 ? Th.BLUE : 0;
            GradientDrawable g = round(col != 0 ? a(col, 0x30) : 0, 7, col != 0 ? col : Th.veil(0x30));
            seatCells[i].setBackground(g);
            if ((h > 0 || c > 0) && on.isEmpty()) on = Tr.ts(names[i]) + " · " + (h > 0 ? Tr.ts("Heat") + " " + h : Tr.ts("Cool") + " " + c);
        }
        seatSub.setText(on.isEmpty() ? Tr.ts("Off") : on);
    }

    String eta(CarSnapshot s, int soc) {
        try {
            android.content.SharedPreferences p = act.getSharedPreferences("od_notif", 0);
            int start = p.getInt("startSoc", -1);
            long at = p.getLong("startAt", 0);
            long mins = (System.currentTimeMillis() - at) / 60000;
            if (soc > start && start >= 0 && mins >= 5 && soc < 100) {
                long left = Math.round((100 - soc) / ((soc - start) / (double) mins));
                if (left > 0 && left < 48 * 60) return left < 60 ? left + " min" : (left / 60) + " h " + (left % 60) + " m";
            }
        } catch (Throwable ignored) {}
        return "";
    }

    String added(int soc) {
        int start = act.getSharedPreferences("od_notif", 0).getInt("startSoc", -1);
        return soc > start && start >= 0 ? "+" + (soc - start) + "%" : "";
    }

    // ------------------------------------------------------------ address, alerts, status

    static final Map<String, String> ADDR = new HashMap<String, String>();

    void address(CarSnapshot s) {
        final Double lat = s.getLat(), lng = s.getLng();
        if (lat == null || lng == null) { addressText.setText(Tr.ts("Location unavailable")); return; }
        final String key = String.format(Locale.ROOT, "%.4f,%.4f", lat, lng);
        String known = ADDR.get(key);
        if (known != null) { addressText.setText(known); return; }
        addressText.setText(String.format(Locale.getDefault(), "%.5f, %.5f", lat, lng));
        new Thread(new Runnable() { public void run() {
            final String a = lookup(act, lat, lng);
            if (a == null) return;
            ADDR.put(key, a);
            addressText.post(new Runnable() { public void run() { addressText.setText(a); } });
        } }).start();
    }

    /** Street and town for a position, using the phone's geocoder (null if unavailable). */
    @SuppressWarnings("deprecation")
    static String lookup(android.content.Context c, double lat, double lng) {
        try {
            if (!Geocoder.isPresent()) return null;
            List<Address> r = new Geocoder(c, Locale.getDefault()).getFromLocation(lat, lng, 1);
            if (r == null || r.isEmpty()) return null;
            Address ad = r.get(0);
            String street = ad.getThoroughfare() != null ? ad.getThoroughfare() + (ad.getSubThoroughfare() != null ? " " + ad.getSubThoroughfare() : "") : null;
            String town = ad.getLocality() != null ? ad.getLocality() : ad.getSubAdminArea();
            if (street == null && town == null) return ad.getAddressLine(0);
            return street == null ? town : town == null ? street : street + ", " + town;
        } catch (Throwable t) { return null; }
    }

    /** Things worth a look: open windows, unlocked while parked, sentry recording, low battery, low tyres. */
    static List<String> alertList(android.content.Context c, CarSnapshot s) {
        List<String> out = new ArrayList<String>();
        Map w = s.getWindowsPercent();
        String[][] names = {{"lf", "The front-left window is open"}, {"rf", "The front-right window is open"},
            {"lr", "The rear-left window is open"}, {"rr", "The rear-right window is open"}};
        if (w != null) for (String[] n : names) {
            Object v = w.get(n[0]);
            if (v instanceof Number && ((Number) v).intValue() > 0) out.add(Tr.ts(n[1]));
        }
        if (s.getLockOverall() == 2 && !s.getAccOn()) out.add(Tr.ts("The car is unlocked"));
        if (s.getSentryRecording()) out.add(Tr.ts("Sentry is recording"));
        Double soc = s.getSoc();
        if (soc != null && soc < 20 && !s.getCharging()) out.add(Tr.ts("Battery is low"));
        try {
            int low = Notif.lowKpa(c);
            List<CarSnapshot.Tyre> ty = s.getTyres();
            if (ty != null) for (CarSnapshot.Tyre t : ty) {
                Double k = t.getKPa();
                if (k == null && t.getPsi() != null) k = t.getPsi() * 6.89476;
                if (k != null && k > 20 && k < low) out.add(Tr.ts("Low tyre pressure") + ": " + Tr.ts(t.getName()));
            }
        } catch (Throwable ignored) {}
        return out;
    }

    void alerts(CarSnapshot s) {
        alertBox.removeAllViews();
        final List<String> list = alertList(act, s);
        if (list.isEmpty()) return;
        LinearLayout r = hbox();
        r.setPadding(dp(12), dp(10), dp(12), dp(10));
        boolean cardsStyle = style == Sty.CARDS;
        r.setBackground(press(round(cardsStyle ? cardFill() : a(Th.AMBER, 0x1C), 16, cardsStyle ? (Th.light() ? 0 : Th.veil(0x1C)) : a(Th.AMBER, 0x55))));
        if (cardsStyle && Th.light()) r.setElevation(dp(2));
        TextView n = text(String.valueOf(list.size()), 12, cardsStyle ? Th.BG : Th.BG, true);
        n.setGravity(Gravity.CENTER);
        GradientDrawable nb = new GradientDrawable();
        nb.setCornerRadius(dp(11));
        nb.setColor(cardsStyle ? Th.TEXT : Th.AMBER);
        n.setBackground(nb);
        n.setMinWidth(dp(22));
        r.addView(n, new LinearLayout.LayoutParams(-2, dp(22)));
        TextView t = text(list.get(0), 14, Th.TEXT, false);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        r.addView(t, lp(0, -2, 0, 0, 10, 6, 1f));
        TextView chev = text("›", 18, Th.MUTED, false);
        if (Tr.rtl()) chev.setScaleX(-1f);
        r.addView(chev);
        r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            StringBuilder b = new StringBuilder();
            for (String x : list) { if (b.length() > 0) b.append('\n'); b.append("• ").append(x); }
            Tr.show(new AlertDialog.Builder(act, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(Tr.ts("Vehicle status")).setMessage(b.toString()).setPositiveButton(Tr.ts("Close"), null));
        } });
        alertBox.addView(r, lp(-1, -2, 8, 0, 0, 0, 0));
    }

    void status(CarSnapshot s) {
        statusBox.removeAllViews();
        Double cab = s.getInsideTempC();
        statusBox.addView(statusRow("ic_temp", "Cabin", cab != null ? Units.tempU(cab) : "--", Th.TEXT));
        Integer fan = s.getFanLevel();
        statusBox.addView(statusRow("ic_climate", "Climate", s.getAcOn() ? Tr.ts("On") + (fan != null ? " · " + Tr.ts("Fan") + " " + fan : "") : Tr.ts("Off"), s.getAcOn() ? Th.BLUE : Th.TEXT));
        boolean anyOpen = false;
        Map w = s.getWindowsPercent();
        if (w != null) for (Object v : w.values()) if (v instanceof Number && ((Number) v).intValue() > 0) anyOpen = true;
        statusBox.addView(statusRow("ic_window", "Windows", w == null || w.isEmpty() ? "--" : anyOpen ? Tr.ts("Open") : Tr.ts("Closed"), anyOpen ? Th.AMBER : Th.TEXT));
        String sentry = s.getSentryRecording() ? "Recording" : s.getSentryActive() ? "Watching" : s.getSentryEnabled() ? "Armed" : "Off";
        statusBox.addView(statusRow("ic_shield", "Sentry", Tr.ts(sentry), s.getSentryEnabled() ? Th.ACCENT : Th.TEXT));
        StringBuilder tyres = new StringBuilder();
        try {
            List<CarSnapshot.Tyre> ty = s.getTyres();
            boolean mi = "mi".equalsIgnoreCase(s.getDistanceUnit());
            if (ty != null) for (CarSnapshot.Tyre t : ty) {
                Double k = t.getKPa();
                if (k == null && t.getPsi() != null) k = t.getPsi() * 6.89476;
                if (k == null || k < 20) continue;
                if (tyres.length() > 0) tyres.append("  ");
                tyres.append(Units.pValue(k));
            }
            if (tyres.length() > 0) tyres.append(" " + Units.pUnit(s));
        } catch (Throwable ignored) {}
        statusBox.addView(statusRow("ic_tyre", "Tyres", tyres.length() > 0 ? tyres.toString() : "--", Th.TEXT));
    }

    // ------------------------------------------------------------ views

    /** Small battery outline with fill (Tesla). */
    static final class BatteryIcon extends View {
        int pct = -1; boolean charging;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        BatteryIcon(android.content.Context c) { super(c); }
        void set(int pct, boolean ch) { this.pct = pct; this.charging = ch; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.4f * d); p.setColor(Th.MUTED2);
            r.set(d, d, w - 4 * d, h - d); c.drawRoundRect(r, 3 * d, 3 * d, p);
            p.setStyle(Paint.Style.FILL);
            r.set(w - 3.5f * d, h * 0.3f, w - d, h * 0.7f); c.drawRoundRect(r, d, d, p);
            if (pct >= 0) {
                p.setColor(charging ? 0xFF3DDC84 : pct < 20 ? 0xFFFF6B6B : 0xFF3DDC84);
                r.set(3 * d, 3 * d, 3 * d + (w - 9 * d) * Math.min(100, pct) / 100f, h - 3 * d);
                c.drawRoundRect(r, 1.5f * d, 1.5f * d, p);
            }
        }
    }

    /** Glowing pulsing circle (Sport's big button). */
    static final class Pulsar extends View {
        final int color;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Pulsar(android.content.Context c, int color) { super(c); this.color = color; setLayerType(LAYER_TYPE_SOFTWARE, null); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density, cx = w / 2, cy = h / 2;
            float rad = Math.min(w, h) / 2 - 8 * d;
            float t = (SystemClock.uptimeMillis() % 2400) / 2400f;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx, cy, rad + 8 * d, new int[]{(Th.BG & 0x00FFFFFF) | 0xF0000000, a(color, 0x30)}, new float[]{0.7f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, rad, p); p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * d); p.setColor(color); p.setShadowLayer(14 * d, 0, 0, color);
            c.drawCircle(cx, cy, rad, p); p.clearShadowLayer();
            p.setStrokeWidth(1.5f * d); p.setColor(a(color, (int) (0xA0 * (1 - t))));
            c.drawCircle(cx, cy, rad + 6 * d * t, p);
            p.setStrokeWidth(1f * d); p.setColor(a(color, 0x66));
            for (int i = 0; i < 24; i++) {
                double an = Math.PI * 2 * i / 24 + t * 0.5;
                float r1 = rad - 10 * d, r2 = rad - (i % 2 == 0 ? 16 : 13) * d;
                c.drawLine(cx + r1 * (float) Math.cos(an), cy + r1 * (float) Math.sin(an), cx + r2 * (float) Math.cos(an), cy + r2 * (float) Math.sin(an), p);
            }
            p.setStyle(Paint.Style.FILL);
            postInvalidateDelayed(40);
        }
    }

    /** The glowing ring under the car (Hero). */
    static final class Ring extends View {
        int color = Th.ACCENT;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        Ring(android.content.Context c) { super(c); setLayerType(LAYER_TYPE_SOFTWARE, null); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            float pulse = 0.75f + 0.25f * (float) Math.sin(SystemClock.uptimeMillis() / 700.0);
            r.set(6 * d, 6 * d, w - 6 * d, h - 6 * d);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(w / 2, h / 2, w / 2, a(color, (int) (0x40 * pulse)), 0, Shader.TileMode.CLAMP));
            c.save(); c.scale(1f, h / w, w / 2, h / 2); c.drawCircle(w / 2, h / 2, w / 2, p); c.restore();
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f * d);
            p.setColor(a(color, (int) (0xC0 * pulse)));
            p.setShadowLayer(10 * d, 0, 0, a(color, 0xCC));
            c.drawOval(r, p);
            p.clearShadowLayer();
            postInvalidateDelayed(50);
        }
    }

    /** Battery bar: rounded track, glowing fill; moving stripes while charging. */
    static final class Bar extends View {
        int pct = -1, color = Th.ACCENT;
        boolean charging;
        final int hDp;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        Bar(android.content.Context c, int hDp) { super(c); this.hDp = hDp; }
        void set(int pct, int color, boolean charging) { this.pct = pct; this.color = color; this.charging = charging; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), rad = h / 2;
            p.setShader(null);
            p.setColor(Th.veil(0x1C));
            r.set(0, 0, w, h); c.drawRoundRect(r, rad, rad, p);
            if (pct < 0) return;
            float fw = Math.max(h, w * Math.min(100, pct) / 100f);
            r.set(0, 0, fw, h);
            p.setShader(new LinearGradient(0, 0, fw, 0, Th.blend(color, Th.BG, 0.35f), color, Shader.TileMode.CLAMP));
            c.drawRoundRect(r, rad, rad, p);
            p.setShader(null);
            if (charging) {
                c.save();
                android.graphics.Path clip = new android.graphics.Path();
                clip.addRoundRect(r, rad, rad, android.graphics.Path.Direction.CW);
                c.clipPath(clip);
                float step = h * 1.4f, off = (SystemClock.uptimeMillis() / 30f) % (step * 2);
                p.setColor(0x33FFFFFF);
                for (float x = -step * 2 + off; x < fw + h; x += step * 2) {
                    android.graphics.Path s = new android.graphics.Path();
                    s.moveTo(x, h); s.lineTo(x + step, h); s.lineTo(x + step + h, 0); s.lineTo(x + h, 0); s.close();
                    c.drawPath(s, p);
                }
                c.restore();
                postInvalidateDelayed(40);
            }
        }
    }
}
