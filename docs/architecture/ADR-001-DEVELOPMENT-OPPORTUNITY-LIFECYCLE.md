# ADR-001: Development Opportunity and Lifecycle Ownership

- **Status:** Accepted as the M1 domain baseline
- **Date:** 2026-12-28

## Context

Development must coordinate a candidate from initial assessment through feasibility, governed approval, delivery readiness and closeout. The ecosystem already has dedicated owners for property, generic project scheduling, construction execution, finance, asset lifecycle, marketplace, documents, partnership and CRM.

A development opportunity is not always an existing registered property. It may begin as an unverified lead, a proposed site, a portfolio thesis, an option or a multi-parcel assembly. Likewise, a development plan is not a generic project plan and a development phase is not a Project milestone.

## Decision

1. Development owns the business lifecycle of an opportunity through feasibility, development brief/strategy, development plan, gate decisions, readiness and handoff/closeout.
2. Development does not own generic Project, Real Estate, Construction, Asset, Finance, Marketplace, CRM, Partnership, Document or Workflow invariants.
3. Opportunity subjects are typed, tenant-scoped references to authoritative records. Development does not clone master data from referenced capabilities.
4. Feasibility cases and scenarios preserve immutable revisions and source evidence. Estimates and model outputs are never represented as approved budgets, commitments, actuals or realized financial results.
5. Development gates coordinate independent review channels and record decisions against exact revisions. They do not confer external statutory, legal, financial, safety or religious authority.
6. Council review is optional and policy-configured. Sharia Council is an optional specialization; no religious rules are hardcoded into the neutral core.
7. Delivery handoffs are durable, idempotent processes referencing an exact approved plan revision. Project and Construction create and own their own records after acceptance.
8. Aggregate boundaries are selected by invariants and transaction scope. Do not create a single aggregate spanning other capabilities or introduce a generic workflow engine here.

## Consequences

- The initial model supports opportunities without a registered property.
- A development may reference multiple parcels/buildings and may produce multiple phased handoffs.
- A new feasibility or plan revision is required when material inputs change after review/approval.
- Cross-capability consistency is achieved through versioned contracts, outbox/inbox, retries and reconciliation, not distributed ACID.
- Jurisdictional, sector and religious governance differences are optional, versioned profiles.

## Deferred

- Exact persistence aggregates and database schema.
- Feasibility formula engine and reusable scenario calculation capability.
- Canonical Budget integration contract.
- Project and Construction handoff payload schemas.
- Event names and API versioning after consumer contract review.
