package com.onselozden.pcenvanter;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends BaseActivity {
    private LinearLayout liste;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("PC Envanter");
        LinearLayout ic = sayfaKur();
        Button ekle = Ui.buton(this, "+  Firma Ekle", true);
        ekle.setOnClickListener(v -> firmaDialog(null));
        ic.addView(ekle, Ui.tam(this, 4));
        liste = new LinearLayout(this);
        liste.setOrientation(LinearLayout.VERTICAL);
        ic.addView(liste, Ui.tam(this, 8));
    }

    @Override
    protected void onResume() {
        super.onResume();
        yenile();
    }

    private void yenile() {
        liste.removeAllViews();
        Veri v = Veri.al(this);
        List<Veri.Firma> l = new ArrayList<>(v.firmalar);
        Collator c = Veri.siralayici();
        l.sort((a, b2) -> c.compare(a.ad, b2.ad));
        if (l.isEmpty()) {
            TextView t = Ui.metin(this, "Henüz firma yok.\n“Firma Ekle” ile başlayın.", 15, Ui.soluk(this), false);
            t.setGravity(Gravity.CENTER);
            liste.addView(t, Ui.tam(this, 40));
            return;
        }
        for (Veri.Firma f : l) {
            LinearLayout k = Ui.kart(this, true);
            k.addView(Ui.metin(this, f.ad, 17, Ui.yazi(this), true));
            k.addView(Ui.metin(this, f.pcler.size() + " bilgisayar", 13, Ui.soluk(this), false), Ui.tam(this, 2));
            k.setOnClickListener(x -> startActivity(new Intent(this, FirmaActivity.class).putExtra("firma", f.id)));
            k.setOnLongClickListener(x -> { secenekler(f); return true; });
            liste.addView(k, Ui.tam(this, 10));
        }
    }

    private void secenekler(Veri.Firma f) {
        dialog().setTitle(f.ad)
                .setItems(new String[]{"Adını değiştir", "Sil"}, (d, i) -> {
                    if (i == 0) firmaDialog(f);
                    else sil(f);
                }).show();
    }

    private void sil(Veri.Firma f) {
        dialog().setTitle("Firma silinsin mi?")
                .setMessage(f.ad + " ve içindeki " + f.pcler.size() + " bilgisayar silinecek.")
                .setNegativeButton("Vazgeç", null)
                .setPositiveButton("Sil", (d, i) -> {
                    Veri v = Veri.al(this);
                    v.firmalar.remove(f);
                    v.kaydet();
                    yenile();
                }).show();
    }

    private void firmaDialog(Veri.Firma f) {
        EditText e = Ui.giris(this, "Firma adı", 5001);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        if (f != null) { e.setText(f.ad); e.setSelection(e.length()); }
        FrameLayout kap = new FrameLayout(this);
        int p = Ui.dp(this, 20);
        kap.setPadding(p, Ui.dp(this, 8), p, 0);
        kap.addView(e);
        dialog().setTitle(f == null ? "Firma Ekle" : "Firma Adı")
                .setView(kap)
                .setNegativeButton("Vazgeç", null)
                .setPositiveButton("Kaydet", (d, i) -> {
                    String ad = e.getText().toString().trim();
                    if (ad.isEmpty()) return;
                    Veri v = Veri.al(this);
                    if (f == null) {
                        Veri.Firma n = new Veri.Firma();
                        n.id = Veri.yeniId();
                        n.ad = ad;
                        v.firmalar.add(n);
                        v.kaydet();
                        startActivity(new Intent(this, FirmaActivity.class).putExtra("firma", n.id));
                    } else {
                        f.ad = ad;
                        v.kaydet();
                        yenile();
                    }
                }).show();
    }
}
