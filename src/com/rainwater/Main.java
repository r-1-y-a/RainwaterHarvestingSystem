package com.rainwater;

import com.rainwater.util.DatabaseConnection;
import com.rainwater.util.DatabaseInitializer;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Application entry point.
 * For now it only initialises the database and prints a check.
 * Later it will also launch the Swing interface.
 */
public class Main {

    public static void main(String[] args) {
        try {
            DatabaseInitializer.initialize();
            System.out.println("Database initialised.");
            printDatabaseCheck();
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
        }
    }

    /** Temporary test code: lists the tables and shows whether foreign keys are enforced. */
    private static void printDatabaseCheck() throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             Statement statement = connection.createStatement()) {

            try (ResultSet rs = statement.executeQuery("PRAGMA foreign_keys")) {
                System.out.println("Foreign keys enabled: " + (rs.getInt(1) == 1));
            }

            System.out.println("Tables:");
            try (ResultSet rs = statement.executeQuery(
                    "SELECT name FROM sqlite_master WHERE type = 'table' "
                            + "AND name NOT LIKE 'sqlite_%' ORDER BY name")) {
                while (rs.next()) {
                    System.out.println("  - " + rs.getString("name"));
                }
            }
        }
    }
}
