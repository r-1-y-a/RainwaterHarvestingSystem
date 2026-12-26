package com.rainwater.service;

import com.rainwater.dao.BuildingDao;
import com.rainwater.dao.PlanningDao;
import com.rainwater.model.Building;
import com.rainwater.model.Institution;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Smart Water Planning: demand-aware reserve analysis for every building and for the whole
 * institution. All results are calculated with simple, documented rules from the configured
 * demand, the tank records and the withdrawal history; there is no machine learning, weather
 * forecast or sensor input.
 *
 * This service only READS data. It never records, moves or changes any water: a suggested
 * transfer between buildings is only a message for a person to consider.
 *
 * Rules (see also the user guide):
 * - Required reserve  = daily requirement x reserve period
 * - Effective reserve = min(required reserve, active tank capacity)
 * - Reserve coverage  = stored water / daily requirement (days)
 * - Surplus           = max(0, stored - effective reserve)
 * - Deficit           = max(0, effective reserve - stored)
 * - Utilisation       = stored / active capacity x 100
 * Only ACTIVE tanks count as capacity and available storage.
 */
public class PlanningService {

    /** Below this share of the effective reserve, storage is "critically low". */
    public static final double LOW_STORAGE_SHARE = 0.25;
    /** A surplus of at least this share of the effective reserve counts as a real surplus. */
    public static final double SURPLUS_SHARE = 0.10;
    /** Historical estimate: the observation period covers at most this many days ... */
    public static final int HISTORY_DAYS = 30;
    /** ... must span at least this many days ... */
    public static final int HISTORY_MIN_DAYS = 14;
    /** ... and contain at least this many withdrawals. */
    public static final int HISTORY_MIN_WITHDRAWALS = 3;
    /** A historical average differing from the configured demand by more than this share is flagged. */
    public static final double REVIEW_DIFFERENCE = 0.30;

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    /** Where a building stands against its reserve target (one status per building). */
    public enum Status {
        NOT_CONFIGURED("Demand not configured"),
        NO_ACTIVE_STORAGE("No active storage"),
        LOW_STORAGE("Low storage"),
        BELOW_RESERVE("Below reserve"),
        RESERVE_ACHIEVED("Reserve achieved"),
        SURPLUS("Surplus available");

        private final String label;

        Status(String label) {
            this.label = label;
        }

        /** True for the statuses where the building does not have its reserve. */
        public boolean belowTarget() {
            return this == LOW_STORAGE || this == BELOW_RESERVE || this == NO_ACTIVE_STORAGE;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /**
     * Average daily consumption from the withdrawal records. Only a suggestion: it never replaces
     * the administrator's configured requirement. sufficient is false when there is not enough data,
     * and then litersPerDay is 0 and must not be shown as an average.
     */
    public record HistoricalDemand(boolean sufficient, double litersPerDay, int withdrawals, double withdrawnLiters,
                                   LocalDate from, LocalDate to, int days, String explanation) {

        static HistoricalDemand none(String explanation) {
            return new HistoricalDemand(false, 0, 0, 0, null, null, 0, explanation);
        }
    }

    /** The figures a building's analysis is calculated from (handy for tests: no database needed). */
    public record Inputs(double dailyDemandLiters, int reserveDays, int activeTanks, double activeCapacityLiters,
                         double activeStoredLiters, double inactiveStoredLiters, HistoricalDemand history) {
    }

    /** The result for one building. coverageDays and utilisationPercent are null when they cannot be calculated. */
    public record BuildingReserve(Building building, Inputs inputs, double requiredReserveLiters,
                                  double effectiveReserveLiters, boolean capacityInsufficient,
                                  double capacityShortfallLiters, Double coverageDays, double surplusLiters,
                                  double deficitLiters, Double utilisationPercent, Status status,
                                  List<String> recommendations) {

        public double storedLiters() {
            return inputs.activeStoredLiters();
        }

        public double capacityLiters() {
            return inputs.activeCapacityLiters();
        }

        /** The main recommended action (always present). */
        public String mainRecommendation() {
            return recommendations.get(0);
        }
    }

    /**
     * A POTENTIAL transfer from a building with surplus to one below its target. Both buildings
     * have a recorded sharing arrangement. Nothing is ever transferred by the application.
     */
    public record SharingOpportunity(String fromBuilding, String toBuilding, double suggestedLiters, String message) {
    }

    /** The institution-wide picture. */
    public record InstitutionPlan(Institution institution, List<BuildingReserve> buildings,
                                  double totalDailyDemandLiters, double totalRequiredReserveLiters,
                                  double totalEffectiveReserveLiters, double totalStoredLiters,
                                  double totalCapacityLiters, double totalSurplusLiters, double totalDeficitLiters,
                                  int belowReserve, int reserveMet, int withSurplus, int notConfigured,
                                  List<SharingOpportunity> opportunities, List<String> notes) {
    }

    private final BuildingDao buildingDao = new BuildingDao();
    private final PlanningDao planningDao = new PlanningDao();
    private final InstitutionService institutionService = new InstitutionService();

    // ------------------------------------------------------------------ public API

    /** Analyses every building of the institution and compares them. Read-only. */
    public InstitutionPlan analyseInstitution() throws ServiceException {
        Institution institution = institutionService.get();
        List<BuildingReserve> list = Db.run(c -> {
            Map<Integer, PlanningDao.TankTotals> tanks = planningDao.tankTotalsByBuilding(c);
            List<BuildingReserve> result = new ArrayList<>();
            for (Building b : buildingDao.findAll(c)) {
                PlanningDao.TankTotals t = tanks.getOrDefault(b.id(), PlanningDao.TankTotals.NONE);
                HistoricalDemand history = history(c, b.id(), t.earliestInstallDate());
                result.add(evaluate(b, new Inputs(b.dailyDemandLiters(), b.reserveDays(), t.activeTanks(),
                        t.activeCapacityLiters(), t.activeStoredLiters(), t.inactiveStoredLiters(), history)));
            }
            return result;
        });
        return compare(institution, list);
    }

    /** The analysis of one building. */
    public BuildingReserve analyseBuilding(int buildingId) throws ServiceException {
        for (BuildingReserve r : analyseInstitution().buildings()) {
            if (r.building().id() == buildingId) {
                return r;
            }
        }
        throw new ServiceException("This building no longer exists.");
    }

    /** The historical consumption estimate of one building. */
    public HistoricalDemand historicalDemand(int buildingId) throws ServiceException {
        return Db.run(c -> {
            PlanningDao.TankTotals t = planningDao.tankTotalsByBuilding(c)
                    .getOrDefault(buildingId, PlanningDao.TankTotals.NONE);
            return history(c, buildingId, t.earliestInstallDate());
        });
    }

    // ------------------------------------------------------------------ historical demand

    /**
     * Observation period: up to HISTORY_DAYS days ending on the building's newest rainfall or
     * withdrawal record (the last day for which data was entered), but not before its first
     * installation. Days after the last record are unknown, so they are not counted as zero use.
     */
    private HistoricalDemand history(java.sql.Connection c, int buildingId, LocalDate firstInstall)
            throws java.sql.SQLException {
        LocalDate end = planningDao.latestActivityDate(c, buildingId);
        if (end == null || firstInstall == null) {
            return HistoricalDemand.none("No rainfall or withdrawal records yet.");
        }
        LocalDate start = end.minusDays(HISTORY_DAYS - 1L);
        if (start.isBefore(firstInstall)) {
            start = firstInstall;
        }
        if (start.isAfter(end)) {
            start = end;
        }
        PlanningDao.Withdrawals w = planningDao.withdrawals(c, buildingId, start, end);
        return estimate(w.count(), w.liters(), start, end);
    }

    /** The averaging rule on its own (also used by the tests). */
    public static HistoricalDemand estimate(int withdrawals, double liters, LocalDate from, LocalDate to) {
        int days = (int) ChronoUnit.DAYS.between(from, to) + 1;
        String period = from.format(DAY) + " – " + to.format(DAY);
        if (withdrawals < HISTORY_MIN_WITHDRAWALS || days < HISTORY_MIN_DAYS) {
            return new HistoricalDemand(false, 0, withdrawals, liters, from, to, days,
                    "Not enough data: " + withdrawals + " withdrawal" + (withdrawals == 1 ? "" : "s") + " over "
                            + days + " day" + (days == 1 ? "" : "s") + " (" + period + "); at least "
                            + HISTORY_MIN_WITHDRAWALS + " withdrawals over " + HISTORY_MIN_DAYS
                            + " days are needed.");
        }
        double perDay = Validation.round2(liters / days);
        return new HistoricalDemand(true, perDay, withdrawals, liters, from, to, days,
                Validation.format(perDay) + " L/day from " + withdrawals + " withdrawals ("
                        + Validation.format(liters) + " L) over " + days + " days, " + period + ".");
    }

    // ------------------------------------------------------------------ building rules

    /** Calculates the reserve figures, status and recommendations of one building. */
    public static BuildingReserve evaluate(Building building, Inputs in) {
        double demand = in.dailyDemandLiters();
        double capacity = in.activeCapacityLiters();
        double stored = in.activeStoredLiters();
        double required = Validation.round2(demand * in.reserveDays());
        Double utilisation = capacity > 0 ? Math.round(stored * 1000.0 / capacity) / 10.0 : null;
        List<String> recs = new ArrayList<>();

        if (demand <= 0) {
            recs.add("Enter the building's daily water requirement to plan its reserve.");
            if (in.history() != null && in.history().sufficient()) {
                recs.add("Recorded withdrawals suggest about " + litres(in.history().litersPerDay())
                        + " per day; review it before using it as the requirement.");
            }
            addInactiveNote(in, recs);
            return new BuildingReserve(building, in, 0, 0, false, 0, null, 0, 0, utilisation,
                    Status.NOT_CONFIGURED, recs);
        }

        double coverage = Math.round(stored / demand * 100.0) / 100.0;
        String days = in.reserveDays() + "-day";

        if (capacity <= 0) {
            recs.add("No active tank: the " + days + " reserve of " + litres(required)
                    + " cannot be held. Register a tank or reactivate an existing one.");
            addInactiveNote(in, recs);
            addHistoryReview(in, recs);
            return new BuildingReserve(building, in, required, 0, true, required, coverage, 0, 0, null,
                    Status.NO_ACTIVE_STORAGE, recs);
        }

        double effective = Math.min(required, capacity);
        boolean capacityShort = required > capacity;
        double shortfall = Validation.round2(Math.max(0, required - capacity));
        double surplus = Validation.round2(Math.max(0, stored - effective));
        double deficit = Validation.round2(Math.max(0, effective - stored));

        Status status;
        if (stored < LOW_STORAGE_SHARE * effective) {
            status = Status.LOW_STORAGE;
            recs.add("Critically low: water for only " + days(coverage) + " against a " + days
                    + " target, " + litres(deficit) + " short. Conserve stored water now and review the "
                    + "building's water use and harvesting capacity (roof area and tanks).");
        } else if (deficit > 0) {
            status = Status.BELOW_RESERVE;
            recs.add("Below the " + days + " reserve by " + litres(deficit) + "; current water lasts "
                    + days(coverage) + ". Conserve stored water until the reserve is rebuilt.");
        } else if (surplus >= SURPLUS_SHARE * effective) {
            status = Status.SURPLUS;
            recs.add(litres(surplus) + " above the reserve target (" + days(coverage) + " of water). Keep the "
                    + "surplus in storage for future demand; it is potentially available for an authorised "
                    + "alternative use or for sharing.");
        } else {
            status = Status.RESERVE_ACHIEVED;
            recs.add(capacityShort
                    ? "The tanks are full (" + days(coverage) + " of water), which is the most the installed "
                      + "capacity can hold. Maintain this level."
                    : "Reserve achieved (" + days(coverage) + " of water). Maintain the current reserve.");
        }
        if (capacityShort) {
            recs.add("The " + days + " reserve (" + litres(required) + ") exceeds the active tank capacity ("
                    + litres(capacity) + ") by " + litres(shortfall)
                    + ". Review the tank capacity or the reserve period.");
        }
        addInactiveNote(in, recs);
        addHistoryReview(in, recs);
        return new BuildingReserve(building, in, required, effective, capacityShort, shortfall, coverage, surplus,
                deficit, utilisation, status, recs);
    }

    private static void addInactiveNote(Inputs in, List<String> recs) {
        if (in.inactiveStoredLiters() > 0) {
            recs.add(litres(in.inactiveStoredLiters()) + " held in inactive tanks is not counted as available.");
        }
    }

    private static void addHistoryReview(Inputs in, List<String> recs) {
        HistoricalDemand h = in.history();
        if (h != null && h.sufficient()) {
            double difference = Math.abs(h.litersPerDay() - in.dailyDemandLiters()) / in.dailyDemandLiters();
            if (difference > REVIEW_DIFFERENCE) {
                recs.add("Recorded withdrawals average " + litres(h.litersPerDay()) + " per day, "
                        + Math.round(difference * 100) + " % different from the configured "
                        + litres(in.dailyDemandLiters()) + ". Review the configured requirement.");
            }
        }
    }

    // ------------------------------------------------------------------ institution rules

    /** Totals, counts and potential sharing opportunities across the buildings. */
    public static InstitutionPlan compare(Institution institution, List<BuildingReserve> list) {
        double demand = 0, required = 0, effective = 0, stored = 0, capacity = 0, surplus = 0, deficit = 0;
        int below = 0, met = 0, withSurplus = 0, notConfigured = 0;
        for (BuildingReserve r : list) {
            demand += r.inputs().dailyDemandLiters();
            required += r.requiredReserveLiters();
            effective += r.effectiveReserveLiters();
            stored += r.storedLiters();
            capacity += r.capacityLiters();
            surplus += r.surplusLiters();
            deficit += r.deficitLiters();
            switch (r.status()) {
                case NOT_CONFIGURED -> notConfigured++;
                case SURPLUS -> withSurplus++;
                case RESERVE_ACHIEVED -> met++;
                default -> below++;
            }
        }

        List<BuildingReserve> donors = new ArrayList<>(list.stream()
                .filter(r -> r.status() == Status.SURPLUS)
                .sorted(Comparator.comparingDouble(BuildingReserve::surplusLiters).reversed()).toList());
        List<BuildingReserve> receivers = list.stream()
                .filter(r -> r.status().belowTarget() && r.deficitLiters() > 0)
                .sorted(Comparator.comparingDouble(BuildingReserve::deficitLiters).reversed()).toList();

        double[] left = donors.stream().mapToDouble(BuildingReserve::surplusLiters).toArray();
        List<SharingOpportunity> opportunities = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        for (BuildingReserve to : receivers) {
            double need = to.deficitLiters();
            List<String> blocked = new ArrayList<>();
            for (int d = 0; d < donors.size() && need > 0.005; d++) {
                BuildingReserve from = donors.get(d);
                if (left[d] <= 0.005) {
                    continue;
                }
                if (!from.building().sharingAvailable() || !to.building().sharingAvailable()) {
                    blocked.add(from.building().name());
                    continue;
                }
                double amount = Validation.round2(Math.min(left[d], need));
                left[d] -= amount;
                need -= amount;
                opportunities.add(new SharingOpportunity(from.building().name(), to.building().name(), amount,
                        from.building().name() + " has " + litres(from.surplusLiters())
                                + " above its reserve target, while " + to.building().name() + " is "
                                + litres(to.deficitLiters()) + " below its target. Consider an authorised transfer "
                                + "of up to " + litres(amount) + " if suitable physical infrastructure and "
                                + "arrangements are available. This is a potential opportunity that needs human "
                                + "approval; the application does not move any water."));
            }
            if (!blocked.isEmpty()) {
                String missing = !to.building().sharingAvailable() ? to.building().name()
                        : String.join(", ", blocked);
                notes.add(to.building().name() + " is below its target and " + String.join(", ", blocked)
                        + (blocked.size() == 1 ? " has" : " have") + " surplus water, but no sharing arrangement "
                        + "is recorded for " + missing + ", so no transfer is suggested.");
            }
        }
        if (donors.isEmpty() && !receivers.isEmpty()) {
            notes.add("No building has a surplus above its reserve target, so no water-sharing opportunity exists.");
        }
        return new InstitutionPlan(institution, list, Validation.round2(demand), Validation.round2(required),
                Validation.round2(effective), Validation.round2(stored), Validation.round2(capacity),
                Validation.round2(surplus), Validation.round2(deficit), below, met, withSurplus, notConfigured,
                opportunities, notes);
    }

    // ------------------------------------------------------------------ formatting

    static String litres(double value) {
        return Validation.format(value) + " L";
    }

    /** 2.5 becomes "2.5 days", 1 becomes "1 day". */
    public static String days(double value) {
        String number = value == Math.rint(value) ? String.format(Locale.US, "%.0f", value)
                : String.format(Locale.US, "%.1f", value);
        return number + (number.equals("1") ? " day" : " days");
    }
}
