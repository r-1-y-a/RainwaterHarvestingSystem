package com.rainwater.dao;

import com.rainwater.model.Building;
import com.rainwater.model.Institution;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL for the building table. Every method receives an open Connection, so the service
 * layer decides when a transaction starts and ends. No business rules here.
 */
public class BuildingDao {

    private static final String COLUMNS = "id, name, address, roof_area_sqm, daily_demand_liters, reserve_days, "
            + "demand_context, sharing_available";

    /** New buildings always belong to the (single) institution of this database. */
    public void insert(Connection c, Building b) throws SQLException {
        String sql = "INSERT INTO building (name, address, roof_area_sqm, daily_demand_liters, reserve_days, "
                + "demand_context, sharing_available, institution_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            setValues(ps, b);
            ps.setInt(8, Institution.ID);
            ps.executeUpdate();
        }
    }

    public int update(Connection c, Building b) throws SQLException {
        String sql = "UPDATE building SET name = ?, address = ?, roof_area_sqm = ?, daily_demand_liters = ?, "
                + "reserve_days = ?, demand_context = ?, sharing_available = ? WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            setValues(ps, b);
            ps.setInt(8, b.id());
            return ps.executeUpdate();
        }
    }

    private void setValues(PreparedStatement ps, Building b) throws SQLException {
        ps.setString(1, b.name());
        ps.setString(2, b.address());
        ps.setDouble(3, b.roofAreaSqm());
        ps.setDouble(4, b.dailyDemandLiters());
        ps.setInt(5, b.reserveDays());
        ps.setString(6, b.demandContext());
        ps.setInt(7, b.sharingAvailable() ? 1 : 0);
    }

    /** Also removes the building's installations and their records (ON DELETE CASCADE). */
    public int delete(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM building WHERE id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate();
        }
    }

    public List<Building> findAll(Connection c) throws SQLException {
        List<Building> list = new ArrayList<>();
        String sql = "SELECT " + COLUMNS + " FROM building ORDER BY name";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    /** Returns null when there is no building with this id. */
    public Building findById(Connection c, int id) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM building WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** True if another building (not excludeId) already uses this name, ignoring case. */
    public boolean existsByName(Connection c, String name, int excludeId) throws SQLException {
        String sql = "SELECT 1 FROM building WHERE LOWER(name) = LOWER(?) AND id <> ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setInt(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private Building map(ResultSet rs) throws SQLException {
        String context = rs.getString("demand_context");
        return new Building(rs.getInt("id"), rs.getString("name"), rs.getString("address"),
                rs.getDouble("roof_area_sqm"), rs.getDouble("daily_demand_liters"), rs.getInt("reserve_days"),
                context == null ? "" : context, rs.getInt("sharing_available") == 1);
    }
}
