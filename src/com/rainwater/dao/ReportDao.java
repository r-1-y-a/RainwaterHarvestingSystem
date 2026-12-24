package com.rainwater.dao;

import com.rainwater.model.ReportTable;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Read-only summary queries for the dashboard and the reports.
 * Date filters are optional: pass null for "no limit". Dates are ISO text (yyyy-MM-dd),
 * which compares correctly as text.
 */
public class ReportDao {

    // ---------- Dashboard totals ----------

    public int countBuildings(Connection c) throws SQLException {
        return (int) scalar(c, "SELECT COUNT(*) FROM building");
    }

    public int countActiveInstallations(Connection c) throws SQLException {
        return (int) scalar(c, "SELECT COUNT(*) FROM installation WHERE status = 'ACTIVE'");
    }

    public double totalCollected(Connection c) throws SQLException {
        return scalar(c, "SELECT COALESCE(SUM(estimated_collected_liters), 0.0) FROM rainfall_record");
    }

    public double totalOverflow(Connection c) throws SQLException {
        return scalar(c, "SELECT COALESCE(SUM(overflow_liters), 0.0) FROM rainfall_record");
    }

    public double totalConsumed(Connection c) throws SQLException {
        return scalar(c, "SELECT COALESCE(SUM(quantity_liters), 0.0) FROM water_record");
    }

    /** Sum of the latest storage level of every installation. */
    public double totalStored(Connection c) throws SQLException {
        return scalar(c, "SELECT COALESCE(SUM(s.stored_liters), 0.0) FROM storage_record s WHERE s.id = "
                + "(SELECT MAX(id) FROM storage_record WHERE installation_id = s.installation_id)");
    }

    // ---------- Reports ----------

    public ReportTable buildingCollection(Connection c, String from, String to) throws SQLException {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT b.name, COUNT(DISTINCT i.id), COUNT(r.id), COALESCE(SUM(r.rainfall_mm), 0.0), "
                + "COALESCE(SUM(r.estimated_collected_liters), 0.0), COALESCE(SUM(r.overflow_liters), 0.0), "
                + "COALESCE(SUM(r.estimated_collected_liters - r.overflow_liters), 0.0) "
                + "FROM building b LEFT JOIN installation i ON i.building_id = b.id "
                + "LEFT JOIN rainfall_record r ON r.installation_id = i.id" + range("r.record_date", from, to, params)
                + " GROUP BY b.id ORDER BY b.name";
        return query(c, sql, params, "Building", "Installations", "Rain events", "Rainfall (mm)",
                "Collected (L)", "Overflow (L)", "Added to tanks (L)");
    }

    public ReportTable monthlyCollection(Connection c, String from, String to) throws SQLException {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT strftime('%Y-%m', record_date) AS month, COUNT(*), SUM(rainfall_mm), "
                + "SUM(estimated_collected_liters), SUM(overflow_liters), "
                + "SUM(estimated_collected_liters - overflow_liters) FROM rainfall_record WHERE 1 = 1"
                + range("record_date", from, to, params) + " GROUP BY month ORDER BY month";
        return query(c, sql, params, "Month", "Rain events", "Rainfall (mm)", "Collected (L)",
                "Overflow (L)", "Added to tanks (L)");
    }

    public ReportTable consumption(Connection c, String from, String to) throws SQLException {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT b.name, w.purpose, COUNT(*), SUM(w.quantity_liters) FROM water_record w "
                + "JOIN installation i ON i.id = w.installation_id JOIN building b ON b.id = i.building_id "
                + "WHERE 1 = 1" + range("w.withdrawal_date", from, to, params)
                + " GROUP BY b.id, w.purpose ORDER BY b.name, SUM(w.quantity_liters) DESC";
        return query(c, sql, params, "Building", "Purpose", "Withdrawals", "Used (L)");
    }

    public ReportTable overflow(Connection c, String from, String to) throws SQLException {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT r.record_date, " + InstallationDao.LABEL_SQL + ", r.rainfall_mm, "
                + "r.estimated_collected_liters, r.overflow_liters FROM rainfall_record r "
                + "JOIN installation i ON i.id = r.installation_id JOIN building b ON b.id = i.building_id "
                + "WHERE r.overflow_liters > 0" + range("r.record_date", from, to, params)
                + " ORDER BY r.record_date, r.id";
        return query(c, sql, params, "Date", "Installation", "Rainfall (mm)", "Collected (L)", "Overflow (L)");
    }

    /** Current state of every tank (no date filter). */
    public ReportTable tankUtilisation(Connection c) throws SQLException {
        String sql = "SELECT label, status, capacity, stored, capacity - stored, "
                + "ROUND(stored * 100.0 / capacity, 1) FROM ("
                + "SELECT " + InstallationDao.LABEL_SQL + " AS label, i.status AS status, "
                + "i.tank_capacity_liters AS capacity, COALESCE((SELECT s.stored_liters FROM storage_record s "
                + "WHERE s.installation_id = i.id ORDER BY s.id DESC LIMIT 1), 0.0) AS stored "
                + "FROM installation i JOIN building b ON b.id = i.building_id) ORDER BY label";
        return query(c, sql, new ArrayList<>(), "Installation", "Status", "Capacity (L)", "Stored (L)",
                "Remaining (L)", "Utilisation (%)");
    }

    // ---------- Helpers ----------

    /** Builds " AND col >= ? AND col <= ?" for the dates that are not null and remembers the values. */
    private String range(String column, String from, String to, List<Object> params) {
        StringBuilder sb = new StringBuilder();
        if (from != null) {
            sb.append(" AND ").append(column).append(" >= ?");
            params.add(from);
        }
        if (to != null) {
            sb.append(" AND ").append(column).append(" <= ?");
            params.add(to);
        }
        return sb.toString();
    }

    private ReportTable query(Connection c, String sql, List<Object> params, String... columns)
            throws SQLException {
        List<Object[]> rows = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Object[] row = new Object[columns.length];
                    for (int i = 0; i < columns.length; i++) {
                        row[i] = rs.getObject(i + 1);
                    }
                    rows.add(row);
                }
            }
        }
        return new ReportTable(columns, rows, "");
    }

    private double scalar(Connection c, String sql) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        }
    }
}
