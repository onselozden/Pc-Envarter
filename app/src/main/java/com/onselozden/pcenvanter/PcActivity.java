package com.onselozden.pcenvanter;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class PcActivity extends BaseActivity {
    private static final int KOD_KAMERA = 11, KOD_GALERI = 12, KOD_TARA = 13, KOD_SES_KUL = 31, KOD_SES_BOL = 32, SIL = 7001;
    private static final int MOD_TUMU = 0, MOD_IP = 1;

    private Veri.Firma firma;
    private Veri.Pc pc;
    private TextView adUyari;
    private boolean adProgramla;
    private EditText edAd, edIp, edMac, edKul, edCpu, edRam, edWin, edNot;
    private AutoCompleteTextView edBolum;
    private int mod = MOD_TUMU;
    private TextRecognizer okuyucu;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Veri v = Veri.al(this);
        firma = v.firma(getIntent().getStringExtra("firma"));
        if (firma == null) { finish(); return; }
        String pcId = b != null ? b.getString("pc", getIntent().getStringExtra("pc")) : getIntent().getStringExtra("pc");
        pc = Veri.pc(firma, pcId);
        if (b != null) mod = b.getInt("mod", MOD_TUMU);
        geriOk();
        
        // 3 sayfa: 1) PC adı / işlemci / RAM / Windows  2) Ağ  3) Kullanıcı / bölüm / not
        LinearLayout kok = new LinearLayout(this);
        kok.setOrientation(LinearLayout.VERTICAL);
        kok.setBackgroundColor(Ui.zemin(this));
        android.widget.FrameLayout govde = new android.widget.FrameLayout(this);
        kok.addView(govde, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        altBar = new LinearLayout(this);
        altBar.setOrientation(LinearLayout.HORIZONTAL);
        int ap = Ui.dp(this, 12);
        altBar.setPadding(ap, ap / 2, ap, ap);
        altBar.setBackgroundColor(Ui.zemin(this));
        kok.addView(altBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        setContentView(kok);
        LinearLayout[] ic = new LinearLayout[3];
        tekParca = pc != null; // düzenlerken tek sayfa, yeni eklerken 3 adım
        LinearLayout hepsi = null;
        if (tekParca) {
            android.widget.ScrollView sv = new android.widget.ScrollView(this);
            sv.setFillViewport(true);
            hepsi = new LinearLayout(this);
            hepsi.setOrientation(LinearLayout.VERTICAL);
            sv.addView(hepsi, new android.widget.ScrollView.LayoutParams(-1, -2));
            govde.addView(sv, new android.widget.FrameLayout.LayoutParams(-1, -1));
        }
        for (int i = 0; i < 3; i++) {
            if (tekParca) {
                ic[i] = new LinearLayout(this);
                ic[i].setOrientation(LinearLayout.VERTICAL);
                int pd = Ui.dp(this, 16);
                ic[i].setPadding(pd, Ui.dp(this, i == 0 ? 10 : 14), pd, Ui.dp(this, 4));
                hepsi.addView(ic[i]);
                sayfalar[i] = ic[i];
                continue;
            }
            android.widget.ScrollView sv = new android.widget.ScrollView(this);
            sv.setFillViewport(true);
            ic[i] = new LinearLayout(this);
            ic[i].setOrientation(LinearLayout.VERTICAL);
            int pd = Ui.dp(this, 16);
            ic[i].setPadding(pd, Ui.dp(this, 10), pd, Ui.dp(this, 8));
            sv.addView(ic[i], new android.widget.ScrollView.LayoutParams(-1, -2));
            sayfalar[i] = sv;
            govde.addView(sv, new android.widget.FrameLayout.LayoutParams(-1, -1));
        }

        // ---- 1. sayfa
        LinearLayout ok = Ui.kart(this, false);
        ok.addView(Ui.metin(this, "Win + Pause ekranını (Hakkında / Sistem) kameraya tutun", 13, Ui.soluk(this), false));
        ok.addView(okumaSatiri("📹  Ekrandan Oku", MOD_TUMU), Ui.tam(this, 10));
        ic[0].addView(ok, Ui.tam(this, 0));

        edAd = Ui.giris(this, "Örn. DESKTOP-AB12CD", 6001);
        edAd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        alan(ic[0], "PC Adı", edAd);
        adUyari = Ui.metin(this, "⚠ Sarı harfleri kontrol edin: I ↔ 1, O ↔ 0 ↔ Q karışabilir", 12, 0xFFE0A000, true);
        adUyari.setVisibility(android.view.View.GONE);
        ic[0].addView(adUyari, Ui.tam(this, 4));
        edAd.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b2, int d) {}
            public void onTextChanged(CharSequence c, int a, int b2, int d) {}
            public void afterTextChanged(android.text.Editable e) { if (!adProgramla) adUyari.setVisibility(android.view.View.GONE); }
        });
        edCpu = Ui.giris(this, "Örn. Intel Core i5-10400", 6005);
        alan(ic[0], "İşlemci", edCpu);
        edRam = Ui.giris(this, "Örn. 16 GB", 6006);
        alan(ic[0], "RAM", edRam);
        edWin = Ui.giris(this, "Örn. Windows 11 Pro 24H2", 6010);
        alan(ic[0], "Windows", edWin);

        // ---- 2. sayfa
        LinearLayout ag = Ui.kart(this, false);
        ag.addView(Ui.metin(this, "Ethernet / Wi-Fi özellikleri, Ayrıntılar penceresi ya da ipconfig /all ekranını tutun",
                13, Ui.soluk(this), false));
        ag.addView(okumaSatiri("📹  Ağ Oku (IP + MAC)", MOD_IP), Ui.tam(this, 10));
        ic[1].addView(ag, Ui.tam(this, 0));
        edIp = Ui.giris(this, "Örn. 10.20.24.55", 6002);
        edIp.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        alan(ic[1], "IP Adresi", edIp);
        edMac = Ui.giris(this, "Örn. 00-1A-2B-3C-4D-5E", 6009);
        edMac.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        alan(ic[1], "MAC Adresi", edMac);

        // ---- 3. sayfa
        edKul = Ui.giris(this, "Ad Soyad", 6003);
        edKul.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        alan(ic[2], "Kullanan Kişi", mikrofonlu(edKul, KOD_SES_KUL));
        edBolum = new AutoCompleteTextView(this);
        edBolum.setId(6004);
        edBolum.setHint("Muhasebe, Satış…");
        edBolum.setSingleLine(true);
        edBolum.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        Ui.stil(edBolum);
        edBolum.setThreshold(1);
        edBolum.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, new ArrayList<>(v.bolumler)));
        edBolum.setOnClickListener(x -> edBolum.showDropDown());
        edBolum.setOnFocusChangeListener((x, f) -> { if (f) edBolum.post(edBolum::showDropDown); });
        alan(ic[2], "Bölüm", mikrofonlu(edBolum, KOD_SES_BOL));
        edNot = Ui.giris(this, "İsteğe bağlı", 6008);
        edNot.setSingleLine(false);
        edNot.setMinLines(3);
        edNot.setGravity(Gravity.TOP | Gravity.START);
        edNot.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        alan(ic[2], "Not", edNot);

        if (pc != null && b == null) {
            edAd.setText(pc.ad); edIp.setText(pc.ip); edMac.setText(pc.mac); edKul.setText(pc.kullanici);
            edBolum.setText(pc.bolum); edCpu.setText(pc.islemci); edRam.setText(pc.ram);
            edWin.setText(pc.windows); edNot.setText(pc.notlar);
        }
        sayfaGoster(b != null ? b.getInt("sayfa", 0) : 0);
        // Yeni PC: kamera kendiliğinden açılsın
        if (b == null && pc == null) onizle(() -> canliTara(MOD_TUMU));
    }

    private final android.view.View[] sayfalar = new android.view.View[3];
    private LinearLayout altBar;
    private int sayfa;
    private static final String[] SAYFA_AD = {"Bilgisayar", "Ağ", "Kullanıcı"};

    private void onizle(Runnable r) { altBar.postDelayed(r, 250); }

    private boolean tekParca;

    private void sayfaGoster(int n) {
        if (tekParca) {
            setTitle("PC Düzenle");
            altBar.removeAllViews();
            barButon("Kaydet", true, 1, x -> { if (kaydet()) finish(); });
            return;
        }
        sayfa = Math.max(0, Math.min(2, n));
        for (int i = 0; i < 3; i++) sayfalar[i].setVisibility(i == sayfa ? android.view.View.VISIBLE : android.view.View.GONE);
        setTitle((pc == null ? "PC Ekle" : "PC Düzenle") + " · " + (sayfa + 1) + "/3 " + SAYFA_AD[sayfa]);
        altBar.removeAllViews();
        boolean duzenle = pc != null;
        if (sayfa > 0) barButon("‹ Geri", false, 1, x -> sayfaGoster(sayfa - 1));
        if (duzenle) barButon("Kaydet", sayfa == 2, 1, x -> { if (kaydet()) finish(); });
        if (sayfa < 2) barButon("İleri ›", true, 1, x -> ileri());
        if (sayfa == 2 && !duzenle) {
            barButon("Bitti + Yeni", false, 1.3f, x -> bittiYeni());
            barButon("Bitti", true, 1, x -> { if (kaydet()) finish(); });
        }
        klavyeKapat();
    }

    private void barButon(String yazi, boolean ana, float agirlik, android.view.View.OnClickListener l) {
        Button b = Ui.buton(this, yazi, ana);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), agirlik);
        if (altBar.getChildCount() > 0) lp.leftMargin = Ui.dp(this, 8);
        altBar.addView(b, lp);
    }

    private void ileri() {
        sayfaGoster(sayfa + 1);
        // Yeni PC'de ağ sayfasına geçince ağ okuma kendiliğinden açılsın (IP ve MAC zaten doluysa açılmaz)
        if (sayfa == 1 && pc == null && (t(edIp).isEmpty() || t(edMac).isEmpty())) onizle(() -> canliTara(MOD_IP));
    }

    private void bittiYeni() {
        if (!kaydet()) return;
        Toast.makeText(this, "Kaydedildi", Toast.LENGTH_SHORT).show();
        pc = null;
        String bolum = t(edBolum); // bölüm hatırlansın
        for (EditText e : new EditText[]{edAd, edIp, edMac, edKul, edCpu, edRam, edWin, edNot}) e.setText("");
        edBolum.setText(bolum);
        edBolum.dismissDropDown();
        sayfaGoster(0);
        onizle(() -> canliTara(MOD_TUMU));
    }

    private void klavyeKapat() {
        android.view.View f = getCurrentFocus();
        if (f != null) {
            ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(f.getWindowToken(), 0);
            f.clearFocus();
        }
    }

    @Override
    public void onBackPressed() {
        if (!tekParca && sayfa > 0) sayfaGoster(sayfa - 1);
        else super.onBackPressed();
    }

    private LinearLayout mikrofonlu(EditText e, int kod) {
        LinearLayout satir = new LinearLayout(this);
        satir.setOrientation(LinearLayout.HORIZONTAL);
        satir.setGravity(Gravity.CENTER_VERTICAL);
        satir.addView(e, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Button mik = Ui.buton(this, "🎤", false);
        mik.setTextSize(20);
        mik.setPadding(0, 0, 0, 0);
        mik.setOnClickListener(x -> sesle(kod));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 48));
        lp.leftMargin = Ui.dp(this, 8);
        satir.addView(mik, lp);
        return satir;
    }

    private void sesle(int kod) {
        Intent i = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "tr-TR");
        i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, kod == KOD_SES_KUL ? "Kullanan kişiyi söyleyin" : "Bölümü söyleyin");
        try { startActivityForResult(i, kod); }
        catch (Exception e) { Toast.makeText(this, "Sesle giriş bu telefonda yok (Google uygulaması gerekli)", Toast.LENGTH_LONG).show(); }
    }

    private static String basHarfBuyuk(String s) {
        java.util.Locale tr = new java.util.Locale("tr", "TR");
        StringBuilder b = new StringBuilder();
        for (String w : s.trim().split("\\s+")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(w.substring(0, 1).toUpperCase(tr)).append(w.substring(1));
        }
        return b.toString();
    }

    /** OCR'dan gelen PC adını yazar; karışabilen harfleri (I 1 l O 0 Q) sarıyla işaretler. */
    private void adOkundu(String ad) {
        android.text.SpannableString sp = new android.text.SpannableString(ad);
        boolean var = false;
        for (int i = 0; i < ad.length(); i++)
            if ("I1lO0Q".indexOf(ad.charAt(i)) >= 0) {
                sp.setSpan(new android.text.style.BackgroundColorSpan(0x88FFC107), i, i + 1,
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                var = true;
            }
        adProgramla = true;
        edAd.setText(sp);
        adProgramla = false;
        adUyari.setVisibility(var ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    private void alan(LinearLayout ic, String etiket, android.view.View v) {
        ic.addView(Ui.metin(this, etiket, 13, Ui.soluk(this), true), Ui.tam(this, 16));
        ic.addView(v, Ui.tam(this, 6));
    }

    @Override
    protected void onSaveInstanceState(Bundle o) {
        super.onSaveInstanceState(o);
        o.putInt("mod", mod);
        o.putInt("sayfa", sayfa);
        if (pc != null) o.putString("pc", pc.id);
    }

    @Override
    protected void ekMenu(Menu m) {
        if (pc != null) m.add(Menu.NONE, SIL, 10, "Sil");
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == SIL && pc != null) {
            dialog().setTitle("Silinsin mi?")
                    .setMessage((pc.ad.isEmpty() ? "(adsız)" : pc.ad) + " listeden silinecek.")
                    .setNegativeButton("Vazgeç", null)
                    .setPositiveButton("Sil", (d, i) -> {
                        firma.pcler.remove(pc);
                        Veri.al(this).kaydet();
                        finish();
                    }).show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private static String t(EditText e) { return e.getText().toString().trim(); }

    private boolean kaydet() {
        if (t(edAd).isEmpty() && t(edKul).isEmpty() && t(edIp).isEmpty() && t(edMac).isEmpty()) {
            edAd.setError("PC adını girin");
            edAd.requestFocus();
            return false;
        }
        Veri v = Veri.al(this);
        Veri.Pc p = pc;
        if (p == null) {
            p = new Veri.Pc();
            p.id = Veri.yeniId();
            firma.pcler.add(p);
            pc = p;
        }
        p.ad = t(edAd); p.ip = t(edIp); p.mac = t(edMac); p.kullanici = t(edKul); p.bolum = t(edBolum);
        p.islemci = t(edCpu); p.ram = t(edRam); p.windows = t(edWin); p.notlar = t(edNot);
        v.bolumEkle(p.bolum);
        v.kaydet();
        edBolum.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, new ArrayList<>(v.bolumler)));
        return true;
    }

    // ---------- Kamera / OCR ----------

    private Uri fotoUri() {
        File dir = new File(getCacheDir(), "foto");
        if (!dir.exists()) dir.mkdirs();
        return FileProvider.getUriForFile(this, getPackageName() + ".dosya", new File(dir, "cekim.jpg"));
    }

    /** Büyük buton: canlı tarama; yanındaki küçük buton: fotoğraf / galeri. */
    private LinearLayout okumaSatiri(String yazi, int m) {
        LinearLayout satir = new LinearLayout(this);
        satir.setOrientation(LinearLayout.HORIZONTAL);
        satir.setGravity(Gravity.CENTER_VERTICAL);
        Button ana = Ui.buton(this, yazi, true);
        ana.setOnClickListener(x -> canliTara(m));
        satir.addView(ana, new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1));
        Button diger = Ui.buton(this, "🖼", false);
        diger.setTextSize(20);
        diger.setPadding(0, 0, 0, 0);
        diger.setOnClickListener(x -> kaynakSec(m));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 52));
        lp.leftMargin = Ui.dp(this, 8);
        satir.addView(diger, lp);
        return satir;
    }

    private void canliTara(int m) {
        mod = m;
        startActivityForResult(new Intent(this, TaraActivity.class)
                .putExtra("mod", m == MOD_IP ? TaraActivity.MOD_AG : TaraActivity.MOD_TUMU), KOD_TARA);
    }

    private void kaynakSec(int m) {
        mod = m;
        dialog().setTitle(m == MOD_IP ? "IP / MAC oku" : "Ekrandan oku")
                .setItems(new String[]{"📷  Fotoğraf çek", "🖼  Galeriden seç"}, (d, i) -> {
                    if (i == 0) {
                        if (checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                            requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 21);
                        else fotoCek();
                    } else {
                        Intent g = new Intent(Intent.ACTION_GET_CONTENT);
                        g.setType("image/*");
                        try { startActivityForResult(g, KOD_GALERI); }
                        catch (ActivityNotFoundException e) { Toast.makeText(this, "Galeri bulunamadı", Toast.LENGTH_LONG).show(); }
                    }
                }).show();
    }

    private void fotoCek() {
        Intent k = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        k.putExtra(MediaStore.EXTRA_OUTPUT, fotoUri());
        k.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivityForResult(k, KOD_KAMERA); }
        catch (Exception e) { Toast.makeText(this, "Kamera açılamadı", Toast.LENGTH_LONG).show(); }
    }

    @Override
    public void onRequestPermissionsResult(int kod, String[] izin, int[] sonuc) {
        super.onRequestPermissionsResult(kod, izin, sonuc);
        if (kod == 21) {
            if (sonuc.length > 0 && sonuc[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) fotoCek();
            else Toast.makeText(this, "Kamera izni gerekli", Toast.LENGTH_LONG).show();
        }
    }

    private void doldur(Intent d, String anahtar, EditText e, String ad, List<String> dolan) {
        String v = d.getStringExtra(anahtar);
        if (v == null || v.isEmpty()) return;
        e.setText(v);
        dolan.add(ad);
    }

    @Override
    protected void onActivityResult(int kod, int sonuc, Intent data) {
        super.onActivityResult(kod, sonuc, data);
        if (sonuc != RESULT_OK) return;
        if ((kod == KOD_SES_KUL || kod == KOD_SES_BOL) && data != null) {
            java.util.ArrayList<String> l = data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
            if (l == null || l.isEmpty()) return;
            String v = basHarfBuyuk(l.get(0));
            EditText e = kod == KOD_SES_KUL ? edKul : edBolum;
            e.setText(v);
            e.setSelection(e.length());
            if (kod == KOD_SES_BOL) edBolum.dismissDropDown();
            return;
        }
        if (kod == KOD_TARA && data != null) {
            List<String> dolan = new ArrayList<>();
            if (data.getStringExtra("ad") != null) { adOkundu(data.getStringExtra("ad")); dolan.add("PC adı"); }
            doldur(data, "cpu", edCpu, "İşlemci", dolan);
            doldur(data, "ram", edRam, "RAM", dolan);
            doldur(data, "win", edWin, "Windows", dolan);
            doldur(data, "ip", edIp, "IP", dolan);
            doldur(data, "mac", edMac, "MAC", dolan);
            Toast.makeText(this, "Dolduruldu: " + String.join(", ", dolan), Toast.LENGTH_SHORT).show();
            return;
        }
        if (kod == KOD_KAMERA) oku(fotoUri());
        else if (kod == KOD_GALERI && data != null && data.getData() != null) oku(data.getData());
    }

    private void oku(Uri uri) {
        InputImage img;
        try { img = InputImage.fromFilePath(this, uri); }
        catch (Exception e) { Toast.makeText(this, "Fotoğraf açılamadı", Toast.LENGTH_LONG).show(); return; }
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(this, 24);
        l.setPadding(p, p, p, p);
        l.addView(new ProgressBar(this));
        TextView tv = Ui.metin(this, "Okunuyor…", 16, Ui.yazi(this), false);
        tv.setPadding(Ui.dp(this, 16), 0, 0, 0);
        l.addView(tv);
        AlertDialog bekle = dialog().setView(l).setCancelable(false).show();
        if (okuyucu == null) okuyucu = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        final int m = mod;
        okuyucu.process(img)
                .addOnSuccessListener(text -> { bekle.dismiss(); uygula(OcrOkuyucu.coz(text), m); })
                .addOnFailureListener(e -> {
                    bekle.dismiss();
                    Toast.makeText(this, "Okunamadı: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void uygula(OcrOkuyucu.Sonuc s, int m) {
        if (m == MOD_IP) { agUygula(s, true); return; }
        List<String> dolan = new ArrayList<>();
        if (s.pcAdi != null) { adOkundu(s.pcAdi); dolan.add("PC adı"); }
        if (s.islemci != null) { edCpu.setText(s.islemci); dolan.add("İşlemci"); }
        if (s.ram != null) { edRam.setText(s.ram); dolan.add("RAM"); }
        if (s.windows != null) { edWin.setText(s.windows); dolan.add("Windows"); }
        if (!s.ipler.isEmpty() && t(edIp).isEmpty()) { edIp.setText(s.ipler.get(0)); dolan.add("IP"); }
        String mc = !s.ipMac.isEmpty() ? s.ipMac.get(0) : (s.macler.size() == 1 ? s.macler.get(0) : null);
        if (mc != null && t(edMac).isEmpty()) { edMac.setText(mc); dolan.add("MAC"); }
        if (dolan.isEmpty()) hamGoster("Bilgi bulunamadı", s.ham);
        else Toast.makeText(this, "Dolduruldu: " + String.join(", ", dolan), Toast.LENGTH_LONG).show();
    }

    private void agUygula(OcrOkuyucu.Sonuc s, boolean mesaj) {
        if (s.ipler.isEmpty() && s.macler.isEmpty()) {
            hamGoster("IP / MAC bulunamadı", s.ham);
            return;
        }
        if (s.ipler.size() > 1) {
            String[] a = new String[s.ipler.size()];
            for (int i = 0; i < a.length; i++)
                a[i] = s.ipler.get(i) + (s.ipMac.get(i) != null ? "\nMAC " + s.ipMac.get(i) : "");
            dialog().setTitle("Hangi bağdaştırıcı?").setItems(a, (d, i) -> {
                edIp.setText(s.ipler.get(i));
                if (s.ipMac.get(i) != null) edMac.setText(s.ipMac.get(i));
            }).show();
            return;
        }
        if (s.ipler.size() == 1) {
            edIp.setText(s.ipler.get(0));
            String mc = s.ipMac.get(0);
            if (mc != null) edMac.setText(mc);
            if (mesaj) Toast.makeText(this, "IP: " + s.ipler.get(0) + (mc != null ? "\nMAC: " + mc : ""), Toast.LENGTH_SHORT).show();
            return;
        }
        if (s.macler.size() == 1) { edMac.setText(s.macler.get(0)); Toast.makeText(this, "MAC: " + s.macler.get(0), Toast.LENGTH_SHORT).show(); return; }
        String[] a = s.macler.toArray(new String[0]);
        dialog().setTitle("Hangi MAC?").setItems(a, (d, i) -> edMac.setText(a[i])).show();
    }

    private void hamGoster(String baslik, String ham) {
        dialog().setTitle(baslik)
                .setMessage("Okunan yazı:\n\n" + (ham == null || ham.isEmpty() ? "(hiç yazı okunamadı)" : ham))
                .setPositiveButton("Tamam", null).show();
    }

    @Override
    protected void onDestroy() {
        if (okuyucu != null) okuyucu.close();
        super.onDestroy();
    }
}
