package tech.kayys.numou.development.domain.opportunity;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class DevelopmentOpportunityTest {
    private static final Instant NOW = Instant.parse("2026-12-28T00:00:00Z");

    @Test
    void capturesUnverifiedOpportunityBeforeAnyMasterRecordExists() {
        DevelopmentOpportunity opportunity = DevelopmentOpportunity.capture(
                TenantId.generate(), "North site concept", "Initial lead", NOW);

        assertEquals(OpportunityStatus.CAPTURED, opportunity.status());
        assertTrue(opportunity.subjects().isEmpty());
        assertEquals(0, opportunity.version());
    }

    @Test
    void acceptsUnverifiedExternalSubjectWithoutSourceRevision() {
        var subject = OpportunitySubjectReference.unverified(
                "real-estate", "land-parcel-lead", "lead-42",
                SubjectRelationship.PRIMARY_SITE, "broker submission");

        var opportunity = DevelopmentOpportunity.capture(
                TenantId.generate(), "Site lead", "", NOW).addSubject(subject, NOW.plusSeconds(1));

        assertEquals(SubjectVerification.UNVERIFIED, opportunity.subjects().getFirst().verification());
        assertEquals(1, opportunity.version());
    }

    @Test
    void verifiedSubjectRequiresSourceRevision() {
        assertThrows(IllegalArgumentException.class, () -> new OpportunitySubjectReference(
                "real-estate", "land-parcel", "parcel-1", java.util.Optional.empty(),
                SubjectRelationship.PRIMARY_SITE, SubjectVerification.VERIFIED, "registry"));
    }

    @Test
    void enforcesLifecycleTransitionsAndTerminalStates() {
        var captured = DevelopmentOpportunity.capture(TenantId.generate(), "A", "", NOW);
        var screening = captured.transitionTo(OpportunityStatus.SCREENING, NOW.plusSeconds(1));
        var qualified = screening.transitionTo(OpportunityStatus.QUALIFIED, NOW.plusSeconds(2));

        assertEquals(2, qualified.version());
        assertThrows(IllegalStateException.class,
                () -> qualified.transitionTo(OpportunityStatus.SCREENING, NOW.plusSeconds(3)));
    }

    @Test
    void rejectsTimeMovingBackwards() {
        var opportunity = DevelopmentOpportunity.capture(TenantId.generate(), "A", "", NOW);
        assertThrows(IllegalArgumentException.class,
                () -> opportunity.transitionTo(OpportunityStatus.SCREENING, NOW.minusSeconds(1)));
    }
}
