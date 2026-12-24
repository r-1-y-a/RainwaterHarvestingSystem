package com.rainwater.service;

import com.rainwater.util.DatabaseConnection;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Small helper that opens a connection, runs some work and closes the connection again.
 * inTransaction() makes several SQL statements succeed or fail together.
 * atomically() makes a whole group of service calls succeed or fail together (used for the
 * first-run demo data): while it runs, run() and inTransaction() reuse its single connection
 * instead of opening their own, and nothing is committed until everything has succeeded.
 */
final class Db {

    /** A piece of work that needs a connection. */
    interface Work<T> {
        T run(Connection connection) throws SQLException, ServiceException;
    }

    /** The connection of the running atomically() block of this thread, or null. */
    private static final ThreadLocal<Connection> SHARED = new ThreadLocal<>();

    private Db() {
    }

    /** Runs read-only or single-statement work. */
    static <T> T run(Work<T> work) throws ServiceException {
        Connection shared = SHARED.get();
        if (shared != null) {
            return runOn(shared, work);
        }
        try (Connection connection = DatabaseConnection.getConnection()) {
            return work.run(connection);
        } catch (SQLException e) {
            throw new ServiceException("Database error: " + e.getMessage(), e);
        }
    }

    /** Runs work as one transaction: commit if it succeeds, roll back if anything fails. */
    static <T> T inTransaction(Work<T> work) throws ServiceException {
        Connection shared = SHARED.get();
        if (shared != null) {
            // Already inside atomically(): the outer block commits or rolls back everything.
            return runOn(shared, work);
        }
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

    /**
     * Runs work (which may call many services) in ONE transaction. If anything throws, or the
     * program is interrupted before the commit, nothing at all is saved.
     */
    static <T> T atomically(Work<T> work) throws ServiceException {
        if (SHARED.get() != null) {
            return runOn(SHARED.get(), work); // already atomic
        }
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            SHARED.set(connection);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | ServiceException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                SHARED.remove();
            }
        } catch (SQLException e) {
            throw new ServiceException("Database error: " + e.getMessage(), e);
        }
    }

    private static <T> T runOn(Connection connection, Work<T> work) throws ServiceException {
        try {
            return work.run(connection);
        } catch (SQLException e) {
            throw new ServiceException("Database error: " + e.getMessage(), e);
        }
    }
}
