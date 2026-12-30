package tech.kayys.numou.development.adapter.postgres;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.development.application.governance.GovernanceRepositories;
import tech.kayys.numou.development.domain.governance.DevelopmentDecision;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** PostgreSQL repository with tenant predicates on every decision read. */
@ApplicationScoped
public class JdbcDevelopmentDecisionRepository implements GovernanceRepositories.Decisions {
    private final DataSource dataSource;
    private final DevelopmentDecisionJsonCodec codec;

    @Inject
    public JdbcDevelopmentDecisionRepository(DataSource dataSource, DevelopmentDecisionJsonCodec codec) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
        this.codec = Objects.requireNonNull(codec, "codec");
    }

    @Override
    public Optional<DevelopmentDecision> find(TenantId tenantId, UUID decisionId) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(decisionId, "decisionId");
        String sql = "SELECT decision_payload FROM development_decision WHERE tenant_id = ? AND decision_id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, tenantId.value());
            statement.setObject(2, decisionId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(codec.decode(rows.getString(1))) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to read development decision", e);
        }
    }

    @Override
    public void append(DevelopmentDecision decision) {
        Objects.requireNonNull(decision, "decision");
        String sql = """
                INSERT INTO development_decision
                    (tenant_id, decision_id, gate_instance_id, supersedes_decision_id, decided_at, decision_payload)
                VALUES (?, ?, ?, ?, ?, CAST(? AS JSONB))
                """;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, decision.tenantId().value());
            statement.setObject(2, decision.decisionId());
            statement.setObject(3, decision.gateInstanceId());
            statement.setObject(4, decision.supersedesDecisionId().orElse(null));
            statement.setObject(5, OffsetDateTime.ofInstant(decision.decidedAt(), ZoneOffset.UTC));
            statement.setString(6, codec.encode(decision));
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to append development decision", e);
        }
    }
}
