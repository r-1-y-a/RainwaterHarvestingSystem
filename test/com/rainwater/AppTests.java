package com.rainwater;

import com.rainwater.model.*;
import com.rainwater.service.*;
import com.rainwater.util.DatabaseConnection;
import com.rainwater.util.DatabaseInitializer;

import java.nio.file.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.List;

/**
 * Simple self-checking test program (no test framework needed).
 * Run it from an EMPTY temporary folder: it creates data/rainwater.db there, so your real
 * database is never touched. See docs/testing.md.
 *
 *   java -cp "<project>/bin;<project>/lib/*" com.rainwater.AppTests fresh      (all logic tests)
 *   java -cp "<project>/bin;<project>/lib/*" com.rainwater.AppTests restart    (data survived a restart)
 *   java -cp "<project>/bin;<project>/lib/*" com.rainwater.AppTests migrate    (upgrade of a Phase 1 database)
 */
public class AppTests {

    interface Action { void run() throws Exception; }

    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else { failed++; System.out.println("FAIL  " + name); }
    }

    static void near(String name, double actual, double expected) {
        boolean ok = Math.abs(actual - expected) < 0.005;
        check(name + " (expected " + expected + ", got " + actual + ")", ok);
    }

    /** The action must throw a ServiceException whose message contains the given text. */
    static void rejects(String name, String messagePart, Action action) {
        try {
            action.run();
            check(name + " [should have been rejected]", false);
        } catch (ServiceException e) {
            boolean ok = e.getMessage().toLowerCase().contains(messagePart.toLowerCase());
            check(name + " -> \"" + e.getMessage() + "\"", ok);
        } catch (Exception e) {
            check(name + " [wrong exception " + e + "]", false);
        }
    }

    public static void main(String[] args) throws Exception {
        String mode = args.length > 0 ? args[0] : "fresh";
        switch (mode) {
            case "fresh" -> fresh();
            case "restart" -> restart();
            case "migrate" -> migrate();
            default -> System.out.println("unknown mode");
        }
        System.out.println("\n" + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    static LocalDate today = LocalDate.now();
    static BuildingService buildings = new BuildingService();
    static InstallationService installs = new InstallationService();
    static RainfallService rain = new RainfallService();
    static WaterUsageService usage = new WaterUsageService();
    static StorageService storage = new StorageService();
    static ReportService reports = new ReportService();
    static DashboardService dashboard = new DashboardService();

    static void fresh() throws Exception {
        DatabaseInitializer.initialize();
        DatabaseInitializer.initialize(); // twice: must be harmless

        System.out.println("--- Database ---");
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement()) {
            try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN "
                    + "('building','installation','rainfall_record','storage_record','water_record')")) {
                check("five tables exist", rs.getInt(1) == 5);
            }
            try (ResultSet rs = s.executeQuery("PRAGMA foreign_keys")) {
                check("foreign keys enabled", rs.getInt(1) == 1);
            }
        }

        System.out.println("--- Buildings ---");
        buildings.add("City Library", "1 Main St", "200");
        buildings.add("Green School", "", "500.5");
        check("two buildings added", buildings.getAll().size() == 2);
        rejects("empty name", "required", () -> buildings.add("  ", "x", "100"));
        rejects("roof area zero", "greater than 0", () -> buildings.add("B", "x", "0"));
        rejects("roof area negative", "greater than 0", () -> buildings.add("B", "x", "-5"));
        rejects("roof area text", "must be a number", () -> buildings.add("B", "x", "abc"));
        rejects("roof area NaN", "must be a number", () -> buildings.add("B", "x", "NaN"));
        rejects("roof area empty", "required", () -> buildings.add("B", "x", ""));
        rejects("roof area huge", "not be more than", () -> buildings.add("B", "x", "99999999"));
        rejects("duplicate name (case-insensitive)", "already exists", () -> buildings.add("city library", "", "10"));
        Building lib = buildings.getAll().stream().filter(b -> b.name().equals("City Library")).findFirst().get();
        Building school = buildings.getAll().stream().filter(b -> b.name().equals("Green School")).findFirst().get();
        buildings.update(lib.id(), "City Library", "2 New Rd", "200");
        check("building edited", buildings.getAll().stream().anyMatch(b -> b.address().equals("2 New Rd")));
        rejects("edit to duplicate name", "already named", () -> buildings.update(lib.id(), "Green School", "", "200"));
        rejects("edit with bad roof", "greater than 0", () -> buildings.update(lib.id(), "City Library", "", "0"));

        System.out.println("--- Installations ---");
        String installDate = today.minusDays(60).toString();
        installs.add(lib.id(), "10000", "0.8", installDate, "ACTIVE");
        installs.add(school.id(), "2000", "0.9", installDate, "ACTIVE");
        check("two installations added", installs.getAll().size() == 2);
        rejects("coefficient 0", "greater than 0 and at most 1", () -> installs.add(lib.id(), "100", "0", installDate, "ACTIVE"));
        rejects("coefficient 1.5", "at most 1", () -> installs.add(lib.id(), "100", "1.5", installDate, "ACTIVE"));
        rejects("coefficient negative", "at most 1", () -> installs.add(lib.id(), "100", "-0.2", installDate, "ACTIVE"));
        rejects("coefficient text", "must be a number", () -> installs.add(lib.id(), "100", "high", installDate, "ACTIVE"));
        installs.add(lib.id(), "100", "1", installDate, "INACTIVE"); // coefficient exactly 1 is allowed
        rejects("capacity zero", "greater than 0", () -> installs.add(lib.id(), "0", "0.8", installDate, "ACTIVE"));
        rejects("capacity negative", "greater than 0", () -> installs.add(lib.id(), "-1", "0.8", installDate, "ACTIVE"));
        rejects("bad date", "not a valid date", () -> installs.add(lib.id(), "100", "0.8", "2026-13-45", "ACTIVE"));
        rejects("future date", "future", () -> installs.add(lib.id(), "100", "0.8", today.plusDays(2).toString(), "ACTIVE"));
        rejects("unknown building", "existing building", () -> installs.add(9999, "100", "0.8", installDate, "ACTIVE"));
        rejects("bad status", "ACTIVE or INACTIVE", () -> installs.add(lib.id(), "100", "0.8", installDate, "BROKEN"));
        List<Installation> all = installs.getAll();
        Installation libTank = all.get(0), schoolTank = all.get(1), inactiveTank = all.get(2);
        check("inactive installation saved as INACTIVE", !inactiveTank.isActive());

        System.out.println("--- Rainfall and collection ---");
        near("formula: 50mm x 200m2 x 0.8", RainfallService.calculateCollection(50, 200, 0.8), 8000);
        String d1 = today.minusDays(30).toString();
        RainfallService.Result r1 = rain.record(libTank.id(), d1, "50");
        near("collected (library, 50 mm)", r1.collectedLiters(), 8000);
        near("added to tank", r1.addedToTankLiters(), 8000);
        near("no overflow yet", r1.overflowLiters(), 0);
        near("stored after rain", storage.getStatus(libTank.id()).storedLiters(), 8000);
        near("remaining capacity", storage.getStatus(libTank.id()).remainingLiters(), 2000);

        RainfallService.Result r2 = rain.record(libTank.id(), today.minusDays(25).toString(), "50");
        near("2nd rain collected", r2.collectedLiters(), 8000);
        near("2nd rain added (only 2000 free)", r2.addedToTankLiters(), 2000);
        near("2nd rain overflow", r2.overflowLiters(), 6000);
        near("tank full, never above capacity", storage.getStatus(libTank.id()).storedLiters(), 10000);
        near("utilisation 100%", storage.getStatus(libTank.id()).utilisationPercent(), 100);

        int historyBefore = storage.getHistory(libTank.id()).size();
        RainfallService.Result r3 = rain.record(libTank.id(), today.minusDays(24).toString(), "10");
        near("full tank: collected", r3.collectedLiters(), 1600);
        near("full tank: nothing added", r3.addedToTankLiters(), 0);
        near("full tank: all overflow", r3.overflowLiters(), 1600);
        near("full tank stays at capacity", r3.newStoredLiters(), 10000);
        check("full tank adds no storage snapshot", storage.getHistory(libTank.id()).size() == historyBefore);

        RainfallService.Result r0 = rain.record(schoolTank.id(), today.minusDays(20).toString(), "0");
        near("zero rainfall collects nothing", r0.collectedLiters(), 0);
        near("zero rainfall: tank stays empty", storage.getStatus(schoolTank.id()).storedLiters(), 0);
        check("zero rainfall is still recorded", rain.getAll().stream().anyMatch(r -> r.rainfallMm() == 0));

        RainfallService.Result r4 = rain.record(schoolTank.id(), today.minusDays(19).toString(), "12.5");
        near("school: 12.5mm x 500.5m2 x 0.9 = 5630.63 (rounded), capped by 2000 tank", r4.collectedLiters(), 5630.63);
        near("school added = capacity", r4.addedToTankLiters(), 2000);
        near("school overflow", r4.overflowLiters(), 3630.63);

        rejects("negative rainfall", "cannot be negative", () -> rain.record(libTank.id(), d1, "-3"));
        rejects("rainfall text", "must be a number", () -> rain.record(libTank.id(), d1, "lots"));
        rejects("rainfall empty", "required", () -> rain.record(libTank.id(), d1, ""));
        rejects("rainfall absurd", "not be more than", () -> rain.record(libTank.id(), d1, "999999"));
        rejects("rainfall future date", "future", () -> rain.record(libTank.id(), today.plusDays(1).toString(), "5"));
        rejects("rainfall date before installation", "before the installation", () -> rain.record(libTank.id(), today.minusDays(100).toString(), "5"));
        rejects("rainfall invalid date", "not a valid date", () -> rain.record(libTank.id(), "yesterday", "5"));
        rejects("rainfall out of date order", "date order", () -> rain.record(libTank.id(), today.minusDays(29).toString(), "5"));
        rejects("rainfall on inactive installation", "INACTIVE", () -> rain.record(inactiveTank.id(), d1, "5"));
        rejects("rainfall unknown installation", "existing installation", () -> rain.record(9999, d1, "5"));

        System.out.println("--- Water withdrawals ---");
        usage.withdraw(libTank.id(), today.minusDays(10).toString(), "3000", "Gardening");
        near("stored after 3000 L withdrawal", storage.getStatus(libTank.id()).storedLiters(), 7000);
        near("remaining after withdrawal", storage.getStatus(libTank.id()).remainingLiters(), 3000);
        rejects("withdraw more than stored", "Not enough stored water", () -> usage.withdraw(libTank.id(), today.minusDays(9).toString(), "7000.01", "Cleaning"));
        near("failed withdrawal left tank unchanged", storage.getStatus(libTank.id()).storedLiters(), 7000);
        rejects("withdraw from empty tank", "Not enough stored water", () -> usage.withdraw(inactiveTank.id(), d1, "1", "Cleaning"));
        rejects("withdrawal zero", "greater than 0", () -> usage.withdraw(libTank.id(), d1, "0", "Cleaning"));
        rejects("withdrawal negative", "greater than 0", () -> usage.withdraw(libTank.id(), d1, "-5", "Cleaning"));
        rejects("withdrawal text", "must be a number", () -> usage.withdraw(libTank.id(), d1, "x", "Cleaning"));
        rejects("withdrawal blank purpose", "Purpose is required", () -> usage.withdraw(libTank.id(), d1, "5", "  "));
        rejects("withdrawal future date", "future", () -> usage.withdraw(libTank.id(), today.plusDays(1).toString(), "5", "Cleaning"));
        rejects("withdrawal out of date order", "date order", () -> usage.withdraw(libTank.id(), today.minusDays(40).toString(), "5", "Cleaning"));
        usage.withdraw(libTank.id(), today.minusDays(8).toString(), "2000", "Toilet flushing");
        usage.withdraw(libTank.id(), today.minusDays(7).toString(), "5000", "Cleaning"); // exactly everything left
        near("emptied the tank exactly", storage.getStatus(libTank.id()).storedLiters(), 0);
        rejects("empty tank: any withdrawal rejected", "Not enough stored water", () -> usage.withdraw(libTank.id(), today.minusDays(6).toString(), "0.01", "Cleaning"));
        check("three withdrawals recorded", usage.getAll().size() == 3);

        System.out.println("--- History is preserved ---");
        List<StorageRecord> hist = storage.getHistory(libTank.id());
        // snapshots (newest first): 0, 5000, 7000, 10000, 8000
        check("storage history has 5 snapshots", hist.size() == 5);
        near("oldest snapshot still 8000", hist.get(hist.size() - 1).storedLiters(), 8000);
        near("snapshot 2 still 10000", hist.get(hist.size() - 2).storedLiters(), 10000);
        check("history notes are kept", hist.get(0).note().contains("Cleaning"));

        System.out.println("--- Tank capacity edit ---");
        rejects("capacity below stored water", "lower than the water currently stored",
                () -> installs.update(schoolTank.id(), school.id(), "1000", "0.9", installDate, "ACTIVE"));
        installs.update(schoolTank.id(), school.id(), "3000", "0.9", installDate, "ACTIVE");
        near("capacity raised", storage.getStatus(schoolTank.id()).capacityLiters(), 3000);
        rejects("install date after first record", "cannot be after the first record",
                () -> installs.update(libTank.id(), lib.id(), "10000", "0.8", today.minusDays(5).toString(), "ACTIVE"));

        System.out.println("--- Dashboard and reports ---");
        DashboardService.Summary s = dashboard.getSummary();
        check("2 buildings", s.buildings() == 2);
        check("2 active installations (third is inactive)", s.activeInstallations() == 2);
        near("total collected", s.collectedLiters(), 8000 + 8000 + 1600 + 0 + 5630.63);
        near("total overflow", s.overflowLiters(), 6000 + 1600 + 3630.63);
        near("total consumed", s.consumedLiters(), 10000);
        near("total stored", s.storedLiters(), 2000);
        near("balance: collected - overflow - consumed = stored",
                s.collectedLiters() - s.overflowLiters() - s.consumedLiters(), s.storedLiters());

        ReportTable bc = reports.run(ReportService.Type.BUILDING_COLLECTION, "", "");
        check("building report has 2 rows", bc.rows().size() == 2);
        near("library collected in report", ((Number) bc.rows().get(0)[4]).doubleValue(), 17600);
        near("library overflow in report", ((Number) bc.rows().get(0)[5]).doubleValue(), 7600);
        ReportTable bcFiltered = reports.run(ReportService.Type.BUILDING_COLLECTION, today.minusDays(26).toString(), today.minusDays(24).toString());
        near("date filter: library collected only 2 events", ((Number) bcFiltered.rows().get(0)[4]).doubleValue(), 9600);
        near("date filter: school has nothing", ((Number) bcFiltered.rows().get(1)[4]).doubleValue(), 0);

        ReportTable monthly = reports.run(ReportService.Type.MONTHLY_COLLECTION, "", "");
        double monthlyTotal = monthly.rows().stream().mapToDouble(r -> ((Number) r[3]).doubleValue()).sum();
        near("monthly rows add up to total collected", monthlyTotal, 23230.63);
        check("monthly report has month labels like yyyy-MM", monthly.rows().get(0)[0].toString().matches("\\d{4}-\\d{2}"));

        ReportTable cons = reports.run(ReportService.Type.CONSUMPTION, "", "");
        double consTotal = cons.rows().stream().mapToDouble(r -> ((Number) r[3]).doubleValue()).sum();
        near("consumption report total", consTotal, 10000);
        check("consumption grouped by purpose (3 rows)", cons.rows().size() == 3);
        ReportTable consFiltered = reports.run(ReportService.Type.CONSUMPTION, today.minusDays(8).toString(), "");
        near("consumption filter from date", consFiltered.rows().stream().mapToDouble(r -> ((Number) r[3]).doubleValue()).sum(), 7000);

        ReportTable of = reports.run(ReportService.Type.OVERFLOW, "", "");
        check("overflow report lists 3 events", of.rows().size() == 3);
        near("overflow report total", of.rows().stream().mapToDouble(r -> ((Number) r[4]).doubleValue()).sum(), 11230.63);
        ReportTable none = reports.run(ReportService.Type.OVERFLOW, today.plusDays(0).toString(), today.toString());
        check("empty report result says no data", none.rows().isEmpty() && none.summary().contains("No data"));

        ReportTable tank = reports.run(ReportService.Type.TANK_UTILISATION, "", "");
        check("tank report has 3 rows", tank.rows().size() == 3);
        near("library tank utilisation 0%", ((Number) tank.rows().get(0)[5]).doubleValue(), 0);
        near("school tank utilisation 66.7%", ((Number) tank.rows().get(2)[5]).doubleValue(), 66.7);
        rejects("report from > to", "must not be after", () -> reports.run(ReportService.Type.OVERFLOW, "2026-05-01", "2026-04-01"));
        rejects("report bad date", "not a valid date", () -> reports.run(ReportService.Type.OVERFLOW, "abc", ""));

        System.out.println("--- Foreign keys and deletes ---");
        try (Connection c = DatabaseConnection.getConnection(); Statement st = c.createStatement()) {
            try {
                st.execute("INSERT INTO water_record(installation_id,withdrawal_date,quantity_liters,purpose) VALUES (999,'2026-01-01',5,'x')");
                check("orphan water_record rejected", false);
            } catch (SQLException e) { check("orphan water_record rejected by foreign key", e.getMessage().contains("FOREIGN KEY")); }
        }
        check("building has 2 installations (for delete warning)", buildings.countInstallations(lib.id()) == 2);
        installs.delete(inactiveTank.id());
        check("installation deleted", installs.getAll().size() == 2);
        buildings.delete(lib.id());
        check("building deleted", buildings.getAll().size() == 1);
        check("cascade removed library installation", installs.getAll().size() == 1);
        check("cascade removed library withdrawals", usage.getAll().isEmpty());
        check("cascade removed library rainfall", rain.getAll().size() == 2);
        near("totals updated after delete: stored", dashboard.getSummary().storedLiters(), 2000);
        rejects("delete missing building", "no longer exists", () -> buildings.delete(lib.id()));

        // leave a known state for the restart test
        System.out.println("(state left in database: 1 building, 1 installation, 2 rainfall records, 2000 L stored)");
    }

    static void restart() throws Exception {
        DatabaseInitializer.initialize();
        System.out.println("--- After restarting the application ---");
        check("building still there", buildings.getAll().size() == 1 && buildings.getAll().get(0).name().equals("Green School"));
        check("installation still there", installs.getAll().size() == 1);
        check("rainfall records still there", rain.getAll().size() == 2);
        int id = installs.getAll().get(0).id();
        near("tank level still 2000", storage.getStatus(id).storedLiters(), 2000);
        check("storage history still there", storage.getHistory(id).size() == 1);
        near("dashboard total overflow still correct", dashboard.getSummary().overflowLiters(), 3630.63);
    }

    static void migrate() throws Exception {
        // data/rainwater.db must be a copy of the Phase 1 database (old schema). Add rows the old way.
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement()) {
            s.execute("INSERT INTO building(name,address,roof_area_sqm) VALUES ('Old Building','Old St',300)");
            s.execute("INSERT INTO installation(building_id,tank_capacity_liters,runoff_coefficient,install_date,status) VALUES (1,5000,0.8,'2026-01-01','ACTIVE')");
            s.execute("INSERT INTO rainfall_record(installation_id,record_date,rainfall_mm,estimated_collected_liters) VALUES (1,'2026-02-01',10,2400)");
            s.execute("INSERT INTO storage_record(installation_id,record_date,stored_liters) VALUES (1,'2026-02-01',2400)");
            s.execute("INSERT INTO water_record(installation_id,withdrawal_date,quantity_liters,purpose) VALUES (1,'2026-02-02',400,'Gardening')");
        }
        DatabaseInitializer.initialize();
        DatabaseInitializer.initialize();
        System.out.println("--- Phase 1 database upgraded ---");
        check("old building kept", buildings.getAll().size() == 1 && buildings.getAll().get(0).name().equals("Old Building"));
        check("old installation kept", installs.getAll().size() == 1);
        check("old rainfall kept with overflow 0", rain.getAll().size() == 1 && rain.getAll().get(0).overflowLiters() == 0);
        near("old storage level kept", storage.getStatus(1).storedLiters(), 2400);
        check("old withdrawal kept", usage.getAll().size() == 1);
        check("old storage note is null (new column)", storage.getHistory(1).get(0).note() == null);
        usage.withdraw(1, "2026-02-03", "400", "Cleaning");
        near("new withdrawal works on upgraded database", storage.getStatus(1).storedLiters(), 2000);
    }
}
