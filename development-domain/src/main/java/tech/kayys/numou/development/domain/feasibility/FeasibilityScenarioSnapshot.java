package tech.kayys.numou.development.domain.feasibility;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

/** Deterministic digest of one immutable scenario revision and its assumptions. */
public record FeasibilityScenarioSnapshot(
        UUID scenarioId,
        int revision,
        String name,
        Map<String, String> assumptions,
        String sha256) {

    public FeasibilityScenarioSnapshot {
        Objects.requireNonNull(scenarioId, "scenarioId");
        if (revision < 1) throw new IllegalArgumentException("revision must be positive");
        Objects.requireNonNull(name, "name");
        assumptions = Map.copyOf(Objects.requireNonNull(assumptions, "assumptions"));
        Objects.requireNonNull(sha256, "sha256");
    }

    public static FeasibilityScenarioSnapshot from(FeasibilityScenario scenario) {
        Objects.requireNonNull(scenario, "scenario");
        StringBuilder canonical = new StringBuilder()
                .append(scenario.scenarioId()).append('\n')
                .append(scenario.revision()).append('\n')
                .append(scenario.name()).append('\n');
        new TreeMap<>(scenario.assumptions()).forEach((key, value) ->
                canonical.append(key.length()).append(':').append(key)
                        .append(value.length()).append(':').append(value).append('\n'));
        try {
            String digest = HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256")
                            .digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
            return new FeasibilityScenarioSnapshot(scenario.scenarioId(), scenario.revision(),
                    scenario.name(), scenario.assumptions(), digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", impossible);
        }
    }
}
