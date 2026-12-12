package com.onselozden.pcenvanter;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Bağımlılıksız basit .xlsx yazıcı. */
public final class XlsxYazici {
    private static final String[] BASLIK = {"Sıra", "Bölüm", "PC Adı", "Kullanan Kişi", "IP Adresi", "MAC Adresi",
            "İşlemci", "RAM", "Disk", "Windows", "Not"};
    private static final int[] GENISLIK = {6, 16, 20, 22, 15, 19, 42, 9, 24, 26, 30};
    private static final String HARF = "ABCDEFGHIJK";
    private static final String NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final String NSR = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String XML = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n";

    private XlsxYazici() {}

    public static File yaz(Context c, Veri.Firma f, List<Veri.Pc> liste) throws IOException {
        File dir = new File(c.getCacheDir(), "export");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("klasör açılamadı");
        File[] eski = dir.listFiles();
        if (eski != null) for (File e : eski) e.delete();
        Date simdi = new Date();
        String ad = f.ad.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (ad.isEmpty()) ad = "Firma";
        File out = new File(dir, ad + " PC Envanter " + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(simdi) + ".xlsx");
        int son = 3 + liste.size();
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(out))) {
            ekle(z, "[Content_Types].xml", XML
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                    + "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>"
                    + "</Types>");
            ekle(z, "_rels/.rels", XML
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"" + NSR + "/officeDocument\" Target=\"xl/workbook.xml\"/>"
                    + "</Relationships>");
            ekle(z, "xl/workbook.xml", XML
                    + "<workbook xmlns=\"" + NS + "\" xmlns:r=\"" + NSR + "\">"
                    + "<sheets><sheet name=\"PC Envanter\" sheetId=\"1\" r:id=\"rId1\"/></sheets>"
                    + "<definedNames><definedName name=\"_xlnm._FilterDatabase\" localSheetId=\"0\" hidden=\"1\">'PC Envanter'!$A$3:$K$" + son + "</definedName></definedNames>"
                    + "</workbook>");
            ekle(z, "xl/_rels/workbook.xml.rels", XML
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"" + NSR + "/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                    + "<Relationship Id=\"rId2\" Type=\"" + NSR + "/styles\" Target=\"styles.xml\"/>"
                    + "</Relationships>");
            ekle(z, "xl/styles.xml", stiller());
            ekle(z, "xl/worksheets/sheet1.xml", sayfa(f, liste, son, new SimpleDateFormat("dd.MM.yyyy", Locale.US).format(simdi)));
        }
        return out;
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
        b.append("<dimension ref=\"A1:K").append(son).append("\"/>");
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
            String[] d = {p.bolum, p.ad, p.kullanici, p.ip, p.mac, p.islemci, p.ram, p.disk, p.windows, p.notlar};
            for (int i = 0; i < d.length; i++) {
                int st = (i == 3 || i == 4 || i == 6) ? sc : s;
                hucre(b, HARF.charAt(i + 1) + String.valueOf(r), st, d[i]);
            }
            b.append("</row>");
        }
        b.append("</sheetData>");
        b.append("<autoFilter ref=\"A3:K").append(son).append("\"/>");
        b.append("<mergeCells count=\"2\"><mergeCell ref=\"A1:K1\"/><mergeCell ref=\"A2:K2\"/></mergeCells>");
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
