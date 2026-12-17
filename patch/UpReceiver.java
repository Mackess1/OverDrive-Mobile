package com.overdrive.remote.alive;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Receives the install result from Android's PackageInstaller. */
public final class UpReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        Tr.init(c);
        Up.onStatus(c, intent);
    }
}
