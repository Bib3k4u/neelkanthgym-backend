-- The gym's number is now 88001 48700 (the owner's number). It shows on receipts and the location pages,
-- so move every branch that still has the old seeded number (phone and WhatsApp) over to it.
UPDATE location SET phone = '+918800148700', updated_at = now() WHERE phone = '+919810642646';
UPDATE location SET whatsapp_number = '+918800148700', updated_at = now() WHERE whatsapp_number = '+919810642646';
