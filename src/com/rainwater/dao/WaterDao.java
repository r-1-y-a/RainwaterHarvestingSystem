package com.rainwater.dao;

import com.rainwater.model.WaterRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** SQL for the water_record table (withdrawals). Records are only inserted and read. */
public class WaterDao {

    public void insert(Connection c, WaterRecord w) throws SQLException {
        String sql = "INSERT INTO water_record (installation_id, withdrawal_date, quantity_liters, purpose) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, w.installationId());
            ps.setString(2, w.withdrawalDate().toString());
            ps.setDouble(3, w.quantityLiters());
            ps.setString(4, w.purpose());
            ps.executeUpdate();
        }
    }

    /** All withdrawals, newest first. */
    public List<WaterRecord> findAll(Connection c) throws SQLException {
        List<WaterRecord> list = new ArrayList<>();
        String sql = "SELECT w.id, w.installation_id, " + InstallationDao.LABEL_SQL + " AS label, "
                + "w.withdrawal_date, w.quantity_liters, w.purpose FROM water_record w "
                + "JOIN installation i ON i.id = w.installation_id JOIN building b ON b.id = i.building_id "
                + "ORDER BY w.withdrawal_date DESC, w.id DESC";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new WaterRecord(rs.getInt("id"), rs.getInt("installation_id"), rs.getString("label"),
                        LocalDate.parse(rs.getString("withdrawal_date")), rs.getDouble("quantity_liters"),
                        rs.getString("purpose")));
            }
        }
        return list;
    }
}
