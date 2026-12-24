package com.rainwater;

import com.rainwater.model.Building;
import com.rainwater.model.Installation;
import com.rainwater.service.BuildingService;
import com.rainwater.service.FirstRunService;
import com.rainwater.service.InstallationService;
import com.rainwater.service.RainfallService;
import com.rainwater.service.ServiceException;
import com.rainwater.service.Validation;
import com.rainwater.service.WaterUsageService;
import com.rainwater.util.DatabaseInitializer;

import java.io.File;
import java.sql.SQLException;
import java.util.List;
import java.util.function.Consumer;

/**
 * Sample data for demonstrations. It is used in two ways:
 *
 * 1. Automatically on the FIRST launch of the application on an empty database
 *    (see seedOnFirstRun, called from Main). The demo data and a "first run done" marker are saved
 *    in one transaction, so an error or interruption leaves nothing behind and the next launch retries.
 *    If the database already holds data, or the first-run check was done before, nothing is added.
 * 2. Manually, from the project folder:
 *
 *     java -cp "bin;lib/*" com.rainwater.DemoDataSeeder
 *
 * Rules:
 * - Every record is created through the normal services, so the usual business rules apply
 *   (tank capacity, overflow, withdrawals limited to stored water, date order, ...).
 * - Demo buildings are named "DEMO - ...". A building that already exists is skipped together
 *   with its installations and records, so running the seeder again adds nothing new.
 * - Nothing is ever deleted or changed.
 * - The whole seeding is atomic: either all demo records are saved, or none.
 */
public class DemoDataSeeder {

    /** One event in a tank's life: rainfall ("RAIN") or a withdrawal ("USE"). */
    private record Event(String type, String date, String amount, String purpose) {
        static Event rain(String date, String mm) {
            return new Event("RAIN", date, mm, null);
        }

        static Event use(String date, String liters, String purpose) {
            return new Event("USE", date, liters, purpose);
        }
    }

    private record TankPlan(String capacityLiters, String runoffCoefficient, String installDate, String status,
                            List<Event> events) {
    }

    private record BuildingPlan(String name, String address, String roofAreaSqm, List<TankPlan> tanks) {
    }

    // Events of each tank are listed in date order (the application requires this).
    private static final List<BuildingPlan> PLANS = List.of(
            new BuildingPlan("DEMO - Academic Block", "North Campus, College Road", "650", List.of(
                    new TankPlan("20000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.rain("2026-06-14", "18"),
                            Event.rain("2026-06-28", "22"),       // tank fills up: overflow
                            Event.use("2026-07-05", "3500", "Gardening"),
                            Event.use("2026-08-10", "5000", "Toilet flushing"),
                            Event.rain("2026-08-15", "30"))))),   // heavy rain: tank fills up again
            new BuildingPlan("DEMO - Library Building", "12 Central Avenue", "420", List.of(
                    new TankPlan("10000", "0.80", "2026-02-10", "ACTIVE", List.of(
                            Event.rain("2026-07-08", "15"),
                            Event.use("2026-08-01", "1200", "Cleaning"),
                            Event.rain("2026-08-20", "25"),       // tank fills up: overflow
                            Event.use("2026-09-10", "2500", "Toilet flushing"),
                            Event.rain("2026-10-05", "6"))))),
            new BuildingPlan("DEMO - Residential Block", "Green Park Housing Society", "900", List.of(
                    new TankPlan("30000", "0.75", "2026-01-20", "ACTIVE", List.of(
                            Event.rain("2026-06-20", "20"),
                            Event.rain("2026-07-15", "18"),
                            Event.use("2026-08-05", "6000", "Gardening"),
                            Event.use("2026-09-02", "4500", "Laundry"),
                            Event.rain("2026-09-25", "14"),
                            Event.use("2026-10-15", "7000", "Toilet flushing"),
                            Event.rain("2026-11-10", "10"))),
                    // An old tank that is no longer in use (shows the INACTIVE status; no records).
                    new TankPlan("5000", "0.75", "2026-01-20", "INACTIVE", List.of()))));

    private final BuildingService buildings = new BuildingService();
    private final InstallationService installations = new InstallationService();
    private final RainfallService rainfall = new RainfallService();
    private final WaterUsageService usage = new WaterUsageService();

    /**
     * Called by Main at every start. Adds the demo data only on the first launch with an empty
     * database; otherwise does nothing. log receives one line per step (may be a no-op).
     */
    public static FirstRunService.Outcome seedOnFirstRun(Consumer<String> log) throws ServiceException {
        return new FirstRunService().initializeOnce(() -> new DemoDataSeeder().run(log));
    }

    /** Manual run from the command line (adds any missing demo buildings, never duplicates). */
    public static void main(String[] args) {
        // The database path is relative, so the seeder must be started from the project folder.
        if (!new File("data").isDirectory()) {
            System.err.println("Run the seeder from the project root folder (the folder that contains 'data').");
            return;
        }
        try {
            DatabaseInitializer.initialize();
            System.out.println("Database: " + new File("data/rainwater.db").getAbsolutePath());
            new FirstRunService().runAtomically(() -> new DemoDataSeeder().run(System.out::println));
        } catch (SQLException | ServiceException e) {
            System.err.println("Seeding stopped, nothing was saved: " + e.getMessage());
        }
    }

    private void run(Consumer<String> log) throws ServiceException {
        int created = 0;
        for (BuildingPlan plan : PLANS) {
            if (exists(plan.name())) {
                log.accept("Skipped (already exists): " + plan.name());
                continue;
            }
            seed(plan, log);
            created++;
        }
        log.accept(created == 0
                ? "\nNothing to do: the demo data is already in the database."
                : "\nDone: " + created + " demo building(s) created.");
    }

    private boolean exists(String name) throws ServiceException {
        for (Building b : buildings.getAll()) {
            if (b.name().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    private void seed(BuildingPlan plan, Consumer<String> log) throws ServiceException {
        log.accept("\n" + plan.name());
        buildings.add(plan.name(), plan.address(), plan.roofAreaSqm());
        int buildingId = buildings.getAll().stream()
                .filter(b -> b.name().equals(plan.name())).findFirst().orElseThrow().id();

        for (TankPlan tank : plan.tanks()) {
            installations.add(buildingId, tank.capacityLiters(), tank.runoffCoefficient(), tank.installDate(),
                    tank.status());
            // The newest installation of this building is the one we just added.
            int installationId = installations.getAll().stream()
                    .filter(i -> i.buildingId() == buildingId)
                    .mapToInt(Installation::id).max().orElseThrow();
            log.accept("  Tank #" + installationId + " (" + tank.capacityLiters() + " L, "
                    + tank.status() + ")");

            for (Event e : tank.events()) {
                if (e.type().equals("RAIN")) {
                    RainfallService.Result r = rainfall.record(installationId, e.date(), e.amount());
                    log.accept("    " + e.date() + "  rain " + e.amount() + " mm -> collected "
                            + Validation.format(r.collectedLiters()) + " L, added "
                            + Validation.format(r.addedToTankLiters()) + " L, overflow "
                            + Validation.format(r.overflowLiters()) + " L, tank "
                            + Validation.format(r.newStoredLiters()) + " L");
                } else {
                    usage.withdraw(installationId, e.date(), e.amount(), e.purpose());
                    log.accept("    " + e.date() + "  used " + e.amount() + " L (" + e.purpose() + ")");
                }
            }
        }
    }
}
