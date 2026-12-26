package com.rainwater.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * Read-only queries for Smart Water Planning. The current level of a tank is its newest
 * storage record (highest id), exactly as everywhere else in the application, so every tank is
 * counted once.
 */
public class PlanningDao {

    /** Tank figures of one building. Inactive tanks are reported separately, never as available storage. */
    public record TankTotals(int activeTanks, double activeCapacityLiters, double activeStoredLiters,
                             int inactiveTanks, double inactiveStoredLiters, LocalDate earliestInstallDate) {

        public static final TankTotals NONE = new TankTotals(0, 0, 0, 0, 0, null);
    }

    /** Withdrawals of a building in a date range. */
    public record Withdrawals(int count, double liters) {
    }

    /** Tank figures for every building, by building id (buildings without tanks are missing). */
    public Map<Integer, TankTotals> tankTotalsByBuilding(Connection c) throws SQLException {
        String sql = "SELECT i.building_id, "
                + "SUM(CASE WHEN i.status = 'ACTIVE' THEN 1 ELSE 0 END), "
                + "COALESCE(SUM(CASE WHEN i.status = 'ACTIVE' THEN i.tank_capacity_liters END), 0.0), "
                + "COALESCE(SUM(CASE WHEN i.status = 'ACTIVE' THEN cur.stored_liters END), 0.0), "
                + "SUM(CASE WHEN i.status = 'ACTIVE' THEN 0 ELSE 1 END), "
                + "COALESCE(SUM(CASE WHEN i.status = 'ACTIVE' THEN 0 ELSE cur.stored_liters END), 0.0), "
                + "MIN(i.install_date) "
                + "FROM installation i LEFT JOIN storage_record cur ON cur.installation_id = i.id "
                + "AND cur.id = (SELECT MAX(s.id) FROM storage_record s WHERE s.installation_id = i.id) "
                + "GROUP BY i.building_id";
        Map<Integer, TankTotals> map = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getInt(1), new TankTotals(rs.getInt(2), rs.getDouble(3), rs.getDouble(4),
                        rs.getInt(5), rs.getDouble(6), LocalDate.parse(rs.getString(7))));
            }
        }
        return map;
    }

    /** Date of the newest rainfall or withdrawal record of any tank of the building, or null. */
    public LocalDate latestActivityDate(Connection c, int buildingId) throws SQLException {
        String sql = "SELECT MAX(d) FROM ("
                + "SELECT r.record_date AS d FROM rainfall_record r JOIN installation i ON i.id = r.installation_id "
                + "WHERE i.building_id = ? UNION ALL "
                + "SELECT w.withdrawal_date AS d FROM water_record w JOIN installation i ON i.id = w.installation_id "
                + "WHERE i.building_id = ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, buildingId);
            ps.setInt(2, buildingId);
            try (ResultSet rs = ps.executeQuery()) {
                String value = rs.next() ? rs.getString(1) : null;
                return value == null ? null : LocalDate.parse(value);
            }
        }
    }

    /** Number and total of the building's withdrawals from 'from' to 'to' (both included). */
    public Withdrawals withdrawals(Connection c, int buildingId, LocalDate from, LocalDate to) throws SQLException {
        String sql = "SELECT COUNT(*), COALESCE(SUM(w.quantity_liters), 0.0) FROM water_record w "
                + "JOIN installation i ON i.id = w.installation_id "
                + "WHERE i.building_id = ? AND w.withdrawal_date >= ? AND w.withdrawal_date <= ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, buildingId);
            ps.setString(2, from.toString());
            ps.setString(3, to.toString());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new Withdrawals(rs.getInt(1), rs.getDouble(2));
            }
        }
    }
}
