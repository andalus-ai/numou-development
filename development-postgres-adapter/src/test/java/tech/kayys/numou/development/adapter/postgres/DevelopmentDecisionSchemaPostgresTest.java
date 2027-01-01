package tech.kayys.numou.development.adapter.postgres;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.Assumptions;
import org.postgresql.ds.PGSimpleDataSource;

import javax.sql.DataSource;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

import tech.kayys.numou.development.application.governance.IdempotencyKeyAlreadyExistsException;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DevelopmentDecisionSchemaPostgresTest {
    private DataSource dataSource;

    @BeforeAll
    void migrateSchema() throws Exception {
        String url = System.getenv("DEVELOPMENT_TEST_DB_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(),
                "PostgreSQL integration environment is not configured");
        PGSimpleDataSource postgres = new PGSimpleDataSource();
        postgres.setURL(url);
        postgres.setUser(System.getenv().getOrDefault("DEVELOPMENT_TEST_DB_USER", "postgres"));
        postgres.setPassword(System.getenv().getOrDefault("DEVELOPMENT_TEST_DB_PASSWORD", "postgres"));
        dataSource = postgres;

        try (InputStream stream = getClass().getResourceAsStream(
                "/db/migration/V1__development_governance_decisions.sql")) {
            assertNotNull(stream, "governance migration must be on the test classpath");
            String migration = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute(migration);
            }
        }
        try (InputStream stream = getClass().getResourceAsStream(
                "/db/migration/V2__development_gate_and_review_snapshots.sql")) {
            assertNotNull(stream, "gate and review migration must be on the test classpath");
            String migration = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute(migration);
            }
        }
    }

    @Test
    void idempotencyKeyIsUniqueWithinTenantButReusableAcrossTenants() throws Exception {
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();
        UUID decisionA = insertDecision(tenantA, UUID.randomUUID(), null);
        UUID decisionB = insertDecision(tenantB, UUID.randomUUID(), null);
        insertIdempotency(tenantA, "request-1", decisionA);
        insertIdempotency(tenantB, "request-1", decisionB);

        assertThrows(SQLException.class, () -> insertIdempotency(tenantA, "request-1", decisionA));
        assertEquals(1, countIdempotency(tenantA, "request-1"));
        assertEquals(1, countIdempotency(tenantB, "request-1"));
    }

    @Test
    void idempotencyRepositorySurfacesUniqueRaceForFreshTransactionRecovery() throws Exception {
        var tenantId = tech.kayys.numou.foundation.domain.tenant.TenantId.generate();
        UUID tenant = tenantId.value();
        UUID decision = insertDecision(tenant, UUID.randomUUID(), null);
        insertIdempotency(tenant, "race-key", decision);

        var runner = new DevelopmentJdbcTransactionRunner(dataSource);
        var repository = new JdbcDevelopmentDecisionIdempotencyRepository(runner);
        var failure = assertThrows(IdempotencyKeyAlreadyExistsException.class,
                () -> runner.execute(() -> {
                    repository.append(tenantId, "race-key", "b".repeat(64), decision);
                    return null;
                }));

        assertNotNull(failure.getCause());
        assertEquals(1, countIdempotency(tenant, "race-key"));
    }

    @Test
    void concurrentIdempotencyClaimsResolveTheCommittedWinnerAcrossConnections() throws Exception {
        var tenantId = tech.kayys.numou.foundation.domain.tenant.TenantId.generate();
        UUID tenant = tenantId.value();
        UUID decisionA = insertDecision(tenant, UUID.randomUUID(), null);
        UUID decisionB = insertDecision(tenant, UUID.randomUUID(), null);

        var runner = new DevelopmentJdbcTransactionRunner(dataSource);
        var repository = new JdbcDevelopmentDecisionIdempotencyRepository(runner);
        var barrier = new CyclicBarrier(2);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Future<tech.kayys.numou.development.application.governance.GovernanceRepositories.IdempotencyRecord> first =
                    workers.submit(() -> claimAndResolve(runner, repository, tenantId, barrier,
                            "concurrent-key", "a".repeat(64), decisionA));
            Future<tech.kayys.numou.development.application.governance.GovernanceRepositories.IdempotencyRecord> second =
                    workers.submit(() -> claimAndResolve(runner, repository, tenantId, barrier,
                            "concurrent-key", "b".repeat(64), decisionB));

            var firstWinner = first.get(15, TimeUnit.SECONDS);
            var secondWinner = second.get(15, TimeUnit.SECONDS);

            assertEquals(firstWinner, secondWinner,
                    "both callers must resolve the same committed idempotency winner");
            assertTrue(firstWinner.payloadDigest().equals("a".repeat(64))
                            || firstWinner.payloadDigest().equals("b".repeat(64)));
            assertEquals(1, countIdempotency(tenant, "concurrent-key"));
        } finally {
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(5, TimeUnit.SECONDS),
                    "concurrency test workers must terminate");
        }
    }

    private tech.kayys.numou.development.application.governance.GovernanceRepositories.IdempotencyRecord
            claimAndResolve(DevelopmentJdbcTransactionRunner runner,
                    JdbcDevelopmentDecisionIdempotencyRepository repository,
                    tech.kayys.numou.foundation.domain.tenant.TenantId tenantId,
                    CyclicBarrier barrier, String key, String digest, UUID decisionId) {
        try {
            runner.execute(() -> {
                try {
                    barrier.await(10, TimeUnit.SECONDS);
                } catch (Exception failure) {
                    throw new IllegalStateException("Concurrent idempotency claims did not rendezvous", failure);
                }
                repository.append(tenantId, key, digest, decisionId);
                return null;
            });
        } catch (IdempotencyKeyAlreadyExistsException expectedRace) {
            // The failed transaction has rolled back; resolve only from a fresh transaction.
        }

        return runner.execute(() -> repository.find(tenantId, key)
                .orElseThrow(() -> new IllegalStateException("Committed idempotency winner was not found")));
    }

    @Test
    void onlyOneSuccessorCanSupersedeADecision() throws Exception {
        UUID tenant = UUID.randomUUID();
        UUID original = insertDecision(tenant, UUID.randomUUID(), null);
        insertDecision(tenant, UUID.randomUUID(), original);
        assertThrows(SQLException.class, () -> insertDecision(tenant, UUID.randomUUID(), original));
    }

    @Test
    void decisionAndIdempotencyRowsAreAppendOnly() throws Exception {
        UUID tenant = UUID.randomUUID();
        UUID decision = insertDecision(tenant, UUID.randomUUID(), null);
        insertIdempotency(tenant, "immutable", decision);

        assertThrows(SQLException.class, () -> execute(
                "UPDATE development_decision SET decision_payload = '{\"changed\":true}'::jsonb"
                        + " WHERE tenant_id = '" + tenant + "' AND decision_id = '" + decision + "'"));
        assertThrows(SQLException.class, () -> execute(
                "DELETE FROM development_decision_idempotency WHERE tenant_id = '" + tenant
                        + "' AND idempotency_key = 'immutable'"));
    }

    @Test
    void tenantPredicateCannotResolveAnotherTenantsDecision() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID otherTenant = UUID.randomUUID();
        UUID decision = insertDecision(owner, UUID.randomUUID(), null);
        assertEquals(0, countDecision(otherTenant, decision));
        assertEquals(1, countDecision(owner, decision));
    }

    @Test
    void gateDefinitionsAndInstancesAreAppendOnlyAndTenantScoped() throws Exception {
        UUID tenant = UUID.randomUUID();
        UUID gate = UUID.randomUUID();
        insertGateInstance(tenant, gate);

        assertThrows(SQLException.class, () -> execute(
                "UPDATE development_gate_definition SET criteria_version = 'changed' WHERE definition_id = '"
                        + gate + "' AND definition_version = 1"));
        assertThrows(SQLException.class, () -> execute(
                "DELETE FROM development_gate_instance WHERE tenant_id = '" + tenant
                        + "' AND gate_instance_id = '" + gate + "'"));
        assertEquals(0, count("SELECT count(*) FROM development_gate_instance WHERE tenant_id = '"
                + UUID.randomUUID() + "' AND gate_instance_id = '" + gate + "'"));
    }

    @Test
    void reviewOpinionsAreScopedToTenantAndCaseAndAppendOnly() throws Exception {
        UUID tenant = UUID.randomUUID();
        UUID caseId = UUID.randomUUID();
        UUID opinion = UUID.randomUUID();
        String payload = """
                {"opinionId":"%s","reviewerReference":"reviewer-1","channel":"TECHNICAL",
                 "outcome":"ACCEPTABLE","rationale":"Reviewed","criteriaVersion":"v1",
                 "reviewRound":1,"evidenceIds":[],"reviewedAt":"2026-12-30T10:00:00Z"}
                """.formatted(opinion);
        try (Connection connection = dataSource.getConnection();
             var statement = connection.prepareStatement("""
                     INSERT INTO development_review_opinion
                         (tenant_id, feasibility_case_id, opinion_id, reviewed_at, opinion_payload)
                     VALUES (?, ?, ?, CURRENT_TIMESTAMP, CAST(? AS JSONB))
                     """)) {
            statement.setObject(1, tenant);
            statement.setObject(2, caseId);
            statement.setObject(3, opinion);
            statement.setString(4, payload);
            statement.executeUpdate();
        }

        assertEquals(1, count("SELECT count(*) FROM development_review_opinion WHERE tenant_id = '"
                + tenant + "' AND feasibility_case_id = '" + caseId + "' AND opinion_id = '" + opinion + "'"));
        assertEquals(0, count("SELECT count(*) FROM development_review_opinion WHERE tenant_id = '"
                + UUID.randomUUID() + "' AND feasibility_case_id = '" + caseId + "' AND opinion_id = '" + opinion + "'"));
        assertThrows(SQLException.class, () -> execute(
                "DELETE FROM development_review_opinion WHERE tenant_id = '" + tenant
                        + "' AND feasibility_case_id = '" + caseId + "' AND opinion_id = '" + opinion + "'"));
    }

    private UUID insertDecision(UUID tenant, UUID gate, UUID supersedes) throws Exception {
        UUID id = UUID.randomUUID();
        insertGateInstance(tenant, gate);
        String sql = "INSERT INTO development_decision"
                + "(tenant_id, decision_id, gate_instance_id, supersedes_decision_id, decided_at, decision_payload)"
                + " VALUES ('" + tenant + "', '" + id + "', '" + gate + "', "
                + (supersedes == null ? "NULL" : "'" + supersedes + "'")
                + ", CURRENT_TIMESTAMP, '{\"decisionId\":\"" + id + "\",\"tenantId\":{\"value\":\"" + tenant + "\"},\"gateInstanceId\":\"" + gate + "\"}'::jsonb)";
        execute(sql);
        return id;
    }

    private void insertGateInstance(UUID tenant, UUID gate) throws Exception {
        String definitionPayload = """
                {"definitionId":"%s","version":1,"gateCode":"GATE"}
                """.formatted(gate);
        try (Connection connection = dataSource.getConnection();
             var statement = connection.prepareStatement("""
                     INSERT INTO development_gate_definition
                         (definition_id, definition_version, gate_code, profile_key, criteria_version, definition_payload)
                     VALUES (?, 1, 'GATE', 'default', 'criteria-v1', CAST(? AS JSONB))
                     """)) {
            statement.setObject(1, gate);
            statement.setString(2, definitionPayload);
            statement.executeUpdate();
        }

        String instancePayload = """
                {"instanceId":"%s","tenantId":{"value":"%s"},"gateDefinitionId":"%s","gateDefinitionVersion":1}
                """.formatted(gate, tenant, gate);
        try (Connection connection = dataSource.getConnection();
             var statement = connection.prepareStatement("""
                     INSERT INTO development_gate_instance
                         (tenant_id, gate_instance_id, gate_definition_id, gate_definition_version, gate_code,
                          opportunity_id, opportunity_version, feasibility_case_id, feasibility_case_version,
                          opened_at, gate_instance_payload)
                     VALUES (?, ?, ?, 1, 'GATE', ?, 1, ?, 1, CURRENT_TIMESTAMP, CAST(? AS JSONB))
                     """)) {
            statement.setObject(1, tenant);
            statement.setObject(2, gate);
            statement.setObject(3, gate);
            statement.setObject(4, UUID.randomUUID());
            statement.setObject(5, UUID.randomUUID());
            statement.setString(6, instancePayload);
            statement.executeUpdate();
        }
    }

    private void insertIdempotency(UUID tenant, String key, UUID decision) throws Exception {
        execute("INSERT INTO development_decision_idempotency"
                + "(tenant_id, idempotency_key, payload_digest, decision_id) VALUES ('"
                + tenant + "', '" + key + "', '" + "a".repeat(64) + "', '" + decision + "')");
    }

    private int countIdempotency(UUID tenant, String key) throws Exception {
        return count("SELECT count(*) FROM development_decision_idempotency WHERE tenant_id = '"
                + tenant + "' AND idempotency_key = '" + key + "'");
    }

    private int countDecision(UUID tenant, UUID decision) throws Exception {
        return count("SELECT count(*) FROM development_decision WHERE tenant_id = '"
                + tenant + "' AND decision_id = '" + decision + "'");
    }

    private int count(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             var rows = statement.executeQuery(sql)) {
            rows.next();
            return rows.getInt(1);
        }
    }

    private void execute(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
