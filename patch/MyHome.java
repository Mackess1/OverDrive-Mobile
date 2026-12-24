package com.overdrive.remote.alive;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.Prefs;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.pages.AppSettingsPage;
import com.overdrive.remote.pages.ChargingPage;
import com.overdrive.remote.pages.ClipsPage;
import com.overdrive.remote.pages.MorePageKt;
import com.overdrive.remote.alive.Blocks.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class MyHome extends OdLook {
    static final class Kind {
        final String id, name, icon, group;
        final int w, h;
        Kind(String id, String name, String icon, String group, int w, int h) {
            this.id = id; this.name = name; this.icon = icon; this.group = group; this.w = w; this.h = h;
        }
    }

    static final Kind[] KINDS = {
        new Kind("btn", "Button", "ic_lock", "Buttons", 2, 2),
        new Kind("temp", "Temperature", "ic_temp", "Buttons", 4, 2),
        new Kind("fan", "Fan speed", "wa_vent", "Buttons", 4, 2),
        new Kind("seat", "Seat", "ic_temp", "Buttons", 2, 2),
        new Kind("windows", "Front windows", "ic_window", "Buttons", 8, 3),
        new Kind("talk", "Hold to talk", "ic_mic", "Buttons", 8, 1),
        new Kind("car", "My car", "ic_car", "Car", 8, 4),
        new Kind("map", "Map", "ic_pin", "Car", 4, 4),
        new Kind("cam", "Camera", "ic_camera", "Car", 8, 5),
        new Kind("soc", "Battery %", "ux_battery", "Readings", 2, 2),
        new Kind("ring", "Battery ring", "ux_battery", "Readings", 3, 3),
        new Kind("range", "Range", "ic_car", "Readings", 4, 2),
        new Kind("bar", "Range and battery", "ux_battery", "Readings", 8, 2),
        new Kind("status", "Status in words", "ux_info", "Readings", 8, 2),
        new Kind("inside", "Inside temperature", "ic_temp", "Readings", 2, 2),
        new Kind("tyres", "Tyre pressures", "ic_car", "Readings", 4, 3),
        new Kind("today", "Today's driving", "ic_pin", "Readings", 8, 2),
        new Kind("charge", "Charging", "ic_bolt", "Readings", 4, 2),
        new Kind("text", "Text", "ux_info", "Readings", 4, 1),
        new Kind("panel", "Plain colour", "ux_palette", "Readings", 2, 2)
    };

    static final class Act {
        final String id, name, icon;
        Act(String id, String name, String icon) { this.id = id; this.name = name; this.icon = icon; }
        Act(String id, int i) { this(id, Wid.ACTION_NAMES[i], Wid.ACTION_ICONS[i]); }
    }

    static final Act[] ACTS = {
        new Act("doors", 1), new Act("lock", 2), new Act("unlock", 3), new Act("climate", 4),
        new Act("cool0", "Cool", "ic_climate"), new Act("cool1", "Comfort", "ic_climate"), new Act("cool2", "Warm", "ic_temp"),
        new Act("power", 9), new Act("windows", "Windows", "ic_window"), new Act("vent", 12), new Act("closewin", 13),
        new Act("trunk", 7), new Act("find", 5), new Act("flash", 6), new Act("sentry", 8),
        new Act("live0", 15), new Act("live1", "Front camera", "ic_camera"), new Act("live2", "Right camera", "ic_camera"),
        new Act("live3", "Rear camera", "ic_camera"), new Act("live4", "Left camera", "ic_camera"),
        new Act("aerial", "Aerial view", "ic_camera"), new Act("trips", "Trips", "ic_pin"), new Act("sentrypage", "Sentry page", "ic_shield"),
        new Act("controls", "Controls", "ux_apps"), new Act("recordings", "Recordings", "ic_clips"), new Act("charging", "Charging", "ic_bolt"),
        new Act("battery", "Battery", "ux_battery"), new Act("notifications", "Notifications", "ux_bell"), new Act("climatepage", "Climate", "ic_climate"),
        new Act("findcar", "Find my car", "ic_pin"), new Act("theme", "Theme & style", "ux_palette"), new Act("settings", "App settings", "ux_settings"),
        new Act("proximity", "Proximity unlock", "ux_key")
    };

    static Kind kind(String id) { for (Kind k : KINDS) if (k.id.equals(id)) return k; return null; }
    static Act act(String id) { for (Act a : ACTS) if (a.id.equals(id)) return a; return null; }
    static Act action(Block b) { return act(b.arg.isEmpty() ? "doors" : b.arg); }
    static int index(Block b, int max) { return b.arg.length() == 1 ? Blocks.clamp(b.arg.charAt(0) - '0', 0, max) : 0; }

    static String nameOf(Block b) {
        if (!b.label.isEmpty()) return b.label;
        Kind k = kind(b.kind);
        if (k == null) return "";
        if ("btn".equals(b.kind)) {
            Act a = action(b);
            if (a == null) return "";
            if (a.id.startsWith("cool") && Units.app != null) return ClimatePresets.name(Units.app, indexOfPreset(a));
            // The state is shown under it, so the picker's "Climate on / off" can be short here.
            return Tr.ts("doors".equals(a.id) ? "Lock" : "climate".equals(a.id) ? "Climate" : "find".equals(a.id) ? "Find car" : a.name);
        }
        if ("cam".equals(b.kind)) return Tr.ts(act("live" + index(b, 4)).name);
        if ("seat".equals(b.kind)) {
            int i = index(b, 3);
            return Tr.ts(i < 2 ? "Driver" : "Passenger") + " " + Tr.ts(i % 2 == 0 ? "Heat" : "Ventilation");
        }
        return Tr.ts("inside".equals(b.kind) ? "Inside" : k.name);
    }

    static int indexOfPreset(Act a) { return a.id.charAt(4) - '0'; }
    static final String[] TEMPLATES = {"Everyday", "Puzzle", "Cameras", "Big buttons"};

    static Blocks template(int i) {
        switch (i) {
            case 1: return tiles("ring range inside doors climate power windows find",
                "AAABBBBB","AAABBBBB","AAACCDDD","AAACCDDD","EEEEEEDD","FFEEGGGG","FFEEGGGG","FFFFGGHH","FFFFHHHH","FFFFHHHH");
            case 2: return tiles("cam:1 cam:2 live1 live2 cam:3 cam:4 live3 live4 sentry doors",
                "AAAABBBB","AAAABBBB","AAAABBBB","AAAABBBB","CCCCDDDD","CCCCDDDD",
                "EEEEFFFF","EEEEFFFF","EEEEFFFF","EEEEFFFF","GGGGHHHH","GGGGHHHH","IIIIJJJJ","IIIIJJJJ");
            case 3: return tiles("bar doors climate power find",
                "AAAAAAAA","AAAAAAAA","BBBBCCCC","BBBBCCCC","BBBBCCCC","BBBBCCCC","DDDDEEEE","DDDDEEEE","DDDDEEEE","DDDDEEEE");
            default: return tiles("status car bar climate temp doors power windows trunk find",
                "AAAAAAAA","AAAAAAAA","BBBBBBBB","BBBBBBBB","BBBBBBBB","BBBBBBBB","CCCCCCCC","CCCCCCCC",
                "DDEEEEFF","DDEEEEFF","DDDDDDFF","GGHHIIJJ","GGHHIIJJ");
        }
    }

    // Each letter is one piece. Blocks.shape trims the surrounding rows and columns.
    private static Blocks tiles(String names, String... rows) {
        Blocks d = new Blocks();
        String[] ids = names.split(" ");
        for (int i = 0; i < ids.length; i++) {
            Block b = new Block();
            String[] parts = ids[i].split(":");
            b.kind = act(parts[0]) != null ? "btn" : parts[0];
            b.arg = parts.length > 1 ? parts[1] : "btn".equals(b.kind) ? parts[0] : "";
            b.w = 8; b.h = rows.length;
            boolean[] cells = new boolean[8 * b.h];
            for (int j = 0; j < cells.length; j++) cells[j] = rows[j / 8].charAt(j % 8) == 'A' + i;
            if (!Blocks.shape(b, cells)) throw new IllegalArgumentException(names);
            if ("climate".equals(b.arg)) b.color = 0xFF185C75;
            if ("doors".equals(b.arg)) b.color = 0xFF97E2D0;
            if ("sentry".equals(b.arg) || "find".equals(b.arg)) b.color = 0xFFFFCB81;
            if ("car".equals(b.kind)) b.fill = 3;
            d.list.add(b);
        }
        return d;
    }

    static int radius(Block b) { return b.corner == 0 ? 2 : b.corner == 1 ? 14 : b.corner >= Blocks.FIGURE && b.plain() ? 9 : 24; }
    static final int[] DX = {1, 0, -1, 0}, DY = {0, 1, 0, -1};

    static Path outline(Block b, float cell, float inset, float radius) {
        Path path = new Path();
        path.setFillType(Path.FillType.EVEN_ODD);
        if (b.corner == 3 && b.plain()) {
            RectF r = new RectF(inset, inset, b.w * cell - inset, b.h * cell - inset);
            float half = Math.min(r.width(), r.height()) / 2;
            path.addRoundRect(r, half, half, Path.Direction.CW);
            return path;
        }
        if (b.corner >= Blocks.FIGURE && b.plain()) {
            float[] p = Blocks.figure(b.corner - Blocks.FIGURE);
            int n = p.length / 2;
            float wide = b.w * cell - 2 * inset, high = b.h * cell - 2 * inset;
            for (int i = 0; i < n; i++) {
                int from = (i + n - 1) % n, to = (i + 1) % n;
                float x = inset + p[2 * i] * wide, y = inset + p[2 * i + 1] * high;
                float ax = inset + p[2 * from] * wide - x, ay = inset + p[2 * from + 1] * high - y;
                float zx = inset + p[2 * to] * wide - x, zy = inset + p[2 * to + 1] * high - y;
                float ka = (float) Math.min(.5, radius / Math.hypot(ax, ay)), kz = (float) Math.min(.5, radius / Math.hypot(zx, zy));
                if (i == 0) path.moveTo(x + ax * ka, y + ay * ka); else path.lineTo(x + ax * ka, y + ay * ka);
                path.quadTo(x, y, x + zx * kz, y + zy * kz);
            }
            path.close();
            return path;
        }
        // Directed boundary edges keep occupied cells on the right, even around holes.
        int stride = b.w + 1;
        int[] edges = new int[stride * (b.h + 1)];
        for (int y = 0; y < b.h; y++) for (int x = 0; x < b.w; x++) if (b.cells[y * b.w + x]) {
            int v = y * stride + x;
            if (!b.at(b.x + x, b.y + y - 1)) edges[v] |= 1;
            if (!b.at(b.x + x + 1, b.y + y)) edges[v + 1] |= 2;
            if (!b.at(b.x + x, b.y + y + 1)) edges[v + stride + 1] |= 4;
            if (!b.at(b.x + x - 1, b.y + y)) edges[v + stride] |= 8;
        }
        float r = Math.max(0, Math.min(radius, cell / 2 - inset));
        for (int start = 0; start < edges.length; start++) while (edges[start] != 0) {
            int v = start, first = Integer.numberOfTrailingZeros(edges[v]), dir = first;
            boolean begin = true;
            do {
                edges[v] &= ~(1 << dir);
                v += DX[dir] + stride * DY[dir];
                int next = (dir + 1) % 4;
                if ((edges[v] & 1 << next) == 0 && !(v == start && next == first))
                    next = (edges[v] & 1 << dir) != 0 ? dir : (dir + 3) % 4;
                if (v == start && edges[v] == 0) next = first;
                if (dir != next) {
                    float x = v % stride * cell - inset * (DY[dir] + DY[next]);
                    float y = v / stride * cell + inset * (DX[dir] + DX[next]);
                    float a = x - r * DX[dir], z = y - r * DY[dir];
                    if (begin) path.moveTo(a, z); else path.lineTo(a, z);
                    path.quadTo(x, y, x + r * DX[next], y + r * DY[next]);
                    begin = false;
                }
                dir = next;
            } while (v != start || dir != first);
            path.close();
        }
        return path;
    }

    MyHome(MainActivity m) { super(m, Sty.CUSTOM); Units.init(m); }
    final List<Runnable> binders = new ArrayList<>();
    final List<OdMap> maps = new ArrayList<>();
    Blocks design;
    String saved, summary = "–";
    int width, generation;
    boolean today;
    Integer fanLevel;

    @Override void layout() {
        saved = Sty.sp(act).getString("custom", null);
        design = Blocks.load(act);
        if (design == null) design = template(0);
        width = 0;
        col.removeAllViews();
        col.setPadding(dp(14), dp(10), dp(14), dp(24));
        FrameLayout grid = new FrameLayout(act) {
            @Override protected void onMeasure(int w, int h) {
                int pixels = MeasureSpec.getSize(w);
                if (pixels > 0 && pixels != width) populate(this, pixels);
                int height = Math.round(design.rows() * pixels / 8f);
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
            }
        };
        grid.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        if (!preview) {
            grid.setOnLongClickListener(v -> { edit(); return true; });
        }
        add(grid, 0);
        if (design.list.isEmpty()) {
            TextView empty = OdKit.body(act, Tr.ts("Nothing here yet. Tap Edit this page to add blocks."), 15, Th.SUB);
            empty.setGravity(Gravity.CENTER);
            add(empty, 16);
        }
        TextView edit = OdKit.button(act, Tr.ts("Edit this page"), false, preview ? null : v -> edit());
        edit.setContentDescription(edit.getText());
        LinearLayout.LayoutParams lp = OdKit.lpTop(act, -2, -2, 12);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(edit, lp);
    }

    void edit() { act.push(new MyHomeEdit(act)); }

    static FrameLayout.LayoutParams box(float cell, int x, int y, int w, int h) {
        int l = Math.round(x * cell), t = Math.round(y * cell);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.round((x + w) * cell) - l, Math.round((y + h) * cell) - t, Gravity.LEFT | Gravity.TOP);
        lp.leftMargin = l; lp.topMargin = t;
        return lp;
    }

    void populate(FrameLayout grid, int pixels) {
        if (!preview && width != 0) HomeCam.stopAll();
        width = pixels;
        generation++;
        grid.removeAllViews();
        binders.clear(); maps.clear(); today = false;
        float cell = pixels / 8f;
        for (Block b : design.list) grid.addView(blockView(b, cell, !preview), box(cell, b.x, b.y, b.w, b.h));
        if (!preview) grid.post(this::extras);
    }

    @Override public void onShown() {
        if (preview || col == null) return;
        if (!Objects.equals(saved, Sty.sp(act).getString("custom", null))) {
            HomeCam.stopAll();
            layout();
        } else { refreshBlocks(); extras(); }
    }

    @Override public void onHidden() { HomeCam.stopAll(); }
    @Override public void destroy() { HomeCam.stopAll(); generation++; super.destroy(); }

    @Override void update(CarSnapshot s) {
        super.update(s);
        fanLevel = s == null ? null : s.getFanLevel();
        refreshBlocks();
    }

    void refreshBlocks() {
        for (Runnable bind : binders) try { bind.run(); } catch (RuntimeException ignored) {}
    }

    @Override void extras() {
        if (preview || width == 0) return;
        int version = generation;
        if (today) OdKit.get(act, "/api/trips/summary?days=1", 15000, j -> {
            org.json.JSONObject p = j == null ? null : j.optJSONObject("period");
            if (p == null || generation != version) return;
            double cost = p.optDouble("totalCost", 0);
            summary = Units.dist(act, p.optDouble("totalDistanceKm", 0)) + " · " + OdKit.fmt1(p.optDouble("totalEnergyKwh", 0)) + " kWh · "
                + (cost > 0 ? String.format(java.util.Locale.getDefault(), "%.2f", cost) : "–");
            refreshBlocks();
        });
        if (!maps.isEmpty()) OdKit.get(act, "/api/trips?days=1", 15000, j -> {
            if (generation == version) drives(j, new ArrayList<>(maps));
        });
    }

    View blockView(Block b, float cell, boolean live) {
        int before = binders.size();
        try {
            Tile tile = new Tile(b, cell, live);
            tile.contents();
            return tile;
        } catch (RuntimeException e) {
            binders.subList(before, binders.size()).clear();
            View blank = new View(act);
            blank.setContentDescription(b.label);
            return blank;
        }
    }

    static final class Mask extends Drawable {
        final Path path;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Mask(Path path) { this.path = path; }
        public void draw(Canvas c) { c.drawPath(path, paint); }
        public void setAlpha(int a) { paint.setAlpha(a); }
        public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
        public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    final class Tile extends FrameLayout {
        final Block b;
        final boolean live, tiny, wide;
        final Path path;
        final Region hit = new Region();
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final LinearLayout body;
        final int w, h, color;
        final float scale, cell;
        final String name;
        boolean on;
        int ink;
        ImageView symbol;
        Rect inside;

        Tile(Block block, float cell, boolean live) {
            super(act);
            this.cell = cell;
            b = block.copy(); this.live = live;
            name = nameOf(b);
            setLayoutDirection(Tr.rtl() ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR);
            setContentDescription(name);
            color = !live && "cam".equals(b.kind) && b.corner >= 3 ? 0xFF0B0F12 : b.color == 0 ? Th.CARD : b.color;
            scale = b.size == 0 ? .8f : b.size == 2 ? 1.3f : 1;
            float gap = Math.min(dp(3), cell * .15f);
            path = outline(b, cell, gap, dp(radius(b)));
            hit.setPath(path, new Region(0, 0, (int)Math.ceil(b.w * cell), (int)Math.ceil(b.h * cell)));
            setWillNotDraw(false);
            if (live) setForeground(new RippleDrawable(ColorStateList.valueOf(Th.veil(0x38)), null, new Mask(path)));
            int[] r = Blocks.room(b);
            LayoutParams lp = box(cell, r[0], r[1], r[2], r[3]);
            int pad = dp(Math.min(r[2], r[3]) == 1 ? 4 : 8);
            if (b.corner >= 3 && b.plain()) {
                // Pictures fill the figure; everything else keeps to the room inside it.
                float round = .14f * Math.min(lp.width, lp.height);
                float[] in = b.corner >= Blocks.FIGURE ? Blocks.INSIDE[b.corner - Blocks.FIGURE] : new float[]{round / lp.width, round / lp.height, 1 - 2 * round / lp.width, 1 - 2 * round / lp.height};
                inside = new Rect((int) (in[0] * lp.width), (int) (in[1] * lp.height), (int) ((in[0] + in[2]) * lp.width), (int) ((in[1] + in[3]) * lp.height));
                if (!(live && ("cam".equals(b.kind) || "map".equals(b.kind))) && Math.min(r[2], r[3]) > 1) {
                    lp.leftMargin = inside.left; lp.topMargin = inside.top;
                    lp.width = inside.width(); lp.height = inside.height();
                    pad = 0;
                }
            }
            // Too small for a name; a reading in a small figure still shows its number.
            tiny = r[2] == 1 && r[3] == 1 || !isReading() && Math.min(lp.width, lp.height) < cell * 1.1f && Math.max(lp.width, lp.height) < cell * 1.6f;
            wide = lp.width >= 1.9f * lp.height;
            body = OdKit.col(act);
            body.setGravity(Gravity.CENTER);
            body.setPadding(pad, pad, pad, pad);
            w = Math.max(1, lp.width - 2 * pad); h = Math.max(1, lp.height - 2 * pad);
            addView(body, lp);
            state(false);
        }

        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            if (!live || e.getActionMasked() == MotionEvent.ACTION_DOWN && !hit.contains((int)e.getX(), (int)e.getY())) return false;
            return super.dispatchTouchEvent(e);
        }

        @Override protected void dispatchDraw(Canvas c) {
            int save = c.save();
            c.clipPath(path);
            try { super.dispatchDraw(c); } finally { c.restoreToCount(save); }
        }

        int activeColor() { return b.color == 0 ? Th.ACCENT : color; }

        void state(boolean active) {
            on = active;
            int bg = b.fill == 0 ? color : activeColor();
            ink = b.fill != 0 && !on ? Th.TEXT : Th.contrast(bg, Color.WHITE) > Th.contrast(bg, 0xFF111111) ? Color.WHITE : 0xFF111111;
            if (symbol != null) symbol.setColorFilter(b.fill != 0 && !on && Th.contrast(color, Th.BG) >= 3 ? color : ink);
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            paint.setStyle(Paint.Style.FILL);
            if (b.fill == 0 || on || b.fill == 1) {
                paint.setColor(b.fill == 0 ? color : on ? activeColor() : OdKit.alpha(color, 51));
                c.drawPath(path, paint);
            }
            boolean ring = on && b.fill == 0;
            if (ring || !on && (b.fill == 1 || b.fill == 2 || b.fill == 0 && b.color == 0)) {
                int save = c.save();
                c.clipPath(path);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(ring || b.fill == 2 ? 4 : 2));
                paint.setColor(ring ? ink : b.color == 0 ? Th.veil(0x18) : b.fill == 1 ? OdKit.alpha(color, 140) : color);
                c.drawPath(path, paint);
                c.restoreToCount(save);
            }
        }

        void bind(Runnable fn) { if (live) binders.add(fn); fn.run(); }
        void click(Runnable fn) {
            if (!live) return;
            setFocusable(true);
            setOnClickListener(v -> fn.run());
            body.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }

        TextView line(LinearLayout parent, float px, float weight) {
            TextView t = new Fit(px * scale);
            t.setTextColor(ink);
            parent.addView(t, parent.getOrientation() == LinearLayout.HORIZONTAL ?
                new LinearLayout.LayoutParams(0, -1, weight) : new LinearLayout.LayoutParams(-1, 0, weight));
            return t;
        }

        void glyph(String icon) {
            symbol = new ImageView(act);
            int res = act.getResources().getIdentifier(icon, "drawable", act.getPackageName());
            symbol.setImageResource(res == 0 ? android.R.drawable.ic_btn_speak_now : res);
            int side = (int)Math.min(Math.min(w, h), Math.min(w, h) * (tiny || b.hideLabel ? .72 : wide ? .64 : .42) * scale);
            body.addView(symbol, new LinearLayout.LayoutParams(side, side));
            state(on);
        }

        void contents() {
            Kind k = kind(b.kind);
            Act a = "btn".equals(b.kind) ? action(b) : null;
            if (k == null || "btn".equals(b.kind) && a == null) {
                if (!b.hideLabel) line(body, h * .5f, 1).setText(b.label);
                return;
            }
            switch (b.kind) {
                case "soc": case "ring": case "range": case "bar": click(() -> runAction("battery")); break;
                case "today": click(() -> runAction("trips")); today |= live; break;
                case "map": click(() -> runAction("findcar")); break;
                case "charge": click(() -> runAction("charging")); break;
                case "status": click(MyHome.this::refresh); break;
                case "panel": return;
            }
            if (!tiny && !b.hideLabel && !b.label.isEmpty() && java.util.Arrays.asList("car", "cam", "map", "ring", "bar", "tyres", "windows", "status").contains(b.kind)) {
                TextView caption = new Fit(Math.min(h * .2f, dp(18)) * scale);
                caption.setText(name);
                caption.setTextColor(ink);
                body.addView(caption, -1, Math.min(h / 4, dp(24)));
            }
            if (a != null || "seat".equals(b.kind)) { button(a); return; }
            if (tiny && !"talk".equals(b.kind)) {
                glyph(k.icon);
                if ("temp".equals(b.kind) || "fan".equals(b.kind)) click(() -> Od4.climate(act));
                if ("windows".equals(b.kind)) click(() -> act.selectTab(1));
                if ("cam".equals(b.kind)) click(() -> act.openLive(index(b, 4)));
                if (isReading()) bind(() -> describe(reading()));
                return;
            }
            switch (b.kind) {
                case "temp": case "fan": adjust("temp".equals(b.kind)); break;
                case "windows": windows(); break;
                case "talk": talk(); break;
                case "car":
                    ImageView image = car(0);
                    body.addView(live ? new VehicleStage(image) : image, new LinearLayout.LayoutParams(-1, -1));
                    if (live) bind(() -> { if (snap != null) VehicleStage.bind(image, snap, null); });
                    break;
                case "map":
                    if (live) {
                        OdMap map = new OdMap(act);
                        body.setPadding(0, 0, 0, 0);
                        body.addView(map, -1, -1);
                        maps.add(map);
                        bind(() -> { if (snap != null && snap.getLat() != null && snap.getLng() != null) map.car(snap.getLat(), snap.getLng()); });
                    } else { glyph(k.icon); if (!b.hideLabel && b.label.isEmpty()) line(body, h * .2f, 1).setText(name); }
                    break;
                case "cam":
                    body.setPadding(0, 0, 0, 0);
                    if (live) body.addView(new HomeCam(act, index(b, 4)).keepIn(inside, b.w * cell, b.h * cell), -1, -1);
                    else {
                        if (inside == null) body.setBackgroundColor(0xFF0B0F12);
                        if (body.getChildCount() > 0) ((TextView)body.getChildAt(0)).setTextColor(Color.WHITE);
                        glyph(k.icon);
                        symbol.setColorFilter(Color.WHITE);
                        if (!b.hideLabel && b.label.isEmpty()) { TextView t = line(body, h * .15f, 1); t.setTextColor(Color.WHITE); t.setText(name); }
                    }
                    break;
                case "text": if (!b.hideLabel) line(body, h * .65f, 1).setText(name); break;
                case "tyres": pressures(); break;
                case "ring": ring(); break;
                case "bar": batteryBar(); break;
                case "status": sentence(); break;
                default:
                    TextView value = line(body, h * .5f, 2);
                    if (!b.hideLabel) line(body, h * .22f, 1).setText(name);
                    bind(() -> { value.setText(reading()); describe(reading()); });
            }
        }

        void describe(String value) { setContentDescription(name + (value.isEmpty() ? "" : ", " + value)); }

        void button(Act a) {
            boolean seat = a == null;
            String id = seat ? "seat" : a.id;
            int i = index(b, 3);
            boolean preset = id.startsWith("cool");
            boolean climate = preset || id.equals("climate");
            if (wide) body.setOrientation(LinearLayout.HORIZONTAL);
            glyph(seat ? i % 2 == 0 ? "ic_temp" : "wa_vent" : a.icon);
            LinearLayout words = OdKit.col(act);
            if (!tiny) body.addView(words, wide ? new LinearLayout.LayoutParams(0, (int)(h * .7f), 1) : new LinearLayout.LayoutParams(-1, (int)Math.min(h * .55f, w * .62f)));
            float size = Math.min(w, h);
            TextView label = line(words, size * .21f, 1.25f), status = line(words, size * .18f, 1);
            click(() -> { if (seat) OdCmd.seat(act, snap, i); else runAction(id); });
            if (live && (seat || climate || command(id)))
                setOnLongClickListener(v -> { if (climate) Od4.climate(act); else act.selectTab(1); return true; });
            bind(() -> {
                String title = name, word = "";
                boolean active = false;
                if (preset) {
                    int n = indexOfPreset(a);
                    if (b.label.isEmpty()) title = ClimatePresets.name(act, n);
                    word = Units.tempU(ClimatePresets.temp(act, n));
                } else if (seat) {
                    int level = OdCmd.level(snap, i);
                    active = level > 0;
                    word = level < 0 ? "–" : Tr.ts(level == 0 ? "Off" : level == 1 ? "Low" : "High");
                } else if ("power".equals(id) && b.label.isEmpty()) title = OdCmd.powerName(act, snap);
                if (snap != null) switch (id) {
                    case "doors": active = snap.getLockOverall() != 1; word = Tr.ts(active ? "Unlocked" : "Locked"); break;
                    case "windows": active = windowsOpen(snap); word = Tr.ts(active ? "Open" : "Closed"); break;
                    case "climate": active = snap.getAcOn(); word = Tr.ts(active ? "On" : "Off"); break;
                    case "power": active = OdCmd.started(act, snap); word = Tr.ts(active ? "On" : "Off"); break;
                    case "sentry": active = snap.getSentryEnabled(); word = Tr.ts(active ? "On" : "Off"); break;
                }
                state(active);
                label.setVisibility(b.hideLabel ? GONE : VISIBLE);
                label.setText(title); label.setTextColor(ink);
                status.setVisibility(word.isEmpty() ? GONE : VISIBLE);
                status.setText(word); status.setTextColor(ink);
                setContentDescription(title + (word.isEmpty() ? "" : ", " + word));
                setSelected(active);
            });
        }

        void adjust(boolean temp) {
            boolean horizontal = w >= h;
            LinearLayout row = horizontal ? OdKit.row(act) : OdKit.col(act);
            boolean above = h >= dp(64), inline = !b.hideLabel && !above && w >= dp(200);
            if (!b.hideLabel && above && horizontal) line(body, h * .23f, 1).setText(name);
            body.addView(row, new LinearLayout.LayoutParams(-1, 0, 3));
            TextView minus = line(row, Math.min(w, h) * .48f, 1);
            TextView value = line(row, Math.min(w, h) * .4f, 1.55f);
            TextView plus = line(row, Math.min(w, h) * .48f, 1);
            int space = horizontal ? w : h;
            if (space >= dp(120)) {
                int edge = Math.max(dp(44), space / 4);
                for (TextView step : new TextView[]{minus, plus}) {
                    LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams)step.getLayoutParams();
                    lp.weight = 0;
                    if (horizontal) lp.width = edge; else lp.height = edge;
                }
            }
            bind(() -> {
                Integer n = live ? fanLevel : snap == null ? null : snap.getFanLevel();
                String s = temp ? Units.tempU(new Prefs(act).getClimateTemp()) : n == null ? "–" : n.toString();
                value.setText(inline ? name + "  " + s : s); value.setContentDescription(name + ", " + s);
            });
            for (int by : new int[]{-1, 1}) {
                TextView t = by < 0 ? minus : plus;
                t.setText(by < 0 ? "−" : "+");
                t.setContentDescription(temp ? Tr.ts(by < 0 ? "Cooler" : "Warmer") : name + " " + Tr.ts(by < 0 ? "Decrease" : "Increase"));
                if (!live) continue;
                t.setOnLongClickListener(v -> { Od4.climate(act); return true; });
                t.setOnClickListener(v -> {
                    v.performHapticFeedback(1);
                    if (temp) {
                        int n = StyleHome.stepTemp(act, by);
                        if (snap != null && snap.getAcOn()) OdCmd.send(act, Tr.ts("Climate") + " " + Units.temp(n), x -> x.climateTemp(n));
                    } else {
                        int n = fanLevel = Blocks.clamp((fanLevel == null ? 0 : fanLevel) + by, 1, 7);
                        OdCmd.send(act, Tr.ts("Fan speed"), x -> x.climateFan(n));
                    }
                    refreshBlocks();
                });
            }
        }

        void windows() {
            for (int area = 1; area <= 2; area++) {
                int side = area;
                String label = Tr.ts(side == 1 ? "Front left window" : "Front right window");
                LinearLayout row = OdKit.row(act);
                body.addView(row, new LinearLayout.LayoutParams(-1, 0, 1));
                TextView t = line(row, h * .14f, 1);
                SeekBar slider = new SeekBar(act);
                slider.setMax(100);
                slider.setContentDescription(label);
                slider.setProgressTintList(ColorStateList.valueOf(ink));
                slider.setThumbTintList(ColorStateList.valueOf(ink));
                row.addView(slider, new LinearLayout.LayoutParams(0, -1, 1.4f));
                slider.setEnabled(live);
                bind(() -> {
                    Map<?, ?> m = snap == null ? null : snap.getWindowsPercent();
                    Object raw = m == null ? null : m.get(side == 1 ? "lf" : "rf");
                    if (slider.isPressed()) return;
                    if (raw instanceof Number) slider.setProgress(((Number)raw).intValue());
                    t.setText(label + " · " + (raw instanceof Number ? slider.getProgress() + "%" : "–"));
                });
                if (live) slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                    boolean dragging;
                    public void onStartTrackingTouch(SeekBar v) { dragging = true; }
                    public void onStopTrackingTouch(SeekBar v) { dragging = false; send(v.getProgress()); }
                    public void onProgressChanged(SeekBar v, int p, boolean user) {
                        if (user) { t.setText(label + " · " + p + "%"); if (!dragging) send(p); }
                    }
                    void send(int p) { OdCmd.send(act, label, x -> x.windowPercent(side, p)); }
                });
            }
        }

        void talk() {
            if (!live) { if (tiny || b.hideLabel) glyph("ic_mic"); else line(body, h * .5f, 1).setText(name); return; }
            TalkButton t = new TalkButton(act, null).ink(ink);
            t.setPadding(0, 0, 0, 0);
            t.setContentDescription(name);
            t.setSingleLine();
            t.setAutoSizeTextTypeUniformWithConfiguration(9, Math.max(10, (int)(h * .55f * scale / getResources().getDisplayMetrics().scaledDensity)), 1, TypedValue.COMPLEX_UNIT_SP);
            if (tiny || b.hideLabel) {
                glyph("ic_mic");
                body.removeView(symbol);
                FrameLayout stack = new FrameLayout(act);
                body.addView(stack, -1, -1);
                stack.addView(symbol, new LayoutParams(w, h, Gravity.CENTER));
                stack.addView(t, -1, -1);
                t.setText("");
            } else {
                t.setText(name);
                body.addView(t, -1, -1);
            }
            t.setFocusable(true);
            // TalkBack can start with a long click and stop with a click.
            t.setOnLongClickListener(v -> {
                long time = android.os.SystemClock.uptimeMillis();
                MotionEvent down = MotionEvent.obtain(time, time, MotionEvent.ACTION_DOWN, 0, 0, 0);
                t.onTouchEvent(down); down.recycle();
                return true;
            });
            t.setOnClickListener(v -> t.stop());
        }

        boolean isReading() { return "Readings".equals(kind(b.kind).group); }
        String percent() { return snap == null || snap.getSoc() == null ? "–" : OdKit.fmt0(snap.getSoc()) + "%"; }
        String range() { return snap == null || snap.getRangeKm() == null ? "–" : Units.range(snap) + " " + Units.distUnit(snap); }
        String kw() { return OdKit.fmt1(Math.abs(snap.getChargingKw())) + " kW"; }
        String reading() {
            if ("today".equals(b.kind)) return summary;
            if (snap == null) return "–";
            switch (b.kind) {
                case "range": return range();
                case "soc": case "ring": return percent();
                case "bar": return range() + " · " + percent();
                case "inside": return snap.getInsideTempC() == null ? "–" : Units.tempU(snap.getInsideTempC());
                case "charge": return snap.getCharging() ? kw() : Tr.ts("Not charging");
                default: return "";
            }
        }

        void ring() {
            FrameLayout f = new FrameLayout(act);
            body.addView(f, -1, -1);
            OdKit.Ring ring = new OdKit.Ring(act);
            if (Math.min(w, h) >= dp(44)) f.addView(ring, -1, -1);
            TextView pct = new Fit(Math.min(w, h) * .26f * scale);
            pct.setTextColor(ink);
            f.addView(pct, new LayoutParams((int)(w * .72f), (int)(h * .52f), Gravity.CENTER));
            bind(() -> {
                ring.set(snap == null || snap.getSoc() == null ? 0 : snap.getSoc().floatValue() / 100, "");
                pct.setText((snap != null && snap.getCharging() ? "⚡" : "") + percent());
                describe(percent() + (snap != null && snap.getCharging() ? ", " + Tr.ts("Charging") : ""));
            });
        }

        void batteryBar() {
            body.setPadding(dp(14), dp(6), dp(14), dp(12));
            LinearLayout row = OdKit.row(act);
            body.addView(row, new LinearLayout.LayoutParams(-1, 0, 1));
            TextView distance = line(row, h * .54f, 1), battery = line(row, h * .32f, 1);
            OdKit.Rev rev = new OdKit.Rev(act, 0);
            if (b.color != 0) { rev.color = ink; rev.track = OdKit.alpha(ink, 50); }
            body.addView(rev, -1, dp(8));
            Fuel fuel = new Fuel(act);
            for (int i = 0; i < fuel.getChildCount(); i++) if (fuel.getChildAt(i) instanceof TextView) ((TextView)fuel.getChildAt(i)).setTextColor(ink);
            body.addView(fuel, -1, -2);
            bind(() -> {
                distance.setText(range());
                battery.setText(percent() + (snap != null && snap.getCharging() ? " · " + kw() : ""));
                rev.set(snap == null || snap.getSoc() == null ? 0 : snap.getSoc().floatValue() / 100);
                if (snap != null) fuel.update(snap);
                describe(range() + ", " + battery.getText() + (fuel.getVisibility() == VISIBLE ? ", " + Tr.ts("Fuel") + " " + fuel.value.getText() : ""));
            });
        }

        void sentence() {
            TextView first = line(body, h * .3f, 1), second = line(body, h * .3f, 1), third = line(body, h * .28f, 1);
            bind(() -> {
                if (snap == null) { first.setText("–"); second.setVisibility(GONE); third.setVisibility(GONE); return; }
                first.setText(Tr.ts(snap.getLockOverall() == 1 ? "Locked" : "Unlocked") + ", " + Tr.ts(windowsOpen(snap) ? "a window is open" : "windows closed") + ".");
                second.setVisibility(VISIBLE);
                second.setText((snap.getSoc() == null ? "" : percent() + ", ") + range() + (snap.getInsideTempC() == null ? "." : ", " + Units.tempU(snap.getInsideTempC()) + " " + Tr.ts("inside") + "."));
                third.setVisibility(snap.getCharging() ? VISIBLE : GONE);
                third.setText(snap.getCharging() ? Tr.ts("Charging") + " · " + kw() + "." : "");
                describe(first.getText() + " " + second.getText() + " " + third.getText());
            });
        }

        void pressures() {
            TextView[] values = new TextView[4];
            for (int j = 0; j < 2; j++) {
                LinearLayout row = OdKit.row(act);
                row.setLayoutDirection(LAYOUT_DIRECTION_LTR);
                body.addView(row, new LinearLayout.LayoutParams(-1, 0, 1));
                for (int i = 0; i < 2; i++) values[j * 2 + i] = line(row, h * .25f, 1);
            }
            TextView unit = line(body, h * .16f, .7f);
            bind(() -> {
                unit.setText(Units.pUnit());
                for (int i = 0; i < 4; i++) {
                    String s = snap == null ? "–" : pressure(snap, i);
                    values[i].setText(s);
                    values[i].setContentDescription(Tr.ts(CORNERS[i]) + " " + s + " " + Units.pUnit());
                }
            });
        }
    }

    final class Fit extends TextView {
        final float wanted;
        boolean fits;
        Fit(float px) {
            super(act);
            wanted = px;
            setSingleLine();
            setGravity(Gravity.CENTER);
            setIncludeFontPadding(false);
            setTypeface(OdKit.font(false));
            setLayoutDirection(Tr.rtl() ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR);
        }
        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
            float min = 9 * getResources().getDisplayMetrics().scaledDensity;
            float size = Math.max(min, wanted);
            Paint p = new Paint(getPaint());
            p.setTextSize(size);
            String s = getText().toString();
            float ratio = Math.min(w / Math.max(1f, p.measureText(s)), h / (p.descent() - p.ascent()));
            setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(min, Math.min(size, size * ratio * .94f)));
            super.onMeasure(ws, hs);
            fits = getLayout() != null && getLayout().getLineWidth(0) <= w && getLayout().getHeight() <= h;
        }
        @Override protected void onDraw(Canvas c) { if (fits) super.onDraw(c); }
    }

    static boolean command(String id) {
        switch (id) {
            case "doors": case "lock": case "unlock": case "power": case "windows": case "vent":
            case "closewin": case "trunk": case "find": case "flash": case "sentry": return true;
            default: return false;
        }
    }

    void runAction(String id) {
        switch (id) {
            case "doors": press(LOCK); break;
            case "lock": OdCmd.lock(act); break;
            case "unlock": OdCmd.unlock(act); break;
            case "climate": press(CLIMATE); break;
            case "cool0": case "cool1": case "cool2":
                int n = ClimatePresets.temp(act, indexOfPreset(act(id)));
                new Prefs(act).setClimateTemp(n);
                refreshBlocks();
                OdCmd.send(act, Tr.ts("Climate") + " " + Units.temp(n), x -> x.climateOn(n));
                break;
            case "power": press(POWER); break;
            case "windows": press(WINDOWS); break;
            case "vent": OdCmd.vent(act); break;
            case "closewin": OdCmd.closeWindows(act); break;
            case "trunk": press(BOOT); break;
            case "find": press(FIND); break;
            case "flash": OdCmd.send(act, Tr.ts("Flash lights"), x -> x.flash()); break;
            case "sentry":
                boolean on = snap != null && snap.getSentryEnabled();
                OdCmd.send(act, Tr.ts(on ? "Disarm sentry" : "Arm sentry"), x -> OdCmd.sentry(x, on));
                break;
            case "aerial": act.openLive(Aerial.MODE); break;
            case "trips": act.selectTab(2); break;
            case "sentrypage": act.selectTab(3); break;
            case "controls": act.selectTab(1); break;
            case "recordings": act.push(new ClipsPage(act, false)); break;
            case "charging": act.push(new ChargingPage(act)); break;
            case "battery": act.push(MorePageKt.BatteryPage(act)); break;
            case "notifications": act.push(MorePageKt.NotificationsPage(act)); break;
            case "climatepage": Od4.climate(act); break;
            case "findcar": act.push(new FindCarPage(act)); break;
            case "theme": act.push(new ThemePage(act)); break;
            case "settings": act.push(new AppSettingsPage(act)); break;
            case "proximity": act.push(new ProximityPage(act)); break;
            default: if (id.startsWith("live")) act.openLive(id.charAt(4) - '0');
        }
    }
}
