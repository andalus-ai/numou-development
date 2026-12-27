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

## Architecture

Development is a domain capability, not a project-management engine or construction execution engine. Keep domain/application contracts framework-neutral, use public versioned cross-capability contracts, enforce tenant isolation and trusted actor context, and model lifecycle transitions with durable audit and event semantics.

The first executable slice is development-domain: tenant-scoped DevelopmentOpportunity and FeasibilityCase aggregates, typed subject references, immutable scenario revisions, and explicit lifecycle transitions. It reuses Foundation's canonical DomainId and TenantId; it does not introduce a second tenancy or identifier abstraction.

Read [AGENTS.md](AGENTS.md), [ownership and boundaries](docs/architecture/OWNERSHIP-AND-BOUNDARIES.md), [domain vocabulary and aggregate boundaries](docs/architecture/DOMAIN-VOCABULARY-AND-AGGREGATES.md), [lifecycle and gate model](docs/architecture/LIFECYCLE-AND-GATE-MODEL.md), [ADR-001](docs/architecture/ADR-001-DEVELOPMENT-OPPORTUNITY-LIFECYCLE.md), and the [roadmap](docs/architecture/ROADMAP.md) before implementation.
