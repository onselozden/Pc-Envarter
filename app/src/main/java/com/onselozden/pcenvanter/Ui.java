package com.onselozden.pcenvanter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    static final int MAVI = 0xFF0A5CFF;
    static final int LACI = 0xFF14181F;

    private Ui() {}

    static boolean koyu(Context c) {
        return c.getSharedPreferences("ayar", Context.MODE_PRIVATE).getBoolean("koyu", false);
    }

    static void koyuYap(Context c, boolean k) {
        c.getSharedPreferences("ayar", Context.MODE_PRIVATE).edit().putBoolean("koyu", k).apply();
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static int zemin(Context c) { return koyu(c) ? 0xFF0F1318 : 0xFFF3F5F8; }
    static int kartRenk(Context c) { return koyu(c) ? 0xFF1C222B : 0xFFFFFFFF; }
    static int yazi(Context c) { return koyu(c) ? 0xFFE8EAED : 0xFF14181F; }
    static int soluk(Context c) { return koyu(c) ? 0xFF9AA3AF : 0xFF6B7280; }
    static int kenar(Context c) { return koyu(c) ? 0xFF2C3440 : 0xFFE1E5EA; }

    static GradientDrawable sekil(int renk, float yaricap, int kalinlik, int kenarRenk) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(renk);
        g.setCornerRadius(yaricap);
        if (kalinlik > 0) g.setStroke(kalinlik, kenarRenk);
        return g;
    }

    static Button buton(Context c, String metin, boolean ana) {
        Button b = new Button(c);
        b.setText(metin);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(ana ? 0xFFFFFFFF : MAVI);
        GradientDrawable s = sekil(ana ? MAVI : kartRenk(c), dp(c, 14), ana ? 0 : dp(c, 1), kenar(c));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(ana ? 0x40FFFFFF : 0x220A5CFF), s, null));
        b.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        b.setMinHeight(dp(c, 48));
        b.setMinimumHeight(dp(c, 48));
        return b;
    }

    static void stil(EditText e) {
        Context c = e.getContext();
        e.setTextColor(yazi(c));
        e.setHintTextColor(soluk(c));
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        e.setBackground(sekil(kartRenk(c), dp(c, 12), dp(c, 1), kenar(c)));
        e.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
    }

    static EditText giris(Context c, String ipucu, int id) {
        EditText e = new EditText(c);
        e.setId(id);
        e.setHint(ipucu);
        e.setSingleLine(true);
        stil(e);
        return e;
    }

    static LinearLayout kart(Context c, boolean tiklanir) {
        LinearLayout k = new LinearLayout(c);
        k.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable s = sekil(kartRenk(c), dp(c, 16), dp(c, 1), kenar(c));
        k.setBackground(tiklanir ? new RippleDrawable(ColorStateList.valueOf(0x220A5CFF), s, null) : s);
        k.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        k.setClickable(tiklanir);
        return k;
    }

    static TextView metin(Context c, String s, float sp, int renk, boolean kalin) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(renk);
        if (kalin) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static LinearLayout.LayoutParams tam(Context c, int ust) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, ust);
        return lp;
    }

    static String birlestir(String ayrac, String... parcalar) {
        StringBuilder b = new StringBuilder();
        for (String p : parcalar) {
            if (p == null || p.trim().isEmpty()) continue;
            if (b.length() > 0) b.append(ayrac);
            b.append(p.trim());
        }
        return b.toString();
    }
}
