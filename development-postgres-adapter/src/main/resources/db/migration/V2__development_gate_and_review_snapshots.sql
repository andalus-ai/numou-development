-- Gate definitions are globally addressable, immutable policy revisions.
CREATE TABLE development_gate_definition (
    definition_id UUID NOT NULL,
    definition_version INTEGER NOT NULL,
    gate_code VARCHAR(120) NOT NULL,
    profile_key VARCHAR(160) NOT NULL,
    criteria_version VARCHAR(160) NOT NULL,
    definition_payload JSONB NOT NULL,
    PRIMARY KEY (definition_id, definition_version),
    CONSTRAINT ck_development_gate_definition_version CHECK (definition_version > 0),
    CONSTRAINT ck_development_gate_definition_payload CHECK (
        jsonb_typeof(definition_payload) = 'object'
        AND COALESCE(definition_payload->>'definitionId', '') = definition_id::text
        AND COALESCE(definition_payload->>'version', '') = definition_version::text
        AND COALESCE(definition_payload->>'gateCode', '') = gate_code
    )
);

CREATE INDEX ix_development_gate_definition_profile
    ON development_gate_definition (profile_key, gate_code, definition_version DESC);

-- Gate instances are immutable tenant-scoped snapshots. Cross-capability source
-- identifiers/revisions are retained as provenance, not foreign-key-owned copies.
CREATE TABLE development_gate_instance (
    tenant_id UUID NOT NULL,
    gate_instance_id UUID NOT NULL,
    gate_definition_id UUID NOT NULL,
    gate_definition_version INTEGER NOT NULL,
    gate_code VARCHAR(120) NOT NULL,
    opportunity_id UUID NOT NULL,
    opportunity_version BIGINT NOT NULL,
    feasibility_case_id UUID NOT NULL,
    feasibility_case_version BIGINT NOT NULL,
    opened_at TIMESTAMPTZ NOT NULL,
    gate_instance_payload JSONB NOT NULL,
    PRIMARY KEY (tenant_id, gate_instance_id),
    CONSTRAINT fk_development_gate_instance_definition
        FOREIGN KEY (gate_definition_id, gate_definition_version)
        REFERENCES development_gate_definition (definition_id, definition_version)
        ON DELETE RESTRICT,
    CONSTRAINT ck_development_gate_instance_versions CHECK (
        opportunity_version >= 0 AND feasibility_case_version >= 0
    ),
    CONSTRAINT ck_development_gate_instance_payload CHECK (
        jsonb_typeof(gate_instance_payload) = 'object'
        AND COALESCE(gate_instance_payload->>'instanceId', '') = gate_instance_id::text
        AND COALESCE(gate_instance_payload #>> '{tenantId,value}', '') = tenant_id::text
        AND COALESCE(gate_instance_payload->>'gateDefinitionId', '') = gate_definition_id::text
        AND COALESCE(gate_instance_payload->>'gateDefinitionVersion', '') = gate_definition_version::text
    )
);

CREATE INDEX ix_development_gate_instance_opportunity
    ON development_gate_instance (tenant_id, opportunity_id, gate_code, opened_at DESC);

CREATE INDEX ix_development_gate_instance_feasibility
    ON development_gate_instance (tenant_id, feasibility_case_id, opened_at DESC);

-- A gate's durable review opinions are scoped to its tenant and feasibility case.
CREATE TABLE development_review_opinion (
    tenant_id UUID NOT NULL,
    feasibility_case_id UUID NOT NULL,
    opinion_id UUID NOT NULL,
    reviewed_at TIMESTAMPTZ NOT NULL,
    opinion_payload JSONB NOT NULL,
    PRIMARY KEY (tenant_id, feasibility_case_id, opinion_id),
    CONSTRAINT ck_development_review_opinion_payload CHECK (
        jsonb_typeof(opinion_payload) = 'object'
        AND COALESCE(opinion_payload->>'opinionId', '') = opinion_id::text
    )
);

CREATE INDEX ix_development_review_opinion_case_time
    ON development_review_opinion (tenant_id, feasibility_case_id, reviewed_at, opinion_id);

-- The decision row must reference a gate instance in the same tenant.
ALTER TABLE development_decision
    ADD CONSTRAINT fk_development_decision_gate_instance
    FOREIGN KEY (tenant_id, gate_instance_id)
    REFERENCES development_gate_instance (tenant_id, gate_instance_id)
    ON DELETE RESTRICT;

CREATE OR REPLACE FUNCTION reject_development_gate_definition_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Development gate definitions are immutable revisions; UPDATE/DELETE is forbidden';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_development_gate_definition_immutable
    BEFORE UPDATE OR DELETE ON development_gate_definition
    FOR EACH ROW EXECUTE FUNCTION reject_development_gate_definition_mutation();

CREATE OR REPLACE FUNCTION reject_development_gate_instance_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Development gate instances are immutable snapshots; UPDATE/DELETE is forbidden';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_development_gate_instance_immutable
    BEFORE UPDATE OR DELETE ON development_gate_instance
    FOR EACH ROW EXECUTE FUNCTION reject_development_gate_instance_mutation();

CREATE OR REPLACE FUNCTION reject_development_review_opinion_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Development review opinions are immutable facts; UPDATE/DELETE is forbidden';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_development_review_opinion_immutable
    BEFORE UPDATE OR DELETE ON development_review_opinion
    FOR EACH ROW EXECUTE FUNCTION reject_development_review_opinion_mutation();
