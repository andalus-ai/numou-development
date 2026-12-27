package tech.kayys.numou.development.domain.identifier;

import tech.kayys.numou.foundation.domain.identifier.DomainId;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public record DevelopmentOpportunityId(UUID value) implements DomainId<UUID>, Serializable {
    public DevelopmentOpportunityId {
        Objects.requireNonNull(value, "DevelopmentOpportunityId value must not be null");
    }

    public static DevelopmentOpportunityId generate() {
        return new DevelopmentOpportunityId(UUID.randomUUID());
    }

    public static DevelopmentOpportunityId of(UUID value) {
        return new DevelopmentOpportunityId(value);
    }
}
