package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;

/**
 * Unlocking asks for the phone's own fingerprint, face, PIN, pattern or password instead of a Yes/No popup.
 * Phones with no screen lock keep the popup.
 */
public final class Auth {
    private Auth() {}
    static final String UNLOCK_TITLE = "Unlock the car?";

    static Runnable pending;
    static long pendingAt;

    public static boolean secure(Context c) {
        try {
            KeyguardManager km = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isDeviceSecure();
        } catch (Throwable t) { return false; }
    }

    /** In-app unlock: verify, then run {@code go}. Without a screen lock, {@code popup} runs instead. */
    public static void unlock(Activity a, Runnable go, Runnable popup) {
        if (a == null || !secure(a)) { if (popup != null) popup.run(); return; }
        pending = go;
        pendingAt = System.currentTimeMillis();
        try {
            a.startActivity(new Intent(a, AuthActivity.class).putExtra("token", pendingAt));
            a.overridePendingTransition(0, 0);
        } catch (Throwable t) {
            pending = null;
            if (popup != null) popup.run();
        }
    }

    /** In-app: verify with a custom title (Start / stop car), then run {@code go}; no screen lock → a plain question. */
    public static void confirm(Activity a, String title, String sub, Runnable go) {
        if (a == null) return;
        pending = go;
        pendingAt = System.currentTimeMillis();
        try {
            a.startActivity(new Intent(a, AuthActivity.class).putExtra("token", pendingAt).putExtra("title", title).putExtra("sub", sub));
            a.overridePendingTransition(0, 0);
        } catch (Throwable t) { pending = null; }
    }

    /** Called from the original pages' confirm(): handles "Unlock the car?"; returns true when it took over. */
    public static boolean page(Activity a, String title, final Object fn) {
        if (!UNLOCK_TITLE.equals(title) || a == null || !secure(a)) return false;
        unlock(a, new Runnable() { public void run() {
            try { ((kotlin.jvm.functions.Function0) fn).invoke(); } catch (Throwable ignored) {}
        } }, null);
        return true;
    }

    /** Called at the start of the widget/tile confirm screen; returns true when it took over. */
    public static boolean intercept(Activity a) {
        try {
            String cmd = a.getIntent() == null ? null : a.getIntent().getStringExtra("cmd");
            if (!"unlock".equals(cmd) || !secure(a)) return false;
            a.startActivity(new Intent(a, AuthActivity.class).putExtra("cmd", cmd)
                .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
            a.finish();
            a.overridePendingTransition(0, 0);
            return true;
        } catch (Throwable t) { return false; }
    }

    static Runnable take(long token) {
        Runnable r = pending;
        if (r == null || token != pendingAt || System.currentTimeMillis() - pendingAt > 120000) return null;
        pending = null;
        return r;
    }
}
