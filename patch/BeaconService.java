package com.overdrive.remote.alive;

import android.Manifest;
import android.app.*;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.util.Log;

public final class BeaconService extends Service {
    static final String TITLE = "Phone signal", NEED = "Permission needed",
            FAILED = "This phone can't send it", OFF = "Bluetooth is off";
    private static final String CHANNEL = "od_beacon";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BluetoothLeAdvertiser advertiser;
    private AdvertisingSetCallback callback;
    private AdvertisingSet active;
    private boolean registered;

    static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 31 || c.checkSelfPermission(Manifest.permission.BLUETOOTH_ADVERTISE)
                == PackageManager.PERMISSION_GRANTED;
    }

    static void status(Context c, String s) {
        Beacon.prefs(c).edit().putString("status", s).apply();
    }

    static void sync(Context c) {
        try {
            Intent intent = new Intent(c, BeaconService.class);
            if (!Beacon.prefs(c).getBoolean("enabled", false) || !allowed(c)) {
                status(c, allowed(c) ? "Off" : NEED);
                c.stopService(intent);
            } else {
                c.startForegroundService(intent);
            }
        } catch (RuntimeException e) {
            Log.w(CHANNEL, "Service", e);
            status(c, allowed(c) ? FAILED : NEED);
        }
    }

    private final BroadcastReceiver radio = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(i.getAction())) restart();
        }
    };

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        try {
            if (!enabled()) return START_NOT_STICKY;
            String title = Tr.ts(TITLE);
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel(CHANNEL, title, NotificationManager.IMPORTANCE_LOW));
            startForeground(0xBEAC, new Notification.Builder(this, CHANNEL)
                    .setSmallIcon(android.R.drawable.stat_notify_more).setOngoing(true)
                    .setContentTitle(title).setContentText(Tr.ts("Helps your car notice you sooner.")).build());
            if (!registered) {
                IntentFilter filter = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
                if (Build.VERSION.SDK_INT >= 33) registerReceiver(radio, filter, RECEIVER_NOT_EXPORTED);
                else registerReceiver(radio, filter);
                registered = true;
            }
            restart();
            return START_STICKY;
        } catch (RuntimeException e) {
            fail(e);
            return START_NOT_STICKY;
        }
    }

    private boolean enabled() {
        if (Beacon.prefs(this).getBoolean("enabled", false) && allowed(this)) return true;
        stopRadio();
        status(this, allowed(this) ? "Off" : NEED);
        stopSelf();
        return false;
    }

    private BluetoothAdapter adapter() {
        return getSystemService(BluetoothManager.class).getAdapter();
    }

    private void restart() {
        stopRadio();
        try {
            if (!enabled()) return;
            BluetoothAdapter a = adapter();
            if (a == null) throw new IllegalStateException("No adapter");
            if (!a.isEnabled()) {
                status(this, OFF);
                return; // Keep the receiver alive for STATE_ON.
            }
            advertiser = a.getBluetoothLeAdvertiser();
            if (advertiser == null) throw new IllegalStateException("No advertiser");
            AdvertisingSetParameters params = new AdvertisingSetParameters.Builder()
                    .setLegacyMode(true).setConnectable(false).setScannable(true)
                    .setInterval(AdvertisingSetParameters.INTERVAL_MEDIUM)
                    .setTxPowerLevel(AdvertisingSetParameters.TX_POWER_MEDIUM).build();
            AdvertiseData data = new AdvertiseData.Builder().setIncludeDeviceName(false)
                    .addServiceUuid(ParcelUuid.fromString(Beacon.UUID)).build();
            callback = new AdvertisingSetCallback() {
                @Override public void onAdvertisingSetStarted(AdvertisingSet set, int power, int result) {
                    if (callback != this) return;
                    if (result != ADVERTISE_SUCCESS || set == null) {
                        fail(new IllegalStateException("Start " + result));
                        return;
                    }
                    active = set;
                    refresh();
                }

                @Override public void onScanResponseDataSet(AdvertisingSet set, int result) {
                    if (callback != this) return;
                    if (result != ADVERTISE_SUCCESS) fail(new IllegalStateException("Update " + result));
                    else status(BeaconService.this, "Sending");
                }

                @Override public void onAdvertisingSetStopped(AdvertisingSet set) {
                    if (callback == this) fail(new IllegalStateException("Stopped"));
                }
            };
            advertiser.startAdvertisingSet(params, data, response(System.currentTimeMillis()), null, null, callback);
        } catch (RuntimeException e) { fail(e); }
    }

    private AdvertiseData response(long now) {
        Beacon b = Beacon.load(Beacon.prefs(this));
        return new AdvertiseData.Builder().addManufacturerData(0xFFFF,
                Beacon.payload(b.id, b.key, now / 1000)).build();
    }

    private void refresh() {
        try {
            if (!enabled() || active == null) return;
            long now = System.currentTimeMillis();
            active.setScanResponseData(response(now));
            handler.postDelayed(this::refresh, Math.max(1L,
                    now - now % 30000 + 30000 - System.currentTimeMillis()));
        } catch (RuntimeException e) { fail(e); }
    }

    private void fail(RuntimeException e) {
        Log.w(CHANNEL, "Advertising", e);
        stopRadio();
        try {
            if (registered && allowed(this) && adapter() != null && !adapter().isEnabled()) {
                status(this, OFF);
                return;
            }
        } catch (RuntimeException ignored) {}
        status(this, allowed(this) ? FAILED : NEED);
        stopSelf();
    }

    private void stopRadio() {
        handler.removeCallbacksAndMessages(null);
        AdvertisingSetCallback old = callback;
        callback = null;
        active = null;
        try {
            if (old != null && advertiser != null) advertiser.stopAdvertisingSet(old);
        } catch (RuntimeException e) { Log.w(CHANNEL, "Stop", e); }
        advertiser = null;
    }

    @Override public void onDestroy() {
        stopRadio();
        try {
            if (registered) unregisterReceiver(radio);
        } catch (RuntimeException e) { Log.w(CHANNEL, "Receiver", e); }
        super.onDestroy();
    }
}
