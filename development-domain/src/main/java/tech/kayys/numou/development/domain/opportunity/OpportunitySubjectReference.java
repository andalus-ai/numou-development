package tech.kayys.numou.development.domain.opportunity;

import java.util.Objects;
import java.util.Optional;

/**
 * A typed pointer to a subject owned by another capability.
 * It deliberately stores references and provenance, not a copy of the subject's master data.
 */
public record OpportunitySubjectReference(
        String capability,
        String subjectType,
        String subjectId,
        Optional<String> sourceRevision,
        SubjectRelationship relationship,
        SubjectVerification verification,
        String provenance) {

    public OpportunitySubjectReference {
        capability = requireText(capability, "capability");
        subjectType = requireText(subjectType, "subjectType");
        subjectId = requireText(subjectId, "subjectId");
        sourceRevision = Objects.requireNonNull(sourceRevision, "sourceRevision")
                .map(value -> requireText(value, "sourceRevision"));
        Objects.requireNonNull(relationship, "relationship");
        Objects.requireNonNull(verification, "verification");
        provenance = requireText(provenance, "provenance");
        if (verification == SubjectVerification.VERIFIED && sourceRevision.isEmpty()) {
            throw new IllegalArgumentException("Verified subjects require a source revision");
        }
    }

    public static OpportunitySubjectReference unverified(
            String capability, String subjectType, String subjectId,
            SubjectRelationship relationship, String provenance) {
        return new OpportunitySubjectReference(capability, subjectType, subjectId,
                Optional.empty(), relationship, SubjectVerification.UNVERIFIED, provenance);
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }
}
