package tech.kayys.numou.development.adapter.postgres;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.development.application.governance.GovernanceRepositories;
import tech.kayys.numou.development.application.governance.IdempotencyKeyAlreadyExistsException;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Tenant-keyed, insert-only idempotency records enlisted in the shared JDBC unit of work. */
@ApplicationScoped
public class JdbcDevelopmentDecisionIdempotencyRepository implements GovernanceRepositories.Idempotency {
    private final DevelopmentJdbcTransactionRunner transactions;

    @Inject
    public JdbcDevelopmentDecisionIdempotencyRepository(DevelopmentJdbcTransactionRunner transactions) {
        this.transactions = Objects.requireNonNull(transactions, "transactions");
    }

    @Override
    public Optional<GovernanceRepositories.IdempotencyRecord> find(TenantId tenantId, String key) {
        Objects.requireNonNull(tenantId, "tenantId");
        requireKey(key);
        return transactions.withConnection(connection -> {
            String sql = """
                    SELECT payload_digest, decision_id
                    FROM development_decision_idempotency
                    WHERE tenant_id = ? AND idempotency_key = ?
                    """;
            try (var statement = connection.prepareStatement(sql)) {
                statement.setObject(1, tenantId.value());
                statement.setString(2, key);
                try (var rows = statement.executeQuery()) {
                    return rows.next()
                            ? Optional.of(new GovernanceRepositories.IdempotencyRecord(
                                    rows.getString("payload_digest").trim(),
                                    rows.getObject("decision_id", UUID.class)))
                            : Optional.empty();
                }
            }
        });
    }

    @Override
    public void append(TenantId tenantId, String key, String payloadDigest, UUID decisionId) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(decisionId, "decisionId");
        requireKey(key);
        if (payloadDigest == null || !payloadDigest.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("payloadDigest must be a lowercase SHA-256 hex digest");
        }
        try {
            transactions.withConnection(connection -> {
                String sql = """
                        INSERT INTO development_decision_idempotency
                            (tenant_id, idempotency_key, payload_digest, decision_id)
                        VALUES (?, ?, ?, ?)
                        """;
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setObject(1, tenantId.value());
                    statement.setString(2, key);
                    statement.setString(3, payloadDigest);
                    statement.setObject(4, decisionId);
                    statement.executeUpdate();
                }
                return null;
            });
        } catch (IllegalStateException persistenceFailure) {
            if (hasUniqueViolation(persistenceFailure)) {
                throw new IdempotencyKeyAlreadyExistsException(
                        "Tenant-scoped idempotency key was claimed concurrently", persistenceFailure);
            }
            throw persistenceFailure;
        }
    }

    private static boolean hasUniqueViolation(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof java.sql.SQLException sql && "23505".equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    private static void requireKey(String key) {
        if (key == null || key.isBlank() || key.length() > 200) {
            throw new IllegalArgumentException("idempotency key must contain 1 to 200 characters");
        }
    }
}
