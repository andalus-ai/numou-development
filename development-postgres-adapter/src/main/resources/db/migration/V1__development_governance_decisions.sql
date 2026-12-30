-- Governance decisions are immutable facts. Tenant identity is part of every key.
CREATE TABLE IF NOT EXISTS development_decision (
    tenant_id UUID NOT NULL,
    decision_id UUID NOT NULL,
    gate_instance_id UUID NOT NULL,
    supersedes_decision_id UUID NULL,
    decided_at TIMESTAMPTZ NOT NULL,
    decision_payload JSONB NOT NULL,
    PRIMARY KEY (tenant_id, decision_id),
    CONSTRAINT fk_development_decision_supersedes
        FOREIGN KEY (tenant_id, supersedes_decision_id)
        REFERENCES development_decision (tenant_id, decision_id)
        ON DELETE RESTRICT,
    CONSTRAINT ck_development_decision_payload_object
        CHECK (jsonb_typeof(decision_payload) = 'object'),
    CONSTRAINT ck_development_decision_payload_identity
        CHECK (COALESCE(decision_payload->>'decisionId', '') = decision_id::text
           AND COALESCE(decision_payload #>> '{tenantId,value}', '') = tenant_id::text
           AND COALESCE(decision_payload->>'gateInstanceId', '') = gate_instance_id::text)
);

CREATE INDEX IF NOT EXISTS ix_development_decision_gate_history
    ON development_decision (tenant_id, gate_instance_id, decided_at DESC, decision_id DESC);

-- A decision may be superseded at most once, including under concurrent writers.
CREATE UNIQUE INDEX IF NOT EXISTS uq_development_decision_single_successor
    ON development_decision (tenant_id, supersedes_decision_id)
    WHERE supersedes_decision_id IS NOT NULL;

CREATE TABLE IF NOT EXISTS development_decision_idempotency (
    tenant_id UUID NOT NULL,
    idempotency_key VARCHAR(200) NOT NULL,
    payload_digest CHAR(64) NOT NULL,
    decision_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (tenant_id, idempotency_key),
    CONSTRAINT fk_development_idempotency_decision
        FOREIGN KEY (tenant_id, decision_id)
        REFERENCES development_decision (tenant_id, decision_id)
        ON DELETE RESTRICT,
    CONSTRAINT ck_development_idempotency_key
        CHECK (length(trim(idempotency_key)) > 0),
    CONSTRAINT ck_development_idempotency_digest
        CHECK (payload_digest ~ '^[0-9a-f]{64}$')
);

CREATE OR REPLACE FUNCTION reject_development_decision_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Development decisions are append-only; UPDATE/DELETE is forbidden';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_development_decision_immutable ON development_decision;
CREATE TRIGGER trg_development_decision_immutable
    BEFORE UPDATE OR DELETE ON development_decision
    FOR EACH ROW EXECUTE FUNCTION reject_development_decision_mutation();

CREATE OR REPLACE FUNCTION reject_development_idempotency_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Development idempotency records are append-only; UPDATE/DELETE is forbidden';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_development_idempotency_immutable ON development_decision_idempotency;
CREATE TRIGGER trg_development_idempotency_immutable
    BEFORE UPDATE OR DELETE ON development_decision_idempotency
    FOR EACH ROW EXECUTE FUNCTION reject_development_idempotency_mutation();
