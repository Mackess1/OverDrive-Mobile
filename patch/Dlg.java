package com.overdrive.remote.alive;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.Locale;

/**
 * The app's pop-ups, restyled: a rounded glass card in the theme's colours over a blurred,
 * dimmed screen; a round icon badge that matches the action; centred title and message; and
 * two pill buttons side by side (red for actions such as unlock-all, power off, delete or sign
 * out). Lists and options get theme colours too. Every AlertDialog in the app comes through here.
 */
final class Dlg {
    private Dlg() {}

    static final int RED = 0xFFFF5A5F;
    static final int TAG = 0x7f0f0f3a;

    static int dp(View v, float x) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, x, v.getResources().getDisplayMetrics()); }

    static int sysId(String name) { return Resources.getSystem().getIdentifier(name, "id", "android"); }

    static int a(int c, int alpha) { return (c & 0x00FFFFFF) | (alpha << 24); }

    /** Called with a dialog that has been created but not yet shown. */
    static void prepare(final AlertDialog d) {
        try {
            d.create(); // builds the views now, so they can be styled before they appear
            final Window w = d.getWindow();
            if (w == null) return;
            final View decor = w.getDecorView();
            // window: glass card with margins, dim and blur behind
            GradientDrawable card = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Th.light() ? 0xFFFFFFFF : mix(Th.CARD_HI, Th.BG, 0.2f), Th.light() ? mix(Th.BG, 0xFFFFFFFF, 0.6f) : mix(Th.CARD, Th.BG, 0.45f)});
            card.setCornerRadius(dp(decor, 28));
            card.setStroke(dp(decor, 1), Th.veil(0x22));
            int inset = dp(decor, 18);
            w.setBackgroundDrawable(new InsetDrawable(card, inset, 0, inset, 0));
            int sw = decor.getResources().getDisplayMetrics().widthPixels;
            w.setLayout(Math.min(sw, dp(decor, 440)), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(Th.light() ? 0.35f : 0.55f);
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                    w.getAttributes().setBlurBehindRadius(dp(decor, 18));
                    w.setAttributes(w.getAttributes());
                } catch (Throwable ignored) {}
            }
            styleTop(d, decor);
            styleMessage(decor);
            ListView lv = d.getListView();
            if (lv != null) styleList(lv);
            recolorTree(decor);
            // keep restyling as the dialog fills in (lists, custom views) and after the app tweaks it
            decor.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                public void onGlobalLayout() { recolorTree(decor); }
            });
            d.setOnShowListener(new DialogInterface.OnShowListener() {
                public void onShow(DialogInterface di) {
                    styleButtons(d, decor, false);
                    // the app may colour the buttons right after show(); style again once it has
                    decor.post(new Runnable() { public void run() { styleButtons(d, decor, true); } });
                    View content = w.findViewById(android.R.id.content);
                    if (content != null) {
                        content.setAlpha(0f); content.setScaleX(0.92f); content.setScaleY(0.92f);
                        content.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240)
                            .setInterpolator(new OvershootInterpolator(1.2f)).start();
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    static int mix(int x, int y, float t) { return Th.blend(x, y, t); }

    // ------------------------------------------------------------ title + badge

    static void styleTop(AlertDialog d, View decor) {
        TextView title = (TextView) decor.findViewById(sysId("alertTitle"));
        View top = decor.findViewById(sysId("topPanel"));
        View tmpl = decor.findViewById(sysId("title_template"));
        View divider = decor.findViewById(sysId("titleDividerNoCustom"));
        if (divider != null) divider.setVisibility(View.GONE);
        boolean hasTitle = title != null && title.getText() != null && title.getText().length() > 0;
        if (!hasTitle) return;
        title.setSingleLine(false);
        title.setMaxLines(3);
        title.setGravity(Gravity.CENTER);
        title.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        title.setTextSize(19.5f);
        title.setTextColor(Th.TEXT);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        if (tmpl instanceof LinearLayout) {
            ((LinearLayout) tmpl).setGravity(Gravity.CENTER);
            tmpl.setPadding(dp(decor, 24), dp(decor, 4), dp(decor, 24), dp(decor, 2));
            ViewGroup.LayoutParams lp = title.getLayoutParams();
            if (lp instanceof LinearLayout.LayoutParams) { ((LinearLayout.LayoutParams) lp).weight = 1; lp.width = 0; }
        }
        View icon = decor.findViewById(android.R.id.icon);
        if (icon != null) icon.setVisibility(View.GONE);
        // badge above the title (not on pick-from-a-list dialogs)
        if (top instanceof LinearLayout && d.getListView() == null && top.getTag(TAG) == null) {
            top.setTag(TAG, Boolean.TRUE);
            String key = (title.getText() + " " + text(d.getButton(DialogInterface.BUTTON_POSITIVE))).toLowerCase(Locale.ROOT);
            boolean danger = danger(key);
            int color = danger ? RED : Th.ACCENT;
            FrameLayout badge = new FrameLayout(decor.getContext());
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(a(color, 0x26));
            bg.setStroke(dp(decor, 1), a(color, 0x55));
            badge.setBackground(bg);
            ImageView iv = new ImageView(decor.getContext());
            int res = decor.getResources().getIdentifier(iconFor(key, danger), "drawable", decor.getContext().getPackageName());
            if (res != 0) iv.setImageResource(res);
            iv.setImageTintList(ColorStateList.valueOf(color));
            badge.addView(iv, new FrameLayout.LayoutParams(dp(decor, 26), dp(decor, 26), Gravity.CENTER));
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(decor, 56), dp(decor, 56));
            bl.gravity = Gravity.CENTER_HORIZONTAL;
            bl.topMargin = dp(decor, 24);
            bl.bottomMargin = dp(decor, 12);
            ((LinearLayout) top).addView(badge, 0, bl);
            ((LinearLayout) top).setGravity(Gravity.CENTER_HORIZONTAL);
        } else if (top != null) {
            top.setPadding(top.getPaddingLeft(), dp(decor, 16), top.getPaddingRight(), top.getPaddingBottom());
        }
    }

    static String text(Button b) { return b == null || b.getText() == null ? "" : b.getText().toString(); }

    static boolean danger(String k) {
        String[] words = {"unlock", "turn off", "turn the car off", "power off", "delete", "remove", "sign out",
            "log out", "clear", "revoke", "reset", "disarm", "desbloquear", "eliminar", "cerrar sesión", "borrar",
            "déverrouiller", "supprimer", "se déconnecter", "effacer", "فتح القفل", "فتح جميع", "حذف", "تسجيل الخروج", "مسح", "إيقاف"};
        for (String w : words) if (k.contains(w)) return true;
        return false;
    }

    static String iconFor(String k, boolean danger) {
        if (k.contains("unlock") || k.contains("desbloq") || k.contains("déverr") || k.contains("فتح قفل")) return "ic_unlock";
        if (k.contains("lock") || k.contains("bloque") || k.contains("verrou") || k.contains("قفل")) return "ic_lock";
        if (k.contains("trunk") || k.contains("tailgate") || k.contains("maleter") || k.contains("coffre") || k.contains("صندوق")) return "ux_trunk";
        if (k.contains("climate") || k.contains("clima") || k.contains("تكييف")) return "ic_climate";
        if (k.contains("window") || k.contains("vent") || k.contains("ventana") || k.contains("vitre") || k.contains("نافذ") || k.contains("نوافذ")) return "ic_window";
        if (k.contains("car on") || k.contains("car off") || k.contains("power") || k.contains("encender") || k.contains("apagar") || k.contains("allumer") || k.contains("éteindre") || k.contains("إطفاء") || k.contains("تشغيل السيارة")) return "ic_power";
        if (k.contains("sign out") || k.contains("log out") || k.contains("sesión") || k.contains("déconnect") || k.contains("خروج")) return "ux_logout";
        if (k.contains("delete") || k.contains("remove") || k.contains("clear") || k.contains("elimin") || k.contains("borrar") || k.contains("supprim") || k.contains("effacer") || k.contains("حذف") || k.contains("مسح")) return "ux_delete";
        if (k.contains("update") || k.contains("actualiz") || k.contains("mise à jour") || k.contains("تحديث")) return "ux_download";
        if (k.contains("seat") || k.contains("position") || k.contains("asiento") || k.contains("siège") || k.contains("مقعد") || k.contains("وضعي")) return "ux_seat";
        if (k.contains("sentry") || k.contains("centinela") || k.contains("sentinelle") || k.contains("حراسة")) return "ic_shield";
        if (k.contains("charg") || k.contains("carga") || k.contains("شحن")) return "ic_bolt";
        if (k.contains("session") || k.contains("device") || k.contains("revoke") || k.contains("sesion") || k.contains("appareil") || k.contains("جلس") || k.contains("أجهزة")) return "ux_key";
        if (k.contains("reset") || k.contains("reinici") || k.contains("réinit")) return "ic_refresh";
        if (k.contains("find") || k.contains("horn") || k.contains("buscar") || k.contains("localiser") || k.contains("بوق")) return "ux_horn";
        if (k.contains("light") || k.contains("flash") || k.contains("luz") || k.contains("luces") || k.contains("feux") || k.contains("أضواء")) return "ic_light";
        if (k.contains("run") || k.contains("ejecutar") || k.contains("exécuter") || k.contains("تشغيل") || k.contains("تنفيذ")) return "ux_play";
        return danger ? "ux_warn" : "ux_info";
    }

    static void styleMessage(View decor) {
        TextView m = (TextView) decor.findViewById(android.R.id.message);
        if (m == null) return;
        m.setGravity(Gravity.CENTER);
        m.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        m.setTextSize(15f);
        m.setTextColor(Th.SUB);
        m.setLineSpacing(0f, 1.18f);
        m.setPadding(dp(decor, 24), dp(decor, 6), dp(decor, 24), dp(decor, 6));
        m.setTag(TAG, Boolean.TRUE);
    }

    // ------------------------------------------------------------ buttons

    static void styleButtons(AlertDialog d, View decor, boolean again) {
        Button pos = d.getButton(DialogInterface.BUTTON_POSITIVE);
        Button neg = d.getButton(DialogInterface.BUTTON_NEGATIVE);
        Button neu = d.getButton(DialogInterface.BUTTON_NEUTRAL);
        ViewGroup bar = pos != null ? (ViewGroup) pos.getParent() : neg != null ? (ViewGroup) neg.getParent() : null;
        if (bar == null) return;
        // red text from the app's own confirm helper means a risky action
        boolean danger = false;
        if (pos != null) {
            int c = pos.getCurrentTextColor();
            Object mine = pos.getTag(TAG + 1);
            if (mine instanceof Integer && (Integer) mine == c) danger = Boolean.TRUE.equals(pos.getTag(TAG)); // our own colour
            else { int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF; danger = r > 0xC0 && g < 0x90 && b < 0x90; }
            danger = danger || danger((text(pos) + " " + titleText(decor)).toLowerCase(Locale.ROOT));
            pos.setTag(TAG, danger);
        }
        if (bar instanceof LinearLayout) {
            LinearLayout ll = (LinearLayout) bar;
            ll.setOrientation(LinearLayout.HORIZONTAL);
            ll.setGravity(Gravity.CENTER);
            ll.setPadding(dp(decor, 16), dp(decor, 14), dp(decor, 16), dp(decor, 20));
        }
        for (int i = 0; i < bar.getChildCount(); i++) {
            View c = bar.getChildAt(i);
            if (!(c instanceof Button)) { c.setVisibility(View.GONE); continue; } // the spacer
            if (c.getVisibility() != View.VISIBLE) continue;
            Button b = (Button) c;
            boolean filled = b == pos;
            int col = filled ? (danger ? RED : Th.ACCENT) : 0;
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(decor, 100));
            g.setColor(col);
            if (!filled) g.setStroke(dp(decor, 1), Th.veil(0x33));
            b.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.veil(0x26)), g, null));
            b.setTextColor(filled ? (danger ? 0xFFFFFFFF : Th.ON_ACCENT) : Th.TEXT);
            if (filled) b.setTag(TAG + 1, b.getCurrentTextColor());
            b.setAllCaps(false);
            b.setTextSize(15.5f);
            b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            b.setStateListAnimator(null);
            b.setElevation(0);
            b.setMinHeight(0); b.setMinimumHeight(0);
            b.setPadding(dp(decor, 12), 0, dp(decor, 12), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(decor, 50), 1f);
            lp.setMargins(dp(decor, 5), 0, dp(decor, 5), 0);
            b.setLayoutParams(lp);
        }
        if (neu != null && neu.getVisibility() == View.VISIBLE) neu.setTextColor(Th.MUTED2);
    }

    static String titleText(View decor) {
        TextView t = (TextView) decor.findViewById(sysId("alertTitle"));
        return t == null || t.getText() == null ? "" : t.getText().toString();
    }

    // ------------------------------------------------------------ lists and custom views

    static void styleList(ListView lv) {
        lv.setDivider(null);
        lv.setDividerHeight(0);
        lv.setSelector(new RippleDrawable(ColorStateList.valueOf(Th.veil(0x22)), null, new ColorDrawable(0xFFFFFFFF)));
        lv.setPadding(dp(lv, 8), dp(lv, 4), dp(lv, 8), dp(lv, 8));
        lv.setClipToPadding(false);
        // Rows made while scrolling don't cause a layout pass, so style each one as it's added.
        lv.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            public void onChildViewAdded(View p, View c) { recolorTree(c); }
            public void onChildViewRemoved(View p, View c) {}
        });
    }

    /** Gives default (white-on-dark) text, checkmarks and fields the theme's colours. */
    static void recolorTree(View v) {
        if (v instanceof Button) return;
        if (v instanceof EditText) {
            EditText e = (EditText) v;
            if (e.getTag(TAG) == null) {
                e.setTag(TAG, Boolean.TRUE);
                e.setTextColor(Th.TEXT);
                e.setHintTextColor(Th.MUTED);
                e.setBackgroundTintList(ColorStateList.valueOf(Th.ACCENT));
            }
            return;
        }
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            if (t instanceof CheckedTextView) {
                ((CheckedTextView) t).setCheckMarkTintList(ColorStateList.valueOf(Th.ACCENT));
                if (t.getTag(TAG) == null) {
                    t.setTextSize(16f); t.setTag(TAG, Boolean.TRUE);
                    // The circles in choice lists are white by default, so they'd vanish on light themes.
                    t.setCompoundDrawableTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{Th.ACCENT, Th.MUTED2}));
                }
                if (t.getCurrentTextColor() != Th.TEXT) t.setTextColor(Th.TEXT);
                return;
            }
            if (t.getTag(TAG) != null || t.getId() == sysId("alertTitle")) return;
            int c = t.getCurrentTextColor();
            float lum = Th.luminance(c | 0xFF000000);
            if (lum > 0.6f) {
                int alpha = (c >>> 24);
                t.setTextColor(alpha > 0xD0 ? Th.TEXT : Th.MUTED2);
            }
            t.setTag(TAG, Boolean.TRUE);
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) recolorTree(g.getChildAt(i));
        }
    }
}
