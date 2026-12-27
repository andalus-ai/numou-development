package tech.kayys.numou.development.domain.governance;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.development.domain.feasibility.*;
import tech.kayys.numou.development.domain.identifier.DevelopmentOpportunityId;
import tech.kayys.numou.development.domain.opportunity.DevelopmentOpportunity;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DevelopmentGovernanceTest {
    private static final Instant NOW = Instant.parse("2026-12-28T00:00:00Z");

    @Test
    void opensRevisionPinnedGateAndCreatesImmutableDecision() {
        var fixture = reviewedFixture();
        var definition = definition(1, GateApprovalPolicy.permissive(), Set.of("technical-report"));
        var instance = DevelopmentGateInstance.open(definition, fixture.opportunity(), fixture.feasibility(), NOW.plusSeconds(10));

        var decision = DevelopmentDecision.decide(definition, instance, GateDecisionOutcome.APPROVED,
                "authority:committee-7", List.of("development-approver"), fixture.opinions(),
                "Criteria satisfied for this baseline", List.of(), NOW.plusSeconds(11));

        assertEquals(fixture.opportunity().version(), decision.opportunityVersion());
        assertEquals(fixture.feasibility().version(), decision.feasibilityCaseVersion());
        assertEquals(instance.scenarios().getFirst().sha256(), decision.scenarioDigests().getFirst());
        assertEquals("source-rev-4", decision.evidence().getFirst().sourceRevision());
        assertTrue(decision.supersedesDecisionId().isEmpty());
    }

    @Test
    void gatePolicyRequiresConfiguredChannelsAndQuorumButNotCouncilByDefault() {
        var fixture = reviewedFixture();
        var policy = new GateApprovalPolicy(Set.of(ReviewChannel.TECHNICAL), 1,
                Set.of(GateDecisionOutcome.APPROVED, GateDecisionOutcome.DEFERRED));
        var definition = definition(1, policy, Set.of("technical-report"));
        var instance = DevelopmentGateInstance.open(definition, fixture.opportunity(), fixture.feasibility(), NOW.plusSeconds(10));

        assertThrows(IllegalStateException.class, () -> DevelopmentDecision.decide(definition, instance,
                GateDecisionOutcome.APPROVED, "authority:committee-7", List.of("development-approver"),
                List.of(), "No opinion supplied", List.of(), NOW.plusSeconds(11)));
        assertDoesNotThrow(() -> DevelopmentDecision.decide(definition, instance,
                GateDecisionOutcome.APPROVED, "authority:committee-7", List.of("development-approver"),
                fixture.opinions(), "Technical review accepted", List.of(), NOW.plusSeconds(11)));
        assertThrows(IllegalArgumentException.class, () -> DevelopmentDecision.decide(definition, instance,
                GateDecisionOutcome.APPROVED, "authority:committee-7", List.of("development-approver"),
                List.of(fixture.opinions().getFirst(), fixture.opinions().getFirst()),
                "Duplicate opinion must not inflate quorum", List.of(), NOW.plusSeconds(11)));
    }

    @Test
    void definitionVersionAndAuthorityArePinnedAndEnforced() {
        var fixture = reviewedFixture();
        var definition = definition(1, GateApprovalPolicy.permissive(), Set.of("technical-report"));
        var instance = DevelopmentGateInstance.open(definition, fixture.opportunity(), fixture.feasibility(), NOW.plusSeconds(10));
        var changedDefinition = definition.nextVersion("criteria-2", Set.of("technical-report"),
                Set.of("development-approver"), GateApprovalPolicy.permissive(), null);

        assertThrows(IllegalArgumentException.class, () -> DevelopmentDecision.decide(changedDefinition, instance,
                GateDecisionOutcome.APPROVED, "authority:committee-7", List.of("development-approver"),
                fixture.opinions(), "Rationale", List.of(), NOW.plusSeconds(11)));
        assertThrows(IllegalStateException.class, () -> DevelopmentDecision.decide(definition, instance,
                GateDecisionOutcome.APPROVED, "authority:committee-7", List.of(),
                fixture.opinions(), "Rationale", List.of(), NOW.plusSeconds(11)));
    }

    @Test
    void successorDecisionReferencesPriorDecisionAndNewExactBaseline() {
        var fixture = reviewedFixture();
        var definition = definition(1, GateApprovalPolicy.permissive(), Set.of("technical-report"));
        var firstInstance = DevelopmentGateInstance.open(definition, fixture.opportunity(), fixture.feasibility(), NOW.plusSeconds(10));
        var prior = DevelopmentDecision.decide(definition, firstInstance, GateDecisionOutcome.DEFERRED,
                "authority:committee-7", List.of("development-approver"), fixture.opinions(),
                "Additional evidence requested", List.of(), NOW.plusSeconds(11));

        var successorInstance = DevelopmentGateInstance.open(definition, fixture.opportunity(), fixture.feasibility(), NOW.plusSeconds(12));
        var successor = DevelopmentDecision.supersede(prior, definition, successorInstance,
                GateDecisionOutcome.APPROVED, "authority:committee-8", List.of("development-approver"),
                fixture.opinions(), "Requested evidence reviewed", List.of(), NOW.plusSeconds(13));

        assertEquals(Optional.of(prior.decisionId()), successor.supersedesDecisionId());
        assertNotEquals(prior.decisionId(), successor.decisionId());
        assertEquals(prior.scenarioDigests(), successor.scenarioDigests());
    }

    @Test
    void conditionalApprovalRequiresConditions() {
        var fixture = reviewedFixture();
        var definition = definition(1, GateApprovalPolicy.permissive(), Set.of("technical-report"));
        var instance = DevelopmentGateInstance.open(definition, fixture.opportunity(), fixture.feasibility(), NOW.plusSeconds(10));
        assertThrows(IllegalArgumentException.class, () -> DevelopmentDecision.decide(definition, instance,
                GateDecisionOutcome.APPROVED_WITH_CONDITIONS, "authority:committee-7",
                List.of("development-approver"), fixture.opinions(), "Conditional approval", List.of(),
                NOW.plusSeconds(11)));
    }

    private static DevelopmentGateDefinition definition(int version, GateApprovalPolicy policy, Set<String> evidenceTypes) {
        return new DevelopmentGateDefinition(UUID.fromString("00000000-0000-0000-0000-000000000123"),
                "FEASIBILITY_APPROVAL", version, "general-development", "criteria-1",
                evidenceTypes, Set.of("development-approver"), policy, null);
    }

    private static Fixture reviewedFixture() {
        var tenant = TenantId.generate();
        var opportunity = DevelopmentOpportunity.capture(tenant, "Mixed-use opportunity", "Assessment", NOW);
        var evidenceId = UUID.randomUUID();
        var evidence = new EvidenceReference(evidenceId, "document", "technical-report",
                "document-44", "source-rev-4", "sha256:0123456789abcdef", NOW, Optional.empty());
        var feasibility = FeasibilityCase.open(tenant, opportunity.id(), NOW)
                .addScenario(new FeasibilityScenario(UUID.randomUUID(), 1, "Base", Map.of("yield", "estimate")), NOW.plusSeconds(1))
                .addEvidence(evidence, NOW.plusSeconds(2))
                .transitionTo(FeasibilityStatus.IN_REVIEW, NOW.plusSeconds(3));
        var opinion = new ReviewOpinion(UUID.randomUUID(), "reviewer:technical-1",
                ReviewChannel.TECHNICAL, ReviewOutcome.ACCEPTABLE,
                "Technical assumptions reviewed", "review-criteria-1", 1,
                List.of(evidenceId), NOW.plusSeconds(4));
        feasibility = feasibility.recordReviewOpinion(opinion)
                .transitionTo(FeasibilityStatus.REVIEWED, NOW.plusSeconds(5));
        return new Fixture(opportunity, feasibility, List.of(opinion));
    }

    private record Fixture(DevelopmentOpportunity opportunity, FeasibilityCase feasibility,
            List<ReviewOpinion> opinions) { }
}
