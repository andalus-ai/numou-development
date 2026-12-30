package tech.kayys.numou.development.adapter.postgres;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.development.application.governance.GovernanceRepositories;
import tech.kayys.numou.development.domain.feasibility.ReviewOpinion;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Stores review opinions under their tenant and feasibility-case ownership keys.
 * The opinion value itself remains immutable and does not duplicate tenant identity.
 */
@ApplicationScoped
public class JdbcDevelopmentReviewOpinionRepository implements GovernanceRepositories.ReviewOpinions {
    private final DevelopmentJdbcTransactionRunner transactions;
    private final GovernanceSnapshotJsonCodec codec;

    @Inject
    public JdbcDevelopmentReviewOpinionRepository(DevelopmentJdbcTransactionRunner transactions,
            GovernanceSnapshotJsonCodec codec) {
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.codec = Objects.requireNonNull(codec, "codec");
    }

    @Override
    public List<ReviewOpinion> findAll(TenantId tenantId, UUID feasibilityCaseId, List<UUID> opinionIds) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(feasibilityCaseId, "feasibilityCaseId");
        List<UUID> ids = List.copyOf(Objects.requireNonNull(opinionIds, "opinionIds"));
        if (ids.isEmpty()) return List.of();
        if (ids.stream().anyMatch(Objects::isNull) || ids.stream().distinct().count() != ids.size()) {
            throw new IllegalArgumentException("opinionIds must be unique and non-null");
        }
        return transactions.withConnection(connection -> {
            String placeholders = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));
            String sql = "SELECT opinion_payload FROM development_review_opinion "
                    + "WHERE tenant_id = ? AND feasibility_case_id = ? AND opinion_id IN (" + placeholders + ") "
                    + "ORDER BY reviewed_at, opinion_id";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setObject(1, tenantId.value());
                statement.setObject(2, feasibilityCaseId);
                for (int i = 0; i < ids.size(); i++) statement.setObject(i + 3, ids.get(i));
                try (var rows = statement.executeQuery()) {
                    List<ReviewOpinion> result = new ArrayList<>();
                    while (rows.next()) result.add(codec.decode(
                            rows.getString("opinion_payload"), ReviewOpinion.class));
                    return List.copyOf(result);
                }
            }
        });
    }

    /** Append only; the tenant/case envelope is supplied by the trusted application boundary. */
    public void append(TenantId tenantId, UUID feasibilityCaseId, ReviewOpinion opinion) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(feasibilityCaseId, "feasibilityCaseId");
        Objects.requireNonNull(opinion, "opinion");
        transactions.withConnection(connection -> {
            try (var statement = connection.prepareStatement("""
                    INSERT INTO development_review_opinion
                        (tenant_id, feasibility_case_id, opinion_id, reviewed_at, opinion_payload)
                    VALUES (?, ?, ?, ?, CAST(? AS JSONB))
                    """)) {
                statement.setObject(1, tenantId.value());
                statement.setObject(2, feasibilityCaseId);
                statement.setObject(3, opinion.opinionId());
                statement.setObject(4, java.time.OffsetDateTime.ofInstant(
                        opinion.reviewedAt(), java.time.ZoneOffset.UTC));
                statement.setString(5, codec.encode(opinion));
                statement.executeUpdate();
            }
            return null;
        });
    }
}
