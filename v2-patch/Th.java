package com.overdrive.remote.alive;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Runtime colour theme. Every theme colour in the app is read from these fields
 * (the patched code loads them with sget instead of fixed constants), so picking
 * a theme in Settings repaints the whole app after a quick restart of the screen.
 */
public final class Th {
    private Th() {}

    public static int BG, SURFACE, CARD, CARD_HI, STROKE, TEXT, MUTED, MUTED2, SUB,
        ACCENT, ACCENT_DIM, BLUE, BLUE_DIM, AMBER, AMBER_DIM, ON_ACCENT, GOLD,
        GLASS_TOP, GLASS_BOTTOM, BG_TOP, BG_BOTTOM;

    public static final String[] NAMES = {"Coxy Teal", "Midnight Blue", "Ember", "Violet", "Graphite"};
    public static int current = 0;

    /** {bg, surface, card, cardHi, stroke, text, muted, sub, accent, blue, amber, onAccent, gold, glassTop, glassBottom, bgTop, bgBottom} */
    static final int[][] P = {
        // Coxy Teal: CoxyDash x Mobile Monitor
        {0xFF0B1C22, 0xFF0E242B, 0xFF12292F, 0xFF183339, 0xFF214148, 0xFFE9FFFB, 0xFF7FA3A6, 0xFF9FC3C3,
         0xFF5EEAD4, 0xFF68DEFF, 0xFFFFC857, 0xFF06231F, 0xFFFFD166, 0xF226424E, 0xFA081620, 0xFF0E2A33, 0xFF07141A},
        // Midnight Blue
        {0xFF0A1220, 0xFF0D182A, 0xFF111E33, 0xFF17273F, 0xFF22344F, 0xFFEAF3FF, 0xFF7F93B0, 0xFFA3B6D1,
         0xFF68B5FF, 0xFF7DE3FF, 0xFFFFC857, 0xFF051426, 0xFFFFD166, 0xF2223554, 0xFA0A1222, 0xFF10203A, 0xFF060B15},
        // Ember: charcoal with warm orange
        {0xFF14100D, 0xFF1A1511, 0xFF211A15, 0xFF2A221B, 0xFF3A2E24, 0xFFFFF4EA, 0xFFA8978A, 0xFFC9B8A9,
         0xFFFF9A4D, 0xFFFFC46B, 0xFFFFD166, 0xFF2A1302, 0xFFFFD166, 0xF2402A1C, 0xFA140D09, 0xFF2A1A10, 0xFF0C0806},
        // Violet
        {0xFF120E1E, 0xFF171226, 0xFF1D172F, 0xFF251D3B, 0xFF33294D, 0xFFF3EEFF, 0xFF9B90B8, 0xFFBCB2D6,
         0xFFB59CFF, 0xFF8FD3FF, 0xFFFFC857, 0xFF1A0E33, 0xFFFFD166, 0xF2302650, 0xFA100C1C, 0xFF201638, 0xFF0A0712},
        // Graphite: neutral with green, close to the original 2.0
        {0xFF0A0C0F, 0xFF111419, 0xFF15191F, 0xFF1D232B, 0xFF232A33, 0xFFF2F5F8, 0xFF6B7684, 0xFFA9B4C0,
         0xFF4ADE80, 0xFF60A5FA, 0xFFFBBF24, 0xFF04170C, 0xFFFFD166, 0xF2262C35, 0xFA0B0D11, 0xFF141820, 0xFF07080A},
    };

    static { set(0); }

    static int dim(int c) { return (c & 0x00FFFFFF) | 0x26000000; }

    static void set(int i) {
        if (i < 0 || i >= P.length) i = 0;
        current = i;
        int[] p = P[i];
        BG = p[0]; SURFACE = p[1]; CARD = p[2]; CARD_HI = p[3]; STROKE = p[4]; TEXT = p[5]; MUTED = p[6]; SUB = p[7];
        ACCENT = p[8]; BLUE = p[9]; AMBER = p[10]; ON_ACCENT = p[11]; GOLD = p[12];
        GLASS_TOP = p[13]; GLASS_BOTTOM = p[14]; BG_TOP = p[15]; BG_BOTTOM = p[16];
        MUTED2 = blend(MUTED, TEXT, 0.25f);
        ACCENT_DIM = dim(ACCENT); BLUE_DIM = dim(BLUE); AMBER_DIM = dim(AMBER);
    }

    static int blend(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_theme", Context.MODE_PRIVATE); }

    /** Loads the saved theme. Called as the main screen starts. */
    public static void load(Context c) {
        try { set(sp(c).getInt("theme", 0)); } catch (Throwable ignored) {}
    }

    public static void save(Context c, int i) {
        sp(c).edit().putInt("theme", i).apply();
        set(i);
    }
}
