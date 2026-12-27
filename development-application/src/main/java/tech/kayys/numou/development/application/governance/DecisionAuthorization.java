package tech.kayys.numou.development.application.governance;

import tech.kayys.numou.development.domain.governance.DevelopmentGateDefinition;
import tech.kayys.numou.development.domain.governance.DevelopmentGateInstance;
import tech.kayys.numou.foundation.application.context.ExecutionContext;

/** Adapter backed by the platform's trusted identity and authorization service. */
@FunctionalInterface
public interface DecisionAuthorization {
    DecisionAuthority authorize(ExecutionContext context, DevelopmentGateInstance gate,
            DevelopmentGateDefinition definition);
}
