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
        String expected = digest(scenarioId, revision, name, assumptions);
        if (!expected.equals(sha256)) {
            throw new IllegalArgumentException("sha256 does not match the scenario snapshot content");
        }
    }

    public static FeasibilityScenarioSnapshot from(FeasibilityScenario scenario) {
        Objects.requireNonNull(scenario, "scenario");
        return new FeasibilityScenarioSnapshot(scenario.scenarioId(), scenario.revision(),
                scenario.name(), scenario.assumptions(),
                digest(scenario.scenarioId(), scenario.revision(), scenario.name(), scenario.assumptions()));
    }

    private static String digest(UUID scenarioId, int revision, String name, Map<String, String> assumptions) {
        StringBuilder canonical = new StringBuilder()
                .append(scenarioId).append('\n')
                .append(revision).append('\n')
                .append(name).append('\n');
        new TreeMap<>(assumptions).forEach((key, value) ->
                canonical.append(key.length()).append(':').append(key)
                        .append(value.length()).append(':').append(value).append('\n'));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", impossible);
        }
    }
}
