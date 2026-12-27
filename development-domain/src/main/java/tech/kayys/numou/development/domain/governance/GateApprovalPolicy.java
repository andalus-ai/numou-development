package tech.kayys.numou.development.domain.governance;

import tech.kayys.numou.development.domain.feasibility.ReviewChannel;
import tech.kayys.numou.development.domain.feasibility.ReviewOpinion;
import tech.kayys.numou.development.domain.feasibility.ReviewOutcome;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/** Version-pinned, configurable review policy. Council is simply one optional channel. */
public record GateApprovalPolicy(
        Set<ReviewChannel> requiredChannels,
        int minimumAcceptableOpinions,
        Set<GateDecisionOutcome> permittedOutcomes) {

    public GateApprovalPolicy {
        requiredChannels = Set.copyOf(Objects.requireNonNull(requiredChannels, "requiredChannels"));
        permittedOutcomes = Set.copyOf(Objects.requireNonNull(permittedOutcomes, "permittedOutcomes"));
        if (minimumAcceptableOpinions < 0) {
            throw new IllegalArgumentException("minimumAcceptableOpinions must not be negative");
        }
        if (permittedOutcomes.isEmpty()) {
            throw new IllegalArgumentException("At least one decision outcome must be permitted");
        }
        if (requiredChannels.contains(null) || permittedOutcomes.contains(null)) {
            throw new IllegalArgumentException("Policy entries must not be null");
        }
    }

    public static GateApprovalPolicy permissive() {
        return new GateApprovalPolicy(EnumSet.noneOf(ReviewChannel.class), 0,
                EnumSet.allOf(GateDecisionOutcome.class));
    }

    public void validate(GateDecisionOutcome outcome, java.util.List<ReviewOpinion> opinions) {
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(opinions, "opinions");
        if (!permittedOutcomes.contains(outcome)) {
            throw new IllegalStateException("Decision outcome is not permitted by this gate policy");
        }
        if (outcome != GateDecisionOutcome.APPROVED
                && outcome != GateDecisionOutcome.APPROVED_WITH_CONDITIONS) return;

        Set<ReviewChannel> acceptableChannels = EnumSet.noneOf(ReviewChannel.class);
        java.util.Set<String> acceptableReviewers = new java.util.HashSet<>();
        java.util.Set<java.util.UUID> opinionIds = new java.util.HashSet<>();
        for (ReviewOpinion opinion : opinions) {
            if (!opinionIds.add(opinion.opinionId())) {
                throw new IllegalArgumentException("A review opinion cannot be counted more than once");
            }
            if (opinion.outcome() == ReviewOutcome.ACCEPTABLE
                    || opinion.outcome() == ReviewOutcome.ACCEPTABLE_WITH_CONDITIONS) {
                acceptableReviewers.add(opinion.reviewerReference());
                acceptableChannels.add(opinion.channel());
            }
        }
        if (acceptableReviewers.size() < minimumAcceptableOpinions) {
            throw new IllegalStateException("Minimum acceptable review opinion count was not met");
        }
        if (!acceptableChannels.containsAll(requiredChannels)) {
            throw new IllegalStateException("Required review channels are not satisfied");
        }
    }
}
