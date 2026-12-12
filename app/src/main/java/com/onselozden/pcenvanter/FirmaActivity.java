package com.onselozden.pcenvanter;

import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class FirmaActivity extends BaseActivity {
    private Veri.Firma firma;
    private LinearLayout liste;
    private TextView sayac;
    private EditText ara;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        firma = Veri.al(this).firma(getIntent().getStringExtra("firma"));
        if (firma == null) { finish(); return; }
        geriOk();
        setTitle(firma.ad);
        LinearLayout ic = sayfaKur();

        LinearLayout satir = new LinearLayout(this);
        satir.setOrientation(LinearLayout.HORIZONTAL);
        Button ekle = Ui.buton(this, "+  PC Ekle", true);
        ekle.setOnClickListener(v -> startActivity(new Intent(this, PcActivity.class).putExtra("firma", firma.id)));
        Button excel = Ui.buton(this, "Excel Paylaş", false);
        excel.setOnClickListener(v -> excelPaylas());
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        l2.leftMargin = Ui.dp(this, 10);
        satir.addView(ekle, l1);
        satir.addView(excel, l2);
        ic.addView(satir, Ui.tam(this, 4));

        ara = Ui.giris(this, "Ara (PC adı, kişi, IP, MAC, bölüm…)", 5101);
        ara.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            public void onTextChanged(CharSequence s, int a, int c, int d) {}
            public void afterTextChanged(Editable s) { yenile(); }
        });
        ic.addView(ara, Ui.tam(this, 12));

        sayac = Ui.metin(this, "", 13, Ui.soluk(this), false);
        ic.addView(sayac, Ui.tam(this, 10));
        liste = new LinearLayout(this);
        liste.setOrientation(LinearLayout.VERTICAL);
        ic.addView(liste, Ui.tam(this, 0));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (firma != null) { setTitle(firma.ad); yenile(); }
    }

    private static String kucuk(String s) { return s == null ? "" : s.toLowerCase(new Locale("tr", "TR")); }

    private void yenile() {
        liste.removeAllViews();
        String q = kucuk(ara.getText().toString().trim());
        List<Veri.Pc> l = new ArrayList<>();
        for (Veri.Pc p : Veri.sirali(firma)) {
            if (!q.isEmpty() && !kucuk(Ui.birlestir(" ", p.ad, p.kullanici, p.ip, p.mac, p.bolum, p.islemci, p.windows, p.notlar)).contains(q)) continue;
            l.add(p);
        }
        sayac.setText(q.isEmpty() ? "Toplam " + firma.pcler.size() + " bilgisayar" : l.size() + " sonuç");
        if (firma.pcler.isEmpty()) {
            TextView t = Ui.metin(this, "Henüz bilgisayar yok.\n“PC Ekle” ile ekleyin.", 15, Ui.soluk(this), false);
            t.setGravity(Gravity.CENTER);
            liste.addView(t, Ui.tam(this, 40));
            return;
        }
        String sonBolum = null;
        for (Veri.Pc p : l) {
            String bolum = p.bolum.trim().isEmpty() ? "Bölümsüz" : p.bolum.trim();
            if (!bolum.equals(sonBolum)) {
                sonBolum = bolum;
                int adet = 0;
                for (Veri.Pc x : l) if ((x.bolum.trim().isEmpty() ? "Bölümsüz" : x.bolum.trim()).equals(bolum)) adet++;
                liste.addView(Ui.metin(this, bolum.toUpperCase(new Locale("tr", "TR")) + "  ·  " + adet, 12, Ui.MAVI, true), Ui.tam(this, 16));
            }
            LinearLayout k = Ui.kart(this, true);
            k.addView(Ui.metin(this, p.ad.isEmpty() ? "(adsız)" : p.ad, 16, Ui.yazi(this), true));
            String s2 = Ui.birlestir("  ·  ", p.kullanici, p.ip, p.mac);
            if (!s2.isEmpty()) k.addView(Ui.metin(this, s2, 14, Ui.yazi(this), false), Ui.tam(this, 2));
            String s3 = Ui.birlestir("  ·  ", p.islemci, p.ram, p.disk, p.windows);
            if (!s3.isEmpty()) k.addView(Ui.metin(this, s3, 12, Ui.soluk(this), false), Ui.tam(this, 2));
            k.setOnClickListener(v -> startActivity(new Intent(this, PcActivity.class)
                    .putExtra("firma", firma.id).putExtra("pc", p.id)));
            k.setOnLongClickListener(v -> { sil(p); return true; });
            liste.addView(k, Ui.tam(this, 8));
        }
    }

    private void sil(Veri.Pc p) {
        dialog().setTitle("Silinsin mi?")
                .setMessage((p.ad.isEmpty() ? "(adsız)" : p.ad) + " listeden silinecek.")
                .setNegativeButton("Vazgeç", null)
                .setPositiveButton("Sil", (d, i) -> {
                    firma.pcler.remove(p);
                    Veri.al(this).kaydet();
                    yenile();
                }).show();
    }

    private void excelPaylas() {
        if (firma.pcler.isEmpty()) {
            Toast.makeText(this, "Önce bilgisayar ekleyin", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File f = XlsxYazici.yaz(this, firma, Veri.sirali(firma));
            Uri u = FileProvider.getUriForFile(this, getPackageName() + ".dosya", f);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            i.putExtra(Intent.EXTRA_STREAM, u);
            i.putExtra(Intent.EXTRA_SUBJECT, firma.ad + " PC Envanter");
            i.setClipData(ClipData.newRawUri("", u));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Excel'i paylaş"));
        } catch (Exception e) {
            Toast.makeText(this, "Excel oluşturulamadı: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
