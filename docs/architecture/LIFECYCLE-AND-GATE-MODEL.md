# Development Lifecycle and Gate Model

**Status:** M1 design baseline; implementation is incremental.  
**Normative for:** Development-owned lifecycle semantics.  
**Not a generic workflow engine:** Workflow may execute tasks; Development owns domain state and decision invariants.

## 1. Lifecycle model

The lifecycle is a configurable graph of state transitions, not a mandatory linear sequence. Profiles may add, omit, repeat or reorder stages according to development type, jurisdiction and organizational policy. A profile cannot bypass authorization, evidence binding, immutable decisions or tenant isolation.

Suggested opportunity states:

CAPTURED → SCREENING → QUALIFIED | DECLINED | ON_HOLD

A qualified opportunity may progress to one or more feasibility cases. Declined and on-hold opportunities retain their history; reopening is an explicit authorized transition with rationale.

Suggested feasibility case states:

DRAFT → IN_REVIEW → REVIEWED → RECOMMENDED | NOT_RECOMMENDED | INCONCLUSIVE

The initial domain implementation locks scenarios, evidence and constraints when a case leaves DRAFT. Review opinions can be appended while IN_REVIEW and are immutable, channel-specific records. At least one opinion is required before the case can enter REVIEWED. More detailed quorum and required-channel policies belong to versioned gate definitions, not this aggregate.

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

## 5. Gate definition

A DevelopmentGateDefinition is versioned configuration containing gate code and purpose; eligible development/profile types; entry conditions and prerequisite gates; criteria set and criteria version; required evidence types and freshness rules; required review channels and authority roles; quorum/approval policy where applicable; permitted decisions and conditions; expiry/review policy; and transition effects/domain events.

A gate instance binds a specific opportunity, feasibility case, scenario revision, plan revision and subject revision set. It must not silently switch to newer revisions while review is in progress.

## 6. Decision record

A decision is append-only and contains decision ID and tenant scope; gate instance and exact aggregate revisions; outcome; authority and actor references; independent review outcomes; immutable evidence references; criteria/policy/profile versions; rationale and conditions; decided-at and effective-from/until; supersedes/corrects references; and audit correlation and command/event identifiers.

A decision may be invalidated for future use by an authorized superseding decision, but historical facts are never deleted or rewritten.

## 7. Transition invariants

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
