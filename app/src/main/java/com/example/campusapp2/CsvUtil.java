package com.example.campusapp2;

import android.content.Context;
import android.net.Uri;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Minimal CSV reader/writer (UTF-8 with BOM so Excel shows accents correctly). */
public class CsvUtil {

    public static void write(Context c, Uri uri, String[] header, List<String[]> rows) throws IOException {
        try (OutputStream os = c.getContentResolver().openOutputStream(uri);
             Writer w = new OutputStreamWriter(os, StandardCharsets.UTF_8)) {
            w.write('\uFEFF');
            writeRow(w, header);
            for (String[] r : rows) writeRow(w, r);
        }
    }

    private static void writeRow(Writer w, String[] cells) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(esc(cells[i]));
        }
        w.write(sb.append("\r\n").toString());
    }

    private static String esc(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r"))
            return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }

    public static List<String[]> read(Context c, Uri uri) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (InputStream is = c.getContentResolver().openInputStream(uri);
             BufferedReader r = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            String pending = null;                 // a quoted field may continue on the next line
            char delimiter = ',';
            boolean first = true;
            while ((line = r.readLine()) != null) {
                if (first) {
                    line = line.replace("\uFEFF", "");
                    // Excel in some locales (e.g. Vietnamese) saves CSV with ';'
                    if (line.contains(";") && !line.contains(",")) delimiter = ';';
                    first = false;
                }
                if (pending != null) line = pending + "\n" + line;
                else if (line.trim().isEmpty()) continue;
                if (countQuotes(line) % 2 != 0) { pending = line; continue; }   // still inside quotes
                pending = null;
                rows.add(parseLine(line, delimiter));
            }
            if (pending != null) rows.add(parseLine(pending, delimiter));
        }
        return rows;
    }

    private static int countQuotes(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == '"') n++;
        return n;
    }

    /** Splits one CSV record. Package-private so it can be unit-tested. */
    static String[] parseLine(String line, char delimiter) {
        List<String> out = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') { sb.append('"'); i++; }
                    else quoted = false;
                } else sb.append(ch);
            } else if (ch == '"') quoted = true;
            else if (ch == delimiter) { out.add(sb.toString().trim()); sb.setLength(0); }
            else sb.append(ch);
        }
        out.add(sb.toString().trim());
        return out.toArray(new String[0]);
    }
}
