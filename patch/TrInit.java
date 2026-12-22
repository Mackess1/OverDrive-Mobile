package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.Application;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

/**
 * Starts with the app process (before any screen or widget), loads the chosen language and
 * colour theme, and keeps every screen translated.
 */
public final class TrInit extends ContentProvider {
    @Override public boolean onCreate() {
        try {
            Tr.init(getContext());
            Th.load(getContext());
            Up.schedule(getContext());
            Notif.schedule(getContext());
            ((Application) getContext().getApplicationContext()).registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                public void onActivityCreated(Activity a, Bundle b) { Tr.attach(a); }
                public void onActivityStarted(Activity a) { Tr.attach(a); Insets.fit(a); if (FastService.on(a)) FastService.sync(a); }
                public void onActivityResumed(Activity a) { Tr.attach(a); Up.front = a; }
                public void onActivityPaused(Activity a) { if (Up.front == a) Up.front = null; }
                public void onActivityStopped(Activity a) {}
                public void onActivitySaveInstanceState(Activity a, Bundle b) {}
                public void onActivityDestroyed(Activity a) {}
            });
        } catch (Throwable ignored) {}
        return true;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
