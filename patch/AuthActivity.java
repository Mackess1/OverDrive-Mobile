package com.overdrive.remote.alive;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;

/** Shows the system fingerprint / face / PIN / pattern check, then runs the unlock. Invisible itself. */
public final class AuthActivity extends Activity {
    static final int REQ = 7700;
    String cmd;
    long token;
    boolean done;
    CancellationSignal cancel;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Tr.init(this);
        Intent i = getIntent();
        cmd = i == null ? null : i.getStringExtra("cmd");
        token = i == null ? 0 : i.getLongExtra("token", 0);
        if ("wifi".equals(cmd)) { wifi(); return; }
        if (cmd != null && cmd.startsWith("power")) {
            com.overdrive.remote.api.CarSnapshot s = null;
            try { s = com.overdrive.remote.CarRepo.INSTANCE.cached(getApplicationContext()); } catch (Throwable ignored) {}
            // Keep the command that is being confirmed, whatever the car reports in the meantime.
            if ("power".equals(cmd)) cmd = OdCmd.startCmd(this, s);
            else if (OdCmd.startsClimate(this)) cmd = "poweron".equals(cmd) ? "climateon" : s != null && !s.getAccOn() && s.getAcOn() ? "climateoff" : cmd;
            if (cmd.startsWith("climate")) { ok(); return; }
        }
        if (b != null) return; // recreated: the prompt is still showing
        String title = i == null ? null : i.getStringExtra("title");
        String sub = i == null ? null : i.getStringExtra("sub");
        if (cmd != null && cmd.startsWith("power")) {
            boolean on = "poweroff".equals(cmd);
            title = on ? "Turn your car off" : "Start your car";
            sub = on ? "Confirm it's you to switch the car off" : "Confirm it's you to switch the car on";
        }
        title = Tr.ts(title != null ? title : "Unlock your car");
        sub = Tr.ts(sub != null ? sub : "Confirm it's you to unlock all doors");
        if (!Auth.secure(this)) { plain(title, sub); return; }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                BiometricPrompt.Builder pb = new BiometricPrompt.Builder(this).setTitle(title).setSubtitle(sub);
                if (Build.VERSION.SDK_INT >= 30) {
                    pb.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK
                        | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
                } else {
                    pb.setDeviceCredentialAllowed(true);
                }
                cancel = new CancellationSignal();
                pb.build().authenticate(cancel, getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                    @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) { ok(); }
                    @Override public void onAuthenticationError(int code, CharSequence msg) { quit(); }
                });
            } else {
                KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                Intent k = km == null ? null : km.createConfirmDeviceCredentialIntent(title, sub);
                if (k == null) { quit(); return; }
                startActivityForResult(k, REQ);
            }
        } catch (Throwable t) {
            quit();
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ) { if (res == RESULT_OK) ok(); else quit(); }
    }

    void ok() {
        if (done) return;
        done = true;
        try {
            if (cmd != null && CmdReceiver.handles(cmd)) {
                sendBroadcast(CmdReceiver.intent(getApplicationContext(), cmd));
            } else if (cmd != null) {
                com.overdrive.remote.widget.Widgets.INSTANCE.run(getApplicationContext(), cmd);
            } else {
                Runnable r = Auth.take(token);
                if (r != null) r.run();
            }
        } catch (Throwable ignored) {}
        finish();
        overridePendingTransition(0, 0);
    }

    /** No screen lock on the phone: a plain Yes / Cancel question instead. */
    @SuppressWarnings("deprecation")
    void plain(String title, String sub) {
        try {
            android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(title).setMessage(sub)
                .setPositiveButton(Tr.ts("Yes"), new android.content.DialogInterface.OnClickListener() { public void onClick(android.content.DialogInterface x, int w) { ok(); } })
                .setNegativeButton(Tr.ts("Cancel"), new android.content.DialogInterface.OnClickListener() { public void onClick(android.content.DialogInterface x, int w) { quit(); } })
                .setOnCancelListener(new android.content.DialogInterface.OnCancelListener() { public void onCancel(android.content.DialogInterface x) { quit(); } })
                .create();
            d.show();
        } catch (Throwable t) { quit(); }
    }

    /** The widgets' Wi-Fi button: asks on or off, so it works without knowing the state, which is filled in when the car answers. */
    void wifi() {
        final String warn = Tr.ts("If this phone reaches the car over Wi-Fi, the app loses the connection until Wi-Fi is turned on in the car.");
        final android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(Tr.ts("The car's Wi-Fi")).setMessage(warn)
            .setPositiveButton(Tr.ts("Turn on"), (x, w) -> { cmd = "wifion"; ok(); })
            .setNegativeButton(Tr.ts("Turn off"), (x, w) -> { cmd = "wifioff"; ok(); })
            .setNeutralButton(Tr.ts("Cancel"), (x, w) -> quit())
            .setOnCancelListener(x -> quit()).create();
        d.show();
        OdKit.get(getApplicationContext(), "/api/network/wifi", 8000, j -> {
            if (j == null || !(j.opt("enabled") instanceof Boolean) || !d.isShowing() || isDestroyed()) return;
            d.setMessage(Tr.ts(j.optBoolean("enabled") ? "The car's Wi-Fi is on" : "The car's Wi-Fi is off") + ".\n\n" + warn);
        });
    }

    void quit() {
        if (done) return;
        done = true;
        if (cmd == null) Auth.take(token);
        finish();
        overridePendingTransition(0, 0);
    }

    @Override protected void onDestroy() {
        if (cancel != null && !done) try { cancel.cancel(); } catch (Throwable ignored) {}
        super.onDestroy();
    }
}
