-- =============================================================================
-- V5__citext_to_varchar_with_lower_index.sql
-- Convert citext columns to VARCHAR(320) with a functional LOWER(email) unique
-- index so Hibernate 6 ddl-auto=validate matches standard JDBC VARCHAR types.
-- =============================================================================

ALTER TABLE users DROP CONSTRAINT IF EXISTS uq_users_email;
ALTER TABLE users ALTER COLUMN email TYPE VARCHAR(320);
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_email_lower ON users (LOWER(email));

ALTER TABLE oauth_accounts ALTER COLUMN provider_email TYPE VARCHAR(320);
