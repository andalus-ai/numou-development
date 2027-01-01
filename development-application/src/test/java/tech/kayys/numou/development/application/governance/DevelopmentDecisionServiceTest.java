package tech.kayys.numou.development.application.governance;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.development.domain.feasibility.*;
import tech.kayys.numou.development.domain.governance.*;
import tech.kayys.numou.development.domain.opportunity.DevelopmentOpportunity;
import tech.kayys.numou.foundation.application.context.ActorId;
import tech.kayys.numou.foundation.application.context.ExecutionContext;
import tech.kayys.numou.foundation.application.transaction.TransactionRunner;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class DevelopmentDecisionServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-28T00:00:00Z");

    @Test
    void recordsDecisionAndReturnsSameDecisionForIdenticalRetry() {
        var fixture = new Fixture();
        var service = fixture.service();
        var command = fixture.command("request-1");
        var first = service.record(fixture.context(), command);
        var replay = service.record(fixture.context(), command);

        assertEquals(first.decisionId(), replay.decisionId());
        assertEquals(1, fixture.savedDecisions.size());
        assertEquals(1, fixture.idempotencyRows.size());
    }

    @Test
    void rejectsIdempotencyKeyReuseWithDifferentPayload() {
        var fixture = new Fixture();
        var service = fixture.service();
        service.record(fixture.context(), fixture.command("request-2"));
        var changed = new RecordDevelopmentDecision(fixture.gate.instanceId(), GateDecisionOutcome.DEFERRED,
                "Changed outcome", List.of(), List.of(fixture.opinion.opinionId()), Optional.empty(), "request-2");

        assertThrows(DecisionCommandConflictException.class,
                () -> service.record(fixture.context(), changed));
        assertEquals(1, fixture.savedDecisions.size());
    }

    @Test
    void distinguishesPayloadsThatWouldCollideUnderDelimiterConcatenation() {
        var fixture = new Fixture();
        var service = fixture.service();
        var first = new RecordDevelopmentDecision(fixture.gate.instanceId(), GateDecisionOutcome.APPROVED,
                "Approved|condition", List.of("later"), List.of(fixture.opinion.opinionId()),
                Optional.empty(), "request-canonical");
        var second = new RecordDevelopmentDecision(fixture.gate.instanceId(), GateDecisionOutcome.APPROVED,
                "Approved", List.of("condition|later"), List.of(fixture.opinion.opinionId()),
                Optional.empty(), "request-canonical");

        service.record(fixture.context(), first);
        assertThrows(DecisionCommandConflictException.class,
                () -> service.record(fixture.context(), second));
        assertEquals(1, fixture.savedDecisions.size());
    }

    @Test
    void recoversWhenAnotherTransactionClaimsTheIdempotencyKey() {
        var fixture = new Fixture();
        fixture.simulateConcurrentClaim = true;
        var result = fixture.service().record(fixture.context(), fixture.command("request-race"));

        assertEquals(1, fixture.savedDecisions.size());
        assertEquals(1, fixture.idempotencyRows.size());
        assertEquals(result.decisionId(), fixture.idempotencyRows.values().iterator().next().decisionId());
    }

    @Test
    void rejectsMissingTenantAndAnonymousActorBeforePersistence() {
        var fixture = new Fixture();
        var service = fixture.service();
        var missingTenant = ExecutionContext.builder().actorId(ActorId.of("user-1")).now(NOW).build();
        assertThrows(IllegalStateException.class,
                () -> service.record(missingTenant, fixture.command("request-3")));

        var anonymous = ExecutionContext.builder().tenantId(fixture.tenant).now(NOW).build();
        assertThrows(SecurityException.class,
                () -> service.record(anonymous, fixture.command("request-4")));
        assertTrue(fixture.savedDecisions.isEmpty());
    }

    @Test
    void rejectsOpinionNotOwnedByTheGateFeasibilityCase() {
        var fixture = new Fixture();
        var service = fixture.service();
        assertThrows(IllegalArgumentException.class,
                () -> service.record(fixture.context(), fixture.command("request-5", List.of(UUID.randomUUID()))));
        assertTrue(fixture.savedDecisions.isEmpty());
    }

    private static final class Fixture {
        final TenantId tenant = TenantId.generate();
        final DevelopmentOpportunity opportunity = DevelopmentOpportunity.capture(tenant,
                "Opportunity", "Assessment", NOW);
        final UUID evidenceId = UUID.randomUUID();
        final EvidenceReference evidence = new EvidenceReference(evidenceId, "document", "technical-report",
                "document-1", "rev-1", "sha256:abc", NOW, Optional.empty());
        final ReviewOpinion opinion = new ReviewOpinion(UUID.randomUUID(), "reviewer:1",
                ReviewChannel.TECHNICAL, ReviewOutcome.ACCEPTABLE, "Reviewed", "criteria-1", 1,
                List.of(evidenceId), NOW.plusSeconds(4));
        final FeasibilityCase feasibility = FeasibilityCase.open(tenant, opportunity.id(), NOW)
                .addScenario(new FeasibilityScenario(UUID.randomUUID(), 1, "Base", Map.of("yield", "estimate")), NOW.plusSeconds(1))
                .addEvidence(evidence, NOW.plusSeconds(2))
                .transitionTo(FeasibilityStatus.IN_REVIEW, NOW.plusSeconds(3))
                .recordReviewOpinion(opinion)
                .transitionTo(FeasibilityStatus.REVIEWED, NOW.plusSeconds(5));
        final DevelopmentGateDefinition definition = new DevelopmentGateDefinition(
                UUID.randomUUID(), "FEASIBILITY_APPROVAL", 1, "default", "criteria-1",
                Set.of("technical-report"), Set.of("approver"), GateApprovalPolicy.permissive(), null);
        final DevelopmentGateInstance gate = DevelopmentGateInstance.open(definition, opportunity,
                feasibility, NOW.plusSeconds(6));
        final Map<UUID, DevelopmentDecision> savedDecisions = new HashMap<>();
        final Map<String, GovernanceRepositories.IdempotencyRecord> idempotencyRows = new HashMap<>();
        boolean simulateConcurrentClaim;

        ExecutionContext context() {
            return ExecutionContext.builder().tenantId(tenant).actorId(ActorId.of("user-1"))
                    .now(NOW.plusSeconds(10)).build();
        }

        RecordDevelopmentDecision command(String key) {
            return command(key, List.of(opinion.opinionId()));
        }

        RecordDevelopmentDecision command(String key, List<UUID> opinionIds) {
            return new RecordDevelopmentDecision(gate.instanceId(), GateDecisionOutcome.APPROVED,
                    "Approved against pinned baseline", List.of(), opinionIds, Optional.empty(), key);
        }

        DevelopmentDecisionService service() {
            TransactionRunner tx = new TransactionRunner() {
                @Override public <T> T execute(java.util.function.Supplier<T> operation) { return operation.get(); }
            };
            return new DevelopmentDecisionService(tx,
                    (tenantId, id) -> tenant.equals(tenantId) && gate.instanceId().equals(id)
                            ? Optional.of(gate) : Optional.empty(),
                    (id, version) -> definition.definitionId().equals(id) && definition.version() == version
                            ? Optional.of(definition) : Optional.empty(),
                    (tenantId, caseId, ids) -> tenant.equals(tenantId) && feasibility.id().value().equals(caseId)
                            && ids.contains(opinion.opinionId()) ? List.of(opinion) : List.of(),
                    new GovernanceRepositories.Decisions() {
                        @Override public Optional<DevelopmentDecision> find(TenantId tenantId, UUID id) {
                            return Optional.ofNullable(savedDecisions.get(id))
                                    .filter(value -> value.tenantId().equals(tenantId));
                        }
                        @Override public void append(DevelopmentDecision decision) {
                            if (savedDecisions.putIfAbsent(decision.decisionId(), decision) != null) {
                                throw new IllegalStateException("Duplicate decision");
                            }
                        }
                    },
                    new GovernanceRepositories.Idempotency() {
                        @Override public Optional<GovernanceRepositories.IdempotencyRecord> find(TenantId tenantId, String key) {
                            return Optional.ofNullable(idempotencyRows.get(tenantId + ":" + key));
                        }
                        @Override public void append(TenantId tenantId, String key, String digest, UUID decisionId) {
                            if (simulateConcurrentClaim) {
                                simulateConcurrentClaim = false;
                                idempotencyRows.put(tenantId + ":" + key,
                                        new GovernanceRepositories.IdempotencyRecord(digest, decisionId));
                                throw new IdempotencyKeyAlreadyExistsException(
                                        "Simulated competing transaction committed first", null);
                            }
                            if (idempotencyRows.putIfAbsent(tenantId + ":" + key,
                                    new GovernanceRepositories.IdempotencyRecord(digest, decisionId)) != null) {
                                throw new IdempotencyKeyAlreadyExistsException("Duplicate idempotency key", null);
                            }
                        }
                    },
                    (context, gate, definition) -> new DecisionAuthority("committee:1", List.of("approver")));
        }
    }
}
