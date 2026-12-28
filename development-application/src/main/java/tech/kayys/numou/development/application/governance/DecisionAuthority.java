package tech.kayys.numou.development.application.governance;

import java.util.List;
import java.util.Objects;

/** Authority established by a trusted authorization adapter, never accepted from the command payload. */
public record DecisionAuthority(String authorityReference, List<String> roles) {
    public DecisionAuthority {
        Objects.requireNonNull(authorityReference, "authorityReference");
        if (authorityReference.isBlank()) throw new IllegalArgumentException("authorityReference must not be blank");
        roles = List.copyOf(Objects.requireNonNull(roles, "roles"));
    }
}
