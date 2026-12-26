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
        TANK_UTILISATION("Tank utilisation (current)", false),
        RESERVE_OPTIMISATION("Building-wise Water Reserve & Optimisation", false);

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

        /** True for reports that can be limited to one building. */
        public boolean usesBuilding() {
            return this == RESERVE_OPTIMISATION;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ReportDao reports = new ReportDao();
    private final PlanningService planning = new PlanningService();

    /** fromText and toText are optional (empty = no limit). */
    public ReportTable run(Type type, String fromText, String toText) throws ServiceException {
        return run(type, fromText, toText, null);
    }

    /**
     * Like run(type, from, to); buildingId (may be null = all buildings) limits the reports that
     * support a building filter.
     */
    public ReportTable run(Type type, String fromText, String toText, Integer buildingId) throws ServiceException {
        if (type == Type.RESERVE_OPTIMISATION) {
            return reserveReport(buildingId);
        }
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
            case RESERVE_OPTIMISATION -> throw new IllegalStateException("handled by reserveReport()");
        });
    }

    /** Columns of the Building-wise Water Reserve & Optimisation report. */
    public static final String[] RESERVE_COLUMNS = {"Building", "Use", "Daily requirement (manual, L)",
            "Historical demand (estimated, L/day)", "Reserve period (days)", "Required reserve (L)",
            "Current storage (L)", "Reserve coverage", "Surplus (L)", "Deficit (L)", "Tank capacity (L)",
            "Tank utilisation", "Status", "Recommendation"};

    private ReportTable reserveReport(Integer buildingId) throws ServiceException {
        PlanningService.InstitutionPlan plan = planning.analyseInstitution();
        List<PlanningService.BuildingReserve> selected = plan.buildings().stream()
                .filter(r -> buildingId == null || r.building().id() == buildingId).toList();
        List<Object[]> rows = new java.util.ArrayList<>();
        for (PlanningService.BuildingReserve r : selected) {
            PlanningService.HistoricalDemand h = r.inputs().history();
            boolean configured = r.status() != PlanningService.Status.NOT_CONFIGURED;
            rows.add(new Object[]{
                    r.building().name(),
                    r.building().demandContext(),
                    configured ? (Object) r.inputs().dailyDemandLiters() : "Not configured",
                    h != null && h.sufficient() ? (Object) h.litersPerDay() : "Insufficient data",
                    r.inputs().reserveDays(),
                    r.requiredReserveLiters(),
                    r.storedLiters(),
                    r.coverageDays() == null ? "Demand not configured" : PlanningService.days(r.coverageDays()),
                    r.surplusLiters(),
                    r.deficitLiters(),
                    r.capacityLiters(),
                    r.utilisationPercent() == null ? "No active tank"
                            : String.format(java.util.Locale.US, "%.1f %%", r.utilisationPercent()),
                    r.status().toString() + (r.capacityInsufficient()
                            && r.status() != PlanningService.Status.NO_ACTIVE_STORAGE ? " (capacity short)" : ""),
                    String.join(" ", r.recommendations())});
        }
        ReportTable table = new ReportTable(RESERVE_COLUMNS, rows, "");
        if (rows.isEmpty()) {
            return table.withSummary("No buildings registered yet.");
        }
        PlanningService.InstitutionPlan part = PlanningService.compare(plan.institution(), selected);
        String scope = buildingId == null ? plan.institution().name() + ": " + selected.size() + " building"
                + (selected.size() == 1 ? "" : "s") : selected.get(0).building().name();
        return table.withSummary(scope + "  |  Daily demand: " + Validation.format(part.totalDailyDemandLiters())
                + " L/day  |  Required reserve: " + Validation.format(part.totalRequiredReserveLiters())
                + " L  |  Stored: " + Validation.format(part.totalStoredLiters())
                + " L  |  Surplus: " + Validation.format(part.totalSurplusLiters())
                + " L  |  Deficit: " + Validation.format(part.totalDeficitLiters())
                + " L  |  Below reserve: " + part.belowReserve() + ", reserve met: " + part.reserveMet()
                + ", surplus: " + part.withSurplus()
                + (part.notConfigured() > 0 ? ", not configured: " + part.notConfigured() : ""));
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
