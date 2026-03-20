-- ─────────────────────────────────────────────────────────
-- V5: Create Audit Logs Table
-- Records every meaningful action in the system.
-- Required for security monitoring, GDPR compliance,
-- and production debugging.
-- Depends on users table (V1 must run first).
-- ─────────────────────────────────────────────────────────

CREATE TABLE audit_logs (

    id              UUID            DEFAULT uuid_generate_v4() PRIMARY KEY,
    -- Standard UUID primary key.

    user_id         UUID,
    -- NULLABLE. No NOT NULL here - intentional.
    -- Some events happen before a user is authenticated.
    -- Example: failed login attempt.
    -- The person trying to login has no valid user_id yet
    -- but we still want to log the attempt for security.

    CONSTRAINT fk_audit_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE SET NULL,
    -- ON DELETE SET NULL is different from CASCADE.
    -- If the user is deleted:
    --   CASCADE  → delete the audit log row entirely
    --   SET NULL → keep the audit log, set user_id to NULL
    -- We use SET NULL because audit logs are permanent records.
    -- Even after a user deletes their account we keep the
    -- history of what happened. GDPR requires this for
    -- security and fraud investigation purposes.

    action          VARCHAR(100)    NOT NULL,
    -- What happened. Always use SCREAMING_SNAKE_CASE.
    -- Consistent naming makes logs searchable and filterable.
    -- Examples:
    --   USER_REGISTERED
    --   USER_LOGIN_SUCCESS
    --   USER_LOGIN_FAILED
    --   ENTRY_CREATED
    --   ENTRY_UPDATED
    --   ENTRY_DELETED
    --   ENTRY_MADE_PUBLIC
    --   ENTRY_MADE_PRIVATE
    --   REACTION_ADDED
    --   REACTION_REMOVED

    entity_type     VARCHAR(50),
    -- Which type of record was affected.
    -- Nullable because some actions have no specific entity.
    -- Examples: 'user', 'diary_entry', 'reaction'

    entity_id       UUID,
    -- Which specific record was affected.
    -- Nullable for the same reason as entity_type.
    -- Combined with entity_type gives full context:
    -- entity_type='diary_entry' + entity_id='550e8400...'
    -- means we know exactly which entry was affected.

    ip_address      VARCHAR(45),
    -- The IP address of the request.
    -- Nullable because some internal system events
    -- have no associated IP address.
    -- VARCHAR(45) because:
    --   IPv4 maximum = 15 chars (192.168.100.200)
    --   IPv6 maximum = 45 chars (2001:0db8:85a3:0000:...)
    --   45 covers both formats safely.

    metadata        JSONB,
    -- Flexible JSON storage for extra event specific context.
    -- JSONB = Binary JSON. Stored in compressed binary format.
    -- Faster to query than plain JSON. Supports indexing.
    -- Nullable because not all events have extra context.
    -- Examples of what goes here:
    --   Login failed: { "attemptCount": 3, "userAgent": "Chrome" }
    --   Entry shared: { "wordCount": 245, "mood": "Calm" }
    --   Password changed: { "requestedBy": "user", "method": "email" }
    -- JSONB lets us store different shapes of data per event
    -- without needing a new column for every possible field.

    created_at      TIMESTAMP       NOT NULL DEFAULT NOW()
    -- When this event occurred.
    -- No updated_at column on audit_logs.
    -- Audit logs are INSERT ONLY. We never UPDATE them.
    -- They are the permanent historical record of the system.
    -- Once written, a log entry never changes. Ever.
);

-- ─────────────────────────────────────────────────────────
-- INDEXES
-- ─────────────────────────────────────────────────────────

CREATE INDEX idx_audit_user_id
    ON audit_logs(user_id);
-- Find all actions by a specific user.
-- Used in security investigations and user activity reports.

CREATE INDEX idx_audit_action
    ON audit_logs(action);
-- Find all events of a specific type.
-- Example: find all USER_LOGIN_FAILED events.
-- Critical for security monitoring dashboards.

CREATE INDEX idx_audit_created_at
    ON audit_logs(created_at DESC);
-- DESC = newest first.
-- Audit log queries almost always want most recent events.
-- This index makes time based queries fast.
-- Example: show all events from the last 24 hours.

CREATE INDEX idx_audit_entity
    ON audit_logs(entity_type, entity_id);
-- Composite index for entity lookups.
-- Find all events related to a specific record.
-- Example: show all events for diary_entry with id X.

-- ─────────────────────────────────────────────────────────
-- COMMENTS
-- ─────────────────────────────────────────────────────────
COMMENT ON TABLE audit_logs IS 'Append only log of all system events. Never update or delete rows.';
COMMENT ON COLUMN audit_logs.user_id IS 'Nullable - some events occur before authentication';
COMMENT ON COLUMN audit_logs.action IS 'SCREAMING_SNAKE_CASE event name - always consistent naming';
COMMENT ON COLUMN audit_logs.metadata IS 'JSONB for flexible event specific extra context';
COMMENT ON COLUMN audit_logs.ip_address IS 'VARCHAR(45) covers both IPv4 (15 chars) and IPv6 (45 chars)';