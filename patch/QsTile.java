package com.overdrive.remote.alive;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import com.overdrive.remote.CarRepo;
import com.overdrive.remote.Prefs;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.widget.Widgets;

/**
 * Quick Settings tiles (the phone's pull-down panel): car lock, climate and find car.
 * They show the last known state and send the same commands as the widgets.
 */
public abstract class QsTile extends TileService {
    abstract int kind(); // 0 lock, 1 climate, 2 find, 3 power

    static final Class<?>[] ALL = {QsLock.class, QsClimate.class, QsFind.class, QsPower.class};

    /** Ask Android to redraw every tile (after a fresh snapshot or a command). */
    public static void refreshAll(Context c) {
        if (Build.VERSION.SDK_INT < 24) return;
        for (Class<?> k : ALL) {
            try { TileService.requestListeningState(c, new ComponentName(c, k)); } catch (Throwable ignored) {}
        }
    }

    CarSnapshot snap() {
        try { return CarRepo.INSTANCE.cached(getApplicationContext()); } catch (Throwable t) { return null; }
    }

    @Override public void onStartListening() { draw(snap()); }

    @Override public void onTileAdded() { draw(snap()); }

    void draw(CarSnapshot s) {
        Tile t = getQsTile();
        if (t == null) return;
        try { Tr.init(this); } catch (Throwable ignored) {}
        int k = kind();
        String label, sub;
        int state, icon;
        if (k == 0) {
            int lk = s == null ? 0 : s.getLockOverall();
            boolean locked = lk == 1;
            label = Tr.ts("Car lock");
            sub = s == null ? Tr.ts("Not synced") : Tr.ts(locked ? "Locked" : "Unlocked");
            state = s == null ? Tile.STATE_UNAVAILABLE : locked ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE;
            icon = res(locked || s == null ? "ic_lock" : "ic_unlock");
        } else if (k == 1) {
            boolean on = s != null && s.getAcOn();
            label = Tr.ts("Climate");
            Double cab = s == null ? null : s.getInsideTempC();
            sub = s == null ? Tr.ts("Not synced") : Tr.ts(on ? "On" : "Off") + (cab != null ? " · " + Units.temp(cab) : "");
            state = s == null ? Tile.STATE_UNAVAILABLE : on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE;
            icon = res("ic_climate");
        } else if (k == 3) {
            boolean on = s != null && s.getAccOn();
            label = Tr.ts("Car power");
            sub = s == null ? Tr.ts("Not synced") : Tr.ts(on ? "On" : "Off");
            state = s == null ? Tile.STATE_UNAVAILABLE : on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE;
            icon = res("wa_power");
        } else {
            label = Tr.ts("Find car");
            sub = Tr.ts("Flash & horn");
            state = Tile.STATE_INACTIVE;
            icon = res("ux_horn");
        }
        t.setLabel(label);
        if (Build.VERSION.SDK_INT >= 29) t.setSubtitle(sub);
        t.setContentDescription(label + ", " + sub);
        t.setState(state);
        if (icon != 0) t.setIcon(Icon.createWithResource(this, icon));
        t.updateTile();
    }

    int res(String name) { return getResources().getIdentifier(name, "drawable", getPackageName()); }

    @Override public void onClick() {
        CarSnapshot s = snap();
        int k = kind();
        Context app = getApplicationContext();
        try {
            if (k == 0) {
                boolean locked = s != null && s.getLockOverall() == 1;
                if (locked) {
                    boolean ask = true;
                    try { ask = new Prefs(app).getConfirmUnlock(); } catch (Throwable ignored) {}
                    if (ask) { confirm("unlock"); return; }
                    Widgets.INSTANCE.run(app, "unlock");
                } else Widgets.INSTANCE.run(app, "lock");
            } else if (k == 3) { auth("power"); return; }
            else if (k == 1) Widgets.INSTANCE.run(app, "climate");
            else Widgets.INSTANCE.run(app, "find");
        } catch (Throwable ignored) {}
        // show the change straight away; the next refresh confirms it
        Tile t = getQsTile();
        if (t != null && k < 2 && s != null) { t.setState(t.getState() == Tile.STATE_ACTIVE ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE); t.updateTile(); }
    }

    /** Start / stop asks for fingerprint or PIN, after closing the panel. */
    @SuppressWarnings("deprecation")
    void auth(String cmd) {
        Intent i = new Intent(this, AuthActivity.class).putExtra("cmd", cmd)
            .setData(android.net.Uri.parse("overdrive-tile://" + cmd))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 7301, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        } else {
            startActivityAndCollapse(i);
        }
    }

    /** Unlock asks first, in the app's confirmation card, after closing the panel. */
    @SuppressWarnings("deprecation")
    void confirm(String cmd) {
        Intent i = new Intent().setClassName(this, "com.overdrive.remote.ui.ConfirmActivity").putExtra("cmd", cmd)
            .setData(android.net.Uri.parse("overdrive-tile://" + cmd))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 7300, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        } else {
            startActivityAndCollapse(i);
        }
    }
}
