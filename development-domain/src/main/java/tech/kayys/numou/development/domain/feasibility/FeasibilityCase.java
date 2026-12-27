package tech.kayys.numou.development.domain.feasibility;

import tech.kayys.numou.development.domain.identifier.DevelopmentOpportunityId;
import tech.kayys.numou.development.domain.identifier.FeasibilityCaseId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Aggregate root coordinating versioned feasibility scenarios, evidence and independent reviews. */
public final class FeasibilityCase {
    private final FeasibilityCaseId id;
    private final TenantId tenantId;
    private final DevelopmentOpportunityId opportunityId;
    private final FeasibilityStatus status;
    private final List<FeasibilityScenario> scenarios;
    private final List<EvidenceReference> evidence;
    private final List<FeasibilityConstraint> constraints;
    private final List<ReviewOpinion> reviewOpinions;
    private final long version;
    private final Instant createdAt;
    private final Instant updatedAt;

    private FeasibilityCase(FeasibilityCaseId id, TenantId tenantId,
            DevelopmentOpportunityId opportunityId, FeasibilityStatus status,
            List<FeasibilityScenario> scenarios, List<EvidenceReference> evidence,
            List<FeasibilityConstraint> constraints, List<ReviewOpinion> reviewOpinions,
            long version, Instant createdAt, Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.opportunityId = Objects.requireNonNull(opportunityId, "opportunityId");
        this.status = Objects.requireNonNull(status, "status");
        this.scenarios = List.copyOf(scenarios);
        this.evidence = List.copyOf(evidence);
        this.constraints = List.copyOf(constraints);
        this.reviewOpinions = List.copyOf(reviewOpinions);
        this.version = version;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        if (version < 0) throw new IllegalArgumentException("version must not be negative");
    }

    public static FeasibilityCase open(TenantId tenantId,
            DevelopmentOpportunityId opportunityId, Instant occurredAt) {
        Objects.requireNonNull(occurredAt, "occurredAt");
        return new FeasibilityCase(FeasibilityCaseId.generate(), tenantId,
                opportunityId, FeasibilityStatus.DRAFT, List.of(), List.of(),
                List.of(), List.of(), 0, occurredAt, occurredAt);
    }

    public FeasibilityCase addScenario(FeasibilityScenario scenario, Instant occurredAt) {
        Objects.requireNonNull(scenario, "scenario");
        ensureDraft();
        ensureTime(occurredAt);
        List<FeasibilityScenario> next = new ArrayList<>(scenarios);
        int latestRevision = next.stream()
                .filter(existing -> existing.scenarioId().equals(scenario.scenarioId()))
                .mapToInt(FeasibilityScenario::revision).max().orElse(0);
        if (scenario.revision() != latestRevision + 1) {
            throw new IllegalArgumentException("Scenario revision must be the next sequential revision");
        }
        next.add(scenario);
        return copy(status, next, evidence, constraints, reviewOpinions, occurredAt);
    }

    public FeasibilityCase addEvidence(EvidenceReference reference, Instant occurredAt) {
        Objects.requireNonNull(reference, "reference");
        ensureDraft();
        ensureTime(occurredAt);
        if (evidence.stream().anyMatch(existing -> existing.evidenceId().equals(reference.evidenceId()))) {
            throw new IllegalArgumentException("Evidence identifier already exists in this case");
        }
        List<EvidenceReference> next = new ArrayList<>(evidence);
        next.add(reference);
        return copy(status, scenarios, next, constraints, reviewOpinions, occurredAt);
    }

    public FeasibilityCase addConstraint(FeasibilityConstraint constraint, Instant occurredAt) {
        Objects.requireNonNull(constraint, "constraint");
        ensureDraft();
        ensureTime(occurredAt);
        if (constraints.stream().anyMatch(existing -> existing.constraintId().equals(constraint.constraintId()))) {
            throw new IllegalArgumentException("Constraint identifier already exists in this case");
        }
        constraint.supportingEvidenceId().ifPresent(evidenceId -> {
            if (evidence.stream().noneMatch(item -> item.evidenceId().equals(evidenceId))) {
                throw new IllegalArgumentException("Supporting evidence must be attached to the feasibility case");
            }
        });
        List<FeasibilityConstraint> next = new ArrayList<>(constraints);
        next.add(constraint);
        return copy(status, scenarios, evidence, next, reviewOpinions, occurredAt);
    }

    public FeasibilityCase recordReviewOpinion(ReviewOpinion opinion) {
        Objects.requireNonNull(opinion, "opinion");
        if (status != FeasibilityStatus.IN_REVIEW) {
            throw new IllegalStateException("Review opinions can only be recorded while IN_REVIEW");
        }
        ensureTime(opinion.reviewedAt());
        if (reviewOpinions.stream().anyMatch(existing -> existing.opinionId().equals(opinion.opinionId()))) {
            throw new IllegalArgumentException("Review opinion identifier already exists");
        }
        if (opinion.evidenceIds().stream().anyMatch(id ->
                evidence.stream().noneMatch(item -> item.evidenceId().equals(id)))) {
            throw new IllegalArgumentException("Review opinion can only cite evidence attached to this case");
        }
        List<ReviewOpinion> next = new ArrayList<>(reviewOpinions);
        next.add(opinion);
        return copy(status, scenarios, evidence, constraints, next, opinion.reviewedAt());
    }

    public List<FeasibilityScenarioSnapshot> scenarioSnapshots() {
        return scenarios.stream().map(FeasibilityScenarioSnapshot::from).toList();
    }

    public FeasibilityCase transitionTo(FeasibilityStatus target, Instant occurredAt) {
        Objects.requireNonNull(target, "target");
        ensureTime(occurredAt);
        boolean allowed = switch (status) {
            case DRAFT -> target == FeasibilityStatus.IN_REVIEW;
            case IN_REVIEW -> target == FeasibilityStatus.REVIEWED
                    || target == FeasibilityStatus.INCONCLUSIVE;
            case REVIEWED -> target == FeasibilityStatus.RECOMMENDED
                    || target == FeasibilityStatus.NOT_RECOMMENDED
                    || target == FeasibilityStatus.INCONCLUSIVE;
            case RECOMMENDED, NOT_RECOMMENDED, INCONCLUSIVE -> false;
        };
        if (!allowed) throw new IllegalStateException("Invalid feasibility transition: " + status + " -> " + target);
        if (target == FeasibilityStatus.IN_REVIEW && scenarios.isEmpty()) {
            throw new IllegalStateException("At least one scenario is required before review");
        }
        if (target == FeasibilityStatus.REVIEWED && reviewOpinions.isEmpty()) {
            throw new IllegalStateException("At least one review opinion is required before marking REVIEWED");
        }
        return copy(target, scenarios, evidence, constraints, reviewOpinions, occurredAt);
    }

    private void ensureDraft() {
        if (status != FeasibilityStatus.DRAFT) {
            throw new IllegalStateException("Scenarios, evidence and constraints can only be changed while DRAFT");
        }
    }

    private void ensureTime(Instant occurredAt) {
        Objects.requireNonNull(occurredAt, "occurredAt");
        if (occurredAt.isBefore(updatedAt)) {
            throw new IllegalArgumentException("occurredAt must not precede updatedAt");
        }
    }

    private FeasibilityCase copy(FeasibilityStatus nextStatus,
            List<FeasibilityScenario> nextScenarios, List<EvidenceReference> nextEvidence,
            List<FeasibilityConstraint> nextConstraints, List<ReviewOpinion> nextOpinions,
            Instant occurredAt) {
        return new FeasibilityCase(id, tenantId, opportunityId, nextStatus,
                nextScenarios, nextEvidence, nextConstraints, nextOpinions,
                version + 1, createdAt, occurredAt);
    }

    public FeasibilityCaseId id() { return id; }
    public TenantId tenantId() { return tenantId; }
    public DevelopmentOpportunityId opportunityId() { return opportunityId; }
    public FeasibilityStatus status() { return status; }
    public List<FeasibilityScenario> scenarios() { return scenarios; }
    public List<EvidenceReference> evidence() { return evidence; }
    public List<FeasibilityConstraint> constraints() { return constraints; }
    public List<ReviewOpinion> reviewOpinions() { return reviewOpinions; }
    public long version() { return version; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}
