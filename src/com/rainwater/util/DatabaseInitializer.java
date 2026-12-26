package com.rainwater.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.function.Consumer;

/**
 * Creates the database tables if they do not exist yet.
 * Safe to call every time the application starts.
 */
public class DatabaseInitializer {

    // Utility class: nobody should create an instance.
    private DatabaseInitializer() {
    }

    // The institution that uses this installation of the application (exactly one row, id = 1).
    // The application serves ONE institution per database; its details can be edited.
    private static final String CREATE_INSTITUTION = """
            CREATE TABLE IF NOT EXISTS institution (
                id             INTEGER PRIMARY KEY CHECK (id = 1),
                name           TEXT    NOT NULL,
                location       TEXT,
                contact_person TEXT,
                contact_email  TEXT,
                contact_phone  TEXT
            )
            """;

    /** Name of the placeholder institution created for databases that have none yet. */
    public static final String DEFAULT_INSTITUTION_NAME = "My Institution";

    // A building that owns one or more harvesting installations.
    private static final String CREATE_BUILDING = """
            CREATE TABLE IF NOT EXISTS building (
                id            INTEGER PRIMARY KEY AUTOINCREMENT,
                name          TEXT    NOT NULL UNIQUE,
                address       TEXT,
                roof_area_sqm REAL    NOT NULL CHECK (roof_area_sqm > 0)
            )
            """;

    // A rainwater harvesting system (tank + collection setup) installed on a building.
    private static final String CREATE_INSTALLATION = """
            CREATE TABLE IF NOT EXISTS installation (
                id                    INTEGER PRIMARY KEY AUTOINCREMENT,
                building_id           INTEGER NOT NULL,
                tank_capacity_liters  REAL    NOT NULL CHECK (tank_capacity_liters > 0),
                runoff_coefficient    REAL    NOT NULL DEFAULT 0.8
                                      CHECK (runoff_coefficient > 0 AND runoff_coefficient <= 1),
                install_date          TEXT    NOT NULL,
                status                TEXT    NOT NULL DEFAULT 'ACTIVE'
                                      CHECK (status IN ('ACTIVE', 'INACTIVE')),
                FOREIGN KEY (building_id) REFERENCES building(id) ON DELETE CASCADE
            )
            """;

    // Rainfall on a given day and the water we estimate it collected.
    private static final String CREATE_RAINFALL_RECORD = """
            CREATE TABLE IF NOT EXISTS rainfall_record (
                id                       INTEGER PRIMARY KEY AUTOINCREMENT,
                installation_id          INTEGER NOT NULL,
                record_date              TEXT    NOT NULL,
                rainfall_mm              REAL    NOT NULL CHECK (rainfall_mm >= 0),
                estimated_collected_liters REAL  NOT NULL CHECK (estimated_collected_liters >= 0),
                FOREIGN KEY (installation_id) REFERENCES installation(id) ON DELETE CASCADE
            )
            """;

    // A reading of how much water is in the tank on a given day.
    // Every reading is a NEW row; old readings are never overwritten, so history is kept.
    private static final String CREATE_STORAGE_RECORD = """
            CREATE TABLE IF NOT EXISTS storage_record (
                id               INTEGER PRIMARY KEY AUTOINCREMENT,
                installation_id  INTEGER NOT NULL,
                record_date      TEXT    NOT NULL,
                stored_liters    REAL    NOT NULL CHECK (stored_liters >= 0),
                FOREIGN KEY (installation_id) REFERENCES installation(id) ON DELETE CASCADE
            )
            """;

    // Each time water is taken out of the tank (withdrawal), and what it was used for.
    // Rows are only added, never changed, so the history is kept.
    private static final String CREATE_WATER_RECORD = """
            CREATE TABLE IF NOT EXISTS water_record (
                id               INTEGER PRIMARY KEY AUTOINCREMENT,
                installation_id  INTEGER NOT NULL,
                withdrawal_date  TEXT    NOT NULL,
                quantity_liters  REAL    NOT NULL CHECK (quantity_liters > 0),
                purpose          TEXT    NOT NULL,
                FOREIGN KEY (installation_id) REFERENCES installation(id) ON DELETE CASCADE
            )
            """;

    /** Receives the name of every completed set-up step (null = nobody listens). Only for tests. */
    private static volatile Consumer<String> stepListener;

    /**
     * Lets a test observe the set-up steps, for example to interrupt the upgrade in the middle
     * and check that nothing was saved. Pass null to stop listening. Not used by the application.
     */
    public static void setStepListener(Consumer<String> listener) {
        stepListener = listener;
    }

    private static void step(String name) {
        Consumer<String> listener = stepListener;
        if (listener != null) {
            listener.accept(name);
        }
    }

    /**
     * Creates the tables that are missing and upgrades databases made by earlier versions.
     * Parent tables come first because child tables refer to them through foreign keys.
     * Everything happens in ONE transaction: if anything fails, or the program is stopped in the
     * middle, the database stays exactly as it was and the next start simply tries again.
     */
    public static void initialize() throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.execute(CREATE_INSTITUTION);
                statement.execute(CREATE_BUILDING);
                statement.execute(CREATE_INSTALLATION);
                statement.execute(CREATE_RAINFALL_RECORD);
                statement.execute(CREATE_STORAGE_RECORD);
                statement.execute(CREATE_WATER_RECORD);
                step("tables");
                migrate(connection);
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    /**
     * Additions to databases created by earlier versions. Columns are only ADDED, never
     * dropped, and no table is ever recreated, so existing data is kept. Every step checks first
     * whether it is still needed, so running it again changes nothing. Runs inside the
     * transaction of initialize().
     */
    private static void migrate(Connection connection) throws SQLException {
        // Phase 2: water that did not fit in the tank when this rainfall was recorded.
        addColumnIfMissing(connection, "rainfall_record", "overflow_liters", "REAL NOT NULL DEFAULT 0");
        // Phase 2: short text explaining why the storage level changed, e.g. "Rainfall +8,000.00 L".
        addColumnIfMissing(connection, "storage_record", "note", "TEXT");
        step("phase2-columns");

        // Institution version: the single institution row (a neutral placeholder; a fresh
        // installation replaces it with the demonstration institution during the first run).
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO institution (id, name, location) VALUES (1, ?, '')")) {
            ps.setString(1, DEFAULT_INSTITUTION_NAME);
            ps.executeUpdate();
        }
        // Every building belongs to the institution. A column added with REFERENCES must
        // start as NULL in SQLite, so existing buildings are linked right afterwards.
        step("institution-row");
        addColumnIfMissing(connection, "building", "institution_id", "INTEGER REFERENCES institution(id)");
        step("institution-column");
        // Link every building without a valid institution: new NULL columns, and (repair)
        // any reference to an institution that does not exist.
        try (Statement st = connection.createStatement()) {
            st.executeUpdate("UPDATE building SET institution_id = 1 WHERE institution_id IS NULL "
                    + "OR institution_id NOT IN (SELECT id FROM institution)");
        }
        step("buildings-linked");
        // Water demand per building: litres per day (0 = not configured yet) ...
        addColumnIfMissing(connection, "building", "daily_demand_liters",
                "REAL NOT NULL DEFAULT 0 CHECK (daily_demand_liters >= 0)");
        // ... the number of days of demand to keep in reserve ...
        addColumnIfMissing(connection, "building", "reserve_days",
                "INTEGER NOT NULL DEFAULT 7 CHECK (reserve_days BETWEEN 1 AND 365)");
        // ... what the building is used for (academic, hostel, laboratory, ...) ...
        addColumnIfMissing(connection, "building", "demand_context", "TEXT");
        // ... and whether water can be moved to or from it by an existing pipe or tanker
        // arrangement (1). Only then may the planning module suggest a transfer.
        addColumnIfMissing(connection, "building", "sharing_available",
                "INTEGER NOT NULL DEFAULT 0 CHECK (sharing_available IN (0, 1))");
        step("demand-columns");
    }

    private static void addColumnIfMissing(Connection connection, String table, String column,
                                           String definition) throws SQLException {
        boolean exists = false;
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("name"))) {
                    exists = true;
                }
            }
        }
        if (!exists) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
            }
        }
    }
}
