package tech.kayys.numou.development.domain.governance;

import java.time.Duration;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Immutable version of a development gate's criteria and approval policy. */
public record DevelopmentGateDefinition(
        UUID definitionId,
        String gateCode,
        int version,
        String profileKey,
        String criteriaVersion,
        Set<String> requiredEvidenceTypes,
        Set<String> requiredAuthorityRoles,
        GateApprovalPolicy approvalPolicy,
        Duration decisionValidity) {

    public DevelopmentGateDefinition {
        Objects.requireNonNull(definitionId, "definitionId");
        gateCode = requireText(gateCode, "gateCode");
        profileKey = requireText(profileKey, "profileKey");
        criteriaVersion = requireText(criteriaVersion, "criteriaVersion");
        if (version < 1) throw new IllegalArgumentException("version must be positive");
        requiredEvidenceTypes = Set.copyOf(Objects.requireNonNull(requiredEvidenceTypes, "requiredEvidenceTypes"));
        requiredAuthorityRoles = Set.copyOf(Objects.requireNonNull(requiredAuthorityRoles, "requiredAuthorityRoles"));
        requiredEvidenceTypes.forEach(value -> requireText(value, "required evidence type"));
        requiredAuthorityRoles.forEach(value -> requireText(value, "required authority role"));
        Objects.requireNonNull(approvalPolicy, "approvalPolicy");
        if (decisionValidity != null && (decisionValidity.isZero() || decisionValidity.isNegative())) {
            throw new IllegalArgumentException("decisionValidity must be positive when specified");
        }
    }

    public DevelopmentGateDefinition nextVersion(String nextCriteriaVersion,
            Set<String> nextEvidenceTypes, Set<String> nextAuthorityRoles,
            GateApprovalPolicy nextPolicy, Duration nextValidity) {
        return new DevelopmentGateDefinition(definitionId, gateCode, version + 1, profileKey,
                nextCriteriaVersion, nextEvidenceTypes, nextAuthorityRoles, nextPolicy, nextValidity);
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }
}
