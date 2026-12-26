package com.rainwater;

import com.rainwater.model.Building;
import com.rainwater.service.BuildingService;
import com.rainwater.service.FirstRunService.Outcome;
import com.rainwater.service.ServiceException;
import com.rainwater.util.DatabaseConnection;
import com.rainwater.util.DatabaseInitializer;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tests for the automatic first-run demo data. Like AppTests, run it from an EMPTY temporary
 * folder (it writes data/rainwater.db there). See docs/testing.md.
 *
 *   inproc               scenarios that run inside one program (failure, retry, never re-seed)
 *   halt                 starts seeding, then kills the whole program in the middle (simulated crash)
 *   makeuser             creates a database that already contains one user-made building
 *   expect b i r s w v   checks the row counts (building, installation, rainfall, storage, water)
 *                        and the first-run marker (user_version)
 */
public class FirstRunTests {

    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else { failed++; System.out.println("FAIL  " + name); }
    }

    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "inproc" -> inProcess();
            case "halt" -> halt();
            case "makeuser" -> makeUser();
            case "expect" -> expect(args);
            default -> throw new IllegalArgumentException(args[0]);
        }
        if (!args[0].equals("halt")) {
            System.out.println(passed + " passed, " + failed + " failed");
            System.exit(failed == 0 ? 0 : 1);
        }
    }

    /** Reads "b i r s w version" straight from the database file, bypassing the application code. */
    static String state() throws Exception {
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement()) {
            StringBuilder sb = new StringBuilder();
            for (String t : new String[]{"building", "installation", "rainfall_record", "storage_record", "water_record"}) {
                try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM " + t)) { sb.append(rs.getInt(1)).append(' '); }
            }
            try (ResultSet rs = s.executeQuery("PRAGMA user_version")) { sb.append(rs.getInt(1)); }
            return sb.toString();
        }
    }

    static void expect(String[] a) throws Exception {
        String want = a[1] + " " + a[2] + " " + a[3] + " " + a[4] + " " + a[5] + " " + a[6];
        String got = state();
        check("database state is [" + want + "] (building installation rainfall storage water user_version), got [" + got + "]",
                want.equals(got));
    }

    static void makeUser() throws Exception {
        DatabaseInitializer.initialize();
        new BuildingService().add("My Own Building", "Somewhere", "120");
        check("user database prepared with one building and user_version 0", state().equals("1 0 0 0 0 0"));
    }

    /** Crash while seeding: the process dies at the 12th progress line, before the commit. */
    static void halt() throws Exception {
        DatabaseInitializer.initialize();
        AtomicInteger lines = new AtomicInteger();
        DemoDataSeeder.seedOnFirstRun(line -> {
            if (lines.incrementAndGet() == 12) {
                System.out.println("simulated crash after " + lines.get() + " steps");
                Runtime.getRuntime().halt(42); // no cleanup, no shutdown hooks: like pulling the plug
            }
        });
    }

    static void inProcess() throws Exception {
        DatabaseInitializer.initialize();
        check("new database is empty, marker 0", state().equals("0 0 0 0 0 0"));

        // 1. Failure in the middle of the seeding (after buildings, tanks and rainfall were already inserted)
        AtomicInteger lines = new AtomicInteger();
        try {
            DemoDataSeeder.seedOnFirstRun(line -> {
                if (lines.incrementAndGet() == 12) throw new IllegalStateException("injected failure");
            });
            check("injected failure should have propagated", false);
        } catch (IllegalStateException e) {
            check("failure during seeding propagates (" + e.getMessage() + ")", true);
        }
        check("after failure: NO partial data and marker still 0", state().equals("0 0 0 0 0 0"));

        // 2. A failure that is a normal ServiceException (e.g. a rule violated) rolls back as well
        AtomicInteger lines2 = new AtomicInteger();
        try {
            DemoDataSeeder.seedOnFirstRun(line -> {
                if (lines2.incrementAndGet() == 20) throw new RuntimeException(new ServiceException("injected"));
            });
        } catch (RuntimeException e) {
            check("second injected failure (later in the run)", true);
        }
        check("after 2nd failure: still empty, marker 0", state().equals("0 0 0 0 0 0"));

        // 3. Retry succeeds: all demo data present, marker set
        Outcome o = DemoDataSeeder.seedOnFirstRun(line -> { });
        check("retry after failure seeds everything", o == Outcome.SEEDED && state().equals("17 18 340 521 248 1"));

        // 4. Calling again does nothing
        Outcome again = DemoDataSeeder.seedOnFirstRun(line -> { });
        check("second call: ALREADY_DONE, no duplicates", again == Outcome.ALREADY_DONE && state().equals("17 18 340 521 248 1"));

        // 5. The user deletes everything: the demo data must NOT come back
        BuildingService bs = new BuildingService();
        for (Building b : bs.getAll()) bs.delete(b.id());
        check("all data deleted by the user", state().equals("0 0 0 0 0 1"));
        Outcome afterDelete = DemoDataSeeder.seedOnFirstRun(line -> { });
        check("after the user deleted everything, demo data is not re-added", afterDelete == Outcome.ALREADY_DONE && state().equals("0 0 0 0 0 1"));
    }
}
