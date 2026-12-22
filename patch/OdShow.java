package com.overdrive.remote.alive;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import com.overdrive.remote.MainActivity;
import com.overdrive.remote.VehicleProfile;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.pages.ChargingPage;
import org.json.JSONObject;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import static android.view.View.GONE;
import static android.view.View.VISIBLE;
import static com.overdrive.remote.alive.Sty.*;

/** Studio, Cabin, Pulse, Glow and Dock. Only readings change after layout. */
final class OdShow extends OdLook {
    ImageView photo, mirror, climateSwitch, ventSwitch;
    TextView lock, lockState, windows, windowState, address, low, charge, eta, power, weekly;
    View hero, charging, slide, mapBlank;
    /** Cabin: the slot of the 3D car seen from above, and the drawing that stands in for it. */
    ImageView above;
    Art drawn;
    boolean held;
    SeekBar fan;
    final TextView[] seats = new TextView[4];
    String location;
    double capacity = Double.NaN;
    double[] days;
    final java.util.ArrayList<Art> drawings = new java.util.ArrayList<>();

    OdShow(MainActivity a, int style) { super(a, style); }

    TextView label(String key, int sp) {
        TextView t = OdKit.body(act, Tr.ts(key), sp, text());
        t.setGravity(Gravity.CENTER);
        return t;
    }

    LinearLayout row(View... items) {
        LinearLayout r = OdKit.row(act);
        for (View v : items) {
            LinearLayout.LayoutParams lp = OdKit.weight(act, r.getChildCount() == 0 ? 0 : 8);
            lp.height = -1;
            r.addView(v, lp);
        }
        return r;
    }

    LinearLayout tile() {
        LinearLayout b = panel(style == DOCK ? 5 : 9);
        if (style == DOCK) b.setBackground(card(22));
        b.setGravity(Gravity.CENTER);
        return b;
    }

    ImageView glyph(String name, String desc) {
        ImageView i = new ImageView(act);
        i.setImageResource(act.getResources().getIdentifier(name, "drawable", act.getPackageName()));
        i.setColorFilter(text());
        i.setContentDescription(Tr.ts(desc));
        return i;
    }

    TextView heading(LinearLayout b, String name, String res) {
        LinearLayout r = OdKit.row(act);
        ImageView i = glyph(res, "");
        i.setBackground(OdKit.box(act, Th.CARD_HI, 30));
        i.setPadding(dp(6), dp(6), dp(6), dp(6));
        r.addView(i, new LinearLayout.LayoutParams(dp(30), dp(30)));
        TextView t = label(name, 13);
        t.setGravity(Gravity.START);
        r.addView(t, OdKit.weight(act, 6));
        b.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    TextView pill(int id, boolean primary) {
        TextView t = label(NAMES[id], 13);
        t.setMinHeight(dp(48));
        t.setPadding(dp(4), dp(4), dp(4), dp(4));
        t.setBackground(OdKit.box(act, primary ? acc() : Th.CARD_HI, 26));
        if (primary) t.setTextColor(onAcc());
        wire(t, id);
        if (id == LOCK) lock = t;
        if (id == WINDOWS) windows = t;
        if (id == POWER) power = t;
        return t;
    }

    void toggle(LinearLayout b, int id) {
        ImageView track = new ImageView(act);
        if (id == WINDOWS) ventSwitch = track; else climateSwitch = track;
        FrameLayout hit = new FrameLayout(act);
        hit.addView(track, new FrameLayout.LayoutParams(dp(46), dp(26), Gravity.CENTER));
        b.addView(hit, new LinearLayout.LayoutParams(-1, dp(48)));
        wire(hit, id);
    }

    void state(ImageView track, boolean known, boolean on, String name) {
        if (track == null) return;
        track.setBackground(OdKit.box(act, known && on ? acc() : Th.STROKE, 16));
        GradientDrawable thumb = OdKit.box(act, on && known ? onAcc() : text(), 12);
        thumb.setSize(dp(20), dp(20));
        track.setImageDrawable(known ? thumb : null);
        boolean right = on != (track.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
        track.setPadding(dp(right ? 23 : 3), dp(3), dp(right ? 3 : 23), dp(3));
        ((View) track.getParent()).setContentDescription(Tr.ts(name) + " " + (known ? Tr.ts(on ? "On" : "Off") : "–"));
    }

    LinearLayout climate() {
        LinearLayout b = tile();
        if (style == DOCK) {
            b.addView(icon(CLIMATE), new LinearLayout.LayoutParams(dp(28), dp(28)));
            b.addView(inside = label("–", 16));
            wire(b, CLIMATE);
        } else {
            heading(b, style == STUDIO ? "Interior climate" : "Climate", "ic_climate");
            toggle(b, CLIMATE);
        }
        LinearLayout controls = temp();
        if (act.getResources().getConfiguration().screenWidthDp < 412 ||
                act.getResources().getConfiguration().fontScale > 1.1f || style == DOCK) {
            controls.removeView(target);
            b.addView(target, new LinearLayout.LayoutParams(-1, -2));
            controls.setGravity(Gravity.CENTER);
            if (style == DOCK && act.getResources().getConfiguration().screenWidthDp < 360)
                controls.setOrientation(LinearLayout.VERTICAL);
        }
        b.addView(controls, new LinearLayout.LayoutParams(-1, -2));
        return b;
    }

    LinearLayout vents() {
        LinearLayout b = tile();
        if (style == DOCK) b.addView(icon(WINDOWS), new LinearLayout.LayoutParams(dp(28), dp(28)));
        else heading(b, style == CABIN ? "Vent" : "Windows", "ic_window");
        if (style == CABIN) {
            toggle(b, WINDOWS);
            fan = new SeekBar(act);
            fan.setMax(6);
            fan.setContentDescription(Tr.ts("Fan speed"));
            b.addView(fan, new LinearLayout.LayoutParams(-1, dp(48)));
            if (!preview) fan.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                boolean dragging;
                public void onStartTrackingTouch(SeekBar s) { dragging = true; }
                public void onProgressChanged(SeekBar s, int p, boolean user) { if (user && !dragging) send(p); }
                public void onStopTrackingTouch(SeekBar s) { dragging = false; send(s.getProgress()); }
                void send(int p) {
                    if (snap == null || snap.getFanLevel() == null) return;
                    fan.setProgress(snap.getFanLevel() - 1);
                    OdCmd.send(act, Tr.ts("Fan speed"), a -> a.climateFan(p + 1));
                }
            });
        } else {
            b.addView(windowState = label("–", 14), OdKit.lpTop(act, -1, -2, 10));
            b.addView(pill(WINDOWS, false), OdKit.lpTop(act, -1, -2, 8));
        }
        return b;
    }

    LinearLayout battery() {
        LinearLayout b = tile();
        if (style != DOCK && style != CABIN) heading(b, "Battery", "ic_bolt");
        socT = label("–", 18);
        rangeT = label("–", 15);
        if (style == CABIN) b.addView(row(socT, rangeT));
        else {
            if (style == PULSE || style == GLOW) b.addView(new Art(BAR), new LinearLayout.LayoutParams(dp(46), dp(100)));
            b.addView(socT);
            if (style == DOCK) b.addView(glyph("ic_bolt", "Battery"), new LinearLayout.LayoutParams(dp(36), dp(36)));
            b.addView(rangeT);
            if (style == STUDIO) b.addView(new Art(CELLS), OdKit.lpTop(act, -1, dp(32), 10));
        }
        fuelLine(b);
        fuel.setOrientation(LinearLayout.VERTICAL);
        fuel.setGravity(Gravity.CENTER);
        fuel.bar.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(8)));
        return b;
    }

    LinearLayout locationCard(boolean showMap, boolean street) {
        LinearLayout b = panel(0);
        b.setClipToOutline(true);
        if (showMap) {
            FrameLayout f = new FrameLayout(act);
            if (!preview) f.addView(map = new OdMap(act));
            f.addView(mapBlank = label("–", 16));
            b.addView(f, new LinearLayout.LayoutParams(-1, dp(style == GLOW ? 174 : 125), 1));
        }
        if (street) {
            if (!showMap) {
                b.setPadding(dp(10), dp(10), dp(10), dp(10));
                heading(b, "Location", "ic_pin");
            }
            address = label("–", 14);
            address.setPadding(dp(6), dp(10), dp(6), dp(10));
            if (showMap) address.setBackgroundColor(Th.BG_BOTTOM);
            b.addView(address, new LinearLayout.LayoutParams(-1, -2));
        } else if (style == PULSE) {
            TextView caption = label("Where's my car", 13);
            caption.setMinHeight(dp(48));
            b.addView(caption);
        }
        b.setContentDescription(Tr.ts("Find my car"));
        if (!preview) b.setOnClickListener(v -> act.push(new FindCarPage(act)));
        return b;
    }

    void vehicle() {
        FrameLayout f = new FrameLayout(act);
        hero = f;
        boolean dock = style == DOCK;
        Bitmap art = null;
        try { art = VehicleProfile.INSTANCE.image(act); } catch (RuntimeException ignored) {}
        photo = glyph("ic_car", "My car");
        if (art != null) { photo.clearColorFilter(); photo.setImageBitmap(art); }
        photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (style == PULSE && art != null) {
            // Offset the tinted silhouette a few pixels beyond the photo's alpha edge.
            ImageView rim = mirror = new ImageView(act);
            rim.setImageBitmap(art);
            rim.setColorFilter(acc());
            rim.setScaleX(1.025f);
            rim.setScaleY(1.035f);
            rim.setAlpha(.7f);
            f.addView(rim);
        }
        if (dock) {
            mirror = new ImageView(act);
            if (art != null) mirror.setImageBitmap(art);
            else mirror.setImageResource(act.getResources().getIdentifier("ic_car", "drawable", act.getPackageName()));
            mirror.setScaleY(-1);
            mirror.setAlpha(.23f);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, dp(180));
            lp.topMargin = dp(198);
            f.addView(mirror, lp);
            View fade = new View(act);
            fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{OdKit.alpha(Th.BG, 0), Th.BG}));
            f.addView(fade, new FrameLayout.LayoutParams(-1, dp(62), Gravity.BOTTOM));
        } else if (style == STUDIO) f.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Th.BG_BOTTOM, Th.BG_BOTTOM, OdKit.alpha(Th.BG, 0)}));
        else f.addView(new Art(HALO), 0);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, dp(dock ? 180 : 204));
        lp.topMargin = dp(dock ? 22 : 0);
        f.addView(preview ? photo : new VehicleStage(photo), lp);
        col.addView(f, new LinearLayout.LayoutParams(-1, dp(dock ? 260 : 204)));
    }

    @Override void layout() {
        col.setPadding(dp(12), dp(8), dp(12), dp(22));
        if (style == GLOW) add(label("Ready to have a ride today?", 13), 0);
        if (style != CABIN && style != DOCK) {
            TextView name = label("My car", 21);
            try {
                String n = VehicleProfile.INSTANCE.name(act);
                if (n != null && !n.trim().isEmpty()) name.setText(Tr.ts(n));
            } catch (RuntimeException ignored) {}
            name.setTypeface(OdKit.font(true));
            if (style != STUDIO) name.setGravity(Gravity.START);
            add(name, 4);
        }
        if (style != CABIN) vehicle();
        if (style == STUDIO) {
            add(row(climate(), vents()), 8);
            LinearLayout b = tile();
            lockState = heading(b, "–", "ic_lock");
            b.addView(pill(LOCK, true), OdKit.lpTop(act, -1, -2, 12));
            add(row(locationCard(false, true), b), 8);
            LinearLayout pack = row(battery(), locationCard(true, false));
            pack.setBackground(card(20));
            add(pack, 8);
        } else if (style == CABIN) {
            add(cabin(false), 0);
            add(row(vents(), climate()), 8);
            add(battery(), 8);
        } else if (style == PULSE) {
            LinearLayout b = OdKit.col(act);
            b.addView(label("100%", 12));
            b.addView(cabin(true));
            b.addView(label("0%", 12));
            b.addView(eta = label("–", 16));
            add(charging = b, 4);
            add(row(battery(), locationCard(true, false)), 8);
            LinearLayout pressure = tile();
            heading(pressure, "Tyre pressure", "ic_car");
            pressure.addView(low = label("–", 19), OdKit.lpTop(act, -1, -2, 12));
            add(row(climate(), pressure), 8);
            add(row(pill(LOCK, true), pill(WINDOWS, false)), 8);
        } else if (style == GLOW) {
            add(locationCard(true, true), 8);
            LinearLayout right = OdKit.col(act);
            right.addView(climate());
            TextView key = pill(LOCK, false);
            android.graphics.drawable.Drawable padlock = icon(LOCK).getDrawable();
            if (padlock != null) {
                padlock.setBounds(0, 0, dp(20), dp(20));
                padlock.setTint(text());
                key.setCompoundDrawablesRelative(padlock, null, null, null);
            }
            right.addView(key, OdKit.lpTop(act, -1, -2, 8));
            add(row(battery(), right), 8);
            LinearLayout b = panel(16);
            heading(b, "Charging", "ic_bolt");
            b.addView(charge = label("–", 36));
            b.addView(new Art(PROGRESS), OdKit.lpTop(act, -1, dp(30), 10));
            add(charging = b, 8);
            b = panel(14);
            b.addView(weekly = label("This week", 15));
            b.addView(new Art(WEEK), OdKit.lpTop(act, -1, dp(126), 10));
            add(b, 8);
            add(pill(WINDOWS, false), 8);
        } else {
            add(row(slider(), climate(), battery()), 8);
            LinearLayout r = row(vents(), locationCard(true, false));
            ((LinearLayout.LayoutParams) r.getChildAt(1).getLayoutParams()).weight = 2;
            add(r, 8);
            dock();
            return;
        }
        add(row(pill(POWER, false), pill(BOOT, false), pill(FIND, false)), 10);
    }


    ImageView circle(String res, String name) {
        ImageView i = glyph(res, name);
        i.setPadding(dp(12), dp(12), dp(12), dp(12));
        i.setBackground(OdKit.box(act, Th.CARD_HI, 40));
        return i;
    }

    ImageView keyButton, ignition;
    void dock() {
        LinearLayout r = OdKit.row(act);
        r.setBackground(card(36));
        r.setPadding(dp(4), dp(4), dp(4), dp(4));
        r.setClipChildren(false);
        for (int id : new int[]{BOOT, FIND, POWER, -1, -2}) {
            ImageView i = id < 0 ? circle(id == -1 ? "ic_camera" : "ic_bolt", id == -1 ? "Live view" : "Charging")
                    : circle(ICONS[id], NAMES[id]);
            if (id == POWER) {
                ignition = i;
                i.setTranslationY(-dp(14));
                i.setBackground(OdKit.outline(act, Th.BG, acc(), 36));
                i.setColorFilter(acc());
            } else i.setBackground(null);
            if (id >= 0) wire(i, id);
            else if (!preview) i.setOnClickListener(v -> {
                if (id == -1) act.openLive(0); else act.push(new ChargingPage(act));
            });
            FrameLayout slot = new FrameLayout(act);
            slot.setClipChildren(false);
            int size = dp(id == POWER ? 56 : 48);
            slot.addView(i, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
            r.addView(slot, OdKit.weight(act, 0));
        }
        add(r, 24);
    }

    View slider() {
        LinearLayout b = tile();
        b.addView(glyph("ic_unlock", ""), new LinearLayout.LayoutParams(dp(24), dp(24)));
        b.addView(slide = new Art(HANDLE), new LinearLayout.LayoutParams(-1, dp(112)));
        b.addView(glyph("ic_lock", ""), new LinearLayout.LayoutParams(dp(24), dp(24)));
        b.addView(lock = label("Lock", 12));
        wire(b, LOCK);
        if (!preview) b.setOnLongClickListener(v -> { held = true; act.selectTab(1); return true; });
        if (!preview) b.setOnTouchListener(new View.OnTouchListener() {
            float start;
            boolean moved;
            public boolean onTouch(View v, MotionEvent e) {
                float dy = e.getY() - start;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        start = e.getY();
                        moved = held = false;
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(dy) > dp(8)) { moved = true; v.cancelLongPress(); }
                        break;
                    case MotionEvent.ACTION_UP:
                        if (moved && !held) {
                            v.setPressed(false);
                            if (dy < -dp(38)) OdCmd.unlock(act);
                            if (dy > dp(38)) OdCmd.lock(act);
                            return true;
                        }
                }
                return false;
            }
        });
        return b;
    }

    FrameLayout cabin(boolean scan) {
        FrameLayout f = new FrameLayout(act);
        f.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // Physical wheel and seat positions.
        Art body = new Art(BODY);
        f.addView(body, new FrameLayout.LayoutParams(-1, dp(scan ? 270 : 420)));
        if (!scan && !preview) {
            drawn = body;
            f.addView(new VehicleStage(above = new ImageView(act), true), new FrameLayout.LayoutParams(-1, dp(420)));
        }
        if (scan) {
            ImageView bolt = circle("ic_bolt", "Charging");
            bolt.setBackground(OdKit.box(act, acc(), 36));
            bolt.setColorFilter(onAcc());
            f.addView(bolt, new FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER));
            if (!preview) bolt.setOnClickListener(v -> act.push(new ChargingPage(act)));
        } else {
            keyButton = circle("ic_lock", "Lock");
            wire(keyButton, LOCK);
            FrameLayout.LayoutParams center = new FrameLayout.LayoutParams(dp(50), dp(50), Gravity.CENTER_HORIZONTAL); // on the bonnet
            center.topMargin = dp(46);
            f.addView(keyButton, center);
            for (int i = 0; i < 4; i++) {
                TextView t = tyres[i] = label("–", 12);
                t.setTag(CORNERS[i]);
                t.setBackground(OdKit.box(act, Th.BG, 10));
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(58), -2, i % 2 == 0 ? Gravity.LEFT : Gravity.RIGHT);
                lp.topMargin = dp(i < 2 ? 64 : 316);
                f.addView(t, lp);
                final int k = i;
                TextView s = seats[i] = label("–", 13);
                // Beside the front doors, so the seats stay in view.
                int side = i < 2 ? Gravity.LEFT : Gravity.RIGHT;
                FrameLayout.LayoutParams seat = new FrameLayout.LayoutParams(dp(48), dp(48), side);
                seat.topMargin = dp(i % 2 == 0 ? 152 : 206);
                seat.leftMargin = seat.rightMargin = dp(8);
                f.addView(s, seat);
                if (i % 2 == 0) {
                    FrameLayout.LayoutParams who = new FrameLayout.LayoutParams(dp(64), -2, side);
                    who.topMargin = dp(130);
                    f.addView(label(i < 2 ? "Driver" : "Passenger", 11), who);
                }
                if (!preview) {
                    s.setOnClickListener(v -> seat(k));
                    s.setOnLongClickListener(v -> { Od4.climate(act); return true; });
                }
            }
        }
        return f;
    }

    int level(int i) {
        List<Integer> l = snap == null ? null : i % 2 == 0 ? snap.getSeatHeat() : snap.getSeatCool();
        return l == null || l.size() <= i / 2 || l.get(i / 2) == null ? -1 : l.get(i / 2);
    }

    void seat(int i) {
        if (level(i) < 0) return;
        int[] values = new int[4];
        for (int j = 0; j < 4; j++) values[j] = Math.max(0, level(j));
        // Off, Low, High, as on the Climate page.
        int next = values[i] = (values[i] + 1) % 3;
        if (next > 0) values[i ^ 1] = 0;
        OdCmd.send(act, Tr.ts(i % 2 == 0 ? "Heat" : "Ventilation"),
            a -> a.seat(i % 2 == 0 ? "heating" : "ventilation", 1 + i / 2, next,
                values[0], values[1], values[2], values[3]));
    }

    void comfort(CarSnapshot s) {
        Integer speed = s == null ? null : s.getFanLevel();
        fan.setVisibility(speed == null ? GONE : VISIBLE);
        if (speed != null && !fan.isPressed()) fan.setProgress(speed - 1);
        for (int i = 0; i < 4; i++) {
            TextView t = seats[i];
            int n = level(i);
            boolean heat = i % 2 == 0;
            t.setVisibility(!heat && n < 0 ? GONE : VISIBLE);
            t.setEnabled(n >= 0);
            t.setText((heat ? "♨ " : "❄ ") + (n < 0 ? "–" : n));
            t.setContentDescription(Tr.ts(i < 2 ? "Driver" : "Passenger") + " " +
                Tr.ts(heat ? "Heat" : "Ventilation") + " " + (n < 0 ? "–" : n));
            t.setBackground(OdKit.box(act, Th.CARD_HI, 25));
            t.setTextColor(n <= 0 ? sub() : heat ? Th.AMBER : Th.BLUE);
            if (s != null && !"–".contentEquals(tyres[i].getText())) {
                tyres[i].append(" " + Units.pUnit());
                tyres[i].setContentDescription(Tr.ts(CORNERS[i]) + " " + tyres[i].getText());
            }
        }
    }

    void street(CarSnapshot s) {
        if (address == null) return;
        if (s == null || s.getLat() == null || s.getLng() == null) {
            location = null;
            address.setText("–");
            return;
        }
        double lat = s.getLat(), lng = s.getLng();
        String key = String.format(Locale.ROOT, "%.4f,%.4f", lat, lng);
        String cached = StyleHome.ADDR.get(key);
        if (cached != null) { location = key; address.setText(cached); return; }
        if (key.equals(location)) return;
        location = key;
        address.setText("–");
        if (!preview) new Thread(() -> {
            String value = StyleHome.lookup(act, lat, lng);
            act.runOnUiThread(() -> {
                if (value != null && !value.trim().isEmpty()) StyleHome.ADDR.put(key, value);
                if (key.equals(location)) {
                    if (value == null || value.trim().isEmpty()) location = null;
                    else address.setText(value);
                }
            });
        }).start();
    }

    @Override void update(CarSnapshot s) {
        super.update(s);
        boolean plugged = s != null && s.getCharging();
        boolean locked = s != null && s.getLockOverall() == 1;
        boolean open = windowsOpen(s);
        boolean known = open || s != null && s.getWindowsPercent() != null &&
                s.getWindowsPercent().size() >= 4 && !s.getWindowsPercent().containsValue(null);
        String action = Tr.ts(locked ? "Unlock" : "Lock");
        if (lockState != null) lockState.setText(locked ? Tr.ts("Locked") :
                s != null && s.getLockOverall() == 2 ? Tr.ts("Unlocked") : "–");
        if (lock != null) lock.setText(style == STUDIO ? Tr.ts(locked ? "Unlock car" : "Lock car") : action);
        if (slide != null) ((View) slide.getParent()).setContentDescription(action + ". " + Tr.ts("Slide up to unlock, down to lock"));
        if (keyButton != null) {
            keyButton.setContentDescription(action);
            keyButton.setImageResource(act.getResources().getIdentifier(locked ? "ic_lock" : "ic_unlock", "drawable", act.getPackageName()));
        }
        if (windowState != null) windowState.setText(known ? Tr.ts(open ? "Open" : "Closed") : "–");
        if (windows != null) windows.setText(Tr.ts(open ? "Close" : "Vent"));
        if (power != null) power.setText(OdCmd.powerName(act, s));
        if (ignition != null) {
            ignition.setContentDescription(OdCmd.powerName(act, s));
            ignition.setColorFilter(OdCmd.started(act, s) ? Th.AMBER : acc());
        }
        state(climateSwitch, s != null, s != null && s.getAcOn(), "Climate");
        state(ventSwitch, known, open, "Windows");
        if (inside != null) {
            View b = (View) inside.getParent();
            b.setContentDescription(Tr.ts(s != null && s.getAcOn() ? "Climate off" : "Climate on") + " " + inside.getText());
            b.setBackground(s != null && s.getAcOn() ? OdKit.outline(act, Th.CARD, acc(), 22) : card(22));
        }
        if (fan != null) comfort(s);
        if (charging != null) charging.setVisibility(plugged ? VISIBLE : GONE);
        if (style == PULSE) {
            hero.setVisibility(plugged ? GONE : VISIBLE);
            double min = Double.POSITIVE_INFINITY;
            if (s != null && s.getTyres() != null) for (CarSnapshot.Tyre t : s.getTyres()) {
                if (t == null) continue;
                Double k = t.getKPa();
                if (k == null && t.getPsi() != null) k = t.getPsi() * 6.89476;
                if (k != null && k > 20) min = Math.min(min, k);
            }
            low.setText(Double.isInfinite(min) ? "–" : Units.p(min));
            if (plugged) estimate();
        }
        if (photo != null && !preview && s != null && hero.getVisibility() == VISIBLE) VehicleStage.bind(photo, s, mirror);
        if (above != null && s != null) VehicleStage.bind(above, s, drawn);
        Double pct = s == null ? null : s.getSoc();
        socT.setText(pct == null ? "–" : OdKit.fmt0(pct) + "%");
        if (charge != null) {
            socT.setVisibility(plugged ? GONE : VISIBLE);
            charge.setText(pct == null ? "–" : OdKit.fmt0(pct) + "/100");
        }
        boolean gps = s != null && s.getLat() != null && s.getLng() != null;
        if (map != null && !gps) map.car(Double.NaN, Double.NaN);
        if (mapBlank != null) mapBlank.setVisibility(map != null && (gps || style == DOCK) ? GONE : VISIBLE);
        street(s);
        for (Art a : drawings) a.invalidate();
    }

    void estimate() {
        if (snap == null || !snap.getCharging()) return;
        double kw = Math.abs(snap.getChargingKw());
        String info = kw > 0 ? OdKit.fmt1(kw) + " " + Tr.ts("kW") : "–";
        if (kw > .5 && capacity > 0 && snap.getSoc() != null && snap.getSoc() < 100) {
            long mins = Math.round((100 - snap.getSoc()) * .6 * capacity / kw);
            info += " · " + Tr.ts("about") + " " + mins + " " + Tr.ts("min") + " " + Tr.ts("to full");
        }
        eta.setText(info);
    }

    @Override public void onRefresh() { if (!preview) super.onRefresh(); }

    @Override void extras() {
        if (preview) return;
        if (style == DOCK) super.extras();
        if (style == PULSE && !(capacity > 0)) OdKit.get(act, "/api/performance/battery?hours=1&points=2", 15000, j -> {
            capacity = OdKit.optD(j == null ? null : j.optJSONObject("current"), "estimatedCapacityKwh", "nominalCapacityKwh");
            estimate();
        });
        if (style == GLOW) OdKit.get(act, "/api/trips?days=7", 15000, j -> {
            if (j == null || j.optJSONArray("trips") == null) return;
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            long[] edges = new long[8];
            cal.add(Calendar.DATE, -6);
            for (int i = 0; i < 8; i++) { edges[i] = cal.getTimeInMillis(); cal.add(Calendar.DATE, 1); }
            double[] totals = new double[7];
            for (JSONObject trip : CarPage.list(j.optJSONArray("trips"))) {
                long when = trip.optLong("startTime", trip.optLong("endTime"));
                for (int i = 0; i < 7; i++) if (when >= edges[i] && when < edges[i+1])
                    totals[i] += trip.optDouble("distanceKm", Double.NaN) * (Units.miles(snap) ? 0.621371 : 1);
            }
            days = totals;
            weekly.setText(Tr.ts("This week") + " · " + Tr.ts(Units.distUnit(snap)));
            for (Art a : drawings) a.invalidate();
        });
    }


    static final int BODY = 0, HALO = 1, CELLS = 2, BAR = 3, WEEK = 4, PROGRESS = 5, HANDLE = 6;

    final class Art extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int kind;

        Art(int kind) { super(OdShow.this.act); this.kind = kind; drawings.add(this); }

        void rect(Canvas c, float x, float y, float r, float b, float radius, int color) {
            p.setColor(color);
            c.drawRoundRect(x, y, r, b, radius, radius, p);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), x = w/2, y = h/2;
            if (w <= 0 || h <= 0) return;
            float f = snap == null || snap.getSoc() == null ? -1 : Math.max(0, Math.min(1, snap.getSoc().floatValue()/100));
            p.reset();
            p.setAntiAlias(true);
            if (kind == HALO) {
                p.setShader(new RadialGradient(x, y, Math.max(x, y), OdKit.alpha(acc(), style == PULSE ? 154 : 110),
                        OdKit.alpha(acc(), 0), Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
            } else if (kind == BODY) {
                float half = Math.min(w*.39f, h*.26f);
                c.translate(x, 0);
                c.scale(half/108, h/420);
                body(c, f);
            } else if (kind == HANDLE) {
                rect(c, x-dp(21), 0, x+dp(21), h, dp(21), Th.BG);
                p.setStrokeWidth(dp(3));
                p.setStrokeCap(Paint.Cap.ROUND);
                for (int i = -1; i <= 1; i++) {
                    p.setColor(OdKit.alpha(acc(), 165 - i*70));
                    float cy = y + i*dp(9);
                    c.drawLine(x-dp(9), cy+dp(3), x, cy-dp(2), p);
                    c.drawLine(x, cy-dp(2), x+dp(9), cy+dp(3), p);
                }
                if (snap != null && (snap.getLockOverall() == 1 || snap.getLockOverall() == 2)) {
                    p.setColor(acc());
                    c.drawCircle(x, snap.getLockOverall() == 1 ? h-dp(20) : dp(20), dp(16), p);
                }
            } else if (kind == WEEK) week(c, w, h);
            else if (kind == CELLS) {
                float step = (w-dp(6))/10;
                int green = Th.palette(13)[8]; // Matrix green
                int color = f < .15f ? OdKit.red() : f < .30f ? Th.AMBER : green;
                for (int i = 0; i < 10; i++) {
                    float left = i*step;
                    rect(c, left, 0, left+step-dp(2), h, dp(3), Th.STROKE);
                    if (f*10 > i) {
                        c.save();
                        c.clipRect(left, 0, left+(step-dp(2))*Math.min(1, f*10-i), h);
                        rect(c, left, 0, left+step-dp(2), h, dp(3), color);
                        c.restore();
                    }
                }
                rect(c, w-dp(6), y*.55f, w, y*1.45f, dp(2), Th.STROKE);
            } else {
                boolean vertical = kind == BAR;
                float top = vertical ? dp(9) : 0, r = vertical ? dp(11) : y;
                if (vertical && style == PULSE) rect(c, x*.6f, dp(3), x*1.4f, top+dp(2), dp(3), Th.STROKE);
                Path path = new Path();
                path.addRoundRect(new RectF(0, top, w, h), r, r, Path.Direction.CW);
                c.clipPath(path);
                c.drawColor(Th.STROKE);
                if (!vertical) {
                    p.setColor(Th.veil(55));
                    p.setStrokeWidth(dp(2));
                    for (float i = 0; i < w+h; i += dp(7)) c.drawLine(i, 0, i-h, h, p);
                }
                if (f <= 0) return;
                p.setShader(new LinearGradient(0, top, vertical ? 0 : w, vertical ? h : top,
                    Th.BLUE, acc(), Shader.TileMode.CLAMP));
                c.drawRoundRect(0, vertical ? h-(h-top)*f : top, vertical ? w : w*f, h, r, r, p);
            }
        }

        void body(Canvas c, float f) {
            int rim = Th.blend(Th.SUB, Th.BG, .35f);
            rect(c, -108, 3, 108, 417, 74, rim);
            rect(c, -104, 6, 104, 414, 72, Th.CARD);
            rect(c, -96, 47, 96, 375, 50, Th.BG);
            Path glass = new Path();
            glass.moveTo(-91, 69);
            glass.quadTo(0, 22, 91, 69);
            glass.lineTo(78, 116);
            glass.quadTo(0, 95, -78, 116);
            glass.close();
            p.setShader(new LinearGradient(0, 42, 0, 116, rim, Th.CARD, Shader.TileMode.CLAMP));
            c.drawPath(glass, p);
            p.setShader(null);
            for (int sign : new int[]{-1, 1}) {
                float x = sign*51;
                rect(c, x-34, 116, x+34, 224, 17, Th.STROKE);
                rect(c, x-28, 121, x+28, 208, 15, Th.CARD);
                rect(c, x-23, 204, x+23, 227, 10, rim);
                rect(c, x-26, 279, x+26, 340, 14, Th.CARD_HI);
                rect(c, x-21, 324, x+21, 346, 9, rim);
                rect(c, x-23, 25, x+23, 30, 3, acc());
            }
            rect(c, -12, 125, 12, 261, 10, Th.STROKE);
            rect(c, -7, 136, 7, 187, 6, Th.BG);
            rect(c, -84, 266, 84, 352, 16, Th.veil(35));
            rect(c, -65, 361, 65, 388, 14, Th.STROKE);
            if (style == PULSE && f >= 0) {
                float y = 414 - 408*f;
                c.save();
                c.clipRect(-108, y, 108, 417);
                rect(c, -108, 3, 108, 417, 74, OdKit.alpha(acc(), 76));
                c.restore();
                rect(c, -126, y-6, 126, y+6, 6, OdKit.alpha(acc(), 70));
                rect(c, -131, y-2, 131, y+2, 2, acc());
            }
        }

        void week(Canvas c, float w, float h) {
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(Math.min(dp(13), w/25));
            p.setColor(sub());
            if (days == null) { c.drawText("–", w/2, h/2, p); return; }
            double max = 1;
            for (double n : days) if (n > max) max = n;
            Calendar day = Calendar.getInstance();
            day.add(Calendar.DATE, -6);
            for (int i = 0; i < 7; i++, day.add(Calendar.DATE, 1)) {
                float x = (getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 6-i : i)*w/7+w/14;
                float bottom = h-dp(24), radius = w/22;
                float top = bottom-(bottom-dp(20))*(float)(days[i]/max);
                if (days[i] > 0) rect(c, x-radius, top, x+radius, bottom, radius, i == 6 ? acc() : Th.blend(Th.CARD, acc(), .48f));
                p.setColor(text());
                String value = Double.isNaN(days[i]) ? "–" : OdKit.fmt0(days[i]);
                p.setTextScaleX(Math.min(1, (w/8)/p.measureText(value)));
                c.drawText(value, x, Double.isNaN(days[i]) ? bottom : top-dp(5), p);
                p.setTextScaleX(1);
                p.setColor(sub());
                c.drawText(String.valueOf(day.get(Calendar.DAY_OF_MONTH)), x, h-dp(5), p);
            }
        }
    }
}
