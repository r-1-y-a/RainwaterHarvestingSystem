package com.rainwater.util;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Opens connections to the SQLite database file.
 * Every other class that needs the database calls getConnection().
 */
public class DatabaseConnection {

    // The database is a single file inside the "data" folder.
    // The path is relative, so run the app from the project root folder.
    private static final String DB_FOLDER = "data";
    private static final String DB_URL = "jdbc:sqlite:" + DB_FOLDER + "/rainwater.db";

    // Utility class: nobody should create an instance.
    private DatabaseConnection() {
    }

    /**
     * Opens a NEW connection to the database.
     * The caller must close it (best done with try-with-resources).
     * The database file is created automatically if it does not exist yet.
     */
    public static Connection getConnection() throws SQLException {
        // Make sure the "data" folder exists, otherwise SQLite cannot create the file.
        new File(DB_FOLDER).mkdirs();

        Connection connection = DriverManager.getConnection(DB_URL);

        // SQLite ignores foreign keys by default, and the setting is per connection,
        // so it must be switched on every time we connect.
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }
}
