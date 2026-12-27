package tech.kayys.numou.development.domain.feasibility;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** A recorded limitation or condition; it does not itself assert a legal or technical conclusion. */
public record FeasibilityConstraint(
        UUID constraintId,
        ConstraintCategory category,
        ConstraintSeverity severity,
        String description,
        Optional<UUID> supportingEvidenceId) {

    public FeasibilityConstraint {
        Objects.requireNonNull(constraintId, "constraintId");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(severity, "severity");
        description = requireText(description, "description");
        supportingEvidenceId = Objects.requireNonNull(supportingEvidenceId, "supportingEvidenceId");
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }
}
