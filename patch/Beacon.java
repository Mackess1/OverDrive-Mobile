package com.overdrive.remote.alive;

import android.content.Context;
import android.content.SharedPreferences;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

final class Beacon {
    static final String UUID = "d2385d27-3e07-4624-8fda-e4710b95776c";
    final int id;
    final byte[] key;

    private Beacon(int id, byte[] key) {
        this.id = id;
        this.key = key;
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("od_beacon", Context.MODE_PRIVATE);
    }

    static synchronized Beacon load(SharedPreferences p) {
        if (p.contains("id") && p.contains("key")) {
            try {
                byte[] key = Base64.getDecoder().decode(p.getString("key", ""));
                if (key.length == 32) return new Beacon(p.getInt("id", 0), key);
            } catch (IllegalArgumentException ignored) {}
        }
        return renew(p);
    }

    static synchronized Beacon renew(SharedPreferences p) {
        SecureRandom random = new SecureRandom();
        byte[] key = new byte[32];
        random.nextBytes(key);
        Beacon b = new Beacon(random.nextInt(), key);
        p.edit().putInt("id", b.id).putString("key", b.encoded())
                .remove("linked").remove("address").apply();
        return b;
    }

    String encoded() { return Base64.getEncoder().encodeToString(key); }

    static int window(long unixSeconds) { return (int)Math.floorDiv(unixSeconds, 30L); }

    static byte[] payload(int phoneId, byte[] key, long unixSeconds) {
        ByteBuffer data = ByteBuffer.allocate(17);
        data.put((byte)1).putInt(phoneId).putInt(window(unixSeconds));
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            mac.update(data.array(), 0, 9);
            return data.put(mac.doFinal(), 0, 8).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
