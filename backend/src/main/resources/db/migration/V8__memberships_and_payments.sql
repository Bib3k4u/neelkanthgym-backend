-- V8: memberships, payments with receipts, cash close, bulk-import batches.
-- Money is integer paise. Payments are append-only: a mistake is voided by a reversal row, never edited.

CREATE TABLE import_batch (
    id              uuid        PRIMARY KEY,
    location_id     uuid        NOT NULL REFERENCES location (id),
    rows_total      int         NOT NULL,
    rows_imported   int         NOT NULL,
    rows_skipped    int         NOT NULL,
    status          varchar(12) NOT NULL DEFAULT 'COMMITTED',
    created_at      timestamptz NOT NULL DEFAULT now(),
    created_by      uuid,
    rolled_back_at  timestamptz,
    rolled_back_by  uuid,
    CONSTRAINT ck_import_status CHECK (status IN ('COMMITTED', 'ROLLED_BACK'))
);

-- What the member list needs without joining memberships: when the paid period ends, and for which plan.
ALTER TABLE person
    ADD COLUMN paid_until        date,
    ADD COLUMN current_plan_id   uuid REFERENCES plan (id),
    ADD COLUMN current_plan_name varchar(80),
    ADD COLUMN import_batch_id   uuid REFERENCES import_batch (id);

CREATE INDEX ix_person_location_expiry ON person (location_id, paid_until) WHERE paid_until IS NOT NULL;
CREATE INDEX ix_person_import_batch    ON person (import_batch_id) WHERE import_batch_id IS NOT NULL;

CREATE TABLE membership (
    id                 uuid         PRIMARY KEY,
    person_id          uuid         NOT NULL REFERENCES person (id),
    location_id        uuid         NOT NULL REFERENCES location (id),
    plan_id            uuid         NOT NULL REFERENCES plan (id),
    plan_name          varchar(80)  NOT NULL,
    duration_months    int          NOT NULL,
    start_date         date         NOT NULL,
    end_date           date         NOT NULL,
    list_price_paise   bigint       NOT NULL,
    discount_paise     bigint       NOT NULL DEFAULT 0,
    discount_reason    varchar(300),
    joining_fee_paise  bigint       NOT NULL DEFAULT 0,
    joining_fee_waiver_reason varchar(300),
    final_paise        bigint       NOT NULL,
    status             varchar(10)  NOT NULL DEFAULT 'ACTIVE',
    cancelled_at       timestamptz,
    cancel_reason      varchar(300),
    extended_days      int          NOT NULL DEFAULT 0,
    legacy             boolean      NOT NULL DEFAULT false,
    import_batch_id    uuid         REFERENCES import_batch (id),
    notes              varchar(500),
    created_at         timestamptz  NOT NULL,
    updated_at         timestamptz  NOT NULL,
    created_by         uuid,
    updated_by         uuid,
    version            bigint       NOT NULL DEFAULT 0,
    CONSTRAINT ck_membership_status CHECK (status IN ('ACTIVE', 'CANCELLED')),
    CONSTRAINT ck_membership_dates  CHECK (end_date >= start_date),
    CONSTRAINT ck_membership_money  CHECK (list_price_paise >= 0 AND discount_paise >= 0
                                           AND joining_fee_paise >= 0 AND final_paise >= 0)
);

CREATE INDEX ix_membership_person   ON membership (person_id, start_date);
CREATE INDEX ix_membership_location ON membership (location_id, end_date) WHERE status = 'ACTIVE';
CREATE INDEX ix_membership_batch    ON membership (import_batch_id) WHERE import_batch_id IS NOT NULL;

CREATE TABLE membership_extension (
    id            uuid         PRIMARY KEY,
    membership_id uuid         NOT NULL REFERENCES membership (id),
    days          int          NOT NULL,
    reason        varchar(300) NOT NULL,
    old_end_date  date         NOT NULL,
    new_end_date  date         NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    created_by    uuid
);

CREATE TABLE receipt_counter (
    location_id uuid       NOT NULL REFERENCES location (id),
    fin_year    varchar(7) NOT NULL,
    last_seq    int        NOT NULL,
    PRIMARY KEY (location_id, fin_year)
);

CREATE TABLE payment (
    id                 uuid         PRIMARY KEY,
    receipt_no         varchar(30),
    fin_year           varchar(7),
    receipt_seq        int,
    location_id        uuid         NOT NULL REFERENCES location (id),
    person_id          uuid         NOT NULL REFERENCES person (id),
    membership_id      uuid         REFERENCES membership (id),
    type               varchar(12)  NOT NULL,
    amount_paise       bigint       NOT NULL,
    mode               varchar(14)  NOT NULL,
    reference          varchar(80),
    collected_by       uuid         REFERENCES staff (id),
    paid_at            timestamptz  NOT NULL,
    notes              varchar(500),
    voided_at          timestamptz,
    voided_by          uuid,
    void_reason        varchar(300),
    reverses_payment_id uuid        REFERENCES payment (id),
    amount_known       boolean      NOT NULL DEFAULT true,
    legacy             boolean      NOT NULL DEFAULT false,
    import_batch_id    uuid         REFERENCES import_batch (id),
    created_at         timestamptz  NOT NULL,
    updated_at         timestamptz  NOT NULL,
    created_by         uuid,
    updated_by         uuid,
    version            bigint       NOT NULL DEFAULT 0,
    CONSTRAINT ck_payment_type CHECK (type IN ('MEMBERSHIP', 'TRIAL', 'OTHER')),
    CONSTRAINT ck_payment_mode CHECK (mode IN ('CASH', 'UPI', 'CARD', 'BANK_TRANSFER', 'OTHER')),
    CONSTRAINT ck_payment_amount CHECK (amount_paise >= 0 OR reverses_payment_id IS NOT NULL)
);

-- Receipt numbers never repeat within a location and financial year (legacy rows have none).
CREATE UNIQUE INDEX uq_payment_receipt_seq ON payment (location_id, fin_year, receipt_seq) WHERE receipt_seq IS NOT NULL;
CREATE UNIQUE INDEX uq_payment_receipt_no  ON payment (receipt_no) WHERE receipt_no IS NOT NULL;
-- a payment can be reversed only once
CREATE UNIQUE INDEX uq_payment_reverses    ON payment (reverses_payment_id) WHERE reverses_payment_id IS NOT NULL;
CREATE INDEX ix_payment_location_time ON payment (location_id, paid_at DESC);
CREATE INDEX ix_payment_person        ON payment (person_id, paid_at DESC);
CREATE INDEX ix_payment_collector     ON payment (collected_by, paid_at DESC) WHERE collected_by IS NOT NULL;
CREATE INDEX ix_payment_membership    ON payment (membership_id) WHERE membership_id IS NOT NULL;
CREATE INDEX ix_payment_batch         ON payment (import_batch_id) WHERE import_batch_id IS NOT NULL;

CREATE TABLE cash_close (
    id                 uuid         PRIMARY KEY,
    location_id        uuid         NOT NULL REFERENCES location (id),
    close_date         date         NOT NULL,
    expected_cash_paise bigint      NOT NULL,
    counted_cash_paise bigint       NOT NULL,
    difference_paise   bigint       NOT NULL,
    upi_paise          bigint       NOT NULL DEFAULT 0,
    card_paise         bigint       NOT NULL DEFAULT 0,
    bank_paise         bigint       NOT NULL DEFAULT 0,
    other_paise        bigint       NOT NULL DEFAULT 0,
    note               varchar(500),
    closed_by          uuid,
    closed_at          timestamptz  NOT NULL,
    CONSTRAINT uq_cash_close_day UNIQUE (location_id, close_date)
);
