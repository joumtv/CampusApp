package com.example.campusapp2;

import android.content.Context;
import android.net.Uri;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/** One entry point for spreadsheets: Excel (.xlsx) or CSV. Reading detects the format from the file content. */
public class TableIO {
    public static final String MIME_CSV = "text/csv";
    public static final String MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    public static void write(Context c, Uri uri, String[] header, List<String[]> rows, boolean xlsx) throws IOException {
        if (xlsx) XlsxUtil.write(c, uri, header, rows);
        else CsvUtil.write(c, uri, header, rows);
    }

    public static List<String[]> read(Context c, Uri uri) throws IOException {
        return isZip(c, uri) ? XlsxUtil.read(c, uri) : CsvUtil.read(c, uri);   // .xlsx files are ZIPs ("PK")
    }

    private static boolean isZip(Context c, Uri uri) throws IOException {
        try (InputStream is = c.getContentResolver().openInputStream(uri)) {
            return is != null && is.read() == 'P' && is.read() == 'K';
        }
    }
}
