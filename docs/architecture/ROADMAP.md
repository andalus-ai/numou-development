# Numou Development Roadmap

Status: proposed sequencing; no implementation milestone is claimed complete.

## M0 — Ownership and integration audit
- Audit Real Estate, Project, Construction, Finance, Budget, Asset, Marketplace, Partnership, CRM, Document, and Workflow.
- Confirm public contracts and artifact availability.
- Acceptance: reviewed ownership matrix and dependency plan.

## M1 — Domain vocabulary and lifecycle
- [x] Define opportunity, feasibility case, development brief, plan, gate, phase, handoff, and closeout.
- [x] Define configurable lifecycle profiles and revision semantics.
- [x] Establish opportunity/property distinction, aggregate candidates, immutable decision binding and independent review channels.
- Acceptance: glossary, state machine, invariants, and domain tests. **Design baseline documented; domain implementation/tests remain pending.**

## M2 — Feasibility and due diligence
- Implement versioned scenarios, assumptions, evidence references, constraints, and review records.
- Distinguish estimates from authoritative budgets and actuals.
- Acceptance: deterministic/reproducible scenario snapshots and authorization tests.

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
