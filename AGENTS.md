# Numou Development — Agent and Contributor Guidance

## Before changing code
1. Read this file, README, and architecture documentation.
2. Inspect Project, Real Estate, Construction, Finance, Asset, Marketplace, Document, Partnership, CRM, Workflow, and relevant planning/approval capabilities.
3. Verify public API/artifact availability and current implementation; do not treat roadmap statements as implemented behavior.
4. Record cross-capability ownership changes in ADRs.

## Domain boundaries
- Own development-specific lifecycle and decisions from opportunity assessment through development readiness and closeout.
- Do not own generic project identity, WBS/task scheduling, construction execution, property registry, asset ledger, finance ledger, marketplace listings, CRM pipeline, or document storage.
- Real Estate owns property/parcel/building/unit and property-interest semantics.
- Project owns generic project and portfolio lifecycle. Development references a Project or requests its creation through an explicit integration contract; it must not embed a second Project aggregate.
- Construction owns construction-specific WBS, BOQ, quantities, site execution, variations, claims, certification, HSE, QA/QC, and handover.
- Finance owns authoritative Money, accounting, billing, payments, and financial records. Feasibility models may hold assumptions and versioned scenarios but must clearly distinguish estimates from approved budgets, commitments, actuals, and posted results.
- Asset owns generic asset lifecycle. Development tracks development context and links to resulting assets; it does not create a parallel asset registry.
- Marketplace owns publication, demand, matching, offers, and transaction orchestration. Development owns readiness constraints and source facts only.
- Partnership owns collaboration relationships and participation. CRM owns customer and sales relationship processes.
- Document owns immutable documents and evidence. Store exact document/version references.

## Development modeling
- Follow [ADR-001](docs/architecture/ADR-001-DEVELOPMENT-OPPORTUNITY-LIFECYCLE.md), [domain vocabulary](docs/architecture/DOMAIN-VOCABULARY-AND-AGGREGATES.md), and [lifecycle/gate model](docs/architecture/LIFECYCLE-AND-GATE-MODEL.md) as the current M1 design baseline.
- An opportunity may exist before a Real Estate subject is verified or registered; use typed references and provenance rather than copying property master data.
- Keep gate decisions append-only and bound to exact immutable plan/scenario/evidence revisions. A changed baseline requires a successor revision and explicit re-review.
- Handoffs to Project/Construction must be durable, idempotent and tied to one exact approved plan revision; recipient acceptance creates the recipient-owned record.
- Distinguish opportunity, feasibility study, development proposal/brief, approved development plan, delivery project, and completed development.
- Support multiple scenarios and revisions; do not overwrite assumptions used in an approved decision.
- Track land assembly as references and coordination across Real Estate subjects; legal title and parcel semantics remain Real Estate/jurisdictional authority.
- Model gates and decisions explicitly: criteria, required evidence, authority, decision, rationale, conditions, effective date, expiry/review date, and policy version.
- Distinguish estimated cost, approved budget, commitment, actual cost, cash flow forecast, revenue assumption, and realized financial result.
- Do not treat a feasibility IRR/NPV or demand forecast as a guaranteed return or financial advice.
- Development approval does not automatically grant statutory permit, Sharia approval, construction authorization, financing approval, or marketplace publication.
- Jurisdictional, environmental, planning, building-code, procurement, and religious governance profiles must be optional, versioned, and independently reviewable.

## Reliability and security
- Tenant/actor context must be trusted and derived at the application boundary.
- Every aggregate and relationship is tenant-scoped. Cross-tenant references require explicit, authorized sharing contracts.
- Use typed IDs, explicit state transitions, optimistic concurrency, idempotency with payload conflict detection, transactional outbox/inbox, and durable recovery.
- Preserve immutable scenario/plan revisions and decision evidence.
- Do not claim cross-module distributed atomicity; use process state, retries, compensation, and reconciliation.
- Keep domain -> application -> SPI -> adapters dependency direction.
- Add domain, application, persistence, tenant-isolation, concurrency, event-replay, and migration tests.
- Run actual tests and report exact results. Never claim unexecuted checks passed.
- Do not merge PRs or make destructive changes without explicit authorization.
