package com.rainwater;

import com.rainwater.model.Building;
import com.rainwater.model.Installation;
import com.rainwater.service.BuildingService;
import com.rainwater.service.FirstRunService;
import com.rainwater.service.InstallationService;
import com.rainwater.service.InstitutionService;
import com.rainwater.service.RainfallService;
import com.rainwater.service.ServiceException;
import com.rainwater.service.Validation;
import com.rainwater.service.WaterUsageService;
import com.rainwater.util.DatabaseInitializer;

import java.io.File;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/**
 * Sample data for demonstrations: the demonstration institution, RNS Institute of Technology
 * (RNSIT), Bengaluru, with 17 of its campus buildings, their water demand, tanks, rainfall and
 * withdrawals. The building NAMES follow the RNSIT campus; roof areas, tank capacities, daily
 * demands, reserve periods, sharing arrangements and all records are ILLUSTRATIVE ASSUMPTIONS for
 * demonstration, not measurements of RNSIT's real infrastructure. The sister institutions on the
 * same campus (RNS First Grade College, RNS PU College, RNS International School) are separate
 * institutions and are deliberately not included. See the README for the assumptions.
 *
 * It is used in two ways:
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
 * - A building whose name already exists is skipped together
 *   with its installations and records, so running the seeder again adds nothing new.
 * - The demonstration institution profile only replaces the neutral placeholder profile.
 * - Nothing is ever deleted or changed.
 * - The whole seeding is atomic: either all demo records are saved, or none.
 */
public class DemoDataSeeder {

    /** A withdrawal from a tank. */
    private record Event(String date, String liters, String purpose) {
        static Event use(String date, String liters, String purpose) {
            return new Event(date, liters, purpose);
        }
    }

    /** One tank; an ACTIVE tank records every campus rainfall event from its installation date on. */
    private record TankPlan(String capacityLiters, String runoffCoefficient, String installDate, String status,
                            List<Event> withdrawals) {
    }

    private record BuildingPlan(String name, String use, String roofAreaSqm, String dailyDemand,
                                String reserveDays, boolean sharing, List<TankPlan> tanks) {
    }

    /** The demonstration institution. Any other institution can replace it on the Institution screen. */
    static final String DEMO_INSTITUTION = "RNS Institute of Technology (RNSIT)";
    static final String DEMO_LOCATION = "Dr. Vishnuvardhan Road, Channasandra, Bengaluru, Karnataka";

    /**
     * Rainfall on the campus (mm). All buildings stand on the same campus, so every active tank
     * records the same rain days (illustrative values, June to December 2026).
     */
    private static final String[][] CAMPUS_RAIN = {
            {"2026-06-14", "18"}, {"2026-06-28", "22"}, {"2026-07-15", "18"}, {"2026-08-15", "30"},
            {"2026-09-25", "14"}, {"2026-10-05", "12"}, {"2026-10-12", "14"}, {"2026-10-20", "20"},
            {"2026-10-28", "22"}, {"2026-11-03", "18"}, {"2026-11-10", "20"}, {"2026-11-15", "16"},
            {"2026-11-19", "14"}, {"2026-11-22", "18"}, {"2026-11-26", "20"}, {"2026-11-29", "24"},
            {"2026-12-03", "12"}, {"2026-12-06", "16"}, {"2026-12-10", "10"}, {"2026-12-14", "15"}};

    /*
     * The 17 buildings. Withdrawals are listed in date order (the application requires this) and
     * were chosen so that Smart Water Planning shows every situation at the end of the data
     * (stored water vs. required reserve = daily demand x reserve days):
     * - below reserve:      Computer Science & IT Block, EEE Block, MCA Department Building,
     *                       Boys' Hostel Block 2, Mechanical Engineering Block (also capacity short)
     * - reserve achieved:   Computer Science New Block, Civil Engineering Block, RNS School of
     *                       Architecture, Central Library, Girls' Hostel Block
     * - surplus:            ECE Block, MBA and Research Centre, RNSIT Admin Block,
     *                       Dr. R.N. Shetty Auditorium, Boys' Hostel Block 1
     * - low storage:        Food Court and Cafeteria, Boys' Hostel Block 3 (also capacity short)
     * - too few withdrawals for a historical estimate: MCA Department Building, Dr. R.N. Shetty Auditorium
     * Buildings marked true have a (assumed) water-sharing arrangement.
     */
    private static final List<BuildingPlan> PLANS = List.of(
            new BuildingPlan("Computer Science & IT Block", "Academic", "1200", "2000", "7", true,
                    List.of(new TankPlan("25000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "21200", "Toilet flushing"),
                            Event.use("2026-08-05", "18800", "Cleaning"),
                            Event.use("2026-09-05", "21200", "Toilet flushing"),
                            Event.use("2026-10-08", "21200", "Cleaning"),
                            Event.use("2026-10-24", "11200", "Toilet flushing"),
                            Event.use("2026-11-06", "9100", "Cleaning"),
                            Event.use("2026-11-13", "4900", "Toilet flushing"),
                            Event.use("2026-11-20", "14000", "Cleaning"),
                            Event.use("2026-11-23", "6000", "Toilet flushing"),
                            Event.use("2026-11-27", "8000", "Cleaning"),
                            Event.use("2026-11-30", "6000", "Toilet flushing"),
                            Event.use("2026-12-04", "8000", "Cleaning"),
                            Event.use("2026-12-07", "6000", "Toilet flushing"),
                            Event.use("2026-12-11", "8000", "Cleaning"),
                            Event.use("2026-12-15", "8000", "Toilet flushing"),
                            Event.use("2026-12-18", "8600", "Cleaning"))))),
            new BuildingPlan("Computer Science New Block", "Academic", "1000", "1500", "7", true,
                    List.of(new TankPlan("20000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "17000", "Toilet flushing"),
                            Event.use("2026-08-05", "15500", "Cleaning"),
                            Event.use("2026-09-05", "16200", "Toilet flushing"),
                            Event.use("2026-10-08", "17000", "Cleaning"),
                            Event.use("2026-10-24", "8400", "Toilet flushing"),
                            Event.use("2026-11-06", "6800", "Cleaning"),
                            Event.use("2026-11-13", "3600", "Toilet flushing"),
                            Event.use("2026-11-20", "10500", "Cleaning"),
                            Event.use("2026-11-23", "4500", "Toilet flushing"),
                            Event.use("2026-11-27", "6000", "Cleaning"),
                            Event.use("2026-11-30", "4500", "Toilet flushing"),
                            Event.use("2026-12-04", "6000", "Cleaning"),
                            Event.use("2026-12-07", "4500", "Toilet flushing"),
                            Event.use("2026-12-11", "6000", "Cleaning"),
                            Event.use("2026-12-15", "6000", "Toilet flushing"),
                            Event.use("2026-12-18", "2800", "Cleaning"))))),
            new BuildingPlan("ECE Block", "Academic and laboratories", "1100", "1600", "7", false,
                    List.of(new TankPlan("20000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "17000", "Toilet flushing"),
                            Event.use("2026-08-05", "16800", "Laboratory use"),
                            Event.use("2026-09-05", "17000", "Toilet flushing"),
                            Event.use("2026-10-08", "17000", "Laboratory use"),
                            Event.use("2026-10-24", "8900", "Toilet flushing"),
                            Event.use("2026-11-06", "7200", "Laboratory use"),
                            Event.use("2026-11-13", "3900", "Toilet flushing"),
                            Event.use("2026-11-20", "6100", "Laboratory use"),
                            Event.use("2026-11-23", "2600", "Toilet flushing"),
                            Event.use("2026-11-27", "3500", "Laboratory use"),
                            Event.use("2026-11-30", "2600", "Toilet flushing"),
                            Event.use("2026-12-04", "3500", "Laboratory use"),
                            Event.use("2026-12-07", "2600", "Toilet flushing"),
                            Event.use("2026-12-11", "3500", "Laboratory use"),
                            Event.use("2026-12-15", "3500", "Toilet flushing"),
                            Event.use("2026-12-18", "500", "Laboratory use"))))),
            new BuildingPlan("EEE Block", "Academic and laboratories", "900", "1200", "7", false,
                    List.of(new TankPlan("15000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "12700", "Toilet flushing"),
                            Event.use("2026-08-05", "12700", "Laboratory use"),
                            Event.use("2026-09-05", "12700", "Toilet flushing"),
                            Event.use("2026-10-08", "12700", "Laboratory use"),
                            Event.use("2026-10-24", "6700", "Toilet flushing"),
                            Event.use("2026-11-06", "5400", "Laboratory use"),
                            Event.use("2026-11-13", "2900", "Toilet flushing"),
                            Event.use("2026-11-20", "8400", "Laboratory use"),
                            Event.use("2026-11-23", "3600", "Toilet flushing"),
                            Event.use("2026-11-27", "4800", "Laboratory use"),
                            Event.use("2026-11-30", "3600", "Toilet flushing"),
                            Event.use("2026-12-04", "4800", "Laboratory use"),
                            Event.use("2026-12-07", "3600", "Toilet flushing"),
                            Event.use("2026-12-11", "4800", "Laboratory use"),
                            Event.use("2026-12-15", "4800", "Toilet flushing"),
                            Event.use("2026-12-18", "5200", "Laboratory use"))))),
            new BuildingPlan("Mechanical Engineering Block", "Laboratory and workshops", "1400", "3000", "7", true,
                    List.of(new TankPlan("18000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "15300", "Workshop use"),
                            Event.use("2026-08-05", "15300", "Toilet flushing"),
                            Event.use("2026-09-05", "15300", "Workshop use"),
                            Event.use("2026-10-08", "15300", "Toilet flushing"),
                            Event.use("2026-10-24", "15300", "Workshop use"),
                            Event.use("2026-11-06", "13600", "Toilet flushing"),
                            Event.use("2026-11-13", "7300", "Workshop use"),
                            Event.use("2026-11-20", "7300", "Toilet flushing"),
                            Event.use("2026-11-23", "3100", "Workshop use"),
                            Event.use("2026-11-27", "4200", "Toilet flushing"),
                            Event.use("2026-11-30", "3100", "Workshop use"),
                            Event.use("2026-12-04", "4200", "Toilet flushing"),
                            Event.use("2026-12-07", "3100", "Workshop use"),
                            Event.use("2026-12-11", "4200", "Toilet flushing"),
                            Event.use("2026-12-15", "4200", "Workshop use"),
                            Event.use("2026-12-18", "300", "Toilet flushing"))))),
            new BuildingPlan("Civil Engineering Block", "Laboratory", "1000", "1800", "7", false,
                    List.of(new TankPlan("20000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "17000", "Laboratory use"),
                            Event.use("2026-08-05", "15500", "Toilet flushing"),
                            Event.use("2026-09-05", "17000", "Laboratory use"),
                            Event.use("2026-10-08", "17000", "Toilet flushing"),
                            Event.use("2026-10-24", "10000", "Laboratory use"),
                            Event.use("2026-11-06", "8100", "Toilet flushing"),
                            Event.use("2026-11-13", "4400", "Laboratory use"),
                            Event.use("2026-11-20", "11300", "Toilet flushing"),
                            Event.use("2026-11-23", "4800", "Laboratory use"),
                            Event.use("2026-11-27", "6400", "Toilet flushing"),
                            Event.use("2026-11-30", "4800", "Laboratory use"),
                            Event.use("2026-12-04", "6400", "Toilet flushing"),
                            Event.use("2026-12-07", "4800", "Laboratory use"),
                            Event.use("2026-12-11", "6400", "Toilet flushing"),
                            Event.use("2026-12-15", "6400", "Laboratory use"),
                            Event.use("2026-12-18", "600", "Toilet flushing"))))),
            new BuildingPlan("MBA and Research Centre", "Academic", "700", "600", "7", true,
                    List.of(new TankPlan("12000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "7100", "Toilet flushing"),
                            Event.use("2026-08-05", "6500", "Gardening"),
                            Event.use("2026-09-05", "6500", "Toilet flushing"),
                            Event.use("2026-10-08", "6900", "Gardening"),
                            Event.use("2026-10-24", "3300", "Toilet flushing"),
                            Event.use("2026-11-06", "2700", "Gardening"),
                            Event.use("2026-11-13", "1400", "Toilet flushing"),
                            Event.use("2026-11-20", "4200", "Gardening"),
                            Event.use("2026-11-23", "1800", "Toilet flushing"),
                            Event.use("2026-11-27", "2400", "Gardening"),
                            Event.use("2026-11-30", "1800", "Toilet flushing"),
                            Event.use("2026-12-04", "2400", "Gardening"),
                            Event.use("2026-12-07", "1800", "Toilet flushing"),
                            Event.use("2026-12-11", "2400", "Gardening"),
                            Event.use("2026-12-15", "2400", "Toilet flushing"),
                            Event.use("2026-12-18", "600", "Gardening"))))),
            new BuildingPlan("MCA Department Building", "Academic", "500", "500", "7", false,
                    List.of(new TankPlan("8000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-08-05", "6800", "Toilet flushing"),
                            Event.use("2026-10-08", "6800", "Toilet flushing"),
                            Event.use("2026-11-24", "6800", "Toilet flushing"),
                            Event.use("2026-12-18", "5400", "Toilet flushing"))))),
            new BuildingPlan("RNS School of Architecture", "Academic and studios", "900", "900", "7", false,
                    List.of(new TankPlan("15000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "10700", "Studio cleaning"),
                            Event.use("2026-08-05", "9700", "Toilet flushing"),
                            Event.use("2026-09-05", "9700", "Studio cleaning"),
                            Event.use("2026-10-08", "10300", "Toilet flushing"),
                            Event.use("2026-10-24", "5000", "Studio cleaning"),
                            Event.use("2026-11-06", "4000", "Toilet flushing"),
                            Event.use("2026-11-13", "2200", "Studio cleaning"),
                            Event.use("2026-11-20", "6300", "Toilet flushing"),
                            Event.use("2026-11-23", "2700", "Studio cleaning"),
                            Event.use("2026-11-27", "3600", "Toilet flushing"),
                            Event.use("2026-11-30", "2700", "Studio cleaning"),
                            Event.use("2026-12-04", "3600", "Toilet flushing"),
                            Event.use("2026-12-07", "2700", "Studio cleaning"),
                            Event.use("2026-12-11", "3600", "Toilet flushing"),
                            Event.use("2026-12-15", "3600", "Studio cleaning"),
                            Event.use("2026-12-18", "4600", "Toilet flushing"))))),
            new BuildingPlan("RNSIT Admin Block", "Administrative", "900", "700", "7", true,
                    List.of(new TankPlan("15000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "8300", "Toilet flushing"),
                            Event.use("2026-08-05", "7500", "Gardening"),
                            Event.use("2026-09-05", "7500", "Toilet flushing"),
                            Event.use("2026-10-08", "8000", "Gardening"),
                            Event.use("2026-10-24", "3900", "Toilet flushing"),
                            Event.use("2026-11-06", "3100", "Gardening"),
                            Event.use("2026-11-13", "1700", "Toilet flushing"),
                            Event.use("2026-11-20", "4900", "Gardening"),
                            Event.use("2026-11-23", "2100", "Toilet flushing"),
                            Event.use("2026-11-27", "2800", "Gardening"),
                            Event.use("2026-11-30", "2100", "Toilet flushing"),
                            Event.use("2026-12-04", "2800", "Gardening"),
                            Event.use("2026-12-07", "2100", "Toilet flushing"),
                            Event.use("2026-12-11", "2800", "Gardening"),
                            Event.use("2026-12-15", "2800", "Toilet flushing"),
                            Event.use("2026-12-18", "2700", "Gardening"))))),
            new BuildingPlan("Central Library", "Library", "800", "400", "10", true,
                    List.of(new TankPlan("10000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "4700", "Cleaning"),
                            Event.use("2026-08-05", "4300", "Toilet flushing"),
                            Event.use("2026-09-05", "4300", "Cleaning"),
                            Event.use("2026-10-08", "4600", "Toilet flushing"),
                            Event.use("2026-10-24", "2200", "Cleaning"),
                            Event.use("2026-11-06", "1800", "Toilet flushing"),
                            Event.use("2026-11-13", "900", "Cleaning"),
                            Event.use("2026-11-20", "2800", "Toilet flushing"),
                            Event.use("2026-11-23", "1200", "Cleaning"),
                            Event.use("2026-11-27", "1600", "Toilet flushing"),
                            Event.use("2026-11-30", "1200", "Cleaning"),
                            Event.use("2026-12-04", "1600", "Toilet flushing"),
                            Event.use("2026-12-07", "1200", "Cleaning"),
                            Event.use("2026-12-11", "1600", "Toilet flushing"),
                            Event.use("2026-12-15", "1600", "Cleaning"),
                            Event.use("2026-12-18", "4200", "Toilet flushing"))))),
            new BuildingPlan("Dr. R.N. Shetty Auditorium", "Auditorium", "1800", "500", "14", true,
                    List.of(new TankPlan("30000", "0.85", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-08-05", "11300", "Cleaning"),
                            Event.use("2026-10-08", "11200", "Cleaning"),
                            Event.use("2026-11-24", "23500", "Cleaning"),
                            Event.use("2026-12-18", "4000", "Cleaning"))))),
            new BuildingPlan("Food Court and Cafeteria", "Canteen", "600", "2500", "3", true,
                    List.of(new TankPlan("10000", "0.80", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "8500", "Kitchen cleaning"),
                            Event.use("2026-08-05", "8500", "Dish washing"),
                            Event.use("2026-09-05", "8500", "Kitchen cleaning"),
                            Event.use("2026-10-08", "8500", "Dish washing"),
                            Event.use("2026-10-24", "8500", "Kitchen cleaning"),
                            Event.use("2026-11-06", "8500", "Dish washing"),
                            Event.use("2026-11-13", "6100", "Kitchen cleaning"),
                            Event.use("2026-11-20", "8500", "Dish washing"),
                            Event.use("2026-11-23", "5200", "Kitchen cleaning"),
                            Event.use("2026-11-27", "7000", "Dish washing"),
                            Event.use("2026-11-30", "5200", "Kitchen cleaning"),
                            Event.use("2026-12-04", "7000", "Dish washing"),
                            Event.use("2026-12-07", "5200", "Kitchen cleaning"),
                            Event.use("2026-12-11", "7000", "Dish washing"),
                            Event.use("2026-12-15", "7000", "Kitchen cleaning"),
                            Event.use("2026-12-18", "1600", "Dish washing"))))),
            new BuildingPlan("Boys' Hostel Block 1", "Hostel / residential", "1200", "4000", "5", true,
                    List.of(new TankPlan("50000", "0.80", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "32600", "Toilet flushing"),
                            Event.use("2026-08-05", "19600", "Laundry"),
                            Event.use("2026-09-05", "27400", "Toilet flushing"),
                            Event.use("2026-10-08", "25300", "Laundry"),
                            Event.use("2026-10-24", "22400", "Toilet flushing"),
                            Event.use("2026-11-06", "18200", "Laundry"),
                            Event.use("2026-11-13", "9800", "Toilet flushing"),
                            Event.use("2026-11-20", "25200", "Laundry"),
                            Event.use("2026-11-23", "10800", "Toilet flushing"),
                            Event.use("2026-11-27", "14400", "Laundry"),
                            Event.use("2026-11-30", "10800", "Toilet flushing"),
                            Event.use("2026-12-04", "14400", "Laundry"),
                            Event.use("2026-12-07", "10800", "Toilet flushing"),
                            Event.use("2026-12-11", "14400", "Laundry"),
                            Event.use("2026-12-15", "14400", "Toilet flushing"),
                            Event.use("2026-12-18", "400", "Laundry"))),
                    // an older tank that is no longer used: INACTIVE, never counted as available storage
                    new TankPlan("10000", "0.80", "2026-01-15", "INACTIVE", List.of()))),
            new BuildingPlan("Boys' Hostel Block 2", "Hostel / residential", "1100", "3800", "5", true,
                    List.of(new TankPlan("40000", "0.80", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "29900", "Toilet flushing"),
                            Event.use("2026-08-05", "17900", "Laundry"),
                            Event.use("2026-09-05", "25100", "Toilet flushing"),
                            Event.use("2026-10-08", "23300", "Laundry"),
                            Event.use("2026-10-24", "21200", "Toilet flushing"),
                            Event.use("2026-11-06", "17200", "Laundry"),
                            Event.use("2026-11-13", "9300", "Toilet flushing"),
                            Event.use("2026-11-20", "26600", "Laundry"),
                            Event.use("2026-11-23", "11400", "Toilet flushing"),
                            Event.use("2026-11-27", "15200", "Laundry"),
                            Event.use("2026-11-30", "11400", "Toilet flushing"),
                            Event.use("2026-12-04", "15200", "Laundry"),
                            Event.use("2026-12-07", "11400", "Toilet flushing"),
                            Event.use("2026-12-11", "15200", "Laundry"),
                            Event.use("2026-12-15", "15200", "Toilet flushing"),
                            Event.use("2026-12-18", "7200", "Laundry"))))),
            new BuildingPlan("Boys' Hostel Block 3", "Hostel / residential", "1000", "3600", "7", false,
                    List.of(new TankPlan("25000", "0.80", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "21200", "Toilet flushing"),
                            Event.use("2026-08-05", "15400", "Laundry"),
                            Event.use("2026-09-05", "21200", "Toilet flushing"),
                            Event.use("2026-10-08", "20900", "Laundry"),
                            Event.use("2026-10-24", "20100", "Toilet flushing"),
                            Event.use("2026-11-06", "16300", "Laundry"),
                            Event.use("2026-11-13", "8800", "Toilet flushing"),
                            Event.use("2026-11-20", "21200", "Laundry"),
                            Event.use("2026-11-23", "10200", "Toilet flushing"),
                            Event.use("2026-11-27", "13600", "Laundry"),
                            Event.use("2026-11-30", "10200", "Toilet flushing"),
                            Event.use("2026-12-04", "13600", "Laundry"),
                            Event.use("2026-12-07", "10200", "Toilet flushing"),
                            Event.use("2026-12-11", "13600", "Laundry"),
                            Event.use("2026-12-15", "13600", "Toilet flushing"),
                            Event.use("2026-12-18", "1200", "Laundry"))))),
            new BuildingPlan("Girls' Hostel Block", "Hostel / residential", "1300", "3500", "5", true,
                    List.of(new TankPlan("50000", "0.80", "2026-01-15", "ACTIVE", List.of(
                            Event.use("2026-07-05", "35300", "Toilet flushing"),
                            Event.use("2026-08-05", "21200", "Laundry"),
                            Event.use("2026-09-05", "29700", "Toilet flushing"),
                            Event.use("2026-10-08", "27500", "Laundry"),
                            Event.use("2026-10-24", "19600", "Toilet flushing"),
                            Event.use("2026-11-06", "15900", "Laundry"),
                            Event.use("2026-11-13", "8500", "Toilet flushing"),
                            Event.use("2026-11-20", "24500", "Laundry"),
                            Event.use("2026-11-23", "10500", "Toilet flushing"),
                            Event.use("2026-11-27", "14000", "Laundry"),
                            Event.use("2026-11-30", "10500", "Toilet flushing"),
                            Event.use("2026-12-04", "14000", "Laundry"),
                            Event.use("2026-12-07", "10500", "Toilet flushing"),
                            Event.use("2026-12-11", "14000", "Laundry"),
                            Event.use("2026-12-15", "14000", "Toilet flushing"),
                            Event.use("2026-12-18", "17000", "Laundry")))))
);

    private final BuildingService buildings = new BuildingService();
    private final InstallationService installations = new InstallationService();
    private final RainfallService rainfall = new RainfallService();
    private final WaterUsageService usage = new WaterUsageService();
    private final InstitutionService institution = new InstitutionService();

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
        // The demonstration institution replaces only the neutral placeholder profile, never a
        // profile the user has entered.
        if (institution.isPlaceholder()) {
            institution.update(DEMO_INSTITUTION, DEMO_LOCATION, "Facilities Office", "", "");
            log.accept("Institution: " + DEMO_INSTITUTION);
        }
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
        buildings.add(plan.name(), "", plan.roofAreaSqm(), plan.dailyDemand(), plan.reserveDays(),
                plan.use(), plan.sharing());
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
            if (!Installation.ACTIVE.equals(tank.status())) {
                continue; // rainfall can only be recorded for active tanks
            }

            // The campus rain days and the tank's withdrawals, merged in date order (rain first).
            List<String[]> events = new ArrayList<>();
            for (String[] rain : CAMPUS_RAIN) {
                if (rain[0].compareTo(tank.installDate()) >= 0) {
                    events.add(new String[]{rain[0], "0", rain[1], null});
                }
            }
            for (Event e : tank.withdrawals()) {
                events.add(new String[]{e.date(), "1", e.liters(), e.purpose()});
            }
            events.sort(Comparator.comparing((String[] e) -> e[0]).thenComparing(e -> e[1]));

            for (String[] e : events) {
                if (e[1].equals("0")) {
                    RainfallService.Result r = rainfall.record(installationId, e[0], e[2]);
                    log.accept("    " + e[0] + "  rain " + e[2] + " mm -> collected "
                            + Validation.format(r.collectedLiters()) + " L, added "
                            + Validation.format(r.addedToTankLiters()) + " L, overflow "
                            + Validation.format(r.overflowLiters()) + " L, tank "
                            + Validation.format(r.newStoredLiters()) + " L");
                } else {
                    usage.withdraw(installationId, e[0], e[2], e[3]);
                    log.accept("    " + e[0] + "  used " + e[2] + " L (" + e[3] + ")");
                }
            }
        }
    }
}
