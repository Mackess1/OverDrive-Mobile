package com.overdrive.remote.alive;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The Custom Home style's design: blocks on a grid of squares, eight across. A block is any joined-up set of squares
 * inside its w × h box (an L, a T, a step…), so another block can sit in the corner it leaves free. Blocks never cover
 * each other: the ones in the way move down.
 */
final class Blocks {
    static final int COLS = 8, ROWS = 80, MAX = 60;

    static final class Block {
        /** What it is; see MyHome.KINDS. arg: which action, camera or reading. */
        String kind = "text", arg = "";
        int x, y, w = 2, h = 2;
        /** Row by row, which squares of the w × h box belong to it. Always w * h long. */
        boolean[] cells = full(2, 2);
        /** 0: the theme's own colour. */
        int color;
        /** Fill: 0 solid, 1 tinted, 2 outline, 3 none. Corners: 0 square, 1 soft, 2 round, 3 circle or pill, FIGURE and up: FIGURES. */
        int fill, corner = 1;
        /** Contents: 0 small, 1 normal, 2 large. */
        int size = 1;
        String label = "";
        boolean hideLabel;

        boolean at(int cx, int cy) { int i = cx - x, j = cy - y; return i >= 0 && j >= 0 && i < w && j < h && cells[j * w + i]; }

        boolean plain() { for (boolean c : cells) if (!c) return false; return true; }

        Block copy() {
            Block b = new Block();
            b.kind = kind; b.arg = arg; b.x = x; b.y = y; b.w = w; b.h = h; b.cells = cells.clone(); b.color = color;
            b.fill = fill; b.corner = corner; b.size = size; b.label = label; b.hideLabel = hideLabel;
            return b;
        }
    }

    final List<Block> list = new ArrayList<>();

    static boolean[] full(int w, int h) { boolean[] c = new boolean[w * h]; java.util.Arrays.fill(c, true); return c; }

    Blocks copy() { Blocks b = new Blocks(); for (Block x : list) b.list.add(x.copy()); return b; }

    /** How many rows are in use. */
    int rows() { int r = 0; for (Block b : list) r = Math.max(r, b.y + b.h); return r; }

    static boolean overlap(Block a, Block b) {
        for (int cy = Math.max(a.y, b.y); cy < Math.min(a.y + a.h, b.y + b.h); cy++)
            for (int cx = Math.max(a.x, b.x); cx < Math.min(a.x + a.w, b.x + b.w); cx++) if (a.at(cx, cy) && b.at(cx, cy)) return true;
        return false;
    }

    /** Puts b at x, y, keeps it on the grid, and moves whatever it covers down until nothing overlaps. */
    void place(Block b, int x, int y) {
        b.x = clamp(x, 0, COLS - b.w);
        b.y = clamp(y, 0, ROWS - b.h);
        List<Block> settled = new ArrayList<>(), rest = new ArrayList<>(list);
        rest.remove(b);
        rest.sort((p, q) -> p.y != q.y ? p.y - q.y : p.x - q.x);
        settled.add(b);
        for (Block r : rest) {
            while (hits(r, settled)) r.y++;
            settled.add(r);
        }
        if (!list.contains(b)) list.add(b);
    }

    private static boolean hits(Block b, List<Block> others) { for (Block o : others) if (overlap(b, o)) return true; return false; }

    /** Adds b in the first free place, reading left to right and down. */
    void add(Block b) {
        for (int y = 0; ; y++) for (int x = 0; x <= COLS - b.w; x++) {
            b.x = x; b.y = y;
            if (!hits(b, list)) { list.add(b); return; }
        }
    }

    /** A new size, keeping the shape: each new square copies the old one in the same relative place. */
    static void resize(Block b, int w, int h) {
        w = clamp(w, 1, COLS); h = clamp(h, 1, 16);
        boolean[] n = new boolean[w * h];
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) n[j * w + i] = b.cells[(2 * j + 1) * b.h / (2 * h) * b.w + (2 * i + 1) * b.w / (2 * w)];
        b.cells = joined(n, w, h) ? n : full(w, h);
        b.w = w; b.h = h;
        trim(b);
    }

    /** Sets the squares when they are one joined-up piece; false, changing nothing, when they aren't. */
    static boolean shape(Block b, boolean[] cells) {
        if (cells.length != b.w * b.h || !joined(cells, b.w, b.h)) return false;
        b.cells = cells.clone();
        trim(b);
        return true;
    }

    static boolean joined(boolean[] c, int w, int h) {
        int start = -1, n = 0;
        for (int i = 0; i < c.length; i++) if (c[i]) { n++; if (start < 0) start = i; }
        if (n == 0) return false;
        boolean[] seen = new boolean[c.length];
        int[] todo = new int[c.length];
        int top = 0, found = 0;
        todo[top++] = start; seen[start] = true;
        while (top > 0) {
            int k = todo[--top], i = k % w, j = k / w;
            found++;
            int[] near = {i > 0 ? k - 1 : -1, i < w - 1 ? k + 1 : -1, j > 0 ? k - w : -1, j < h - 1 ? k + w : -1};
            for (int m : near) if (m >= 0 && c[m] && !seen[m]) { seen[m] = true; todo[top++] = m; }
        }
        return found == n;
    }

    /** Drops empty rows and columns at the edges, so the box always fits the shape. */
    private static void trim(Block b) {
        int l = b.w, t = b.h, r = -1, o = -1;
        for (int j = 0; j < b.h; j++) for (int i = 0; i < b.w; i++) if (b.cells[j * b.w + i]) { l = Math.min(l, i); r = Math.max(r, i); t = Math.min(t, j); o = Math.max(o, j); }
        int w = r - l + 1, h = o - t + 1;
        boolean[] n = new boolean[w * h];
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) n[j * w + i] = b.cells[(j + t) * b.w + i + l];
        b.x += l; b.y += t; b.w = w; b.h = h; b.cells = n;
    }

    static final int FIGURE = 4;
    static final String[] FIGURES = {"Triangle", "Triangle, point down", "Diamond", "Pentagon", "Hexagon", "Octagon", "Star", "Heart"};
    /** Room for the contents inside each figure, {x, y, w, h} as parts of the block. */
    static final float[][] INSIDE = {{.25f, .5f, .5f, .46f}, {.25f, .04f, .5f, .46f}, {.25f, .25f, .5f, .5f}, {.2f, .28f, .6f, .68f},
        {.2f, .1f, .6f, .8f}, {.12f, .17f, .76f, .66f}, {.29f, .34f, .42f, .36f}, {.22f, .24f, .56f, .4f}};

    /** The figure's points x, y, x, y… inside a 1 × 1 box, clockwise from the top. */
    static float[] figure(int i) {
        switch (i) {
            case 0: return new float[]{.5f, 0, 1, 1, 0, 1};
            case 1: return new float[]{0, 0, 1, 0, .5f, 1};
            case 2: return new float[]{.5f, 0, 1, .5f, .5f, 1, 0, .5f};
            case 3: return new float[]{.5f, 0, 1, .38f, .81f, 1, .19f, 1, 0, .38f};
            case 4: return new float[]{.25f, 0, .75f, 0, 1, .5f, .75f, 1, .25f, 1, 0, .5f};
            case 5: return new float[]{.29f, 0, .71f, 0, 1, .29f, 1, .71f, .71f, 1, .29f, 1, 0, .71f, 0, .29f};
        }
        int n = i == 6 ? 10 : 48;
        float[] p = new float[2 * n];
        float l = 99, t = 99, r = -99, b = -99;
        for (int k = 0; k < n; k++) {
            double a = 2 * Math.PI * k / n, s = Math.sin(a), far = k % 2 == 0 ? 1 : .55;
            float x = (float) (i == 6 ? far * s : s * s * s * 16);
            float y = (float) (i == 6 ? -far * Math.cos(a) : -(13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a)));
            p[2 * k] = x; p[2 * k + 1] = y;
            l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y);
        }
        for (int k = 0; k < n; k++) { p[2 * k] = (p[2 * k] - l) / (r - l); p[2 * k + 1] = (p[2 * k + 1] - t) / (b - t); }
        return p;
    }

    /** The largest full rectangle inside the shape, {x, y, w, h} in squares from its corner: where the contents go. */
    static int[] room(Block b) {
        int[] best = {0, 0, 0, 0};
        for (int t = 0; t < b.h; t++) for (int l = 0; l < b.w; l++) for (int h = 1, wide = b.w - l; t + h <= b.h; h++) {
            int w = 0;
            while (w < wide && b.cells[(t + h - 1) * b.w + l + w]) w++;
            wide = w;
            if (w == 0) break;
            // Of two equal areas the squarer one, which suits an icon with a name under it.
            int area = w * h, was = best[2] * best[3];
            if (area > was || area == was && Math.min(w, h) > Math.min(best[2], best[3])) best = new int[]{l, t, w, h};
        }
        return best;
    }

    // ------------------------------------------------------------ keeping it

    JSONObject json() throws JSONException {
        JSONArray a = new JSONArray();
        for (Block b : list) {
            StringBuilder m = new StringBuilder();
            for (boolean c : b.cells) m.append(c ? '1' : '0');
            a.put(new JSONObject().put("kind", b.kind).put("arg", b.arg).put("x", b.x).put("y", b.y).put("w", b.w).put("h", b.h).put("cells", m.toString())
                .put("color", b.color).put("fill", b.fill).put("corner", b.corner).put("size", b.size).put("label", b.label).put("hideLabel", b.hideLabel));
        }
        return new JSONObject().put("v", 1).put("blocks", a);
    }

    /** Anything damaged is put right or left out, so Home always opens. */
    static Blocks read(String s) throws JSONException {
        Blocks d = new Blocks();
        JSONArray a = new JSONObject(s).getJSONArray("blocks");
        for (int k = 0; k < a.length() && d.list.size() < MAX; k++) {
            JSONObject o = a.optJSONObject(k);
            if (o == null) continue;
            Block b = new Block();
            b.kind = o.optString("kind"); b.arg = o.optString("arg");
            b.w = clamp(o.optInt("w", 2), 1, COLS); b.h = clamp(o.optInt("h", 2), 1, 16);
            String m = o.optString("cells");
            boolean[] c = new boolean[b.w * b.h];
            for (int i = 0; i < c.length; i++) c[i] = i < m.length() && m.charAt(i) == '1';
            b.cells = full(b.w, b.h);
            shape(b, c);
            b.x = clamp(o.optInt("x"), 0, COLS - b.w); b.y = clamp(o.optInt("y"), 0, ROWS - b.h);
            b.color = o.optInt("color"); b.fill = clamp(o.optInt("fill"), 0, 3); b.corner = clamp(o.optInt("corner", 1), 0, FIGURE + FIGURES.length - 1);
            b.size = clamp(o.optInt("size", 1), 0, 2); b.hideLabel = o.optBoolean("hideLabel");
            b.label = o.optString("label");
            if (hits(b, d.list)) d.add(b); else d.list.add(b);
        }
        return d;
    }

    static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    /** The saved design, or null before the first one. */
    static Blocks load(Context c) {
        String s = Sty.sp(c).getString("custom", null);
        try { return s == null ? null : read(s); } catch (JSONException damaged) { return null; }
    }

    void save(Context c) {
        try { Sty.sp(c).edit().putString("custom", json().toString()).apply(); } catch (JSONException e) { throw new IllegalStateException(e); }
    }
}
