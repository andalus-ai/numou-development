package tech.kayys.numou.development.adapter.postgres;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.development.application.governance.GovernanceRepositories;
import tech.kayys.numou.development.domain.governance.DevelopmentDecision;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** PostgreSQL repository; all operations enlist in the adapter's shared JDBC unit of work. */
@ApplicationScoped
public class JdbcDevelopmentDecisionRepository implements GovernanceRepositories.Decisions {
    private final DevelopmentJdbcTransactionRunner transactions;
    private final DevelopmentDecisionJsonCodec codec;

    @Inject
    public JdbcDevelopmentDecisionRepository(DevelopmentJdbcTransactionRunner transactions,
            DevelopmentDecisionJsonCodec codec) {
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.codec = Objects.requireNonNull(codec, "codec");
    }

    @Override
    public Optional<DevelopmentDecision> find(TenantId tenantId, UUID decisionId) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(decisionId, "decisionId");
        return transactions.withConnection(connection -> {
            try (var statement = connection.prepareStatement(
                    "SELECT decision_payload FROM development_decision WHERE tenant_id = ? AND decision_id = ?")) {
                statement.setObject(1, tenantId.value());
                statement.setObject(2, decisionId);
                try (var rows = statement.executeQuery()) {
                    return rows.next() ? Optional.of(codec.decode(rows.getString(1))) : Optional.empty();
                }
            }
        });
    }

    @Override
    public void append(DevelopmentDecision decision) {
        Objects.requireNonNull(decision, "decision");
        transactions.withConnection(connection -> {
            String sql = """
                    INSERT INTO development_decision
                        (tenant_id, decision_id, gate_instance_id, supersedes_decision_id, decided_at, decision_payload)
                    VALUES (?, ?, ?, ?, ?, CAST(? AS JSONB))
                    """;
            try (var statement = connection.prepareStatement(sql)) {
                statement.setObject(1, decision.tenantId().value());
                statement.setObject(2, decision.decisionId());
                statement.setObject(3, decision.gateInstanceId());
                statement.setObject(4, decision.supersedesDecisionId().orElse(null));
                statement.setObject(5, OffsetDateTime.ofInstant(decision.decidedAt(), ZoneOffset.UTC));
                statement.setString(6, codec.encode(decision));
                statement.executeUpdate();
            }
            return null;
        });
    }
}
