-- V4: rotating refresh tokens. Only a SHA-256 hash of the token is stored.
CREATE TABLE refresh_token (
    id          uuid         PRIMARY KEY,
    staff_id    uuid         NOT NULL REFERENCES staff (id) ON DELETE CASCADE,
    family_id   uuid         NOT NULL,
    token_hash  varchar(64)  NOT NULL,
    issued_at   timestamptz  NOT NULL,
    expires_at  timestamptz  NOT NULL,
    revoked_at  timestamptz,
    user_agent  varchar(300),
    ip_address  varchar(45),
    CONSTRAINT uq_refresh_token_hash UNIQUE (token_hash)
);
CREATE INDEX ix_refresh_token_staff   ON refresh_token (staff_id);
CREATE INDEX ix_refresh_token_family  ON refresh_token (family_id);
CREATE INDEX ix_refresh_token_expires ON refresh_token (expires_at);
