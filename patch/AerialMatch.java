package com.overdrive.remote.alive;

import java.util.Arrays;

/** Colour difference between two cameras that see the same patch of ground. No Android code, so it can be checked on a PC. */
final class AerialMatch {
    private AerialMatch() {}

    /**
     * log(a / b) for red, green and blue. Both are RGBA pictures of the same patch; alpha 0 means the camera can't see
     * that point. Close to 0 when the two disagree about what is there (a kerb or a wheel), so it can't tint the picture.
     */
    static float[] corner(byte[] a, byte[] b) {
        float[][] v = new float[4][a.length / 4];
        int n = 0;
        for (int i = 0; i + 3 < a.length; i += 4) {
            if ((a[i + 3] & 255) < 129 || (b[i + 3] & 255) < 129) continue;
            boolean ok = true;
            float sum = 0;
            for (int c = 0; c < 3; c++) {
                int p = a[i + c] & 255, q = b[i + c] & 255;
                if (p < 9 || q < 9 || p > 246 || q > 246) { ok = false; break; }
                sum += v[c][n] = (float) Math.log(p / (float) q);
            }
            if (ok) v[3][n++] = sum / 3;
        }
        float[] out = new float[3];
        if (n < a.length / 16) return out;
        float mid = median(v[3], n);
        for (int i = 0; i < n; i++) v[3][i] = Math.abs(v[3][i] - mid);
        float spread = median(v[3], n) / 0.2f, trust = 1 / (1 + spread * spread);
        float m = Math.max(-0.7f, Math.min(0.7f, mid));
        for (int c = 0; c < 3; c++) out[c] = trust * (m + Math.max(-0.25f, Math.min(0.25f, median(v[c], n) - mid)));
        return out;
    }

    private static float median(float[] v, int n) {
        float[] s = Arrays.copyOf(v, n);
        Arrays.sort(s);
        return s[n / 2];
    }
}
