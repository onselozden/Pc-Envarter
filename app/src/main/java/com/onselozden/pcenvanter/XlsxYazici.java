package com.onselozden.pcenvanter;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Bağımlılıksız basit .xlsx yazıcı. */
public final class XlsxYazici {
    private static final String[] BASLIK = {"Sıra", "Bölüm", "PC Adı", "Kullanan Kişi", "IP Adresi", "MAC Adresi",
            "İşlemci", "RAM", "Windows", "Not"};
    private static final int[] GENISLIK = {6, 16, 20, 22, 15, 19, 42, 9, 26, 30};
    private static final String HARF = "ABCDEFGHIJ";
    private static final String NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final String NSR = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String XML = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n";

    private XlsxYazici() {}

    private static File temizKlasor(Context c) throws IOException {
        File dir = new File(c.getCacheDir(), "export");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("klasör açılamadı");
        File[] eski = dir.listFiles();
        if (eski != null) for (File e : eski) e.delete();
        return dir;
    }

    private static String bugun(String desen) {
        return new SimpleDateFormat(desen, Locale.US).format(new Date());
    }

    /** Tek firmanın listesi. */
    public static File yaz(Context c, Veri.Firma f, List<Veri.Pc> liste) throws IOException {
        String ad = f.ad.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (ad.isEmpty()) ad = "Firma";
        File out = new File(temizKlasor(c), ad + " PC Envanter " + bugun("yyyy-MM-dd") + ".xlsx");
        List<Veri.Firma> fl = new ArrayList<>();
        fl.add(f);
        List<List<Veri.Pc>> ll = new ArrayList<>();
        ll.add(liste);
        yazDosya(out, fl, ll);
        return out;
    }

    /** Yedek: bütün firmalar, her firma ayrı sayfada. */
    public static File yazHepsi(Context c, List<Veri.Firma> firmalar) throws IOException {
        File out = new File(temizKlasor(c), "PC Envanter Yedek " + bugun("yyyy-MM-dd HH.mm") + ".xlsx");
        List<List<Veri.Pc>> ll = new ArrayList<>();
        for (Veri.Firma f : firmalar) ll.add(Veri.sirali(f));
        yazDosya(out, firmalar, ll);
        return out;
    }

    private static String sayfaAdi(String ad, Set<String> kullanilan) {
        String s = ad.replaceAll("[\\[\\]:*?/\\\\']", " ").replaceAll("\\s+", " ").trim();
        if (s.isEmpty()) s = "Firma";
        if (s.length() > 28) s = s.substring(0, 28).trim();
        String sonuc = s;
        for (int i = 2; kullanilan.contains(sonuc.toLowerCase(Locale.ROOT)); i++) sonuc = s + " " + i;
        kullanilan.add(sonuc.toLowerCase(Locale.ROOT));
        return sonuc;
    }

    private static void yazDosya(File out, List<Veri.Firma> firmalar, List<List<Veri.Pc>> listeler) throws IOException {
        int n = Math.max(1, firmalar.size());
        String tarih = bugun("dd.MM.yyyy");
        Set<String> kullanilan = new HashSet<>();
        StringBuilder ct = new StringBuilder(XML)
                .append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
                .append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
                .append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
                .append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
                .append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
        StringBuilder sheets = new StringBuilder(), names = new StringBuilder(), rels = new StringBuilder();
        String[] adlar = new String[n];
        for (int i = 0; i < n; i++) {
            Veri.Firma f = i < firmalar.size() ? firmalar.get(i) : null;
            adlar[i] = f == null ? "PC Envanter" : (firmalar.size() == 1 ? "PC Envanter" : sayfaAdi(f.ad, kullanilan));
            int son = 3 + (f == null ? 0 : listeler.get(i).size());
            ct.append("<Override PartName=\"/xl/worksheets/sheet").append(i + 1)
                    .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
            sheets.append("<sheet name=\"").append(kacis(adlar[i])).append("\" sheetId=\"").append(i + 1)
                    .append("\" r:id=\"rId").append(i + 1).append("\"/>");
            names.append("<definedName name=\"_xlnm._FilterDatabase\" localSheetId=\"").append(i)
                    .append("\" hidden=\"1\">'").append(kacis(adlar[i])).append("'!$A$3:$J$").append(son).append("</definedName>");
            rels.append("<Relationship Id=\"rId").append(i + 1).append("\" Type=\"").append(NSR)
                    .append("/worksheet\" Target=\"worksheets/sheet").append(i + 1).append(".xml\"/>");
        }
        ct.append("</Types>");
        rels.append("<Relationship Id=\"rId").append(n + 1).append("\" Type=\"").append(NSR).append("/styles\" Target=\"styles.xml\"/>");
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(out))) {
            ekle(z, "[Content_Types].xml", ct.toString());
            ekle(z, "_rels/.rels", XML
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"" + NSR + "/officeDocument\" Target=\"xl/workbook.xml\"/>"
                    + "</Relationships>");
            ekle(z, "xl/workbook.xml", XML + "<workbook xmlns=\"" + NS + "\" xmlns:r=\"" + NSR + "\"><sheets>"
                    + sheets + "</sheets><definedNames>" + names + "</definedNames></workbook>");
            ekle(z, "xl/_rels/workbook.xml.rels", XML
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" + rels + "</Relationships>");
            ekle(z, "xl/styles.xml", stiller());
            for (int i = 0; i < n; i++) {
                if (i < firmalar.size()) {
                    List<Veri.Pc> l = listeler.get(i);
                    ekle(z, "xl/worksheets/sheet" + (i + 1) + ".xml", sayfa(firmalar.get(i), l, 3 + l.size(), tarih));
                } else {
                    Veri.Firma bos = new Veri.Firma();
                    bos.ad = "Kayıt yok";
                    ekle(z, "xl/worksheets/sheet1.xml", sayfa(bos, new ArrayList<>(), 3, tarih));
                }
            }
        }
    }

    private static void ekle(ZipOutputStream z, String ad, String icerik) throws IOException {
        z.putNextEntry(new ZipEntry(ad));
        z.write(icerik.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }

    private static String stiller() {
        String kenar = "<border><left style=\"thin\"><color rgb=\"FFD0D5DD\"/></left><right style=\"thin\"><color rgb=\"FFD0D5DD\"/></right>"
                + "<top style=\"thin\"><color rgb=\"FFD0D5DD\"/></top><bottom style=\"thin\"><color rgb=\"FFD0D5DD\"/></bottom><diagonal/></border>";
        String v = "<alignment vertical=\"center\"/>";
        String vc = "<alignment horizontal=\"center\" vertical=\"center\"/>";
        return XML + "<styleSheet xmlns=\"" + NS + "\">"
                + "<fonts count=\"4\">"
                + "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"15\"/><color rgb=\"FF14181F\"/><name val=\"Calibri\"/></font>"
                + "<font><i/><sz val=\"10\"/><color rgb=\"FF6B7280\"/><name val=\"Calibri\"/></font>"
                + "</fonts>"
                + "<fills count=\"4\">"
                + "<fill><patternFill patternType=\"none\"/></fill>"
                + "<fill><patternFill patternType=\"gray125\"/></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF0A5CFF\"/><bgColor indexed=\"64\"/></patternFill></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFF2F5FA\"/><bgColor indexed=\"64\"/></patternFill></fill>"
                + "</fills>"
                + "<borders count=\"2\"><border><left/><right/><top/><bottom/><diagonal/></border>" + kenar + "</borders>"
                + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                + "<cellXfs count=\"8\">"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
                + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\">" + vc + "</xf>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\">" + v + "</xf>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\">" + v + "</xf>"
                + "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyAlignment=\"1\">" + v + "</xf>"
                + "<xf numFmtId=\"0\" fontId=\"3\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\">" + vc + "</xf>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\">" + vc + "</xf>"
                + "</cellXfs>"
                + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>"
                + "</styleSheet>";
    }

    private static String sayfa(Veri.Firma f, List<Veri.Pc> liste, int son, String tarih) {
        StringBuilder b = new StringBuilder(XML);
        b.append("<worksheet xmlns=\"").append(NS).append("\" xmlns:r=\"").append(NSR).append("\">");
        b.append("<dimension ref=\"A1:J").append(son).append("\"/>");
        b.append("<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"3\" topLeftCell=\"A4\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>");
        b.append("<sheetFormatPr defaultRowHeight=\"15\"/><cols>");
        for (int i = 0; i < GENISLIK.length; i++)
            b.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1).append("\" width=\"").append(GENISLIK[i]).append("\" customWidth=\"1\"/>");
        b.append("</cols><sheetData>");
        b.append("<row r=\"1\" ht=\"26\" customHeight=\"1\">");
        hucre(b, "A1", 4, f.ad + " – Bilgisayar Envanteri");
        b.append("</row><row r=\"2\">");
        hucre(b, "A2", 5, "Toplam " + liste.size() + " bilgisayar  ·  Tarih: " + tarih);
        b.append("</row><row r=\"3\" ht=\"20\" customHeight=\"1\">");
        for (int i = 0; i < BASLIK.length; i++) hucre(b, HARF.charAt(i) + "3", 1, BASLIK[i]);
        b.append("</row>");
        for (int k = 0; k < liste.size(); k++) {
            Veri.Pc p = liste.get(k);
            int r = k + 4;
            boolean zebra = k % 2 == 1;
            int s = zebra ? 3 : 2, sc = zebra ? 7 : 6;
            b.append("<row r=\"").append(r).append("\">");
            b.append("<c r=\"A").append(r).append("\" s=\"").append(sc).append("\"><v>").append(k + 1).append("</v></c>");
            String[] d = {p.bolum, p.ad, p.kullanici, p.ip, p.mac, p.islemci, p.ram, p.windows, p.notlar};
            for (int i = 0; i < d.length; i++) {
                int st = (i == 3 || i == 4 || i == 6) ? sc : s;
                hucre(b, HARF.charAt(i + 1) + String.valueOf(r), st, d[i]);
            }
            b.append("</row>");
        }
        b.append("</sheetData>");
        b.append("<autoFilter ref=\"A3:J").append(son).append("\"/>");
        b.append("<mergeCells count=\"2\"><mergeCell ref=\"A1:J1\"/><mergeCell ref=\"A2:J2\"/></mergeCells>");
        b.append("<pageMargins left=\"0.4\" right=\"0.4\" top=\"0.5\" bottom=\"0.5\" header=\"0.3\" footer=\"0.3\"/>");
        b.append("<pageSetup orientation=\"landscape\"/>");
        b.append("</worksheet>");
        return b.toString();
    }

    private static void hucre(StringBuilder b, String ref, int stil, String metin) {
        b.append("<c r=\"").append(ref).append("\" s=\"").append(stil).append("\"");
        if (metin == null || metin.isEmpty()) { b.append("/>"); return; }
        b.append(" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(kacis(metin)).append("</t></is></c>");
    }

    private static String kacis(String s) {
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': b.append("&amp;"); break;
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '"': b.append("&quot;"); break;
                default:
                    if (c < 0x20 && c != '\t' && c != '\n' && c != '\r') continue;
                    b.append(c);
            }
        }
        return b.toString();
    }
}
