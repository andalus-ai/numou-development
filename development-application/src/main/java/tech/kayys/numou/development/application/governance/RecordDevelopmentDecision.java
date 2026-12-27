package tech.kayys.numou.development.application.governance;

import tech.kayys.numou.development.domain.governance.GateDecisionOutcome;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Idempotent command; tenant, actor and authority are supplied only by trusted execution context/ports. */
public record RecordDevelopmentDecision(
        UUID gateInstanceId,
        GateDecisionOutcome outcome,
        String rationale,
        List<String> conditions,
        List<UUID> reviewOpinionIds,
        Optional<UUID> supersedesDecisionId,
        String idempotencyKey) {

    public RecordDevelopmentDecision {
        Objects.requireNonNull(gateInstanceId, "gateInstanceId");
        Objects.requireNonNull(outcome, "outcome");
        rationale = requireText(rationale, "rationale");
        conditions = List.copyOf(Objects.requireNonNull(conditions, "conditions"));
        conditions.forEach(condition -> requireText(condition, "condition"));
        reviewOpinionIds = List.copyOf(Objects.requireNonNull(reviewOpinionIds, "reviewOpinionIds"));
        if (new java.util.HashSet<>(reviewOpinionIds).size() != reviewOpinionIds.size()) {
            throw new IllegalArgumentException("reviewOpinionIds must be unique");
        }
        supersedesDecisionId = Objects.requireNonNull(supersedesDecisionId, "supersedesDecisionId");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field);
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }
}
