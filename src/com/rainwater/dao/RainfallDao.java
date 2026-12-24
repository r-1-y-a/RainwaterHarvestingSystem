package com.rainwater.dao;

import com.rainwater.model.RainfallRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** SQL for the rainfall_record table. Records are only inserted and read, never changed. */
public class RainfallDao {

    public void insert(Connection c, RainfallRecord r) throws SQLException {
        String sql = "INSERT INTO rainfall_record (installation_id, record_date, rainfall_mm, "
                + "estimated_collected_liters, overflow_liters) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, r.installationId());
            ps.setString(2, r.recordDate().toString());
            ps.setDouble(3, r.rainfallMm());
            ps.setDouble(4, r.estimatedCollectedLiters());
            ps.setDouble(5, r.overflowLiters());
            ps.executeUpdate();
        }
    }

    /** All records, newest first. */
    public List<RainfallRecord> findAll(Connection c) throws SQLException {
        List<RainfallRecord> list = new ArrayList<>();
        String sql = "SELECT r.id, r.installation_id, " + InstallationDao.LABEL_SQL + " AS label, r.record_date, "
                + "r.rainfall_mm, r.estimated_collected_liters, r.overflow_liters "
                + "FROM rainfall_record r JOIN installation i ON i.id = r.installation_id "
                + "JOIN building b ON b.id = i.building_id ORDER BY r.record_date DESC, r.id DESC";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new RainfallRecord(rs.getInt("id"), rs.getInt("installation_id"), rs.getString("label"),
                        LocalDate.parse(rs.getString("record_date")), rs.getDouble("rainfall_mm"),
                        rs.getDouble("estimated_collected_liters"), rs.getDouble("overflow_liters")));
            }
        }
        return list;
    }
}
