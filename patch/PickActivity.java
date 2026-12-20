package com.overdrive.remote.alive;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.Toast;

import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Invisible helper screen: opens the phone's photo picker, then saves the chosen photo
 * (scaled to at most 1600 px and turned upright) as the custom theme background.
 */
public final class PickActivity extends Activity {
    public static Runnable onPicked;
    /** "car": the picture becomes the car image (kept as PNG so a transparent background stays). */
    public static final String EXTRA_MODE = "mode";
    boolean car;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        car = "car".equals(getIntent().getStringExtra(EXTRA_MODE));
        if (b != null) return;
        Intent i;
        if (Build.VERSION.SDK_INT >= 33) i = new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*");
        else i = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        try { startActivityForResult(i, 7); }
        catch (Throwable t) {
            try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 7); }
            catch (Throwable t2) { finish(); }
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        final Uri uri = res == RESULT_OK && data != null ? data.getData() : null;
        if (uri == null) { finish(); return; }
        new Thread(new Runnable() { public void run() {
            boolean ok = false;
            try {
                if (car) saveCar(uri); else { save(uri); Bg.loadImage(PickActivity.this); }
                ok = true;
            } catch (Throwable ignored) {}
            final boolean fok = ok;
            runOnUiThread(new Runnable() { public void run() {
                if (!fok) Toast.makeText(PickActivity.this, Tr.ts("Couldn't use that photo"), Toast.LENGTH_SHORT).show();
                else if (onPicked != null) onPicked.run();
                finish();
            } });
        } }).start();
    }

    void saveCar(Uri uri) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        InputStream in = getContentResolver().openInputStream(uri);
        BitmapFactory.decodeStream(in, null, o);
        in.close();
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= 1400) s *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = s;
        o2.inPreferredConfig = Bitmap.Config.ARGB_8888;
        in = getContentResolver().openInputStream(uri);
        Bitmap b = BitmapFactory.decodeStream(in, null, o2);
        in.close();
        if (b == null) throw new Exception("decode");
        b = Car.trim(b);
        float scale = Math.min(1f, 1400f / Math.max(b.getWidth(), b.getHeight()));
        if (scale < 1f) b = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * scale), Math.round(b.getHeight() * scale), true);
        FileOutputStream out = new FileOutputStream(Car.imageFile(this));
        b.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        Car.cached = null;
    }

    /** A photo at most max pixels long, turned upright. */
    static Bitmap read(android.content.Context c, Uri uri, int max) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        InputStream in = c.getContentResolver().openInputStream(uri);
        BitmapFactory.decodeStream(in, null, o);
        in.close();
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= max) s *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = s;
        in = c.getContentResolver().openInputStream(uri);
        Bitmap b = BitmapFactory.decodeStream(in, null, o2);
        in.close();
        if (b == null) throw new Exception("decode");
        int rot = 0;
        try {
            in = c.getContentResolver().openInputStream(uri);
            android.media.ExifInterface ex = new android.media.ExifInterface(in);
            int or = ex.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1);
            rot = or == 6 ? 90 : or == 3 ? 180 : or == 8 ? 270 : 0;
            in.close();
        } catch (Throwable ignored) {}
        float scale = Math.min(1f, (float) max / Math.max(b.getWidth(), b.getHeight()));
        if (rot != 0 || scale < 1f) {
            Matrix m = new Matrix();
            m.postScale(scale, scale);
            m.postRotate(rot);
            b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        }
        return b;
    }

    void save(Uri uri) throws Exception {
        Bitmap b = read(this, uri, 1600);
        FileOutputStream out = new FileOutputStream(Bg.imageFile(this));
        b.compress(Bitmap.CompressFormat.JPEG, 88, out);
        out.close();
    }
}
