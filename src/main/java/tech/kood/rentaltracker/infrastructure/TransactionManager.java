package tech.kood.rentaltracker.infrastructure;

import tech.kood.rentaltracker.exception.PersistenceException;

import java.sql.Connection;
import java.sql.SQLException;

public class TransactionManager {
    private final Connection connection;
    private boolean autoCommit;
    private boolean transactionAlive;

    public TransactionManager(Connection connection) {
        this.connection = connection;
    }

    public void begin() {
        try {
            autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
        } catch (SQLException e) {
            throw new PersistenceException("Can't set autocommit to false", e);
        }
        transactionAlive = true;
    }

    public void commit() {
        try {
            connection.commit();
        } catch (SQLException e) {
            throw new PersistenceException("Can't commit transaction", e);
        }
        transactionAlive = false;
        restoreAutocommit();
    }

    public void rollback() {
        try {
            connection.rollback();
        } catch (SQLException e) {
            throw new PersistenceException("Can't rollback transaction", e);
        }
        transactionAlive = false;
        restoreAutocommit();
    }


    private void restoreAutocommit() {
        try {
            connection.setAutoCommit(autoCommit);
        } catch (SQLException e) {
            throw new PersistenceException("Can't restore autocommit state", e);
        }
    }

    public void rollbackIfTransactionAlive() {
        if (transactionAlive) {
            rollback();
        }
    }
}
