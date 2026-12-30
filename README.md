# Numou Development

Industry-neutral development lifecycle capabilities for transforming land, property, or other development opportunities into governed, deliverable development programs.

Development coordinates opportunity assessment, feasibility, development strategy, development gates, readiness, and transition into delivery. It complements Project, Construction, Real Estate, Finance, and Marketplace; it does not replace them.

## Ownership

- Development owns the development lifecycle: opportunity, feasibility case, development brief, development strategy, phase/gate decisions, development constraints, development options, and readiness for delivery/commercialization.
- Real Estate owns property, parcel, building, unit, and property-interest semantics.
- Project owns generic project identity, portfolio, work breakdown, tasks, milestones, dependencies, and schedule.
- Construction owns construction-specific WBS, BOQ, quantity surveying, site execution, variations, claims, certification, HSE, QA/QC, and handover.
- Finance owns Money, accounting, budgets where designated, billing, payments, and financial ledgers. Development may own non-authoritative feasibility assumptions and references to approved budget/finance records.
- Asset owns generic asset lifecycle and asset accounting references.
- Marketplace owns listings, discovery, demand, matching, offers, and transaction orchestration.
- Document owns document identity, immutable versions, and evidence storage references.
- Partnership owns multi-party collaboration relationships and partner participation.
- CRM owns sales leads, opportunities, and customer relationships.

## Implemented domain and application slices

The framework-neutral development-domain module currently includes:
- Tenant-scoped DevelopmentOpportunity and FeasibilityCase aggregates using canonical Foundation DomainId and TenantId.
- Typed references to externally owned subjects, including unverified leads that predate registered property records.
- Immutable, sequentially versioned feasibility scenarios and deterministic SHA-256 snapshots.
- Evidence references pinned to source revisions and content digests, with optional validity windows.
- Categorized feasibility constraints and immutable, channel-specific review opinions tied to criteria versions and attached evidence.
- Immutable, versioned gate definitions and gate instances pinned to opportunity/feasibility revisions, scenario digests and source evidence.
- Configurable gate approval policies for required review channels, acceptable-opinion quorum and permitted outcomes; Council is optional.
- Append-only decision records with authority-role declarations, rationale, conditions, optional validity expiry and explicit supersession references.
- Framework-neutral application module reusing Foundation `ExecutionContext` and `TransactionRunner`.
- Decision command handling with trusted actor/tenant requirements, pluggable authorization, tenant-scoped repository ports and payload-digest idempotency.
- Atomic decision/idempotency write contract and database uniqueness requirements for one-time supersession.
- Domain and application unit tests for these invariants.

Evidence binaries and authoritative property, title, planning, finance, and technical records remain with their owning capabilities. A feasibility recommendation is not a budget approval, statutory permit, title certification, or construction authorization. The application use case enforces trusted-context presence and delegates role authorization to a platform adapter. The PostgreSQL adapter currently persists decision facts and idempotency records only. Gate definitions, gate instances and review opinions remain owned by their existing repository ports and require composition-specific adapters. The adapter provides a DevelopmentJdbcTransactionRunner implementing the canonical Foundation TransactionRunner contract. Both JDBC repositories use that same adapter-scoped unit of work and physical connection, so decision and idempotency inserts commit or roll back together. PostgreSQL integration tests verify shared-connection rollback, nested rollback-only behavior, successful commit, and schema constraints. The host must inject this runner into the decision use case; it must not wrap these operations in an unrelated transaction manager.

## Architecture

Development is a domain capability, not a project-management engine or construction execution engine. Keep domain/application contracts framework-neutral, use public versioned cross-capability contracts, enforce tenant isolation and trusted actor context, and model lifecycle transitions with durable audit and event semantics.

The first executable slice is development-domain: tenant-scoped DevelopmentOpportunity and FeasibilityCase aggregates, typed subject references, immutable scenario revisions, and explicit lifecycle transitions. It reuses Foundation's canonical DomainId and TenantId; it does not introduce a second tenancy or identifier abstraction.

Read [AGENTS.md](AGENTS.md), [ownership and boundaries](docs/architecture/OWNERSHIP-AND-BOUNDARIES.md), [domain vocabulary and aggregate boundaries](docs/architecture/DOMAIN-VOCABULARY-AND-AGGREGATES.md), [lifecycle and gate model](docs/architecture/LIFECYCLE-AND-GATE-MODEL.md), [governance persistence boundary](docs/architecture/GOVERNANCE-PERSISTENCE.md), [ADR-001](docs/architecture/ADR-001-DEVELOPMENT-OPPORTUNITY-LIFECYCLE.md), and the [roadmap](docs/architecture/ROADMAP.md) before implementation.
