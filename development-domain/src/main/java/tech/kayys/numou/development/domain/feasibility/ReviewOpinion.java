package tech.kayys.numou.development.domain.feasibility;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Immutable opinion tied to a reviewer, channel, criteria version and evidence set. */
public record ReviewOpinion(
        UUID opinionId,
        String reviewerReference,
        ReviewChannel channel,
        ReviewOutcome outcome,
        String rationale,
        String criteriaVersion,
        int reviewRound,
        List<UUID> evidenceIds,
        Instant reviewedAt) {

    public ReviewOpinion {
        Objects.requireNonNull(opinionId, "opinionId");
        reviewerReference = requireText(reviewerReference, "reviewerReference");
        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(outcome, "outcome");
        rationale = requireText(rationale, "rationale");
        criteriaVersion = requireText(criteriaVersion, "criteriaVersion");
        if (reviewRound < 1) throw new IllegalArgumentException("reviewRound must be positive");
        evidenceIds = List.copyOf(Objects.requireNonNull(evidenceIds, "evidenceIds"));
        if (evidenceIds.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("evidenceIds must not contain null");
        }
        Objects.requireNonNull(reviewedAt, "reviewedAt");
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }
}
