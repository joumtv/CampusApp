package com.example.campusapp2;

import android.content.Context;
import android.net.Uri;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Minimal Excel (.xlsx) reader/writer with no extra libraries.
 * An .xlsx file is just a ZIP of XML files, so we write/read those XML parts directly.
 * (Old binary .xls files are not supported: in Excel use Save As -> Excel Workbook .xlsx.)
 */
public class XlsxUtil {
    private static final String XML = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>";

    // ======================= WRITE =======================
    public static void write(Context c, Uri uri, String[] header, List<String[]> rows) throws IOException {
        try (OutputStream os = c.getContentResolver().openOutputStream(uri);
             ZipOutputStream z = new ZipOutputStream(os)) {

            put(z, "[Content_Types].xml", XML
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                    + "</Types>");

            put(z, "_rels/.rels", XML
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                    + "</Relationships>");

            put(z, "xl/workbook.xml", XML
                    + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                    + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                    + "<sheets><sheet name=\"Sheet1\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");

            put(z, "xl/_rels/workbook.xml.rels", XML
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                    + "</Relationships>");

            StringBuilder sb = new StringBuilder(XML);
            sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
            sb.append("<cols><col min=\"1\" max=\"").append(Math.max(1, header.length))
                    .append("\" width=\"24\" customWidth=\"1\"/></cols><sheetData>");
            appendRow(sb, 1, header, true);
            for (int i = 0; i < rows.size(); i++) appendRow(sb, i + 2, rows.get(i), false);
            sb.append("</sheetData></worksheet>");
            put(z, "xl/worksheets/sheet1.xml", sb.toString());
        }
    }

    private static void put(ZipOutputStream z, String name, String content) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        z.write(content.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }

    private static void appendRow(StringBuilder sb, int rowNum, String[] cells, boolean forceText) {
        sb.append("<row r=\"").append(rowNum).append("\">");
        for (int i = 0; i < cells.length; i++) {
            String v = cells[i] == null ? "" : cells[i];
            if (v.isEmpty()) continue;
            String ref = colName(i) + rowNum;
            if (!forceText && v.matches("[1-9][0-9]{0,8}|0")) {            // plain small numbers (e.g. year) stay numbers
                sb.append("<c r=\"").append(ref).append("\"><v>").append(v).append("</v></c>");
            } else {
                sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                        .append(esc(v)).append("</t></is></c>");
            }
        }
        sb.append("</row>");
    }

    private static String colName(int idx) {   // 0 -> A, 25 -> Z, 26 -> AA
        StringBuilder s = new StringBuilder();
        for (int n = idx + 1; n > 0; n = (n - 1) / 26) s.insert(0, (char) ('A' + (n - 1) % 26));
        return s.toString();
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ======================= READ =======================
    public static List<String[]> read(Context c, Uri uri) throws IOException {
        Map<String, byte[]> files = new HashMap<>();
        try (InputStream is = c.getContentResolver().openInputStream(uri);
             ZipInputStream zin = new ZipInputStream(is)) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                String n = e.getName();
                if (n.equals("xl/sharedStrings.xml") || (n.startsWith("xl/worksheets/sheet") && n.endsWith(".xml")))
                    files.put(n, readAll(zin));
            }
        }
        byte[] sheet = files.get("xl/worksheets/sheet1.xml");
        if (sheet == null) {                                   // sheet renamed: take the first worksheet found
            List<String> names = new ArrayList<>();
            for (String k : files.keySet()) if (k.startsWith("xl/worksheets/")) names.add(k);
            Collections.sort(names);
            if (!names.isEmpty()) sheet = files.get(names.get(0));
        }
        if (sheet == null) throw new IOException("No worksheet found. Save the file as Excel Workbook (.xlsx) or CSV.");
        return parseSheet(sheet, parseShared(files.get("xl/sharedStrings.xml")));
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toByteArray();
    }

    /** Excel stores most text once in sharedStrings.xml and cells point to it by index. */
    private static List<String> parseShared(byte[] data) throws IOException {
        List<String> out = new ArrayList<>();
        if (data == null) return out;
        try {
            XmlPullParser p = Xml.newPullParser();
            p.setInput(new ByteArrayInputStream(data), "UTF-8");
            StringBuilder sb = null;
            boolean inT = false;
            for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
                if (ev == XmlPullParser.START_TAG) {
                    if (p.getName().equals("si")) sb = new StringBuilder();
                    else if (p.getName().equals("t")) inT = true;
                } else if (ev == XmlPullParser.TEXT) {
                    if (inT && sb != null) sb.append(p.getText());
                } else if (ev == XmlPullParser.END_TAG) {
                    if (p.getName().equals("t")) inT = false;
                    else if (p.getName().equals("si") && sb != null) { out.add(sb.toString()); sb = null; }
                }
            }
        } catch (XmlPullParserException ex) {
            throw new IOException("Could not read Excel strings", ex);
        }
        return out;
    }

    private static List<String[]> parseSheet(byte[] data, List<String> shared) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try {
            XmlPullParser p = Xml.newPullParser();
            p.setInput(new ByteArrayInputStream(data), "UTF-8");
            List<String> row = null;
            String type = null;
            StringBuilder text = null;
            boolean collecting = false;
            for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
                if (ev == XmlPullParser.START_TAG) {
                    String n = p.getName();
                    if (n.equals("row")) {
                        row = new ArrayList<>();
                    } else if (n.equals("c") && row != null) {
                        int col = colIndex(p.getAttributeValue(null, "r"), row.size());
                        while (row.size() < col) row.add("");          // fill skipped empty cells
                        type = p.getAttributeValue(null, "t");
                        text = new StringBuilder();
                    } else if (n.equals("v") || n.equals("t")) {
                        collecting = true;
                    }
                } else if (ev == XmlPullParser.TEXT) {
                    if (collecting && text != null) text.append(p.getText());
                } else if (ev == XmlPullParser.END_TAG) {
                    String n = p.getName();
                    if (n.equals("v") || n.equals("t")) {
                        collecting = false;
                    } else if (n.equals("c") && row != null && text != null) {
                        row.add(cellValue(type, text.toString(), shared));
                        text = null;
                    } else if (n.equals("row") && row != null) {
                        boolean empty = true;
                        for (String s : row) if (!s.isEmpty()) { empty = false; break; }
                        if (!empty) rows.add(row.toArray(new String[0]));
                        row = null;
                    }
                }
            }
        } catch (XmlPullParserException ex) {
            throw new IOException("Could not read the Excel sheet", ex);
        }
        return rows;
    }

    private static int colIndex(String ref, int fallback) {   // "C5" -> 2
        if (ref == null) return fallback;
        int idx = 0;
        for (int i = 0; i < ref.length() && Character.isLetter(ref.charAt(i)); i++)
            idx = idx * 26 + (Character.toUpperCase(ref.charAt(i)) - 'A' + 1);
        return idx == 0 ? fallback : idx - 1;
    }

    private static String cellValue(String type, String raw, List<String> shared) {
        if ("s".equals(type)) {
            try { return shared.get(Integer.parseInt(raw.trim())).trim(); }
            catch (Exception e) { return ""; }
        }
        String v = raw.trim();
        if (v.matches("-?\\d+\\.0+")) v = v.substring(0, v.indexOf('.'));   // 2.0 -> 2
        return v;
    }
}
