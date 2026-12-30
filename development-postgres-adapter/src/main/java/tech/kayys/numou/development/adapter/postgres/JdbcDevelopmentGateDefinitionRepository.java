package tech.kayys.numou.development.adapter.postgres;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.development.application.governance.GovernanceRepositories;
import tech.kayys.numou.development.domain.governance.DevelopmentGateDefinition;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Stores immutable, globally addressable gate-definition revisions. */
@ApplicationScoped
public class JdbcDevelopmentGateDefinitionRepository implements GovernanceRepositories.GateDefinitions {
    private final DevelopmentJdbcTransactionRunner transactions;
    private final GovernanceSnapshotJsonCodec codec;

    @Inject
    public JdbcDevelopmentGateDefinitionRepository(DevelopmentJdbcTransactionRunner transactions,
            GovernanceSnapshotJsonCodec codec) {
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.codec = Objects.requireNonNull(codec, "codec");
    }

    @Override
    public Optional<DevelopmentGateDefinition> find(UUID definitionId, int version) {
        Objects.requireNonNull(definitionId, "definitionId");
        if (version < 1) throw new IllegalArgumentException("version must be positive");
        return transactions.withConnection(connection -> {
            try (var statement = connection.prepareStatement("""
                    SELECT definition_payload
                    FROM development_gate_definition
                    WHERE definition_id = ? AND definition_version = ?
                    """)) {
                statement.setObject(1, definitionId);
                statement.setInt(2, version);
                try (var rows = statement.executeQuery()) {
                    return rows.next() ? Optional.of(codec.decode(
                            rows.getString("definition_payload"), DevelopmentGateDefinition.class)) : Optional.empty();
                }
            }
        });
    }

    /** Provisioning API: INSERT only; a changed policy requires a new version row. */
    public void append(DevelopmentGateDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        transactions.withConnection(connection -> {
            try (var statement = connection.prepareStatement("""
                    INSERT INTO development_gate_definition
                        (definition_id, definition_version, gate_code, profile_key, criteria_version, definition_payload)
                    VALUES (?, ?, ?, ?, ?, CAST(? AS JSONB))
                    """)) {
                statement.setObject(1, definition.definitionId());
                statement.setInt(2, definition.version());
                statement.setString(3, definition.gateCode());
                statement.setString(4, definition.profileKey());
                statement.setString(5, definition.criteriaVersion());
                statement.setString(6, codec.encode(definition));
                statement.executeUpdate();
            }
            return null;
        });
    }
}
