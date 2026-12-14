package com.overdrive.remote.alive;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * Patterned and animated backgrounds drawn behind the whole app.
 * Static patterns are rendered once into a cached bitmap; animated ones are drawn each frame
 * from the clock (no per-particle state), with modest particle counts.
 */
public final class Bg {
    private Bg() {}

    public static final int NONE = 0, STRIPES = 1, DOTS = 2, CHECKER = 3, CARBON = 4, HEX = 5, PLAID = 6, ZIGZAG = 7,
        TOPO = 8, CAMO = 9, CIRCUIT = 10, LIGHTNING = 11, FIRE = 12, WAVES = 13, RAIN = 14, SNOW = 15, LAVA = 16,
        FROST = 17, NORTHERN = 18, STARS = 19, GALAXY = 20, WARP = 21, MATRIX = 22, BUBBLES = 23, CONFETTI = 24,
        GRID = 25, PIXELS = 26, WEB = 27, HEARTS = 28, SUNRAYS = 29, LEAVES = 30;

    /** Patterns offered in the custom theme editor, in order. */
    public static final int[] ALL = {NONE, STRIPES, DOTS, CHECKER, CARBON, HEX, PLAID, ZIGZAG, TOPO, CAMO, CIRCUIT,
        LIGHTNING, FIRE, WAVES, RAIN, SNOW, LAVA, FROST, NORTHERN, STARS, GALAXY, WARP, MATRIX, BUBBLES, CONFETTI,
        GRID, PIXELS, WEB, HEARTS, SUNRAYS, LEAVES};

    public static String name(int p) {
        switch (p) {
            case STRIPES: return "Stripes"; case DOTS: return "Dots"; case CHECKER: return "Checkers";
            case CARBON: return "Carbon"; case HEX: return "Hexagons"; case PLAID: return "Plaid";
            case ZIGZAG: return "Zigzag"; case TOPO: return "Contours"; case CAMO: return "Camouflage";
            case CIRCUIT: return "Circuits"; case LIGHTNING: return "Lightning"; case FIRE: return "Fire";
            case WAVES: return "Water"; case RAIN: return "Rain"; case SNOW: return "Snow"; case LAVA: return "Lava";
            case FROST: return "Frost"; case NORTHERN: return "Aurora lights"; case STARS: return "Stars";
            case GALAXY: return "Galaxy"; case WARP: return "Warp"; case MATRIX: return "Code rain";
            case BUBBLES: return "Bubbles"; case CONFETTI: return "Confetti"; case GRID: return "Retro grid";
            case PIXELS: return "Pixels"; case WEB: return "Cobwebs"; case HEARTS: return "Hearts";
            case SUNRAYS: return "Sun rays"; case LEAVES: return "Leaves";
            default: return "None";
        }
    }

    public static boolean animated(int p) {
        return p == LIGHTNING || p == FIRE || p == WAVES || p == RAIN || p == SNOW || p == LAVA || p == NORTHERN
            || p == STARS || p == GALAXY || p == WARP || p == MATRIX || p == BUBBLES || p == CONFETTI || p == GRID
            || p == HEARTS || p == SUNRAYS || p == LEAVES;
    }

    // ------------------------------------------------------------ photo background

    public static Bitmap image;

    public static File imageFile(Context c) { return new File(c.getFilesDir(), "custom_bg.jpg"); }

    /** Loads (and, if chosen, blurs) the custom background photo. */
    public static void loadImage(Context c) {
        try {
            File f = imageFile(c);
            if (!f.exists()) { image = null; return; }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (b != null && Th.Custom.blur) b = blur(b);
            image = b;
        } catch (Throwable t) { image = null; }
    }

    static Bitmap blur(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        Bitmap s = b;
        for (int k = 0; k < 3; k++) s = Bitmap.createScaledBitmap(s, Math.max(4, s.getWidth() / 2), Math.max(4, s.getHeight() / 2), true);
        for (int k = 0; k < 2; k++) s = Bitmap.createScaledBitmap(s, s.getWidth() * 2, s.getHeight() * 2, true);
        return Bitmap.createScaledBitmap(s, w / 2, h / 2, true);
    }

    /** Draws a bitmap filling w x h (centre crop). */
    public static void drawCover(Canvas c, Bitmap b, float w, float h, Paint p) {
        float s = Math.max(w / b.getWidth(), h / b.getHeight());
        float dw = b.getWidth() * s, dh = b.getHeight() * s;
        RectF dst = new RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f);
        p.setFilterBitmap(true);
        c.drawBitmap(b, null, dst, p);
    }

    // ------------------------------------------------------------ helpers

    static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    static final Paint S = new Paint(Paint.ANTI_ALIAS_FLAG);
    static final Path PATH = new Path();
    static Typeface mono;
    /** Background colour of the theme being drawn (for cut-outs such as the moon and the sun's stripes). */
    public static int base = 0xFF000000;

    static int al(int c, float a) {
        int x = Math.max(0, Math.min(255, (int) a));
        return (c & 0x00FFFFFF) | (x << 24);
    }

    /** Stable pseudo-random 0..1 for (i, salt). */
    static float rnd(int i, int salt) {
        int h = i * 0x9E3779B1 + salt * 0x85EBCA77;
        h ^= h >>> 15; h *= 0x2C1B3C6D; h ^= h >>> 12; h *= 0x297A2D39; h ^= h >>> 15;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    static float frac(double x) { return (float) (x - Math.floor(x)); }

    static void stroke(float wpx, int color) {
        S.setStyle(Paint.Style.STROKE); S.setStrokeWidth(wpx); S.setColor(color); S.setShader(null);
        S.setStrokeCap(Paint.Cap.ROUND); S.setStrokeJoin(Paint.Join.ROUND);
    }

    static void fill(int color) { P.setStyle(Paint.Style.FILL); P.setShader(null); P.setColor(color); }

    // cache of rendered static patterns
    static final Map<String, Bitmap> CACHE = new LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) { return size() > 90; }
    };

    /**
     * Draws pattern [p] over a w x h area.
     * a = accent, b = second colour, g = highlight, t = text colour; k = strength 0..1;
     * d = pixels per dp; preview = draw a representative still (e.g. a bolt mid-flash).
     */
    public static void draw(Canvas c, float w, float h, int p, int a, int b, int g, int t, float k, float d, long ms, boolean preview) {
        if (p == NONE || w <= 0 || h <= 0 || k <= 0.01f) return;
        boolean light = Th.luminance(t) < 0.3f;
        if (!animated(p)) {
            int sc = preview ? 1 : 2; // full-screen patterns render at half resolution
            int bw = Math.max(1, (int) (w / sc)), bh = Math.max(1, (int) (h / sc));
            String key = p + ":" + base + ":" + bw + "x" + bh + ":" + a + ":" + b + ":" + g + ":" + t + ":" + (int) (k * 100) + ":" + (int) (d * 10);
            Bitmap bm = CACHE.get(key);
            if (bm == null) {
                bm = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
                Canvas cc = new Canvas(bm);
                staticPattern(cc, bw, bh, p, a, b, g, t, k * (light ? 1.25f : 1f), d / sc);
                CACHE.put(key, bm);
            }
            P.setShader(null); P.setAlpha(255);
            c.drawBitmap(bm, null, new RectF(0, 0, w, h), P);
            return;
        }
        animatedPattern(c, w, h, p, a, b, g, t, k * (light ? 1.2f : 1f), d, ms, preview, light);
    }

    // ------------------------------------------------------------ static patterns

    static void staticPattern(Canvas c, float w, float h, int p, int a, int b, int g, int t, float k, float d) {
        Random r = new Random(p * 7919L);
        switch (p) {
            case STRIPES: {
                float band = 26 * d, diag = (float) Math.hypot(w, h);
                c.save(); c.rotate(-35, w / 2, h / 2);
                for (float x = -diag; x < diag; x += band * 2) {
                    fill(al(a, 0x1C * k)); c.drawRect(w / 2 + x, h / 2 - diag, w / 2 + x + band, h / 2 + diag, P);
                    stroke(2.2f * d, al(b, 0x30 * k)); c.drawLine(w / 2 + x + band * 1.5f, h / 2 - diag, w / 2 + x + band * 1.5f, h / 2 + diag, S);
                }
                c.restore();
                break;
            }
            case DOTS: {
                float step = 26 * d;
                int row = 0;
                for (float y = 0; y < h + step; y += step * 0.866f, row++) {
                    for (float x = (row % 2) * step / 2; x < w + step; x += step) {
                        boolean alt = ((int) (x / step) + row) % 3 == 0;
                        fill(al(alt ? b : a, (alt ? 0x2A : 0x26) * k));
                        c.drawCircle(x, y, (alt ? 3.2f : 4.4f) * d, P);
                    }
                }
                break;
            }
            case CHECKER: {
                float sq = 30 * d;
                c.save(); c.skew(0, 0); c.rotate(-8, w / 2, h / 2);
                for (int i = -3; i * sq < w + sq * 3; i++)
                    for (int j = -3; j * sq < h + sq * 3; j++)
                        if (((i + j) & 1) == 0) { fill(al(t, 0x10 * k)); c.drawRect(i * sq, j * sq, (i + 1) * sq, (j + 1) * sq, P); }
                c.restore();
                break;
            }
            case CARBON: {
                int cell = Math.max(3, (int) (7 * d));
                Bitmap tile = Bitmap.createBitmap(cell * 2, cell * 2, Bitmap.Config.ARGB_8888);
                Canvas tc = new Canvas(tile);
                Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
                for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
                    boolean hor = ((i + j) & 1) == 0;
                    q.setShader(hor
                        ? new LinearGradient(i * cell, 0, (i + 1) * cell, 0, al(t, 0x14 * k), al(t, 0x02), Shader.TileMode.CLAMP)
                        : new LinearGradient(0, j * cell, 0, (j + 1) * cell, al(t, 0x14 * k), al(t, 0x02), Shader.TileMode.CLAMP));
                    tc.drawRect(i * cell, j * cell, (i + 1) * cell - 1, (j + 1) * cell - 1, q);
                }
                P.setShader(new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
                c.drawRect(0, 0, w, h, P);
                P.setShader(null);
                // glossy sweep
                P.setShader(new LinearGradient(0, 0, w, h, new int[]{0, al(a, 0x18 * k), 0}, new float[]{0.2f, 0.5f, 0.8f}, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, P);
                P.setShader(null);
                break;
            }
            case HEX: {
                float rr = 18 * d, hw = (float) (Math.sqrt(3) * rr);
                stroke(1.3f * d, al(a, 0x2C * k));
                int row = 0;
                for (float y = -rr; y < h + rr * 2; y += rr * 1.5f, row++) {
                    for (float x = (row % 2) * hw / 2 - hw; x < w + hw; x += hw) {
                        hexPath(x, y, rr);
                        if (r.nextFloat() < 0.08f) { fill(al(r.nextBoolean() ? a : b, 0x22 * k)); c.drawPath(PATH, P); }
                        c.drawPath(PATH, S);
                    }
                }
                break;
            }
            case PLAID: {
                float step = 64 * d;
                for (float x = 0; x < w + step; x += step) {
                    fill(al(a, 0x16 * k)); c.drawRect(x, 0, x + 20 * d, h, P);
                    fill(al(b, 0x10 * k)); c.drawRect(x + 34 * d, 0, x + 40 * d, h, P);
                    stroke(1.2f * d, al(t, 0x14 * k)); c.drawLine(x + 50 * d, 0, x + 50 * d, h, S);
                }
                for (float y = 0; y < h + step; y += step) {
                    fill(al(a, 0x16 * k)); c.drawRect(0, y, w, y + 20 * d, P);
                    fill(al(b, 0x10 * k)); c.drawRect(0, y + 34 * d, w, y + 40 * d, P);
                    stroke(1.2f * d, al(t, 0x14 * k)); c.drawLine(0, y + 50 * d, w, y + 50 * d, S);
                }
                break;
            }
            case ZIGZAG: {
                float rowH = 22 * d, amp = 7 * d, per = 16 * d;
                int i = 0;
                for (float y = 0; y < h + rowH; y += rowH, i++) {
                    PATH.reset(); PATH.moveTo(-per, y);
                    int n = 0;
                    for (float x = -per; x < w + per; x += per / 2, n++) PATH.lineTo(x, y + ((n & 1) == 0 ? -amp : amp));
                    stroke(2 * d, al((i & 1) == 0 ? a : b, 0x2C * k));
                    c.drawPath(PATH, S);
                }
                break;
            }
            case TOPO: {
                for (int pk = 0; pk < 5; pk++) {
                    float cx = r.nextFloat() * w, cy = r.nextFloat() * h, ph = r.nextFloat() * 6f, ps = r.nextFloat() * 6f;
                    for (int l = 1; l < 16; l++) {
                        float rad = l * 15 * d;
                        PATH.reset();
                        for (int s = 0; s <= 72; s++) {
                            double th = s * Math.PI * 2 / 72;
                            float rr = rad * (1 + 0.13f * (float) Math.sin(3 * th + ph + l * 0.15) + 0.07f * (float) Math.sin(5 * th + ps));
                            float x = cx + rr * (float) Math.cos(th), y = cy + rr * (float) Math.sin(th);
                            if (s == 0) PATH.moveTo(x, y); else PATH.lineTo(x, y);
                        }
                        stroke((l % 5 == 0 ? 1.6f : 1f) * d, l % 5 == 0 ? al(a, 0x36 * k) : al(t, 0x14 * k));
                        c.drawPath(PATH, S);
                    }
                }
                break;
            }
            case CAMO: {
                int[] cols = {a, b, Th.blend(b, 0xFF000000, 0.5f), Th.blend(a, 0xFF000000, 0.35f)};
                for (int i = 0; i < 46; i++) {
                    float cx = r.nextFloat() * w, cy = r.nextFloat() * h, rad = (22 + r.nextFloat() * 40) * d;
                    PATH.reset();
                    int n = 9;
                    float[] xs = new float[n], ys = new float[n];
                    for (int s = 0; s < n; s++) {
                        double th = s * Math.PI * 2 / n;
                        float rr = rad * (0.6f + r.nextFloat() * 0.6f);
                        xs[s] = cx + rr * (float) Math.cos(th) * 1.4f; ys[s] = cy + rr * (float) Math.sin(th);
                    }
                    PATH.moveTo((xs[n - 1] + xs[0]) / 2, (ys[n - 1] + ys[0]) / 2);
                    for (int s = 0; s < n; s++) {
                        int nx = (s + 1) % n;
                        PATH.quadTo(xs[s], ys[s], (xs[s] + xs[nx]) / 2, (ys[s] + ys[nx]) / 2);
                    }
                    PATH.close();
                    fill(al(cols[i % cols.length], (0x22 + r.nextInt(0x14)) * k));
                    c.drawPath(PATH, P);
                }
                break;
            }
            case CIRCUIT: {
                float gs = 24 * d;
                for (int i = 0; i < 46; i++) {
                    float x = Math.round(r.nextFloat() * w / gs) * gs, y = Math.round(r.nextFloat() * h / gs) * gs;
                    PATH.reset(); PATH.moveTo(x, y);
                    fill(al(b, 0x40 * k)); c.drawCircle(x, y, 2.6f * d, P);
                    int steps = 3 + r.nextInt(6), dir = r.nextInt(4);
                    for (int s = 0; s < steps; s++) {
                        if (r.nextFloat() < 0.35f) dir = (dir + (r.nextBoolean() ? 1 : 3)) % 4;
                        float len = gs * (1 + r.nextInt(3));
                        boolean diag = r.nextFloat() < 0.25f;
                        float dx = dir == 0 ? len : dir == 2 ? -len : 0, dy = dir == 1 ? len : dir == 3 ? -len : 0;
                        if (diag) { if (dx == 0) dx = len * 0.7f; else dy = len * 0.7f; }
                        x += dx; y += dy; PATH.lineTo(x, y);
                    }
                    stroke(1.5f * d, al(a, 0x34 * k)); c.drawPath(PATH, S);
                    stroke(1.2f * d, al(a, 0x50 * k)); c.drawCircle(x, y, 3.4f * d, S);
                }
                break;
            }
            case FROST: {
                for (int i = 0; i < 16; i++) {
                    boolean top = i % 2 == 0;
                    float cx = r.nextFloat() * w, cy = top ? r.nextFloat() * h * 0.22f : h - r.nextFloat() * h * 0.22f;
                    float size = (18 + r.nextFloat() * 34) * d;
                    stroke(1.2f * d, al(b, 0x55 * k));
                    for (int arm = 0; arm < 6; arm++) {
                        double th = arm * Math.PI / 3 + r.nextFloat() * 0.2;
                        float ex = cx + size * (float) Math.cos(th), ey = cy + size * (float) Math.sin(th);
                        c.drawLine(cx, cy, ex, ey, S);
                        for (int br = 1; br <= 2; br++) {
                            float bx = cx + size * br / 3f * (float) Math.cos(th), by = cy + size * br / 3f * (float) Math.sin(th);
                            float bl = size * 0.28f / br;
                            c.drawLine(bx, by, bx + bl * (float) Math.cos(th + 0.7), by + bl * (float) Math.sin(th + 0.7), S);
                            c.drawLine(bx, by, bx + bl * (float) Math.cos(th - 0.7), by + bl * (float) Math.sin(th - 0.7), S);
                        }
                    }
                }
                P.setShader(new LinearGradient(0, 0, 0, h * 0.25f, al(0xFFFFFFFF, 0x70 * k), 0, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h * 0.25f, P);
                P.setShader(new LinearGradient(0, h, 0, h * 0.75f, al(0xFFFFFFFF, 0x60 * k), 0, Shader.TileMode.CLAMP));
                c.drawRect(0, h * 0.75f, w, h, P);
                P.setShader(null);
                break;
            }
            case PIXELS: {
                float gs = 16 * d;
                int[] cols = {a, b, g};
                for (float x = 0; x < w; x += gs) for (float y = 0; y < h; y += gs) {
                    if (r.nextFloat() < 0.10f) { fill(al(cols[r.nextInt(3)], (0x1E + r.nextInt(0x20)) * k)); c.drawRect(x + 1, y + 1, x + gs - 1, y + gs - 1, P); }
                }
                // pixel hills along the bottom
                for (float x = 0; x < w; x += gs) {
                    int hh = 2 + (int) (3 * (1 + Math.sin(x / (gs * 7))) + r.nextInt(2));
                    for (int j = 0; j < hh; j++) { fill(al(a, (0x26 - j * 2) * k)); c.drawRect(x, h - (j + 1) * gs, x + gs - 1, h - j * gs - 1, P); }
                }
                break;
            }
            case WEB: {
                web(c, w, 0, Math.min(w, h) * 0.55f, 180, 270, t, k, d);
                web(c, 0, h, Math.min(w, h) * 0.45f, 270, 360, t, k, d);
                float mx = w * 0.2f, my = h * 0.12f, mr = 28 * d;
                P.setShader(new RadialGradient(mx, my, mr * 3, al(g, 0x40 * k), 0, Shader.TileMode.CLAMP));
                c.drawCircle(mx, my, mr * 3, P); P.setShader(null);
                fill(al(g, 0x70 * k)); c.drawCircle(mx, my, mr, P);
                fill(al(base, 0xFF)); c.drawCircle(mx + mr * 0.45f, my - mr * 0.2f, mr * 0.85f, P);
                break;
            }
        }
    }

    static void hexPath(float cx, float cy, float rr) {
        PATH.reset();
        for (int s = 0; s < 6; s++) {
            double th = Math.PI / 3 * s + Math.PI / 6;
            float x = cx + rr * (float) Math.cos(th), y = cy + rr * (float) Math.sin(th);
            if (s == 0) PATH.moveTo(x, y); else PATH.lineTo(x, y);
        }
        PATH.close();
    }

    static void web(Canvas c, float ox, float oy, float R, float a0, float a1, int col, float k, float d) {
        int spokes = 8;
        stroke(1f * d, al(col, 0x2A * k));
        for (int s = 0; s <= spokes; s++) {
            double th = Math.toRadians(a0 + (a1 - a0) * s / spokes);
            c.drawLine(ox, oy, ox + R * (float) Math.cos(th), oy + R * (float) Math.sin(th), S);
        }
        for (int ring = 1; ring <= 7; ring++) {
            float rr = R * ring / 7.5f;
            PATH.reset();
            for (int s = 0; s <= spokes; s++) {
                double th = Math.toRadians(a0 + (a1 - a0) * s / spokes);
                float x = ox + rr * (float) Math.cos(th), y = oy + rr * (float) Math.sin(th);
                if (s == 0) PATH.moveTo(x, y);
                else {
                    double tm = Math.toRadians(a0 + (a1 - a0) * (s - 0.5f) / spokes);
                    float sag = rr * 0.88f;
                    PATH.quadTo(ox + sag * (float) Math.cos(tm), oy + sag * (float) Math.sin(tm), x, y);
                }
            }
            c.drawPath(PATH, S);
        }
    }

    // ------------------------------------------------------------ animated patterns

    static void animatedPattern(Canvas c, float w, float h, int p, int a, int b, int g, int t, float k, float d, long ms, boolean preview, boolean light) {
        ms = ms % 3600000L; // keeps float maths precise; motion jumps once an hour at most
        switch (p) {
            case LIGHTNING: {
                P.setShader(new RadialGradient(w * 0.5f, -h * 0.05f, w * 1.0f, al(a, 0x26 * k), 0, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h * 0.7f, P); P.setShader(null);
                long period = 4600;
                long slot = preview ? 3 : ms / period;
                float ph = preview ? 0.01f : (ms % period) / (float) period;
                float in = ph < 0.04f ? 1f : ph < 0.07f ? 0.25f : ph < 0.11f ? 0.85f : ph < 0.18f ? 0.85f * (1 - (ph - 0.11f) / 0.07f) : 0f;
                // a faint second, distant flicker
                float ph2 = preview ? 1 : ((ms + 2100) % 7300) / 7300f;
                if (ph2 < 0.05f) { fill(al(b, 0x0E * k * (1 - ph2 / 0.05f))); c.drawRect(0, 0, w, h, P); }
                if (in <= 0) return;
                fill(al(b, 0x1A * k * in)); c.drawRect(0, 0, w, h, P);
                int sd = (int) slot;
                float x = w * (0.15f + 0.7f * rnd(sd, 1)), y = -4 * d, end = h * (0.45f + 0.3f * rnd(sd, 2));
                PATH.reset(); PATH.moveTo(x, y);
                float bx = 0, by = 0; int branchAt = 4 + (int) (rnd(sd, 3) * 3);
                for (int s = 1; s <= 12; s++) {
                    x += (rnd(sd, 10 + s) - 0.5f) * w * 0.12f; y = end * s / 12f;
                    PATH.lineTo(x, y);
                    if (s == branchAt) { bx = x; by = y; }
                }
                Path br = new Path(); br.moveTo(bx, by);
                float xx = bx, yy = by, dir = rnd(sd, 4) < 0.5f ? -1 : 1;
                for (int s = 1; s <= 5; s++) { xx += dir * w * 0.035f + (rnd(sd, 30 + s) - 0.5f) * w * 0.05f; yy += end * 0.05f; br.lineTo(xx, yy); }
                stroke(9 * d, al(a, 0x40 * k * in)); c.drawPath(PATH, S); c.drawPath(br, S);
                stroke(2.4f * d, al(0xFFFFFFFF, 0xF0 * Math.min(1f, k) * in)); c.drawPath(PATH, S);
                stroke(1.4f * d, al(0xFFFFFFFF, 0xB0 * Math.min(1f, k) * in)); c.drawPath(br, S);
                break;
            }
            case FIRE: {
                float hf = 0.5f + 0.05f * (float) Math.sin(ms / 170.0) + 0.03f * (float) Math.sin(ms / 97.0);
                P.setShader(new LinearGradient(0, h, 0, h * (1 - hf), al(a, 0x70 * k), 0, Shader.TileMode.CLAMP));
                c.drawRect(0, h * (1 - hf), w, h, P); P.setShader(null);
                int n = 9;
                for (int layer = 0; layer < 2; layer++) {
                    for (int i = 0; i < n; i++) {
                        float cx = w * (i + 0.5f) / n + (float) Math.sin(ms / 600.0 + i) * 6 * d;
                        float fh = h * (layer == 0 ? 0.20f : 0.12f) * (0.75f + 0.25f * (float) Math.sin(ms / (260.0 + i * 37) + i * 2.1));
                        float fw = w / n * (layer == 0 ? 1.5f : 1.0f);
                        float tip = (float) Math.sin(ms / 330.0 + i * 1.7) * fw * 0.18f;
                        PATH.reset(); PATH.moveTo(cx - fw / 2, h);
                        PATH.quadTo(cx - fw * 0.45f, h - fh * 0.55f, cx + tip, h - fh);
                        PATH.quadTo(cx + fw * 0.45f, h - fh * 0.55f, cx + fw / 2, h);
                        PATH.close();
                        int col = layer == 0 ? a : b;
                        P.setShader(new LinearGradient(0, h, 0, h - fh, al(col, (layer == 0 ? 0x50 : 0x60) * k), al(col, 0), Shader.TileMode.CLAMP));
                        c.drawPath(PATH, P);
                    }
                }
                P.setShader(null);
                for (int i = 0; i < 45; i++) {
                    float per = 3000 + rnd(i, 1) * 3000;
                    float tt = frac((ms + rnd(i, 2) * per) / per);
                    float y = h - tt * h * 0.85f, x = rnd(i, 3) * w + (float) Math.sin(tt * 6 + i) * 14 * d;
                    fill(al(Th.blend(g, a, tt), 0xC0 * k * (1 - tt)));
                    c.drawCircle(x, y, (1.2f + rnd(i, 4) * 1.8f) * d, P);
                }
                break;
            }
            case WAVES: {
                for (int i = 0; i < 24; i++) {
                    float per = 6000 + rnd(i, 1) * 6000, tt = frac((ms + rnd(i, 2) * per) / per);
                    float y = h - tt * h * 0.9f, x = rnd(i, 3) * w + (float) Math.sin(tt * 10 + i) * 8 * d, rr = (2 + rnd(i, 4) * 4) * d;
                    stroke(1 * d, al(b, 0x60 * k * (1 - tt * 0.6f))); c.drawCircle(x, y, rr, S);
                    fill(al(0xFFFFFFFF, 0x50 * k * (1 - tt))); c.drawCircle(x - rr * 0.35f, y - rr * 0.35f, rr * 0.25f, P);
                }
                int[] cols = {al(b, 0x20 * k), al(a, 0x26 * k), al(a, 0x3A * k)};
                for (int l = 0; l < 3; l++) {
                    float base = h * (0.72f + 0.07f * l), amp = (10 + 5 * l) * d, wl = w * (0.8f + 0.3f * l);
                    double phase = ms / (2600.0 + 700 * l) * (l % 2 == 0 ? 1 : -1);
                    PATH.reset(); PATH.moveTo(0, h);
                    for (float x = 0; x <= w + 8 * d; x += 8 * d)
                        PATH.lineTo(x, base + amp * (float) Math.sin(x / wl * Math.PI * 2 + phase) + amp * 0.4f * (float) Math.sin(x / wl * Math.PI * 5 - phase * 1.3));
                    PATH.lineTo(w, h); PATH.close();
                    fill(cols[l]); c.drawPath(PATH, P);
                }
                break;
            }
            case RAIN: {
                for (int i = 0; i < 80; i++) {
                    float per = 900 + rnd(i, 1) * 600, tt = frac((ms + rnd(i, 2) * per) / per);
                    float x = (rnd(i, 3) * w + tt * h * 0.18f) % w, y = tt * (h + 40 * d) - 20 * d;
                    stroke(1.2f * d, al(b, (0x40 + rnd(i, 4) * 0x30) * k));
                    c.drawLine(x, y, x + 3 * d, y + 16 * d, S);
                }
                // splashes along the bottom
                for (int i = 0; i < 10; i++) {
                    float per = 700 + rnd(i, 7) * 500, tt = frac((ms + rnd(i, 8) * per) / per);
                    float x = rnd(i, 9) * w, y = h - 10 * d - rnd(i, 10) * 40 * d;
                    stroke(1 * d, al(b, 0x50 * k * (1 - tt)));
                    c.drawOval(new RectF(x - 8 * d * tt, y - 2 * d * tt, x + 8 * d * tt, y + 2 * d * tt), S);
                }
                break;
            }
            case SNOW: {
                for (int i = 0; i < 70; i++) {
                    float per = 9000 + rnd(i, 1) * 7000, tt = frac((ms + rnd(i, 2) * per) / per);
                    float y = tt * (h + 20 * d) - 10 * d, x = rnd(i, 3) * w + (float) Math.sin(tt * Math.PI * 4 + i) * 18 * d;
                    fill(al(light ? a : b, (0x70 + rnd(i, 5) * 0x50) * k));
                    c.drawCircle(x, y, (1.2f + rnd(i, 4) * 2.4f) * d, P);
                }
                P.setShader(new LinearGradient(0, h, 0, h - 40 * d, al(b, 0x30 * k), 0, Shader.TileMode.CLAMP));
                c.drawRect(0, h - 40 * d, w, h, P); P.setShader(null);
                break;
            }
            case LAVA: {
                for (int i = 0; i < 8; i++) {
                    float per = 18000 + rnd(i, 1) * 12000;
                    float tt = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * frac((ms + rnd(i, 2) * per) / per)));
                    float rr = (40 + rnd(i, 3) * 50) * d * (1 + 0.08f * (float) Math.sin(ms / 900.0 + i));
                    float x = w * (0.1f + 0.8f * rnd(i, 4)) + (float) Math.sin(ms / 4000.0 + i) * 20 * d;
                    float y = h + rr - tt * (h + rr * 2);
                    int col = (i & 1) == 0 ? a : b;
                    P.setShader(new RadialGradient(x, y, rr, new int[]{al(col, 0x70 * k), al(col, 0x30 * k), 0}, new float[]{0, 0.6f, 1}, Shader.TileMode.CLAMP));
                    c.drawCircle(x, y, rr, P);
                }
                P.setShader(null);
                break;
            }
            case NORTHERN: {
                int[] cols = {a, b, a};
                for (int l = 0; l < 3; l++) {
                    float base = h * (0.14f + 0.11f * l);
                    PATH.reset();
                    for (float x = -20 * d; x <= w + 20 * d; x += 10 * d) {
                        float y = base + (float) Math.sin(x / w * Math.PI * 2 * 1.3 + ms / 5000.0 + l * 1.7) * h * 0.05f
                            + (float) Math.sin(x / w * Math.PI * 2 * 3.1 - ms / 3700.0 + l) * h * 0.015f;
                        if (x <= -20 * d) PATH.moveTo(x, y); else PATH.lineTo(x, y);
                    }
                    float pulse = 0.75f + 0.25f * (float) Math.sin(ms / 2300.0 + l * 2);
                    stroke(70 * d, al(cols[l], 0x0E * k * pulse)); c.drawPath(PATH, S);
                    stroke(34 * d, al(cols[l], 0x16 * k * pulse)); c.drawPath(PATH, S);
                    stroke(5 * d, al(cols[l], 0x34 * k * pulse)); c.drawPath(PATH, S);
                }
                stars(c, w, h * 0.6f, 50, b, k * 0.7f, d, ms);
                break;
            }
            case STARS: {
                stars(c, w, h, 110, b, k, d, ms);
                long per = 7000, slot = ms / per;
                float ph = preview ? 0.05f : (ms % per) / (float) per;
                if (ph < 0.12f) {
                    float sx = w * (0.2f + 0.7f * rnd((int) slot, 5)), sy = h * 0.4f * rnd((int) slot, 6);
                    float len = w * 0.6f * (ph / 0.12f);
                    float ex = sx - len * 0.8f, ey = sy + len * 0.45f;
                    S.setShader(new LinearGradient(sx, sy, ex, ey, al(0xFFFFFFFF, 0), al(0xFFFFFFFF, 0xC0 * k * (1 - ph / 0.12f)), Shader.TileMode.CLAMP));
                    S.setStyle(Paint.Style.STROKE); S.setStrokeWidth(1.6f * d);
                    c.drawLine(sx, sy, ex, ey, S); S.setShader(null);
                }
                break;
            }
            case GALAXY: {
                int[] cols = {a, b, g};
                for (int i = 0; i < 3; i++) {
                    float x = w * (0.25f + 0.5f * rnd(i, 11)) + (float) Math.sin(ms / 9000.0 + i * 2) * w * 0.08f;
                    float y = h * (0.15f + 0.6f * rnd(i, 12)) + (float) Math.cos(ms / 11000.0 + i) * h * 0.04f;
                    float rr = w * (0.5f + 0.25f * rnd(i, 13));
                    P.setShader(new RadialGradient(x, y, rr, new int[]{al(cols[i], 0x30 * k), al(cols[i], 0x10 * k), 0}, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
                    c.drawCircle(x, y, rr, P);
                }
                P.setShader(null);
                stars(c, w, h, 90, 0xFFFFFFFF, k, d, ms);
                break;
            }
            case WARP: {
                float cx = w / 2, cy = h * 0.42f, R = (float) Math.hypot(w, h) * 0.08f;
                for (int i = 0; i < 90; i++) {
                    float per = 2200 + rnd(i, 1) * 900;
                    float z = 1 - frac((ms + rnd(i, 2) * per) / per);
                    if (z < 0.04f) continue;
                    double ang = rnd(i, 3) * Math.PI * 2;
                    float r0 = R / z, r1 = R / Math.min(1.2f, z + 0.07f);
                    float x0 = cx + r0 * (float) Math.cos(ang), y0 = cy + r0 * (float) Math.sin(ang);
                    float x1 = cx + r1 * (float) Math.cos(ang), y1 = cy + r1 * (float) Math.sin(ang);
                    stroke(((1 - z) * 2.5f + 0.5f) * d, al((i % 4 == 0) ? a : b, 0xE0 * k * (1 - z)));
                    c.drawLine(x1, y1, x0, y0, S);
                }
                break;
            }
            case MATRIX: {
                if (mono == null) mono = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
                float col = 18 * d, gh = 16 * d;
                P.setTypeface(mono); P.setTextSize(13 * d); P.setTextAlign(Paint.Align.CENTER); P.setShader(null);
                P.setStyle(Paint.Style.FILL);
                int cols = (int) (w / col) + 1, len = 14;
                String glyphs = "01ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉ23456789ABCDEF";
                for (int ci = 0; ci < cols; ci++) {
                    if (rnd(ci, 9) < 0.25f) continue;
                    float speed = (0.10f + rnd(ci, 1) * 0.15f) * d, span = h + len * gh;
                    float head = ((ms * speed + rnd(ci, 2) * span) % span);
                    float x = ci * col + col / 2;
                    for (int j = 0; j < len; j++) {
                        float y = head - j * gh;
                        if (y < -gh || y > h + gh) continue;
                        int row = (int) (y / gh);
                        int gi = (int) (rnd(ci * 131 + row, (int) (ms / 500) + j) * glyphs.length());
                        P.setColor(j == 0 ? al(b, 0xF0 * Math.min(1f, k)) : al(a, 0x80 * k * (1 - j / (float) len)));
                        c.drawText(glyphs, gi, gi + 1, x, row * gh, P);
                    }
                }
                P.setTextAlign(Paint.Align.LEFT);
                break;
            }
            case BUBBLES: {
                for (int i = 0; i < 28; i++) {
                    float per = 9000 + rnd(i, 1) * 9000, tt = frac((ms + rnd(i, 2) * per) / per);
                    float rr = (6 + rnd(i, 3) * 18) * d;
                    float y = h + rr - tt * (h + rr * 2), x = rnd(i, 4) * w + (float) Math.sin(tt * 8 + i) * 16 * d;
                    fill(al((i & 1) == 0 ? a : b, 0x16 * k)); c.drawCircle(x, y, rr, P);
                    stroke(1.2f * d, al(b, 0x50 * k)); c.drawCircle(x, y, rr, S);
                    stroke(1.6f * d, al(0xFFFFFFFF, 0xB0 * k));
                    c.drawArc(new RectF(x - rr * 0.65f, y - rr * 0.65f, x + rr * 0.65f, y + rr * 0.65f), 200, 50, false, S);
                }
                break;
            }
            case CONFETTI: {
                int[] cols = {a, b, g, 0xFF43A047, 0xFF1E88E5, 0xFFFDD835};
                for (int i = 0; i < 55; i++) {
                    float per = 7000 + rnd(i, 1) * 5000, tt = frac((ms + rnd(i, 2) * per) / per);
                    float y = tt * (h + 30 * d) - 15 * d, x = rnd(i, 3) * w + (float) Math.sin(tt * Math.PI * 2 + i) * 20 * d;
                    c.save(); c.translate(x, y); c.rotate((ms / (400 + rnd(i, 4) * 600) * 360f + i * 40) % 360);
                    c.scale(1, (float) Math.cos(ms / 300.0 + i));
                    fill(al(cols[i % cols.length], 0xB0 * Math.min(1f, k)));
                    c.drawRect(-2 * d, -4 * d, 2 * d, 4 * d, P);
                    c.restore();
                }
                break;
            }
            case GRID: {
                float hz = h * 0.52f, cx = w / 2, sr = w * 0.27f, sy = hz - sr * 0.35f;
                P.setShader(new RadialGradient(cx, sy, sr * 2.2f, al(a, 0x30 * k), 0, Shader.TileMode.CLAMP));
                c.drawCircle(cx, sy, sr * 2.2f, P);
                P.setShader(new LinearGradient(0, sy - sr, 0, sy + sr, al(g, 0x90 * k), al(a, 0x90 * k), Shader.TileMode.CLAMP));
                c.save(); c.clipRect(0, 0, w, hz);
                c.drawCircle(cx, sy, sr, P); P.setShader(null);
                for (int i = 0; i < 6; i++) { fill(base); float yy = sy + sr * (0.1f + i * 0.16f); c.drawRect(cx - sr, yy, cx + sr, yy + (1.5f + i * 1.2f) * d, P); }
                c.restore();
                stroke(1.4f * d, al(b, 0x60 * k));
                c.drawLine(0, hz, w, hz, S);
                for (int i = -14; i <= 14; i++) c.drawLine(cx + i * w * 0.05f, hz, cx + i * w * 0.55f, h, S);
                float f = preview ? 0.3f : frac(ms / 900.0);
                for (int j = 0; j < 12; j++) {
                    float q = (j + f) / 12f, y = hz + (h - hz) * q * q;
                    stroke(1.4f * d, al(b, 0x60 * k * Math.min(1f, q * 3)));
                    c.drawLine(0, y, w, y, S);
                }
                break;
            }
            case HEARTS: {
                for (int i = 0; i < 18; i++) {
                    float per = 9000 + rnd(i, 1) * 6000, tt = frac((ms + rnd(i, 2) * per) / per);
                    float s = (8 + rnd(i, 3) * 12) * d;
                    float y = h + s - tt * (h + s * 2), x = rnd(i, 4) * w + (float) Math.sin(tt * 6 + i) * 18 * d;
                    heart(x, y, s);
                    fill(al((i & 1) == 0 ? a : b, 0x46 * k * (tt < 0.1f ? tt * 10 : 1))); c.drawPath(PATH, P);
                }
                break;
            }
            case SUNRAYS: {
                float ox = w * 0.85f, oy = -h * 0.02f, R = (float) Math.hypot(w, h) * 1.1f;
                float rot = preview ? 0 : (ms / 120000f) * 360f;
                for (int i = 0; i < 14; i++) {
                    double a0 = Math.toRadians(rot + i * 360.0 / 14), a1 = a0 + Math.toRadians(360.0 / 28);
                    PATH.reset(); PATH.moveTo(ox, oy);
                    PATH.lineTo(ox + R * (float) Math.cos(a0), oy + R * (float) Math.sin(a0));
                    PATH.lineTo(ox + R * (float) Math.cos(a1), oy + R * (float) Math.sin(a1)); PATH.close();
                    fill(al(b, 0x1A * k)); c.drawPath(PATH, P);
                }
                P.setShader(new RadialGradient(ox, oy, w * 0.6f, new int[]{al(b, 0x90 * k), al(g, 0x30 * k), 0}, new float[]{0, 0.3f, 1}, Shader.TileMode.CLAMP));
                c.drawCircle(ox, oy, w * 0.6f, P); P.setShader(null);
                break;
            }
            case LEAVES: {
                int[] cols = {a, b, g};
                for (int i = 0; i < 22; i++) {
                    float per = 10000 + rnd(i, 1) * 8000, tt = frac((ms + rnd(i, 2) * per) / per);
                    float s = (8 + rnd(i, 3) * 8) * d;
                    float y = tt * (h + s * 4) - s * 2, x = rnd(i, 4) * w + (float) Math.sin(tt * Math.PI * 3 + i) * 34 * d;
                    c.save(); c.translate(x, y); c.rotate((float) Math.sin(ms / 900.0 + i) * 50 + i * 30);
                    PATH.reset(); PATH.moveTo(0, -s); PATH.quadTo(s * 0.8f, 0, 0, s); PATH.quadTo(-s * 0.8f, 0, 0, -s); PATH.close();
                    fill(al(cols[i % 3], 0x80 * Math.min(1f, k))); c.drawPath(PATH, P);
                    stroke(0.8f * d, al(Th.blend(cols[i % 3], 0xFF000000, 0.4f), 0x90 * Math.min(1f, k))); c.drawLine(0, -s, 0, s * 1.3f, S);
                    c.restore();
                }
                break;
            }
        }
    }

    static void heart(float x, float y, float s) {
        PATH.reset();
        PATH.moveTo(x, y + s * 0.35f);
        PATH.cubicTo(x - s * 1.1f, y - s * 0.3f, x - s * 0.45f, y - s * 1.05f, x, y - s * 0.45f);
        PATH.cubicTo(x + s * 0.45f, y - s * 1.05f, x + s * 1.1f, y - s * 0.3f, x, y + s * 0.35f);
        PATH.close();
    }

    static void stars(Canvas c, float w, float h, int n, int col, float k, float d, long ms) {
        for (int i = 0; i < n; i++) {
            float tw = 0.5f + 0.5f * (float) Math.sin(ms / (700.0 + rnd(i, 21) * 1500) + i);
            fill(al(i % 5 == 0 ? Th.blend(col, 0xFFFFE0B0, 0.4f) : col, (0x40 + 0xA0 * tw) * Math.min(1f, k)));
            c.drawCircle(rnd(i, 22) * w, rnd(i, 23) * h, (0.6f + rnd(i, 24) * 1.2f) * d, P);
        }
    }

    // ------------------------------------------------------------ full theme background

    /**
     * Paints a complete theme background (gradient, photo, glow orbs, pattern) for theme [idx].
     * Used by the theme previews and the custom editor; the app's root uses Hooks.GlowDrawable.
     */
    public static void paintTheme(Canvas c, float w, float h, int idx, float d, long ms, boolean preview, boolean orbs) {
        int[] p = Th.palette(idx);
        base = p[0];
        P.setShader(new LinearGradient(0, 0, 0, h, new int[]{p[15], p[0], p[16]}, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, P); P.setShader(null);
        boolean img = idx == Th.CUSTOM && Th.Custom.image && image != null;
        if (img) {
            P.setAlpha(255); drawCover(c, image, w, h, P);
            fill(al(p[0], 255 * Th.Custom.dim / 100f)); c.drawRect(0, 0, w, h, P);
        }
        if (orbs && !img) {
            float[][] o = {{0.2f, 0.1f, 0.75f}, {0.9f, 0.38f, 0.6f}, {0.3f, 0.88f, 0.7f}};
            int[] cs = {al(p[8], 0x40), al(p[9], 0x2E), al(p[10], 0x1A)};
            for (int i = 0; i < 3; i++) {
                P.setShader(new RadialGradient(w * o[i][0], h * o[i][1], w * o[i][2], cs[i], 0, Shader.TileMode.CLAMP));
                c.drawCircle(w * o[i][0], h * o[i][1], w * o[i][2], P);
            }
            P.setShader(null);
        }
        float k = idx == Th.CUSTOM ? Th.Custom.strength / 100f : 1f;
        draw(c, w, h, Th.patternOf(idx), p[8], Th.secondOf(idx), p[12], p[5], k, d, ms, preview);
    }
}
