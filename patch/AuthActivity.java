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
        if (b != null) return; // recreated: the prompt is still showing
        String title = Tr.ts("Unlock your car");
        String sub = Tr.ts("Confirm it's you to unlock all doors");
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
            if (cmd != null) {
                com.overdrive.remote.widget.Widgets.INSTANCE.run(getApplicationContext(), cmd);
            } else {
                Runnable r = Auth.take(token);
                if (r != null) r.run();
            }
        } catch (Throwable ignored) {}
        finish();
        overridePendingTransition(0, 0);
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
