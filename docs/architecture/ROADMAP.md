# Numou Development Roadmap

Status: implementation is beginning with the framework-neutral domain slice; production readiness is not claimed.

## M0 — Ownership and integration audit
- Audit Real Estate, Project, Construction, Finance, Budget, Asset, Marketplace, Partnership, CRM, Document, and Workflow.
- Confirm public contracts and artifact availability.
- Acceptance: reviewed ownership matrix and dependency plan.

## M1 — Domain vocabulary and lifecycle
- [x] Define opportunity, feasibility case, development brief, plan, gate, phase, handoff, and closeout.
- [x] Define configurable lifecycle profiles and revision semantics.
- [x] Establish opportunity/property distinction, aggregate candidates, immutable decision binding and independent review channels.
- [x] Implement initial DevelopmentOpportunity and FeasibilityCase domain aggregates with tenant-scoped identity, typed subject references, explicit transitions, and immutable scenario revisions.
- [x] Add domain unit tests and a CI workflow against canonical Numou Foundation contracts.
- Acceptance: lifecycle invariants are executable and tested. CI evidence must pass before marking the milestone complete.

## M2 — Feasibility and due diligence
- Extend versioned scenarios with evidence references, constraints, review records, and reproducible snapshots.
- Distinguish estimates from authoritative budgets and actuals.
- Acceptance: deterministic scenario snapshots and authorization tests.

## M3 — Development governance
- Implement gate criteria, evidence binding, authority, decisions, conditions, and expiry/review.
- Integrate optional Council review without conflating decision channels.
- Acceptance: immutable decision evidence and independent review outcomes.

## M4 — Delivery and commercialization handoffs
- Integrate Project and Construction using exact baseline revisions and durable handoff records.
- Integrate Real Estate, Asset, Marketplace, Partnership, and Finance through public contracts.
- Acceptance: idempotent retries, crash recovery, reconciliation, and contract tests.

## M5 — Production readiness
- Add PostgreSQL adapters, forward-only migrations, transactional outbox/inbox, metrics, runbooks, and clean consumer build evidence.
- Acceptance: real database integration tests, tenant/concurrency tests, and security review.
