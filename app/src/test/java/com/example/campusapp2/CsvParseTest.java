package com.example.campusapp2;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

public class CsvParseTest {

    @Test
    public void splitsSimpleLine() {
        assertArrayEquals(new String[]{"a", "b", "c"}, CsvUtil.parseLine("a,b,c", ','));
    }

    @Test
    public void keepsCommaInsideQuotes() {
        assertArrayEquals(new String[]{"Smith, John", "x"}, CsvUtil.parseLine("\"Smith, John\",x", ','));
    }

    @Test
    public void readsEscapedQuotes() {
        assertArrayEquals(new String[]{"He said \"hi\"", "y"}, CsvUtil.parseLine("\"He said \"\"hi\"\"\",y", ','));
    }

    @Test
    public void supportsSemicolonFromVietnameseExcel() {
        assertArrayEquals(new String[]{"ST-1", "An", "an@x.edu"}, CsvUtil.parseLine("ST-1;An;an@x.edu", ';'));
    }

    @Test
    public void trimsSpacesAndKeepsEmptyLastCell() {
        assertArrayEquals(new String[]{"a", "b", ""}, CsvUtil.parseLine(" a , b ,", ','));
    }

    @Test
    public void keepsLineBreakInsideQuotes() {
        assertArrayEquals(new String[]{"line1\nline2", "z"}, CsvUtil.parseLine("\"line1\nline2\",z", ','));
    }
}
