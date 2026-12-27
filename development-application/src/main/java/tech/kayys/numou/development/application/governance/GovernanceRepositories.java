package tech.kayys.numou.development.application.governance;

import tech.kayys.numou.development.domain.feasibility.ReviewOpinion;
import tech.kayys.numou.development.domain.governance.DevelopmentDecision;
import tech.kayys.numou.development.domain.governance.DevelopmentGateDefinition;
import tech.kayys.numou.development.domain.governance.DevelopmentGateInstance;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence ports. Implementations must enforce tenant predicates in every query. */
public final class GovernanceRepositories {
    private GovernanceRepositories() { }

    public interface GateInstances {
        Optional<DevelopmentGateInstance> find(TenantId tenantId, UUID gateInstanceId);
    }

    public interface GateDefinitions {
        Optional<DevelopmentGateDefinition> find(UUID definitionId, int version);
    }

    public interface ReviewOpinions {
        List<ReviewOpinion> findAll(TenantId tenantId, UUID feasibilityCaseId, List<UUID> opinionIds);
    }

    public interface Decisions {
        Optional<DevelopmentDecision> find(TenantId tenantId, UUID decisionId);

        /**
         * Append only. Database implementations must enforce a unique partial index on
         * (tenant_id, supersedes_decision_id) where supersedes_decision_id is not null,
         * so concurrent commands cannot supersede one decision twice.
         */
        void append(DevelopmentDecision decision);
    }

    public interface Idempotency {
        Optional<IdempotencyRecord> find(TenantId tenantId, String key);

        /**
         * Insert, never update. Enforce UNIQUE(tenant_id, idempotency_key).
         * The idempotency row and decision append must share the same transaction.
         */
        void append(TenantId tenantId, String key, String payloadDigest, UUID decisionId);
    }

    public record IdempotencyRecord(String payloadDigest, UUID decisionId) { }
}
