package com.onselozden.pcenvanter;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.SubMenu;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public abstract class BaseActivity extends Activity {
    private static final int TEMA_ACIK = 9001, TEMA_KOYU = 9002, HAKKINDA = 9003;
    private boolean temaKoyu;
    protected LinearLayout icerik;

    @Override
    protected void onCreate(Bundle b) {
        temaKoyu = Ui.koyu(this);
        setTheme(temaKoyu ? android.R.style.Theme_Material : android.R.style.Theme_Material_Light_DarkActionBar);
        super.onCreate(b);
        getWindow().setStatusBarColor(0xFF0B0E13);
        getWindow().setNavigationBarColor(0xFF0B0E13);
        if (getActionBar() != null) getActionBar().setBackgroundDrawable(new ColorDrawable(Ui.LACI));
    }

    protected LinearLayout sayfaKur() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Ui.zemin(this));
        icerik = new LinearLayout(this);
        icerik.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        icerik.setPadding(p, Ui.dp(this, 12), p, Ui.dp(this, 32));
        sv.addView(icerik, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        setContentView(sv);
        return icerik;
    }

    protected void geriOk() {
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Ui.koyu(this) != temaKoyu) recreate();
    }

    protected void ekMenu(Menu m) {}

    @Override
    public boolean onCreateOptionsMenu(Menu m) {
        ekMenu(m);
        SubMenu t = m.addSubMenu(Menu.NONE, 9000, 50, "Tema");
        MenuItem a = t.add(1, TEMA_ACIK, 0, "Beyaz (açık)");
        MenuItem k = t.add(1, TEMA_KOYU, 1, "Siyah (koyu)");
        t.setGroupCheckable(1, true, true);
        (temaKoyu ? k : a).setChecked(true);
        m.add(Menu.NONE, HAKKINDA, 60, "Hakkında");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) { finish(); return true; }
        if (id == TEMA_ACIK || id == TEMA_KOYU) {
            boolean k = id == TEMA_KOYU;
            if (k != temaKoyu) { Ui.koyuYap(this, k); recreate(); }
            return true;
        }
        if (id == HAKKINDA) { hakkinda(); return true; }
        return super.onOptionsItemSelected(item);
    }

    protected AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this, temaKoyu
                ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert);
    }

    private void hakkinda() {
        String surum = "1.0";
        try { surum = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) {}
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Ui.dp(this, 24);
        l.setPadding(p, p, p, Ui.dp(this, 8));
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        l.addView(logo, new LinearLayout.LayoutParams(Ui.dp(this, 80), Ui.dp(this, 80)));
        TextView ad = Ui.metin(this, "PC Envanter", 20, Ui.yazi(this), true);
        ad.setGravity(Gravity.CENTER);
        l.addView(ad, Ui.tam(this, 12));
        TextView s = Ui.metin(this, "Sürüm " + surum, 14, Ui.soluk(this), false);
        s.setGravity(Gravity.CENTER);
        l.addView(s, Ui.tam(this, 4));
        TextView a = Ui.metin(this, "Firma bilgisayar envanteri", 14, Ui.soluk(this), false);
        a.setGravity(Gravity.CENTER);
        l.addView(a, Ui.tam(this, 4));
        TextView h = Ui.metin(this, "Hazırlayan: Önsel Özden", 15, Ui.yazi(this), true);
        h.setGravity(Gravity.CENTER);
        l.addView(h, Ui.tam(this, 14));
        dialog().setView(l).setPositiveButton("Tamam", null).show();
    }
}
