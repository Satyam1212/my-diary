-- ─────────────────────────────────────────────────────────
-- V3: Create Reactions Table
-- Stores every emoji reaction on every public entry.
-- Depends on users (V1) and diary_entries (V2).
-- Both V1 and V2 must run before this file.
-- ─────────────────────────────────────────────────────────

CREATE TABLE reactions (

    id              UUID            DEFAULT uuid_generate_v4() PRIMARY KEY,
    -- Standard UUID primary key. Same pattern as all tables.

    entry_id        UUID            NOT NULL,
    -- Which entry was reacted to.
    -- NOT NULL = a reaction must belong to an entry.

    CONSTRAINT fk_reactions_entry
        FOREIGN KEY (entry_id)
        REFERENCES diary_entries(id)
        ON DELETE CASCADE,
    -- If the diary entry is deleted, all its reactions
    -- are automatically deleted too.
    -- Reactions cannot exist without their parent entry.

    reactor_id      UUID            NOT NULL,
    -- Who added this reaction.
    -- NOT NULL = anonymous reactions not allowed.
    -- Every reaction is tied to a real registered user.
    -- Prevents bots from inflating reaction counts.

    CONSTRAINT fk_reactions_user
        FOREIGN KEY (reactor_id)
        REFERENCES users(id)
        ON DELETE CASCADE,
    -- If the user who reacted is deleted,
    -- their reactions are deleted too.
    -- Clean removal of all user data on account deletion.

    emoji           VARCHAR(10)     NOT NULL,
    -- The actual reaction emoji stored as text.
    -- Examples: '🤍', '🌸', '💭', '✨', '🥹', '🌿'
    -- VARCHAR(10) safely fits any emoji including
    -- complex multi-codepoint emojis.
    -- NOT NULL = a reaction must have an emoji.

    created_at      TIMESTAMP       NOT NULL DEFAULT NOW(),
    -- When the reaction was added.
    -- No updated_at because reactions are never edited.
    -- You either add a reaction or remove it entirely.

    -- ─────────────────────────────────────────────────────
    -- CRITICAL CONSTRAINT
    -- One user can only react with the same emoji once
    -- per entry. This is a fundamental business rule.
    -- We enforce it at BOTH levels:
    -- 1. Application code checks before inserting
    -- 2. Database constraint rejects duplicates anyway
    -- Database is the last line of defence.
    -- Application code can have bugs. Database constraints
    -- cannot be bypassed by any code path.
    -- ─────────────────────────────────────────────────────
    CONSTRAINT unique_reaction UNIQUE (entry_id, reactor_id, emoji)
    -- This means the combination of entry_id + reactor_id + emoji
    -- must be unique across all rows.
    -- Same user CAN react with different emojis to same entry:
    -- entry_id=1, reactor_id=5, emoji='🤍'  ← allowed
    -- entry_id=1, reactor_id=5, emoji='🌸'  ← allowed (different emoji)
    -- entry_id=1, reactor_id=5, emoji='🤍'  ← REJECTED (duplicate)
);

-- ─────────────────────────────────────────────────────────
-- INDEXES
-- ─────────────────────────────────────────────────────────

CREATE INDEX idx_reactions_entry_id
    ON reactions(entry_id);
-- Most common query: count all reactions for a specific entry.
-- Used every time an entry is displayed on the feed.

CREATE INDEX idx_reactions_reactor_id
    ON reactions(reactor_id);
-- Used to find all reactions a specific user has made.
-- Needed to show which entries the current user has reacted to.

-- ─────────────────────────────────────────────────────────
-- COMMENTS
-- ─────────────────────────────────────────────────────────
COMMENT ON TABLE reactions IS 'Emoji reactions on public diary entries';
COMMENT ON COLUMN reactions.reactor_id IS 'User who reacted - anonymous reactions not permitted';
COMMENT ON COLUMN reactions.emoji IS 'One of the allowed reaction emojis: 🤍 🌸 💭 ✨ 🥹 🌿';
COMMENT ON CONSTRAINT unique_reaction ON reactions IS 'One emoji per user per entry - enforced at database level';