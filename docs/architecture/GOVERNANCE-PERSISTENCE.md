# Governance persistence boundary

## Persisted facts

The PostgreSQL adapter owns durable storage for two application ports:

- GovernanceRepositories.Decisions: immutable DevelopmentDecision snapshots.
- GovernanceRepositories.Idempotency: immutable command-key to payload-digest/decision mappings.
- GovernanceRepositories.GateDefinitions: immutable, versioned definition snapshots.
- GovernanceRepositories.GateInstances: immutable tenant-scoped gate snapshots pinned to definition and source revisions.
- GovernanceRepositories.ReviewOpinions: immutable tenant/case-scoped review snapshots.

Snapshots are stored as JSONB so the full domain facts remain intact, while relational columns expose the fields needed for tenant-scoped keys, gate history, source provenance, and supersession constraints. JSON payloads are not substitutes for relational constraints.

## Database guarantees

The Flyway migration enforces tenant-scoped primary keys, UNIQUE (tenant_id, idempotency_key), a composite self-reference for supersession, one successor per prior decision through a partial unique index, append-only triggers, and tenant-leading gate history indexing.

All adapter reads include the trusted TenantId in the SQL predicate. Tenant IDs are never accepted from command payloads.

## Transaction boundary

DevelopmentJdbcTransactionRunner implements Foundation's synchronous TransactionRunner in the PostgreSQL adapter. A single outer execute() opens one JDBC connection, disables auto-commit, and binds that connection to the synchronous unit of work. Both decision and idempotency repositories obtain their connection through this runner; neither repository opens or commits its own connection.

The unit of work commits only after the application operation returns successfully. A repository SQL failure marks the transaction rollback-only. A nested unit-of-work failure also marks the outer transaction rollback-only, even if application code catches the nested exception. Any uncaught runtime failure rolls back the connection. Repository access outside an active unit of work is rejected.

This is an adapter-local JDBC transaction boundary, not a JTA bridge. The runtime composition must inject this same runner into DevelopmentDecisionService and must not assume that an unrelated JTA transaction automatically enlists the adapter connection. If a future host requires JTA coordination across multiple resources, introduce and verify an explicit adapter integration for that transaction manager rather than silently mixing transaction models.

## Verification

PostgreSQL integration tests cover:
- rollback of multiple writes made through the shared connection;
- nested failure marking the outer transaction rollback-only;
- successful commit of multiple writes;
- tenant-scoped idempotency uniqueness;\n- two concurrent PostgreSQL transactions claiming the same tenant/key, with both callers resolving the single committed winner after the losing transaction rolls back;\n- two concurrent `DevelopmentDecisionService` calls using the real gate, definition, review, decision and idempotency repositories, with the losing decision insert rolled back and both callers returning the same persisted decision;
- one-successor supersession uniqueness;
- append-only decision and idempotency records;
- tenant-qualified decision lookup predicates.

These tests exercise the actual PostgreSQL server configured by the CI service. The service-level concurrency test forces both calls to complete an empty initial idempotency lookup before either can proceed. It then exercises the real PostgreSQL uniqueness race, shared JDBC unit of work, rollback of the losing decision append, and fresh-transaction winner resolution. Different-payload concurrent conflict behavior remains a separate regression case.

## Operational constraints

- Apply the migration through the host's Flyway lifecycle; do not create a second schema migration mechanism.
- Database uniqueness violations are concurrency arbitration. If two requests pass the initial idempotency lookup concurrently, the losing insert is translated to an application-level idempotency race signal. The failed unit of work is rolled back, then the service opens a fresh transaction and resolves the committed winner by tenant/key. Matching payload digests return the original decision; differing digests produce a command conflict. A missing winner after the uniqueness failure is surfaced rather than silently retried.
- Do not grant UPDATE/DELETE on these tables to the runtime role. Triggers are a second line of defense, not a reason to grant mutation privileges.
- RLS is not enabled by this migration because the canonical tenant-session propagation contract has not been wired here. Tenant predicates remain mandatory; RLS may be added as defense in depth once the host's transaction-local tenant setting is standardized.
