package com.rainwater.service;

import com.rainwater.model.ReportTable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Writes a report as a CSV file (comma-separated, UTF-8) that spreadsheet programs can open.
 * Numbers are written without thousands separators so they stay numbers in the spreadsheet.
 * The report title and summary are added as the first and last lines.
 */
public class ReportExporter {

    /** The CSV text of a report. */
    public static String toCsv(String title, ReportTable table) {
        StringBuilder sb = new StringBuilder();
        sb.append(cell(title)).append("\r\n");
        for (int i = 0; i < table.columns().length; i++) {
            sb.append(i == 0 ? "" : ",").append(cell(table.columns()[i]));
        }
        sb.append("\r\n");
        for (Object[] row : table.rows()) {
            for (int i = 0; i < row.length; i++) {
                sb.append(i == 0 ? "" : ",").append(cell(row[i]));
            }
            sb.append("\r\n");
        }
        if (table.summary() != null && !table.summary().isBlank()) {
            sb.append("\r\n").append(cell("Summary: " + table.summary())).append("\r\n");
        }
        return sb.toString();
    }

    /** Saves the report; a byte order mark helps Excel recognise UTF-8 (for "m²" and "–"). */
    public static void write(String title, ReportTable table, Path file) throws ServiceException {
        try {
            Files.writeString(file, "﻿" + toCsv(title, table), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ServiceException("Could not save the file: " + e.getMessage(), e);
        }
    }

    private static String cell(Object value) {
        if (value == null) {
            return "";
        }
        String text;
        if (value instanceof Double d) {
            text = d == Math.rint(d) ? String.format(Locale.US, "%.0f", d) : String.format(Locale.US, "%.2f", d);
        } else {
            text = value.toString();
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            text = "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
