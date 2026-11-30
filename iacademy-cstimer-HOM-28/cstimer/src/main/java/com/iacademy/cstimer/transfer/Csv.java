package com.iacademy.cstimer.transfer;

import java.util.ArrayList;
import java.util.List;

/**
 * Minimal RFC 4180 CSV reading and writing. Plain Java, no Spring.
 *
 * <p>Writing: a cell is quoted when it contains a comma, a quote, a line break or leading/trailing spaces; quotes are
 * doubled. A text cell that starts with {@code =}, {@code +}, {@code -} or {@code @} gets a leading apostrophe so a
 * spreadsheet shows it as text instead of running it as a formula (CSV injection). Reading removes that apostrophe
 * again, so export followed by import gives back the original text.
 */
public final class Csv {
    private Csv() {
    }

    /** One text cell, made safe for spreadsheets and quoted when needed. */
    public static String textCell(String value) {
        if (value == null) {
            return "";
        }
        String safe = startsLikeFormula(value) ? "'" + value : value;
        return quoteIfNeeded(safe);
    }

    /** One cell that is a number or a fixed word (never user text): only quoted when needed. */
    public static String plainCell(Object value) {
        return value == null ? "" : quoteIfNeeded(value.toString());
    }

    /** Undoes {@link #textCell}'s formula protection. */
    public static String unprotect(String value) {
        if (value != null && value.length() > 1 && value.charAt(0) == '\'' && startsLikeFormula(value.substring(1))) {
            return value.substring(1);
        }
        return value;
    }

    private static boolean startsLikeFormula(String value) {
        return !value.isEmpty() && "=+-@".indexOf(value.charAt(0)) >= 0;
    }

    private static String quoteIfNeeded(String value) {
        boolean needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n")
                || value.contains("\r") || (!value.isEmpty() && (value.charAt(0) == ' ' || value.endsWith(" ")));
        return needsQuotes ? "\"" + value.replace("\"", "\"\"") + "\"" : value;
    }

    /**
     * Parses CSV text into rows of cells. Quoted cells may contain commas, doubled quotes and line breaks. Blank
     * lines are skipped. A leading UTF-8 byte order mark is ignored.
     *
     * @throws IllegalArgumentException for a quote that is never closed
     */
    public static List<List<String>> parse(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        boolean cellWasQuoted = false;
        int i = text.startsWith("﻿") ? 1 : 0;
        for (; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cell.append(c);
                }
            } else if (c == '"' && cell.isEmpty() && !cellWasQuoted) {
                quoted = true;
                cellWasQuoted = true;
            } else if (c == ',') {
                row.add(cell.toString());
                cell.setLength(0);
                cellWasQuoted = false;
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                row.add(cell.toString());
                addUnlessBlank(rows, row);
                row = new ArrayList<>();
                cell.setLength(0);
                cellWasQuoted = false;
            } else {
                cell.append(c);
            }
        }
        if (quoted) {
            throw new IllegalArgumentException("The file ends inside a quoted cell (a \" is never closed)");
        }
        row.add(cell.toString());
        addUnlessBlank(rows, row);
        return rows;
    }

    private static void addUnlessBlank(List<List<String>> rows, List<String> row) {
        if (!(row.size() == 1 && row.get(0).isBlank())) {
            rows.add(row);
        }
    }
}
