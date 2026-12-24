package com.rainwater.service;

import com.rainwater.util.DatabaseConnection;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Small helper that opens a connection, runs some work and closes the connection again.
 * inTransaction() makes several SQL statements succeed or fail together.
 */
final class Db {

    /** A piece of work that needs a connection. */
    interface Work<T> {
        T run(Connection connection) throws SQLException, ServiceException;
    }

    private Db() {
    }

    /** Runs read-only or single-statement work. */
    static <T> T run(Work<T> work) throws ServiceException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return work.run(connection);
        } catch (SQLException e) {
            throw new ServiceException("Database error: " + e.getMessage(), e);
        }
    }

    /** Runs work as one transaction: commit if it succeeds, roll back if anything fails. */
    static <T> T inTransaction(Work<T> work) throws ServiceException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | ServiceException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new ServiceException("Database error: " + e.getMessage(), e);
        }
    }
}
