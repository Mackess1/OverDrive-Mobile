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

    /** Picker groups: {title, first index, count}. Indexes never change, so saved choices stay valid. */
    public static final Object[][] GROUPS = {
        {"Classic", 0, 5}, {"Light", 5, 4}, {"True black", 9, 2}, {"Neon", 11, 3}, {"Nature", 14, 4},
        {"Luxury", 18, 2}, {"Retro", 20, 2}, {"Sport", 22, 2}, {"Accessibility", 24, 1},
    };

    public static final String[] NAMES = {
        "Coxy Teal", "Midnight Blue", "Ember", "Violet", "Graphite",
        "Arctic", "Paper", "Sakura", "Sandstone",
        "Pure Black", "Stealth",
        "Synthwave", "Cyberpunk", "Matrix",
        "Forest", "Ocean Deep", "Aurora", "Desert Dusk",
        "Rose Gold", "Royal",
        "Terminal Amber", "Vaporwave",
        "Racing Red", "Electric Lime",
        "High Contrast",
    };
    public static int current = 0;

    /** {bg, surface, card, cardHi, stroke, text, muted, sub, accent, blue, amber, onAccent, gold, glassTop, glassBottom, bgTop, bgBottom} */
    static final int[][] P = {
        // ---- Classic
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
        // ---- Light
        // Arctic: icy white with glacier blue
        {0xFFF2F6FA, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFE8EEF5, 0xFFD5DEE8, 0xFF0F1B2A, 0xFF5D6B7C, 0xFF3E4C5D,
         0xFF0062CC, 0xFF007C91, 0xFFB46A00, 0xFFFFFFFF, 0xFFD99A00, 0xF2FFFFFF, 0xFAEFF4FA, 0xFFFFFFFF, 0xFFE3ECF5},
        // Paper: warm off-white, ink and a red pen
        {0xFFF6F1E7, 0xFFFFFCF5, 0xFFFFFCF5, 0xFFEFE8DA, 0xFFDDD3C1, 0xFF1F1A14, 0xFF6E6457, 0xFF4A4238,
         0xFFC8372D, 0xFF2F5D8A, 0xFFB7791F, 0xFFFFFFFF, 0xFFB7791F, 0xF2FFFCF5, 0xFAF2ECDF, 0xFFFBF7EE, 0xFFEDE5D4},
        // Sakura: blossom pink on cream
        {0xFFFBF1F3, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF7E4E9, 0xFFEFD2DA, 0xFF2B1A20, 0xFF7D6168, 0xFF5A434A,
         0xFFC23A66, 0xFF7653C4, 0xFFA86410, 0xFFFFFFFF, 0xFFCF8A2E, 0xF2FFFFFF, 0xFAF9ECEF, 0xFFFFF7F9, 0xFFF4DEE4},
        // Sandstone: beige and terracotta
        {0xFFF1E8DC, 0xFFFAF4EC, 0xFFFAF4EC, 0xFFEADFCF, 0xFFD9CAB5, 0xFF2A2017, 0xFF7A6A58, 0xFF56483A,
         0xFFA44A28, 0xFF3F6B5B, 0xFF9C6612, 0xFFFFFFFF, 0xFFB8862B, 0xF2FAF4EC, 0xFAEDE3D5, 0xFFF7EFE4, 0xFFE6D9C6},
        // ---- True black (OLED)
        // Pure Black: true black, crisp white accent
        {0xFF000000, 0xFF000000, 0xFF0B0B0B, 0xFF151515, 0xFF222222, 0xFFFFFFFF, 0xFF8A8A8A, 0xFFBDBDBD,
         0xFFFFFFFF, 0xFF9AD0FF, 0xFFFFC857, 0xFF000000, 0xFFFFD166, 0xF2161616, 0xFA000000, 0xFF000000, 0xFF000000},
        // Stealth: black with a dim red, easy on the eyes at night
        {0xFF000000, 0xFF050303, 0xFF0D0808, 0xFF160D0D, 0xFF251414, 0xFFE8D6D6, 0xFF8E7070, 0xFFA88888,
         0xFFE5484D, 0xFFB06A6A, 0xFFD9822B, 0xFF1A0000, 0xFFD9822B, 0xF21A0E0E, 0xFA000000, 0xFF0A0303, 0xFF000000},
        // ---- Neon
        // Synthwave: purple night, hot pink and cyan
        {0xFF1A0B2E, 0xFF21103A, 0xFF281445, 0xFF331A55, 0xFF4A2675, 0xFFFFEEFF, 0xFFAA8CC8, 0xFFD2B8EA,
         0xFFFF4FD8, 0xFF2DE2E6, 0xFFFFB84D, 0xFF2A0024, 0xFFFFD166, 0xF2381C5E, 0xFA140824, 0xFF3A1060, 0xFF0D0518},
        // Cyberpunk: black and signal yellow with cyan
        {0xFF0B0B0D, 0xFF121215, 0xFF17171B, 0xFF202026, 0xFF2E2E36, 0xFFF4F4F0, 0xFF8C8C96, 0xFFBEBEC6,
         0xFFFCEE0A, 0xFF00F0FF, 0xFFFF2A6D, 0xFF141400, 0xFFFCEE0A, 0xF222222A, 0xFA0B0B0D, 0xFF1A1A10, 0xFF050506},
        // Matrix: phosphor green on black
        {0xFF020A04, 0xFF041007, 0xFF07170B, 0xFF0B2112, 0xFF12331C, 0xFFD8FFE0, 0xFF5E9A6C, 0xFF8FCB9C,
         0xFF00FF66, 0xFF7CFFB2, 0xFFC8FF4D, 0xFF001A0A, 0xFFC8FF4D, 0xF20E2A16, 0xFA020A04, 0xFF052410, 0xFF010502},
        // ---- Nature
        // Forest: deep green, moss and gold
        {0xFF0D1A12, 0xFF112218, 0xFF15291D, 0xFF1B3325, 0xFF26432F, 0xFFEEF7EF, 0xFF86A08C, 0xFFAAC4AF,
         0xFF7BD389, 0xFFA6D96A, 0xFFE9B949, 0xFF0A2410, 0xFFE9B949, 0xF2223F2C, 0xFA0B160F, 0xFF173322, 0xFF07110A},
        // Ocean Deep: abyssal blue, aqua and coral
        {0xFF041726, 0xFF061D30, 0xFF09243A, 0xFF0D2D47, 0xFF154060, 0xFFE6F7FF, 0xFF6E95AE, 0xFF97BCD2,
         0xFF2FD3E8, 0xFF4D9DFF, 0xFFFF8A65, 0xFF02222A, 0xFFFFC46B, 0xF2123A58, 0xFA03121F, 0xFF07304E, 0xFF020C15},
        // Aurora: night sky with green and violet lights
        {0xFF07111A, 0xFF0B1722, 0xFF0F1D2A, 0xFF142636, 0xFF1E3648, 0xFFEFFAF6, 0xFF7C97A4, 0xFFA6C2C8,
         0xFF3DF5A6, 0xFFB388FF, 0xFFFFD36E, 0xFF012316, 0xFFFFD36E, 0xF21A3346, 0xFA060E16, 0xFF0F2A3A, 0xFF06081A},
        // Desert Dusk: sunset purple fading to orange
        {0xFF1E1220, 0xFF251626, 0xFF2D1B2C, 0xFF372136, 0xFF4A2D46, 0xFFFFF0E8, 0xFFB08F98, 0xFFD3B4B6,
         0xFFFF8E5E, 0xFFE97AB0, 0xFFFFC857, 0xFF2A0E02, 0xFFFFD166, 0xF2422A42, 0xFA180E1A, 0xFF4A2030, 0xFF120A14},
        // ---- Luxury
        // Rose Gold: plum-brown with rose gold
        {0xFF1A1214, 0xFF20171A, 0xFF281C20, 0xFF312328, 0xFF433038, 0xFFFFF1EE, 0xFFAD9195, 0xFFD4B6B8,
         0xFFF2B8A2, 0xFFE6A3B8, 0xFFE8C07A, 0xFF2A1410, 0xFFE8C07A, 0xF23C2A2E, 0xFA150E10, 0xFF2E1C22, 0xFF0F0A0B},
        // Royal: deep navy with gold
        {0xFF0A0F24, 0xFF0D132C, 0xFF111835, 0xFF172042, 0xFF24305C, 0xFFF4F1E6, 0xFF8C92B0, 0xFFB7BBD1,
         0xFFE5C26B, 0xFF8AA4FF, 0xFFE5C26B, 0xFF1E1600, 0xFFE5C26B, 0xF21E2850, 0xFA080C1E, 0xFF141E46, 0xFF05081A},
        // ---- Retro
        // Terminal Amber: an old amber CRT
        {0xFF0E0A02, 0xFF140E03, 0xFF1A1304, 0xFF231A06, 0xFF34270B, 0xFFFFD9A0, 0xFF9C7A45, 0xFFCAA166,
         0xFFFFB000, 0xFFFFCC66, 0xFFFF7A1A, 0xFF1E1300, 0xFFFFB000, 0xF22A1F09, 0xFA0B0802, 0xFF1C1405, 0xFF080501},
        // Vaporwave: teal and pink pastels on deep violet
        {0xFF1B1633, 0xFF211B3D, 0xFF282048, 0xFF312856, 0xFF443A72, 0xFFF6F0FF, 0xFFA49CC8, 0xFFC9C2E6,
         0xFF7FFFD4, 0xFFFF9ECD, 0xFFFFD580, 0xFF0B2A22, 0xFFFFD580, 0xF2362D60, 0xFA16122A, 0xFF2E2460, 0xFF120E22},
        // ---- Sport
        // Racing Red: carbon fibre black with red
        {0xFF0E0E10, 0xFF141416, 0xFF1A1A1D, 0xFF232327, 0xFF323238, 0xFFF5F5F7, 0xFF85858F, 0xFFB5B5BE,
         0xFFFF3B30, 0xFFFF9F0A, 0xFFFFCC00, 0xFF1A0000, 0xFFFFCC00, 0xF226262B, 0xFA0B0B0D, 0xFF1E1012, 0xFF070708},
        // Electric Lime: charcoal with lime and volt
        {0xFF0F1210, 0xFF151915, 0xFF1A1F1A, 0xFF222922, 0xFF2F3A2F, 0xFFF1FBEF, 0xFF7E9480, 0xFFAEC4AE,
         0xFFC6FF3D, 0xFF3DE0FF, 0xFFFFD24D, 0xFF162200, 0xFFFFD24D, 0xF2262E26, 0xFA0C0F0C, 0xFF172214, 0xFF080A08},
        // ---- Accessibility
        // High Contrast: pure black, white text, yellow accent
        {0xFF000000, 0xFF000000, 0xFF000000, 0xFF111111, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFE0E0E0, 0xFFFFFFFF,
         0xFFFFE600, 0xFF6CF0FF, 0xFFFFE600, 0xFF000000, 0xFFFFE600, 0xF2000000, 0xFA000000, 0xFF000000, 0xFF000000},
    };

    /** True when the theme has a light background (dark text and dark system-bar icons). */
    public static boolean light() { return lum(BG) > 0.5f; }

    static float lum(int c) { return (0.299f * ((c >> 16) & 0xFF) + 0.587f * ((c >> 8) & 0xFF) + 0.114f * (c & 0xFF)) / 255f; }

    /** A translucent tint of the text colour: card fills and hairlines that work on dark and light themes. */
    public static int veil(int alpha) { return (TEXT & 0x00FFFFFF) | (alpha << 24); }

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
