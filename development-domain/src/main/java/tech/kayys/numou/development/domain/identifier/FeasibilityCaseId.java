package tech.kayys.numou.development.domain.identifier;

import tech.kayys.numou.foundation.domain.identifier.DomainId;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public record FeasibilityCaseId(UUID value) implements DomainId<UUID>, Serializable {
    public FeasibilityCaseId {
        Objects.requireNonNull(value, "FeasibilityCaseId value must not be null");
    }

    public static FeasibilityCaseId generate() {
        return new FeasibilityCaseId(UUID.randomUUID());
    }

    public static FeasibilityCaseId of(UUID value) {
        return new FeasibilityCaseId(value);
    }
}
