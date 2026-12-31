package tech.kayys.numou.development.application.governance;

import tech.kayys.numou.development.domain.governance.DevelopmentDecision;
import tech.kayys.numou.development.domain.governance.DevelopmentGateDefinition;
import tech.kayys.numou.development.domain.governance.DevelopmentGateInstance;
import tech.kayys.numou.foundation.application.context.ActorId;
import tech.kayys.numou.foundation.application.context.ExecutionContext;
import tech.kayys.numou.foundation.application.transaction.TransactionRunner;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Transactional use case for recording an authorized, revision-pinned gate decision. */
public final class DevelopmentDecisionService {
    private final TransactionRunner transactions;
    private final GovernanceRepositories.GateInstances gates;
    private final GovernanceRepositories.GateDefinitions definitions;
    private final GovernanceRepositories.ReviewOpinions opinions;
    private final GovernanceRepositories.Decisions decisions;
    private final GovernanceRepositories.Idempotency idempotency;
    private final DecisionAuthorization authorization;

    public DevelopmentDecisionService(TransactionRunner transactions,
            GovernanceRepositories.GateInstances gates,
            GovernanceRepositories.GateDefinitions definitions,
            GovernanceRepositories.ReviewOpinions opinions,
            GovernanceRepositories.Decisions decisions,
            GovernanceRepositories.Idempotency idempotency,
            DecisionAuthorization authorization) {
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.gates = Objects.requireNonNull(gates, "gates");
        this.definitions = Objects.requireNonNull(definitions, "definitions");
        this.opinions = Objects.requireNonNull(opinions, "opinions");
        this.decisions = Objects.requireNonNull(decisions, "decisions");
        this.idempotency = Objects.requireNonNull(idempotency, "idempotency");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
    }

    public DevelopmentDecision record(ExecutionContext context, RecordDevelopmentDecision command) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(command, "command");
        List<UUID> opinionIds = command.reviewOpinionIds();
        var tenantId = context.requireTenant();
        if (context.actorId() == null || context.actorId().equals(ActorId.anonymous())) {
            throw new SecurityException("A trusted actor is required to record a development decision");
        }

        String digest = payloadDigest(context, command, opinionIds);
        try {
            return transactions.execute(() -> {
            DevelopmentGateInstance gate = gates.find(tenantId, command.gateInstanceId())
                    .orElseThrow(() -> new IllegalArgumentException("Gate instance was not found in the active tenant"));
            DevelopmentGateDefinition definition = definitions.find(gate.gateDefinitionId(), gate.gateDefinitionVersion())
                    .orElseThrow(() -> new IllegalStateException("Pinned gate definition revision is unavailable"));
            DecisionAuthority authority = authorization.authorize(context, gate, definition);
            var priorCommand = idempotency.find(tenantId, command.idempotencyKey());
            if (priorCommand.isPresent()) {
                var record = priorCommand.get();
                if (!record.payloadDigest().equals(digest)) {
                    throw new DecisionCommandConflictException("Idempotency key was already used with a different payload");
                }
                return decisions.find(tenantId, record.decisionId())
                        .orElseThrow(() -> new IllegalStateException("Idempotency record points to a missing decision"));
            }

            var reviewOpinions = opinions.findAll(tenantId, gate.feasibilityCaseId(), opinionIds);
            if (reviewOpinions.size() != opinionIds.size()
                    || !reviewOpinions.stream().map(opinion -> opinion.opinionId()).toList().containsAll(opinionIds)) {
                throw new IllegalArgumentException("One or more review opinions are unavailable in this tenant/case");
            }

            DevelopmentDecision decision;
            if (command.supersedesDecisionId().isPresent()) {
                DevelopmentDecision prior = decisions.find(tenantId, command.supersedesDecisionId().get())
                        .orElseThrow(() -> new IllegalArgumentException("Decision to supersede was not found in this tenant"));
                decision = DevelopmentDecision.supersede(prior, definition, gate, command.outcome(),
                        authority.authorityReference(), authority.roles(), reviewOpinions, command.rationale(),
                        command.conditions(), context.now());
            } else {
                decision = DevelopmentDecision.decide(definition, gate, command.outcome(),
                        authority.authorityReference(), authority.roles(), reviewOpinions, command.rationale(),
                        command.conditions(), context.now());
            }

            decisions.append(decision);
            idempotency.append(tenantId, command.idempotencyKey(), digest, decision.decisionId());
            return decision;
            });
        } catch (IdempotencyKeyAlreadyExistsException race) {
            // The competing transaction committed the same key after our initial read.
            // The failed insert has already caused the JDBC unit of work to roll back;
            // resolve the winner in a fresh transaction/connection.
            return transactions.execute(() -> {
                var winner = idempotency.find(tenantId, command.idempotencyKey())
                        .orElseThrow(() -> race);
                if (!winner.payloadDigest().equals(digest)) {
                    throw new DecisionCommandConflictException(
                            "Idempotency key was concurrently claimed with a different payload");
                }
                return decisions.find(tenantId, winner.decisionId())
                        .orElseThrow(() -> new IllegalStateException(
                                "Idempotency record points to a missing decision"));
            });
        }
    }

    private static String payloadDigest(ExecutionContext context, RecordDevelopmentDecision command,
            List<UUID> opinionIds) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            updateField(digest, context.tenantId().toString());
            updateField(digest, context.actorId().value());
            updateField(digest, command.gateInstanceId().toString());
            updateField(digest, command.outcome().name());
            updateField(digest, command.rationale());
            updateList(digest, command.conditions());
            updateField(digest, command.supersedesDecisionId().map(UUID::toString).orElse(""));
            updateList(digest, opinionIds.stream().map(UUID::toString).sorted().toList());
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", impossible);
        }
    }

    /**
     * Length-prefix every UTF-8 field so user-controlled delimiters cannot make
     * distinct command payloads share the same canonical byte representation.
     */
    private static void updateField(MessageDigest digest, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        digest.update((byte) (bytes.length >>> 24));
        digest.update((byte) (bytes.length >>> 16));
        digest.update((byte) (bytes.length >>> 8));
        digest.update((byte) bytes.length);
        digest.update(bytes);
    }

    private static void updateList(MessageDigest digest, List<String> values) {
        int size = values.size();
        digest.update((byte) (size >>> 24));
        digest.update((byte) (size >>> 16));
        digest.update((byte) (size >>> 8));
        digest.update((byte) size);
        values.forEach(value -> updateField(digest, value));
    }
}
