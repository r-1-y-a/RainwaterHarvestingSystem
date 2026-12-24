package com.rainwater.model;

import java.util.List;

/** The result of a report: column names, the rows, and a one-line summary. */
public record ReportTable(String[] columns, List<Object[]> rows, String summary) {

    public ReportTable withSummary(String newSummary) {
        return new ReportTable(columns, rows, newSummary);
    }
}
