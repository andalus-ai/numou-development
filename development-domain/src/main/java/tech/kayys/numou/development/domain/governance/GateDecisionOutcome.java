package tech.kayys.numou.development.domain.governance;

/** Development-gate outcomes; these do not imply external statutory or financial authority. */
public enum GateDecisionOutcome {
    APPROVED, APPROVED_WITH_CONDITIONS, REJECTED, DEFERRED, RETURNED_FOR_REVISION
}
