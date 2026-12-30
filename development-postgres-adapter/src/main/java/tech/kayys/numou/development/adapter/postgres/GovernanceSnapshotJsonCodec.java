package tech.kayys.numou.development.adapter.postgres;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jdk8.Jdk8Module;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/** JSONB codec for immutable, versioned governance snapshots. */
@ApplicationScoped
public class GovernanceSnapshotJsonCodec {
    private final ObjectMapper mapper;

    @Inject
    public GovernanceSnapshotJsonCodec(ObjectMapper mapper) {
        this.mapper = mapper.copy().registerModule(new Jdk8Module()).registerModule(new JavaTimeModule());
    }

    public String encode(Object snapshot) {
        try {
            return mapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Unable to encode governance snapshot", e);
        }
    }

    public <T> T decode(String payload, Class<T> type) {
        try {
            return mapper.readValue(payload, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Persisted governance snapshot is invalid: " + type.getSimpleName(), e);
        }
    }
}
