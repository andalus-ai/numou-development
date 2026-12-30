# Numou Development Roadmap

Status: implementation is in progress. A passing CI run is required before an implementation milestone is considered complete.

## M0 — Ownership and integration audit
- Audit Real Estate, Project, Construction, Finance, Budget, Asset, Marketplace, Partnership, CRM, Document, and Workflow.
- Confirm public contracts and artifact availability.
- Acceptance: reviewed ownership matrix and dependency plan.

## M1 — Domain vocabulary and lifecycle
- [x] Define opportunity, feasibility case, development brief, plan, gate, phase, handoff, and closeout.
- [x] Define configurable lifecycle profiles and revision semantics.
- [x] Establish opportunity/property distinction, aggregate candidates, immutable decision binding and independent review channels.
- [x] Implement tenant-scoped DevelopmentOpportunity and FeasibilityCase aggregates using canonical Foundation identity/tenant contracts.
- [x] Implement typed external subject references and explicit opportunity lifecycle transitions.
- Acceptance: domain tests and CI evidence.

## M2 — Feasibility and due diligence
- [x] Implement immutable, sequential scenario revisions and deterministic SHA-256 scenario snapshots.
- [x] Implement source-revision/content-digest evidence references and optional evidence validity windows.
- [x] Implement categorized constraints and immutable independent review opinions tied to criteria versions and evidence IDs.
- [ ] Add reproducible case-level assessment snapshots and evidence freshness policies by review channel.
- [ ] Add authorization and cross-tenant isolation tests at the application boundary.
- Acceptance: deterministic assessment snapshots, evidence integrity and authorization tests.

## M3 — Development governance
- [x] Add immutable, versioned gate definitions and version-pinned gate instances.
- [x] Bind gate instances to tenant, opportunity revision, feasibility-case revision, scenario digests and evidence source revisions.
- [x] Add configurable required review channels, acceptable-opinion quorum, permitted outcomes and authority-role requirements.
- [x] Add immutable decisions with rationale, conditions, effective expiry and explicit supersession references.
- [x] Keep Council review optional and configurable through the same independent-channel policy.
- [x] Add framework-neutral decision command handling using canonical Foundation ExecutionContext and TransactionRunner.
- [x] Require trusted tenant and non-anonymous actor context; delegate authority resolution to a pluggable authorization port.
- [x] Add tenant-scoped repository ports and payload-digest idempotency with replay and conflicting-key detection.
- [x] Define atomic decision/idempotency persistence and database uniqueness contracts for one-time supersession.
- [x] Implement PostgreSQL decision/idempotency adapters and migrations for idempotency uniqueness and one-time supersession enforcement.
- [x] Add PostgreSQL transaction integration tests for shared-connection commit/rollback and nested rollback-only behavior.
- [ ] Add application-service concurrency/retry, authorization-denial and full cross-tenant isolation tests.
- [ ] Extend gate baseline binding to approved development-plan revisions when that aggregate is implemented.
- Acceptance: immutable decision evidence and independent review outcomes.

## M4 — Delivery and commercialization handoffs
- Integrate Project and Construction using exact baseline revisions and durable handoff records.
- Integrate Real Estate, Asset, Marketplace, Partnership, and Finance through public contracts.
- Acceptance: idempotent retries, crash recovery, reconciliation, and contract tests.

## M5 — Production readiness
- Add remaining PostgreSQL adapters for gate definitions, gate instances and review opinions; add forward-only migrations, transactional outbox/inbox, metrics, runbooks, and clean consumer build evidence.
- Acceptance: real database integration tests, tenant/concurrency tests, and security review.
