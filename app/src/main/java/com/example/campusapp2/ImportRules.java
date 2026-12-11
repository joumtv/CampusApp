package com.example.campusapp2;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Small rules used when importing rows from Excel or CSV. They contain no Android code,
 * so they can be unit-tested on the computer (see ImportRulesTest).
 */
public class ImportRules {
    public static final int MAX_YEAR = 10;   // the security rules accept years 1..10

    /** Empty text means year 1. Returns 0 when the text is not a year between 1 and MAX_YEAR (skip the row). */
    public static int parseYear(String s) {
        if (s == null) return 1;
        String t = s.trim();
        if (t.isEmpty()) return 1;
        if (t.matches("\\d+\\.0+")) t = t.substring(0, t.indexOf('.'));   // Excel may give 2.0
        String digits = t.replaceAll("[^0-9]", "");                       // "Year 2" -> 2
        if (digits.isEmpty() || digits.length() > 3) return 0;
        int y = Integer.parseInt(digits);
        return (y >= 1 && y <= MAX_YEAR) ? y : 0;
    }

    /**
     * Returns the date as yyyy-MM-dd.
     * - Excel serial numbers such as 45547 are converted.
     * - Day/month/year such as 12/9/2024 (Vietnamese order) is converted.
     * - Anything else is returned unchanged.
     */
    public static String normalizeDate(String s) {
        if (s == null) return "";
        String t = s.trim();
        if (t.matches("\\d{5}(\\.0+)?")) {
            long days = Long.parseLong(t.split("\\.")[0]);
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.format(new Date((days - 25569L) * 86400000L));   // 25569 = days from 1899-12-30 to 1970-01-01
        }
        if (t.matches("\\d{1,2}/\\d{1,2}/\\d{4}")) {
            String[] p = t.split("/");
            int day = Integer.parseInt(p[0]), month = Integer.parseInt(p[1]);
            if (day >= 1 && day <= 31 && month >= 1 && month <= 12)
                return String.format(Locale.US, "%s-%02d-%02d", p[2], month, day);
        }
        return t;
    }
}
