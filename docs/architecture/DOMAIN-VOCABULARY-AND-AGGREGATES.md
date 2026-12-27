# Development Domain Vocabulary and Aggregate Boundaries

**Status:** M1 design baseline  
**Scope:** Domain language and aggregate ownership; not an implementation claim.

## 1. Domain vocabulary

| Term | Meaning | Ownership rule |
|---|---|---|
| Development Opportunity | A sourced candidate for coordinated development, whether or not it is already a registered property | Development |
| Opportunity Subject | A typed external/internal reference to land, property, site, building, asset, or another development subject | Referenced capability owns the subject |
| Feasibility Case | A governed assessment of whether and how an opportunity may proceed | Development |
| Feasibility Scenario | An immutable, versioned set of assumptions, inputs, constraints and calculated outputs | Development owns scenario governance; calculation engines may be replaceable |
| Development Brief | Approved intent, objectives, outcomes, constraints and decision context | Development |
| Development Strategy | Selected approach for land, approvals, phasing, funding assumptions, delivery and commercialization | Development |
| Development Plan | An approved, revisioned development baseline and its gates/phases | Development |
| Development Gate | A decision point that evaluates criteria and evidence under a specified authority/policy | Development owns gate orchestration and decision record |
| Review Opinion | A domain-specific assessment from an authorized reviewer/council | The relevant review authority owns its opinion |
| Delivery Handoff | Durable transfer of an approved baseline to Project and/or Construction | Development owns handoff record; recipients own accepted work |
| Development Closeout | Confirmation that development-level obligations, decisions and evidence are closed or explicitly carried forward | Development |

## 2. Opportunity versus property

An opportunity is not necessarily a registered Real Estate subject. It may be an unverified lead, a proposed site, a portfolio thesis, an option, a parcel assembly, or a non-property development opportunity.

Represent the subject as a typed reference with:
- subject capability and subject type;
- stable subject identifier;
- source system and source revision/version where available;
- relationship role (candidate site, included parcel, adjacent constraint, access dependency, existing asset, etc.);
- verification status and provenance.

Do not copy cadastral, title, parcel, building, unit, party or asset master data into Development. An opportunity may have zero, one or many subject references. Real Estate remains authoritative for property and property-interest facts.

## 3. Aggregate candidates and boundaries

The initial aggregate candidates are:

### DevelopmentOpportunity
Owns source, sponsor reference, purpose, initial screening, opportunity status, subject references and qualification history. It does not own a CRM lead or canonical Party record.

### FeasibilityCase
Owns the assessment lifecycle and the set of scenario revisions considered for a decision. It references an opportunity and immutable input evidence. A case can contain multiple scenarios; scenario calculation is deterministic for a recorded model version and input snapshot where reproducibility is required.

### FeasibilityScenario
Treat as an immutable revision/value object or separately versioned entity under FeasibilityCase until scale/concurrency proves a separate aggregate is needed. A scenario revision cannot be edited after it has been used in a formal gate decision; create a successor revision.

### DevelopmentPlan
Owns approved development intent, development-specific phases, gates, constraints and selected strategy. It does not own generic project tasks, work breakdown, resource scheduling or construction work packages.

### DevelopmentDecision
A durable decision record bound to exact subject revisions, plan/scenario revisions, evidence references, criteria version, authority, reviewer outcomes, rationale, conditions and effective period. A decision must not be overwritten; correction or supersession is a new record.

### DeliveryHandoff
Owns the transfer protocol and acceptance state for a specific approved plan revision. It records recipient capability, idempotency key, source baseline, payload digest, requested/accepted/rejected state, recipient reference and reconciliation history. It does not own recipient project or construction records.

Aggregate boundaries are provisional until invariants, transactional scope and concurrency requirements are proven. Avoid one aggregate spanning Real Estate, Project, Construction, Finance or Marketplace.

## 4. Lifecycle distinction

Development lifecycle state and generic project execution state are separate state machines. Development may create/request a Project at a gate, but does not mirror Project tasks, milestones or schedules. Development may monitor accepted handoff references and aggregate status projections, but source facts remain owned by recipient capabilities.

A development can have multiple delivery handoffs and can be partially phased. Each handoff binds to one exact approved DevelopmentPlan revision and one explicit scope.

## 5. Versioning and reproducibility

Every approved decision must retain:
- immutable plan and scenario revision IDs;
- model/formula version and configuration profile;
- input snapshot digest and source revisions;
- evidence document/version references;
- criteria and policy versions;
- decision authority and reviewer identity references;
- decision time, effective interval, conditions and rationale.

Never mutate a historical scenario or approved plan in place. Supersede with a new revision and preserve lineage.
