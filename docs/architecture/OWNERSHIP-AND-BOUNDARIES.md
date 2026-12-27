# Development — Ownership and Domain Boundaries

Status: initial domain boundary baseline; implementation status must be verified independently.

## 1. Purpose

Model the business lifecycle of developing an opportunity into a deliverable and commercially/operationally ready outcome. It coordinates decisions and references across specialist capabilities without replacing them.

## 2. Candidate concepts

- DevelopmentOpportunity: candidate land/property/site or other development opportunity with source, sponsor, purpose, and initial constraints.
- FeasibilityCase: versioned assessment with assumptions, scenarios, evidence, constraints, and recommendations.
- DevelopmentBrief: approved intent, objectives, scope boundaries, target outcomes, and constraints.
- DevelopmentPlan: versioned strategy, phases, gates, dependencies, and delivery/commercialization intent.
- LandAssemblyCase: coordination of multiple Real Estate parcel/property references, options, and unresolved dependencies.
- DevelopmentGate: criteria, evidence, authority, decision, conditions, and effective period.
- DevelopmentPhase: development-specific phase and readiness state, not a duplicate Project milestone.
- DeliveryHandoff: durable handoff record linking the approved plan to Project/Construction and preserving accepted baseline revisions.
- CommercializationReadiness: source-domain readiness assessment; actual listings and matching remain Marketplace-owned.

These are candidate concepts; aggregate boundaries follow invariants and transaction needs.

## 3. Lifecycle distinction

A typical lifecycle may include:
1. Opportunity identified.
2. Initial screening.
3. Feasibility assessment and scenarios.
4. Development brief and strategy.
5. Due diligence and authority reviews.
6. Development plan approval.
7. Delivery handoff to Project and Construction.
8. Construction and delivery monitoring through owning capabilities.
9. Completion and commercialization/operations handoff.
10. Development closeout and lessons/evidence retention.

The sequence is configurable by development type and jurisdiction. It is not a universal mandatory linear workflow.

## 4. Boundary matrix

| Concern | Owner | Development responsibility |
|---|---|---|
| Property and parcel identity/interests | Real Estate | References and assembly coordination |
| Generic project/portfolio/task/schedule | Project | Link or request creation at handoff |
| Construction execution and commercial certification | Construction | Readiness, scope and baseline references |
| Money/accounting/payments/approved budget | Finance / Budget where designated | Scenario assumptions and references |
| Generic asset identity/lifecycle | Asset | Resulting asset references |
| Listings, demand, matching, offers | Marketplace | Commercialization readiness only |
| Collaboration parties and roles | Partnership | References |
| Customer leads and sales pipeline | CRM | References |
| Document versions and evidence | Document | Immutable references |
| Generic workflow execution | Workflow | Domain gates and transition requirements |

## 5. Feasibility and financial semantics

Feasibility models must distinguish:
- assumptions and source evidence;
- estimated cost and contingency;
- approved budget and commitments;
- actual costs and posted accounting;
- forecast cash flows and realized cash flows;
- projected revenue and contracted/realized revenue;
- scenario outputs and guaranteed outcomes (which must never be implied).

Use canonical Money and quantity/unit contracts. Never use floating-point arithmetic for authoritative money. Scenario engines must be deterministic/versioned where reproducibility is required, with formula/model version and input snapshot retained.

## 6. Decision and council semantics

Development gates identify the decision authority and required review types. Technical, statutory/legal, environmental, financial, safety, and optional Sharia Council reviews remain distinct. A Council opinion is not automatically a statutory permit, legal title opinion, financing commitment, or construction authorization.

A neutral Council contract may be consumed where the organization configures one. Do not hardcode religious rules into Development. A Sharia Council is an optional council specialization selected by policy/profile.

## 7. Reliability invariants

- Approved plans and feasibility scenarios are immutable revisions.
- Every gate decision is bound to a specific plan/scenario revision and evidence set.
- Replayed commands are idempotent and re-authorized.
- Handoffs use stable IDs, exact source revisions, durable operation state, and reconciliation.
- Tenant scope is enforced on all aggregates, references, search, and async work.
- Outbox events commit atomically with local state changes; consumers deduplicate by event ID.
- No cross-service ACID guarantee is implied. Use explicit process state and compensation/reconciliation.

## 8. Open decisions

1. Decide how DevelopmentOpportunity relates to Real Estate Property without forcing all opportunities to be existing registered property.
2. Decide whether feasibility scenarios belong in this module or integrate with a reusable scenario/modeling capability.
3. Reconcile budget ownership and approved-budget contract with Numou Budget and Finance.
4. Define exact Project handoff and Construction baseline contracts.
5. Define council/review integration and avoid duplicating a generic governance engine.
