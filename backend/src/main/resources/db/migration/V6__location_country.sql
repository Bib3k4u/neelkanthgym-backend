-- V6: locations get a country. Existing branches are in India.
ALTER TABLE location ADD COLUMN country varchar(80) NOT NULL DEFAULT 'India';
