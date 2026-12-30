# Governance persistence boundary

## Persisted facts

The PostgreSQL adapter owns durable storage for two application ports:

- GovernanceRepositories.Decisions: immutable DevelopmentDecision snapshots.
- GovernanceRepositories.Idempotency: immutable command-key to payload-digest/decision mappings.

The decision snapshot is stored as JSONB so the full domain fact remains intact, while relational columns expose the fields needed for tenant-scoped keys, gate history, and supersession constraints. The JSON payload is not a substitute for relational constraints.

Gate definitions, gate instances, and review opinions are not copied into this adapter. Their ports remain separately composed against their owning durable stores.

## Database guarantees

The Flyway migration enforces tenant-scoped primary keys, UNIQUE (tenant_id, idempotency_key), a composite self-reference for supersession, one successor per prior decision through a partial unique index, append-only triggers, and tenant-leading gate history indexing.

All adapter reads include the trusted TenantId in the SQL predicate. Tenant IDs are never accepted from command payloads.

## Transaction composition requirement

DevelopmentDecisionService executes decision append and idempotency append inside Foundation TransactionRunner. The production composition must supply a transaction-managed PostgreSQL DataSource enlisted in that same transaction (for example, the host's JTA-managed datasource). The adapter intentionally does not open, commit, or roll back an independent transaction.

The current PostgreSQL schema tests verify constraints and trigger behavior against PostgreSQL. They do not yet prove that a specific runtime composition enlists both repository calls in one transaction. That remains a deployment-level integration acceptance criterion.

## Operational constraints

- Apply the migration through the host's Flyway lifecycle; do not create a second schema migration mechanism.
- Database uniqueness violations are concurrency arbitration. A losing request should be retried with the same idempotency key; the application service then resolves the committed result or reports a payload conflict.
- Do not grant UPDATE/DELETE on these tables to the runtime role. Triggers are a second line of defense, not a reason to grant mutation privileges.
- RLS is not enabled by this migration because the canonical tenant-session propagation contract has not been wired here. Tenant predicates remain mandatory; RLS may be added as defense in depth once the host's transaction-local tenant setting is standardized.
