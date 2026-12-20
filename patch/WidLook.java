package com.overdrive.remote.alive;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.Map;

/** Per-widget visual settings. Missing values preserve the original layouts and colours. */
final class WidLook {
    static final String[] STYLES = {"Original", "Touring", "Sport", "Minimal", "Glow", "Emerald", "Ice", "Aurora", "Sunset", "Carbon"};
    static final String[] ACCENTS = {"Auto", "Turquoise", "Blue", "Cyan", "Purple", "Pink", "Red", "Orange", "Yellow", "Green", "Mint", "White", "Black", "Custom"};
    static final int[] INK = {0, 0xff58dfc3, 0xff64afff, 0xff55ebff, 0xffbb94ff, 0xffff82bf,
        0xffff535c, 0xffff924e, 0xffffd250, 0xff42ce76, 0xffa6ffd6, -1, 0xff000000, 0};
    static final String[] KEYS = {"style", "color", "opacity", "top", "bottom", "accent", "ink", "border",
        "edge", "stroke", "radius", "darken", "noCar", "carSize", "reflection", "textColor", "textSize",
        "clock", "date", "name", "range", "pct", "bar", "updated", "padding", "shape", "icons"};
    final Map<String, Integer> values = new HashMap<>();
    String title = "", line = "";
    Bitmap photo;
    int w = 260, h = 130;

    int get(String k) {
        Integer v = values.get(k);
        if (v != null) return v;
        switch (k) {
            case "opacity": return 255;
            case "radius": return 24;
            case "darken": return 30;
            case "top": return 0xff344968;
            case "bottom": return 0xff101623;
            case "ink": case "stroke": return 0xff68d8ff;
            case "textSize": case "carSize": case "padding": return 1;
            default: return 0;
        }
    }
    boolean on(String k) { return get(k) != 0; }
    void set(String k, int v) {
        values.remove(k);
        if (get(k) != v) values.put(k, v);
    }

    void preset(int i) {
        set("style", i);
        set("color", new int[]{0,24,7,7,7,10,13,14,16,6}[i]);
        set("accent", new int[]{0,2,6,0,4,10,3,10,8,1}[i]);
        set("border", new int[]{0,1,2,0,3,1,1,0,0,1}[i]);
        set("edge", 0);
        set("opacity", 255);
        set("radius", 24);
        photo = null;
    }

    static File file(Context c, int id) { return new File(c.getFilesDir(), "w2_" + id + ".jpg"); }

    static WidLook load(Context c, int id) {
        WidLook a = new WidLook();
        SharedPreferences p = Wid.sp(c);
        for (String k : KEYS) a.set(k, p.getInt(id + ":" + k, a.get(k)));
        a.set("color", Wid.color(c, id));
        a.set("opacity", Wid.opacity(c, id));
        a.title = p.getString(id + ":title", "");
        a.line = p.getString(id + ":line", "");
        File f = file(c, id);
        if (f.isFile()) a.photo = BitmapFactory.decodeFile(f.getPath());
        try {
            Bundle b = AppWidgetManager.getInstance(c).getAppWidgetOptions(id);
            // Upright the launcher uses min width x max height; on its side, the other two.
            boolean side = c.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
            int w = b.getInt(side ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
            int h = b.getInt(side ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
            if (w > 40) a.w = w;
            if (h > 0) a.h = h;
        } catch (RuntimeException ignored) {}
        return a;
    }

    // Replace only after compression succeeds. A cancelled picker never reaches this method.
    boolean save(Context c, int id, boolean copy, boolean replacePhoto) {
        if (replacePhoto) {
            File f = file(c, id);
            if (photo == null) {
                if (f.exists() && !f.delete()) return false;
            } else {
                File tmp = new File(f.getPath() + ".tmp");
                try {
                    try (FileOutputStream out = new FileOutputStream(tmp)) {
                        if (!photo.compress(Bitmap.CompressFormat.JPEG, 90, out)) return false;
                    }
                    if (!tmp.renameTo(f)) return false;
                } catch (java.io.IOException e) { return false; }
                finally { tmp.delete(); }
            }
        }
        SharedPreferences.Editor e = Wid.sp(c).edit();
        for (String k : KEYS) {
            if (copy && ("shape".equals(k) || "icons".equals(k))) continue;
            if (values.containsKey(k)) e.putInt(id + ":" + k, get(k));
            else e.remove(id + ":" + k);
        }
        if (!copy) e.putString(id + ":title", title).putString(id + ":line", line);
        e.apply();
        return true;
    }

    Wid.Look resolve(Context c, int kind) {
        Wid.Look l = Wid.lookForColor(c, kind, get("color"));
        if (get("color") == Wid.COLORS.length - 1) {
            l.top = get("top"); l.bottom = get("bottom");
        }
        if (get("style") == 3 && get("color") == 7) l.bottom = l.top;
        if (get("style") == 7 && get("color") == 14) l.bottom = 0xff00645e;
        if (get("style") == 8 && get("color") == 16) l.top = 0xffb14926;
        if (photo != null || get("color") >= 9) {
            float light = (Color.luminance(l.top) + Color.luminance(l.bottom)) / 2;
            if (photo != null) {
                light = 0;
                for (int x = 1; x <= 7; x++) for (int y = 1; y <= 7; y++)
                    light += Color.luminance(Th.blend(photo.getPixel(x * photo.getWidth() / 8,
                        y * photo.getHeight() / 8), Color.BLACK, get("darken") / 100f)) / 49;
            }
            l.dark = light < .19f;
            l.text = l.dark ? -1 : 0xff111417;
            l.sub = l.muted = l.icon = l.dark ? 0xffedf2fa : 0xff253042;
            l.accent = l.dark ? 0xff5eead4 : 0xff087546;
        }
        if (on("accent")) l.accent = get("accent") == INK.length - 1 ? get("ink") : INK[get("accent")];
        if (on("textColor")) l.text = l.sub = l.muted = get("textColor") == 1 ? -1 :
            get("textColor") == 2 ? 0xff101318 : l.accent;
        return l;
    }

    Bitmap backdrop(Context c, Wid.Look l) {
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        float q = Math.min(1.5f, Math.min(dm.density, 720f / Math.max(w, h)));
        q = Math.min(q, (float) Math.sqrt(.44 * dm.widthPixels * dm.heightPixels / ((double) w * h)));
        int x = Math.max(1, (int)(w*q)), y = Math.max(1, (int)(h*q));
        Bitmap b = Bitmap.createBitmap(x, y, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        RectF rect = new RectF(0, 0, x, y);
        float r = get("radius") * q;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (photo == null && !on("style") && !on("border")) {
            p.setShader(new LinearGradient(0, 0, 0, y, l.top, l.bottom, Shader.TileMode.CLAMP));
            p.setAlpha(get("opacity"));
            cv.drawRoundRect(rect, r, r, p);
            return b;
        }
        int s = get("style");
        Path clip = new Path();
        clip.addRoundRect(rect, r, r, Path.Direction.CW);
        cv.clipPath(clip);
        cv.saveLayerAlpha(rect, get("opacity"));
        p.setShader(new LinearGradient(0, 0, s == 7 ? x : 0, y, l.top, l.bottom, Shader.TileMode.CLAMP));
        cv.drawRect(rect, p);
        p.setShader(null);
        if (photo != null) {
            float z = Math.max(x/(float)photo.getWidth(), y/(float)photo.getHeight());
            float dx = (x-photo.getWidth()*z)/2, dy = (y-photo.getHeight()*z)/2;
            p.setFilterBitmap(true);
            cv.drawBitmap(photo, null, new RectF(dx,dy,x-dx,y-dy), p);
            cv.drawColor((get("darken") * 255 / 100) << 24);
        } else if (s == 1) {
            p.setColor(0x38ffffff);
            p.setStrokeWidth(q);
            for (int i = -3; i <= 3; i++)
                cv.drawLine(x*(.72f+i*.035f), y*.57f, x*(.72f+i*.34f), y, p);
            for (float f : new float[]{.61f,.7f,.86f}) cv.drawLine(0,y*f,x,y*f,p);
        } else if (s == 2) {
            p.setColor(OdKit.alpha(l.accent, 90));
            p.setStrokeWidth(x*.042f);
            for (int i = 0; i < 3; i++) cv.drawLine(x*(.75f+i*.08f),0,x*(.36f+i*.08f),y,p);
        } else if (s == 4) {
            p.setShader(new RadialGradient(x*.76f,y*.67f,x*.65f,OdKit.alpha(l.accent,150),
                OdKit.alpha(l.accent,0), Shader.TileMode.CLAMP));
            cv.drawRect(rect,p);
            p.setShader(null);
        } else if (s == 9) {
            p.setColor(0x20ffffff);
            p.setStrokeWidth(2);
            p.setPathEffect(new DashPathEffect(new float[]{4,4},0));
            for (int i = -y; i < x; i += 4) cv.drawLine(i,0,i+y,y,p);
            p.setPathEffect(null);
        }
        if (on("border")) {
            int ink = new int[]{l.accent,-1,Color.BLACK,get("stroke")}[get("edge")];
            p.setStyle(Paint.Style.STROKE);
            p.setColor(ink);
            if (get("border") == 3) p.setShadowLayer(8*q,0,0,ink);
            float d = (get("border") == 2 ? 1.5f : .65f)*q;
            p.setStrokeWidth(2*d);
            rect.inset(d,d);
            cv.drawRoundRect(rect,Math.max(0,r-d),Math.max(0,r-d),p);
        }
        cv.restore();
        return b;
    }

    Bitmap artwork(Bitmap src) {
        if (src == null || (get("carSize") == 1 && !on("reflection"))) return src;
        int w = src.getWidth(), h = src.getHeight();
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float scale = new float[]{.74f,1f,1.14f}[get("carSize")];
        cv.scale(scale, scale, w/2f, h/2f);
        if (!on("reflection")) cv.drawBitmap(src,0,0,p);
        else {
            RectF dst = new RectF(.08f*w,0,.92f*w,.8f*h);
            cv.drawBitmap(src,null,dst,p);
            cv.save();
            cv.scale(1,-1,0,.78f*h);
            p.setAlpha(85);
            cv.drawBitmap(src,null,dst,p);
            cv.restore();
            p.setShader(new LinearGradient(0,.8f*h,0,h,-1,0,Shader.TileMode.CLAMP));
            p.setAlpha(255);
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            cv.drawRect(0,.8f*h,w,h,p);
        }
        return b;
    }

    // Layout membership for name, range, unit, updated, pct, eta, title, bar, car and lock.
    static final int[] KINDS = {0b01111,0b01011,0b00011,0b11011,0b01111,0b00010,0b10000,0b01011,0b11111,0b10000};

    void apply(Context c, RemoteViews v, Wid.Look l, int kind) {
        boolean shortRow = h < 90;
        int pad = get("padding");
        int content = Wid.id(c,"w2_content");
        if (content != 0) {
            int x = OdKit.dp(c, shortRow ? 6 : pad == 0 ? 8 : pad == 2 ? 20 : kind == 1 ? 12 : 14);
            v.setViewPadding(content,x,x,x,x);
        }
        for (String key : new String[]{"clock","date"}) {
            int id = Wid.id(c,"w2_" + key);
            if (id == 0) continue;
            v.setViewVisibility(id, on(key) && (!shortRow || h >= 64) ? 0 : 8);
            v.setTextColor(id,l.text);
        }
        int bar = Wid.id(c,"w2_bar");
        if (bar != 0 && kind != 2 && kind != 4 && android.os.Build.VERSION.SDK_INT >= 31)
            v.setColorStateList(bar,"setProgressTintList",on("accent") ?
                android.content.res.ColorStateList.valueOf(l.accent) : null);
        if (shortRow) {
            int row = Wid.id(c,"w2_brow");
            if (row != 0) v.setViewVisibility(row,8);
        }
        String[] keys = {"name","range","unit","updated","pct","eta","title","bar","car","lock"};
        int[] sp = {kind == 3 ? 16 : kind == 2 ? 15 : 11, kind == 3 ? 13 : 30,13,
            kind == 4 ? 11 : 10, kind == 3 ? 28 : kind == 1 ? 10 : 11,10,22,0,0,0};
        for (int i = 0; i < keys.length; i++) {
            String k = keys[i];
            int id = Wid.id(c,"w2_" + k);
            if (id == 0 || (KINDS[i] & (1 << kind)) == 0) continue;
            boolean hide = on(i == 2 ? "range" : i == 8 ? "noCar" : k);
            if (kind == 2 && i == 4) hide = on("pct") && on("range") && line.isEmpty();
            if (shortRow) hide |= i == 3 || i == 5 || i == 7 || i == 9 || (i == 4 && kind < 2)
                || (i == 0 && kind != 2 && h < 74) || (i == 8 && (kind == 3 || kind == 4));
            v.setViewVisibility(id,hide ? 8 : 0);
            if (sp[i] == 0) continue;
            if (on("textColor")) v.setTextColor(id,l.text);
            float size = sp[i] * (get("textSize") == 0 ? .83f : get("textSize") == 2 ? 1.16f : 1f);
            v.setTextViewTextSize(id,android.util.TypedValue.COMPLEX_UNIT_SP,shortRow ? Math.min(16,size) : size);
        }
        if (!title.isEmpty()) {
            int id = Wid.id(c,kind == 4 ? "w2_title" : "w2_name");
            if (id != 0) v.setTextViewText(id,title);
        }
        if (!line.isEmpty()) {
            int id = Wid.id(c,kind == 2 ? "w2_pct" : "w2_updated");
            if (id != 0) v.setTextViewText(id,line);
        }
    }
}
