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

    public DevelopmentDecision record(ExecutionContext context, RecordDevelopmentDecision command,
            List<UUID> reviewOpinionIds) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(command, "command");
        List<UUID> opinionIds = List.copyOf(Objects.requireNonNull(reviewOpinionIds, "reviewOpinionIds"));
        if (new java.util.HashSet<>(opinionIds).size() != opinionIds.size()) {
            throw new IllegalArgumentException("Review opinion IDs must be unique");
        }
        var tenantId = context.requireTenant();
        if (context.actorId() == null || context.actorId().equals(ActorId.anonymous())) {
            throw new SecurityException("A trusted actor is required to record a development decision");
        }

        return transactions.execute(() -> {
            DevelopmentGateInstance gate = gates.find(tenantId, command.gateInstanceId())
                    .orElseThrow(() -> new IllegalArgumentException("Gate instance was not found in the active tenant"));
            DevelopmentGateDefinition definition = definitions.find(gate.gateDefinitionId(), gate.gateDefinitionVersion())
                    .orElseThrow(() -> new IllegalStateException("Pinned gate definition revision is unavailable"));
            DecisionAuthority authority = authorization.authorize(context, gate, definition);
            String digest = payloadDigest(context, command, opinionIds);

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
    }

    private static String payloadDigest(ExecutionContext context, RecordDevelopmentDecision command,
            List<UUID> opinionIds) {
        String canonical = String.join("|",
                context.tenantId().toString(), context.actorId().value(),
                command.gateInstanceId().toString(), command.outcome().name(),
                command.rationale(), String.join("\u001f", command.conditions()),
                command.supersedesDecisionId().map(UUID::toString).orElse(""),
                opinionIds.stream().map(UUID::toString).sorted().reduce((a, b) -> a + "," + b).orElse(""));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", impossible);
        }
    }
}
