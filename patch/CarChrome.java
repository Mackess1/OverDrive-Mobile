package com.overdrive.remote.alive;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.widget.Toast;

import com.overdrive.remote.Prefs;

import java.util.Arrays;

/** Lets the car's own pages, and nothing else, use the microphone (Communicate, Assistant). */
public final class CarChrome extends WebChromeClient {
    final Activity act;
    public CarChrome(Activity a) { act = a; }

    static String origin(String url) {
        if (url == null) return "";
        Uri u = Uri.parse(url);
        return u.getScheme() + "://" + u.getAuthority();
    }

    @Override public void onPermissionRequest(final PermissionRequest r) {
        Prefs p = new Prefs(act);
        String from = origin(r.getOrigin().toString());
        boolean car = from.equals(origin(p.getBaseUrl())) || from.equals(origin(p.getFallbackUrl()));
        if (!car || !Arrays.asList(r.getResources()).contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) { r.deny(); return; }
        if (act.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            r.deny();
            act.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 71);
            Tr.makeText(act, "Allow the microphone, then hold to talk again", Toast.LENGTH_LONG).show();
            return;
        }
        r.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
    }
}
