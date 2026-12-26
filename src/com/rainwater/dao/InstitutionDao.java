package com.rainwater.dao;

import com.rainwater.model.Institution;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** SQL for the single-row institution table. */
public class InstitutionDao {

    /** Returns null if the row does not exist (only possible before DatabaseInitializer ran). */
    public Institution find(Connection c) throws SQLException {
        String sql = "SELECT name, location, contact_person, contact_email, contact_phone FROM institution WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, Institution.ID);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new Institution(rs.getString(1), text(rs.getString(2)), text(rs.getString(3)),
                        text(rs.getString(4)), text(rs.getString(5)));
            }
        }
    }

    /** Creates the row if it is missing, otherwise replaces its values. */
    public void save(Connection c, Institution i) throws SQLException {
        String sql = "INSERT INTO institution (id, name, location, contact_person, contact_email, contact_phone) "
                + "VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT(id) DO UPDATE SET name = excluded.name, "
                + "location = excluded.location, contact_person = excluded.contact_person, "
                + "contact_email = excluded.contact_email, contact_phone = excluded.contact_phone";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, Institution.ID);
            ps.setString(2, i.name());
            ps.setString(3, i.location());
            ps.setString(4, i.contactPerson());
            ps.setString(5, i.contactEmail());
            ps.setString(6, i.contactPhone());
            ps.executeUpdate();
        }
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}
