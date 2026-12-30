package tech.kayys.numou.development.adapter.postgres;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jdk8.Jdk8Module;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.development.domain.governance.DevelopmentDecision;

/** JSONB codec for the immutable, versioned decision snapshot. */
@ApplicationScoped
public class DevelopmentDecisionJsonCodec {
    private final ObjectMapper mapper;

    @Inject
    public DevelopmentDecisionJsonCodec(ObjectMapper mapper) {
        this.mapper = mapper.copy().registerModule(new Jdk8Module()).registerModule(new JavaTimeModule());
    }

    public String encode(DevelopmentDecision decision) {
        try {
            return mapper.writeValueAsString(decision);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Unable to encode development decision snapshot", e);
        }
    }

    public DevelopmentDecision decode(String payload) {
        try {
            return mapper.readValue(payload, DevelopmentDecision.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Persisted development decision snapshot is invalid", e);
        }
    }
}
