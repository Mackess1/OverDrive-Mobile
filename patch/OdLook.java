package com.overdrive.remote.alive;

import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.MainActivity;
import com.overdrive.remote.Prefs;
import com.overdrive.remote.VehicleProfile;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.ux.Page;
import com.overdrive.remote.ux.ViewsKt;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import kotlin.Unit;

/**
 * The five 4.0 Home looks, in the chosen colour theme (Daylight is always light).
 *  Watch: how long the car has been parked, what came near it in the last hour, tyres at the corners.
 *  Command centre: range and tyres, the temperature, and four big controls that say what they'd change.
 *  One hand: one sentence about the car, with the controls in a sheet where your thumb is.
 *  Daylight: light and plain for bright sun, with today's driving.
 *  Map: today's drives and where the car is, over the whole screen.
 * OdShow shares these controls for Studio, Cabin, Pulse, Glow and Dock.
 */
class OdLook extends Page {
    static final String[] CORNERS = {"Front left", "Front right", "Rear left", "Rear right"};
    final MainActivity act;
    final int style;
    boolean preview;
    CarSnapshot snap;
    LinearLayout col, chips, seen;
    TextView mapPower;
    TextView rangeT, socT, timer, since, inside, target, km, kwh, cost, mapTop;
    final TextView[] tyres = new TextView[4];
    OdKit.Rev bar;
    OdSentry.Radar radar;
    OdMap map;
    Fuel fuel;
    final List<Ctl> ctls = new ArrayList<>();
    View[] sliders;
    LinearLayout sheet;
    long parkedSince;

    OdLook(MainActivity host, int style) { super(host); act = host; this.style = style; Th.load(host); }

    static OdLook forPreview(MainActivity host, int style) {
        OdLook l = style >= Sty.CALLOUTS && style <= Sty.SPARK ? new OdMore(host, style) : style == Sty.CUSTOM ? new MyHome(host) :
            style >= Sty.STUDIO && style <= Sty.DOCK ? new OdShow(host, style) : new OdLook(host, style);
        l.preview = true;
        return l;
    }

    @Override public String getTitle() { return Tr.ts("Home"); }

    @Override public boolean isRoot() { return true; }

    int dp(float v) { return OdKit.dp(act, v); }

    boolean day() { return style == Sty.DAYLIGHT; }

    int text() { return day() ? 0xFF0F1B2A : Th.TEXT; }

    int sub() { return day() ? 0xFF3E4C5D : Th.SUB; }

    /** Daylight keeps the theme's accent when it can be read on white, else a teal that can. */
    int acc() { return !day() || luma(Th.ACCENT) < 0.2 ? Th.ACCENT : 0xFF0B6E7F; }

    int onAcc() { return day() ? 0xFFFFFFFF : Th.ON_ACCENT; }

    static double luma(int c) {
        double s = 0;
        int[] v = {c >> 16 & 255, c >> 8 & 255, c & 255};
        double[] k = {0.2126, 0.7152, 0.0722};
        for (int i = 0; i < 3; i++) { double x = v[i] / 255.0; s += k[i] * (x <= 0.03928 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4)); }
        return s;
    }

    GradientDrawable card(float radius) { return day() ? OdKit.outline(act, 0xFFFFFFFF, 0xFFDCE4EA, radius) : OdKit.outline(act, Th.CARD, Th.veil(0x18), radius); }

    LinearLayout panel(float pad) {
        LinearLayout p = OdKit.col(act);
        p.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        p.setBackground(card(20));
        return p;
    }

    @Override public View build() {
        if (!preview) {
            Hooks.onStatusTap = () -> { Tr.makeText(act, "Refreshing…", 0).show(); refresh(); };
            Hooks.status("Connecting…", Th.MUTED2);
        }
        try { snap = CarRepo.INSTANCE.cached(act); } catch (RuntimeException none) { /* no reading yet */ }
        View v;
        if (style == Sty.ROUTE) v = mapLook();
        else {
            ScrollView s = new ScrollView(act);
            s.setFillViewport(true);
            s.setVerticalScrollBarEnabled(false);
            if (day()) s.setBackgroundColor(0xFFF1F5F8);
            col = OdKit.col(act);
            col.setPadding(dp(18), dp(10), dp(18), dp(24));
            s.addView(col, new ScrollView.LayoutParams(-1, -2));
            layout();
            if (!preview && style != Sty.CUSTOM) add(new TalkButton(act, null).ink(text()), 12);
            v = s;
        }
        update(snap);
        if (!preview) extras();
        return v;
    }

    void layout() {
        if (style == Sty.SENTINEL) watch(); else if (style == Sty.PITWALL) centre(); else if (style == Sty.THUMB) oneHand(); else daylight();
    }

    void add(View v, float top) { col.addView(v, OdKit.lpTop(act, -1, -2, top)); }

    // ------------------------------------------------------------ shared pieces

    /** Range large, battery small, and a bar. */
    void battery(LinearLayout to, float sp) {
        rangeT = OdKit.num(act, "–", sp, text());
        to.addView(rangeT);
        bar = new OdKit.Rev(act, 0);
        bar.color = acc();
        if (day()) bar.track = 0xFFD5DEE5;
        to.addView(bar, OdKit.lpTop(act, -1, dp(8), 8));
        socT = OdKit.body(act, "", 13, sub());
        to.addView(socT, OdKit.lpTop(act, -1, -2, 7));
        fuelLine(to);
    }

    /** The fuel line; Daylight is light whatever the theme, so its text needs Daylight's colours. */
    void fuelLine(LinearLayout to) {
        fuel = new Fuel(act);
        for (int i = 0; day() && i < fuel.getChildCount(); i++) if (fuel.getChildAt(i) instanceof TextView) ((TextView) fuel.getChildAt(i)).setTextColor(text());
        to.addView(fuel, OdKit.lpTop(act, -1, -2, 5));
    }

    /** A control: what it is called now, what state it is in, whether it is on, and what it does. */
    static final class Ctl {
        final int id;
        final ImageView icon;
        final TextView label, state;
        final View box;
        Ctl(int id, View box, ImageView icon, TextView label, TextView state) { this.id = id; this.box = box; this.icon = icon; this.label = label; this.state = state; }
    }

    static final int LOCK = 0, CLIMATE = 1, WINDOWS = 2, BOOT = 3, FIND = 4, POWER = 5;
    static final String[] ICONS = {"ic_lock", "ic_climate", "ic_window", "ux_trunk", "ic_light", "wa_power"}, NAMES = {"Lock", "Climate", "Windows", "Boot", "Find", "Start car"};

    static final int[] ORDER = {LOCK, CLIMATE, POWER, WINDOWS, BOOT, FIND};

    void press(int id) {
        if (id == LOCK) OdCmd.lockToggle(act);
        else if (id == CLIMATE) OdCmd.climate(act);
        else if (id == WINDOWS) { if (windowsOpen(snap)) OdCmd.closeWindows(act); else OdCmd.vent(act); }
        else if (id == BOOT) OdCmd.trunk(act);
        else if (id == POWER) OdCmd.power(act);
        else OdCmd.flash(act);
    }

    ImageView icon(int id) {
        ImageView i = new ImageView(act);
        i.setImageResource(act.getResources().getIdentifier(ICONS[id], "drawable", act.getPackageName()));
        i.setImageTintList(android.content.res.ColorStateList.valueOf(text()));
        return i;
    }

    /** Tap does it; hold opens its page, as in the other styles. */
    void wire(View v, final int id) {
        if (preview) return;
        v.setOnClickListener(x -> { x.performHapticFeedback(1); press(id); });
        v.setOnLongClickListener(x -> { if (id == CLIMATE) Od4.climate(act); else act.selectTab(1); return true; });
    }

    /** − 22 °C +, one degree a tap; sent straight away while the climate runs. */
    LinearLayout temp() {
        LinearLayout r = OdKit.row(act);
        r.addView(step("−", "Cooler", -1), new LinearLayout.LayoutParams(dp(48), dp(48)));
        target = OdKit.num(act, "–", 18, text());
        target.setGravity(Gravity.CENTER);
        r.addView(target, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(step("+", "Warmer", 1), new LinearLayout.LayoutParams(dp(48), dp(48)));
        return r;
    }

    View step(String sign, String name, final int by) {
        TextView t = OdKit.num(act, sign, 22, text());
        t.setGravity(Gravity.CENTER);
        t.setContentDescription(Tr.ts(name));
        t.setBackground(card(99));
        if (!preview) {
            t.setOnClickListener(v -> {
                v.performHapticFeedback(1);
                final int n = StyleHome.stepTemp(act, by);
                target.setText(Units.tempU((double) n));
                if (snap != null && snap.getAcOn()) OdCmd.send(act, Tr.ts("Climate") + " " + Units.temp(n), a -> a.climateTemp(n));
            });
            t.setOnLongClickListener(v -> { Od4.climate(act); return true; });
        }
        return t;
    }

    /** Round button with its name under it. */
    View round(int id) {
        LinearLayout b = OdKit.col(act);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout f = new FrameLayout(act);
        ImageView i = icon(id);
        f.addView(i, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        b.addView(f, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView t = OdKit.cap(act, NAMES[id], sub());
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        b.addView(t, OdKit.lpTop(act, -1, -2, 6));
        wire(b, id);
        ctls.add(new Ctl(id, f, i, t, null));
        return b;
    }

    LinearLayout rounds() {
        LinearLayout c = OdKit.col(act);
        for (int k = 0; k < 2; k++) {
            LinearLayout r = OdKit.row(act);
            r.setGravity(Gravity.TOP);
            r.setBaselineAligned(false);
            for (int i = 0; i < 3; i++) r.addView(round(ORDER[k * 3 + i]), new LinearLayout.LayoutParams(0, -2, 1f));
            c.addView(r, OdKit.lpTop(act, -1, -2, k * 12));
        }
        return c;
    }

    /** Big tile: icon, name and what is true now. */
    View big(int id) {
        LinearLayout b = panel(16);
        b.setMinimumHeight(dp(108));
        ImageView i = icon(id);
        b.addView(i, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView t = OdKit.num(act, NAMES[id], 16, text()), s = OdKit.cap(act, "", sub());
        b.addView(t, OdKit.lpTop(act, -1, -2, 12));
        b.addView(s, OdKit.lpTop(act, -1, -2, 3));
        wire(b, id);
        ctls.add(new Ctl(id, b, i, t, s));
        return b;
    }

    View corner(int i, int gravity) {
        LinearLayout c = OdKit.col(act);
        c.setGravity(gravity);
        tyres[i] = OdKit.num(act, "–", 17, text());
        c.addView(tyres[i]);
        c.addView(OdKit.cap(act, CORNERS[i], sub()));
        return c;
    }

    // ------------------------------------------------------------ the looks

    void watch() {
        since = OdKit.cap(act, "Parked for");
        col.addView(since);
        timer = OdKit.num(act, "–", 60, text());
        col.addView(timer);
        FrameLayout f = new FrameLayout(act);
        radar = new OdSentry.Radar(act, dp(300));
        if (!preview) radar.setOnClickListener(v -> act.push(new OdSentry(act)));
        f.addView(radar);
        for (int i = 0; i < 4; i++) {
            boolean start = i % 2 == 0;
            f.addView(corner(i, start ? Gravity.START : Gravity.END), new FrameLayout.LayoutParams(-2, -2, (start ? Gravity.START : Gravity.END) | (i < 2 ? Gravity.TOP : Gravity.BOTTOM)));
        }
        add(f, 8);
        LinearLayout p = panel(16);
        p.addView(OdKit.num(act, "Last hour", 15, text()));
        seen = OdKit.col(act);
        p.addView(seen, OdKit.lpTop(act, -1, -2, 4));
        add(p, 14);
        LinearLayout b = panel(16);
        battery(b, 28);
        add(b, 10);
        add(rounds(), 16);
        add(temp(), 12);
    }

    void centre() {
        LinearLayout r = OdKit.row(act);
        r.setBaselineAligned(false);
        LinearLayout a = panel(16);
        battery(a, 34);
        r.addView(a, new LinearLayout.LayoutParams(0, -1, 1f));
        LinearLayout t = panel(16);
        t.addView(OdKit.cap(act, Tr.ts("Tyres") + " · " + Units.pUnit(), sub()));
        for (int k = 0; k < 2; k++) {
            LinearLayout x = OdKit.row(act);
            for (int i = 0; i < 2; i++) {
                tyres[k * 2 + i] = OdKit.num(act, "–", 20, text());
                tyres[k * 2 + i].setTag(CORNERS[k * 2 + i]);
                x.addView(tyres[k * 2 + i], new LinearLayout.LayoutParams(0, -2, 1f));
            }
            t.addView(x, OdKit.lpTop(act, -1, -2, 12));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        lp.setMarginStart(dp(10));
        r.addView(t, lp);
        add(r, 0);
        LinearLayout temps = OdKit.row(act);
        inside = OdKit.tile(act, temps, "Inside", "–", 0);
        LinearLayout set = panel(12);
        set.addView(OdKit.cap(act, "Climate set to", sub()));
        set.addView(temp(), OdKit.lpTop(act, -1, -2, 4));
        temps.addView(set, OdKit.weight(act, 10));
        add(temps, 10);
        for (int k = 0; k < 3; k++) {
            LinearLayout q = OdKit.row(act);
            q.setBaselineAligned(false);
            q.addView(big(ORDER[k * 2]), new LinearLayout.LayoutParams(0, -1, 1f));
            LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, -1, 1f);
            l2.setMarginStart(dp(10));
            q.addView(big(ORDER[k * 2 + 1]), l2);
            add(q, 10);
        }
    }

    ImageView car(int h) {
        ImageView car = new ImageView(act);
        Bitmap b = null;
        try { b = VehicleProfile.INSTANCE.image(act); } catch (RuntimeException none) { /* the plain car icon below */ }
        if (b != null) car.setImageBitmap(b);
        else {
            car.setImageResource(act.getResources().getIdentifier("ic_car", "drawable", act.getPackageName()));
            car.setImageTintList(android.content.res.ColorStateList.valueOf(sub()));
        }
        car.setScaleType(ImageView.ScaleType.FIT_CENTER);
        car.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(h)));
        return car;
    }

    void oneHand() {
        since = OdKit.num(act, "", 25, text());
        since.setLineSpacing(0, 1.15f);
        col.addView(since);
        bar = new OdKit.Rev(act, 0);
        bar.color = acc();
        col.addView(bar, OdKit.lpTop(act, -1, dp(8), 14));
        fuelLine(col);
        col.addView(car(170), OdKit.lpTop(act, -1, dp(170), 10));
        col.addView(new View(act), new LinearLayout.LayoutParams(-1, 0, 1f));
        sheet = panel(16);
        sheet.addView(rounds());
        sheet.addView(temp(), OdKit.lpTop(act, -1, -2, 12));
        add(sheet, 12);
    }

    /** Front windows in the sheet, once the car has said how far open they are. The slider sends when you lift. */
    void frontWindows(CarSnapshot s) {
        if (sheet == null || sliders != null) return;
        Map<?, ?> w = s.getWindowsPercent();
        if (w == null || !(w.get("lf") instanceof Number) || !(w.get("rf") instanceof Number)) return;
        sliders = new View[2];
        for (int i = 0; i < 2; i++) {
            final int area = i + 1, now = Math.max(0, Math.min(100, ((Number) w.get(i == 0 ? "lf" : "rf")).intValue()));
            final String label = Tr.ts(i == 0 ? "Front left window" : "Front right window");
            final TextView t = OdKit.cap(act, label + " · " + now + "%", sub());
            sheet.addView(t, OdKit.lpTop(act, -1, -2, i == 0 ? 18 : 10));
            sliders[i] = ViewsKt.slider(act, 0, 100, now, acc(),
                x -> { t.setText(label + " · " + x + "%"); return Unit.INSTANCE; },
                x -> { if (!preview) OdCmd.send(act, label, a -> a.windowPercent(area, x)); return Unit.INSTANCE; });
            sliders[i].setContentDescription(label);
            sheet.addView(sliders[i], OdKit.lpTop(act, -1, -2, 4));
        }
    }

    void daylight() {
        LinearLayout p = panel(18);
        battery(p, 52);
        p.addView(car(150), OdKit.lpTop(act, -1, dp(150), 4));
        add(p, 0);
        chips = OdKit.row(act);
        add(chips, 12);
        add(rounds(), 16);
        add(temp(), 12);
        LinearLayout t = panel(16);
        t.addView(OdKit.num(act, "Today", 15, text()));
        LinearLayout r = OdKit.row(act);
        km = stat(r, "Distance");
        kwh = stat(r, "Energy");
        cost = stat(r, "Cost");
        t.addView(r, OdKit.lpTop(act, -1, -2, 10));
        add(t, 16);
    }

    TextView stat(LinearLayout row, String label) {
        LinearLayout c = OdKit.col(act);
        TextView v = OdKit.num(act, "–", 19, text());
        c.addView(v);
        c.addView(OdKit.cap(act, label, sub()));
        row.addView(c, new LinearLayout.LayoutParams(0, -2, 1f));
        return v;
    }

    void chip(String s, boolean ok) {
        TextView t = OdKit.tag(act, s, ok ? 0xFF14532D : 0xFF7A4A00, ok ? 0xFFD6F0E4 : 0xFFFDEBD0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginEnd(dp(6));
        chips.addView(t, lp);
    }

    View mapLook() {
        FrameLayout f = new FrameLayout(act);
        map = new OdMap(act);
        map.topPad = dp(64);
        map.bottomPad = dp(316);
        f.addView(map, new FrameLayout.LayoutParams(-1, -1));
        mapTop = OdKit.tag(act, "Today", Th.TEXT, OdKit.alpha(Th.BG, 0xE6));
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        tl.setMargins(dp(16), dp(12), dp(16), 0);
        f.addView(mapTop, tl);
        LinearLayout c = OdKit.col(act);
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
        c.setBackground(OdKit.outline(act, OdKit.alpha(Th.BG, 0xF2), Th.veil(0x22), 20));
        battery(c, 32);
        c.addView(temp(), OdKit.lpTop(act, -1, -2, 8));
        c.addView(OdKit.pair(act, OdKit.button(act, "Find my car", true, preview ? null : v -> act.push(new FindCarPage(act))),
            OdKit.button(act, "All trips", false, preview ? null : v -> act.selectTab(2))), OdKit.lpTop(act, -1, -2, 12));
        mapPower = OdKit.button(act, OdCmd.powerName(act, snap), false, preview ? null : v -> OdCmd.power(act));
        c.addView(OdKit.pair(act, mapPower, OdKit.button(act, Tr.ts("Vent"), false, preview ? null : v -> OdCmd.vent(act))), OdKit.lpTop(act, -1, -2, 10));
        if (!preview) c.addView(new TalkButton(act, null), OdKit.lpTop(act, -1, -2, 10));
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        cl.setMargins(dp(14), 0, dp(14), dp(14));
        f.addView(c, cl);
        return f;
    }

    // ------------------------------------------------------------ data

    @Override public void onSnapshot(CarSnapshot s) { if (s != null) { snap = s; update(s); } }

    @Override public void onShown() { if (!preview) extras(); }

    @Override public void onRefresh() { refresh(); extras(); }

    void refresh() {
        CarRepo.INSTANCE.refresh(act, (s, e) -> {
            if (s != null) { snap = s; update(s); } else Hooks.status("Offline", Th.AMBER);
            return Unit.INSTANCE;
        });
    }

    static boolean windowsOpen(CarSnapshot s) {
        Map<?, ?> m = s == null ? null : s.getWindowsPercent();
        if (m != null) for (Object v : m.values()) if (v instanceof Number && ((Number) v).intValue() > 0) return true;
        return false;
    }

    void update(CarSnapshot s) {
        if (s == null) return;
        if (!preview) Hooks.status(s.getCharging() ? "Charging" : s.getAccOn() ? "Car on" : "Parked", System.currentTimeMillis() - s.getUpdatedAt() < 120000 ? Th.ACCENT : Th.MUTED2);
        boolean open = windowsOpen(s), locked = s.getLockOverall() == 1;
        Double soc = s.getSoc(), in = s.getInsideTempC();
        String range = s.getRangeKm() == null ? "–" : Units.range(s) + " " + Units.distUnit(s);
        String charge = s.getCharging() ? Tr.ts("Charging") + " · " + OdKit.fmt1(Math.abs(s.getChargingKw())) + " kW" : "";
        int set = new Prefs(act).getClimateTemp();
        if (bar != null) bar.set(soc == null ? 0 : (float) (soc / 100));
        if (rangeT != null) rangeT.setText(range);
        if (socT != null) socT.setText((soc == null ? "–" : OdKit.fmt0(soc) + "%") + (charge.isEmpty() ? "" : " · " + charge));
        if (fuel != null) fuel.update(s);
        if (inside != null) inside.setText(in == null ? "–" : Units.tempU(in));
        if (target != null) target.setText(Units.tempU((double) set));
        if (mapPower != null) mapPower.setText(OdCmd.powerName(act, s));
        for (Ctl c : ctls) {
            boolean on = c.id == LOCK ? !locked : c.id == CLIMATE ? s.getAcOn() : c.id == POWER ? OdCmd.started(act, s) : c.id == WINDOWS && open;
            String name = c.id == LOCK ? locked ? "Unlock" : "Lock" : c.id == CLIMATE ? s.getAcOn() ? "Climate off" : "Climate on" : c.id == WINDOWS ? open ? "Close windows" : "Vent windows" : c.id == POWER ? OdCmd.powerName(act, s) : NAMES[c.id];
            c.label.setText(Tr.ts(name));
            if (c.state != null) c.state.setText(c.id == LOCK ? Tr.ts(locked ? "Locked" : "Unlocked") : c.id == CLIMATE ? Tr.ts(s.getAcOn() ? "On" : "Off") : c.id == WINDOWS ? Tr.ts(open ? "Open" : "Closed") : c.id == POWER ? Tr.ts(OdCmd.started(act, s) ? "On" : "Off") : Tr.ts("Asks before it opens"));
            int amber = c.id == LOCK || c.id == WINDOWS ? day() ? 0xFFB35C00 : Th.AMBER : acc();
            if (c.state == null) {
                c.box.setBackground(on ? OdKit.box(act, amber, 99) : card(99));
                c.icon.setImageTintList(android.content.res.ColorStateList.valueOf(on ? amber == acc() ? onAcc() : luma(amber) > 0.3 ? 0xFF111111 : 0xFFFFFFFF : text()));
            } else {
                c.box.setBackground(on ? OdKit.outline(act, OdKit.alpha(amber, 0x22), OdKit.alpha(amber, 0x88), 20) : card(20));
                c.icon.setImageTintList(android.content.res.ColorStateList.valueOf(on ? amber : text()));
            }
            c.box.setContentDescription(Tr.ts(name));
        }
        if (tyres[0] != null) tyreTexts(s);
        if (style == Sty.SENTINEL) tick();
        if (style == Sty.THUMB) {
            since.setText(Tr.ts(locked ? "Locked" : "Unlocked") + ", " + Tr.ts(open ? "a window is open" : "windows closed") + ".\n"
                + (soc == null ? "" : OdKit.fmt0(soc) + "%, ") + range + (in == null ? "." : ", " + Units.tempU(in) + " " + Tr.ts("inside") + ".") + (charge.isEmpty() ? "" : "\n" + charge + "."));
            frontWindows(s);
        }
        if (chips != null) {
            chips.removeAllViews();
            chip(Tr.ts(locked ? "Locked" : "Unlocked"), locked);
            chip(Tr.ts(open ? "Window open" : "Windows closed"), !open);
            if (in != null) chip(Units.tempU(in) + " " + Tr.ts("inside"), in <= 32);
        }
        if (map != null && s.getLat() != null && s.getLng() != null) map.car(s.getLat(), s.getLng());
    }

    void tyreTexts(CarSnapshot s) {
        for (int i = 0; i < 4; i++) {
            tyres[i].setText(pressure(s, i));
            Object name = tyres[i].getTag();
            if (name != null) tyres[i].setContentDescription(Tr.ts((String) name) + " " + tyres[i].getText());
        }
    }

    static String pressure(CarSnapshot s, int i) {
        List<CarSnapshot.Tyre> l = s.getTyres();
        if (l == null || i >= l.size() || l.get(i) == null) return "–";
        Double k = l.get(i).getKPa();
        if (k == null && l.get(i).getPsi() != null) k = l.get(i).getPsi() * 6.89476;
        return k != null && k > 20 ? Units.pValue(k) : "–";
    }

    void extras() {
        if (style == Sty.SENTINEL) {
            OdKit.get(act, "/api/trips?days=7", 15000, j -> {
                for (JSONObject t : CarPage.list(j == null ? null : j.optJSONArray("trips"))) parkedSince = Math.max(parkedSince, t.optLong("endTime"));
                tick();
            });
            OdSentry.recent(act, j -> {
                List<JSONObject> e = OdSentry.events(j);
                radar.set(e);
                seen.removeAllViews();
                for (int i = 0; i < Math.min(3, e.size()); i++) seen.addView(OdSentry.eventRow(act, e.get(i)));
                if (e.isEmpty()) seen.addView(OdKit.body(act, j == null ? "Couldn't reach the car." : "Nothing seen in the last hour.", 14, Th.SUB));
            });
        } else if (day()) {
            OdKit.get(act, "/api/trips/summary?days=1", 15000, j -> {
                JSONObject p = j == null ? null : j.optJSONObject("period");
                if (p == null) return;
                km.setText(Units.dist(act, p.optDouble("totalDistanceKm", 0)));
                kwh.setText(OdKit.fmt1(p.optDouble("totalEnergyKwh", 0)) + " kWh");
                double c = p.optDouble("totalCost", 0);
                cost.setText(c > 0 ? String.format(java.util.Locale.getDefault(), "%.2f", c) : "–");
            });
        } else if (map != null) OdKit.get(act, "/api/trips?days=1", 15000, this::drives);
    }

    void drives(JSONObject j) { drives(j, java.util.Collections.singletonList(map)); }

    void drives(JSONObject j, List<OdMap> targets) {
        if (j == null) return;
        for (OdMap target : targets) {
            target.clear();
            if (snap != null && snap.getLat() != null && snap.getLng() != null) target.car(snap.getLat(), snap.getLng());
        }
        List<JSONObject> l = CarPage.list(j.optJSONArray("trips"));
        double sum = 0;
        for (JSONObject t : l) sum += t.optDouble("distanceKm", 0);
        if (mapTop != null) mapTop.setText(Tr.ts("Today") + " · " + Units.dist(act, sum));
        for (int i = 0; i < Math.min(8, l.size()); i++) {
            final int color = i % 2 == 0 ? Th.ACCENT : Th.BLUE;
            OdKit.get(act, "/api/trips/" + l.get(i).optString("id") + "/gps", 20000, g -> {
                JSONArray pts = g == null ? null : g.optJSONArray("gps");
                if (pts == null) return;
                List<double[]> ll = new ArrayList<>();
                List<Integer> cs = new ArrayList<>();
                for (int k = 0; k < pts.length(); k++) { JSONArray q = pts.optJSONArray(k); if (q != null && q.length() >= 2) { ll.add(new double[]{q.optDouble(0), q.optDouble(1)}); cs.add(color); } }
                if (!ll.isEmpty()) for (OdMap target : targets) target.track(ll, cs);
            });
        }
    }

    final Runnable ticker = this::tick;

    void tick() {
        timer.removeCallbacks(ticker);
        boolean on = snap != null && snap.getAccOn();
        if (on || parkedSince <= 0) {
            timer.setText(on ? Tr.ts("Car on") : "–");
            since.setText(Tr.ts(on ? "Not parked" : "Parked for"));
            return;
        }
        long m = Math.max(0, (System.currentTimeMillis() - parkedSince) / 60000), days = m / 1440;
        timer.setText(days > 0 ? days + "d " + m / 60 % 24 + "h" : m / 60 + "h " + m % 60 + "m");
        since.setText(Tr.ts("Parked for") + " · " + Tr.ts("since") + " " + android.text.format.DateFormat.getTimeFormat(act).format(new java.util.Date(parkedSince)));
        if (timer.isAttachedToWindow()) timer.postDelayed(ticker, 30000);
    }
}
