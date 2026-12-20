package com.overdrive.remote.alive;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.VehicleProfile;
import com.overdrive.remote.ux.Page;

/**
 * Home styles: the layout of the Home tab, separate from the colour theme.
 * 0 Classic (the 1.2.1-style dashboard), 1 Hero (big status, car on a glowing ring),
 * 2 Cards, 3–5 Tesla through Sport, 6–15 Gauge through Story, 16–20 Watch through Map,
 * 21 Studio, 22 Cabin, 23 Pulse, 24 Glow, 25 Dock.
 */
public final class Sty {
    private Sty() {}

    public static final int CLASSIC = 0, HERO = 1, CARDS = 2, TESLA = 3, BYD = 4, SPORT = 5,
        GAUGE = 6, ZEN = 7, BLUEPRINT = 8, TERMINAL = 9, BENTO = 10, GLANCE = 11, FOB = 12, RINGS = 13, HUD = 14, STORY = 15,
        SENTINEL = 16, PITWALL = 17, THUMB = 18, DAYLIGHT = 19, ROUTE = 20,
        STUDIO = 21, CABIN = 22, PULSE = 23, GLOW = 24, DOCK = 25;
    public static final String[] NAMES = {"Classic", "Hero", "Cards", "Tesla", "BYD", "Sport",
        "Gauge", "Zen", "Blueprint", "Terminal", "Bento", "Glance", "Key fob", "Rings", "HUD", "Story",
        "Watch", "Command centre", "One hand", "Daylight", "Map",
        "Studio", "Cabin", "Pulse", "Glow", "Dock"};
    public static final String[] DESCS = {
        "Range and battery up top, the car, and a grid of actions",
        "Big status, your car on a glowing ring, battery and round controls",
        "Range first, alerts, quick-control tiles, A/C and seat cards",
        "Minimal: battery and range, the car, three buttons and a list",
        "Big range, the car on a lit disc, four buttons, A/C and states",
        "Hello, your car with a reflection, stats and a glowing climate button",
        "A big instrument dial for the battery, the car and pill buttons",
        "Just the essentials: a giant battery number and slide to lock",
        "A top-down drawing: windows, tyre pressures and a lock in the middle",
        "A command-line readout with a phosphor car and bracket buttons",
        "A grid of tiles: range, battery, lock, climate, location and more",
        "Swipe through cards for battery, climate, security and location",
        "Your phone becomes the car key: big lock, unlock, trunk and horn",
        "Battery, comfort and tyres as three activity rings",
        "Sci-fi heads-up display with readouts in each corner",
        "Your car's status written as a short story, with quick actions",
        "How long it has been parked, who came near, and the tyres",
        "Range, tyres, temperature and four big controls",
        "One sentence up top, all the controls where your thumb is",
        "Light and plain for bright sun, with today's driving",
        "Today's drives and your car on a full-screen map",
        "Large car with climate, windows and location cards",
        "Seat controls and tyre pressures from above",
        "Glowing car with a charging scan",
        "Map, charge level and weekly driving",
        "Slide to unlock and see today's route",
    };

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_style", Context.MODE_PRIVATE); }

    public static int get(Context c) {
        int s = sp(c).getInt("style", CLASSIC);
        return s < 0 || s >= NAMES.length ? CLASSIC : s;
    }

    public static void set(Context c, int s) { sp(c).edit().putInt("style", s).apply(); }

    /** The Home tab's page, in the chosen style (patched into MainActivity.rootFor). */
    public static Page home(MainActivity m) {
        try {
            int s = get(m);
            if (s >= STUDIO) return new OdShow(m, s);
            if (s >= SENTINEL && s < NAMES.length) return new OdLook(m, s);
            if (s >= HERO && s < NAMES.length) return new StyleHome(m, s);
        } catch (Throwable ignored) {}
        return new Dash1(m);
    }

    /** A full-size view of a style for the style picker. */
    static View previewView(MainActivity m, int s) { return s >= SENTINEL ? OdLook.forPreview(m, s).build() : StyleHome.forPreview(m, s).build(); }

    /** A small schematic of a style, drawn in the current theme's colours with the car picture. */
    public static final class Prev extends View {
        final int style;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        final Path clip = new Path();
        Bitmap car;

        public Prev(Context c, int style) {
            super(c);
            this.style = style;
            try { car = VehicleProfile.INSTANCE.image(c); } catch (Throwable ignored) {}
        }

        void rr(Canvas c, float l, float t, float rgt, float b, float rad, int color) {
            p.setStyle(Paint.Style.FILL); p.setShader(null); p.setColor(color);
            r.set(l, t, rgt, b); c.drawRoundRect(r, rad, rad, p);
        }

        void carAt(Canvas c, float cx, float cy, float w) {
            if (car == null) { rr(c, cx - w / 2, cy - w * 0.22f, cx + w / 2, cy + w * 0.2f, w * 0.1f, Th.veil(0x40)); return; }
            float h = w * car.getHeight() / car.getWidth();
            r.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
            p.setShader(null); p.setAlpha(255);
            c.drawBitmap(car, null, r, p);
        }

        void showPrev(Canvas c, float w, float h, float pad, float d, int card, int acc) {
            float mid = w/2, g = 3*d, end = h-pad;
            float top = h*(style == CABIN ? .62f : style == DOCK ? .48f : .36f);
            if (style == CABIN) {
                OdKit.carTop(c, p, mid, top/2, Math.min(w*.65f, top*.52f), top-2*g, Th.MUTED);
                p.setColor(acc);
                for (int i = -1; i <= 1; i++) c.drawCircle(mid+i*top*.09f, top*(i == 0 ? .6f : .46f), g*1.4f, p);
            } else {
                if (style == PULSE || style == GLOW) rr(c, pad, top*.25f, w-pad, top*.93f, top/3, OdKit.alpha(acc, 48));
                carAt(c, mid, top*.55f, Math.min(w-2*pad, top*1.4f));
            }
            float step = (end-top)/3;
            int cols = style == DOCK ? 3 : 2;
            float unit = (w-2*pad+g)/cols;
            for (int j = 0; j < 3; j++) {
                boolean wide = j == 2 || style == CABIN && j == 1 || style == GLOW && j == 0;
                for (int i = 0; i < (wide ? 1 : cols); i++) {
                    float x = pad+i*unit, y = top+j*step;
                    boolean map = style == GLOW && j == 0 || style == DOCK && j == 1 && i == 1 || style == PULSE && j == 0 && i == 1;
                    float right = wide || map ? w-pad : x+unit-g;
                    rr(c, x, y, right, y+step-g, 2*g, card);
                    if (map) {
                        p.setColor(acc);
                        c.drawCircle((x+right)/2, y+step*.45f, g, p);
                        break;
                    }
                    if (style == DOCK && j == 0 && i == 0 || style == PULSE && j == 0)
                        rr(c, x+g*2, y+g, x+g*4, y+step-2*g, g, acc);
                    else if (j == 2 && style == STUDIO) {
                        for (int k = 0; k < 10; k++) rr(c, x+g+k*unit/12, y+step*.3f, x+g+(k+.8f)*unit/12, y+step*.65f, d, k < 7 ? acc : Th.MUTED);
                    } else {
                        rr(c, x+g, y+step*.22f, (x+right)/2, y+step*.3f, d, Th.SUB);
                        rr(c, x+g, y+step*.5f, right-g, y+step*.7f, g, i == 0 ? acc : Th.MUTED);
                    }
                }
            }
        }

        /** Schematics of the 4.0 looks. */
        void odPrev(Canvas c, float w, float h, float d, float pad, int text, int muted, int acc, int card) {
            if (style == DAYLIGHT) { rr(c, 0, 0, w, h, 0, 0xFFF1F5F8); text = 0xFF0F1B2A; muted = 0xFF8796A6; card = 0xFFFFFFFF; }
            float iw = w - 2 * pad, g = 4 * d;
            if (style == SENTINEL) {
                rr(c, pad, pad, w * 0.4f, pad + 4 * d, 2 * d, muted);
                rr(c, pad, pad + 8 * d, w * 0.6f, pad + 22 * d, 3 * d, text);
                float cx = w / 2, cy = h * 0.46f;
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(muted);
                for (int i = 1; i <= 3; i++) c.drawCircle(cx, cy, i * w * 0.13f, p);
                rr(c, cx - 5 * d, cy - 11 * d, cx + 5 * d, cy + 11 * d, 4 * d, text);
                p.setColor(Th.AMBER); c.drawCircle(cx - w * 0.24f, cy - 4 * d, 3.5f * d, p);
                p.setColor(acc); c.drawCircle(cx + w * 0.18f, cy + w * 0.2f, 3.5f * d, p);
                rr(c, pad, h * 0.74f, w - pad, h - pad, 7 * d, card);
            } else if (style == PITWALL) {
                for (int k = 0; k < 4; k++) for (int i = 0; i < 2; i++) {
                    float x = pad + i * (iw + g) / 2, y = pad + k * (h - 2 * pad + g) / 4;
                    rr(c, x, y, x + (iw - g) / 2, y + (h - 2 * pad - 3 * g) / 4, 7 * d, k == 2 && i == 1 ? acc : card);
                    rr(c, x + 6 * d, y + 7 * d, x + 24 * d, y + 13 * d, 2 * d, text);
                }
            } else if (style == THUMB) {
                rr(c, pad, pad, w * 0.82f, pad + 7 * d, 2 * d, text);
                rr(c, pad, pad + 11 * d, w * 0.6f, pad + 18 * d, 2 * d, text);
                rr(c, pad, pad + 25 * d, w - pad, pad + 29 * d, 2 * d, acc);
                carAt(c, w / 2, h * 0.42f, w * 0.7f);
                rr(c, pad, h * 0.64f, w - pad, h - pad, 9 * d, card);
                for (int i = 0; i < 5; i++) { p.setColor(i == 1 ? acc : muted); c.drawCircle(pad + iw * (i + 0.5f) / 5, h * 0.64f + 13 * d, 5 * d, p); }
                rr(c, pad + 8 * d, h * 0.87f, w - pad - 8 * d, h * 0.87f + 4 * d, 2 * d, muted);
            } else if (style == DAYLIGHT) {
                rr(c, pad, pad, w - pad, h * 0.54f, 9 * d, card);
                rr(c, pad + 7 * d, pad + 7 * d, w * 0.6f, pad + 21 * d, 3 * d, text);
                carAt(c, w / 2, h * 0.38f, w * 0.62f);
                for (int i = 0; i < 5; i++) { p.setColor(i == 0 ? 0xFF0B6E7F : card); c.drawCircle(pad + iw * (i + 0.5f) / 5, h * 0.65f, 6 * d, p); }
                rr(c, pad, h * 0.76f, w - pad, h - pad, 8 * d, card);
            } else {
                rr(c, 0, 0, w, h, 0, Th.light() ? 0xFFE3E8EC : 0xFF0C171C);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4 * d); p.setColor(Th.veil(0x18));
                c.drawLine(0, h * 0.3f, w, h * 0.36f, p); c.drawLine(w * 0.3f, 0, w * 0.42f, h, p);
                Path q = new Path(); q.moveTo(w * 0.2f, h * 0.55f); q.lineTo(w * 0.35f, h * 0.45f); q.lineTo(w * 0.5f, h * 0.42f); q.lineTo(w * 0.62f, h * 0.24f); q.lineTo(w * 0.76f, h * 0.2f);
                p.setStrokeWidth(2.5f * d); p.setColor(acc); c.drawPath(q, p);
                rr(c, pad, h * 0.66f, w - pad, h - pad, 9 * d, (Th.BG & 0x00FFFFFF) | 0xF0000000);
                rr(c, pad + 8 * d, h * 0.66f + 8 * d, w * 0.5f, h * 0.66f + 20 * d, 3 * d, text);
                rr(c, pad + 8 * d, h * 0.66f + 26 * d, w - pad - 8 * d, h * 0.66f + 30 * d, 2 * d, acc);
            }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            if (w <= 0 || h <= 0) return;
            clip.reset(); clip.addRoundRect(new RectF(0, 0, w, h), 14 * d, 14 * d, Path.Direction.CW);
            c.save(); c.clipPath(clip);
            try { Bg.paintTheme(c, w, h, Th.current, d * 0.5f, 0, true, true); } catch (Throwable e) { c.drawColor(Th.BG); }
            float pad = 10 * d;
            int text = Th.TEXT, muted = Th.veil(0x66), acc = Th.ACCENT, card = Th.light() ? 0xF2FFFFFF : Th.veil(0x16);
            if (style >= STUDIO) {
                showPrev(c, w, h, pad, d, card, acc);
            } else if (style >= SENTINEL) {
                odPrev(c, w, h, d, pad, text, muted, acc, card);
            } else if (style >= GAUGE) {
                StyleX.prev(this, c, style, w, h, d);
            } else if (style == HERO) {
                rr(c, pad, pad, w * 0.62f, pad + 11 * d, 3 * d, text);
                rr(c, pad, pad + 16 * d, w * 0.42f, pad + 23 * d, 4 * d, muted);
                float cy = h * 0.36f;
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f * d); p.setColor(acc);
                r.set(w * 0.12f, cy + 10 * d, w * 0.88f, cy + 24 * d); c.drawOval(r, p);
                carAt(c, w / 2, cy + 4 * d, w * 0.72f);
                p.setStyle(Paint.Style.FILL); p.setColor((Th.BG & 0x00FFFFFF) | 0xCC000000); c.drawCircle(w / 2, cy, 7 * d, p);
                p.setColor(acc); c.drawCircle(w / 2, cy, 3 * d, p);
                float by = h * 0.56f;
                rr(c, pad, by, w - pad, by + h * 0.17f, 8 * d, card);
                rr(c, pad + 7 * d, by + 7 * d, pad + 30 * d, by + 15 * d, 2 * d, text);
                rr(c, w - pad - 34 * d, by + 7 * d, w - pad - 7 * d, by + 15 * d, 2 * d, text);
                rr(c, pad + 7 * d, by + h * 0.17f - 12 * d, w - pad - 7 * d, by + h * 0.17f - 7 * d, 3 * d, Th.veil(0x22));
                rr(c, pad + 7 * d, by + h * 0.17f - 12 * d, pad + 7 * d + (w - 2 * pad - 14 * d) * 0.72f, by + h * 0.17f - 7 * d, 3 * d, acc);
                float cyy = h * 0.82f;
                for (int i = 0; i < 5; i++) {
                    float x = pad + 8 * d + i * (w - 2 * pad - 16 * d) / 4f;
                    p.setColor(i == 0 ? ((acc & 0x00FFFFFF) | 0x44000000) : Th.veil(0x18)); c.drawCircle(x, cyy, 8 * d, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(i == 0 ? acc : Th.veil(0x40)); c.drawCircle(x, cyy, 8 * d, p);
                    p.setStyle(Paint.Style.FILL);
                }
            } else if (style == CARDS) {
                rr(c, pad, pad, pad + 34 * d, pad + 15 * d, 3 * d, text);
                rr(c, pad + 38 * d, pad + 8 * d, pad + 52 * d, pad + 15 * d, 2 * d, muted);
                rr(c, pad, pad + 20 * d, pad + 30 * d, pad + 24 * d, 2 * d, Th.veil(0x22));
                rr(c, pad, pad + 20 * d, pad + 22 * d, pad + 24 * d, 2 * d, acc);
                carAt(c, w / 2, h * 0.33f, w * 0.66f);
                rr(c, pad, h * 0.47f, w - pad, h * 0.53f, 5 * d, card);
                float qy = h * 0.57f;
                rr(c, pad, qy, w - pad, qy + h * 0.16f, 8 * d, card);
                for (int i = 0; i < 4; i++) {
                    float x0 = pad + 6 * d + i * (w - 2 * pad - 12 * d) / 4f;
                    rr(c, x0 + 2 * d, qy + 6 * d, x0 + (w - 2 * pad - 12 * d) / 4f - 2 * d, qy + h * 0.16f - 6 * d, 4 * d, i == 0 ? ((acc & 0x00FFFFFF) | 0x33000000) : Th.veil(0x12));
                }
                float cy2 = h * 0.76f;
                rr(c, pad, cy2, w / 2 - 3 * d, h - pad, 8 * d, card);
                rr(c, w / 2 + 3 * d, cy2, w - pad, h - pad, 8 * d, card);
                rr(c, w / 2 - 22 * d, cy2 + 6 * d, w / 2 - 9 * d, cy2 + 13 * d, 4 * d, acc);
                rr(c, pad + 6 * d, cy2 + 18 * d, pad + 30 * d, cy2 + 27 * d, 2 * d, text);
            } else if (style == TESLA) {
                rr(c, w * 0.3f, pad + 2 * d, w * 0.4f, pad + 9 * d, 2 * d, 0xFF3DDC84);
                rr(c, w * 0.44f, pad, w * 0.7f, pad + 11 * d, 3 * d, text);
                rr(c, w * 0.4f, pad + 15 * d, w * 0.6f, pad + 19 * d, 2 * d, muted);
                carAt(c, w / 2, h * 0.3f, w * 0.7f);
                for (int i = 0; i < 3; i++) {
                    float x = w / 2 + (i - 1) * 22 * d;
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(Th.veil(0x66)); c.drawCircle(x, h * 0.46f, 7 * d, p);
                    p.setStyle(Paint.Style.FILL);
                }
                for (int i = 0; i < 5; i++) {
                    float y = h * 0.56f + i * h * 0.085f;
                    rr(c, pad + 2 * d, y, pad + 8 * d, y + 6 * d, 2 * d, muted);
                    rr(c, pad + 14 * d, y, pad + 14 * d + (w * 0.34f) * (i % 2 == 0 ? 1f : 0.7f), y + 6 * d, 2 * d, text);
                    rr(c, pad, y + h * 0.06f, w - pad, y + h * 0.06f + Math.max(1, 0.6f * d), 0, Th.veil(0x22));
                }
            } else if (style == BYD) {
                rr(c, pad, pad, pad + 40 * d, pad + 22 * d, 3 * d, text);
                rr(c, pad + 44 * d, pad + 14 * d, pad + 56 * d, pad + 20 * d, 2 * d, muted);
                p.setShader(new android.graphics.RadialGradient(w / 2, h * 0.4f, w * 0.45f, (Th.BLUE & 0x00FFFFFF) | 0x55000000, 0, android.graphics.Shader.TileMode.CLAMP));
                c.save(); c.scale(1f, 0.4f, w / 2, h * 0.4f); c.drawCircle(w / 2, h * 0.4f, w * 0.45f, p); c.restore(); p.setShader(null);
                carAt(c, w / 2, h * 0.32f, w * 0.66f);
                rr(c, w * 0.42f, h * 0.31f, w * 0.58f, h * 0.35f, 2 * d, acc);
                for (int i = 0; i < 4; i++) {
                    float x = pad + 12 * d + i * (w - 2 * pad - 24 * d) / 3f;
                    p.setColor(Th.veil(0x22)); c.drawCircle(x, h * 0.56f, 7 * d, p);
                }
                rr(c, pad, h * 0.65f, w - pad, h * 0.75f, 6 * d, card);
                rr(c, w - pad - 16 * d, h * 0.665f, w - pad - 5 * d, h * 0.735f, 3 * d, acc);
                rr(c, pad, h * 0.79f, w - pad, h - pad, 6 * d, card);
            } else if (style == SPORT) {
                rr(c, pad, pad, w * 0.68f, pad + 11 * d, 3 * d, text);
                rr(c, pad, pad + 15 * d, w * 0.4f, pad + 19 * d, 2 * d, muted);
                p.setShader(new android.graphics.RadialGradient(w / 2, h * 0.38f, w * 0.42f, (acc & 0x00FFFFFF) | 0x44000000, 0, android.graphics.Shader.TileMode.CLAMP));
                c.drawCircle(w / 2, h * 0.38f, w * 0.42f, p); p.setShader(null);
                carAt(c, w / 2, h * 0.34f, w * 0.78f);
                p.setAlpha(50); if (car != null) { c.save(); c.scale(1, -1, w / 2, h * 0.45f); carAt(c, w / 2, h * 0.34f, w * 0.78f); c.restore(); } p.setAlpha(255);
                for (int i = 0; i < 3; i++) rr(c, pad + 8 * d + i * (w - 2 * pad) / 3f, h * 0.62f, pad + 26 * d + i * (w - 2 * pad) / 3f, h * 0.66f, 2 * d, text);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(acc); p.setShadowLayer(6 * d, 0, 0, acc);
                c.drawCircle(w / 2, h * 0.83f, 15 * d, p); p.clearShadowLayer(); p.setStyle(Paint.Style.FILL);
            } else {
                rr(c, w * 0.2f, pad + 2 * d, w * 0.44f, pad + 14 * d, 3 * d, text);
                rr(c, w * 0.56f, pad + 2 * d, w * 0.8f, pad + 14 * d, 3 * d, text);
                rr(c, w * 0.3f, pad + 19 * d, w * 0.7f, pad + 23 * d, 2 * d, muted);
                p.setShader(new android.graphics.RadialGradient(w / 2, h * 0.36f, w * 0.4f, (acc & 0x00FFFFFF) | 0x55000000, 0, android.graphics.Shader.TileMode.CLAMP));
                c.drawCircle(w / 2, h * 0.36f, w * 0.4f, p); p.setShader(null);
                carAt(c, w / 2, h * 0.33f, w * 0.66f);
                float ty = h * 0.5f;
                for (int i = 0; i < 4; i++) {
                    float x0 = pad + i * (w - 2 * pad) / 4f;
                    rr(c, x0 + 2 * d, ty, x0 + (w - 2 * pad) / 4f - 2 * d, ty + h * 0.12f, 6 * d, i == 0 ? ((acc & 0x00FFFFFF) | 0x33000000) : Th.veil(0x14));
                }
                for (int row = 0; row < 3; row++) for (int i = 0; i < 3; i++) {
                    float x0 = pad + i * (w - 2 * pad) / 3f, y0 = h * 0.66f + row * h * 0.105f;
                    rr(c, x0 + 2 * d, y0, x0 + (w - 2 * pad) / 3f - 2 * d, y0 + h * 0.09f, 6 * d, Th.veil(0x12));
                }
            }
            c.restore();
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(Th.STROKE);
            r.set(0.5f * d, 0.5f * d, w - 0.5f * d, h - 0.5f * d); c.drawRoundRect(r, 14 * d, 14 * d, p);
            p.setStyle(Paint.Style.FILL);
        }
    }
}
