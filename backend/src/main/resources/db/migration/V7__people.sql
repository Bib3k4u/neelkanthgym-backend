-- V7: people (leads, trials, members) with trials, transfers and notes.
-- One record per person for their whole life at the gym; the phone number is unique across all locations.

CREATE TABLE person (
    id                      uuid         PRIMARY KEY,
    full_name               varchar(120) NOT NULL,
    phone                   varchar(16)  NOT NULL,
    email                   varchar(254),
    gender                  varchar(10),
    date_of_birth           date,
    address                 varchar(300),
    emergency_contact_name  varchar(120),
    emergency_contact_phone varchar(16),
    photo_url               varchar(500),
    location_id             uuid         NOT NULL REFERENCES location (id),
    stage                   varchar(10)  NOT NULL,
    source                  varchar(20),
    partner_name            varchar(120),
    assigned_trainer_id     uuid         REFERENCES staff (id),
    whatsapp_consent        boolean      NOT NULL DEFAULT false,
    notes                   varchar(2000),
    joined_on               date,
    follow_up_status        varchar(20),
    follow_up_date          date,
    created_at              timestamptz  NOT NULL,
    updated_at              timestamptz  NOT NULL,
    created_by              uuid,
    updated_by              uuid,
    version                 bigint       NOT NULL DEFAULT 0,
    CONSTRAINT ck_person_stage  CHECK (stage IN ('LEAD', 'TRIAL', 'MEMBER', 'INACTIVE')),
    CONSTRAINT ck_person_gender CHECK (gender IS NULL OR gender IN ('MALE', 'FEMALE', 'OTHER')),
    CONSTRAINT ck_person_source CHECK (source IS NULL OR source IN
        ('WALK_IN', 'REFERRAL', 'WEBSITE_WHATSAPP', 'INSTAGRAM', 'PARTNER', 'OTHER')),
    CONSTRAINT ck_person_follow_up CHECK (follow_up_status IS NULL OR follow_up_status IN
        ('NEW', 'CONTACTED', 'WILL_JOIN', 'NOT_INTERESTED', 'JOINED'))
);

CREATE UNIQUE INDEX uq_person_phone ON person (phone);
-- the member list: one location, one stage, newest or alphabetical
CREATE INDEX ix_person_location_stage ON person (location_id, stage, created_at DESC);
CREATE INDEX ix_person_location_name  ON person (location_id, lower(full_name));
CREATE INDEX ix_person_trainer        ON person (assigned_trainer_id) WHERE assigned_trainer_id IS NOT NULL;
CREATE INDEX ix_person_follow_up      ON person (follow_up_date) WHERE follow_up_date IS NOT NULL;

-- Visits by leads: a free trial or a paid day pass. The fee is kept here until payments arrive.
CREATE TABLE person_trial (
    id           uuid        PRIMARY KEY,
    person_id    uuid        NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    location_id  uuid        NOT NULL REFERENCES location (id),
    visit_date   date        NOT NULL,
    trial_type   varchar(10) NOT NULL,
    fee_paise    bigint      NOT NULL DEFAULT 0,
    payment_mode varchar(20),
    notes        varchar(500),
    created_at   timestamptz NOT NULL,
    created_by   uuid,
    CONSTRAINT ck_trial_type CHECK (trial_type IN ('FREE', 'DAY_PASS')),
    CONSTRAINT ck_trial_fee  CHECK (fee_paise >= 0),
    CONSTRAINT ck_trial_mode CHECK (payment_mode IS NULL OR payment_mode IN ('CASH', 'UPI', 'CARD', 'BANK_TRANSFER', 'OTHER'))
);
CREATE INDEX ix_person_trial_person ON person_trial (person_id, visit_date DESC);

-- Moving a person to another branch is never silent: every move is kept.
CREATE TABLE person_transfer (
    id               uuid         PRIMARY KEY,
    person_id        uuid         NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    from_location_id uuid         NOT NULL REFERENCES location (id),
    to_location_id   uuid         NOT NULL REFERENCES location (id),
    reason           varchar(300),
    transferred_at   timestamptz  NOT NULL,
    transferred_by   uuid
);
CREATE INDEX ix_person_transfer_person ON person_transfer (person_id, transferred_at DESC);

CREATE TABLE person_note (
    id         uuid          PRIMARY KEY,
    person_id  uuid          NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    body       varchar(2000) NOT NULL,
    created_at timestamptz   NOT NULL,
    created_by uuid
);
CREATE INDEX ix_person_note_person ON person_note (person_id, created_at DESC);
