-- ─────────────────────────────────────────────────────────
-- V6: Add password_hash column to users table
-- This column was missing from V1.
-- Flyway golden rule: never edit applied migrations.
-- Always add a new migration file instead.
-- ─────────────────────────────────────────────────────────

ALTER TABLE users
    ADD COLUMN password_hash VARCHAR(255) NOT NULL DEFAULT 'PLACEHOLDER';

-- Remove the default after adding the column.
-- DEFAULT was needed to satisfy NOT NULL for existing rows.
-- In production we would backfill real hashed passwords first.
ALTER TABLE users
    ALTER COLUMN password_hash DROP DEFAULT;