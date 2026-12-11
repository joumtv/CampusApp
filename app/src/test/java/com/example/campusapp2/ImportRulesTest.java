package com.example.campusapp2;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Local unit tests (no emulator needed): run with ./gradlew test */
public class ImportRulesTest {

    @Test
    public void parseYear_acceptsPlainNumbersAndText() {
        assertEquals(2, ImportRules.parseYear("2"));
        assertEquals(3, ImportRules.parseYear("Year 3"));
        assertEquals(2, ImportRules.parseYear("2.0"));      // Excel may give 2.0
        assertEquals(10, ImportRules.parseYear("10"));
    }

    @Test
    public void parseYear_emptyMeansYearOne() {
        assertEquals(1, ImportRules.parseYear(""));
        assertEquals(1, ImportRules.parseYear("   "));
        assertEquals(1, ImportRules.parseYear(null));
    }

    @Test
    public void parseYear_rejectsValuesTheSecurityRulesWouldRefuse() {
        assertEquals(0, ImportRules.parseYear("0"));
        assertEquals(0, ImportRules.parseYear("11"));
        assertEquals(0, ImportRules.parseYear("2024"));
        assertEquals(0, ImportRules.parseYear("abc"));
    }

    @Test
    public void normalizeDate_convertsExcelSerialNumbers() {
        assertEquals("2024-09-12", ImportRules.normalizeDate("45547"));
        assertEquals("2024-09-12", ImportRules.normalizeDate("45547.0"));
    }

    @Test
    public void normalizeDate_convertsDayMonthYear() {
        assertEquals("2024-09-12", ImportRules.normalizeDate("12/9/2024"));
        assertEquals("2024-01-05", ImportRules.normalizeDate("05/01/2024"));
    }

    @Test
    public void normalizeDate_keepsOtherTextUnchanged() {
        assertEquals("2024-09-12", ImportRules.normalizeDate("2024-09-12"));
        assertEquals("2024-09-12", ImportRules.normalizeDate("  2024-09-12 "));
        assertEquals("31/13/2024", ImportRules.normalizeDate("31/13/2024"));   // month 13 is not a date
        assertEquals("", ImportRules.normalizeDate(null));
    }
}
