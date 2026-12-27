package tech.kayys.numou.development.domain.feasibility;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Pointer to externally owned evidence; binary content remains with its owning capability. */
public record EvidenceReference(
        UUID evidenceId,
        String ownerCapability,
        String evidenceType,
        String sourceId,
        String sourceRevision,
        String contentDigest,
        Instant observedAt,
        Optional<Instant> validUntil) {

    public EvidenceReference {
        Objects.requireNonNull(evidenceId, "evidenceId");
        ownerCapability = requireText(ownerCapability, "ownerCapability");
        evidenceType = requireText(evidenceType, "evidenceType");
        sourceId = requireText(sourceId, "sourceId");
        sourceRevision = requireText(sourceRevision, "sourceRevision");
        contentDigest = requireText(contentDigest, "contentDigest");
        Objects.requireNonNull(observedAt, "observedAt");
        validUntil = Objects.requireNonNull(validUntil, "validUntil");
        if (validUntil.isPresent() && validUntil.get().isBefore(observedAt)) {
            throw new IllegalArgumentException("validUntil must not precede observedAt");
        }
    }

    public boolean isValidAt(Instant instant) {
        Objects.requireNonNull(instant, "instant");
        return !observedAt.isAfter(instant)
                && validUntil.map(until -> !until.isBefore(instant)).orElse(true);
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }
}
