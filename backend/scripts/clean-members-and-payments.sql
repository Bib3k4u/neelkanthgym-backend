-- Removes every member and every payment, and everything that hangs off them. Staff, locations, plans and
-- prices, website content (gallery, notices) and sign-in sessions are kept.
-- Run it inside a transaction you can look at first:  psql ... -f clean-members-and-payments.sql
BEGIN;
DELETE FROM person_note;
DELETE FROM person_transfer;
DELETE FROM person_trial;
DELETE FROM membership_extension;
UPDATE payment SET reverses_payment_id = NULL WHERE reverses_payment_id IS NOT NULL;
DELETE FROM payment;
DELETE FROM membership;
DELETE FROM person;
DELETE FROM import_batch;
DELETE FROM receipt_counter;                       -- receipt numbers start again from 000001
DELETE FROM audit_log WHERE entity_type IN ('PERSON', 'IMPORT', 'MEMBERSHIP', 'PAYMENT');
COMMIT;
