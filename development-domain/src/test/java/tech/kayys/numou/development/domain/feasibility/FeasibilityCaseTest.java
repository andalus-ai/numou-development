package tech.kayys.numou.development.domain.feasibility;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.development.domain.identifier.DevelopmentOpportunityId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FeasibilityCaseTest {
    private static final Instant NOW = Instant.parse("2026-12-28T00:00:00Z");

    @Test
    void requiresScenarioBeforeEnteringReviewAndLocksScenarioSetAfterDraft() {
        var feasibility = FeasibilityCase.open(TenantId.generate(), DevelopmentOpportunityId.generate(), NOW);
        assertThrows(IllegalStateException.class,
                () -> feasibility.transitionTo(FeasibilityStatus.IN_REVIEW, NOW.plusSeconds(1)));

        var scenario = new FeasibilityScenario(UUID.randomUUID(), 1, "Base case",
                Map.of("planning-assumption", "subject to authority confirmation"));
        var withScenario = feasibility.addScenario(scenario, NOW.plusSeconds(1));
        var inReview = withScenario.transitionTo(FeasibilityStatus.IN_REVIEW, NOW.plusSeconds(2));

        assertEquals(FeasibilityStatus.IN_REVIEW, inReview.status());
        assertThrows(IllegalStateException.class,
                () -> inReview.addScenario(new FeasibilityScenario(scenario.scenarioId(), 2,
                        "Revised base case", Map.of()), NOW.plusSeconds(3)));
    }

    @Test
    void scenarioRevisionsMustBeSequentialAndImmutable() {
        var feasibility = FeasibilityCase.open(TenantId.generate(), DevelopmentOpportunityId.generate(), NOW);
        var scenarioId = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> feasibility.addScenario(
                new FeasibilityScenario(scenarioId, 2, "Revision 2", Map.of()), NOW.plusSeconds(1)));
        var revisionOne = new FeasibilityScenario(scenarioId, 1, "Revision 1", Map.of("yield", "estimate"));
        var revisionTwo = new FeasibilityScenario(scenarioId, 2, "Revision 2", Map.of("yield", "updated"));
        var revised = feasibility.addScenario(revisionOne, NOW.plusSeconds(1))
                .addScenario(revisionTwo, NOW.plusSeconds(2));
        assertEquals(2, revised.scenarios().size());
        assertEquals(2, revised.version());
    }

    @Test
    void scenarioSnapshotIsDeterministicAcrossMapIterationOrder() {
        UUID scenarioId = UUID.randomUUID();
        var left = new FeasibilityScenario(scenarioId, 1, "Base",
                Map.of("zoning", "mixed", "yield", "estimate"));
        var right = new FeasibilityScenario(scenarioId, 1, "Base",
                Map.of("yield", "estimate", "zoning", "mixed"));

        assertEquals(FeasibilityScenarioSnapshot.from(left).sha256(),
                FeasibilityScenarioSnapshot.from(right).sha256());
        assertEquals(64, FeasibilityScenarioSnapshot.from(left).sha256().length());
        assertThrows(IllegalArgumentException.class, () -> new FeasibilityScenarioSnapshot(
                scenarioId, 1, "Base", Map.of("yield", "estimate", "zoning", "mixed"), "tampered"));
    }

    @Test
    void evidenceAndConstraintsAreCapturedBeforeReviewAndRemainFrozen() {
        UUID evidenceId = UUID.randomUUID();
        var evidence = new EvidenceReference(evidenceId, "document", "title-search",
                "document-17", "rev-3", "sha256:abc123", NOW,
                Optional.of(NOW.plusSeconds(3600)));
        var feasibility = FeasibilityCase.open(TenantId.generate(), DevelopmentOpportunityId.generate(), NOW)
                .addEvidence(evidence, NOW.plusSeconds(1))
                .addConstraint(new FeasibilityConstraint(UUID.randomUUID(),
                        ConstraintCategory.LAND_AND_TITLE, ConstraintSeverity.MATERIAL,
                        "Title verification remains outstanding", Optional.of(evidenceId)), NOW.plusSeconds(2))
                .addScenario(new FeasibilityScenario(UUID.randomUUID(), 1, "Base", Map.of()), NOW.plusSeconds(3));

        assertTrue(evidence.isValidAt(NOW.plusSeconds(30)));
        assertFalse(evidence.isValidAt(NOW.plusSeconds(7200)));
        var inReview = feasibility.transitionTo(FeasibilityStatus.IN_REVIEW, NOW.plusSeconds(4));
        assertEquals(1, inReview.evidence().size());
        assertEquals(1, inReview.constraints().size());
        assertThrows(IllegalStateException.class, () -> inReview.addEvidence(evidence, NOW.plusSeconds(5)));
        assertThrows(IllegalStateException.class, () -> inReview.addConstraint(
                new FeasibilityConstraint(UUID.randomUUID(), ConstraintCategory.OTHER,
                        ConstraintSeverity.LOW, "Additional note", Optional.empty()), NOW.plusSeconds(5)));
    }

    @Test
    void reviewOpinionMustReferenceCaseEvidenceAndBeRecordedBeforeReviewed() {
        UUID evidenceId = UUID.randomUUID();
        var evidence = new EvidenceReference(evidenceId, "document", "planning-note",
                "doc-1", "v1", "sha256:deadbeef", NOW, Optional.empty());
        var draft = FeasibilityCase.open(TenantId.generate(), DevelopmentOpportunityId.generate(), NOW)
                .addEvidence(evidence, NOW.plusSeconds(1))
                .addScenario(new FeasibilityScenario(UUID.randomUUID(), 1, "Base", Map.of()), NOW.plusSeconds(2));
        var inReview = draft.transitionTo(FeasibilityStatus.IN_REVIEW, NOW.plusSeconds(3));

        assertThrows(IllegalStateException.class,
                () -> inReview.transitionTo(FeasibilityStatus.REVIEWED, NOW.plusSeconds(4)));
        var unsupported = opinion(UUID.randomUUID(), UUID.randomUUID(), NOW.plusSeconds(4));
        assertThrows(IllegalArgumentException.class, () -> inReview.recordReviewOpinion(unsupported));

        var opinion = opinion(UUID.randomUUID(), evidenceId, NOW.plusSeconds(4));
        var reviewed = inReview.recordReviewOpinion(opinion)
                .transitionTo(FeasibilityStatus.REVIEWED, NOW.plusSeconds(5));

        assertEquals(FeasibilityStatus.REVIEWED, reviewed.status());
        assertEquals(1, reviewed.reviewOpinions().size());
        assertEquals("criteria-2026.1", reviewed.reviewOpinions().getFirst().criteriaVersion());
    }

    @Test
    void supportsRecommendationWithoutTreatingItAsBudgetApproval() {
        var scenario = new FeasibilityScenario(UUID.randomUUID(), 1, "Base", Map.of());
        var evidence = new EvidenceReference(UUID.randomUUID(), "document", "feasibility-report",
                "doc-2", "v1", "sha256:bead", NOW, Optional.empty());
        var result = FeasibilityCase.open(TenantId.generate(), DevelopmentOpportunityId.generate(), NOW)
                .addScenario(scenario, NOW.plusSeconds(1))
                .addEvidence(evidence, NOW.plusSeconds(2))
                .transitionTo(FeasibilityStatus.IN_REVIEW, NOW.plusSeconds(3))
                .recordReviewOpinion(opinion(UUID.randomUUID(), evidence.evidenceId(), NOW.plusSeconds(4)))
                .transitionTo(FeasibilityStatus.REVIEWED, NOW.plusSeconds(5))
                .transitionTo(FeasibilityStatus.RECOMMENDED, NOW.plusSeconds(6));
        assertEquals(FeasibilityStatus.RECOMMENDED, result.status());
    }

    private static ReviewOpinion opinion(UUID opinionId, UUID evidenceId, Instant reviewedAt) {
        return new ReviewOpinion(opinionId, "user:reviewer-1", ReviewChannel.TECHNICAL,
                ReviewOutcome.ACCEPTABLE_WITH_CONDITIONS, "Subject to independent structural review",
                "criteria-2026.1", 1, java.util.List.of(evidenceId), reviewedAt);
    }
}
