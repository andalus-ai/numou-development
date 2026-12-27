package tech.kayys.numou.development.domain.opportunity;

import tech.kayys.numou.development.domain.identifier.DevelopmentOpportunityId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Aggregate root for the qualification of a development opportunity. */
public final class DevelopmentOpportunity {
    private final DevelopmentOpportunityId id;
    private final TenantId tenantId;
    private final String title;
    private final String description;
    private final OpportunityStatus status;
    private final List<OpportunitySubjectReference> subjects;
    private final long version;
    private final Instant createdAt;
    private final Instant updatedAt;

    private DevelopmentOpportunity(DevelopmentOpportunityId id, TenantId tenantId,
            String title, String description, OpportunityStatus status,
            List<OpportunitySubjectReference> subjects, long version,
            Instant createdAt, Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.title = requireText(title, "title");
        this.description = description == null ? "" : description.trim();
        this.status = Objects.requireNonNull(status, "status");
        this.subjects = List.copyOf(subjects);
        this.version = version;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        if (version < 0) throw new IllegalArgumentException("version must not be negative");
    }

    public static DevelopmentOpportunity capture(TenantId tenantId, String title,
            String description, Instant occurredAt) {
        Objects.requireNonNull(occurredAt, "occurredAt");
        return new DevelopmentOpportunity(DevelopmentOpportunityId.generate(), tenantId,
                title, description, OpportunityStatus.CAPTURED, List.of(), 0, occurredAt, occurredAt);
    }

    public DevelopmentOpportunity addSubject(OpportunitySubjectReference subject, Instant occurredAt) {
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(occurredAt, "occurredAt");
        if (status == OpportunityStatus.DECLINED) {
            throw new IllegalStateException("A declined opportunity cannot be changed");
        }
        if (occurredAt.isBefore(updatedAt)) {
            throw new IllegalArgumentException("occurredAt must not precede updatedAt");
        }
        List<OpportunitySubjectReference> next = new ArrayList<>(subjects);
        if (next.contains(subject)) throw new IllegalArgumentException("Subject reference already exists");
        next.add(subject);
        return copy(status, next, occurredAt);
    }

    public DevelopmentOpportunity transitionTo(OpportunityStatus target, Instant occurredAt) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(occurredAt, "occurredAt");
        if (occurredAt.isBefore(updatedAt)) {
            throw new IllegalArgumentException("occurredAt must not precede updatedAt");
        }
        boolean allowed = switch (status) {
            case CAPTURED -> target == OpportunityStatus.SCREENING
                    || target == OpportunityStatus.DECLINED || target == OpportunityStatus.ON_HOLD;
            case SCREENING -> target == OpportunityStatus.QUALIFIED
                    || target == OpportunityStatus.DECLINED || target == OpportunityStatus.ON_HOLD;
            case ON_HOLD -> target == OpportunityStatus.SCREENING || target == OpportunityStatus.DECLINED;
            case QUALIFIED, DECLINED -> false;
        };
        if (!allowed) throw new IllegalStateException("Invalid opportunity transition: " + status + " -> " + target);
        return copy(target, subjects, occurredAt);
    }

    private DevelopmentOpportunity copy(OpportunityStatus nextStatus,
            List<OpportunitySubjectReference> nextSubjects, Instant occurredAt) {
        return new DevelopmentOpportunity(id, tenantId, title, description, nextStatus,
                nextSubjects, version + 1, createdAt, occurredAt);
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }

    public DevelopmentOpportunityId id() { return id; }
    public TenantId tenantId() { return tenantId; }
    public String title() { return title; }
    public String description() { return description; }
    public OpportunityStatus status() { return status; }
    public List<OpportunitySubjectReference> subjects() { return subjects; }
    public long version() { return version; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}
