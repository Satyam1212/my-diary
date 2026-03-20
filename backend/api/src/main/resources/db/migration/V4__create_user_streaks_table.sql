-- ─────────────────────────────────────────────────────────
-- V4: Create User Streaks Table
-- Tracks each user's daily writing streak.
-- One streak record per user.
-- Depends on users table (V1 must run first).
-- ─────────────────────────────────────────────────────────

CREATE TABLE user_streaks (

    id              UUID            DEFAULT uuid_generate_v4() PRIMARY KEY,
    -- Standard UUID primary key.

    user_id         UUID            NOT NULL UNIQUE,
    -- UNIQUE enforces one streak record per user.
    -- NOT NULL = streak record must belong to a user.
    -- UNIQUE = you cannot have two streak records for the
    -- same user. Database enforces this automatically.

    CONSTRAINT fk_streaks_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,
    -- If the user is deleted, their streak record
    -- is deleted too. Clean data removal.

    current_streak  INTEGER         NOT NULL DEFAULT 0,
    -- How many consecutive days the user has written.
    -- Starts at 0 for new users.
    -- Increments by 1 each day they write.
    -- Resets to 1 (not 0) when they miss a day.
    -- Resets to 1 not 0 because writing today after
    -- a gap means your new streak starts today = 1.

    longest_streak  INTEGER         NOT NULL DEFAULT 0,
    -- The user's personal best streak ever achieved.
    -- Never decreases. Only updates when current_streak
    -- exceeds it.
    -- Motivational feature - shows historical best.

    last_entry_date DATE,
    -- The date of the user's most recent diary entry.
    -- NULL for brand new users who have never written.
    -- Updated every time a new entry is saved.
    -- This is the key field for streak calculation logic.

    updated_at      TIMESTAMP       NOT NULL DEFAULT NOW()
    -- When the streak was last recalculated.
    -- No created_at because the record is created
    -- automatically when user registers.
);

-- ─────────────────────────────────────────────────────────
-- STREAK CALCULATION LOGIC (for developer reference)
-- This logic runs in Java every time an entry is saved.
-- Documented here so the intent is clear at the DB level.
-- ─────────────────────────────────────────────────────────

-- When a new diary entry is saved:
--
--   IF last_entry_date IS NULL
--     → First entry ever. Set current_streak = 1.
--
--   IF last_entry_date = TODAY
--     → Already wrote today. Do nothing. Streak unchanged.
--
--   IF last_entry_date = YESTERDAY
--     → Consecutive day. current_streak = current_streak + 1
--
--   IF last_entry_date < YESTERDAY (2+ days ago)
--     → Streak broken. Reset current_streak = 1.
--
--   ALWAYS AFTER ABOVE:
--     IF current_streak > longest_streak
--       → New personal best. Update longest_streak.

-- ─────────────────────────────────────────────────────────
-- INDEXES
-- ─────────────────────────────────────────────────────────

CREATE INDEX idx_streaks_user_id
    ON user_streaks(user_id);
-- Fast lookup of streak record by user.
-- Called every time an entry is saved.

-- ─────────────────────────────────────────────────────────
-- COMMENTS
-- ─────────────────────────────────────────────────────────
COMMENT ON TABLE user_streaks IS 'Daily writing streak tracking - one record per user';
COMMENT ON COLUMN user_streaks.current_streak IS 'Consecutive days written - resets to 1 on missed day';
COMMENT ON COLUMN user_streaks.longest_streak IS 'Personal best streak - never decreases';
COMMENT ON COLUMN user_streaks.last_entry_date IS 'Key field for streak calculation - compared against today on each save';