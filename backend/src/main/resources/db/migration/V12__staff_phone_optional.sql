-- Coaches who only appear on the public website have no phone number in the CRM.
-- The unique index on phone ignores NULLs, so any number of them is fine.
ALTER TABLE staff ALTER COLUMN phone DROP NOT NULL;
