package tech.kayys.numou.development.adapter.postgres;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.development.application.governance.GovernanceRepositories;
import tech.kayys.numou.development.domain.governance.DevelopmentGateInstance;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Persists immutable gate-opening baselines with tenant-qualified reads. */
@ApplicationScoped
public class JdbcDevelopmentGateInstanceRepository implements GovernanceRepositories.GateInstances {
    private final DevelopmentJdbcTransactionRunner transactions;
    private final GovernanceSnapshotJsonCodec codec;

    @Inject
    public JdbcDevelopmentGateInstanceRepository(DevelopmentJdbcTransactionRunner transactions,
            GovernanceSnapshotJsonCodec codec) {
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.codec = Objects.requireNonNull(codec, "codec");
    }

    @Override
    public Optional<DevelopmentGateInstance> find(TenantId tenantId, UUID gateInstanceId) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(gateInstanceId, "gateInstanceId");
        return transactions.withConnection(connection -> {
            try (var statement = connection.prepareStatement("""
                    SELECT gate_instance_payload
                    FROM development_gate_instance
                    WHERE tenant_id = ? AND gate_instance_id = ?
                    """)) {
                statement.setObject(1, tenantId.value());
                statement.setObject(2, gateInstanceId);
                try (var rows = statement.executeQuery()) {
                    return rows.next() ? Optional.of(codec.decode(
                            rows.getString("gate_instance_payload"), DevelopmentGateInstance.class)) : Optional.empty();
                }
            }
        });
    }

    /** Append only. Duplicate instance identifiers are rejected by the tenant-scoped primary key. */
    public void append(DevelopmentGateInstance instance) {
        Objects.requireNonNull(instance, "instance");
        transactions.withConnection(connection -> {
            try (var statement = connection.prepareStatement("""
                    INSERT INTO development_gate_instance
                        (tenant_id, gate_instance_id, gate_definition_id, gate_definition_version,
                         gate_code, opportunity_id, opportunity_version, feasibility_case_id,
                         feasibility_case_version, opened_at, gate_instance_payload)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS JSONB))
                    """)) {
                statement.setObject(1, instance.tenantId().value());
                statement.setObject(2, instance.instanceId());
                statement.setObject(3, instance.gateDefinitionId());
                statement.setInt(4, instance.gateDefinitionVersion());
                statement.setString(5, instance.gateCode());
                statement.setObject(6, instance.opportunityId());
                statement.setLong(7, instance.opportunityVersion());
                statement.setObject(8, instance.feasibilityCaseId());
                statement.setLong(9, instance.feasibilityCaseVersion());
                statement.setObject(10, java.time.OffsetDateTime.ofInstant(
                        instance.openedAt(), java.time.ZoneOffset.UTC));
                statement.setString(11, codec.encode(instance));
                statement.executeUpdate();
            }
            return null;
        });
    }
}
