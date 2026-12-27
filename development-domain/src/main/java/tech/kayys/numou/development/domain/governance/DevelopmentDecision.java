package tech.kayys.numou.development.domain.governance;

import tech.kayys.numou.development.domain.feasibility.ReviewOpinion;
import tech.kayys.numou.development.domain.feasibility.EvidenceReference;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Append-only decision fact bound to a gate instance's exact source revisions. */
public record DevelopmentDecision(
        UUID decisionId,
        TenantId tenantId,
        UUID gateInstanceId,
        UUID gateDefinitionId,
        int gateDefinitionVersion,
        String gateCode,
        UUID opportunityId,
        long opportunityVersion,
        UUID feasibilityCaseId,
        long feasibilityCaseVersion,
        List<String> scenarioDigests,
        List<EvidenceReference> evidence,
        List<UUID> reviewOpinionIds,
        GateDecisionOutcome outcome,
        String authorityReference,
        List<String> authorityRoles,
        String criteriaVersion,
        String rationale,
        List<String> conditions,
        Instant decidedAt,
        Optional<Instant> effectiveUntil,
        Optional<UUID> supersedesDecisionId) {

    public DevelopmentDecision {
        Objects.requireNonNull(decisionId, "decisionId");
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(gateInstanceId, "gateInstanceId");
        Objects.requireNonNull(gateDefinitionId, "gateDefinitionId");
        if (gateDefinitionVersion < 1) throw new IllegalArgumentException("gateDefinitionVersion must be positive");
        gateCode = requireText(gateCode, "gateCode");
        Objects.requireNonNull(opportunityId, "opportunityId");
        Objects.requireNonNull(feasibilityCaseId, "feasibilityCaseId");
        if (opportunityVersion < 0 || feasibilityCaseVersion < 0) {
            throw new IllegalArgumentException("Aggregate versions must not be negative");
        }
        scenarioDigests = List.copyOf(Objects.requireNonNull(scenarioDigests, "scenarioDigests"));
        if (scenarioDigests.isEmpty()) throw new IllegalArgumentException("Decision must bind scenario digests");
        evidence = List.copyOf(Objects.requireNonNull(evidence, "evidence"));
        reviewOpinionIds = List.copyOf(Objects.requireNonNull(reviewOpinionIds, "reviewOpinionIds"));
        Objects.requireNonNull(outcome, "outcome");
        authorityReference = requireText(authorityReference, "authorityReference");
        authorityRoles = List.copyOf(Objects.requireNonNull(authorityRoles, "authorityRoles"));
        criteriaVersion = requireText(criteriaVersion, "criteriaVersion");
        rationale = requireText(rationale, "rationale");
        conditions = List.copyOf(Objects.requireNonNull(conditions, "conditions"));
        Objects.requireNonNull(decidedAt, "decidedAt");
        effectiveUntil = Objects.requireNonNull(effectiveUntil, "effectiveUntil");
        supersedesDecisionId = Objects.requireNonNull(supersedesDecisionId, "supersedesDecisionId");
        if (effectiveUntil.filter(until -> !until.isAfter(decidedAt)).isPresent()) {
            throw new IllegalArgumentException("effectiveUntil must be after decidedAt");
        }
        if (outcome == GateDecisionOutcome.APPROVED_WITH_CONDITIONS && conditions.isEmpty()) {
            throw new IllegalArgumentException("Conditional approval must include at least one condition");
        }
    }

    public static DevelopmentDecision decide(DevelopmentGateDefinition definition,
            DevelopmentGateInstance instance, GateDecisionOutcome outcome,
            String authorityReference, List<String> authorityRoles,
            List<ReviewOpinion> opinions, String rationale, List<String> conditions,
            Instant decidedAt) {
        Objects.requireNonNull(definition, "definition");
        Objects.requireNonNull(instance, "instance");
        if (!definition.definitionId().equals(instance.gateDefinitionId())
                || definition.version() != instance.gateDefinitionVersion()
                || !definition.gateCode().equals(instance.gateCode())) {
            throw new IllegalArgumentException("Gate definition revision does not match the opened gate instance");
        }
        Objects.requireNonNull(authorityRoles, "authorityRoles");
        Objects.requireNonNull(decidedAt, "decidedAt");
        if (decidedAt.isBefore(instance.openedAt())) {
            throw new IllegalArgumentException("Decision cannot precede gate opening");
        }
        if (!authorityRoles.containsAll(definition.requiredAuthorityRoles())) {
            throw new IllegalStateException("Required decision authority roles are missing");
        }
        List<ReviewOpinion> reviewList = List.copyOf(Objects.requireNonNull(opinions, "opinions"));
        definition.approvalPolicy().validate(outcome, reviewList);
        if (reviewList.stream().anyMatch(opinion -> opinion.reviewedAt().isAfter(decidedAt))) {
            throw new IllegalArgumentException("Decision cannot precede a bound review opinion");
        }
        if (reviewList.stream().flatMap(opinion -> opinion.evidenceIds().stream())
                .anyMatch(id -> instance.evidence().stream().noneMatch(reference -> reference.evidenceId().equals(id)))) {
            throw new IllegalArgumentException("Review opinions must cite evidence pinned to this gate instance");
        }
        if (definition.requiredEvidenceTypes().stream().anyMatch(required -> instance.evidence().stream()
                .noneMatch(reference -> reference.evidenceType().equals(required)))) {
            throw new IllegalStateException("Gate instance does not contain all required evidence types");
        }
        return create(instance, outcome, authorityReference, authorityRoles, reviewList,
                definition.criteriaVersion(), rationale, conditions, decidedAt, definition.decisionValidity(),
                Optional.empty());
    }

    public static DevelopmentDecision supersede(DevelopmentDecision prior,
            DevelopmentGateDefinition definition, DevelopmentGateInstance replacementInstance,
            GateDecisionOutcome outcome, String authorityReference, List<String> authorityRoles,
            List<ReviewOpinion> opinions, String rationale, List<String> conditions, Instant decidedAt) {
        Objects.requireNonNull(prior, "prior");
        if (!prior.tenantId().equals(replacementInstance.tenantId())
                || !prior.gateCode().equals(replacementInstance.gateCode())
                || !prior.opportunityId().equals(replacementInstance.opportunityId())) {
            throw new IllegalArgumentException("A successor decision must concern the same tenant, gate and opportunity");
        }
        if (!replacementInstance.openedAt().isAfter(prior.decidedAt())
                || !decidedAt.isAfter(prior.decidedAt())) {
            throw new IllegalArgumentException("A superseding decision must follow the prior decision");
        }
        DevelopmentDecision successor = decide(definition, replacementInstance, outcome,
                authorityReference, authorityRoles, opinions, rationale, conditions, decidedAt);
        return new DevelopmentDecision(successor.decisionId(), successor.tenantId(), successor.gateInstanceId(),
                successor.gateDefinitionId(), successor.gateDefinitionVersion(), successor.gateCode(),
                successor.opportunityId(), successor.opportunityVersion(), successor.feasibilityCaseId(),
                successor.feasibilityCaseVersion(), successor.scenarioDigests(), successor.evidence(),
                successor.reviewOpinionIds(), successor.outcome(), successor.authorityReference(),
                successor.authorityRoles(), successor.criteriaVersion(), successor.rationale(),
                successor.conditions(), successor.decidedAt(), successor.effectiveUntil(), Optional.of(prior.decisionId()));
    }

    private static DevelopmentDecision create(DevelopmentGateInstance instance, GateDecisionOutcome outcome,
            String authorityReference, List<String> authorityRoles, List<ReviewOpinion> opinions,
            String criteriaVersion, String rationale, List<String> conditions, Instant decidedAt,
            java.time.Duration validity, Optional<UUID> supersedes) {
        Objects.requireNonNull(decidedAt, "decidedAt");
        Optional<Instant> until = Optional.ofNullable(validity).map(decidedAt::plus);
        return new DevelopmentDecision(UUID.randomUUID(), instance.tenantId(), instance.instanceId(),
                instance.gateDefinitionId(), instance.gateDefinitionVersion(), instance.gateCode(),
                instance.opportunityId(), instance.opportunityVersion(), instance.feasibilityCaseId(),
                instance.feasibilityCaseVersion(),
                instance.scenarios().stream().map(scenario -> scenario.sha256()).toList(),
                instance.evidence(), opinions.stream().map(ReviewOpinion::opinionId).toList(),
                outcome, authorityReference, authorityRoles, criteriaVersion, rationale, conditions,
                decidedAt, until, supersedes);
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }
}
