package tech.kayys.numou.development.adapter.postgres;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.foundation.application.transaction.TransactionRunner;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Synchronous JDBC unit of work for Development governance repositories.
 *
 * All repository calls made inside execute() share one physical JDBC connection.
 * This is deliberately adapter-local: it does not pretend that Foundation's
 * TransactionRunner interface itself supplies a transaction manager.
 */
@ApplicationScoped
public class DevelopmentJdbcTransactionRunner implements TransactionRunner {
    private final DataSource dataSource;
    private final ThreadLocal<TransactionState> current = new ThreadLocal<>();

    @Inject
    public DevelopmentJdbcTransactionRunner(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    @Override
    public <T> T execute(Supplier<T> operation) {
        Objects.requireNonNull(operation, "operation");
        TransactionState existing = current.get();
        if (existing != null) {
            try {
                return operation.get();
            } catch (RuntimeException | Error failure) {
                existing.rollbackOnly = true;
                throw failure;
            }
        }

        try (Connection connection = dataSource.getConnection()) {
            boolean originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            TransactionState state = new TransactionState(connection);
            current.set(state);
            try {
                T result = operation.get();
                if (state.rollbackOnly) {
                    connection.rollback();
                    throw new IllegalStateException("Development JDBC transaction was marked rollback-only");
                }
                try {
                    connection.commit();
                } catch (SQLException commitFailure) {
                    rollback(connection, commitFailure);
                    throw new IllegalStateException("Development JDBC transaction commit failed", commitFailure);
                }
                return result;
            } catch (RuntimeException | Error failure) {
                rollback(connection, failure);
                throw failure;
            } finally {
                current.remove();
                try {
                    connection.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                    // Closing the pooled connection remains the final cleanup boundary.
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Development JDBC transaction failed", e);
        }
    }

    public <T> T withConnection(SqlWork<T> work) {
        Objects.requireNonNull(work, "work");
        TransactionState state = current.get();
        if (state == null) {
            throw new IllegalStateException("Governance JDBC repository access requires an active Development transaction");
        }
        try {
            return work.apply(state.connection);
        } catch (SQLException e) {
            state.rollbackOnly = true;
            throw new IllegalStateException("Development governance persistence operation failed", e);
        }
    }

    private static void rollback(Connection connection, Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    @FunctionalInterface
    public interface SqlWork<T> {
        T apply(Connection connection) throws SQLException;
    }

    private static final class TransactionState {
        private final Connection connection;
        private boolean rollbackOnly;

        private TransactionState(Connection connection) {
            this.connection = connection;
        }
    }
}
