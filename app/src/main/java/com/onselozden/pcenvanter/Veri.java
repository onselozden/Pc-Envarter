package com.onselozden.pcenvanter;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class Veri {
    public static final class Pc {
        public String id, ad = "", ip = "", mac = "", kullanici = "", bolum = "", islemci = "", ram = "", disk = "", windows = "", notlar = "";
    }

    public static final class Firma {
        public String id, ad = "";
        public final List<Pc> pcler = new ArrayList<>();
    }

    private static final String[] VARSAYILAN_BOLUM = {"Muhasebe", "Satış", "Satın Alma", "İnsan Kaynakları",
            "Yönetim", "Depo", "Üretim", "Teknik Servis", "Bilgi İşlem", "Sekreterya"};

    private static Veri tek;
    public final List<Firma> firmalar = new ArrayList<>();
    public final List<String> bolumler = new ArrayList<>();
    private File dosya;

    public static synchronized Veri al(Context c) {
        if (tek == null) {
            tek = new Veri();
            tek.dosya = new File(c.getApplicationContext().getFilesDir(), "veri.json");
            tek.yukle();
        }
        return tek;
    }

    public static String yeniId() { return UUID.randomUUID().toString(); }

    public static Collator siralayici() {
        Collator c = Collator.getInstance(new Locale("tr", "TR"));
        c.setStrength(Collator.PRIMARY);
        return c;
    }

    private void yukle() {
        try {
            if (dosya.exists()) {
                byte[] b = new byte[(int) dosya.length()];
                try (FileInputStream in = new FileInputStream(dosya)) {
                    int o = 0;
                    while (o < b.length) { int n = in.read(b, o, b.length - o); if (n < 0) break; o += n; }
                }
                JSONObject j = new JSONObject(new String(b, StandardCharsets.UTF_8));
                JSONArray fa = j.optJSONArray("firmalar");
                if (fa != null) for (int i = 0; i < fa.length(); i++) {
                    JSONObject fj = fa.getJSONObject(i);
                    Firma f = new Firma();
                    f.id = fj.optString("id", yeniId());
                    f.ad = fj.optString("ad");
                    JSONArray pa = fj.optJSONArray("pcler");
                    if (pa != null) for (int k = 0; k < pa.length(); k++) {
                        JSONObject pj = pa.getJSONObject(k);
                        Pc p = new Pc();
                        p.id = pj.optString("id", yeniId());
                        p.ad = pj.optString("ad");
                        p.ip = pj.optString("ip");
                        p.mac = pj.optString("mac");
                        p.kullanici = pj.optString("kullanici");
                        p.bolum = pj.optString("bolum");
                        p.islemci = pj.optString("islemci");
                        p.ram = pj.optString("ram");
                        p.disk = pj.optString("disk");
                        p.windows = pj.optString("windows");
                        p.notlar = pj.optString("not");
                        f.pcler.add(p);
                    }
                    firmalar.add(f);
                }
                JSONArray ba = j.optJSONArray("bolumler");
                if (ba != null) for (int i = 0; i < ba.length(); i++) bolumler.add(ba.getString(i));
            }
        } catch (Exception ignored) {}
        if (bolumler.isEmpty()) Collections.addAll(bolumler, VARSAYILAN_BOLUM);
    }

    public synchronized void kaydet() {
        try {
            JSONObject j = new JSONObject();
            JSONArray fa = new JSONArray();
            for (Firma f : firmalar) {
                JSONObject fj = new JSONObject();
                fj.put("id", f.id);
                fj.put("ad", f.ad);
                JSONArray pa = new JSONArray();
                for (Pc p : f.pcler) {
                    JSONObject pj = new JSONObject();
                    pj.put("id", p.id); pj.put("ad", p.ad); pj.put("ip", p.ip); pj.put("mac", p.mac);
                    pj.put("kullanici", p.kullanici); pj.put("bolum", p.bolum);
                    pj.put("islemci", p.islemci); pj.put("ram", p.ram);
                    pj.put("disk", p.disk); pj.put("windows", p.windows); pj.put("not", p.notlar);
                    pa.put(pj);
                }
                fj.put("pcler", pa);
                fa.put(fj);
            }
            j.put("firmalar", fa);
            j.put("bolumler", new JSONArray(bolumler));
            File gecici = new File(dosya.getParentFile(), "veri.json.tmp");
            try (FileOutputStream out = new FileOutputStream(gecici)) {
                out.write(j.toString(1).getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            if (!gecici.renameTo(dosya)) {
                dosya.delete();
                gecici.renameTo(dosya);
            }
        } catch (Exception ignored) {}
    }

    public Firma firma(String id) {
        if (id == null) return null;
        for (Firma f : firmalar) if (id.equals(f.id)) return f;
        return null;
    }

    public static Pc pc(Firma f, String id) {
        if (f == null || id == null) return null;
        for (Pc p : f.pcler) if (id.equals(p.id)) return p;
        return null;
    }

    public void bolumEkle(String b) {
        if (b == null || b.trim().isEmpty()) return;
        Collator c = siralayici();
        for (String x : bolumler) if (c.compare(x, b.trim()) == 0) return;
        bolumler.add(b.trim());
    }

    public Firma firmaBulAd(String ad) {
        Collator c = siralayici();
        for (Firma f : firmalar) if (c.compare(f.ad.trim(), ad.trim()) == 0) return f;
        return null;
    }

    /** Excel'den gelen satırları firmaya ekler; aynı PC adındakileri günceller. Dönüş: {eklenen, guncellenen, yeniFirma}. */
    public int[] iceAktar(String firmaAd, List<java.util.Map<String, String>> satirlar) {
        int yeni = 0;
        Firma f = firmaBulAd(firmaAd);
        if (f == null) {
            f = new Firma();
            f.id = yeniId();
            f.ad = firmaAd.trim();
            firmalar.add(f);
            yeni = 1;
        }
        Collator c = siralayici();
        int eklenen = 0, guncellenen = 0;
        for (java.util.Map<String, String> m : satirlar) {
            String ad = deger(m, "ad");
            if (ad.isEmpty() && deger(m, "kullanici").isEmpty() && deger(m, "ip").isEmpty()) continue;
            Pc p = null;
            if (!ad.isEmpty()) for (Pc x : f.pcler) if (c.compare(x.ad, ad) == 0) { p = x; break; }
            if (p == null) {
                p = new Pc();
                p.id = yeniId();
                f.pcler.add(p);
                eklenen++;
            } else guncellenen++;
            p.ad = ad;
            p.ip = deger(m, "ip");
            p.mac = deger(m, "mac");
            p.kullanici = deger(m, "kullanici");
            p.bolum = deger(m, "bolum");
            p.islemci = deger(m, "islemci");
            p.ram = deger(m, "ram");
            p.windows = deger(m, "windows");
            p.notlar = deger(m, "notlar");
            bolumEkle(p.bolum);
        }
        return new int[]{eklenen, guncellenen, yeni};
    }

    private static String deger(java.util.Map<String, String> m, String k) {
        String v = m.get(k);
        return v == null ? "" : v.trim();
    }

    /** Bölüme, sonra PC adına göre sıralı liste. */
    public static List<Pc> sirali(Firma f) {
        List<Pc> l = new ArrayList<>(f.pcler);
        Collator c = siralayici();
        l.sort((a, b) -> {
            boolean ea = a.bolum.trim().isEmpty(), eb = b.bolum.trim().isEmpty();
            if (ea != eb) return ea ? 1 : -1;
            int r = c.compare(a.bolum, b.bolum);
            return r != 0 ? r : c.compare(a.ad, b.ad);
        });
        return l;
    }
}
