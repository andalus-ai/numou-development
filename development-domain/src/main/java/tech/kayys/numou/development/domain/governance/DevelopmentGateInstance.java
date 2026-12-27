package tech.kayys.numou.development.domain.governance;

import tech.kayys.numou.development.domain.feasibility.EvidenceReference;
import tech.kayys.numou.development.domain.feasibility.FeasibilityCase;
import tech.kayys.numou.development.domain.feasibility.FeasibilityScenarioSnapshot;
import tech.kayys.numou.development.domain.feasibility.FeasibilityStatus;
import tech.kayys.numou.development.domain.opportunity.DevelopmentOpportunity;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable gate review baseline. It pins aggregate versions, scenario digests and evidence source revisions.
 * Persistence/application code must enforce one active instance per intended gate cycle.
 */
public record DevelopmentGateInstance(
        UUID instanceId,
        TenantId tenantId,
        UUID gateDefinitionId,
        int gateDefinitionVersion,
        String gateCode,
        UUID opportunityId,
        long opportunityVersion,
        UUID feasibilityCaseId,
        long feasibilityCaseVersion,
        List<FeasibilityScenarioSnapshot> scenarios,
        List<EvidenceReference> evidence,
        Instant openedAt) {

    public DevelopmentGateInstance {
        Objects.requireNonNull(instanceId, "instanceId");
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(gateDefinitionId, "gateDefinitionId");
        if (gateDefinitionVersion < 1) throw new IllegalArgumentException("gateDefinitionVersion must be positive");
        gateCode = requireText(gateCode, "gateCode");
        Objects.requireNonNull(opportunityId, "opportunityId");
        Objects.requireNonNull(feasibilityCaseId, "feasibilityCaseId");
        if (opportunityVersion < 0 || feasibilityCaseVersion < 0) {
            throw new IllegalArgumentException("Aggregate versions must not be negative");
        }
        scenarios = List.copyOf(Objects.requireNonNull(scenarios, "scenarios"));
        evidence = List.copyOf(Objects.requireNonNull(evidence, "evidence"));
        Objects.requireNonNull(openedAt, "openedAt");
        if (scenarios.isEmpty()) throw new IllegalArgumentException("A gate must bind at least one scenario snapshot");
    }

    public static DevelopmentGateInstance open(DevelopmentGateDefinition definition,
            DevelopmentOpportunity opportunity, FeasibilityCase feasibilityCase, Instant openedAt) {
        Objects.requireNonNull(definition, "definition");
        Objects.requireNonNull(opportunity, "opportunity");
        Objects.requireNonNull(feasibilityCase, "feasibilityCase");
        Objects.requireNonNull(openedAt, "openedAt");
        if (!opportunity.tenantId().equals(feasibilityCase.tenantId())) {
            throw new IllegalArgumentException("Opportunity and feasibility case must belong to the same tenant");
        }
        if (!opportunity.id().equals(feasibilityCase.opportunityId())) {
            throw new IllegalArgumentException("Feasibility case belongs to a different opportunity");
        }
        if (feasibilityCase.status() != FeasibilityStatus.REVIEWED
                && feasibilityCase.status() != FeasibilityStatus.RECOMMENDED) {
            throw new IllegalStateException("Gate review requires a reviewed feasibility case");
        }
        if (openedAt.isBefore(opportunity.updatedAt()) || openedAt.isBefore(feasibilityCase.updatedAt())) {
            throw new IllegalArgumentException("Gate opening time must not precede its source revisions");
        }
        for (String requiredType : definition.requiredEvidenceTypes()) {
            boolean present = feasibilityCase.evidence().stream()
                    .anyMatch(reference -> reference.evidenceType().equals(requiredType)
                            && reference.isValidAt(openedAt));
            if (!present) throw new IllegalStateException("Required current evidence is missing: " + requiredType);
        }
        return new DevelopmentGateInstance(UUID.randomUUID(), opportunity.tenantId(),
                definition.definitionId(), definition.version(), definition.gateCode(),
                opportunity.id().value(), opportunity.version(), feasibilityCase.id().value(),
                feasibilityCase.version(), feasibilityCase.scenarioSnapshots(),
                feasibilityCase.evidence(), openedAt);
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }
}
