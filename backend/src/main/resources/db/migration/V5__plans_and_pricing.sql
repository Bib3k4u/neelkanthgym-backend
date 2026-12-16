-- V5: plan catalog, per-branch availability and price history, per-branch fees.
-- Money is stored as integer paise. Prices are effective-dated: a change inserts a new row
-- (history is kept); the current price is the latest row whose effective_from <= today.

CREATE TABLE plan (
    id              uuid         PRIMARY KEY,
    name            varchar(80)  NOT NULL,
    duration_months integer      NOT NULL,
    description     varchar(500),
    display_order   integer      NOT NULL DEFAULT 0,
    active          boolean      NOT NULL DEFAULT true,
    created_at      timestamptz  NOT NULL,
    updated_at      timestamptz  NOT NULL,
    created_by      uuid,
    updated_by      uuid,
    version         bigint       NOT NULL DEFAULT 0,
    CONSTRAINT ck_plan_duration CHECK (duration_months BETWEEN 1 AND 60)
);
CREATE UNIQUE INDEX uq_plan_name ON plan (lower(name));

-- Is this plan offered at this branch? (It is only sellable when a current price also exists.)
CREATE TABLE plan_location (
    id          uuid        PRIMARY KEY,
    plan_id     uuid        NOT NULL REFERENCES plan (id),
    location_id uuid        NOT NULL REFERENCES location (id),
    available   boolean     NOT NULL DEFAULT true,
    created_at  timestamptz NOT NULL,
    updated_at  timestamptz NOT NULL,
    created_by  uuid,
    updated_by  uuid,
    version     bigint      NOT NULL DEFAULT 0,
    CONSTRAINT uq_plan_location UNIQUE (plan_id, location_id)
);
CREATE INDEX ix_plan_location_location ON plan_location (location_id);

CREATE TABLE plan_price (
    id             uuid        PRIMARY KEY,
    plan_id        uuid        NOT NULL REFERENCES plan (id),
    location_id    uuid        NOT NULL REFERENCES location (id),
    amount_paise   bigint      NOT NULL,
    effective_from date        NOT NULL,
    created_at     timestamptz NOT NULL,
    updated_at     timestamptz NOT NULL,
    created_by     uuid,
    updated_by     uuid,
    version        bigint      NOT NULL DEFAULT 0,
    CONSTRAINT ck_plan_price_positive CHECK (amount_paise > 0),
    CONSTRAINT uq_plan_price_version UNIQUE (plan_id, location_id, effective_from)
);
CREATE INDEX ix_plan_price_lookup ON plan_price (location_id, plan_id, effective_from DESC);

CREATE TABLE location_fee (
    id             uuid        PRIMARY KEY,
    location_id    uuid        NOT NULL REFERENCES location (id),
    fee_type       varchar(20) NOT NULL,
    amount_paise   bigint      NOT NULL,
    effective_from date        NOT NULL,
    created_at     timestamptz NOT NULL,
    updated_at     timestamptz NOT NULL,
    created_by     uuid,
    updated_by     uuid,
    version        bigint      NOT NULL DEFAULT 0,
    CONSTRAINT ck_location_fee_type CHECK (fee_type IN ('JOINING', 'DAY_PASS')),
    CONSTRAINT ck_location_fee_amount CHECK (amount_paise >= 0),
    CONSTRAINT uq_location_fee_version UNIQUE (location_id, fee_type, effective_from)
);

-- The plan types the gym already uses. They are NOT offered anywhere until SuperAdmin sets a price.
INSERT INTO plan (id, name, duration_months, display_order, active, created_at, updated_at, version) VALUES
    (gen_random_uuid(), 'Monthly',     1,  1, true, now(), now(), 0),
    (gen_random_uuid(), 'Quarterly',   3,  2, true, now(), now(), 0),
    (gen_random_uuid(), 'Half-yearly', 6,  3, true, now(), now(), 0),
    (gen_random_uuid(), 'Yearly',      12, 4, true, now(), now(), 0);
