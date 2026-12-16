package com.onselozden.pcenvanter;

import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends BaseActivity {
    private static final int YEDEKLE = 7101, GERI_YUKLE = 7102, KOD_EXCEL = 41;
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

    @Override
    protected void ekMenu(Menu m) {
        m.add(Menu.NONE, YEDEKLE, 10, "Yedekle (Excel)");
        m.add(Menu.NONE, GERI_YUKLE, 11, "Excel'den geri yükle");
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == YEDEKLE) { yedekle(); return true; }
        if (item.getItemId() == GERI_YUKLE) {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/octet-stream",
                    "application/zip", "application/vnd.ms-excel"});
            try { startActivityForResult(i, KOD_EXCEL); }
            catch (Exception e) { Toast.makeText(this, "Dosya seçici açılamadı", Toast.LENGTH_LONG).show(); }
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void yedekle() {
        Veri v = Veri.al(this);
        if (v.firmalar.isEmpty()) { Toast.makeText(this, "Yedeklenecek firma yok", Toast.LENGTH_SHORT).show(); return; }
        try {
            List<Veri.Firma> l = new ArrayList<>(v.firmalar);
            Collator c = Veri.siralayici();
            l.sort((a, b2) -> c.compare(a.ad, b2.ad));
            File f = XlsxYazici.yazHepsi(this, l);
            Uri u = FileProvider.getUriForFile(this, getPackageName() + ".dosya", f);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            i.putExtra(Intent.EXTRA_STREAM, u);
            i.putExtra(Intent.EXTRA_SUBJECT, "PC Envanter Yedek");
            i.setClipData(ClipData.newRawUri("", u));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Yedeği kaydet / paylaş"));
        } catch (Exception e) {
            Toast.makeText(this, "Yedek oluşturulamadı: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int kod, int sonuc, Intent data) {
        super.onActivityResult(kod, sonuc, data);
        if (kod != KOD_EXCEL || sonuc != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData();
        new Thread(() -> {
            String mesaj;
            try (InputStream in = getContentResolver().openInputStream(u)) {
                if (in == null) throw new IOException("dosya açılamadı");
                List<XlsxOkuyucu.Sayfa> sayfalar = XlsxOkuyucu.oku(in);
                mesaj = null;
                runOnUiThread(() -> aktar(sayfalar));
            } catch (XlsxOkuyucu.Hata e) {
                mesaj = e.getMessage();
            } catch (Exception e) {
                mesaj = "Excel okunamadı: " + e.getMessage();
            }
            if (mesaj != null) {
                String m = mesaj;
                runOnUiThread(() -> dialog().setTitle("Geri yüklenemedi").setMessage(m).setPositiveButton("Tamam", null).show());
            }
        }).start();
    }

    private void aktar(List<XlsxOkuyucu.Sayfa> sayfalar) {
        List<XlsxOkuyucu.Sayfa> adsiz = new ArrayList<>();
        for (XlsxOkuyucu.Sayfa s : sayfalar) if (s.firma.isEmpty()) adsiz.add(s);
        if (!adsiz.isEmpty()) {
            // Excel'de firma adı yoksa sor
            EditText e = Ui.giris(this, "Firma adı", 5002);
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            FrameLayout kap = new FrameLayout(this);
            int p = Ui.dp(this, 20);
            kap.setPadding(p, Ui.dp(this, 8), p, 0);
            kap.addView(e);
            dialog().setTitle("Bu Excel hangi firmanın?")
                    .setView(kap)
                    .setNegativeButton("Vazgeç", null)
                    .setPositiveButton("Devam", (d, i) -> {
                        String ad = e.getText().toString().trim();
                        if (ad.isEmpty()) return;
                        for (XlsxOkuyucu.Sayfa s : adsiz) s.firma = ad;
                        aktar(sayfalar);
                    }).show();
            return;
        }
        Veri v = Veri.al(this);
        int firma = 0, yeniFirma = 0, eklenen = 0, guncellenen = 0;
        for (XlsxOkuyucu.Sayfa s : sayfalar) {
            int[] r = v.iceAktar(s.firma, s.pcler);
            firma++;
            eklenen += r[0];
            guncellenen += r[1];
            yeniFirma += r[2];
        }
        v.kaydet();
        yenile();
        dialog().setTitle("Geri yükleme tamam")
                .setMessage(firma + " firma okundu (" + yeniFirma + " yeni firma).\n"
                        + eklenen + " bilgisayar eklendi, " + guncellenen + " güncellendi.\n\n"
                        + "Aynı PC adındakiler güncellenir, telefonda olup Excel'de olmayanlar silinmez.")
                .setPositiveButton("Tamam", null).show();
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
