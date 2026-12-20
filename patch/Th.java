package com.overdrive.remote.alive;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Runtime colour theme. Every theme colour in the app is read from these fields
 * (the patched code loads them with sget instead of fixed constants), so picking
 * a theme repaints the whole app after a quick restart of the screen.
 *
 * Themes 0-24 have hand-tuned palettes. Themes 25+ are built from a few key colours
 * by derive(), and most of them have an animated or patterned background (see Bg).
 * CUSTOM is the user's own theme, saved in preferences.
 */
public final class Th {
    private Th() {}

    public static int BG, SURFACE, CARD, CARD_HI, STROKE, TEXT, MUTED, MUTED2, SUB,
        ACCENT, ACCENT_DIM, BLUE, BLUE_DIM, AMBER, AMBER_DIM, ON_ACCENT, GOLD,
        GLASS_TOP, GLASS_BOTTOM, BG_TOP, BG_BOTTOM;

    /** Background extras: pattern (Bg.*), its second colour and strength; photo background. */
    public static int PATTERN, SECOND;
    public static float STRENGTH = 1f;
    public static boolean IMAGE, ORBS = true;
    public static int DIM = 55;

    public static final int CUSTOM = 999;
    public static int current = 0;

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
        // 25+
        "Racing Stripes", "Polka Dots", "Checkered Flag", "Carbon Fibre", "Honeycomb",
        "Tartan", "Zigzag", "Topographic", "Camo", "Circuit Board",
        "Lightning Storm", "Inferno", "Ocean Waves", "Rainy Night", "Snowfall",
        "Lava Lamp", "Frost", "Northern Lights",
        "Starfield", "Galaxy", "Warp Speed",
        "Digital Rain", "Bubblegum", "Confetti", "Candy Stripes", "Retro Grid", "8-Bit",
        "Halloween", "Festive", "Valentine", "Summer", "Autumn",
        "Ice Cyan", "Emerald Night", "Deep Lagoon",
    };

    /** Theme page sections, in browsing order: {title, theme indexes...}. */
    public static final Object[][] GROUPS = {
        {"Classic", new int[]{0, 1, 2, 3, 4}},
        {"Patterns", new int[]{25, 26, 27, 28, 29, 30, 31, 32, 33, 34}},
        {"Elements", new int[]{35, 36, 37, 38, 39, 40, 41, 42}},
        {"Space", new int[]{43, 44, 45}},
        {"Light", new int[]{5, 6, 7, 8}},
        {"True black", new int[]{9, 10}},
        {"Neon", new int[]{11, 12, 13}},
        {"Fun", new int[]{46, 47, 48, 49, 50, 51}},
        {"Nature", new int[]{14, 15, 16, 17}},
        {"Seasonal", new int[]{52, 53, 54, 55, 56}},
        {"Retro", new int[]{20, 21}},
        {"Sport", new int[]{22, 23}},
        {"Luxury", new int[]{18, 19}},
        {"Accessibility", new int[]{24}},
        {"Showroom", new int[]{57, 58, 59}},
    };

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

    /** Themes 25+: {pattern, bgTop, bg, bgBottom, accent, second, highlight}. */
    static final int[][] D = {
        // Patterns
        {Bg.STRIPES, 0xFF1C1C22, 0xFF121214, 0xFF08080A, 0xFFFF3B30, 0xFFF5F5F5, 0xFFFFCC00},
        {Bg.DOTS, 0xFF1B2350, 0xFF141A3A, 0xFF0B0F24, 0xFFFF7AB6, 0xFFFFD1E6, 0xFFFFD166},
        {Bg.CHECKER, 0xFF1A1A1A, 0xFF101010, 0xFF060606, 0xFFF5F5F5, 0xFFFF3B30, 0xFFFFCC00},
        {Bg.CARBON, 0xFF181B1E, 0xFF111315, 0xFF0A0B0C, 0xFF4FC3F7, 0xFF9E9E9E, 0xFFFFC857},
        {Bg.HEX, 0xFF241B0A, 0xFF1A1408, 0xFF0E0B04, 0xFFFFB300, 0xFFFFD54F, 0xFFFFE082},
        {Bg.PLAID, 0xFF1A2E22, 0xFF13231A, 0xFF0B140F, 0xFFE53935, 0xFFFBC02D, 0xFFFFD166},
        {Bg.ZIGZAG, 0xFF281B42, 0xFF1D1430, 0xFF120C1E, 0xFF00E5FF, 0xFFFF4081, 0xFFFFEA00},
        {Bg.TOPO, 0xFF142326, 0xFF0F1A1C, 0xFF0A1214, 0xFF80CBC4, 0xFFA5D6A7, 0xFFFFD166},
        {Bg.CAMO, 0xFF22271A, 0xFF1B1F14, 0xFF12150D, 0xFFA5C46A, 0xFF6B7F3A, 0xFFE0C068},
        {Bg.CIRCUIT, 0xFF061C15, 0xFF04140F, 0xFF020B08, 0xFF00E676, 0xFF18FFFF, 0xFFFFD740},
        // Elements
        {Bg.LIGHTNING, 0xFF1F1A3D, 0xFF0D0B1E, 0xFF05040C, 0xFFB388FF, 0xFFE1F5FE, 0xFFFFD54F},
        {Bg.FIRE, 0xFF0B0403, 0xFF170806, 0xFF3A0D04, 0xFFFF6D00, 0xFFFFAB00, 0xFFFFD54F},
        {Bg.WAVES, 0xFF062A44, 0xFF031A2C, 0xFF010C16, 0xFF29B6F6, 0xFF00E5FF, 0xFFFFCA28},
        {Bg.RAIN, 0xFF111A24, 0xFF0B1118, 0xFF06090D, 0xFF90CAF9, 0xFFB0BEC5, 0xFFFFCA28},
        {Bg.SNOW, 0xFF16263D, 0xFF0E1A2B, 0xFF070D16, 0xFF81D4FA, 0xFFFFFFFF, 0xFFFFD54F},
        {Bg.LAVA, 0xFF2A0F30, 0xFF1A0A1F, 0xFF0E0511, 0xFFFF5722, 0xFFFF4081, 0xFFFFC107},
        {Bg.FROST, 0xFFFFFFFF, 0xFFE8F4FB, 0xFFD3E9F6, 0xFF0277BD, 0xFF4FA3D1, 0xFFB26A00},
        {Bg.NORTHERN, 0xFF0A1426, 0xFF050B16, 0xFF02050C, 0xFF69F0AE, 0xFFB388FF, 0xFFFFD54F},
        // Space
        {Bg.STARS, 0xFF0A0C1A, 0xFF04050C, 0xFF010103, 0xFF82B1FF, 0xFFFFFFFF, 0xFFFFD54F},
        {Bg.GALAXY, 0xFF160B2E, 0xFF0A0618, 0xFF04020A, 0xFFEA80FC, 0xFF8C9EFF, 0xFFFFD54F},
        {Bg.WARP, 0xFF060818, 0xFF02030A, 0xFF000000, 0xFF40C4FF, 0xFFE1F5FE, 0xFFFFD740},
        // Fun
        {Bg.MATRIX, 0xFF021205, 0xFF010A03, 0xFF000400, 0xFF00FF66, 0xFFB9FFCF, 0xFFC8FF4D},
        {Bg.BUBBLES, 0xFFFFF3F8, 0xFFFDE7F1, 0xFFF8D3E4, 0xFFC2185B, 0xFFF06292, 0xFF8E24AA},
        {Bg.CONFETTI, 0xFFFFFFFF, 0xFFFBF8F2, 0xFFF1EBDF, 0xFF3D5AFE, 0xFFE91E63, 0xFFE65100},
        {Bg.STRIPES, 0xFFFFFFFF, 0xFFFFF5F7, 0xFFFBE0E7, 0xFFD81B60, 0xFFF48FB1, 0xFFAD1457},
        {Bg.GRID, 0xFF2A0845, 0xFF12052A, 0xFF0B0118, 0xFFFF2BD6, 0xFF00F0FF, 0xFFFFB84D},
        {Bg.PIXELS, 0xFF181E3A, 0xFF10142A, 0xFF0A0D1C, 0xFF00E676, 0xFFFF5252, 0xFFFFEB3B},
        // Seasonal
        {Bg.WEB, 0xFF1E1022, 0xFF120A14, 0xFF08040A, 0xFFFF7518, 0xFFB388FF, 0xFFFFC107},
        {Bg.SNOW, 0xFF14301F, 0xFF0D1F16, 0xFF07110C, 0xFFE53935, 0xFFFFFFFF, 0xFFFFD54F},
        {Bg.HEARTS, 0xFF3A0C18, 0xFF24070F, 0xFF140308, 0xFFFF4D6D, 0xFFFF8FA3, 0xFFFFD166},
        {Bg.SUNRAYS, 0xFFFFFDF5, 0xFFFFF6E0, 0xFFFFE9BF, 0xFFE65100, 0xFFFFB300, 0xFFBF360C},
        {Bg.LEAVES, 0xFF2A1A0E, 0xFF1C120A, 0xFF100A05, 0xFFFF8F00, 0xFFD84315, 0xFFFFC107},
        {Bg.NONE, 0xFF081C29, 0xFF040D15, 0xFF02070C, 0xFF35CFFF, 0xFF99EAFF, 0xFFFFBE60},
        {Bg.NONE, 0xFF09231E, 0xFF051510, 0xFF020C09, 0xFF2FE3A0, 0xFF69D9FF, 0xFFFFBD65},
        {Bg.NONE, 0xFF010505, 0xFF020B0C, 0xFF052021, 0xFF20D5C4, 0xFF71CFFF, 0xFFFFC369},
    };

    public static int count() { return P.length + D.length; }

    /** The 17-colour palette of a built-in theme. */
    public static int[] palette(int i) {
        if (i == CUSTOM) return Custom.palette();
        if (i < P.length) return P[i];
        int[] d = D[i - P.length];
        return derive(d[1], d[2], d[3], d[4], d[5], d[6], 0);
    }

    public static int patternOf(int i) {
        if (i == CUSTOM) return Custom.pattern;
        return i < P.length ? Bg.NONE : D[i - P.length][0];
    }

    public static int secondOf(int i) {
        if (i == CUSTOM) return Custom.second;
        return i < P.length ? P[i][9] : D[i - P.length][5];
    }

    public static String nameOf(int i) {
        if (i == CUSTOM) return "Custom";
        String name = NAMES[Math.max(0, Math.min(NAMES.length - 1, i))];
        return i >= 57 ? Tr.ts(name) : name;
    }

    // ------------------------------------------------------------ colour maths

    static float lin(int c) { double x = (c & 0xFF) / 255.0; return (float) (x <= 0.03928 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4)); }
    public static float luminance(int c) { return 0.2126f * lin(c >> 16) + 0.7152f * lin(c >> 8) + 0.0722f * lin(c); }
    public static float contrast(int a, int b) {
        float x = luminance(a), y = luminance(b);
        return (Math.max(x, y) + 0.05f) / (Math.min(x, y) + 0.05f);
    }

    /**
     * A full palette from a few key colours. text: 0 auto, 1 light text, 2 dark text.
     * On light backgrounds the accent is darkened until it reads.
     */
    public static int[] derive(int top, int bg, int bottom, int accent, int second, int highlight, int text) {
        boolean light = text == 0 ? luminance(bg) > 0.35f : text == 2;
        int tx = light ? blend(bg, 0xFF000000, 0.88f) : blend(bg, 0xFFFFFFFF, 0.93f);
        int acc = accent, hi = highlight, sec = second;
        for (int k = 0; k < 8 && contrast(acc, bg) < 3f; k++) acc = blend(acc, light ? 0xFF000000 : 0xFFFFFFFF, 0.15f);
        for (int k = 0; k < 8 && contrast(hi, bg) < 2.6f; k++) hi = blend(hi, light ? 0xFF000000 : 0xFFFFFFFF, 0.15f);
        for (int k = 0; k < 8 && contrast(sec, bg) < 2.4f; k++) sec = blend(sec, light ? 0xFF000000 : 0xFFFFFFFF, 0.15f);
        int onAcc = contrast(0xFFFFFFFF, acc) >= contrast(0xFF101010, acc) ? 0xFFFFFFFF : blend(acc, 0xFF000000, 0.88f);
        int surface = blend(bg, tx, 0.03f), card = blend(bg, tx, 0.06f), cardHi = blend(bg, tx, 0.10f), stroke = blend(bg, tx, 0.16f);
        int muted = blend(bg, tx, 0.52f), sub = blend(bg, tx, 0.70f);
        int gTop = light ? 0xF2FFFFFF : (blend(bg, tx, 0.13f) & 0x00FFFFFF) | 0xF2000000;
        int gBot = light ? (blend(bg, 0xFFFFFFFF, 0.5f) & 0x00FFFFFF) | 0xFA000000 : (blend(bg, 0xFF000000, 0.35f) & 0x00FFFFFF) | 0xFA000000;
        return new int[]{bg, surface, card, cardHi, stroke, tx, muted, sub, acc, sec, hi, onAcc, hi, gTop, gBot, top, bottom};
    }

    // ------------------------------------------------------------ apply

    static int dim(int c) { return (c & 0x00FFFFFF) | 0x26000000; }

    static void set(int i) {
        if (i != CUSTOM && (i < 0 || i >= count())) i = 0;
        current = i;
        int[] p = palette(i);
        BG = p[0]; SURFACE = p[1]; CARD = p[2]; CARD_HI = p[3]; STROKE = p[4]; TEXT = p[5]; MUTED = p[6]; SUB = p[7];
        ACCENT = p[8]; BLUE = p[9]; AMBER = p[10]; ON_ACCENT = p[11]; GOLD = p[12];
        GLASS_TOP = p[13]; GLASS_BOTTOM = p[14]; BG_TOP = p[15]; BG_BOTTOM = p[16];
        MUTED2 = blend(MUTED, TEXT, 0.25f);
        ACCENT_DIM = dim(ACCENT); BLUE_DIM = dim(BLUE); AMBER_DIM = dim(AMBER);
        PATTERN = patternOf(i);
        SECOND = secondOf(i);
        if (i == CUSTOM) { STRENGTH = Custom.strength / 100f; IMAGE = Custom.image; DIM = Custom.dim; ORBS = Custom.orbs; }
        else { STRENGTH = 1f; IMAGE = false; ORBS = true; }
    }

    static int blend(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** True when the theme has a light background (dark text and dark system-bar icons). */
    public static boolean light() { return luminance(TEXT) < 0.3f; }

    /** A translucent tint of the text colour: card fills and hairlines that work on dark and light themes. */
    public static int veil(int alpha) { return (TEXT & 0x00FFFFFF) | (alpha << 24); }

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_theme", Context.MODE_PRIVATE); }

    /** Loads the saved theme. Called as the app and the main screen start. */
    public static void load(Context c) {
        try {
            Custom.load(c);
            set(sp(c).getInt("theme", 0));
            if (current == CUSTOM && IMAGE) Bg.loadImage(c);
        } catch (Throwable ignored) {}
    }

    public static void save(Context c, int i) {
        sp(c).edit().putInt("theme", i).apply();
        set(i);
        if (i == CUSTOM && IMAGE) Bg.loadImage(c);
    }

    static { set(0); }

    /** The user's own theme. */
    public static final class Custom {
        public static int top = 0xFF0E2A33, bottom = 0xFF07141A, accent = 0xFF5EEAD4, second = 0xFF68DEFF, highlight = 0xFFFFD166;
        public static int pattern = Bg.NONE, strength = 100, dim = 55, text = 0;
        public static boolean gradient = true, image, orbs = true, blur;

        static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("od_custom", Context.MODE_PRIVATE); }

        public static void load(Context c) {
            SharedPreferences p = sp(c);
            top = p.getInt("top", top); bottom = p.getInt("bottom", bottom); accent = p.getInt("accent", accent);
            second = p.getInt("second", second); highlight = p.getInt("highlight", highlight);
            pattern = p.getInt("pattern", pattern); strength = p.getInt("strength", strength); dim = p.getInt("dim", dim);
            text = p.getInt("text", text); gradient = p.getBoolean("gradient", gradient); image = p.getBoolean("image", image);
            orbs = p.getBoolean("orbs", orbs); blur = p.getBoolean("blur", blur);
        }

        public static void save(Context c) {
            sp(c).edit().putInt("top", top).putInt("bottom", bottom).putInt("accent", accent).putInt("second", second)
                .putInt("highlight", highlight).putInt("pattern", pattern).putInt("strength", strength).putInt("dim", dim)
                .putInt("text", text).putBoolean("gradient", gradient).putBoolean("image", image).putBoolean("orbs", orbs)
                .putBoolean("blur", blur).apply();
        }

        public static int[] palette() {
            int b = gradient ? bottom : top;
            int mid = blend(top, b, 0.45f);
            return derive(top, mid, b, accent, second, highlight, text);
        }

        /** Copies the colours of a built-in theme as a starting point. */
        public static void from(int i) {
            int[] p = Th.palette(i);
            top = p[15]; bottom = p[16]; accent = p[8]; second = secondOf(i); highlight = p[12];
            pattern = patternOf(i); gradient = true; image = false; text = 0;
        }
    }
}
