package com.rainwater.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Remembers whether the first-run setup has already happened, using SQLite's built-in
 * "user_version" number stored in the database file header (0 in a brand-new database).
 * It needs no extra table, and a change to it is part of the transaction it is made in.
 */
public class AppStateDao {

    public int getUserVersion(Connection c) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("PRAGMA user_version")) {
            return rs.getInt(1);
        }
    }

    public void setUserVersion(Connection c, int version) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("PRAGMA user_version = " + version); // version is an int, so this is safe
        }
    }

    /** True if any of the five data tables contains at least one row. */
    public boolean hasAnyData(Connection c) throws SQLException {
        String sql = "SELECT EXISTS (SELECT 1 FROM building) OR EXISTS (SELECT 1 FROM installation) "
                + "OR EXISTS (SELECT 1 FROM rainfall_record) OR EXISTS (SELECT 1 FROM storage_record) "
                + "OR EXISTS (SELECT 1 FROM water_record)";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            return rs.getInt(1) == 1;
        }
    }
}
