package tech.kayys.numou.development.domain.feasibility;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.development.domain.identifier.DevelopmentOpportunityId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.Map;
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
        assertEquals(3, revised.version());
    }

    @Test
    void supportsReviewedRecommendationWithoutTreatingItAsBudgetApproval() {
        var scenario = new FeasibilityScenario(UUID.randomUUID(), 1, "Base", Map.of());
        var result = FeasibilityCase.open(TenantId.generate(), DevelopmentOpportunityId.generate(), NOW)
                .addScenario(scenario, NOW.plusSeconds(1))
                .transitionTo(FeasibilityStatus.IN_REVIEW, NOW.plusSeconds(2))
                .transitionTo(FeasibilityStatus.REVIEWED, NOW.plusSeconds(3))
                .transitionTo(FeasibilityStatus.RECOMMENDED, NOW.plusSeconds(4));
        assertEquals(FeasibilityStatus.RECOMMENDED, result.status());
    }
}
