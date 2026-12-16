package com.onselozden.pcenvanter;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.media.Image;
import android.os.Bundle;
import android.util.Size;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.FocusMeteringAction;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.MeteringPoint;
import androidx.camera.core.Preview;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Canlı kamera ile sürekli okuma: her alan için en çok görülen değeri seçer. */
public class TaraActivity extends ComponentActivity {
    public static final int MOD_TUMU = 0, MOD_AG = 1;
    private static final String[][] ALANLAR = {
            {"ad", "PC adı"}, {"cpu", "İşlemci"}, {"ram", "RAM"}, {"win", "Windows"}, {"ip", "IP"}, {"mac", "MAC"}};

    private final Map<String, Map<String, Integer>> oylar = new HashMap<>();
    private PreviewView onizleme;
    private TextView durum, ham;
    private ExecutorService calisan;
    private TextRecognizer okuyucu;
    private ProcessCameraProvider saglayici;
    private int mod;
    private int kare;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mod = getIntent().getIntExtra("mod", MOD_TUMU);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(0xFF000000);
        getWindow().setNavigationBarColor(0xFF000000);

        FrameLayout kok = new FrameLayout(this);
        kok.setBackgroundColor(0xFF000000);
        onizleme = new PreviewView(this);
        kok.addView(onizleme, new FrameLayout.LayoutParams(-1, -1));

        TextView ust = Ui.metin(this, mod == MOD_AG
                ? "Ağ ayrıntıları / ipconfig ekranına tutun"
                : "Hakkında ekranına tutun (Win + Pause)", 15, 0xFFFFFFFF, true);
        ust.setGravity(Gravity.CENTER);
        ust.setBackgroundColor(0xAA000000);
        int p = Ui.dp(this, 12);
        ust.setPadding(p, Ui.dp(this, 28), p, p);
        kok.addView(ust, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        LinearLayout alt = new LinearLayout(this);
        alt.setOrientation(LinearLayout.VERTICAL);
        alt.setBackground(Ui.sekil(0xEE14181F, Ui.dp(this, 20), 0, 0));
        alt.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 16));
        durum = Ui.metin(this, "Okunuyor…", 15, 0xFFFFFFFF, false);
        durum.setLineSpacing(0, 1.15f);
        alt.addView(durum);
        ham = Ui.metin(this, "", 10, 0xFF9AA3AF, false);
        ham.setMaxLines(4);
        ham.setTypeface(Typeface.MONOSPACE);
        alt.addView(ham, Ui.tam(this, 8));
        LinearLayout butonlar = new LinearLayout(this);
        Button iptal = Ui.buton(this, "İptal", false);
        iptal.setOnClickListener(v -> finish());
        Button kullan = Ui.buton(this, "Kullan", true);
        kullan.setOnClickListener(v -> bitir());
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, -2, 1);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, -2, 2);
        l2.leftMargin = Ui.dp(this, 10);
        butonlar.addView(iptal, l1);
        butonlar.addView(kullan, l2);
        alt.addView(butonlar, Ui.tam(this, 12));
        FrameLayout.LayoutParams la = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        la.setMargins(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 8));
        kok.addView(alt, la);
        setContentView(kok);

        calisan = Executors.newSingleThreadExecutor();
        okuyucu = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
            baslat();
        else
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
    }

    @Override
    public void onRequestPermissionsResult(int kod, String[] izin, int[] sonuc) {
        super.onRequestPermissionsResult(kod, izin, sonuc);
        if (sonuc.length > 0 && sonuc[0] == PackageManager.PERMISSION_GRANTED) baslat();
        else { Toast.makeText(this, "Kamera izni gerekli", Toast.LENGTH_LONG).show(); finish(); }
    }

    private void baslat() {
        var f = ProcessCameraProvider.getInstance(this);
        f.addListener(() -> {
            try {
                saglayici = f.get();
                bagla();
            } catch (Exception e) {
                Toast.makeText(this, "Kamera açılamadı: " + e.getMessage(), Toast.LENGTH_LONG).show();
                finish();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bagla() {
        Preview on = new Preview.Builder().build();
        on.setSurfaceProvider(onizleme.getSurfaceProvider());
        ResolutionSelector rs = new ResolutionSelector.Builder()
                .setResolutionStrategy(new ResolutionStrategy(new Size(1920, 1080),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                .build();
        ImageAnalysis analiz = new ImageAnalysis.Builder()
                .setResolutionSelector(rs)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();
        analiz.setAnalyzer(calisan, this::analizEt);
        saglayici.unbindAll();
        Camera kamera = saglayici.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, on, analiz);
        onizleme.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_UP) {
                MeteringPoint nokta = onizleme.getMeteringPointFactory().createPoint(e.getX(), e.getY());
                kamera.getCameraControl().startFocusAndMetering(new FocusMeteringAction.Builder(nokta).build());
                v.performClick();
            }
            return true;
        });
    }

    @SuppressWarnings("UnsafeOptInUsageError")
    private void analizEt(ImageProxy kareProxy) {
        Image img = kareProxy.getImage();
        if (img == null) { kareProxy.close(); return; }
        InputImage girdi = InputImage.fromMediaImage(img, kareProxy.getImageInfo().getRotationDegrees());
        okuyucu.process(girdi)
                .addOnSuccessListener(t -> isle(OcrOkuyucu.coz(t)))
                .addOnCompleteListener(x -> kareProxy.close());
    }

    private void oy(String alan, String deger) {
        if (deger == null || deger.trim().isEmpty()) return;
        Map<String, Integer> m = oylar.get(alan);
        if (m == null) { m = new LinkedHashMap<>(); oylar.put(alan, m); }
        Integer n = m.get(deger);
        m.put(deger, n == null ? 1 : n + 1);
    }

    private String enIyi(String alan) {
        Map<String, Integer> m = oylar.get(alan);
        if (m == null) return null;
        if (alan.equals("ad")) return harfHarf(m);
        String en = null;
        int sayi = 0;
        for (Map.Entry<String, Integer> e : m.entrySet())
            if (e.getValue() > sayi) { en = e.getKey(); sayi = e.getValue(); }
        return en;
    }

    /** PC adı: en sık görülen uzunluktaki okumalardan her konum için en çok okunan harf (I/1, O/Q/0 karışmasına karşı). */
    private static String harfHarf(Map<String, Integer> m) {
        Map<Integer, Integer> uzunluk = new HashMap<>();
        for (Map.Entry<String, Integer> e : m.entrySet())
            uzunluk.merge(e.getKey().length(), e.getValue(), Integer::sum);
        int L = -1, en = 0;
        for (Map.Entry<Integer, Integer> e : uzunluk.entrySet())
            if (e.getValue() > en) { en = e.getValue(); L = e.getKey(); }
        if (L <= 0) return null;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < L; i++) {
            Map<Character, Integer> say = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> e : m.entrySet())
                if (e.getKey().length() == L) say.merge(e.getKey().charAt(i), e.getValue(), Integer::sum);
            char c = '?';
            int n = 0;
            for (Map.Entry<Character, Integer> e : say.entrySet())
                if (e.getValue() > n) { n = e.getValue(); c = e.getKey(); }
            b.append(c);
        }
        return b.toString();
    }

    private void isle(OcrOkuyucu.Sonuc s) {
        if (isFinishing()) return;
        kare++;
        if (mod == MOD_TUMU) {
            oy("ad", s.pcAdi);
            oy("cpu", s.islemci);
            oy("ram", s.ram);
            oy("win", s.windows);
        }
        if (!s.ipler.isEmpty()) {
            oy("ip", s.ipler.get(0));
            oy("mac", s.ipMac.get(0));
        } else if (s.macler.size() == 1) oy("mac", s.macler.get(0));

        StringBuilder b = new StringBuilder();
        for (String[] a : ALANLAR) {
            if (mod == MOD_AG && !(a[0].equals("ip") || a[0].equals("mac"))) continue;
            String v = enIyi(a[0]);
            if (mod == MOD_TUMU && v == null && (a[0].equals("ip") || a[0].equals("mac"))) continue;
            if (b.length() > 0) b.append('\n');
            b.append(v != null ? "✓ " : "…  ").append(a[1]).append(": ").append(v != null ? v : "aranıyor");
        }
        durum.setText(b.toString());
        ham.setText(s.ham.replace('\n', ' ').trim());
    }

    private void bitir() {
        Intent d = new Intent();
        int n = 0;
        for (String[] a : ALANLAR) {
            String v = enIyi(a[0]);
            if (v != null) { d.putExtra(a[0], v); n++; }
        }
        if (n == 0) { Toast.makeText(this, "Henüz bir şey okunmadı", Toast.LENGTH_SHORT).show(); return; }
        setResult(RESULT_OK, d);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (saglayici != null) saglayici.unbindAll();
        if (calisan != null) calisan.shutdown();
        if (okuyucu != null) okuyucu.close();
    }
}
