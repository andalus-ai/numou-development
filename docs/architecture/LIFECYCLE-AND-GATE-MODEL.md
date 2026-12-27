# Development Lifecycle and Gate Model

**Status:** M1 design baseline  
**Normative for:** Development-owned lifecycle semantics  
**Not a generic workflow engine:** Workflow may execute tasks; Development owns domain state and decision invariants.

## 1. Lifecycle model

The lifecycle is a configurable graph of state transitions, not a mandatory linear sequence. Profiles may add, omit, repeat or reorder stages according to development type, jurisdiction and organizational policy. A profile cannot bypass authorization, evidence binding, immutable decisions or tenant isolation.

Suggested opportunity states:

`CAPTURED → SCREENING → QUALIFIED | DECLINED | ON_HOLD`

A qualified opportunity may progress to one or more feasibility cases. Declined and on-hold opportunities retain their history; reopening is an explicit authorized transition with rationale.

Suggested feasibility case states:

`DRAFT → IN_REVIEW → REVIEWED → RECOMMENDED | NOT_RECOMMENDED | INCONCLUSIVE`

A case can be reopened only by creating a new assessment revision or an explicitly governed review cycle. Scenario revisions are immutable once submitted to a gate.

Suggested plan states:

`DRAFT → IN_REVIEW → APPROVED | REJECTED | WITHDRAWN → SUPERSEDED`

Approval is bound to an exact plan revision and exact scenario/evidence set. Any material change creates a new revision and invalidates downstream readiness that depended on the superseded baseline, according to the configured profile.

Suggested handoff states:

`PREPARED → REQUESTED → ACCEPTED | REJECTED | FAILED_RETRYABLE → RECONCILIATION_REQUIRED → COMPLETED`

A handoff is completed only after the receiving capability confirms acceptance with a stable recipient reference. A timeout is not a rejection and does not justify creating a duplicate Project or Construction record.

## 2. Gate definition

A DevelopmentGateDefinition is versioned configuration containing:
- gate code and purpose;
- eligible development/profile types;
- entry conditions and prerequisite gates;
- criteria set and criteria version;
- required evidence types and freshness rules;
- required review channels and authority roles;
- quorum/approval policy where applicable;
- permitted decisions and decision conditions;
- expiry/review policy;
- transition effects and emitted domain events.

A gate instance binds a specific opportunity, feasibility case, scenario revision, plan revision and subject revision set. It must not silently switch to newer revisions while review is in progress.

## 3. Decision record

A decision is append-only and contains:
- decision ID and tenant scope;
- gate instance and exact aggregate revisions;
- decision outcome (approved, rejected, deferred, conditional, or returned-for-revision);
- authority and actor references;
- independent review outcomes;
- evidence references including immutable Document version IDs;
- criteria/policy/profile versions;
- rationale and conditions;
- decided-at and effective-from/until;
- supersedes/corrects references, where relevant;
- audit correlation and command/event identifiers.

A decision may be invalidated for future use by an authorized superseding decision, but historical facts are never deleted or rewritten.

## 4. Independent review channels

A gate can require multiple independent channels. Examples include technical, legal/title, statutory/planning, environmental, financial, safety, commercial, community and optional Council review.

The gate coordinator records whether each required channel has completed and whether its opinion satisfies the configured rule. It does not reinterpret or manufacture the authority's opinion.

A Council is configurable and neutral. A Sharia Council is an optional specialization/profile. A Council opinion is not automatically a statutory permit, title certification, financing approval, construction authorization or marketplace publication approval.

## 5. Profile and policy versioning

A lifecycle profile is selected for a development case and pinned to a version. Policy changes do not silently rewrite in-flight cases. An authorized migration may move a case to a newer profile, recording the prior and new profile versions, migration reason, actor and affected gates.

Jurisdictional and sector rules are extension profiles. Do not hardcode a single country's permitting sequence, a single religious interpretation, or one development business model into the core domain.

## 6. Transition invariants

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
