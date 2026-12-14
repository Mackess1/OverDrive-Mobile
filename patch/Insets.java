package com.overdrive.remote.alive;

import android.app.Activity;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;

/**
 * Android 15 draws every app edge to edge, behind the status bar and the navigation buttons.
 * The main screen already makes room for them; this does the same for the other screens
 * (Live view, the clip player, sign-in, the car's web pages, widget settings), so their top
 * row and bottom buttons are never hidden under the bars or the keyboard.
 */
final class Insets {
    private Insets() {}

    static final int TAG = 0x7f0f0f2a;

    static void fit(Activity a) {
        String n = a.getClass().getName();
        if (!n.startsWith("com.overdrive.remote.") || n.endsWith(".MainActivity") || n.endsWith(".PickActivity")) return;
        ViewGroup content = (ViewGroup) a.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return;
        final View root = content.getChildAt(0);
        if (root.getTag(TAG) != null) return;
        final int[] base = {root.getPaddingLeft(), root.getPaddingTop(), root.getPaddingRight(), root.getPaddingBottom()};
        // Live view and the clip player: lift the camera / playback controls a little further up
        if (n.endsWith(".LiveActivity") || n.endsWith(".PlayerActivity"))
            base[3] += (int) (14 * a.getResources().getDisplayMetrics().density);
        root.setTag(TAG, base);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @SuppressWarnings("deprecation")
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                int l, t, r, b;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    android.graphics.Insets ime = in.getInsets(WindowInsets.Type.ime());
                    l = s.left; t = s.top; r = s.right; b = Math.max(s.bottom, ime.bottom);
                } else {
                    l = in.getSystemWindowInsetLeft(); t = in.getSystemWindowInsetTop();
                    r = in.getSystemWindowInsetRight(); b = in.getSystemWindowInsetBottom();
                }
                v.setPadding(base[0] + l, base[1] + t, base[2] + r, base[3] + b);
                return in;
            }
        });
        root.requestApplyInsets();
    }
}
