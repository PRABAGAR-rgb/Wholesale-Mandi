package com.freshbulk.util;

/**
 * Prevents spreadsheet formula injection (=, +, -, @, tab, CR) when exporting CSV reports.
 */
public final class CsvSanitizer {

    private CsvSanitizer() {
    }

    public static String escapeCsvCell(Object raw) {
        if (raw == null) {
            return "";
        }
        String text = String.valueOf(raw);
        if (!text.isEmpty()) {
            char first = text.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                text = "'" + text;
            }
        }
        boolean needsQuotes = text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r");
        if (needsQuotes) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
