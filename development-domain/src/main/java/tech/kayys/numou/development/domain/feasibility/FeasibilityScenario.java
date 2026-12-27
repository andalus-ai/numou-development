package tech.kayys.numou.development.domain.feasibility;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Immutable, explicitly versioned scenario assumptions; no calculation engine is implied. */
public record FeasibilityScenario(
        UUID scenarioId,
        int revision,
        String name,
        Map<String, String> assumptions) {

    public FeasibilityScenario {
        Objects.requireNonNull(scenarioId, "scenarioId");
        if (revision < 1) throw new IllegalArgumentException("revision must be positive");
        name = requireText(name, "name");
        assumptions = Map.copyOf(Objects.requireNonNull(assumptions, "assumptions"));
        assumptions.forEach((key, value) -> {
            requireText(key, "assumption key");
            Objects.requireNonNull(value, "assumption value");
        });
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }
}
