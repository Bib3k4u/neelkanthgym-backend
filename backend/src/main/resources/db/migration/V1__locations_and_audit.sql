-- V1: locations and audit log.
-- Conventions: uuid primary keys, timestamptz (UTC), snake_case, money (later) in integer paise.

CREATE TABLE location (
    id               uuid         PRIMARY KEY,
    name             varchar(120) NOT NULL,
    code             varchar(8)   NOT NULL,
    address_line     varchar(300) NOT NULL,
    city             varchar(80),
    state            varchar(80),
    pincode          varchar(10),
    phone            varchar(20),
    whatsapp_number  varchar(20),
    email            varchar(254),
    map_link         varchar(500),
    map_embed_url    varchar(500),
    active           boolean      NOT NULL DEFAULT true,
    created_at       timestamptz  NOT NULL,
    updated_at       timestamptz  NOT NULL,
    created_by       uuid,
    updated_by       uuid,
    version          bigint       NOT NULL DEFAULT 0,
    CONSTRAINT uq_location_code UNIQUE (code),
    CONSTRAINT uq_location_name UNIQUE (name),
    CONSTRAINT ck_location_code_upper CHECK (code = upper(code) AND code ~ '^[A-Z0-9]{2,8}$')
);

CREATE TABLE audit_log (
    id           uuid         PRIMARY KEY,
    occurred_at  timestamptz  NOT NULL DEFAULT now(),
    actor_id     uuid,
    action       varchar(60)  NOT NULL,
    entity_type  varchar(60)  NOT NULL,
    entity_id    uuid,
    location_id  uuid,
    before_state jsonb,
    after_state  jsonb,
    request_id   varchar(64)
);

CREATE INDEX ix_audit_entity   ON audit_log (entity_type, entity_id, occurred_at DESC);
CREATE INDEX ix_audit_time     ON audit_log (occurred_at DESC);
CREATE INDEX ix_audit_location ON audit_log (location_id, occurred_at DESC);
CREATE INDEX ix_audit_actor    ON audit_log (actor_id, occurred_at DESC);
