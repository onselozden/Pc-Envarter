package com.onselozden.pcenvanter;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

/** Uygulamanın (veya başka bir) Excel dosyasından firma + PC listelerini okur. */
public final class XlsxOkuyucu {
    public static final class Sayfa {
        public String firma = "";
        public final List<Map<String, String>> pcler = new ArrayList<>();
    }

    public static final class Hata extends Exception {
        Hata(String m) { super(m); }
    }

    private static final long SINIR = 30L * 1024 * 1024;
    private static final Map<String, String> BASLIK = new HashMap<>();
    static {
        String[][] b = {{"bolum", "bolum"}, {"departman", "bolum"}, {"pc adi", "ad"}, {"bilgisayar adi", "ad"},
                {"cihaz adi", "ad"}, {"kullanan kisi", "kullanici"}, {"kullanici", "kullanici"}, {"ip adresi", "ip"},
                {"ip", "ip"}, {"mac adresi", "mac"}, {"mac", "mac"}, {"islemci", "islemci"}, {"ram", "ram"},
                {"windows", "windows"}, {"not", "notlar"}, {"notlar", "notlar"}, {"aciklama", "notlar"}};
        for (String[] x : b) BASLIK.put(x[0], x[1]);
    }

    private XlsxOkuyucu() {}

    static String norm(String s) {
        return OcrOkuyucu.normal(s == null ? "" : s).replaceAll("\\s+", " ").trim();
    }

    public static List<Sayfa> oku(InputStream in) throws IOException, Hata {
        Map<String, byte[]> dosya = new HashMap<>();
        long toplam = 0;
        try (ZipInputStream z = new ZipInputStream(in)) {
            ZipEntry e;
            byte[] tampon = new byte[16384];
            while ((e = z.getNextEntry()) != null) {
                String ad = e.getName();
                if (!(ad.endsWith(".xml") || ad.endsWith(".rels"))) continue;
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                int n;
                while ((n = z.read(tampon)) > 0) {
                    b.write(tampon, 0, n);
                    toplam += n;
                    if (toplam > SINIR) throw new Hata("Excel dosyası çok büyük");
                }
                dosya.put(ad, b.toByteArray());
            }
        }
        if (!dosya.containsKey("xl/workbook.xml")) throw new Hata("Bu bir Excel (.xlsx) dosyası değil");

        // sayfa sırası ve adları
        Map<String, String> hedef = new HashMap<>();
        if (dosya.containsKey("xl/_rels/workbook.xml.rels")) {
            NodeList r = xml(dosya.get("xl/_rels/workbook.xml.rels")).getElementsByTagName("Relationship");
            for (int i = 0; i < r.getLength(); i++) {
                Element x = (Element) r.item(i);
                String t = x.getAttribute("Target");
                if (t.startsWith("/")) t = t.substring(1); else t = "xl/" + t;
                hedef.put(x.getAttribute("Id"), t);
            }
        }
        List<String[]> sayfalar = new ArrayList<>(); // {ad, yol}
        NodeList sl = xml(dosya.get("xl/workbook.xml")).getElementsByTagName("sheet");
        for (int i = 0; i < sl.getLength(); i++) {
            Element x = (Element) sl.item(i);
            String rid = x.getAttribute("r:id");
            String yol = hedef.get(rid);
            if (yol == null) yol = "xl/worksheets/sheet" + (i + 1) + ".xml";
            sayfalar.add(new String[]{x.getAttribute("name"), yol});
        }

        List<String> paylasim = new ArrayList<>();
        if (dosya.containsKey("xl/sharedStrings.xml")) {
            NodeList si = xml(dosya.get("xl/sharedStrings.xml")).getElementsByTagName("si");
            for (int i = 0; i < si.getLength(); i++) paylasim.add(metin((Element) si.item(i)));
        }

        List<Sayfa> sonuc = new ArrayList<>();
        for (String[] sy : sayfalar) {
            byte[] veri = dosya.get(sy[1]);
            if (veri == null) continue;
            Sayfa s = sayfaOku(xml(veri), paylasim, sy[0]);
            if (s != null) sonuc.add(s);
        }
        if (sonuc.isEmpty()) throw new Hata("Excel'de 'PC Adı' başlıklı sütun bulunamadı");
        return sonuc;
    }

    private static Sayfa sayfaOku(Document d, List<String> paylasim, String sayfaAdi) {
        List<Map<Integer, String>> satirlar = new ArrayList<>();
        NodeList rows = d.getElementsByTagName("row");
        for (int i = 0; i < rows.getLength(); i++) {
            Map<Integer, String> h = new HashMap<>();
            NodeList cs = ((Element) rows.item(i)).getElementsByTagName("c");
            for (int k = 0; k < cs.getLength(); k++) {
                Element c = (Element) cs.item(k);
                String ref = c.getAttribute("r");
                if (ref.isEmpty()) continue;
                String t = c.getAttribute("t"), v;
                if (t.equals("inlineStr")) {
                    v = metin(c);
                } else {
                    NodeList vl = c.getElementsByTagName("v");
                    v = vl.getLength() > 0 ? vl.item(0).getTextContent() : "";
                    if (t.equals("s")) {
                        try { v = paylasim.get(Integer.parseInt(v.trim())); } catch (Exception ignored) { v = ""; }
                    } else if (v.matches("\\d+\\.0")) {
                        v = v.substring(0, v.length() - 2);
                    }
                }
                h.put(sutun(ref), v == null ? "" : v.trim());
            }
            satirlar.add(h);
        }
        int bi = -1;
        Map<Integer, String> harita = new HashMap<>();
        for (int i = 0; i < Math.min(30, satirlar.size()); i++) {
            Map<Integer, String> m = new HashMap<>();
            for (Map.Entry<Integer, String> e : satirlar.get(i).entrySet()) {
                String a = BASLIK.get(norm(e.getValue()));
                if (a != null) m.put(e.getKey(), a);
            }
            if (m.containsValue("ad") && m.size() >= 2) { bi = i; harita = m; break; }
        }
        if (bi < 0) return null;
        Sayfa s = new Sayfa();
        for (int i = 0; i < bi && s.firma.isEmpty(); i++)
            for (String v : satirlar.get(i).values())
                if (v.contains("Envanter")) {
                    s.firma = v.split("\\s+[–-]\\s+Bilgisayar Envanteri")[0].trim();
                    break;
                }
        if (s.firma.isEmpty()) {
            String n = norm(sayfaAdi);
            if (!n.isEmpty() && !n.equals("pc envanter") && !n.matches("(sayfa|sheet)\\s*\\d*")) s.firma = sayfaAdi.trim();
        }
        for (int i = bi + 1; i < satirlar.size(); i++) {
            Map<String, String> pc = new LinkedHashMap<>();
            boolean dolu = false;
            for (Map.Entry<Integer, String> e : harita.entrySet()) {
                String v = satirlar.get(i).get(e.getKey());
                if (v == null) v = "";
                pc.put(e.getValue(), v);
                if (!v.isEmpty()) dolu = true;
            }
            if (dolu) s.pcler.add(pc);
        }
        return s;
    }

    private static int sutun(String ref) {
        int k = 0;
        for (int i = 0; i < ref.length(); i++) {
            char c = ref.charAt(i);
            if (c < 'A' || c > 'Z') break;
            k = k * 26 + (c - 'A' + 1);
        }
        return k - 1;
    }

    private static String metin(Element e) {
        StringBuilder b = new StringBuilder();
        NodeList ts = e.getElementsByTagName("t");
        for (int i = 0; i < ts.getLength(); i++) {
            Node t = ts.item(i);
            // <rPh> (okunuş) içindeki t'leri alma
            if (t.getParentNode() != null && "rPh".equals(t.getParentNode().getNodeName())) continue;
            b.append(t.getTextContent());
        }
        return b.toString();
    }

    private static Document xml(byte[] veri) throws IOException {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(false);
            f.setExpandEntityReferences(false);
            try { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true); } catch (Exception ignored) {}
            DocumentBuilder b = f.newDocumentBuilder();
            return b.parse(new ByteArrayInputStream(veri));
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Excel okunamadı: " + e.getMessage());
        }
    }
}
