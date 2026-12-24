package com.rainwater.util;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Creates the database tables if they do not exist yet.
 * Safe to call every time the application starts.
 */
public class DatabaseInitializer {

    // Utility class: nobody should create an instance.
    private DatabaseInitializer() {
    }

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

    /**
     * Creates all tables. Parent tables come first because child tables
     * refer to them through foreign keys.
     */
    public static void initialize() throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(CREATE_BUILDING);
            statement.execute(CREATE_INSTALLATION);
            statement.execute(CREATE_RAINFALL_RECORD);
            statement.execute(CREATE_STORAGE_RECORD);
            statement.execute(CREATE_WATER_RECORD);
            migrate(connection);
        }
    }

    /**
     * Phase 2 additions to databases created in Phase 1. Columns are only ADDED, never
     * dropped, so existing data is kept. Safe to run on every start.
     */
    private static void migrate(Connection connection) throws SQLException {
        // Water that did not fit in the tank when this rainfall was recorded.
        addColumnIfMissing(connection, "rainfall_record", "overflow_liters", "REAL NOT NULL DEFAULT 0");
        // Short text explaining why the storage level changed, e.g. "Rainfall +8,000.00 L".
        addColumnIfMissing(connection, "storage_record", "note", "TEXT");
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
