package tech.kayys.numou.development.adapter.postgres;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DevelopmentJdbcTransactionRunnerPostgresTest {
    private static DataSource dataSource;
    private static DevelopmentJdbcTransactionRunner transactions;

    @BeforeAll
    static void configurePostgres() throws Exception {
        String url = System.getenv("DEVELOPMENT_TEST_DB_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(),
                "PostgreSQL integration environment is not configured");
        PGSimpleDataSource postgres = new PGSimpleDataSource();
        postgres.setURL(url);
        postgres.setUser(System.getenv().getOrDefault("DEVELOPMENT_TEST_DB_USER", "postgres"));
        postgres.setPassword(System.getenv().getOrDefault("DEVELOPMENT_TEST_DB_PASSWORD", "postgres"));
        dataSource = postgres;
        transactions = new DevelopmentJdbcTransactionRunner(dataSource);
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS development_uow_probe (
                        probe_id UUID PRIMARY KEY,
                        probe_group UUID NOT NULL
                    )
                    """);
        }
    }

    @Test
    void repositoryOperationsShareConnectionAndRollbackTogether() throws Exception {
        UUID group = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assertThrows(IllegalStateException.class, () -> transactions.execute(() -> {
            transactions.withConnection(connection -> {
                try (var statement = connection.prepareStatement(
                        "INSERT INTO development_uow_probe (probe_id, probe_group) VALUES (?, ?)")) {
                    statement.setObject(1, first);
                    statement.setObject(2, group);
                    statement.executeUpdate();
                }
                return null;
            });
            transactions.withConnection(connection -> {
                try (var statement = connection.prepareStatement(
                        "INSERT INTO development_uow_probe (probe_id, probe_group) VALUES (?, ?)")) {
                    statement.setObject(1, second);
                    statement.setObject(2, group);
                    statement.executeUpdate();
                }
                return null;
            });
            throw new IllegalStateException("force rollback after both repository writes");
        }));

        assertEquals(0, count(group));
    }

    @Test
    void nestedFailureMarksOuterTransactionRollbackOnlyEvenWhenCaught() throws Exception {
        UUID group = UUID.randomUUID();
        UUID row = UUID.randomUUID();

        assertThrows(IllegalStateException.class, () -> transactions.execute(() -> {
            transactions.withConnection(connection -> {
                try (var statement = connection.prepareStatement(
                        "INSERT INTO development_uow_probe (probe_id, probe_group) VALUES (?, ?)")) {
                    statement.setObject(1, row);
                    statement.setObject(2, group);
                    statement.executeUpdate();
                }
                return null;
            });
            try {
                transactions.execute(() -> {
                    throw new IllegalArgumentException("nested failure");
                });
            } catch (IllegalArgumentException expected) {
                // A caller cannot accidentally commit after a nested unit-of-work failure.
            }
            return null;
        }));

        assertEquals(0, count(group));
    }

    @Test
    void successfulUnitOfWorkCommitsAllWrites() throws Exception {
        UUID group = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        transactions.execute(() -> {
            insert(first, group);
            insert(second, group);
            return null;
        });

        assertEquals(2, count(group));
    }

    private void insert(UUID id, UUID group) {
        transactions.withConnection(connection -> {
            try (var statement = connection.prepareStatement(
                    "INSERT INTO development_uow_probe (probe_id, probe_group) VALUES (?, ?)")) {
                statement.setObject(1, id);
                statement.setObject(2, group);
                statement.executeUpdate();
            }
            return null;
        });
    }

    private int count(UUID group) throws Exception {
        try (Connection connection = dataSource.getConnection();
             var statement = connection.prepareStatement(
                     "SELECT count(*) FROM development_uow_probe WHERE probe_group = ?")) {
            statement.setObject(1, group);
            try (var rows = statement.executeQuery()) {
                rows.next();
                return rows.getInt(1);
            }
        }
    }
}
