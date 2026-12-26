package com.rainwater;

import com.rainwater.model.Building;
import com.rainwater.model.Installation;
import com.rainwater.model.Institution;
import com.rainwater.model.ReportTable;
import com.rainwater.service.*;
import com.rainwater.service.PlanningService.BuildingReserve;
import com.rainwater.service.PlanningService.HistoricalDemand;
import com.rainwater.service.PlanningService.InstitutionPlan;
import com.rainwater.service.PlanningService.Status;
import com.rainwater.util.DatabaseConnection;
import com.rainwater.util.DatabaseInitializer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

/**
 * Tests for the institution profile, building demand and Smart Water Planning (reserves,
 * surplus/deficit, recommendations, sharing opportunities, the reserve report and CSV export).
 * Like the other tests, run it from an EMPTY temporary folder (it writes data/rainwater.db there).
 *
 *   fresh     all planning rules on a new database
 *   migrate   upgrade of a database made by the previous version (before institutions and demand)
 *   demo      the first-run demonstration data (RNSIT) and what planning makes of it
 *   phase1 <fixture>              upgrade of a genuine Phase 1 database (test/fixtures/phase1-database.sql)
 *   migrate-fail <fixture>        a failure injected at every upgrade step leaves the Phase 1 database unchanged
 *   migrate-crash <fixture>       kills the program in the middle of the upgrade (run migrate-after-crash next)
 *   migrate-after-crash <fixture> the killed upgrade left the database unchanged; the next start upgrades it
 */
public class PlanningTests {

    interface Action { void run() throws Exception; }

    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else { failed++; System.out.println("FAIL  " + name); }
    }

    static void near(String name, double actual, double expected) {
        check(name + " (expected " + expected + ", got " + actual + ")", Math.abs(actual - expected) < 0.005);
    }

    static void rejects(String name, String messagePart, Action action) {
        try {
            action.run();
            check(name + " [should have been rejected]", false);
        } catch (ServiceException e) {
            check(name + " -> \"" + e.getMessage() + "\"", e.getMessage().toLowerCase().contains(messagePart.toLowerCase()));
        } catch (Exception e) {
            check(name + " [wrong exception " + e + "]", false);
        }
    }

    public static void main(String[] args) throws Exception {
        switch (args.length > 0 ? args[0] : "fresh") {
            case "fresh" -> fresh();
            case "migrate" -> migrate();
            case "demo" -> demo();
            case "phase1" -> phase1(Path.of(args[1]));
            case "migrate-fail" -> migrateFail(Path.of(args[1]));
            case "migrate-crash" -> migrateCrash(Path.of(args[1]));
            case "migrate-after-crash" -> migrateAfterCrash(Path.of(args[1]));
            default -> throw new IllegalArgumentException(args[0]);
        }
        System.out.println("\n" + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    static final LocalDate today = LocalDate.now();
    static final BuildingService buildings = new BuildingService();
    static final InstallationService installs = new InstallationService();
    static final RainfallService rain = new RainfallService();
    static final WaterUsageService usage = new WaterUsageService();
    static final StorageService storage = new StorageService();
    static final InstitutionService institution = new InstitutionService();
    static final PlanningService planning = new PlanningService();
    static final ReportService reports = new ReportService();

    static String day(int daysAgo) {
        return today.minusDays(daysAgo).toString();
    }

    static Building building(String name) throws ServiceException {
        return buildings.getAll().stream().filter(b -> b.name().equals(name)).findFirst().orElseThrow();
    }

    /** Adds a tank to the building and returns its id. */
    static int tank(Building b, String capacity, String status) throws ServiceException {
        installs.add(b.id(), capacity, "1", day(90), status);
        return installs.getAll().stream().filter(i -> i.buildingId() == b.id()).mapToInt(Installation::id).max().orElseThrow();
    }

    static BuildingReserve reserve(InstitutionPlan plan, String name) {
        return plan.buildings().stream().filter(r -> r.building().name().equals(name)).findFirst().orElseThrow();
    }

    /** Everything that a transfer would change: row counts and the current level of every tank. */
    static String waterState() throws Exception {
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement()) {
            StringBuilder sb = new StringBuilder();
            for (String t : new String[]{"building", "installation", "rainfall_record", "storage_record", "water_record"}) {
                try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM " + t)) { sb.append(rs.getInt(1)).append(' '); }
            }
            try (ResultSet rs = s.executeQuery("SELECT installation_id, stored_liters FROM storage_record s WHERE id = "
                    + "(SELECT MAX(id) FROM storage_record WHERE installation_id = s.installation_id) ORDER BY installation_id")) {
                while (rs.next()) { sb.append(rs.getInt(1)).append('=').append(rs.getDouble(2)).append(' '); }
            }
            return sb.toString();
        }
    }

    // =================================================================== fresh

    static void fresh() throws Exception {
        DatabaseInitializer.initialize();
        DatabaseInitializer.initialize(); // twice: harmless

        System.out.println("--- Institution profile ---");
        check("new database has the placeholder institution", institution.get().name().equals("My Institution")
                && institution.isPlaceholder());
        rejects("institution name required", "required", () -> institution.update(" ", "x", "", "", ""));
        rejects("institution e-mail checked", "valid address", () -> institution.update("Green College", "", "", "not-an-email", ""));
        rejects("institution phone checked", "digits", () -> institution.update("Green College", "", "", "", "call me"));
        rejects("institution name too long", "at most 120", () -> institution.update("x".repeat(121), "", "", "", ""));
        institution.update("Green Valley College", "Hill Road, Mysuru", "Estate Office", "estate@gvc.edu", "+91 80 1234 5678");
        Institution saved = institution.get();
        check("institution profile saved", saved.name().equals("Green Valley College") && saved.location().equals("Hill Road, Mysuru")
                && saved.contactEmail().equals("estate@gvc.edu") && saved.contactPhone().equals("+91 80 1234 5678"));
        check("no longer the placeholder", !institution.isPlaceholder());
        institution.update("Green Valley School", "", "", "", "");
        check("institution profile can be changed again (optional fields cleared)",
                institution.get().name().equals("Green Valley School") && institution.get().contactPerson().isEmpty());
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement()) {
            try {
                s.execute("INSERT INTO institution (id, name) VALUES (2, 'Second')");
                check("a second institution is rejected (one per database)", false);
            } catch (java.sql.SQLException e) {
                check("a second institution is rejected (one per database)", true);
            }
        }

        System.out.println("--- Building demand ---");
        buildings.add("Plain Hall", "", "100"); // the old way: no demand
        Building plain = building("Plain Hall");
        check("building without demand: 0 L/day (not configured), 7-day default reserve",
                plain.dailyDemandLiters() == 0 && !plain.hasDemand() && plain.reserveDays() == 7 && !plain.sharingAvailable());
        buildings.add("Hostel A", "", "100", "1500.5", "10", "Hostel / residential", true);
        Building hostel = building("Hostel A");
        check("manual daily requirement, reserve period, use and sharing saved", hostel.dailyDemandLiters() == 1500.5
                && hostel.reserveDays() == 10 && hostel.demandContext().equals("Hostel / residential") && hostel.sharingAvailable());
        buildings.update(hostel.id(), "Hostel A", "New address", "120");
        Building kept = building("Hostel A");
        check("editing name/address/roof keeps the demand settings", kept.dailyDemandLiters() == 1500.5
                && kept.reserveDays() == 10 && kept.sharingAvailable() && kept.address().equals("New address"));
        buildings.update(hostel.id(), "Hostel A", "", "120", "1200", "14", "Hostel", false);
        Building changed = building("Hostel A");
        check("daily requirement and reserve period changed", changed.dailyDemandLiters() == 1200
                && changed.reserveDays() == 14 && !changed.sharingAvailable());
        buildings.update(hostel.id(), "Hostel A", "", "120", "0", "", "Hostel", false);
        check("zero demand allowed (= not configured); empty reserve period means 7 days",
                !building("Hostel A").hasDemand() && building("Hostel A").reserveDays() == 7);
        rejects("negative daily requirement", "cannot be negative", () -> buildings.add("B1", "", "10", "-5", "7", "", false));
        rejects("text daily requirement", "must be a number", () -> buildings.add("B1", "", "10", "lots", "7", "", false));
        rejects("absurd daily requirement", "not be more than", () -> buildings.add("B1", "", "10", "99999999", "7", "", false));
        rejects("reserve period 0", "between 1 and 365", () -> buildings.add("B1", "", "10", "100", "0", "", false));
        rejects("reserve period 366", "between 1 and 365", () -> buildings.add("B1", "", "10", "100", "366", "", false));
        rejects("reserve period negative", "between 1 and 365", () -> buildings.add("B1", "", "10", "100", "-3", "", false));
        rejects("reserve period with decimals", "whole number", () -> buildings.add("B1", "", "10", "100", "2.5", "", false));
        rejects("reserve period text", "whole number", () -> buildings.add("B1", "", "10", "100", "week", "", false));
        check("rejected buildings were not saved", buildings.getAll().stream().noneMatch(b -> b.name().equals("B1")));
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM building WHERE institution_id IS NULL OR institution_id <> 1")) {
            check("every building belongs to the institution", rs.getInt(1) == 0);
        }
        buildings.delete(plain.id());
        buildings.delete(hostel.id());

        System.out.println("--- Reserve calculations (real tanks and records) ---");
        // every roof is 100 m2 and every runoff coefficient 1, so 1 mm of rain = 100 L
        buildings.add("Below", "", "100", "1000", "7", "Academic", true);          // reserve 7,000
        buildings.add("Exact", "", "100", "500", "4", "Library", true);            // reserve 2,000
        buildings.add("Surplus", "", "100", "200", "5", "Hostel", true);           // reserve 1,000
        buildings.add("Capacity", "", "100", "1000", "10", "Laboratory", true);    // reserve 10,000 > 6,000 tank
        buildings.add("Empty", "", "100", "300", "7", "Administrative", false);    // reserve 2,100, no water
        buildings.add("Multi", "", "100", "1000", "5", "Academic", true);          // reserve 5,000, two tanks
        buildings.add("NoDemand", "", "100");                                     // not configured, no tank
        rain.record(tank(building("Below"), "10000", "ACTIVE"), day(30), "40");    // 4,000
        rain.record(tank(building("Exact"), "5000", "ACTIVE"), day(30), "20");     // 2,000
        rain.record(tank(building("Surplus"), "5000", "ACTIVE"), day(30), "45");   // 4,500
        rain.record(tank(building("Capacity"), "6000", "ACTIVE"), day(30), "80");  // 8,000 -> 6,000 + overflow
        tank(building("Empty"), "3000", "ACTIVE");
        int multiA = tank(building("Multi"), "4000", "ACTIVE");
        int multiB = tank(building("Multi"), "3000", "ACTIVE");
        int multiC = tank(building("Multi"), "2000", "ACTIVE");
        rain.record(multiA, day(30), "30");                                       // 3,000
        rain.record(multiB, day(30), "26");                                       // 2,600
        rain.record(multiC, day(30), "15");                                       // 1,500, then switched off
        installs.update(multiC, building("Multi").id(), "2000", "1", day(90), "INACTIVE");

        String before = waterState();
        InstitutionPlan plan = planning.analyseInstitution();
        check("analysis covers all 7 buildings", plan.buildings().size() == 7);

        BuildingReserve below = reserve(plan, "Below");
        check("below reserve: status", below.status() == Status.BELOW_RESERVE);
        near("below reserve: required reserve = 1,000 x 7", below.requiredReserveLiters(), 7000);
        near("below reserve: current storage", below.storedLiters(), 4000);
        near("below reserve: coverage = 4,000 / 1,000 days", below.coverageDays(), 4);
        near("below reserve: deficit", below.deficitLiters(), 3000);
        near("below reserve: no surplus", below.surplusLiters(), 0);
        near("below reserve: utilisation", below.utilisationPercent(), 40);
        check("below reserve: recommends conserving", below.mainRecommendation().contains("Conserve"));

        BuildingReserve exact = reserve(plan, "Exact");
        check("reserve exactly achieved: status", exact.status() == Status.RESERVE_ACHIEVED);
        near("exact: surplus 0", exact.surplusLiters(), 0);
        near("exact: deficit 0", exact.deficitLiters(), 0);
        near("exact: coverage 4 days", exact.coverageDays(), 4);
        check("exact: recommends maintaining", exact.mainRecommendation().startsWith("Reserve achieved"));

        BuildingReserve surplus = reserve(plan, "Surplus");
        check("surplus: status", surplus.status() == Status.SURPLUS);
        near("surplus: 4,500 - 1,000", surplus.surplusLiters(), 3500);
        near("surplus: coverage 22.5 days", surplus.coverageDays(), 22.5);
        check("surplus: suggests keeping it / authorised alternative use",
                surplus.mainRecommendation().contains("Keep the surplus") && surplus.mainRecommendation().contains("authorised"));

        BuildingReserve cap = reserve(plan, "Capacity");
        check("capacity short: flagged", cap.capacityInsufficient());
        near("capacity short: effective reserve = tank capacity", cap.effectiveReserveLiters(), 6000);
        near("capacity short: required reserve stays 10,000", cap.requiredReserveLiters(), 10000);
        near("capacity short: shortfall", cap.capacityShortfallLiters(), 4000);
        near("full tank: utilisation 100 %", cap.utilisationPercent(), 100);
        check("full tank at capacity: reserve achieved (the most it can hold)", cap.status() == Status.RESERVE_ACHIEVED
                && cap.mainRecommendation().contains("tanks are full"));
        check("capacity short: recommends reviewing capacity or reserve period",
                cap.recommendations().stream().anyMatch(t -> t.contains("Review the tank capacity or the reserve period")));

        BuildingReserve empty = reserve(plan, "Empty");
        check("empty tank: low storage", empty.status() == Status.LOW_STORAGE);
        near("empty tank: coverage 0 days", empty.coverageDays(), 0);
        near("empty tank: deficit = whole reserve", empty.deficitLiters(), 2100);
        near("empty tank: utilisation 0 %", empty.utilisationPercent(), 0);
        check("low storage: recommends reviewing usage and harvesting capacity",
                empty.mainRecommendation().contains("Critically low") && empty.mainRecommendation().contains("harvesting capacity"));

        BuildingReserve multi = reserve(plan, "Multi");
        near("multiple active tanks: storage added up (inactive tank excluded)", multi.storedLiters(), 5600);
        near("multiple active tanks: capacity added up (inactive tank excluded)", multi.capacityLiters(), 7000);
        check("multiple tanks: 2 active tanks counted", multi.inputs().activeTanks() == 2);
        near("inactive tank's water reported separately", multi.inputs().inactiveStoredLiters(), 1500);
        check("inactive water mentioned, not counted", multi.recommendations().stream().anyMatch(t -> t.contains("inactive tanks is not counted")));
        check("multi: surplus of 600 (>= 10 % of 5,000) counts as surplus", multi.status() == Status.SURPLUS
                && Math.abs(multi.surplusLiters() - 600) < 0.005);

        BuildingReserve none = reserve(plan, "NoDemand");
        check("demand not configured: status and no coverage", none.status() == Status.NOT_CONFIGURED && none.coverageDays() == null);
        check("not configured: asks for the daily requirement", none.mainRecommendation().contains("daily water requirement"));
        check("no tank: utilisation not calculated (no division by zero)", none.utilisationPercent() == null);

        for (BuildingReserve r : plan.buildings()) {
            boolean conserve = r.recommendations().stream().anyMatch(t -> t.contains("Conserve"));
            boolean relaxed = r.recommendations().stream().anyMatch(t -> t.contains("Maintain") || t.contains("Keep the surplus"));
            check("no contradictory advice for " + r.building().name(), !(conserve && relaxed));
        }

        System.out.println("--- Institution-wide analysis ---");
        near("total daily demand", plan.totalDailyDemandLiters(), 4000);
        near("total required reserve", plan.totalRequiredReserveLiters(), 27100);
        near("total effective reserve", plan.totalEffectiveReserveLiters(), 23100);
        near("total stored (active tanks)", plan.totalStoredLiters(), 22100);
        near("total surplus", plan.totalSurplusLiters(), 4100);
        near("total deficit", plan.totalDeficitLiters(), 5100);
        check("counts: 2 below, 2 met, 2 surplus, 1 not configured", plan.belowReserve() == 2 && plan.reserveMet() == 2
                && plan.withSurplus() == 2 && plan.notConfigured() == 1);
        check("one sharing opportunity", plan.opportunities().size() == 1);
        PlanningService.SharingOpportunity o = plan.opportunities().get(0);
        check("opportunity: Surplus -> Below, up to 3,000 L (the deficit)", o.fromBuilding().equals("Surplus")
                && o.toBuilding().equals("Below") && Math.abs(o.suggestedLiters() - 3000) < 0.005);
        check("opportunity is worded as needing human approval", o.message().contains("authorised transfer")
                && o.message().contains("human approval") && o.message().contains("does not move any water"));
        check("no transfer suggested for a building without a sharing arrangement",
                plan.opportunities().stream().noneMatch(x -> x.toBuilding().equals("Empty")));
        check("...and a note explains why", plan.notes().stream().anyMatch(n -> n.startsWith("Empty is below its target")
                && n.contains("no sharing arrangement is recorded for Empty")));
        check("analysis did not change any water record or tank level", waterState().equals(before));

        System.out.println("--- Pure rules (no database) ---");
        Building x = new Building(0, "X", "", 100, 1000, 7, "", false);
        BuildingReserve low = PlanningService.evaluate(x, new PlanningService.Inputs(1000, 7, 1, 10000, 1749, 0, null));
        check("just under 25 % of the reserve: low storage", low.status() == Status.LOW_STORAGE);
        BuildingReserve notLow = PlanningService.evaluate(x, new PlanningService.Inputs(1000, 7, 1, 10000, 1750, 0, null));
        check("exactly 25 %: below reserve, not low", notLow.status() == Status.BELOW_RESERVE);
        BuildingReserve small = PlanningService.evaluate(x, new PlanningService.Inputs(1000, 7, 1, 10000, 7699, 0, null));
        check("surplus under 10 % of the reserve: reserve achieved", small.status() == Status.RESERVE_ACHIEVED
                && Math.abs(small.surplusLiters() - 699) < 0.005);
        BuildingReserve noTank = PlanningService.evaluate(x, new PlanningService.Inputs(1000, 7, 0, 0, 0, 0, null));
        check("demand but no active tank: no active storage", noTank.status() == Status.NO_ACTIVE_STORAGE
                && noTank.capacityInsufficient() && noTank.utilisationPercent() == null
                && noTank.mainRecommendation().contains("Register a tank"));
        HistoricalDemand h = PlanningService.estimate(3, 9000, today.minusDays(29), today);
        BuildingReserve review = PlanningService.evaluate(x, new PlanningService.Inputs(1000, 7, 1, 10000, 8000, 0, h));
        check("recorded use 300 L/day vs configured 1,000: review suggested", review.recommendations().stream()
                .anyMatch(t -> t.contains("Review the configured requirement")));
        HistoricalDemand close = PlanningService.estimate(3, 27000, today.minusDays(29), today);
        BuildingReserve fine = PlanningService.evaluate(x, new PlanningService.Inputs(1000, 7, 1, 10000, 8000, 0, close));
        check("recorded use 900 L/day (10 % off): no review", fine.recommendations().stream()
                .noneMatch(t -> t.contains("Review the configured requirement")));
        check("configured demand is never replaced by the estimate", review.inputs().dailyDemandLiters() == 1000);

        System.out.println("--- Historical demand estimate ---");
        HistoricalDemand ok = PlanningService.estimate(3, 4200, today.minusDays(13), today);
        check("3 withdrawals over 14 days: sufficient", ok.sufficient() && ok.days() == 14);
        near("average = 4,200 / 14", ok.litersPerDay(), 300);
        HistoricalDemand fewDays = PlanningService.estimate(5, 1000, today.minusDays(9), today);
        check("only 10 days observed: not enough data, no average", !fewDays.sufficient() && fewDays.litersPerDay() == 0
                && fewDays.explanation().startsWith("Not enough data"));
        HistoricalDemand fewRecords = PlanningService.estimate(2, 6000, today.minusDays(29), today);
        check("only 2 withdrawals: not enough data", !fewRecords.sufficient() && fewRecords.litersPerDay() == 0);

        buildings.add("History", "", "100", "500", "7", "Canteen", false);
        Building hist = building("History");
        installs.add(hist.id(), "50000", "1", day(60), "ACTIVE");
        int histTank = installs.getAll().stream().filter(i -> i.buildingId() == hist.id()).findFirst().orElseThrow().id();
        check("no records yet: no estimate", !planning.historicalDemand(hist.id()).sufficient()
                && planning.historicalDemand(hist.id()).explanation().contains("No rainfall or withdrawal"));
        rain.record(histTank, day(50), "400");                     // 40,000 L
        usage.withdraw(histTank, day(40), "5000", "Cooking");      // older than the 30-day window
        usage.withdraw(histTank, day(25), "3000", "Cooking");
        check("1 withdrawal in the window: not enough data", !planning.historicalDemand(hist.id()).sufficient());
        usage.withdraw(histTank, day(15), "3000", "Cleaning");
        usage.withdraw(histTank, day(5), "3000", "Cooking");
        HistoricalDemand est = planning.historicalDemand(hist.id());
        check("window = 30 days ending at the latest record", est.sufficient() && est.days() == 30
                && est.to().equals(today.minusDays(5)) && est.from().equals(today.minusDays(34)));
        check("withdrawal before the window is not counted (3 counted)", est.withdrawals() == 3);
        near("estimated daily use = 9,000 / 30", est.litersPerDay(), 300);
        check("estimate does not change the configured requirement", building("History").dailyDemandLiters() == 500);
        buildings.delete(hist.id());

        System.out.println("--- Reserve report and CSV export ---");
        ReportTable all = reports.run(ReportService.Type.RESERVE_OPTIMISATION, "", "");
        check("report lists all 7 buildings", all.rows().size() == 7);
        check("report has the 14 agreed columns", all.columns().length == 14 && all.columns()[3].startsWith("Historical demand"));
        Object[] row = all.rows().stream().filter(r -> r[0].equals("Below")).findFirst().orElseThrow();
        check("report row: daily requirement, history, reserve days",
                row[2].equals(1000.0) && row[3].equals("Insufficient data") && row[4].equals(7));
        check("report row: required reserve, storage, coverage",
                row[5].equals(7000.0) && row[6].equals(4000.0) && row[7].equals("4 days"));
        check("report row: surplus, deficit, capacity, utilisation, status",
                row[8].equals(0.0) && row[9].equals(3000.0) && row[10].equals(10000.0) && row[11].equals("40.0 %")
                        && row[12].equals("Below reserve"));
        Object[] capRow = all.rows().stream().filter(r -> r[0].equals("Capacity")).findFirst().orElseThrow();
        check("report marks insufficient capacity", capRow[12].toString().contains("capacity short"));
        Object[] noneRow = all.rows().stream().filter(r -> r[0].equals("NoDemand")).findFirst().orElseThrow();
        check("report: not configured shown in words", noneRow[2].equals("Not configured") && noneRow[7].equals("Demand not configured")
                && noneRow[11].equals("No active tank"));
        check("report summary: institutional totals", all.summary().startsWith("Green Valley School: 7 buildings")
                && all.summary().contains("Required reserve: 27,100.00 L") && all.summary().contains("Stored: 22,100.00 L")
                && all.summary().contains("Surplus: 4,100.00 L") && all.summary().contains("Deficit: 5,100.00 L")
                && all.summary().contains("Below reserve: 2, reserve met: 2, surplus: 2, not configured: 1"));
        ReportTable one = reports.run(ReportService.Type.RESERVE_OPTIMISATION, "", "", building("Surplus").id());
        check("building filter: one row", one.rows().size() == 1 && one.rows().get(0)[0].equals("Surplus"));
        check("building filter: summary for that building", one.summary().startsWith("Surplus  |")
                && one.summary().contains("Surplus: 3,500.00 L"));
        check("report did not change any water record", waterState().equals(before));

        String csv = ReportExporter.toCsv("Reserve report", all);
        String[] lines = csv.split("\r\n");
        check("CSV: title, header, 7 rows, blank line, summary", lines.length == 11 && lines[0].equals("Reserve report")
                && lines[9].isEmpty() && lines[10].startsWith("\"Summary:"));
        check("CSV: header cell with a comma is quoted", lines[1].contains("\"Daily requirement (manual, L)\""));
        String belowLine = java.util.Arrays.stream(lines).filter(l -> l.startsWith("Below,")).findFirst().orElse("");
        check("CSV: numbers without separators", belowLine.startsWith("Below,Academic,1000,Insufficient data,7,7000,4000,4 days,0,3000,10000,40.0 %,Below reserve,\""));
        Path file = Path.of("reserve-report.csv");
        ReportExporter.write("Reserve report", all, file);
        String back = Files.readString(file, StandardCharsets.UTF_8);
        check("CSV file written (UTF-8 with byte order mark) and readable", back.startsWith("﻿") && back.substring(1).equals(csv));
        rejects("CSV into a missing folder gives a clear error", "Could not save",
                () -> ReportExporter.write("x", all, Path.of("no-such-folder", "x.csv")));
    }

    // =================================================================== migrate

    /** The schema written by the previous version (Phase 2), before institutions and demand existed. */
    static final String[] PREVIOUS_SCHEMA = {
            "CREATE TABLE building (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE, address TEXT, "
                    + "roof_area_sqm REAL NOT NULL CHECK (roof_area_sqm > 0))",
            "CREATE TABLE installation (id INTEGER PRIMARY KEY AUTOINCREMENT, building_id INTEGER NOT NULL, "
                    + "tank_capacity_liters REAL NOT NULL CHECK (tank_capacity_liters > 0), runoff_coefficient REAL NOT NULL "
                    + "DEFAULT 0.8 CHECK (runoff_coefficient > 0 AND runoff_coefficient <= 1), install_date TEXT NOT NULL, "
                    + "status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')), "
                    + "FOREIGN KEY (building_id) REFERENCES building(id) ON DELETE CASCADE)",
            "CREATE TABLE rainfall_record (id INTEGER PRIMARY KEY AUTOINCREMENT, installation_id INTEGER NOT NULL, "
                    + "record_date TEXT NOT NULL, rainfall_mm REAL NOT NULL CHECK (rainfall_mm >= 0), "
                    + "estimated_collected_liters REAL NOT NULL CHECK (estimated_collected_liters >= 0), "
                    + "overflow_liters REAL NOT NULL DEFAULT 0, "
                    + "FOREIGN KEY (installation_id) REFERENCES installation(id) ON DELETE CASCADE)",
            "CREATE TABLE storage_record (id INTEGER PRIMARY KEY AUTOINCREMENT, installation_id INTEGER NOT NULL, "
                    + "record_date TEXT NOT NULL, stored_liters REAL NOT NULL CHECK (stored_liters >= 0), note TEXT, "
                    + "FOREIGN KEY (installation_id) REFERENCES installation(id) ON DELETE CASCADE)",
            "CREATE TABLE water_record (id INTEGER PRIMARY KEY AUTOINCREMENT, installation_id INTEGER NOT NULL, "
                    + "withdrawal_date TEXT NOT NULL, quantity_liters REAL NOT NULL CHECK (quantity_liters > 0), "
                    + "purpose TEXT NOT NULL, FOREIGN KEY (installation_id) REFERENCES installation(id) ON DELETE CASCADE)"};

    static void migrate() throws Exception {
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement()) {
            for (String ddl : PREVIOUS_SCHEMA) s.execute(ddl);
            s.execute("INSERT INTO building(name,address,roof_area_sqm) VALUES ('Old Hall','Old St',300), ('Old Library','',200)");
            s.execute("INSERT INTO installation(building_id,tank_capacity_liters,runoff_coefficient,install_date,status) VALUES "
                    + "(1,5000,0.8,'2026-01-01','ACTIVE'), (2,3000,0.9,'2026-01-01','INACTIVE')");
            s.execute("INSERT INTO rainfall_record(installation_id,record_date,rainfall_mm,estimated_collected_liters,overflow_liters) "
                    + "VALUES (1,'2026-02-01',10,2400,0)");
            s.execute("INSERT INTO storage_record(installation_id,record_date,stored_liters,note) VALUES (1,'2026-02-01',2400,'Rainfall +2,400.00 L')");
            s.execute("INSERT INTO water_record(installation_id,withdrawal_date,quantity_liters,purpose) VALUES (1,'2026-02-02',400,'Gardening')");
            s.execute("INSERT INTO storage_record(installation_id,record_date,stored_liters,note) VALUES (1,'2026-02-02',2000,'Withdrawal')");
            s.execute("PRAGMA user_version = 1"); // the previous version had finished its first-run check
        }
        String before = waterState();
        DatabaseInitializer.initialize();
        DatabaseInitializer.initialize();
        System.out.println("--- Previous-version database upgraded ---");
        check("all records kept (row counts and tank levels unchanged)", waterState().equals(before));
        check("buildings kept with their values", buildings.getAll().size() == 2
                && building("Old Hall").address().equals("Old St") && building("Old Hall").roofAreaSqm() == 300);
        Building old = building("Old Hall");
        check("new columns have safe defaults: demand not configured, 7-day reserve, no sharing",
                !old.hasDemand() && old.reserveDays() == 7 && old.demandContext().isEmpty() && !old.sharingAvailable());
        check("placeholder institution created (not the demo institution)", institution.isPlaceholder());
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement()) {
            try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM building WHERE institution_id = 1")) {
                check("existing buildings linked to the institution", rs.getInt(1) == 2);
            }
            try (ResultSet rs = s.executeQuery("PRAGMA foreign_key_check")) {
                check("no foreign-key violations after the upgrade", !rs.next());
            }
            try (ResultSet rs = s.executeQuery("SELECT note FROM storage_record ORDER BY id LIMIT 1")) {
                check("old storage notes kept", rs.getString(1).equals("Rainfall +2,400.00 L"));
            }
        }
        near("old tank level still 2,000 L", storage.getStatus(1).storedLiters(), 2000);
        InstitutionPlan plan = planning.analyseInstitution();
        check("planning works on the upgraded database (not configured yet)",
                plan.buildings().size() == 2 && plan.notConfigured() == 2);
        buildings.update(old.id(), "Old Hall", "Old St", "300", "400", "7", "Academic", false);
        BuildingReserve r = planning.analyseBuilding(old.id());
        check("after entering demand: 2,000 L stored vs 2,800 L reserve -> below reserve",
                r.status() == Status.BELOW_RESERVE && Math.abs(r.deficitLiters() - 800) < 0.005);
        check("old INACTIVE tank not counted", reserve(plan, "Old Library").capacityLiters() == 0);
        usage.withdraw(1, "2026-02-03", "100", "Cleaning");
        near("new withdrawal works on the upgraded database", storage.getStatus(1).storedLiters(), 1900);

        check("first run on an upgraded database: nothing added (already done)",
                DemoDataSeeder.seedOnFirstRun(l -> { }) == FirstRunService.Outcome.ALREADY_DONE && buildings.getAll().size() == 2);
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement()) {
            s.execute("PRAGMA user_version = 0"); // a database whose first-run check never happened
        }
        check("populated database without marker: demo data skipped",
                DemoDataSeeder.seedOnFirstRun(l -> { }) == FirstRunService.Outcome.SKIPPED_EXISTING_DATA && buildings.getAll().size() == 2);
        check("...and the institution is NOT replaced by the demo institution", institution.isPlaceholder());
    }

    // =================================================================== demo

    /** The 17 RNSIT demonstration buildings (names follow the campus; figures are illustrative). */
    static final String[] DEMO_BUILDINGS = {"Computer Science & IT Block", "Computer Science New Block", "ECE Block",
            "EEE Block", "Mechanical Engineering Block", "Civil Engineering Block", "MBA and Research Centre",
            "MCA Department Building", "RNS School of Architecture", "RNSIT Admin Block", "Central Library",
            "Dr. R.N. Shetty Auditorium", "Food Court and Cafeteria", "Boys' Hostel Block 1", "Boys' Hostel Block 2",
            "Boys' Hostel Block 3", "Girls' Hostel Block"};

    static void status(InstitutionPlan plan, String name, Status expected) {
        check(name + ": " + expected, reserve(plan, name).status() == expected);
    }

    static double sql(String query) throws Exception {
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(query)) {
            return rs.getDouble(1);
        }
    }

    static void demo() throws Exception {
        DatabaseInitializer.initialize();
        check("fresh database seeded", DemoDataSeeder.seedOnFirstRun(l -> { }) == FirstRunService.Outcome.SEEDED);
        System.out.println("--- Demonstration institution and buildings ---");
        check("demo institution is RNSIT, Bengaluru", institution.get().name().equals("RNS Institute of Technology (RNSIT)")
                && institution.get().location().contains("Bengaluru") && !institution.isPlaceholder());
        List<String> names = buildings.getAll().stream().map(Building::name).toList();
        check("17 demo buildings with the RNSIT campus names", names.size() == 17
                && names.containsAll(List.of(DEMO_BUILDINGS)));
        check("no generic names left (Academic Block, Library Building, ...)", names.stream().noneMatch(n ->
                List.of("Academic Block", "Library Building", "Residential Block", "Laboratory Block").contains(n)));
        check("no sister institution added as an RNSIT building", names.stream().noneMatch(n ->
                n.contains("First Grade") || n.contains("PU College") || n.contains("International School")));
        check("no duplicate building records (names unique, ignoring case)",
                names.stream().map(String::toLowerCase).distinct().count() == names.size());
        check("Mini Auditorium is not modelled as a separate building", names.stream().noneMatch(n -> n.contains("Mini")));
        check("three boys' hostel blocks and one girls' hostel block", names.stream().filter(n -> n.startsWith("Boys' Hostel")).count() == 3
                && names.contains("Girls' Hostel Block"));
        check("18 installations: one active tank per building and one inactive tank",
                installs.getAll().size() == 18 && installs.getAll().stream().filter(i -> !i.isActive()).count() == 1);
        check("every building has its own demand and reserve configured", buildings.getAll().stream().allMatch(Building::hasDemand));
        check("demands differ between buildings (not one value for all)",
                buildings.getAll().stream().map(Building::dailyDemandLiters).distinct().count() >= 12);
        check("hostels need more water than the library and admin block",
                building("Boys' Hostel Block 1").dailyDemandLiters() > 5 * building("Central Library").dailyDemandLiters()
                        && building("Girls' Hostel Block").dailyDemandLiters() > building("RNSIT Admin Block").dailyDemandLiters());
        check("reserve periods differ (library 10, auditorium 14, food court 3, hostel 5, academic 7)",
                building("Central Library").reserveDays() == 10 && building("Dr. R.N. Shetty Auditorium").reserveDays() == 14
                        && building("Food Court and Cafeteria").reserveDays() == 3 && building("Boys' Hostel Block 2").reserveDays() == 5
                        && building("ECE Block").reserveDays() == 7);
        check("some buildings have a sharing arrangement, some do not",
                building("Boys' Hostel Block 1").sharingAvailable() && !building("Boys' Hostel Block 3").sharingAvailable());

        System.out.println("--- Planning scenarios ---");
        String before = waterState();
        InstitutionPlan plan = planning.analyseInstitution();
        status(plan, "Computer Science & IT Block", Status.BELOW_RESERVE);
        status(plan, "EEE Block", Status.BELOW_RESERVE);
        status(plan, "MCA Department Building", Status.BELOW_RESERVE);
        status(plan, "Boys' Hostel Block 2", Status.BELOW_RESERVE);
        status(plan, "Mechanical Engineering Block", Status.BELOW_RESERVE);
        status(plan, "Computer Science New Block", Status.RESERVE_ACHIEVED);
        status(plan, "Civil Engineering Block", Status.RESERVE_ACHIEVED);
        status(plan, "RNS School of Architecture", Status.RESERVE_ACHIEVED);
        status(plan, "Central Library", Status.RESERVE_ACHIEVED);
        status(plan, "Girls' Hostel Block", Status.RESERVE_ACHIEVED);
        status(plan, "ECE Block", Status.SURPLUS);
        status(plan, "MBA and Research Centre", Status.SURPLUS);
        status(plan, "RNSIT Admin Block", Status.SURPLUS);
        status(plan, "Dr. R.N. Shetty Auditorium", Status.SURPLUS);
        status(plan, "Boys' Hostel Block 1", Status.SURPLUS);
        status(plan, "Food Court and Cafeteria", Status.LOW_STORAGE);
        status(plan, "Boys' Hostel Block 3", Status.LOW_STORAGE);
        check("insufficient capacity: Mechanical Engineering Block (21,000 L wanted, 18,000 L tank)",
                reserve(plan, "Mechanical Engineering Block").capacityInsufficient()
                        && reserve(plan, "Mechanical Engineering Block").effectiveReserveLiters() == 18000);
        check("insufficient capacity: Boys' Hostel Block 3 (25,200 L wanted, 25,000 L tank)",
                reserve(plan, "Boys' Hostel Block 3").capacityInsufficient());
        check("only these two are capacity short", plan.buildings().stream().filter(BuildingReserve::capacityInsufficient).count() == 2);
        near("Computer Science & IT Block: deficit", reserve(plan, "Computer Science & IT Block").deficitLiters(), 5600);
        near("Computer Science & IT Block: coverage", reserve(plan, "Computer Science & IT Block").coverageDays(), 4.2);
        near("Dr. R.N. Shetty Auditorium: surplus", reserve(plan, "Dr. R.N. Shetty Auditorium").surplusLiters(), 19000);
        near("Food Court and Cafeteria: coverage under one day", reserve(plan, "Food Court and Cafeteria").coverageDays(), 0.48);
        check("counts: 7 below, 5 met, 5 surplus", plan.belowReserve() == 7 && plan.reserveMet() == 5 && plan.withSurplus() == 5);
        near("institution: total daily demand", plan.totalDailyDemandLiters(), 32100);
        near("institution: total required reserve", plan.totalRequiredReserveLiters(), 196800);
        near("institution: total stored", plan.totalStoredLiters(), 195440);
        near("institution: total surplus", plan.totalSurplusLiters(), 50500);
        near("institution: total deficit", plan.totalDeficitLiters(), 48660);

        System.out.println("--- Historical estimates ---");
        check("MCA Department Building: too few withdrawals for an estimate",
                !reserve(plan, "MCA Department Building").inputs().history().sufficient());
        check("Dr. R.N. Shetty Auditorium: too few withdrawals for an estimate",
                !reserve(plan, "Dr. R.N. Shetty Auditorium").inputs().history().sufficient());
        check("the 15 other buildings have an estimate", plan.buildings().stream()
                .filter(r -> r.inputs().history().sufficient()).count() == 15);
        near("Civil Engineering Block: 51,900 L over 30 days", reserve(plan, "Civil Engineering Block").inputs().history().litersPerDay(), 1730);
        near("Boys' Hostel Block 1: estimate", reserve(plan, "Boys' Hostel Block 1").inputs().history().litersPerDay(), 3853.33);
        check("large differences from the configured demand are flagged for review (ECE, Mechanical, Library)",
                List.of("ECE Block", "Mechanical Engineering Block", "Central Library").stream().allMatch(n ->
                        reserve(plan, n).recommendations().stream().anyMatch(t -> t.contains("Review the configured requirement")))
                        && plan.buildings().stream().filter(r -> r.recommendations().stream()
                        .anyMatch(t -> t.contains("Review the configured requirement"))).count() == 3);

        System.out.println("--- Sharing ---");
        check("5 potential opportunities", plan.opportunities().size() == 5);
        PlanningService.SharingOpportunity first = plan.opportunities().get(0);
        check("largest deficit with an arrangement is served first: Auditorium -> Boys' Hostel Block 2, 7,960 L",
                first.fromBuilding().equals("Dr. R.N. Shetty Auditorium") && first.toBuilding().equals("Boys' Hostel Block 2")
                        && Math.abs(first.suggestedLiters() - 7960) < 0.005);
        check("opportunities only between buildings with an arrangement", plan.opportunities().stream().allMatch(o -> {
            try {
                return building(o.fromBuilding()).sharingAvailable() && building(o.toBuilding()).sharingAvailable();
            } catch (ServiceException e) {
                return false;
            }
        }));
        double offered = plan.opportunities().stream().filter(o -> o.fromBuilding().equals("Dr. R.N. Shetty Auditorium"))
                .mapToDouble(PlanningService.SharingOpportunity::suggestedLiters).sum();
        near("no more is offered from a building than its surplus", offered, 19000);
        check("notes for Boys' Hostel Block 3, EEE Block and MCA Department Building (no arrangement)", plan.notes().size() == 3
                && plan.notes().stream().anyMatch(n -> n.contains("recorded for Boys' Hostel Block 3"))
                && plan.notes().stream().anyMatch(n -> n.contains("recorded for EEE Block"))
                && plan.notes().stream().anyMatch(n -> n.contains("recorded for MCA Department Building")));
        check("planning did not change any record", waterState().equals(before));

        System.out.println("--- Data integrity ---");
        DashboardService.Summary sum = new DashboardService().getSummary();
        near("water balance: collected - overflow - consumed = stored",
                sum.collectedLiters() - sum.overflowLiters() - sum.consumedLiters(), sum.storedLiters());
        near("total collected", sum.collectedLiters(), 5129090);
        near("total overflow", sum.overflowLiters(), 2628250);
        near("total consumed", sum.consumedLiters(), 2305400);
        check("no storage record above its tank's capacity", sql("SELECT COUNT(*) FROM storage_record s JOIN installation i "
                + "ON i.id = s.installation_id WHERE s.stored_liters > i.tank_capacity_liters") == 0);
        check("storage records of every tank are in date order", sql("SELECT COUNT(*) FROM storage_record a JOIN storage_record b "
                + "ON a.installation_id = b.installation_id AND b.id > a.id AND b.record_date < a.record_date") == 0);
        check("rainfall and withdrawals are not before the installation date", sql("SELECT COUNT(*) FROM rainfall_record r "
                + "JOIN installation i ON i.id = r.installation_id WHERE r.record_date < i.install_date") == 0
                && sql("SELECT COUNT(*) FROM water_record w JOIN installation i ON i.id = w.installation_id "
                + "WHERE w.withdrawal_date < i.install_date") == 0);
        near("planning storage = latest record of every ACTIVE tank, each counted once", plan.totalStoredLiters(),
                sql("SELECT SUM(s.stored_liters) FROM storage_record s JOIN installation i ON i.id = s.installation_id "
                        + "WHERE i.status = 'ACTIVE' AND s.id = (SELECT MAX(id) FROM storage_record WHERE installation_id = i.id)"));
        BuildingReserve bh1 = reserve(plan, "Boys' Hostel Block 1");
        check("inactive tank excluded from capacity and storage (Boys' Hostel Block 1: 1 active tank, 50,000 L)",
                bh1.inputs().activeTanks() == 1 && bh1.capacityLiters() == 50000);
        Installation inactive = installs.getAll().stream().filter(i -> !i.isActive()).findFirst().orElseThrow();
        rejects("rainfall on the inactive tank is refused", "INACTIVE", () -> rain.record(inactive.id(), day(0), "5"));
        int foodTank = installs.getAll().stream().filter(i -> i.buildingName().equals("Food Court and Cafeteria"))
                .findFirst().orElseThrow().id();
        rejects("withdrawing more than the 1,200 L stored is refused", "Not enough stored water",
                () -> usage.withdraw(foodTank, day(0), "1200.01", "Kitchen cleaning"));
        check("refused actions changed nothing", waterState().equals(before));

        System.out.println("--- Idempotence and user data ---");
        check("first run again: ALREADY_DONE, nothing added",
                DemoDataSeeder.seedOnFirstRun(l -> { }) == FirstRunService.Outcome.ALREADY_DONE && waterState().equals(before));
        institution.update("Custom College", "", "", "", "");
        buildings.update(building("Central Library").id(), "Central Library", "", "800", "450", "12", "Library", false);
        DemoDataSeeder.main(new String[0]); // manual run: adds missing demo buildings only
        check("manual seeder run adds nothing new", waterState().equals(before));
        check("manual seeder run keeps the user's institution profile", institution.get().name().equals("Custom College"));
        check("manual seeder run keeps the user's demand and sharing settings", building("Central Library").dailyDemandLiters() == 450
                && building("Central Library").reserveDays() == 12 && !building("Central Library").sharingAvailable());
    }

    // =================================================================== genuine Phase 1 fixture

    static final String[] DATA_TABLES = {"building", "installation", "rainfall_record", "storage_record", "water_record"};
    static final String[] UPGRADE_STEPS = {"tables", "phase2-columns", "institution-row", "institution-column",
            "buildings-linked", "demand-columns"};

    /** Runs the statements of a .sql fixture (comments start with --, statements end with ;). */
    static void loadFixture(Connection c, Path fixture) throws Exception {
        StringBuilder sql = new StringBuilder();
        for (String line : Files.readAllLines(fixture, StandardCharsets.UTF_8)) {
            if (!line.trim().startsWith("--")) {
                sql.append(line).append('\n');
            }
        }
        try (Statement s = c.createStatement()) {
            for (String statement : sql.toString().split(";")) {
                if (!statement.isBlank()) {
                    s.execute(statement);
                }
            }
        }
    }

    /** A new data/rainwater.db built from the fixture (an existing file is replaced; tests only). */
    static void freshPhase1Database(Path fixture) throws Exception {
        Files.deleteIfExists(Path.of("data", "rainwater.db"));
        Files.deleteIfExists(Path.of("data", "rainwater.db-journal"));
        try (Connection c = DatabaseConnection.getConnection()) {
            loadFixture(c, fixture);
        }
    }

    static List<String> columns(Connection c, String table) throws Exception {
        List<String> list = new java.util.ArrayList<>();
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) list.add(rs.getString("name"));
        }
        return list;
    }

    /** Every value of the given columns of every data table, in id order. */
    static String dump(Connection c, java.util.Map<String, List<String>> cols) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (String t : DATA_TABLES) {
            try (Statement s = c.createStatement();
                 ResultSet rs = s.executeQuery("SELECT " + String.join(", ", cols.get(t)) + " FROM " + t + " ORDER BY id")) {
                while (rs.next()) {
                    sb.append(t).append(':');
                    for (int i = 1; i <= cols.get(t).size(); i++) sb.append(rs.getString(i)).append('|');
                    sb.append('\n');
                }
            }
        }
        return sb.toString();
    }

    static java.util.Map<String, List<String>> allColumns(Connection c) throws Exception {
        java.util.Map<String, List<String>> map = new java.util.HashMap<>();
        for (String t : DATA_TABLES) map.put(t, columns(c, t));
        return map;
    }

    /** The CREATE statements of all tables, in name order. */
    static String schema(Connection c) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(
                "SELECT name, sql FROM sqlite_master WHERE type = 'table' ORDER BY name")) {
            while (rs.next()) sb.append(rs.getString(1)).append(": ").append(rs.getString(2)).append('\n');
        }
        return sb.toString();
    }

    /** Schema and all data of a pristine copy of the fixture, built in memory. */
    static String pristine(Path fixture) throws Exception {
        try (Connection c = java.sql.DriverManager.getConnection("jdbc:sqlite::memory:")) {
            loadFixture(c, fixture);
            return schema(c) + dump(c, allColumns(c));
        }
    }

    static String current() throws Exception {
        try (Connection c = DatabaseConnection.getConnection()) {
            return schema(c) + dump(c, allColumns(c));
        }
    }

    static void phase1(Path fixture) throws Exception {
        freshPhase1Database(fixture);
        java.util.Map<String, List<String>> phase1Columns;
        String phase1Data;
        try (Connection c = DatabaseConnection.getConnection()) {
            phase1Columns = allColumns(c);
            phase1Data = dump(c, phase1Columns);
            check("fixture is a Phase 1 database: no institution table, 4 building columns, user_version 0",
                    !schema(c).contains("institution:") && columns(c, "building").size() == 4 && sql("PRAGMA user_version") == 0);
        }
        DatabaseInitializer.initialize();
        System.out.println("--- Phase 1 database upgraded ---");
        check("institution table created with exactly one row", sql("SELECT COUNT(*) FROM institution") == 1);
        check("that row is the neutral placeholder 'My Institution' with id 1", institution.isPlaceholder()
                && sql("SELECT id FROM institution") == 1 && institution.get().location().isEmpty());
        check("every existing building now has institution_id = 1",
                sql("SELECT COUNT(*) FROM building WHERE institution_id = 1") == 3);
        check("no building with a NULL institution", sql("SELECT COUNT(*) FROM building WHERE institution_id IS NULL") == 0);
        check("no building with an invalid institution",
                sql("SELECT COUNT(*) FROM building WHERE institution_id NOT IN (SELECT id FROM institution)") == 0);
        check("defaults: demand not configured (0)", sql("SELECT COUNT(*) FROM building WHERE daily_demand_liters = 0") == 3);
        check("defaults: reserve period 7 days", sql("SELECT COUNT(*) FROM building WHERE reserve_days = 7") == 3);
        check("defaults: no building use, no sharing arrangement",
                sql("SELECT COUNT(*) FROM building WHERE demand_context IS NULL AND sharing_available = 0") == 3);
        check("defaults shown by the application: not configured, 7 days, no use, no sharing", buildings.getAll().stream()
                .allMatch(b -> !b.hasDemand() && b.reserveDays() == 7 && b.demandContext().isEmpty() && !b.sharingAvailable()));
        try (Connection c = DatabaseConnection.getConnection()) {
            check("all original buildings, installations, rainfall, storage and withdrawals unchanged (every Phase 1 column)",
                    dump(c, phase1Columns).equals(phase1Data));
        }
        check("record counts unchanged (3 buildings, 4 installations, 5 rainfall, 7 storage, 2 withdrawals)",
                waterState().startsWith("3 4 5 7 2 "));
        check("old rainfall rows get overflow 0, old storage rows no note", sql("SELECT COUNT(*) FROM rainfall_record WHERE overflow_liters = 0") == 5
                && sql("SELECT COUNT(*) FROM storage_record WHERE note IS NULL") == 7);
        check("foreign keys valid (PRAGMA foreign_key_check)", sql("SELECT COUNT(*) FROM pragma_foreign_key_check") == 0);
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("PRAGMA integrity_check")) {
            check("database integrity check: ok", rs.getString(1).equals("ok"));
        }
        InstitutionPlan plan = planning.analyseInstitution();
        check("planning: all 3 buildings 'demand not configured'", plan.notConfigured() == 3 && plan.buildings().size() == 3);
        near("Science Hall: two active tanks added up (3,706 + 1,261.8)", reserve(plan, "Science Hall").storedLiters(), 4967.8);
        near("Staff Quarters: water in its inactive tank not counted", reserve(plan, "Staff Quarters").storedLiters(), 0);
        near("Staff Quarters: inactive water reported separately", reserve(plan, "Staff Quarters").inputs().inactiveStoredLiters(), 2788);

        String upgraded = current();
        DatabaseInitializer.initialize();
        DatabaseInitializer.initialize();
        check("running the upgrade again changes nothing (schema and every value identical)", current().equals(upgraded));
        check("still exactly one institution", sql("SELECT COUNT(*) FROM institution") == 1);

        check("first run on the upgraded Phase 1 database: demo data skipped",
                DemoDataSeeder.seedOnFirstRun(l -> { }) == FirstRunService.Outcome.SKIPPED_EXISTING_DATA);
        check("...no RNSIT profile, no demo buildings, marker set", institution.isPlaceholder()
                && buildings.getAll().size() == 3 && sql("PRAGMA user_version") == 1);

        institution.update("Valley Engineering College", "Hill Road", "", "", "");
        Building hall = building("Science Hall");
        buildings.update(hall.id(), "Science Hall", "12 College Road", "350.5", "900", "10", "Academic", true);
        DatabaseInitializer.initialize();
        check("a later start keeps the user's institution profile", institution.get().name().equals("Valley Engineering College"));
        check("...and the user's demand and sharing settings", building("Science Hall").dailyDemandLiters() == 900
                && building("Science Hall").reserveDays() == 10 && building("Science Hall").sharingAvailable());

        // repair: a reference to a missing institution (possible only if foreign keys were switched off)
        try (Connection raw = java.sql.DriverManager.getConnection("jdbc:sqlite:data/rainwater.db");
             Statement s = raw.createStatement()) {
            s.execute("UPDATE building SET institution_id = 99 WHERE name = 'Old Gymnasium'");
        }
        check("(set up: one building points to a missing institution)",
                sql("SELECT COUNT(*) FROM building WHERE institution_id = 99") == 1);
        DatabaseInitializer.initialize();
        check("the next start links it to the institution again",
                sql("SELECT COUNT(*) FROM building WHERE institution_id IS NULL OR institution_id <> 1") == 0
                        && sql("SELECT COUNT(*) FROM pragma_foreign_key_check") == 0);
    }

    static void migrateFail(Path fixture) throws Exception {
        String original = pristine(fixture);
        for (String failAt : UPGRADE_STEPS) {
            freshPhase1Database(fixture);
            DatabaseInitializer.setStepListener(step -> {
                if (step.equals(failAt)) throw new IllegalStateException("injected failure after " + step);
            });
            boolean failed = false;
            try {
                DatabaseInitializer.initialize();
            } catch (IllegalStateException e) {
                failed = true;
            } finally {
                DatabaseInitializer.setStepListener(null);
            }
            check("failure after step '" + failAt + "': upgrade stopped and the Phase 1 database is exactly as before",
                    failed && current().equals(original));
        }
        DatabaseInitializer.initialize();
        check("afterwards a normal start upgrades it completely", sql("SELECT COUNT(*) FROM institution") == 1
                && sql("SELECT COUNT(*) FROM building WHERE institution_id = 1") == 3
                && sql("SELECT COUNT(*) FROM pragma_table_info('building')") == 9);
    }

    static void migrateCrash(Path fixture) throws Exception {
        freshPhase1Database(fixture);
        DatabaseInitializer.setStepListener(step -> {
            if (step.equals("buildings-linked")) {
                System.out.println("simulated crash after the step '" + step + "' (columns added, buildings linked)");
                Runtime.getRuntime().halt(42); // like pulling the plug: no rollback code runs
            }
        });
        DatabaseInitializer.initialize();
        check("the program should have been killed", false);
    }

    static void migrateAfterCrash(Path fixture) throws Exception {
        check("after the crash the database is the untouched Phase 1 database (no institution table, no new columns)",
                current().equals(pristine(fixture)));
        DatabaseInitializer.initialize();
        check("the next start upgrades it completely", sql("SELECT COUNT(*) FROM institution") == 1 && institution.isPlaceholder()
                && sql("SELECT COUNT(*) FROM building WHERE institution_id = 1") == 3
                && sql("SELECT COUNT(*) FROM building WHERE reserve_days = 7 AND daily_demand_liters = 0") == 3);
        check("no data lost", waterState().startsWith("3 4 5 7 2 "));
    }
}
