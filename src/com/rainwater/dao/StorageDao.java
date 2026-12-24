package com.rainwater.dao;

import com.rainwater.model.StorageRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL for the storage_record table. Each change adds a NEW row; old rows are never updated.
 * The newest row (highest id) of an installation is its current storage level.
 */
public class StorageDao {

    private static final String SELECT = "SELECT s.id, s.installation_id, " + InstallationDao.LABEL_SQL
            + " AS label, s.record_date, s.stored_liters, s.note FROM storage_record s "
            + "JOIN installation i ON i.id = s.installation_id JOIN building b ON b.id = i.building_id ";

    public void insert(Connection c, StorageRecord r) throws SQLException {
        String sql = "INSERT INTO storage_record (installation_id, record_date, stored_liters, note) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, r.installationId());
            ps.setString(2, r.recordDate().toString());
            ps.setDouble(3, r.storedLiters());
            ps.setString(4, r.note());
            ps.executeUpdate();
        }
    }

    /** The latest storage record of an installation, or null if the tank has never held water. */
    public StorageRecord findCurrent(Connection c, int installationId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                SELECT + "WHERE s.installation_id = ? ORDER BY s.id DESC LIMIT 1")) {
            ps.setInt(1, installationId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** Litres currently in the tank (0 if there is no storage record yet). */
    public double currentLiters(Connection c, int installationId) throws SQLException {
        StorageRecord current = findCurrent(c, installationId);
        return current == null ? 0.0 : current.storedLiters();
    }

    /** Full history of one installation, newest first. */
    public List<StorageRecord> findHistory(Connection c, int installationId) throws SQLException {
        List<StorageRecord> list = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE s.installation_id = ? ORDER BY s.id DESC")) {
            ps.setInt(1, installationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    private StorageRecord map(ResultSet rs) throws SQLException {
        return new StorageRecord(rs.getInt("id"), rs.getInt("installation_id"), rs.getString("label"),
                LocalDate.parse(rs.getString("record_date")), rs.getDouble("stored_liters"), rs.getString("note"));
    }
}
