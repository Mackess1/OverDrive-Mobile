package com.overdrive.remote.alive;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.VehicleProfile;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.pages.ChargingPage;

import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

import static com.overdrive.remote.alive.Sty.*;

/** The eight looks after Custom. Layout is built once, then only readings and artwork change. */
final class OdMore extends OdLook {
    static final int LIVE = 6, LOCATION = 7, CHARGE = 8, MORE = 9, SENTRY = 10, UNLOCK = 11, CLOSE = 12, VENT = 13;
    static final String[] EXTRA = {"Live view", "Find my car", "Charging", "Controls", "Sentry", "Unlock", "Lock", "Vent"};
    static final String[] GLYPHS = {"ic_camera", "ic_pin", "ic_bolt", "ux_apps", "ic_shield", "ic_unlock", "ic_lock", "ic_window"};
    static final String DASH = "–";
    final ArrayList<Runnable> bindings = new ArrayList<>();
    ImageView photo;
    View fallback;
    TextView address, distance, last, savings, comparison;
    String location;
    Boolean doorsOpen, bootOpen;
    int panelRequest;
    boolean refreshPanels;
    LinearLayout limit;
    int cap = -1, request;
    boolean writing, loadingPack, visible = true;
    double pack = Double.NaN, lowest;
    int pressures;
    Painting garage;

    OdMore(MainActivity host, int style) { super(host, style); }

    @Override void layout() {
        col.setPadding(dp(12), dp(8), dp(12), dp(24));
        switch (style) {
            case CALLOUTS: callouts(); break;
            case HORIZON: horizon(); break;
            case DIALS: dials(); break;
            case IGNITION: ignition(); break;
            case PORCELAIN: porcelain(); break;
            case GARAGE: garage(); break;
            case SHORTCUTS: shortcuts(); break;
            case SPARK: spark(); break;
        }
    }

    interface Reading { String get(); }

    TextView label(String s, int sp, boolean strong) {
        TextView t = strong ? OdKit.num(act, Tr.ts(s), sp, text()) : OdKit.body(act, Tr.ts(s), sp, sub());
        t.setGravity(Gravity.CENTER);
        return t;
    }

    TextView start(TextView t) { t.setGravity(Gravity.START); return t; }

    TextView value(int sp, Reading reading) {
        TextView t = label(DASH, sp, true);
        t.setMaxLines(1);
        t.setAutoSizeTextTypeUniformWithConfiguration(11, sp, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        bindings.add(() -> t.setText(reading.get()));
        return t;
    }

    LinearLayout row(View... items) {
        LinearLayout r = OdKit.row(act);
        r.setBaselineAligned(false);
        for (View v : items) r.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
        return r;
    }

    LinearLayout pair(View a, View b) {
        LinearLayout r = row(a, b);
        ((LinearLayout.LayoutParams)b.getLayoutParams()).setMarginStart(dp(10));
        return r;
    }

    LinearLayout cardBox(int padding) {
        LinearLayout box = panel(padding);
        if (style == PORCELAIN || style == SHORTCUTS) {
            box.setBackground(OdKit.box(act, Th.blend(Th.CARD, Th.TEXT, Th.light() ? .015f : .045f), 24));
            box.setElevation(dp(style == PORCELAIN ? 5 : 2));
        }
        return box;
    }

    void put(LinearLayout parent, View v, int gap) { parent.addView(v, OdKit.lpTop(act, -1, -2, gap)); }

    ImageView glyph(String res, int size) {
        ImageView v = new ImageView(act);
        v.setImageResource(act.getResources().getIdentifier(res, "drawable", act.getPackageName()));
        v.setColorFilter(text());
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setMinimumHeight(dp(size));
        return v;
    }

    void tap(View v, String title, Runnable action) {
        v.setContentDescription(Tr.ts(title));
        v.setMinimumHeight(dp(48));
        if (!preview) {
            v.setFocusable(true);
            v.setOnClickListener(x -> { x.performHapticFeedback(1); action.run(); });
        }
    }

    String title(int id) {
        if (id == POWER) return OdCmd.powerName(act, snap);
        if (id == MORE && style == SPARK) return Tr.ts("More");
        if (id == LOCK) return Tr.ts(locked() ? "Unlock" : snap != null && snap.getLockOverall() == 2 ? "Lock" : "Lock / unlock");
        return Tr.ts(id < LIVE ? NAMES[id] : EXTRA[id - LIVE]);
    }

    boolean locked() { return snap != null && snap.getLockOverall() == 1; }
    boolean charging() { return snap != null && snap.getCharging(); }
    boolean open() { return snap != null && (snap.getAnyWindowOpen() || windowsOpen(snap)); }
    boolean active(int id) {
        if (snap == null) return false;
        switch (id) {
            case LOCK: return snap.getLockOverall() == 2;
            case CLIMATE: return snap.getAcOn();
            case WINDOWS: return open();
            case POWER: return OdCmd.started(act, snap);
            case SENTRY: return snap.getSentryEnabled();
            case CHARGE: return charging();
            default: return false;
        }
    }

    String state(int id) {
        if (snap == null) return DASH;
        switch (id) {
            case LOCK: return locked() ? Tr.ts("Locked") : snap.getLockOverall() == 2 ? Tr.ts("Unlocked") : DASH;
            case WINDOWS:
                if (open()) return Tr.ts("Open");
                Map<?, ?> m = snap.getWindowsPercent();
                for (String k : CORNER_KEYS) if (m == null || !(m.get(k) instanceof Number) || ((Number)m.get(k)).intValue() != 0) return DASH;
                return Tr.ts("Closed");
            case POWER: case SENTRY: case CLIMATE: return Tr.ts(active(id) ? "On" : "Off");
            case FIND: return Tr.ts("Horn and lights");
            case BOOT: return bootOpen == null ? DASH : Tr.ts(bootOpen ? "Open" : "Closed");
            case MORE: return style == IGNITION ? state(LOCK) : "";
            case LIVE: return style == IGNITION ? Tr.ts("Sentry") + " · " + state(SENTRY) : "";
            case LOCATION: return address == null ? DASH : address.getText().toString();
            case CHARGE: return percent();
            default: return "";
        }
    }
    static final String[] CORNER_KEYS = {"lf", "rf", "lr", "rr"};

    @Override void press(int id) {
        switch (id) {
            case LIVE: act.openLive(0); break;
            case LOCATION: act.push(new FindCarPage(act)); break;
            case CHARGE: act.push(new ChargingPage(act)); break;
            case MORE: act.selectTab(1); break;
            case SENTRY:
                boolean on = active(SENTRY);
                OdCmd.send(act, Tr.ts(on ? "Disarm sentry" : "Arm sentry"), api -> OdCmd.sentry(api, on));
                break;
            case UNLOCK: OdCmd.unlock(act); break;
            case CLOSE: OdCmd.lock(act); break;
            case VENT: OdCmd.vent(act); break;
            case WINDOWS: if (open()) OdCmd.closeWindows(act); else OdCmd.vent(act); break;
            default: super.press(id);
        }
    }

    void control(View v, int id) {
        v.setMinimumHeight(dp(48));
        if (!preview) {
            v.setFocusable(true);
            if (id < LIVE || id >= SENTRY) wire(v, id);
            else tap(v, title(id), () -> press(id));
        }
        bindings.add(() -> {
            String word = state(id);
            if (id == CHARGE && charging()) word += ", " + power();
            v.setContentDescription(title(id) + (word.isEmpty() ? "" : ", " + word));
            v.setSelected(active(id));
        });
    }

    ImageView circle(int id, int size) {
        ImageView v = glyph(id < LIVE ? ICONS[id] : GLYPHS[id - LIVE], size);
        int pad = dp((size - 24) / 2f);
        v.setPadding(pad, pad, pad, pad);
        bindings.add(() -> {
            if (id == LOCK) v.setImageResource(act.getResources().getIdentifier(locked() ? "ic_unlock" : "ic_lock", "drawable", act.getPackageName()));
            v.setColorFilter(active(id) ? onAcc() : text());
            v.setBackground(active(id) ? OdKit.box(act, acc(), 99) : card(99));
        });
        return v;
    }

    LinearLayout key(int id, int size, boolean words) {
        LinearLayout c = OdKit.col(act);
        c.setGravity(Gravity.CENTER);
        c.addView(circle(id, size), dp(size), dp(size));
        if (words) {
            TextView name = label("", 13, true);
            put(c, name, 4);
            bindings.add(() -> name.setText(title(id)));
        }
        control(c, id);
        return c;
    }

    LinearLayout keys(int... ids) {
        LinearLayout r = row();
        for (int id : ids) r.addView(key(id, 48, false), new LinearLayout.LayoutParams(0, -2, 1));
        return r;
    }

    TextView action(int id) {
        TextView b = OdKit.button(act, title(id), false, null);
        b.setPadding(dp(6), dp(6), dp(6), dp(6));
        control(b, id);
        bindings.add(() -> {
            b.setText(id == CLIMATE ? Tr.ts(active(id) ? "Stop climate" : "Start climate") : title(id));
            b.setBackground(active(id) ? OdKit.box(act, acc(), 99) : card(99));
            b.setTextColor(active(id) ? onAcc() : text());
        });
        return b;
    }

    void links(int... ids) {
        LinearLayout r = row();
        for (int id : ids) {
            LinearLayout tile = key(id, 48, true);
            r.addView(tile, new LinearLayout.LayoutParams(0, -2, 1));
        }
        add(r, 16);
    }

    String percent() { return soc() < 0 ? DASH : OdKit.fmt0(soc()) + "%"; }
    double soc() {
        Double n = snap == null ? null : snap.getSoc();
        return n != null && n >= 0 && n <= 100 ? n : -1;
    }
    String range() { return Units.range(snap) < 0 ? DASH : Units.range(snap) + " " + Units.distUnit(snap); }
    String cabin() { return snap == null || snap.getInsideTempC() == null || !OdKit.finite(snap.getInsideTempC()) ? DASH : Units.tempU(snap.getInsideTempC()); }
    String pressure() { return pressures == 0 ? DASH : Units.p(lowest); }
    String power() {
        double kw = charging() ? Math.abs(snap.getChargingKw()) : 0;
        return kw > .05 && OdKit.finite(kw) ? OdKit.fmt1(kw) + " kW" : DASH;
    }

    String time(boolean clock) {
        int min = charging() && cap > 0 && soc() >= 0 && OdKit.finite(pack) && OdKit.finite(snap.getChargingKw()) ? OdCharge.minutes(snap, pack, cap) : -1;
        if (min < 0) return DASH;
        String approx = Tr.ts("about") + " ";
        if (clock) return approx + android.text.format.DateFormat.getTimeFormat(act).format(new Date(System.currentTimeMillis() + min * 60000L));
        return approx + min + " " + Tr.ts("min");
    }

    void meter(LinearLayout parent) {
        OdKit.Rev rev = new OdKit.Rev(act, 0);
        parent.addView(rev, OdKit.lpTop(act, -1, dp(8), 10));
        bindings.add(() -> rev.set((float)Math.max(0, soc() / 100)));
    }

    LinearLayout batteryCard() {
        LinearLayout c = cardBox(16);
        put(c, label("Battery", 14, true), 0);
        put(c, row(value(25, this::percent), value(23, this::range)), 5);
        meter(c);
        TextView info = label("", 14, false);
        put(c, info, 6);
        bindings.add(() -> {
            info.setVisibility(charging() ? View.VISIBLE : View.GONE);
            info.setText(power() + (style == SPARK ? " · " + Tr.ts("Ready") + " " + time(true) : ""));
        });
        fuelLine(c);
        control(c, CHARGE);
        bindings.add(() -> c.setContentDescription(Tr.ts("Charging") + ", " + percent() + ", " + range() + (charging() ? ", " + info.getText() : "")));
        return c;
    }

    View vehicle(boolean above) {
        photo = above ? new ImageView(act) : car(0);
        photo.setContentDescription(Tr.ts("My car"));
        if (!above) return preview ? photo : new VehicleStage(photo);
        FrameLayout f = new FrameLayout(act);
        fallback = new Painting(TOP);
        f.addView(fallback, -1, -1);
        if (!preview) f.addView(new VehicleStage(photo, true), -1, -1);
        return f;
    }

    FrameLayout scene(int art, int height) {
        FrameLayout f = new FrameLayout(act);
        if (art != 0) {
            Painting background = new Painting(art);
            if (art == WALL) garage = background;
            f.addView(background, -1, dp(height));
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, dp(art == SKY ? height - 88 : height), Gravity.BOTTOM);
        if (art == WALL) { lp.leftMargin = dp(42); lp.rightMargin = dp(6); }
        f.addView(vehicle(false), lp);
        return f;
    }

    void carName() {
        String name;
        try { name = VehicleProfile.INSTANCE.name(act); } catch (RuntimeException unavailable) { name = null; }
        TextView t = label("", 25, true);
        t.setText(name == null || name.trim().isEmpty() ? Tr.ts("My car") : name);
        add(t, 4);
    }

    LinearLayout side(int... ids) {
        LinearLayout c = OdKit.col(act);
        c.setLayoutDirection(Tr.rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        for (int id : ids) {
            LinearLayout button = key(id, 50, true);
            TextView state = label("", 12, false);
            put(button, state, 1);
            bindings.add(() -> state.setText(state(id)));
            c.addView(button, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        return c;
    }

    void callouts() {
        FrameLayout f = new FrameLayout(act);
        LinearLayout r = row();
        r.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        r.addView(side(WINDOWS, CLIMATE, FIND), new LinearLayout.LayoutParams(0, -1, 1));
        r.addView(vehicle(true), new LinearLayout.LayoutParams(0, -1, 1.28f));
        r.addView(side(BOOT, LOCK, SENTRY), new LinearLayout.LayoutParams(0, -1, 1));
        int height = dp(408 * Math.max(1, act.getResources().getConfiguration().fontScale));
        f.addView(new Painting(LEADS), -1, height);
        f.addView(r, -1, height);
        add(f, 0);

        LinearLayout status = cardBox(14);
        LinearLayout lines = OdKit.col(act);
        put(lines, start(label("Vehicle status", 16, true)), 0);
        String[] names = {"Lock", "Windows", "Doors", "Tyres", "Charging"};
        for (int i = 0; i < names.length; i++) {
            int which = i;
            TextView t = label("", 13, false);
            t.setGravity(Gravity.START);
            put(lines, t, 5);
            bindings.add(() -> {
                String word = DASH;
                if (snap != null) switch (which) {
                    case 0: word = state(LOCK); break;
                    case 1: word = state(WINDOWS); break;
                    case 2: word = doorsOpen == null ? DASH : Tr.ts(doorsOpen ? "Open" : "Closed"); break;
                    case 3: word = low() ? Tr.ts("Low tyre pressure") : pressures == 4 ? Tr.ts("Normal") : DASH; break;
                    case 4: word = Tr.ts(charging() ? "Charging" : "Not charging"); break;
                }
                boolean bad = snap != null && (which == 0 && snap.getLockOverall() == 2 || which == 1 && open() ||
                    which == 2 && Boolean.TRUE.equals(doorsOpen) || which == 3 && low());
                t.setText((bad ? "!  " : DASH.equals(word) ? "–  " : "✓  ") + (which == 4 ? "" : Tr.ts(names[which]) + " · ") + word);
                t.setTextColor(bad && Th.contrast(Th.AMBER, Th.CARD) >= 4.5 ? Th.AMBER : text());
            });
        }
        status.setOrientation(LinearLayout.HORIZONTAL);
        status.setGravity(Gravity.CENTER_VERTICAL);
        status.addView(lines, new LinearLayout.LayoutParams(0, -2, 1));
        status.addView(new Painting(SHIELD), dp(70), dp(88));
        control(status, MORE);
        bindings.add(() -> {
            StringBuilder desc = new StringBuilder(Tr.ts("Controls"));
            for (int i = 0; i < lines.getChildCount(); i++) desc.append(", ").append(((TextView)lines.getChildAt(i)).getText());
            status.setContentDescription(desc);
        });
        add(status, 10);
        add(pair(wide(POWER), wide(VENT)), 12);
        add(batteryCard(), 12);
        add(temp(), 12);
        links(LIVE, LOCATION);
    }

    boolean low() { return pressures > 0 && lowest < Notif.lowKpa(act); }

    LinearLayout wide(int id) {
        LinearLayout c = cardBox(12);
        TextView title = label("", 16, true), hint = label("", 12, false);
        put(c, title, 0); put(c, hint, 4);
        control(c, id);
        bindings.add(() -> {
            title.setText(title(id));
            hint.setText(Tr.ts(id == VENT ? "Vent windows 10%" : OdCmd.startCmd(act, snap).startsWith("climate") ?
                active(POWER) ? "Stop climate" : "Start climate" : "Asks for confirmation"));
            c.setContentDescription(title.getText() + ", " + hint.getText());
        });
        return c;
    }

    void horizon() {
        FrameLayout f = scene(SKY, 272);
        LinearLayout top = OdKit.col(act);
        top.setPadding(dp(28), dp(12), dp(28), 0);
        put(top, value(40, this::range), 0);
        meter(top);
        f.addView(top, -1, -2);
        add(f, 0);
        add(keys(LOCK, FIND, BOOT, WINDOWS), 12);
        LinearLayout location = cardBox(12), info = OdKit.col(act);
        location.setOrientation(LinearLayout.HORIZONTAL);
        location.setGravity(Gravity.CENTER_VERTICAL);
        put(info, start(label("Vehicle location", 16, true)), 0);
        address = start(label(DASH, 13, false));
        put(info, address, 5);
        location.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        View mini = preview ? glyph("ic_pin", 32) : (map = new OdMap(act));
        location.addView(mini, dp(90), dp(78));
        control(location, LOCATION);
        add(location, 12);
        LinearLayout charge = cardBox(14);
        put(charge, row(label("Charge", 15, true), value(20, this::percent), value(17, this::range)), 0);
        meter(charge);
        control(charge, CHARGE);
        add(charge, 12);
        LinearLayout environment = cardBox(14);
        put(environment, row(label("Environment", 15, true), value(20, this::cabin)), 0);
        put(environment, action(CLIMATE), 10);
        put(environment, temp(), 10);
        add(environment, 12);
        add(pair(action(POWER), action(LIVE)), 12);
    }

    void dials() {
        LinearLayout top = row();
        top.addView(key(CLOSE, 48, false), dp(50), -2);
        top.addView(vehicle(false), new LinearLayout.LayoutParams(0, dp(180), 1));
        top.addView(key(UNLOCK, 48, false), dp(50), -2);
        add(top, 0);
        add(row(gauge(BATTERY, "ux_battery", "Battery", this::percent), gauge(TEMP, "ic_temp", "Inside", this::cabin),
            gauge(TYRE, "ic_tyre", "Tyres", this::pressure)), 6);
        LinearLayout dial = cardBox(10);
        FrameLayout face = new FrameLayout(act);
        face.addView(new Painting(RANGE), -1, dp(164));
        TextView n = value(30, this::range);
        n.setBackground(OdKit.box(act, Th.CARD, 20));
        face.addView(n, new FrameLayout.LayoutParams(dp(164), dp(58), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        put(dial, face, 0);
        TextView left = label("", 13, false), right = label("", 13, false);
        left.setGravity(Gravity.LEFT); right.setGravity(Gravity.RIGHT);
        bindings.add(() -> {
            left.setText(maxRange() > 0 ? "0" : DASH);
            right.setText(maxRange() > 0 ? OdKit.fmt0(maxRange()) + " " + Units.distUnit(snap) : DASH);
        });
        LinearLayout ends = row(left, label("Range", 14, true), right);
        ends.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        put(dial, ends, 0);
        add(dial, 12);
        add(keys(CLIMATE, POWER, WINDOWS, BOOT, FIND), 14);
        add(temp(), 12);
        links(LIVE, LOCATION, CHARGE);
    }

    double maxRange() { return soc() > 0 && Units.range(snap) > 0 ? Units.range(snap) * 100d / soc() : -1; }

    LinearLayout gauge(int type, String icon, String name, Reading reading) {
        LinearLayout c = OdKit.col(act);
        FrameLayout f = new FrameLayout(act);
        f.addView(new Painting(type), -1, dp(96));
        LinearLayout center = OdKit.col(act);
        center.setGravity(Gravity.CENTER);
        center.addView(glyph(icon, 18), dp(20), dp(20));
        put(center, value(16, reading), 2);
        f.addView(center, new FrameLayout.LayoutParams(dp(70), -2, Gravity.CENTER));
        put(c, f, 0);
        put(c, label(name, 13, false), 0);
        if (type == BATTERY) control(c, CHARGE);
        return c;
    }

    void ignition() {
        add(scene(0, 204), 0);
        LinearLayout charge = cardBox(14);
        FrameLayout pill = new FrameLayout(act);
        pill.addView(new Painting(PILL), -1, dp(48));
        TextView pct = value(19, this::percent);
        pct.setBackground(OdKit.box(act, OdKit.alpha(Th.CARD, 218), 24));
        pill.addView(pct, new FrameLayout.LayoutParams(dp(78), dp(38), Gravity.CENTER));
        put(charge, row(value(24, this::range), pill), 0);
        TextView left = label("", 13, false);
        put(charge, left, 4);
        bindings.add(() -> { left.setVisibility(charging() ? View.VISIBLE : View.GONE); left.setText(Tr.ts("Time left") + " · " + time(false)); });
        control(charge, CHARGE);
        add(charge, 8);
        FrameLayout glow = new FrameLayout(act);
        glow.addView(new Painting(HOT), -1, dp(120));
        LinearLayout start = OdKit.col(act);
        start.setGravity(Gravity.CENTER);
        GradientDrawable warm = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Th.GOLD, Th.AMBER});
        warm.setCornerRadius(dp(48));
        start.setBackground(warm);
        ImageView symbol = glyph("ic_power", 30);
        int ink = Th.contrast(Th.AMBER, Th.BG) > Th.contrast(Th.AMBER, text()) ? Th.BG : text();
        symbol.setColorFilter(ink);
        start.addView(symbol, dp(32), dp(32));
        TextView word = label("", 13, true);
        word.setTextColor(ink);
        bindings.add(() -> word.setText(Tr.ts(active(POWER) ? "Off" : "Start")));
        put(start, word, 3);
        control(start, POWER);
        glow.addView(start, new FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER));
        add(row(key(CLOSE, 54, true), glow, key(UNLOCK, 54, true)), 12);
        address = label(DASH, 13, false);
        for (int id : new int[]{MORE, CLIMATE, WINDOWS, LIVE, LOCATION, BOOT}) {
            LinearLayout box = cardBox(10), r = OdKit.row(act);
            r.addView(circle(id, 48), dp(48), dp(48));
            LinearLayout words = OdKit.col(act);
            put(words, start(label(id == LIVE ? "Cameras" : title(id), 15, true)), 0);
            TextView state = start(label("", 13, false));
            words.setPaddingRelative(dp(12), 0, dp(4), 0);
            put(words, state, 2);
            bindings.add(() -> {
                String detail = id == CLIMATE ? (snap == null ? DASH : Tr.ts(active(CLIMATE) ? "Active" : "Off")) + " · \u2068" + cabin() + "\u2069" : state(id);
                state.setText(detail);
                state.setVisibility(detail.isEmpty() ? View.GONE : View.VISIBLE);
            });
            r.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
            r.addView(label(Tr.rtl() ? "‹" : "›", 24, false), dp(id == CLIMATE ? 14 : 26), -2);
            control(r, id);
            if (id == CLIMATE) {
                LinearLayout adjust = OdKit.row(act);
                adjust.addView(r, new LinearLayout.LayoutParams(0, -2, 1));
                LinearLayout steps = temp();
                target.setAutoSizeTextTypeUniformWithConfiguration(11, 18, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
                target.setMaxLines(1);
                adjust.addView(steps, dp(154), -2);
                put(box, adjust, 0);
            } else put(box, r, 0);
            add(box, 8);
        }
        add(action(FIND), 10);
    }

    LinearLayout stat(String name, Reading read) {
        LinearLayout c = OdKit.col(act);
        TextView number = value(19, read);
        if ("Time left".equals(name)) number.setMaxLines(2);
        put(c, number, 0);
        put(c, label(name, 12, false), 4);
        return c;
    }

    void porcelain() {
        LinearLayout today = cardBox(14), tyres = cardBox(14);
        distance = label(DASH, 18, true);
        put(today, distance, 0); put(today, label("Today", 13, false), 5);
        tap(today, "Trips", () -> act.selectTab(2));
        put(tyres, stat("Tyres", this::pressure), 0);
        add(pair(today, tyres), 4);
        FrameLayout f = new FrameLayout(act);
        f.addView(vehicle(false), -1, dp(208));
        LinearLayout lock = key(LOCK, 76, false);
        lock.setElevation(dp(7));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(76), dp(76), Gravity.CENTER_HORIZONTAL);
        lp.topMargin = dp(166);
        f.addView(lock, lp);
        add(f, 6);
        LinearLayout stats = cardBox(14);
        put(stats, label("Battery status", 16, true), 0);
        put(stats, row(stat("Battery", this::percent), stat("Range", this::range), stat("Inside", this::cabin)), 10);
        control(stats, CHARGE);
        add(stats, 14);
        FrameLayout tank = new FrameLayout(act);
        tank.setElevation(dp(5));
        tank.addView(new Painting(TANK), -1, dp(174));
        TextView percentage = value(30, this::percent);
        percentage.setBackground(OdKit.box(act, OdKit.alpha(Th.CARD, 225), 24));
        tank.addView(percentage, new FrameLayout.LayoutParams(dp(108), dp(52), Gravity.CENTER));
        control(tank, CHARGE);
        LinearLayout climate = cardBox(12);
        climate.setGravity(Gravity.CENTER);
        climate.setMinimumHeight(dp(174));
        put(climate, value(24, this::cabin), 0);
        put(climate, key(CLIMATE, 54, true), 10);
        add(pair(tank, climate), 14);
        LinearLayout pill = keys(LOCK, WINDOWS, BOOT, FIND);
        pill.setPadding(dp(8), dp(8), dp(8), dp(8));
        pill.setBackground(OdKit.box(act, Th.light() ? Th.TEXT : Th.BG_BOTTOM, 99));
        pill.setElevation(dp(7));
        add(pill, 16);
        add(temp(), 14);
        links(POWER, LIVE, LOCATION);
    }

    void garage() {
        add(scene(WALL, 220), 0);
        LinearLayout numbers = cardBox(10);
        LinearLayout plugged = row(stat("Power", this::power), stat("Battery", this::percent), stat("Time left", () -> time(false)), stat("Range", this::range));
        LinearLayout parked = row(stat("Battery", this::percent), stat("Range", this::range), stat("Inside", this::cabin), stat("Tyres", this::pressure));
        put(numbers, parked, 0); put(numbers, plugged, 0);
        bindings.add(() -> {
            plugged.setVisibility(charging() ? View.VISIBLE : View.GONE);
            parked.setVisibility(charging() ? View.GONE : View.VISIBLE);
        });
        add(numbers, 10);
        limit = cardBox(12);
        limit.setVisibility(View.GONE);
        add(limit, 10);
        LinearLayout money = cardBox(16);
        put(money, label("Last 30 days", 14, false), 0);
        savings = label(DASH, 28, true);
        comparison = label("Energy and savings", 14, false);
        put(money, savings, 5); put(money, comparison, 4);
        tap(money, "Driving score and savings", () -> act.push(new OdSavings(act, null)));
        add(money, 12);
        add(keys(LOCK, CLIMATE, POWER, WINDOWS, BOOT, FIND), 14);
        add(temp(), 14);
        links(CHARGE, LOCATION, LIVE);
    }

    View shortcut(String icon, String title, Runnable click) {
        LinearLayout c = OdKit.col(act);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView image = glyph(icon, 30);
        image.setColorFilter(acc());
        c.addView(image, dp(30), dp(30));
        put(c, label(title, 13, true), 6);
        tap(c, title, click);
        return c;
    }

    void shortcuts() {
        carName();
        add(value(19, () -> percent() + " · " + range()), 4);
        add(row(shortcut("ic_bolt", "Charging", () -> press(CHARGE)), shortcut("ic_climate", "Climate", () -> Od4.climate(act)),
            shortcut("ux_route", "Trips", () -> act.selectTab(2))), 20);
        add(row(shortcut("ic_tune", "Service", () -> act.push(new FaultsPage(act))),
            shortcut("ic_shield", "Driving score", () -> act.push(new OdSavings(act, null))), shortcut("ic_camera", "Live view", () -> press(LIVE))), 18);
        add(scene(GLOWING, 222), 6);
        LinearLayout trip = cardBox(14);
        put(trip, label("Last drive", 15, true), 0);
        last = label(DASH, 15, false);
        put(trip, last, 5);
        tap(trip, "Trips", () -> act.selectTab(2));
        add(trip, 8);
        add(batteryCard(), 12);
        LinearLayout controls = cardBox(12);
        put(controls, keys(LOCK, CLIMATE, POWER, WINDOWS, BOOT, FIND), 0);
        put(controls, temp(), 14);
        put(controls, action(LOCATION), 12);
        add(controls, 12);
    }

    void spark() {
        carName();
        TextView updated = label("", 13, false);
        bindings.add(() -> updated.setText(Tr.ts("Updated") + " " + (snap == null || snap.getUpdatedAt() <= 0 ? DASH :
            android.text.format.DateUtils.getRelativeTimeSpanString(snap.getUpdatedAt(), System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS))));
        add(updated, 4);
        add(value(38, this::range), 14);
        add(scene(GLOWING, 182), 0);
        add(keys(CLIMATE, LOCK, WINDOWS, BOOT, FIND, MORE), 10);
        LinearLayout card = batteryCard();
        limit = OdKit.col(act);
        limit.setVisibility(View.GONE);
        put(card, limit, 10);
        add(card, 14);
        add(temp(), 12);
        add(pair(action(POWER), action(LIVE)), 12);
        add(action(LOCATION), 10);
    }

    @Override void update(CarSnapshot s) {
        super.update(s);
        pressures = 0;
        lowest = Double.POSITIVE_INFINITY;
        if (s != null && s.getTyres() != null) for (CarSnapshot.Tyre tyre : s.getTyres()) {
            if (tyre == null) continue;
            Double k = tyre.getKPa();
            if (k == null && tyre.getPsi() != null) k = tyre.getPsi() * 6.89476;
            if (k != null && k > 20 && OdKit.finite(k)) { pressures++; lowest = Math.min(lowest, k); }
        }
        if (!preview && photo != null && s != null) VehicleStage.bind(photo, s, fallback);
        if (address != null) street(s);
        if (style == CALLOUTS || style == IGNITION) panels(s);
        for (Runnable binding : bindings) binding.run();
        if (!preview && charging() && needsTime() && !(pack > 0) && !loadingPack) {
            loadingPack = true;
            OdKit.get(act, "/api/performance/battery?hours=1&points=2", 15000, j -> {
                loadingPack = false;
                pack = OdKit.optD(j == null ? null : j.optJSONObject("current"), "estimatedCapacityKwh", "nominalCapacityKwh");
                for (Runnable binding : bindings) binding.run();
            });
        }
    }

    // Cached snapshots omit physical panel states. A locked door is not evidence that it is closed.
    void panels(CarSnapshot s) {
        int token = ++panelRequest;
        doorsOpen = s != null && PanelState.doorOpen(s) ? Boolean.TRUE : null;
        bootOpen = null;
        if (preview || s == null || !visible) return;
        refreshPanels = false;
        OdKit.get(act, "/api/vehicle/state", 15000, raw -> {
            if (token != panelRequest || raw == null) return;
            JSONObject doors = raw.optJSONObject("doorOpen"), trunk = raw.optJSONObject("trunk");
            if (doors != null) {
                boolean all = true, open = false;
                for (String key : CORNER_KEYS) {
                    all &= doors.opt(key) instanceof Boolean;
                    open |= doors.optBoolean(key);
                }
                if (open || all) doorsOpen = open;
                if (doors.opt("trunk") instanceof Boolean) bootOpen = doors.optBoolean("trunk");
            }
            if (bootOpen == null && trunk != null && trunk.opt("open") instanceof Boolean) bootOpen = trunk.optBoolean("open");
            for (Runnable binding : bindings) binding.run();
        });
    }

    boolean needsTime() { return style == IGNITION || style == GARAGE || style == SPARK; }

    void street(CarSnapshot s) {
        if (s == null || s.getLat() == null || s.getLng() == null) {
            location = null;
            address.setText(DASH);
            if (map != null) map.car(Double.NaN, Double.NaN);
            return;
        }
        double lat = s.getLat(), lng = s.getLng();
        String key = String.format(Locale.ROOT, "%.4f,%.4f", lat, lng);
        if (key.equals(location)) return;
        location = key;
        String cached = StyleHome.ADDR.get(key);
        address.setText(cached == null ? DASH : cached);
        if (!preview && cached == null) new Thread(() -> {
            String result = StyleHome.lookup(act, lat, lng);
            act.runOnUiThread(() -> {
                if (!key.equals(location)) return;
                if (result == null || result.trim().isEmpty()) { location = null; return; }
                StyleHome.ADDR.put(key, result);
                address.setText(result);
                for (Runnable binding : bindings) binding.run();
            });
        }, "od-street").start();
    }

    @Override public void onShown() {
        visible = true;
        if (garage != null) garage.invalidate();
        if (refreshPanels && (style == CALLOUTS || style == IGNITION)) panels(snap);
        super.onShown();
    }

    @Override public void onHidden() { visible = false; refreshPanels = true; panelRequest++; }
    @Override public void destroy() { onHidden(); request++; super.destroy(); }
    @Override public void onRefresh() { if (!preview) super.onRefresh(); }

    @Override void extras() {
        if (preview) return;
        if (needsTime() && !writing) loadLimit();
        if (style == PORCELAIN || style == GARAGE) {
            OdKit.get(act, "/api/trips/summary?days=" + (style == GARAGE ? 30 : 1), 15000, j -> {
                JSONObject p = j == null ? null : j.optJSONObject("period");
                if (distance != null) {
                    double km = OdKit.optD(p, "totalDistanceKm");
                    distance.setText(km >= 0 && OdKit.finite(km) ? Units.dist(act, km) : DASH);
                } else {
                    OdSavings.Comparison sum = p == null ? null : new OdSavings.Comparison(act, p);
                    savings.setText(sum == null ? DASH : sum.amount());
                    comparison.setText(Tr.ts(sum == null ? "Energy and savings" : sum.price <= 0 ? "Set a petrol price to compare." :
                        DASH.equals(sum.amount()) ? "Energy and savings" : sum.more() ? "Cost more than petrol" : "You saved"));
                }
            });
        }
        if (style == SHORTCUTS) OdKit.get(act, "/api/trips?days=90", 15000, j -> {
            JSONObject latest = null;
            long when = 0;
            for (JSONObject trip : CarPage.list(j == null ? null : j.optJSONArray("trips"))) {
                long t = trip.optLong("startTime", trip.optLong("endTime"));
                if (t > when) { when = t; latest = trip; }
            }
            double km = OdKit.optD(latest, "distanceKm");
            last.setText(latest == null ? DASH : (km >= 0 && OdKit.finite(km) ? Units.dist(act, km) : DASH) + " · " +
                android.text.format.DateUtils.formatDateTime(act, when, android.text.format.DateUtils.FORMAT_SHOW_DATE | android.text.format.DateUtils.FORMAT_SHOW_TIME));
        });
    }

    void loadLimit() {
        int token = ++request;
        OdCharge.readCap(act, n -> {
            if (request != token) return;
            cap = n;
            writing = false;
            for (Runnable binding : bindings) binding.run();
            if (limit == null) return;
            limit.removeAllViews();
            limit.setVisibility(cap > 0 ? View.VISIBLE : View.GONE);
            if (cap < 0) return;
            if (style == SPARK) OdCharge.slider(act, limit, cap, this::saveLimit);
            else {
                put(limit, label("Charge limit", 14, false), 0);
                LinearLayout r = OdKit.row(act);
                r.addView(limitButton(-5), dp(48), dp(48));
                r.addView(label(cap + "%", 22, true), new LinearLayout.LayoutParams(0, -2, 1));
                r.addView(limitButton(5), dp(48), dp(48));
                put(limit, r, 4);
            }
        });
    }

    View limitButton(int delta) {
        TextView b = OdKit.button(act, delta < 0 ? "−" : "+", false, v -> saveLimit(Blocks.clamp(cap + delta, 50, 100)));
        b.setPadding(0, 0, 0, 0);
        b.setTextSize(22);
        b.setContentDescription(Tr.ts(delta < 0 ? "Decrease charge limit" : "Increase charge limit"));
        b.setEnabled(delta < 0 ? cap > 50 : cap < 100);
        b.setAlpha(b.isEnabled() ? 1 : .4f);
        return b;
    }

    void saveLimit(int n) {
        if (preview || writing || n == cap || cap < 0) return;
        ++request;
        writing = true;
        limit.setVisibility(View.GONE);
        OdCharge.writeCap(this, n, this::loadLimit);
    }

    static final int TOP = 1, LEADS = 2, SHIELD = 3, SKY = 4, BATTERY = 5, TEMP = 6, TYRE = 7, RANGE = 8,
        PILL = 9, HOT = 10, TANK = 11, WALL = 12, GLOWING = 13;

    final class Painting extends View {
        final int type;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        final RectF bounds = new RectF();

        Painting(int type) {
            super(act);
            this.type = type;
            bindings.add(this::invalidate);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void gradient(Canvas c, float w, float h, int top, int bottom) {
            p.setShader(new LinearGradient(0, 0, 0, h, top, bottom, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), x = w / 2, y = h / 2;
            if (w == 0 || h == 0) return;
            p.setStyle(Paint.Style.FILL);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setPathEffect(null);
            p.setShader(null);
            p.setColor(acc());
            path.reset();
            switch (type) {
                case TOP:
                    float width = Math.min(w * .78f, h * .4f);
                    OdKit.carTop(c, p, x, y, width, width * 2.12f, Th.blend(Th.CARD, Th.TEXT, .48f));
                    break;
                case LEADS:
                    p.setPathEffect(new DashPathEffect(new float[]{dp(2), dp(4)}, 0));
                    p.setStrokeWidth(dp(1));
                    p.setColor(Th.veil(0x80));
                    for (int i = 0; i < 3; i++) for (int side : new int[]{-1, 1}) {
                        float cy = h * (i + .5f) / 3 - dp(18);
                        c.drawLine(x + side * w * .26f, cy, x + side * w * .105f, y + (i - 1) * h * .18f, p);
                    }
                    break;
                case SHIELD:
                    boolean warning = snap != null && (open() || Boolean.TRUE.equals(doorsOpen) || snap.getLockOverall() == 2 || low());
                    boolean known = snap != null && doorsOpen != null && locked() && !DASH.equals(state(WINDOWS)) && pressures == 4;
                    int color = warning ? Th.AMBER : known ? green() : Th.MUTED;
                    path.moveTo(x, h * .05f); path.lineTo(w * .92f, h * .2f);
                    path.quadTo(w * .95f, h * .73f, x, h * .94f);
                    path.quadTo(w * .05f, h * .73f, w * .08f, h * .2f); path.close();
                    p.setColor(OdKit.alpha(color, 50)); c.drawPath(path, p);
                    p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3)); c.drawPath(path, p);
                    p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(dp(31));
                    c.drawText(warning ? "!" : known ? "✓" : DASH, x, y + dp(9), p);
                    break;
                case SKY: case WALL:
                    path.addRoundRect(new RectF(0, 0, w, h), dp(26), dp(26), Path.Direction.CW);
                    c.clipPath(path); path.reset();
                    if (type == SKY) landscape(c, w, h); else wall(c, w, h);
                    break;
                case BATTERY: case TEMP: case TYRE: case RANGE: dial(c, w, h); break;
                case TANK: case PILL:
                    float radius = type == PILL ? y : dp(24);
                    bounds.set(0, 0, w, h);
                    path.addRoundRect(bounds, radius, radius, Path.Direction.CW);
                    p.setColor(Th.blend(Th.CARD, text(), .09f));
                    c.drawPath(path, p);
                    c.clipPath(path);
                    float level = (float)Math.max(0, soc() / 100);
                    p.setColor(charging() ? green() : acc());
                    if (type == PILL) c.drawRect(0, 0, w * level, h, p);
                    else c.drawRect(0, h * (1 - level), w, h, p);
                    break;
                case HOT: case GLOWING:
                    int tint = type == HOT ? Th.AMBER : acc();
                    RadialGradient glow = new RadialGradient(0, 0, 1, OdKit.alpha(tint, 165), OdKit.alpha(tint, 0), Shader.TileMode.CLAMP);
                    // An oval that fades out before every edge.
                    Matrix oval = new Matrix();
                    oval.setScale(type == HOT ? Math.min(w, h) / 2f : w / 2f, h / 2f);
                    oval.postTranslate(w / 2f, h / 2f);
                    glow.setLocalMatrix(oval);
                    p.setShader(glow);
                    c.drawRect(0, 0, w, h, p);
                    break;
            }
        }

        int green() { return Th.light() ? 0xFF178650 : 0xFF61D49B; }

        void landscape(Canvas c, float w, float h) {
            gradient(c, w, h, Th.blend(Th.BG, Th.BLUE, .22f), Th.CARD);
            for (int i = 0; i < 2; i++) {
                float base = h * (.56f + i * .1f);
                path.reset();
                path.moveTo(0, base);
                path.cubicTo(w * .3f, base - h * .32f, w * .5f, base + h * .2f, w, base - h * .14f);
                path.lineTo(w, h); path.lineTo(0, h); path.close();
                p.setColor(Th.blend(Th.CARD, Th.BLUE, .16f + i * .12f));
                c.drawPath(path, p);
            }
            p.setColor(Th.blend(Th.BG, Th.CARD, .55f)); c.drawRect(0, h * .72f, w, h, p);
            p.setColor(Th.veil(0x21)); c.drawOval(w * .14f, h * .83f, w * .86f, h * .94f, p);
        }

        void wall(Canvas c, float w, float h) {
            int dim = Th.blend(Th.BG, Th.light() ? Th.TEXT : Th.CARD_HI, .45f);
            gradient(c, w, h, dim, Th.BG_BOTTOM);
            p.setColor(Th.blend(dim, Th.CARD, .36f)); c.drawRect(0, h * .68f, w, h, p);
            p.setColor(OdKit.alpha(Th.light() ? Th.CARD : Th.TEXT, 36));
            path.moveTo(w * .33f, 0); path.lineTo(w * .68f, 0); path.lineTo(w, h * .83f); path.lineTo(0, h * .83f); path.close();
            c.drawPath(path, p);
            p.setColor(Th.CARD); c.drawRoundRect(dp(12), h * .26f, dp(41), h * .49f, dp(7), dp(7), p);
            p.setColor(Th.MUTED); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3));
            path.reset(); path.moveTo(dp(26), h * .49f);
            // Plugged in only while it charges; otherwise the cable hangs in a loop by the box.
            if (charging()) path.cubicTo(dp(16), h * .94f, w * .17f, h * .7f, w * .37f, h * .62f);
            else path.cubicTo(dp(14), h * .86f, dp(56), h * .78f, dp(41), h * .4f);
            c.drawPath(path, p);
            boolean pulse = visible && !preview && charging() && ValueAnimator.areAnimatorsEnabled() && isShown();
            if (charging()) {
                p.setColor(acc());
                if (pulse) p.setAlpha(175 + (int)(75 * Math.sin(android.os.SystemClock.uptimeMillis() / 430d)));
                c.drawPath(path, p);
            }
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(dp(26), h * .35f, dp(5), p);
            if (pulse) postInvalidateOnAnimation();
        }

        void dial(Canvas c, float w, float h) {
            boolean large = type == RANGE;
            float x = w / 2, y = large ? h - dp(10) : h / 2;
            float r = Math.min(w / 2, y) - dp(8);
            if (r <= 0) return;
            bounds.set(x - r, y - r, x + r, y + r);
            float start = large ? 180 : 135, sweep = large ? 180 : 270;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(5));
            p.setColor(Th.veil(0x23)); c.drawArc(bounds, start, sweep, false, p);
            double fraction = soc() / 100;
            if (large && maxRange() <= 0) fraction = -1;
            if (type == TEMP) fraction = DASH.equals(cabin()) ? -1 : (snap.getInsideTempC() + 20) / 80;
            if (type == TYRE) fraction = pressures == 0 ? -1 : lowest / (2 * Math.max(1, Notif.lowKpa(act)));
            fraction = Math.min(1, fraction);
            p.setColor(type == TYRE && low() ? Th.AMBER : type == TEMP ? Th.BLUE : acc());
            if (fraction >= 0) c.drawArc(bounds, start, (float)(sweep * fraction), false, p);
            if (!large) return;
            p.setColor(sub()); p.setStrokeWidth(dp(1.5f));
            for (int i = 0; i <= 30; i++) {
                c.save(); c.rotate(i * 6, x, y);
                c.drawLine(x - r + dp(8), y, x - r + dp(i % 5 == 0 ? 20 : 13), y, p);
                c.restore();
            }
            if (fraction < 0) return;
            c.save(); c.rotate((float)(180 * fraction), x, y);
            p.setStrokeWidth(dp(3)); p.setColor(acc());
            c.drawLine(x, y, x - r + dp(24), y, p);
            c.restore();
        }
    }
}
