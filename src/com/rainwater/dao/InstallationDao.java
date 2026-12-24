package com.rainwater.dao;

import com.rainwater.model.Installation;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** SQL for the installation table (joined with building for display data). */
public class InstallationDao {

    /** SQL text for a readable tank name; other DAOs reuse it in their joins (aliases i and b). */
    public static final String LABEL_SQL = "b.name || ' - Tank #' || i.id";

    private static final String SELECT =
            "SELECT i.id, i.building_id, b.name AS building_name, b.roof_area_sqm, "
                    + "i.tank_capacity_liters, i.runoff_coefficient, i.install_date, i.status "
                    + "FROM installation i JOIN building b ON b.id = i.building_id ";

    public void insert(Connection c, Installation i) throws SQLException {
        String sql = "INSERT INTO installation (building_id, tank_capacity_liters, runoff_coefficient, "
                + "install_date, status) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, i.buildingId());
            ps.setDouble(2, i.tankCapacityLiters());
            ps.setDouble(3, i.runoffCoefficient());
            ps.setString(4, i.installDate().toString());
            ps.setString(5, i.status());
            ps.executeUpdate();
        }
    }

    public int update(Connection c, Installation i) throws SQLException {
        String sql = "UPDATE installation SET building_id = ?, tank_capacity_liters = ?, "
                + "runoff_coefficient = ?, install_date = ?, status = ? WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, i.buildingId());
            ps.setDouble(2, i.tankCapacityLiters());
            ps.setDouble(3, i.runoffCoefficient());
            ps.setString(4, i.installDate().toString());
            ps.setString(5, i.status());
            ps.setInt(6, i.id());
            return ps.executeUpdate();
        }
    }

    /** Also removes the installation's rainfall, storage and water records (ON DELETE CASCADE). */
    public int delete(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM installation WHERE id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate();
        }
    }

    public List<Installation> findAll(Connection c) throws SQLException {
        List<Installation> list = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(SELECT + "ORDER BY i.id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    /** Returns null when there is no installation with this id. */
    public Installation findById(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE i.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public int countByBuilding(Connection c, int buildingId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM installation WHERE building_id = ?")) {
            ps.setInt(1, buildingId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.getInt(1);
            }
        }
    }

    /** Earliest date among the installation's rainfall and water records, or null if it has none. */
    public LocalDate earliestRecordDate(Connection c, int installationId) throws SQLException {
        String sql = "SELECT MIN(d) FROM (SELECT record_date AS d FROM rainfall_record WHERE installation_id = ? "
                + "UNION ALL SELECT withdrawal_date FROM water_record WHERE installation_id = ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, installationId);
            ps.setInt(2, installationId);
            try (ResultSet rs = ps.executeQuery()) {
                String d = rs.getString(1);
                return d == null ? null : LocalDate.parse(d);
            }
        }
    }

    private Installation map(ResultSet rs) throws SQLException {
        return new Installation(rs.getInt("id"), rs.getInt("building_id"), rs.getString("building_name"),
                rs.getDouble("roof_area_sqm"), rs.getDouble("tank_capacity_liters"),
                rs.getDouble("runoff_coefficient"), LocalDate.parse(rs.getString("install_date")),
                rs.getString("status"));
    }
}
