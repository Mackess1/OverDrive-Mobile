package com.overdrive.remote.alive;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class BeaconBoot extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) return;
        if (Beacon.prefs(c).getBoolean("enabled", false)) BeaconService.sync(c);
        if (FastService.on(c)) FastService.sync(c);
    }
}
