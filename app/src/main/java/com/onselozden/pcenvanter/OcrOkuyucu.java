package com.onselozden.pcenvanter;

import android.graphics.Rect;

import com.google.mlkit.vision.text.Text;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Windows "Hakkında / Sistem" ekranı ve ipconfig fotoğrafından bilgi çıkarır. */
public final class OcrOkuyucu {
    public static final class Sonuc {
        public String pcAdi, islemci, ram, disk, windows, ham = "";
        public final List<String> ipler = new ArrayList<>();
        public final List<String> macler = new ArrayList<>();
        /** IP ile aynı bağdaştırıcıya ait MAC (yoksa null), ipler ile aynı sırada. */
        public final List<String> ipMac = new ArrayList<>();
    }

    private static final class Satir {
        final String yazi, norm;
        final Rect r;
        Satir(String y, Rect r) { yazi = y; norm = normal(y); this.r = r; }
        int h() { return Math.max(1, r.height()); }
    }

    private static final String[] AD = {"cihaz adi", "bilgisayar adi", "pc adi", "device name", "computer name",
            "pc name", "tam bilgisayar adi", "full computer name"};
    /** Etiketle başlayan ama değer satırı olmayan başlık/bağlantılar (ör. Win7: "Bilgisayar adı, etki alanı ve çalışma grubu ayarları"). */
    private static final String[] BASLIK_SATIRI = {"etki alani ve", "calisma grubu ayar", "ayarlari", "ayarlar", "settings",
            "degistir", "yeniden adlandir", "rename", "domain and workgroup"};
    private static final String[] CPU = {"islemci", "processor"};
    private static final String[] RAM = {"takili ram", "yuklu ram", "yuklu bellek", "installed ram", "installed memory"};
    private static final String[] DISK = {"depolama", "storage"};
    private static final String[] DIGER = {"cihaz kimligi", "urun kimligi", "sistem turu", "kalem ve dokunma",
            "device id", "product id", "system type", "pen and touch", "calisma grubu", "workgroup",
            "etki alani", "domain", "bilgisayar aciklamasi", "computer description", "grafik karti",
            "graphics card", "ipv4", "ipv6", "alt ag maskesi", "subnet mask", "varsayilan ag gecidi",
            "default gateway", "baglantiya ozgu dns", "connection-specific dns", "fiziksel adres",
            "physical address", "dhcp", "dns sunuculari", "dns servers", "surum", "edition", "version", "fiziksel adres", "physical address", "baglanti noktasi",
            "otomatik yapilandirma", "autoconfiguration", "kira", "lease", "donanim", "gelismis", "sistem korumasi",
            "uzak", "hardware", "advanced", "system protection", "remote", "surucu", "driver", "uretici", "manufacturer",
            "aciklama", "description", "yuklenme tarihi", "isletim sistemi derlemesi", "deneyim", "experience"};
    private static final String[] HARIC = {"maske", "mask", "gecidi", "gateway", "dns", "dhcp", "sunucu",
            "server", "ipv6", "fiziksel", "physical", "surucu", "driver", "surum", "version", "derleme", "build",
            "tarih", "date"};

    private static final Pattern IP = Pattern.compile(
            "(?<![0-9])(?<![0-9][.,])(\\d{1,3})\\s?[.,]\\s?(\\d{1,3})\\s?[.,]\\s?(\\d{1,3})\\s?[.,]\\s?(\\d{1,3})(?![0-9])(?![.,][0-9])");
    private static final Pattern MAC = Pattern.compile(
            "(?<![0-9A-F-])([0-9A-F]{2})[-:]\\s?([0-9A-F]{2})[-:]\\s?([0-9A-F]{2})[-:]\\s?([0-9A-F]{2})[-:]\\s?([0-9A-F]{2})[-:]\\s?([0-9A-F]{2})(?![0-9A-F-])");
    private static final Pattern CPU_ICERIK = Pattern.compile(
            "(?i)(intel|amd|apple\\s*m\\d|ryzen|celeron|pentium|xeon|athlon|core\\s*(\\(tm\\))?\\s*(i|ultra)\\s?\\d)");
    private static final Pattern WIN = Pattern.compile(
            "(?i)windows\\s*(1[01]|8[.,]1|8|7|vista|server\\s*20\\d\\d)\\b\\s*([\\p{L} ]{0,40})");
    private static final Pattern SERVICE_PACK = Pattern.compile("(?i)service\\s*pack\\s*(\\d)");
    private static final Pattern WIN_SURUM = Pattern.compile("(?i)(?<![0-9A-Z])(\\d{2}H[12])(?![0-9A-Z])");
    private static final String[] WIN_KELIME = {"home", "pro", "enterprise", "education", "ev", "eğitim", "egitim",
            "kurumsal", "workstations", "for", "iot", "ltsc", "ltsb", "single", "language", "tek", "dil", "n", "s",
            "standard", "datacenter", "essentials", "core", "insider", "preview", "mode", "modu", "ultimate", "professional",
            "premium", "basic", "starter", "profesyonel", "edition"};
    private static final Pattern BOYUT = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(GB|MB|TB)", Pattern.CASE_INSENSITIVE);

    private OcrOkuyucu() {}

    public static Sonuc coz(Text text) {
        List<Satir> s = new ArrayList<>();
        for (Text.TextBlock b : text.getTextBlocks())
            for (Text.Line l : b.getLines()) {
                Rect r = l.getBoundingBox();
                if (r != null && l.getText() != null && !l.getText().trim().isEmpty()) s.add(new Satir(l.getText(), r));
            }
        s.sort((a, b) -> a.r.top != b.r.top ? Integer.compare(a.r.top, b.r.top) : Integer.compare(a.r.left, b.r.left));

        Sonuc o = new Sonuc();
        StringBuilder hb = new StringBuilder();
        for (Satir l : s) hb.append(l.yazi).append('\n');
        o.ham = hb.toString().trim();
        o.pcAdi = adDuzelt(deger(s, AD, 3));
        o.islemci = cpuDuzelt(deger(s, CPU));
        o.ram = boyutDuzelt(deger(s, RAM));
        o.windows = windowsBul(s);
        // Etiket okunamadıysa içerikten bul
        if (o.islemci == null || !CPU_ICERIK.matcher(o.islemci).find())
            for (Satir l : s)
                if (CPU_ICERIK.matcher(l.yazi).find() && !l.norm.contains("taban") && !l.norm.contains("based")) {
                    String c = cpuDuzelt(temizBas(l.yazi.replaceFirst("(?i)^.{0,12}?(?=(intel|amd|apple))", "")));
                    if (c != null) { o.islemci = c; break; }
                }
        if (o.ram == null)
            for (Satir l : s)
                if ((l.norm.contains("kullan") || l.norm.contains("usable")) && BOYUT.matcher(l.yazi).find()) {
                    o.ram = boyutDuzelt(l.yazi);
                    break;
                }
        String d = deger(s, DISK);
        if (d != null) {
            d = d.trim();
            if (!d.matches(".*\\d.*")) d = null;
            else if (d.length() > 60) d = d.substring(0, 60);
        }
        o.disk = d;

        Set<String> ip = new LinkedHashSet<>();
        Set<String> haric = new LinkedHashSet<>();
        java.util.Map<String, Integer> ipY = new java.util.HashMap<>();
        for (Satir l : s) {
            boolean h = false;
            for (String k : HARIC) if (l.norm.contains(k)) { h = true; break; }
            if (!h && !l.norm.contains("ipv4")) continue;
            List<String> b = ipBul(l.yazi);
            if (b.isEmpty()) { Satir y = yanindaki(s, l); if (y != null) b = ipBul(y.yazi); }
            if (h) haric.addAll(b);
            else for (String x : b) { ip.add(x); if (!ipY.containsKey(x)) ipY.put(x, l.r.top); }
        }
        for (Satir l : s) for (String x : ipBul(l.yazi)) { ip.add(x); if (!ipY.containsKey(x)) ipY.put(x, l.r.top); }
        for (String x : ip) if (!haric.contains(x)) o.ipler.add(x);

        // MAC adresleri (Fiziksel adres)
        List<String> mac = new ArrayList<>();
        List<Integer> macY = new ArrayList<>();
        for (Satir l : s) {
            if (l.norm.contains("duid") || l.norm.contains("iaid")) continue;
            List<String> b = macBul(l.yazi);
            if (b.isEmpty() && (l.norm.contains("fiziksel adres") || l.norm.contains("physical address") || l.norm.contains("(mac)"))) {
                Satir y = yanindaki(s, l);
                if (y != null) b = macBul(y.yazi);
            }
            for (String x : b) if (!mac.contains(x)) { mac.add(x); macY.add(l.r.top); }
        }
        o.macler.addAll(mac);
        for (String x : o.ipler) {
            int y = ipY.containsKey(x) ? ipY.get(x) : 0;
            int en = -1;
            for (int i = 0; i < mac.size(); i++)            // aynı bloktaki: IP'nin üstündeki en yakın MAC
                if (macY.get(i) <= y && (en < 0 || macY.get(i) > macY.get(en))) en = i;
            if (en < 0) for (int i = 0; i < mac.size(); i++) // yoksa en yakın
                if (en < 0 || Math.abs(macY.get(i) - y) < Math.abs(macY.get(en) - y)) en = i;
            o.ipMac.add(en < 0 ? null : mac.get(en));
        }
        return o;
    }

    static String normal(String y) {
        StringBuilder b = new StringBuilder(y.length());
        for (int i = 0; i < y.length(); i++) {
            char c = y.charAt(i);
            switch (c) {
                case 'İ': case 'I': case 'ı': b.append('i'); break;
                case 'Ş': case 'ş': b.append('s'); break;
                case 'Ğ': case 'ğ': b.append('g'); break;
                case 'Ü': case 'ü': b.append('u'); break;
                case 'Ö': case 'ö': b.append('o'); break;
                case 'Ç': case 'ç': b.append('c'); break;
                default: b.append(Character.toLowerCase(c));
            }
        }
        return b.toString();
    }

    private static boolean etiketMi(String norm) {
        for (String[] grup : new String[][]{AD, CPU, RAM, DISK, DIGER})
            for (String e : grup) if (esles(norm, e, true) >= 0) return true;
        return false;
    }

    private static String temizBas(String s) {
        return s.replaceFirst("^[\\s:;.,\\-–—|·]+", "").trim();
    }

    /** Satırın başında etiket varsa (OCR hatalarına toleranslı) etiketin bittiği indeksi döndürür, yoksa -1. */
    static int esles(String norm, String e, boolean bulanik) {
        int bas = 0;
        while (bas < norm.length() && bas < 4 && !Character.isLetter(norm.charAt(bas))) bas++;
        if (norm.startsWith(e, bas)) return bas + e.length();
        if (!bulanik || e.length() < 6) return -1;
        int en = -1, enD = 99;
        for (int k = e.length() - 2; k <= e.length() + 2; k++) {
            if (bas + k > norm.length()) break;
            if (bas + k < norm.length() && Character.isLetter(norm.charAt(bas + k))
                    && bas + k > 0 && Character.isLetter(norm.charAt(bas + k - 1))) continue; // kelime ortasında bitmesin
            int d = mesafe(norm.substring(bas, bas + k), e);
            if (d < enD) { enD = d; en = bas + k; }
        }
        return enD <= 2 ? en : -1;
    }

    private static int mesafe(String a, String b) {
        int[] o = new int[b.length() + 1], y = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) o[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            y[0] = i;
            for (int j = 1; j <= b.length(); j++)
                y[j] = Math.min(Math.min(y[j - 1] + 1, o[j] + 1), o[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            int[] t = o; o = y; y = t;
        }
        return o[b.length()];
    }

    private static String deger(List<Satir> s, String[] etiketler) {
        return deger(s, etiketler, 99);
    }

    private static boolean uygun(String v, int maxKelime) {
        return v != null && v.length() >= 2 && v.trim().split("\\s+").length <= maxKelime;
    }

    /** maxKelime: değer bundan çok kelimeliyse (ör. açıklama cümlesi) kabul edilmez. */
    private static String deger(List<Satir> s, String[] etiketler, int maxKelime) {
        for (int gecis = 0; gecis < 3; gecis++)
            for (String e : etiketler)
                for (Satir l : s) {
                    int son;
                    if (gecis < 2) son = esles(l.norm, e, gecis == 1);
                    else { int idx = l.norm.indexOf(e); son = idx < 0 ? -1 : idx + e.length(); }
                    if (son < 0) continue;
                    if (baslikSatiri(l, son)) continue;
                    String kalan = temizBas(l.yazi.substring(Math.min(l.yazi.length(), son)));
                    if (kalan.length() >= 2) {
                        if (uygun(kalan, maxKelime)) return kalan;
                        continue;
                    }
                    if (gecis == 2) continue;
                    Satir yan = yanindaki(s, l);
                    if (yan != null && uygun(temizBas(yan.yazi), maxKelime)) return temizBas(yan.yazi);
                    Satir alt = altindaki(s, l);
                    if (alt != null && uygun(temizBas(alt.yazi), maxKelime)) return temizBas(alt.yazi);
                }
        return null;
    }

    private static boolean baslikSatiri(Satir l, int son) {
        String sonrasi = l.yazi.substring(Math.min(l.yazi.length(), son)).trim();
        if (sonrasi.startsWith(",")) return true;
        for (String b : BASLIK_SATIRI) if (l.norm.contains(b)) return true;
        return false;
    }

    private static Satir yanindaki(List<Satir> s, Satir l) {
        Satir en = null;
        for (Satir m : s) {
            if (m == l) continue;
            if (Math.abs(m.r.centerY() - l.r.centerY()) > l.h() * 0.85) continue;
            if (m.r.left < l.r.left + l.r.width() / 2) continue;
            if (etiketMi(m.norm)) continue;
            if (en == null || m.r.left < en.r.left) en = m;
        }
        return en;
    }

    private static Satir altindaki(List<Satir> s, Satir l) {
        Satir en = null;
        for (Satir m : s) {
            if (m == l) continue;
            if (m.r.top < l.r.bottom - l.h() * 0.3) continue;
            if (m.r.top - l.r.bottom > l.h() * 1.8) continue;
            if (Math.abs(m.r.left - l.r.left) > l.h() * 3) continue;
            if (etiketMi(m.norm)) continue;
            if (en == null || m.r.top < en.r.top) en = m;
        }
        return en;
    }

    static List<String> ipBul(String y) {
        List<String> l = new ArrayList<>();
        String t = y.replace('O', '0').replace('o', '0').replace('l', '1').replace('I', '1').replace('|', '1');
        Matcher m = IP.matcher(t);
        while (m.find()) {
            int[] o = new int[4];
            boolean ok = true;
            for (int i = 0; i < 4; i++) {
                o[i] = Integer.parseInt(m.group(i + 1));
                if (o[i] > 255) ok = false;
            }
            if (!ok || o[0] == 0 || o[0] == 255 || o[0] == 127 || (o[0] == 169 && o[1] == 254)) continue;
            l.add(o[0] + "." + o[1] + "." + o[2] + "." + o[3]);
        }
        return l;
    }

    static List<String> macBul(String y) {
        List<String> l = new ArrayList<>();
        String t = y.toUpperCase(Locale.US).replace('O', '0').replace('I', '1').replace('L', '1').replace('S', '5');
        Matcher m = MAC.matcher(t);
        while (m.find()) {
            StringBuilder b = new StringBuilder();
            for (int i = 1; i <= 6; i++) { if (i > 1) b.append('-'); b.append(m.group(i)); }
            String x = b.toString();
            if (x.equals("00-00-00-00-00-00") || x.equals("FF-FF-FF-FF-FF-FF") || x.startsWith("00-00-00-00-00")) continue;
            l.add(x);
        }
        return l;
    }

    static String windowsBul(List<Satir> s) {
        String ad = null;
        for (Satir l : s) {
            Matcher m = WIN.matcher(l.yazi);
            if (!m.find()) continue;
            String no = m.group(1).replaceAll("\\s+", " ").replace(',', '.');
            if (no.equalsIgnoreCase("vista")) no = "Vista";
            StringBuilder b = new StringBuilder("Windows ").append(no);
            int kelime = 0;
            for (String w : m.group(2).trim().split("\\s+")) {
                if (w.isEmpty() || kelime >= 4) break;
                boolean tanidik = false;
                for (String k : WIN_KELIME) if (k.equalsIgnoreCase(w)) { tanidik = true; break; }
                if (!tanidik) break;
                b.append(' ').append(w);
                kelime++;
            }
            if (kelime > 0 || ad == null) ad = b.toString();
            if (kelime > 0) break;
        }
        if (ad == null) return null;
        for (Satir l : s) {
            Matcher sp = SERVICE_PACK.matcher(l.yazi);
            if (sp.find()) { ad = ad + " SP" + sp.group(1); break; }
        }
        if (ad.matches("Windows (7|8|8\\.1|Vista).*")) return ad; // eski sürümlerde 22H2 gibi sürüm yok
        for (Satir l : s) {
            if (!(l.norm.contains("surum") || l.norm.contains("version") || l.norm.contains("versiyon"))) {
                Satir y = null;
                for (Satir e : s) if (e != l && Math.abs(e.r.centerY() - l.r.centerY()) < e.h() * 0.85 && e.r.left < l.r.left
                        && (e.norm.contains("surum") || e.norm.contains("version"))) { y = e; break; }
                if (y == null) continue;
            }
            Matcher m = WIN_SURUM.matcher(l.yazi);
            if (m.find()) return ad + " " + m.group(1).toUpperCase(Locale.US);
        }
        for (Satir l : s) { // etiket okunamadıysa: 22H2 / 24H2 gibi yazan herhangi bir satır
            Matcher m = WIN_SURUM.matcher(l.yazi);
            if (m.find()) return ad + " " + m.group(1).toUpperCase(Locale.US);
        }
        return ad;
    }

    private static String adDuzelt(String v) {
        if (v == null) return null;
        String t = v.trim().split("\\s+")[0].replaceAll("[^\\p{L}\\p{N}\\-_.]", "");
        t = t.replaceAll("[.\\-_]+$", "");
        // Ad büyük harfliyse OCR'ın küçük l / | okuduğu yerler büyük I'dır
        String harf = t.replaceAll("[^\\p{L}]", "");
        if (!harf.isEmpty() && harf.replace("l", "").equals(harf.replace("l", "").toUpperCase(new Locale("tr", "TR"))))
            t = t.replace('l', 'I');
        return t.length() >= 2 ? t : null;
    }

    private static String cpuDuzelt(String v) {
        if (v == null) return null;
        String s = v.replace("(R)", "").replace("(r)", "").replace("(TM)", "").replace("(tm)", "")
                .replace("®", "").replace("™", "").replaceAll("\\s+", " ").trim()
                .replaceAll("(?i)(@\\s*[\\d.,]+\\s*GHz)\\s+[\\d.,]+\\s*GHz$", "$1");
        return s.length() >= 3 ? s : null;
    }

    static String boyutDuzelt(String v) {
        if (v == null || !v.matches(".*\\d.*")) return null;
        Matcher m = BOYUT.matcher(v);
        if (m.find()) {
            try {
                double d = Double.parseDouble(m.group(1).replace(',', '.'));
                String n = d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d).replace('.', ',');
                return n + " " + m.group(2).toUpperCase(Locale.US);
            } catch (NumberFormatException ignored) {}
        }
        return v.length() > 30 ? v.substring(0, 30) : v;
    }
}
