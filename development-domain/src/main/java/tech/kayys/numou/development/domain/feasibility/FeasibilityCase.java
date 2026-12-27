package tech.kayys.numou.development.domain.feasibility;

import tech.kayys.numou.development.domain.identifier.DevelopmentOpportunityId;
import tech.kayys.numou.development.domain.identifier.FeasibilityCaseId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Aggregate root coordinating feasibility scenarios for one opportunity. */
public final class FeasibilityCase {
    private final FeasibilityCaseId id;
    private final TenantId tenantId;
    private final DevelopmentOpportunityId opportunityId;
    private final FeasibilityStatus status;
    private final List<FeasibilityScenario> scenarios;
    private final long version;
    private final Instant createdAt;
    private final Instant updatedAt;

    private FeasibilityCase(FeasibilityCaseId id, TenantId tenantId,
            DevelopmentOpportunityId opportunityId, FeasibilityStatus status,
            List<FeasibilityScenario> scenarios, long version,
            Instant createdAt, Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.opportunityId = Objects.requireNonNull(opportunityId, "opportunityId");
        this.status = Objects.requireNonNull(status, "status");
        this.scenarios = List.copyOf(scenarios);
        this.version = version;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        if (version < 0) throw new IllegalArgumentException("version must not be negative");
    }

    public static FeasibilityCase open(TenantId tenantId,
            DevelopmentOpportunityId opportunityId, Instant occurredAt) {
        Objects.requireNonNull(occurredAt, "occurredAt");
        return new FeasibilityCase(FeasibilityCaseId.generate(), tenantId,
                opportunityId, FeasibilityStatus.DRAFT, List.of(), 0, occurredAt, occurredAt);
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
        return copy(status, next, occurredAt);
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
        return copy(target, scenarios, occurredAt);
    }

    private void ensureDraft() {
        if (status != FeasibilityStatus.DRAFT) {
            throw new IllegalStateException("Scenarios can only be changed while the case is DRAFT");
        }
    }

    private void ensureTime(Instant occurredAt) {
        Objects.requireNonNull(occurredAt, "occurredAt");
        if (occurredAt.isBefore(updatedAt)) {
            throw new IllegalArgumentException("occurredAt must not precede updatedAt");
        }
    }

    private FeasibilityCase copy(FeasibilityStatus nextStatus,
            List<FeasibilityScenario> nextScenarios, Instant occurredAt) {
        return new FeasibilityCase(id, tenantId, opportunityId, nextStatus,
                nextScenarios, version + 1, createdAt, occurredAt);
    }

    public FeasibilityCaseId id() { return id; }
    public TenantId tenantId() { return tenantId; }
    public DevelopmentOpportunityId opportunityId() { return opportunityId; }
    public FeasibilityStatus status() { return status; }
    public List<FeasibilityScenario> scenarios() { return scenarios; }
    public long version() { return version; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}
