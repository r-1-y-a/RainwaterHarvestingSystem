package com.rainwater.service;

import com.rainwater.dao.ReportDao;
import com.rainwater.model.ReportTable;

import java.time.LocalDate;
import java.util.List;

/** Runs the reports and adds a one-line summary to each result. */
public class ReportService {

    public enum Type {
        BUILDING_COLLECTION("Building-wise collection", true),
        MONTHLY_COLLECTION("Monthly rainwater collection", true),
        CONSUMPTION("Water consumption", true),
        OVERFLOW("Overflow", true),
        TANK_UTILISATION("Tank utilisation (current)", false);

        private final String label;
        private final boolean usesDates;

        Type(String label, boolean usesDates) {
            this.label = label;
            this.usesDates = usesDates;
        }

        /** False for reports that always show the current state. */
        public boolean usesDates() {
            return usesDates;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ReportDao reports = new ReportDao();

    /** fromText and toText are optional (empty = no limit). */
    public ReportTable run(Type type, String fromText, String toText) throws ServiceException {
        LocalDate from = Validation.parseOptionalDate(fromText, "From date");
        LocalDate to = Validation.parseOptionalDate(toText, "To date");
        if (from != null && to != null && from.isAfter(to)) {
            throw new ServiceException("From date must not be after To date.");
        }
        String f = from == null ? null : from.toString();
        String t = to == null ? null : to.toString();

        return Db.run(c -> switch (type) {
            case BUILDING_COLLECTION -> {
                ReportTable r = reports.buildingCollection(c, f, t);
                yield r.withSummary(summary(r, "Total collected: " + total(r, 4) + " L  |  Overflow: "
                        + total(r, 5) + " L  |  Added to tanks: " + total(r, 6) + " L"));
            }
            case MONTHLY_COLLECTION -> {
                ReportTable r = reports.monthlyCollection(c, f, t);
                yield r.withSummary(summary(r, "Total collected: " + total(r, 3) + " L  |  Overflow: "
                        + total(r, 4) + " L  |  Rainfall: " + total(r, 2) + " mm"));
            }
            case CONSUMPTION -> {
                ReportTable r = reports.consumption(c, f, t);
                yield r.withSummary(summary(r, "Total water used: " + total(r, 3) + " L in "
                        + (int) sum(r, 2) + " withdrawals"));
            }
            case OVERFLOW -> {
                ReportTable r = reports.overflow(c, f, t);
                yield r.withSummary(summary(r, "Total overflow: " + total(r, 4) + " L in "
                        + r.rows().size() + " rainfall events"));
            }
            case TANK_UTILISATION -> {
                ReportTable r = reports.tankUtilisation(c);
                double capacity = sum(r, 2);
                double stored = sum(r, 3);
                double percent = capacity == 0 ? 0 : stored * 100.0 / capacity;
                yield r.withSummary(summary(r, "Total capacity: " + Validation.format(capacity) + " L  |  Stored: "
                        + Validation.format(stored) + " L  |  Overall utilisation: "
                        + String.format(java.util.Locale.US, "%.1f", percent) + " %"));
            }
        });
    }

    private String summary(ReportTable table, String text) {
        return table.rows().isEmpty() ? "No data for the selected period." : text;
    }

    private String total(ReportTable table, int column) {
        return Validation.format(sum(table, column));
    }

    private double sum(ReportTable table, int column) {
        double total = 0;
        List<Object[]> rows = table.rows();
        for (Object[] row : rows) {
            if (row[column] instanceof Number n) {
                total += n.doubleValue();
            }
        }
        return total;
    }
}
