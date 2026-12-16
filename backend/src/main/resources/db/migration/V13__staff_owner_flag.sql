-- The website's "owner" is a person, not a role: there can be several SuperAdmins but only one owner.
ALTER TABLE staff ADD COLUMN is_owner boolean NOT NULL DEFAULT false;
CREATE UNIQUE INDEX uq_staff_single_owner ON staff (is_owner) WHERE is_owner AND deleted_at IS NULL;
