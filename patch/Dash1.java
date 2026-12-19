package com.overdrive.remote.alive;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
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
import java.util.List;
import java.util.Map;

import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import kotlin.jvm.functions.Function2;

/**
 * The 1.2.1 home dashboard, rebuilt as a 2.0 Page: car name with a live dot, count-up range
 * and battery, the car hovering over an underglow that pulses amber while charging, lock / unlock /
 * find / lights, the glowing charge gauge, quick actions, status, Explore links and location.
 * Plain Java (no lambdas or Kotlin runtime features beyond the function interfaces).
 */
public final class Dash1 extends Page {
    // CoxyDash x Mobile Monitor palette
    static int TEXT, MUTED, ACCENT, CYAN, AMBER, GOLD, ON_ACCENT;
    static final int RED = 0xFFFF8A80;
    static int CARD, STROKE, TRACK;

    /** Pull the current theme's colours (Settings > Theme). */
    static void syncTheme() {
        TEXT = Th.TEXT; MUTED = Th.MUTED2; ACCENT = Th.ACCENT; CYAN = Th.BLUE; AMBER = Th.AMBER; GOLD = Th.GOLD; ON_ACCENT = Th.ON_ACCENT;
        CARD = Th.veil(0x14); STROKE = Th.veil(0x1F); TRACK = Th.veil(0x1F);
    }

    static boolean rtl() { return Tr.rtl(); }
    static { syncTheme(); }

    private final MainActivity act;
    private CarSnapshot snap;
    private boolean shown, refreshing, error;
    private int ticks;

    private TextView carName, sub, rangeText, socText, socUnit, chargeText, lockTitle, locText;
    private ImageView carImage;
    private Pulse live;
    private Glow glow;
    private Gauge gauge;
    private Tile tLock, tUnlock, tClimate, tSentry;
    private LinearLayout statusBox;
    private TextView acTemp;
    private Fuel fuel;
    private ValueAnimator hover;

    public Dash1(MainActivity host) {
        super(host);
        act = host;
        Th.load(host);
        syncTheme();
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
        // translate before upper-casing, or the translation table can't match it
        TextView t = text(Tr.ts(s).toUpperCase(java.util.Locale.getDefault()), 11, MUTED, true);
        t.setLetterSpacing(rtl() ? 0f : 0.12f); // spacing breaks joined Arabic letters
        return t;
    }

    GradientDrawable round(int color, float r, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    static GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    static int dim(int c, int a) { return (c & 0x00FFFFFF) | (a << 24); }

    RippleDrawable press(GradientDrawable base) {
        return new RippleDrawable(ColorStateList.valueOf(dim(ACCENT, 0x33)), base, null);
    }

    LinearLayout.LayoutParams lp(int w, int h, int top, int bottom, int start, int end, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(0, dp(top), 0, dp(bottom));
        p.setMarginStart(dp(start)); p.setMarginEnd(dp(end)); // start/end so Arabic mirrors correctly
        return p;
    }

    LinearLayout.LayoutParams full(int top) { return lp(-1, -2, top, 0, 0, 0, 0); }

    LinearLayout vbox(int pad) {
        LinearLayout l = new LinearLayout(act);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        return l;
    }

    LinearLayout hbox() {
        LinearLayout l = new LinearLayout(act);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    LinearLayout card(int pad) {
        LinearLayout c = vbox(pad);
        c.setBackground(round(CARD, 20, STROKE));
        return c;
    }

    static void spring(View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View view, MotionEvent e) {
                int a = e.getAction();
                if (a == MotionEvent.ACTION_DOWN) view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(90).start();
                else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)
                    view.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(new OvershootInterpolator(3f)).start();
                return false;
            }
        });
    }

    TextView pill(String s, boolean filled, View.OnClickListener click) {
        TextView t = text(s, 15.5f, filled ? ON_ACCENT : ACCENT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(15), dp(14), dp(15), dp(14));
        t.setBackground(press(round(filled ? ACCENT : 0, 100, filled ? 0 : dim(ACCENT, 0x66))));
        t.setOnClickListener(click);
        spring(t);
        return t;
    }

    LinearLayout grid(int cols, List<View> views) {
        LinearLayout root = vbox(0);
        for (int i = 0; i < views.size(); i += cols) {
            LinearLayout line = hbox();
            // no baseline alignment: a tile whose label wraps would otherwise sit lower than its neighbours
            line.setBaselineAligned(false);
            line.setGravity(Gravity.TOP);
            for (int k = 0; k < cols; k++) {
                View v = i + k < views.size() ? views.get(i + k) : new View(act);
                line.addView(v, lp(0, -1, 0, 0, k == 0 ? 0 : 10, 0, 1f)); // equal heights per row
            }
            root.addView(line, full(i == 0 ? 0 : 10));
        }
        return root;
    }

    void toast(String s) { Tr.makeText(act, s, Toast.LENGTH_SHORT).show(); }

    interface Cmd { JSONObject run(Api a); }

    void send(final Tile tile, final String label, final Cmd cmd) {
        if (tile != null) tile.setBusy(true);
        toast(label + "…");
        CarRepo.INSTANCE.command(act, label, new Function1<Api, JSONObject>() {
            public JSONObject invoke(Api a) { return cmd.run(a); }
        }, new Function2<Boolean, String, Unit>() {
            public Unit invoke(Boolean ok, String msg) {
                if (tile != null) tile.setBusy(false);
                toast(msg);
                return Unit.INSTANCE;
            }
        });
    }

    /** Climate - or +. While the climate runs, the car gets the new target straight away. */
    TextView step(String s, final int delta) {
        TextView t = text(s, 22, TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(press(round(CARD, 100, STROKE)));
        t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            final int to = StyleHome.stepTemp(act, delta);
            acTemp.setText(Units.temp(to));
            if (snap != null && snap.getAcOn())
                send(null, "Climate " + Units.temp(to), new Cmd() { public JSONObject run(Api a) { return a.climateTemp(to); } });
        } });
        StyleHome.hold(act, t, "ic_climate");
        return t;
    }

    void confirm(String title, String msg, String yes, final Runnable r) {
        Tr.show(new AlertDialog.Builder(act, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(title).setMessage(msg)
            .setPositiveButton(yes, new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { r.run(); }
            })
            .setNegativeButton("Cancel", null));
    }

    static String ago(long ms) {
        if (ms <= 0) return "never";
        long s = (System.currentTimeMillis() - ms) / 1000;
        if (s < 60) return "just now";
        if (s < 3600) return (s / 60) + " min ago";
        if (s < 86400) return (s / 3600) + " h ago";
        return (s / 86400) + " d ago";
    }

    void countTo(final TextView tv, int target, final String suffix) {
        Object tag = tv.getTag();
        int from = tag instanceof Integer ? (Integer) tag : 0;
        tv.setTag(target);
        ValueAnimator a = ValueAnimator.ofInt(from, target);
        a.setDuration(900);
        a.setInterpolator(new DecelerateInterpolator(2f));
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator x) { tv.setText(x.getAnimatedValue() + suffix); }
        });
        a.start();
    }

    // ------------------------------------------------------------ build

    @Override public View build() {
        LinearLayout col = vbox(18);

        carName = text("", 1, TEXT, false); // name lives in the top bar only

        // status lives in the top bar (top right, beside the car name)
        live = new Pulse(act);
        sub = text("", 1, MUTED, false);
        Hooks.onStatusTap = new Runnable() { public void run() { toast("Refreshing…"); refresh(false); } };
        Hooks.status("Connecting…", MUTED);

        LinearLayout metrics = hbox();
        metrics.setGravity(Gravity.CENTER);
        rangeText = text("--", 30, TEXT, true);
        socText = text("--", 30, TEXT, true);
        socUnit = text("%", 17, MUTED, true);
        metrics.setBaselineAligned(false);
        metrics.addView(rangeText);
        metrics.addView(text("  |  ", 26, MUTED, false));
        LinearLayout socBox = hbox();
        socBox.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // keep "85%" together in Arabic
        socBox.setGravity(Gravity.BOTTOM);
        socBox.addView(socText);
        socBox.addView(socUnit);
        metrics.addView(socBox);
        col.addView(metrics, full(6));
        TextView cap = text("Estimated range · Battery", 12, MUTED, false);
        cap.setGravity(Gravity.CENTER);
        col.addView(cap, full(4));
        fuel = new Fuel(act);
        col.addView(fuel, full(10));

        FrameLayout stage = new FrameLayout(act);
        glow = new Glow(act);
        stage.addView(glow, new FrameLayout.LayoutParams(-1, -1));
        carImage = new ImageView(act);
        carImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        stage.addView(new VehicleStage(carImage), new FrameLayout.LayoutParams(-1, -1));
        col.addView(stage, lp(-1, dp(220), 10, 0, 0, 0, 0));

        chargeText = text("", 13, MUTED, false);
        chargeText.setGravity(Gravity.CENTER);
        col.addView(chargeText, lp(-1, -2, 0, 14, 0, 0, 0));

        lockTitle = text("Unknown", 14, TEXT, true); // not shown: the Lock/Unlock tiles already show it

        tLock = new Tile(this, "ic_lock", "Lock", new View.OnClickListener() {
            public void onClick(View v) { send(tLock, "Lock", new Cmd() { public JSONObject run(Api a) { return a.lock(); } }); }
        });
        tUnlock = new Tile(this, "ic_unlock", "Unlock", new View.OnClickListener() {
            public void onClick(View v) {
                final Runnable go = new Runnable() { public void run() {
                    send(tUnlock, "Unlock", new Cmd() { public JSONObject run(Api a) { return a.unlock(); } }); } };
                if (new Prefs(act).getConfirmUnlock()) Auth.unlock(act, go, new Runnable() { public void run() { confirm("Unlock the car?", "All doors will unlock.", "Unlock", go); } }); else go.run();
            }
        });
        final Tile[] find = new Tile[1];
        find[0] = new Tile(this, "ux_horn", "Horn", new View.OnClickListener() {
            public void onClick(View v) { send(find[0], "Find car", new Cmd() { public JSONObject run(Api a) { return a.findCar(); } }); }
        });
        final Tile[] lights = new Tile[1];
        lights[0] = new Tile(this, "ic_light", "Lights", new View.OnClickListener() {
            public void onClick(View v) { send(lights[0], "Flash lights", new Cmd() { public JSONObject run(Api a) { return a.flash(); } }); }
        });
        List<View> hero = new ArrayList<View>();
        hero.add(tLock); hero.add(tUnlock); hero.add(find[0]); hero.add(lights[0]);
        col.addView(grid(4, hero));

        gauge = new Gauge(act); // kept off-screen; battery is shown once, at the top

        col.addView(label("Quick actions"), lp(-1, -2, 22, 10, 4, 0, 0));
        tClimate = new Tile(this, "ic_climate", "Climate", new View.OnClickListener() {
            public void onClick(View v) {
                final boolean on = snap != null && snap.getAcOn();
                final int t = new Prefs(act).getClimateTemp();
                send(tClimate, on ? "Climate off" : "Climate " + Units.temp(t), new Cmd() {
                    public JSONObject run(Api a) { return on ? a.climateOff() : a.climateOn(t); } });
            }
        });
        tSentry = new Tile(this, "ic_shield", "Sentry", new View.OnClickListener() {
            public void onClick(View v) {
                final boolean on = snap != null && snap.getSentryEnabled();
                send(tSentry, on ? "Disarm sentry" : "Arm sentry", new Cmd() {
                    public JSONObject run(Api a) { return on ? a.sentryDisable() : a.sentryEnable(); } });
            }
        });
        Tile tLive = new Tile(this, "ic_camera", "Live view", new View.OnClickListener() {
            public void onClick(View v) { act.openLive(0); }
        });
        final Tile[] trunk = new Tile[1];
        trunk[0] = new Tile(this, "ic_up", "Trunk", new View.OnClickListener() {
            public void onClick(View v) {
                confirm("Open the trunk?", "The tailgate will open.", "Open", new Runnable() { public void run() {
                    send(trunk[0], "Trunk", new Cmd() { public JSONObject run(Api a) { return a.trunk("open"); } }); } });
            }
        });
        final Tile[] close = new Tile[1];
        close[0] = new Tile(this, "ic_window", "Close windows", new View.OnClickListener() {
            public void onClick(View v) { send(close[0], "Close windows", new Cmd() { public JSONObject run(Api a) { return a.windows(0, 2); } }); }
        });
        final Tile[] vent = new Tile[1];
        vent[0] = new Tile(this, "ic_down", "Vent", new View.OnClickListener() {
            public void onClick(View v) {
                confirm("Vent the windows?", "All windows will open slightly.", "Vent", new Runnable() { public void run() {
                    send(vent[0], "Vent windows", new Cmd() { public JSONObject run(Api a) {
                        JSONObject last = new JSONObject();
                        for (int area = 1; area <= 4; area++) last = a.windowPercent(area, 15);
                        return last; } }); } });
            }
        });
        Tile tMap = new Tile(this, "ic_pin", "Find my car", new View.OnClickListener() {
            public void onClick(View v) { push(new FindCarPage(act)); }
        });
        Tile tCharge = new Tile(this, "ic_bolt", "Charging", new View.OnClickListener() {
            public void onClick(View v) { push(new ChargingPage(act)); }
        });
        Tile tTrips = new Tile(this, "ux_route", "Trips", new View.OnClickListener() {
            public void onClick(View v) { push(new TripsPage(act)); }
        });
        List<View> qa = new ArrayList<View>();
        qa.add(tClimate); qa.add(tSentry); qa.add(tLive); qa.add(trunk[0]); qa.add(close[0]); qa.add(vent[0]);
        qa.add(tCharge); qa.add(tTrips); qa.add(tMap);
        LinearLayout temp = hbox();
        acTemp = text(Units.temp(new Prefs(act).getClimateTemp()), 20, TEXT, true);
        acTemp.setGravity(Gravity.CENTER);
        temp.addView(step("−", -1), lp(0, dp(StyleHome.STEP), 0, 0, 0, 0, 1f));
        temp.addView(acTemp, lp(dp(76), -2, 0, 0, 0, 0, 0));
        temp.addView(step("+", 1), lp(0, dp(StyleHome.STEP), 0, 0, 0, 0, 1f));
        StyleHome.hold(act, temp, "ic_climate");
        col.addView(temp, lp(-1, -2, 0, 10, 0, 0, 0));
        col.addView(grid(3, qa));

        LinearLayout st = card(18);
        st.addView(label("Status"), lp(-1, -2, 0, 8, 0, 0, 0));
        statusBox = vbox(0);
        st.addView(statusBox);
        col.addView(st, full(22));

        LinearLayout ex = card(18);
        ex.addView(label("Explore"), lp(-1, -2, 0, 4, 0, 0, 0));
        ex.addView(row("ux_battery", "Battery health", "State of health and cell data", 0xFFB9A4FF, new Runnable() {
            public void run() { push(MorePageKt.BatteryPage(act)); } }));
        ex.addView(row("ux_shield", "Sentry & surveillance", "Arm, configure and review", RED, new Runnable() {
            public void run() { push(MorePageKt.SentryPage(act)); } }));
        ex.addView(row("ic_bolt", "Charging", "Sessions, costs and charge limit", ACCENT, new Runnable() {
            public void run() { push(new ChargingPage(act)); } }));
        ex.addView(row("ux_route", "Trips", "Drives, efficiency and driving scores", CYAN, new Runnable() {
            public void run() { push(new TripsPage(act)); } }));
        col.addView(ex, full(12));

        LinearLayout loc = card(18);
        loc.addView(label("Location"), lp(-1, -2, 0, 8, 0, 0, 0));
        locText = text("Location unavailable", 14, MUTED, false);
        loc.addView(locText);
        loc.addView(pill("Open in Maps", false, new View.OnClickListener() { public void onClick(View v) { openMap(); } }), full(12));
        col.addView(loc, lp(-1, -2, 12, 28, 0, 0, 0));
        col.setPadding(col.getPaddingLeft(), col.getPaddingTop(), col.getPaddingRight(), col.getPaddingBottom() + OdWheel.room(act));

        CarSnapshot cached = null;
        try { cached = CarRepo.INSTANCE.cached(act); } catch (Throwable ignored) {}
        if (cached != null) apply(cached, false);

        ScrollView sv = new ScrollView(act);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));
        return sv;
    }

    View row(String ic, String title, String subtitle, int color, final Runnable click) {
        LinearLayout r = hbox();
        r.setPadding(dp(4), dp(12), dp(4), dp(12));
        ImageView iv = new ImageView(act);
        iv.setImageResource(icon(ic));
        iv.setImageTintList(ColorStateList.valueOf(color));
        iv.setBackground(oval(dim(color, 0x24)));
        iv.setPadding(dp(9), dp(9), dp(9), dp(9));
        r.addView(iv, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout t = vbox(0);
        t.addView(text(title, 15, TEXT, true));
        TextView s = text(subtitle, 12.5f, MUTED, false);
        t.addView(s, full(4));
        r.addView(t, lp(0, -2, 0, 0, 14, 0, 1f));
        TextView chev = text("›", 22, MUTED, false);
        if (rtl()) chev.setScaleX(-1f);
        r.addView(chev);
        r.setBackground(press(round(0, 14, 0)));
        r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { click.run(); } });
        spring(r);
        return r;
    }

    View statusRow(String ic, String label, String value, int color) {
        LinearLayout row = hbox();
        row.setPadding(0, dp(7), 0, dp(7));
        int tint = (color == TEXT || color == MUTED) ? ACCENT : color;
        ImageView iv = new ImageView(act);
        iv.setImageResource(icon(ic));
        iv.setImageTintList(ColorStateList.valueOf(tint));
        iv.setBackground(oval(dim(tint, 0x24)));
        iv.setPadding(dp(8), dp(8), dp(8), dp(8));
        row.addView(iv, new LinearLayout.LayoutParams(dp(34), dp(34)));
        row.addView(text(label, 14, MUTED, false), lp(0, -2, 0, 0, 12, 8, 1f));
        TextView v = text(value, 14, color, true);
        v.setGravity(Gravity.END);
        v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
        v.setMaxWidth((int) (act.getResources().getDisplayMetrics().widthPixels * 0.55f));
        row.addView(v);
        return row;
    }

    void openMap() {
        if (snap == null || snap.getLat() == null || snap.getLng() == null) { toast("No GPS position from the car yet"); return; }
        double lat = snap.getLat(), lng = snap.getLng();
        try { act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + lat + "," + lng + "?q=" + lat + "," + lng + "(My car)"))); }
        catch (Exception e) {
            try { act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=" + lat + "," + lng))); }
            catch (Exception e2) { toast("No maps app installed"); }
        }
    }

    // ------------------------------------------------------------ lifecycle

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!shown) return;
            if (!refreshing && !error && snap != null)
                Hooks.status(snap.getAccOn() ? "Car on" : "Parked", live.color);
            if (++ticks % 2 == 0 && !refreshing) refresh(true);
            live.postDelayed(this, 15000);
        }
    };

    void refresh(boolean quiet) {
        if (refreshing) return;
        refreshing = true;
        // refreshes quietly; the live dot shows freshness
        CarRepo.INSTANCE.refresh(act, new Function2<CarSnapshot, Exception, Unit>() {
            public Unit invoke(CarSnapshot s, Exception e) {
                refreshing = false;
                if (e != null) {
                    error = true;
                    live.color = AMBER;
                    Hooks.status("Offline", AMBER);
                    toast(e.getMessage() != null ? e.getMessage() : "Couldn't reach the car");
                } else if (s != null) apply(s, true);
                return Unit.INSTANCE;
            }
        });
    }

    @Override public void onShown() {
        if (shown) return;
        shown = true;
        acTemp.setText(Units.temp(new Prefs(act).getClimateTemp()));
        startHover();
        live.removeCallbacks(tick);
        live.postDelayed(tick, 15000);
        refresh(false);
    }

    @Override public void onHidden() {
        shown = false;
        if (live != null) live.removeCallbacks(tick);
        if (hover != null) { hover.cancel(); hover = null; }
        if (carImage != null) carImage.setTranslationY(0);
    }

    @Override public void onRefresh() { refresh(false); }

    @Override public void onSnapshot(CarSnapshot s) { if (s != null) apply(s, true); }

    void startHover() {
        if (hover != null) hover.cancel();
        final float d = dp(5);
        hover = ValueAnimator.ofFloat(0f, 1f);
        hover.setDuration(4200);
        hover.setRepeatCount(ValueAnimator.INFINITE);
        hover.setRepeatMode(ValueAnimator.REVERSE);
        hover.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        hover.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator x) { carImage.setTranslationY(-d * (Float) x.getAnimatedValue()); }
        });
        hover.start();
    }

    // ------------------------------------------------------------ data

    void apply(CarSnapshot s, boolean animate) {
        snap = s;
        error = false;
        sub.setTextColor(MUTED);
        live.color = System.currentTimeMillis() - s.getUpdatedAt() < 120000 ? ACCENT : MUTED;
        Hooks.status(s.getAccOn() ? "Car on" : "Parked", live.color);

        try { carName.setText(VehicleProfile.INSTANCE.name(act)); } catch (Throwable ignored) {}
        Bitmap art = null;
        try { art = VehicleProfile.INSTANCE.image(act); } catch (Throwable ignored) {}
        if (art != null) carImage.setImageBitmap(art); else carImage.setImageResource(icon("ic_car"));
        VehicleStage.bind(carImage, s, null);

        Double soc = s.getSoc();
        int rk = Units.range(s);
        Integer range = rk < 0 ? null : rk;
        String unit = Units.distUnit(s);
        if (soc != null) { if (animate) countTo(socText, (int) Math.round(soc), ""); else socText.setText(String.valueOf(Math.round(soc))); }
        else socText.setText("--");
        if (range != null) { if (animate) countTo(rangeText, range, " " + unit); else rangeText.setText(range + " " + unit); }
        else rangeText.setText("--");

        boolean charging = s.getCharging();
        glow.charging = charging;
        glow.invalidate();
        String cl = s.getChargingLabel() != null ? s.getChargingLabel().trim() : "";
        String clLow = cl.toLowerCase();
        boolean useful = !cl.isEmpty() && !(clLow.equals("unavailable") || clLow.equals("unknown") || clLow.equals("n/a")
            || clLow.equals("null") || clLow.equals("none") || clLow.equals("--") || clLow.equals("-"));
        // the top bar already says "Charging": only the power is new information here
        String ct = charging && s.getChargingKw() > 0.05 ? String.format(java.util.Locale.getDefault(), "⚡ %.1f kW", s.getChargingKw())
            : charging ? "" : useful ? cl : "";
        chargeText.setText(ct);
        chargeText.setTextColor(charging ? ACCENT : MUTED);
        chargeText.setVisibility(ct.isEmpty() ? View.GONE : View.VISIBLE);
        gauge.set(soc, range != null ? range + " " + unit + " range" : "range --",
            charging && s.getChargingKw() > 0.05 ? String.format("⚡ Charging · %.1f kW", s.getChargingKw())
                : charging ? "⚡ Charging" : "Not charging", charging);

        int lk = s.getLockOverall();
        lockTitle.setText(lk == 1 ? "Locked" : lk == 2 ? "Unlocked" : "Unknown");
        lockTitle.setTextColor(lk == 1 ? ACCENT : lk == 2 ? AMBER : MUTED);
        tLock.setActive(lk == 1, ACCENT);
        tUnlock.setActive(lk == 2, AMBER);
        tClimate.setActive(s.getAcOn(), CYAN);
        tClimate.caption.setText(s.getAcOn() ? "Climate on" : "Climate");
        tSentry.setActive(s.getSentryEnabled(), ACCENT);
        tSentry.caption.setText(s.getSentryRecording() ? "Recording" : s.getSentryEnabled() ? "Sentry on" : "Sentry");

        acTemp.setText(Units.temp(new Prefs(act).getClimateTemp()));
        fuel.update(s);
        statusBox.removeAllViews();
        Double cab = s.getInsideTempC();
        statusBox.addView(statusRow("ic_temp", "Cabin", cab != null ? Units.tempU(cab) : "--", TEXT));
        Integer fan = s.getFanLevel();
        statusBox.addView(statusRow("ic_climate", "Climate", s.getAcOn() ? "On" + (fan != null ? " · fan " + fan : "") : "Off",
            s.getAcOn() ? CYAN : TEXT));
        Map w = s.getWindowsPercent();
        StringBuilder open = new StringBuilder();
        String[][] names = {{"lf", "front L"}, {"rf", "front R"}, {"lr", "rear L"}, {"rr", "rear R"}};
        if (w != null) for (String[] n : names) {
            Object v = w.get(n[0]);
            if (v instanceof Number && ((Number) v).intValue() > 0) {
                if (open.length() > 0) open.append(", ");
                open.append(n[1]).append(' ').append(((Number) v).intValue()).append('%');
            }
        }
        statusBox.addView(statusRow("ic_window", "Windows", w == null || w.isEmpty() ? "--" : open.length() == 0 ? "Closed" : open.toString(),
            open.length() == 0 ? TEXT : AMBER));
        String sentry = s.getSentryRecording() ? "Recording" : s.getSentryActive() ? "Watching" : s.getSentryEnabled() ? "Armed" : "Off";
        statusBox.addView(statusRow("ic_shield", "Sentry", sentry, s.getSentryEnabled() ? ACCENT : TEXT));
        statusBox.addView(statusRow("ic_power", "Car", s.getAccOn() ? "On" : "Off / parked", TEXT));

        if (s.getLat() != null && s.getLng() != null)
            locText.setText(String.format("%.5f, %.5f", s.getLat(), s.getLng()));
        else locText.setText("Location unavailable");
    }

    // ------------------------------------------------------------ views

    /** Action tile: icon in a tinted circle, caption; lights up when active, breathes while busy. */
    static final class Tile extends LinearLayout {
        final ImageView iconV;
        final TextView caption;
        final Dash1 d;
        boolean busy;
        ObjectAnimator breath;

        Tile(Dash1 d, String ic, String cap, final View.OnClickListener click) {
            super(d.act);
            this.d = d;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER);
            setPadding(d.dp(4), d.dp(14), d.dp(4), d.dp(12));
            iconV = new ImageView(d.act);
            iconV.setImageResource(d.icon(ic));
            addView(iconV, new LinearLayout.LayoutParams(d.dp(44), d.dp(44)));
            caption = d.text(cap, 12, MUTED, true);
            caption.setGravity(Gravity.CENTER);
            caption.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            // longer languages: wrap onto two lines and shrink a little rather than cut off
            caption.setMaxLines(2);
            caption.setEllipsize(android.text.TextUtils.TruncateAt.END);
            caption.setLineSpacing(0f, 0.95f);
            caption.setAutoSizeTextTypeUniformWithConfiguration(9, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            addView(caption, new LinearLayout.LayoutParams(-1, d.dp(32)));
            ((LinearLayout.LayoutParams) caption.getLayoutParams()).topMargin = d.dp(8);
            setActive(false, ACCENT);
            setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { if (!busy) { v.performHapticFeedback(1); click.onClick(v); } }
            });
            StyleHome.hold(d.act, this, ic);
            spring(this);
        }

        void setActive(boolean on, int color) {
            setBackground(d.press(d.round(on ? dim(color, 0x1F) : CARD, 20, on ? dim(color, 0x99) : STROKE)));
            iconV.setImageTintList(ColorStateList.valueOf(on ? ON_ACCENT : TEXT));
            iconV.setBackground(on ? oval(color) : oval(dim(ACCENT, 0x24)));
            iconV.setPadding(d.dp(10), d.dp(10), d.dp(10), d.dp(10));
            caption.setTextColor(on ? color : MUTED);
        }

        void setBusy(boolean b) {
            busy = b;
            setAlpha(b ? 0.6f : 1f);
            if (breath != null) breath.cancel();
            if (b) {
                breath = ObjectAnimator.ofFloat(iconV, "alpha", 1f, 0.3f);
                breath.setDuration(600);
                breath.setRepeatCount(ValueAnimator.INFINITE);
                breath.setRepeatMode(ValueAnimator.REVERSE);
                breath.start();
            } else iconV.setAlpha(1f);
        }
    }

    /** "Live" dot sending out a ripple ring. */
    static final class Pulse extends View {
        int color = ACCENT;
        float f;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        Pulse(Context c) {
            super(c);
            a.setDuration(1800);
            a.setRepeatCount(ValueAnimator.INFINITE);
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator x) { f = (Float) x.getAnimatedValue(); invalidate(); }
            });
        }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); a.start(); }
        @Override protected void onDetachedFromWindow() { a.cancel(); super.onDetachedFromWindow(); }
        @Override protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy);
            p.setColor(color);
            p.setAlpha((int) ((1 - f) * 120));
            c.drawCircle(cx, cy, r * (0.35f + 0.65f * f), p);
            p.setAlpha(255);
            c.drawCircle(cx, cy, r * 0.35f, p);
        }
    }

    /** Glow pool under the car; teal at rest, pulsing amber while charging. */
    static final class Glow extends View {
        boolean charging;
        float f;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        Glow(Context c) {
            super(c);
            a.setDuration(3200);
            a.setRepeatCount(ValueAnimator.INFINITE);
            a.setRepeatMode(ValueAnimator.REVERSE);
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator x) { f = (Float) x.getAnimatedValue(); invalidate(); }
            });
        }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); a.start(); }
        @Override protected void onDetachedFromWindow() { a.cancel(); super.onDetachedFromWindow(); }
        @Override protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() * 0.80f;
            float rx = getWidth() * (0.38f + 0.04f * f), ry = getHeight() * 0.16f;
            if (rx <= 0) return;
            int core = charging ? GOLD : ACCENT;
            int al = charging ? (int) (0x55 + 0x50 * f) : (int) (0x38 + 0x20 * f);
            p.setShader(new RadialGradient(cx, cy, rx, new int[]{dim(core, al), 0}, null, Shader.TileMode.CLAMP));
            c.save();
            c.scale(1f, ry / rx, cx, cy);
            c.drawCircle(cx, cy, rx, p);
            c.restore();
        }
    }

    /** The glowing 270° charge gauge with flowing current while charging. */
    static final class Gauge extends View {
        final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), arc = new Paint(Paint.ANTI_ALIAS_FLAG),
            glow = new Paint(Paint.ANTI_ALIAS_FLAG), flow = new Paint(Paint.ANTI_ALIAS_FLAG),
            dot = new Paint(Paint.ANTI_ALIAS_FLAG), big = new Paint(Paint.ANTI_ALIAS_FLAG), small = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF rect = new RectF();
        float shown, target, phase, breathe;
        boolean known, charging;
        String line1 = "--", line2 = "", line3 = "";
        int color = ACCENT;
        ValueAnimator sweep;
        final ValueAnimator loop = ValueAnimator.ofFloat(0f, 1f);

        Gauge(Context c) {
            super(c);
            setLayerType(LAYER_TYPE_SOFTWARE, null);
            for (Paint p : new Paint[]{track, arc, glow, flow}) { p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); }
            Typeface tf = Typeface.create("sans-serif-medium", Typeface.NORMAL);
            big.setColor(TEXT); big.setTextAlign(Paint.Align.CENTER); big.setTypeface(tf);
            small.setTextAlign(Paint.Align.CENTER); small.setTypeface(tf);
            loop.setDuration(2400);
            loop.setRepeatCount(ValueAnimator.INFINITE);
            loop.setInterpolator(new LinearInterpolator());
            loop.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator x) {
                    phase = (Float) x.getAnimatedValue();
                    breathe = (float) (Math.sin(phase * Math.PI * 2) * 0.5 + 0.5);
                    invalidate();
                }
            });
        }

        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); loop.start(); }
        @Override protected void onDetachedFromWindow() { loop.cancel(); if (sweep != null) sweep.cancel(); super.onDetachedFromWindow(); }

        void set(Double soc, String l2, String l3, boolean ch) {
            known = soc != null;
            target = soc == null ? 0f : Math.max(0f, Math.min(100f, soc.floatValue()));
            line2 = l2; line3 = l3; charging = ch;
            color = soc == null ? MUTED : soc < 20 ? RED : soc < 50 ? AMBER : ACCENT;
            final float from = shown;
            if (sweep != null) sweep.cancel();
            sweep = ValueAnimator.ofFloat(0f, 1f);
            sweep.setDuration(1100);
            sweep.setInterpolator(new DecelerateInterpolator(2.2f));
            sweep.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator x) {
                    shown = from + (target - from) * (Float) x.getAnimatedValue();
                    line1 = known ? String.valueOf(Math.round(shown)) : "--";
                    invalidate();
                }
            });
            sweep.start();
        }

        @Override protected void onMeasure(int w, int h) {
            int s = MeasureSpec.getSize(w);
            setMeasuredDimension(s, (int) (s * 0.86f));
        }

        @Override protected void onDraw(Canvas c) {
            float size = Math.min(getWidth(), getHeight() / 0.86f);
            float stroke = size * 0.055f, r = size * 0.40f, cx = getWidth() / 2f, cy = getHeight() * 0.55f;
            rect.set(cx - r, cy - r, cx + r, cy + r);
            float start = 135f, total = 270f, sw = total * shown / 100f;
            track.setStrokeWidth(stroke); track.setColor(TRACK);
            c.drawArc(rect, start, total, false, track);
            if (sw > 0.5f) {
                glow.setStrokeWidth(stroke * 1.9f);
                glow.setColor(dim(color, (int) (0x30 + 0x40 * breathe)));
                glow.setMaskFilter(new BlurMaskFilter(stroke * 1.4f, BlurMaskFilter.Blur.NORMAL));
                c.drawArc(rect, start, sw, false, glow);
                arc.setStrokeWidth(stroke);
                SweepGradient sg = new SweepGradient(cx, cy, new int[]{CYAN, color, color, CYAN}, new float[]{0f, 0.3f, 0.7f, 1f});
                Matrix m = new Matrix(); m.setRotate(start - 10f, cx, cy); sg.setLocalMatrix(m);
                arc.setShader(sg);
                c.drawArc(rect, start, sw, false, arc);
                if (charging) {
                    flow.setStrokeWidth(stroke * 0.45f);
                    flow.setColor(0xCCFFFFFF);
                    float dash = stroke * 0.9f;
                    flow.setPathEffect(new DashPathEffect(new float[]{dash, dash * 2.2f}, -phase * dash * 3.2f * 6f));
                    c.drawArc(rect, start, sw, false, flow);
                }
                double a = Math.toRadians(start + sw);
                float tx = cx + r * (float) Math.cos(a), ty = cy + r * (float) Math.sin(a);
                dot.setColor(GOLD);
                dot.setMaskFilter(new BlurMaskFilter(stroke * (0.8f + breathe * 0.6f), BlurMaskFilter.Blur.NORMAL));
                dot.setAlpha(160);
                c.drawCircle(tx, ty, stroke * 0.9f, dot);
                dot.setMaskFilter(null); dot.setAlpha(255);
                c.drawCircle(tx, ty, stroke * 0.62f, dot);
            }
            big.setTextSize(size * 0.22f);
            c.drawText(line1, cx - (known ? size * 0.03f : 0f), cy + size * 0.03f, big);
            if (known) {
                small.setTextSize(size * 0.075f); small.setColor(MUTED);
                c.drawText("%", cx + big.measureText(line1) / 2f + size * 0.015f, cy - size * 0.06f, small);
            }
            small.setTextSize(size * 0.068f); small.setColor(TEXT);
            c.drawText(line2, cx, cy + size * 0.14f, small);
            small.setTextSize(size * 0.052f); small.setColor(charging ? ACCENT : MUTED);
            c.drawText(line3, cx, cy + size * 0.22f, small);
        }
    }
}
