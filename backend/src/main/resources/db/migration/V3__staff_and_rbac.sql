-- V3: staff accounts, roles, location assignments and per-person permission overrides.
-- Soft delete: rows are kept (deleted_at set); uniqueness only applies to live rows.

CREATE TABLE staff (
    id               uuid          PRIMARY KEY,
    username         varchar(32)   NOT NULL,
    phone            varchar(16)   NOT NULL,
    email            varchar(254),
    full_name        varchar(120),
    photo_url        varchar(500),
    photo_public_id  varchar(200),
    bio              varchar(1000),
    login_enabled    boolean       NOT NULL DEFAULT false,
    active           boolean       NOT NULL DEFAULT true,
    last_login_at    timestamptz,
    deleted_at       timestamptz,
    created_at       timestamptz   NOT NULL,
    updated_at       timestamptz   NOT NULL,
    created_by       uuid,
    updated_by       uuid,
    version          bigint        NOT NULL DEFAULT 0,
    CONSTRAINT ck_staff_username_format CHECK (username ~ '^[a-z0-9._-]{3,32}$'),
    -- Sign-in is Google only, so a person who can log in must have an email.
    CONSTRAINT ck_staff_login_requires_email CHECK (NOT login_enabled OR email IS NOT NULL)
);

CREATE UNIQUE INDEX uq_staff_username ON staff (username)     WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uq_staff_phone    ON staff (phone)        WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uq_staff_email    ON staff (lower(email)) WHERE deleted_at IS NULL AND email IS NOT NULL;

CREATE TABLE staff_role (
    staff_id uuid        NOT NULL REFERENCES staff (id) ON DELETE CASCADE,
    role     varchar(20) NOT NULL,
    PRIMARY KEY (staff_id, role),
    CONSTRAINT ck_staff_role CHECK (role IN ('SUPER_ADMIN', 'LOCATION_ADMIN', 'TRAINER'))
);

CREATE TABLE staff_location (
    staff_id    uuid NOT NULL REFERENCES staff (id)    ON DELETE CASCADE,
    location_id uuid NOT NULL REFERENCES location (id),
    PRIMARY KEY (staff_id, location_id)
);
CREATE INDEX ix_staff_location_location ON staff_location (location_id);

CREATE TABLE staff_permission_override (
    staff_id   uuid        NOT NULL REFERENCES staff (id) ON DELETE CASCADE,
    permission varchar(40) NOT NULL,
    granted    boolean     NOT NULL,
    PRIMARY KEY (staff_id, permission)
);
