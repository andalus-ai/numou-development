package tech.kayys.numou.development.adapter.postgres;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.development.application.governance.GovernanceRepositories;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Tenant-keyed, insert-only idempotency records for decision commands. */
@ApplicationScoped
public class JdbcDevelopmentDecisionIdempotencyRepository implements GovernanceRepositories.Idempotency {
    private final DataSource dataSource;

    @Inject
    public JdbcDevelopmentDecisionIdempotencyRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    @Override
    public Optional<GovernanceRepositories.IdempotencyRecord> find(TenantId tenantId, String key) {
        Objects.requireNonNull(tenantId, "tenantId");
        requireKey(key);
        String sql = """
                SELECT payload_digest, decision_id
                FROM development_decision_idempotency
                WHERE tenant_id = ? AND idempotency_key = ?
                """;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, tenantId.value());
            statement.setString(2, key);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next()
                        ? Optional.of(new GovernanceRepositories.IdempotencyRecord(
                                rows.getString("payload_digest").trim(),
                                rows.getObject("decision_id", UUID.class)))
                        : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to read development decision idempotency record", e);
        }
    }

    @Override
    public void append(TenantId tenantId, String key, String payloadDigest, UUID decisionId) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(decisionId, "decisionId");
        requireKey(key);
        if (payloadDigest == null || !payloadDigest.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("payloadDigest must be a lowercase SHA-256 hex digest");
        }
        String sql = """
                INSERT INTO development_decision_idempotency
                    (tenant_id, idempotency_key, payload_digest, decision_id)
                VALUES (?, ?, ?, ?)
                """;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, tenantId.value());
            statement.setString(2, key);
            statement.setString(3, payloadDigest);
            statement.setObject(4, decisionId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to append development decision idempotency record", e);
        }
    }

    private static void requireKey(String key) {
        if (key == null || key.isBlank() || key.length() > 200) {
            throw new IllegalArgumentException("idempotency key must contain 1 to 200 characters");
        }
    }
}
