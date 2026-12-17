package com.fcc.bms.service;

import com.fcc.bms.db.Database;
import com.fcc.bms.exception.BankException;
import com.fcc.bms.exception.DataAccessException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Runs a unit of work inside one JDBC transaction: commit on success, rollback on any failure.
 * A lock serialises operations so two close-together requests cannot interleave and corrupt a balance.
 */
public final class Tx {
    private Tx() { }

    private static final Logger LOG = Logger.getLogger(Tx.class.getName());
    private static final ReentrantLock LOCK = new ReentrantLock();

    @FunctionalInterface
    public interface Work<T> {
        T run(Connection connection) throws SQLException;
    }

    public static <T> T run(Work<T> work) {
        LOCK.lock();
        try (Connection c = Database.getConnection()) {
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (Exception e) {
                rollbackQuietly(c);
                throw translate(e);
            }
        } catch (SQLException e) {
            throw translate(e);
        } finally {
            LOCK.unlock();
        }
    }

    private static void rollbackQuietly(Connection c) {
        try {
            c.rollback();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Rollback failed", e);
        }
    }

    private static BankException translate(Exception e) {
        if (e instanceof BankException be) {
            return be;
        }
        LOG.log(Level.SEVERE, "Operation failed", e);
        if (e instanceof SQLException se) {
            String m = se.getMessage() == null ? "" : se.getMessage();
            if (m.contains("UNIQUE")) {
                return new DataAccessException("A record with the same unique value already exists.", se);
            }
            if (m.contains("FOREIGN KEY") || m.contains("CHECK constraint") || m.contains("NOT NULL")) {
                return new DataAccessException("The data breaks a database rule and was not saved.", se);
            }
            return new DataAccessException("A database problem occurred and no changes were saved. "
                    + "Please check the database is available and try again.", se);
        }
        return new BankException("An unexpected error occurred. No changes were saved.", e);
    }
}
