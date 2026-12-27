# Development Lifecycle and Gate Model

**Status:** M1/M2 baseline and M3 governance domain/application slices implemented; database adapters and enforcement migrations pending.  
**Normative for:** Development-owned lifecycle semantics.  
**Not a generic workflow engine:** Workflow may execute tasks; Development owns domain state and decision invariants.

## 1. Lifecycle model

The lifecycle is a configurable graph of state transitions, not a mandatory linear sequence. Profiles may add, omit, repeat or reorder stages according to development type, jurisdiction and organizational policy. A profile cannot bypass authorization, evidence binding, immutable decisions or tenant isolation.

Suggested opportunity states:

CAPTURED → SCREENING → QUALIFIED | DECLINED | ON_HOLD

A qualified opportunity may progress to one or more feasibility cases. Declined and on-hold opportunities retain their history; reopening is an explicit authorized transition with rationale.

Suggested feasibility case states:

DRAFT → IN_REVIEW → REVIEWED → RECOMMENDED | NOT_RECOMMENDED | INCONCLUSIVE

The initial domain implementation locks scenarios, evidence and constraints when a case leaves DRAFT. Review opinions can be appended while IN_REVIEW and are immutable, channel-specific records. At least one opinion is required before the case can enter REVIEWED. Detailed quorum and required-channel policies are evaluated by versioned gate definitions, not hardcoded into this aggregate.

## 2. Evidence and constraints

An evidence reference identifies its owning capability, evidence type, source ID, source revision, content digest, observation time and optional validity end. Development stores the reference and provenance, not the binary/document or authoritative source record.

Evidence freshness is evaluated relative to the decision/review time and configured policy. A reference being present does not prove that its contents are legally sufficient, technically correct, or accepted by an authority.

Constraints record a category, severity, description and optional supporting evidence reference. A constraint is not itself a legal, planning or engineering determination. Supporting evidence must already be attached to the feasibility case.

## 3. Scenario snapshots

A scenario revision is immutable. A deterministic SHA-256 snapshot is derived from the scenario ID, revision, name and assumptions in canonical key order. The snapshot digest is verified on construction. Material assumption changes require a new sequential scenario revision; a submitted scenario is never edited in place.

These snapshots establish reproducible scenario input identity. They do not claim that an external financial, engineering, planning or environmental calculation has been independently reproduced.

## 4. Independent review channels

A review opinion binds:
- reviewer reference and independent channel;
- outcome and rationale;
- criteria version and review round;
- exact IDs of evidence attached to the case;
- review timestamp.

Channels include technical, legal/title, statutory/planning, environmental, financial, safety, commercial, community, optional Council and other. The domain records opinions without pretending to verify reviewer authority; authorization and role checks belong at the application boundary.

A Council is configurable and neutral. A Sharia Council is an optional specialization/profile. A Council opinion is not automatically a statutory permit, title certification, financing approval, construction authorization or marketplace publication approval.

## 5. Gate definition and gate instance

DevelopmentGateDefinition is an immutable, versioned policy record. Its current domain slice captures a stable definition ID, gate code, version, profile key, criteria version, required evidence types, required authority roles, approval policy and optional decision validity duration. A changed definition is represented by a new version; an already-open instance continues to reference its original version.

GateApprovalPolicy configures required independent review channels, minimum acceptable opinion count and permitted decision outcomes. Required channels and quorum are evaluated only for approval outcomes; rejection, deferral and return-for-revision remain available when explicitly permitted. Council is an ordinary optional review channel and is not implicitly required.

DevelopmentGateInstance captures an immutable baseline: tenant, gate definition ID/version, gate code, opportunity ID/version, feasibility-case ID/version, deterministic scenario snapshots, exact evidence references and opening time. It can only open for a reviewed feasibility case belonging to the same tenant and opportunity. Configured evidence types must be present and valid at opening.

The first implementation does not yet pin an approved development-plan revision because that aggregate is not implemented. It also does not persist active gate-cycle uniqueness; those guarantees belong to the upcoming application/persistence slice.

## 6. Decision record

DevelopmentDecision is an immutable decision fact containing tenant, gate instance and exact gate-definition revision; opportunity and feasibility-case IDs and aggregate versions; scenario snapshot digests and source-pinned evidence references; review opinion IDs, outcome, authority reference and declared authority roles; criteria version, rationale, conditions, decision time and optional expiry; and optional ID of the decision it supersedes.

The domain checks required authority-role declarations, permitted outcomes, configured quorum/channels, opinion chronology and that opinion evidence is pinned to the gate baseline. Authentication of the actor and proof that declared roles are trusted remain application-boundary responsibilities.

Conditional approval requires at least one explicit condition. Supersession creates a new decision and leaves the prior record untouched. The persistence layer must enforce that a prior decision is superseded at most once; the in-memory factory alone cannot guarantee this under concurrency.

A decision may be invalidated for future use by an authorized superseding decision, but historical facts are never deleted or rewritten. Optional validity expiry affects current eligibility; it does not erase the decision.

## 7. Application command boundary

`numou-development-application` reuses Foundation `ExecutionContext` and `TransactionRunner`; it does not introduce a second tenant, actor or transaction abstraction. The decision command contains the gate instance, outcome, rationale, conditions, review-opinion IDs, optional superseded decision and idempotency key. Tenant and actor identity are not command fields.

The use case requires a tenant and non-anonymous actor from trusted execution context, loads the gate through a tenant-scoped repository port, resolves the exact gate-definition version, and delegates authority verification to `DecisionAuthorization`. Authority references and roles are returned by that trusted adapter, never accepted from client input. Review opinions are loaded scoped to the same tenant and feasibility case.

The idempotency key is tenant-scoped and bound to a SHA-256 digest of the canonical command payload and actor. An identical retry returns the original immutable decision; reuse with a different payload is a conflict. Decision append and idempotency append must occur inside the same `TransactionRunner` transaction. Database adapters must enforce unique `(tenant_id, idempotency_key)` and unique `(tenant_id, supersedes_decision_id)` for non-null supersession references. Those database constraints and concrete adapters are not yet implemented; concurrent uniqueness failures must roll back the entire unit of work.

## 8. Transition invariants

1. Every command is authorized against trusted tenant and actor context at the application boundary.
2. Every transition validates current state and expected aggregate revision (optimistic concurrency).
3. Every review/decision binds exact immutable revisions and evidence.
4. Duplicate command IDs with identical canonical payload return the original outcome; reuse with a different payload is a conflict.
5. Outbox events commit atomically with the local state transition.
6. External calls are not performed inside a database transaction. Use durable process state, retries and reconciliation.
7. A handoff retry reuses its idempotency key and payload digest.
8. No transition implies approval by another capability or public authority.
9. Expiry does not erase the decision; it changes current eligibility/readiness and requires a new review where policy says so.
10. All state changes are auditable and tenant-scoped.
