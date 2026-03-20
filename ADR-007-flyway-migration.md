# ADR-007: Flyway Migration Files

**Date:** 2026-03-01
**Status:** Accepted
**Role:** Backend Developer + Database Administrator
**File Location:** `D:\my-diary\backend\api\src\main\resources\db\migration\`

---

## What This Document Covers

A complete explanation of all 5 Flyway database migration files.
Why each table exists, what every column does, and the reasoning
behind every constraint and index.

---

## Flyway Naming Convention

Every migration file must follow this exact naming pattern:

```
V1__create_users_table.sql
│ ││                    │
│ │└── Double underscore (mandatory)
│ │
│ └── Version number
│     Must be unique
│     Must always increase
│     V1, V2, V3... or V1.1, V1.2 for hotfixes
│
└── Capital V (mandatory)
                         └── Always .sql extension
```

Flyway reads the version number to determine execution order.
V1 always runs before V2. V2 before V3. And so on.

### The Golden Rule of Migrations

```
Migration files are like Git commits.
Once applied to any environment — never edit them.
Always move forward with new migration files.

❌ Wrong: Edit V1__create_users_table.sql
✅ Right: Create V6__add_new_column.sql

Why: Flyway stores a checksum of every applied file.
     If you edit an applied file the checksum changes.
     Flyway detects the mismatch and refuses to start.
     Production goes down. Bad day for everyone.
```

---

## How Flyway Tracks Migrations

Flyway creates a special table called `flyway_schema_history`
in your database automatically on first run:

```
flyway_schema_history
┌─────────┬──────────────────────────────┬─────────┬────────────┐
│ version │ description                  │ success │ checksum   │
├─────────┼──────────────────────────────┼─────────┼────────────┤
│ 1       │ create users table           │ true    │ 482910573  │
│ 2       │ create diary entries table   │ true    │ 871234590  │
│ 3       │ create reactions table       │ true    │ 334521876  │
│ 4       │ create user streaks table    │ true    │ 998712345  │
│ 5       │ create audit logs table      │ true    │ 123456789  │
└─────────┴──────────────────────────────┴─────────┴────────────┘

Next startup: Flyway checks this table.
Already applied = skipped.
Not yet applied = executed in version order.
```

---

## Migration Files Overview

| File                                 | Table Created   | Depends On                     |
| ------------------------------------ | --------------- | ------------------------------ |
| `V1__create_users_table.sql`         | `users`         | Nothing (first table)          |
| `V2__create_diary_entries_table.sql` | `diary_entries` | V1 (users)                     |
| `V3__create_reactions_table.sql`     | `reactions`     | V1 (users), V2 (diary_entries) |
| `V4__create_user_streaks_table.sql`  | `user_streaks`  | V1 (users)                     |
| `V5__create_audit_logs_table.sql`    | `audit_logs`    | V1 (users)                     |

Order matters. Parent tables must exist before child tables.
Foreign keys cannot reference tables that do not exist yet.

---

## V1 — users Table

**File:** `V1__create_users_table.sql`

### Special First Line

```sql
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
```

Enables the uuid-ossp PostgreSQL extension which provides
the `uuid_generate_v4()` function used by all tables.

`IF NOT EXISTS` makes it safe to run multiple times —
idempotent operation.

### Columns

| Column          | Type         | Constraints                             | Explanation                                                                                                     |
| --------------- | ------------ | --------------------------------------- | --------------------------------------------------------------------------------------------------------------- |
| `id`            | UUID         | PRIMARY KEY, DEFAULT uuid_generate_v4() | Auto generated UUID. Never exposes record count unlike integer IDs.                                             |
| `email`         | VARCHAR(255) | NOT NULL, UNIQUE                        | Login identifier. 255 chars covers the official email spec maximum of 254 chars.                                |
| `password_hash` | VARCHAR(255) | NOT NULL                                | bcrypt hash of password. Plain password NEVER stored. Hash is always same length regardless of password length. |
| `username`      | VARCHAR(50)  | NOT NULL, UNIQUE                        | Public display name on Explore feed. 50 chars is generous for a username.                                       |
| `avatar_emoji`  | VARCHAR(10)  | NOT NULL, DEFAULT '🌸'                  | Simple emoji avatar. DEFAULT means it is never null even if not provided.                                       |
| `is_active`     | BOOLEAN      | NOT NULL, DEFAULT TRUE                  | Soft delete flag. FALSE = deactivated. Data preserved.                                                          |
| `created_at`    | TIMESTAMP    | NOT NULL, DEFAULT NOW()                 | When account was created. Set once, never changes.                                                              |
| `updated_at`    | TIMESTAMP    | NOT NULL, DEFAULT NOW()                 | When account was last modified. Updated on every change.                                                        |

### Why UUID Over Integer IDs

```
Integer ID:  1, 2, 3, 4, 5
→ User ID 4 tells attackers exactly 3 users existed before them
→ Easy to enumerate other user IDs
→ Two databases cannot merge without ID conflicts

UUID:  550e8400-e29b-41d4-a716-446655440000
→ Reveals nothing about your data
→ Impossible to guess another user's ID
→ Generated independently on any machine without coordination
→ Industry standard for enterprise systems
```

### Why Soft Delete (is_active) Not Hard Delete

```
Hard delete problems:
  - Diary entries become orphaned (no owner)
  - Foreign key constraints break
  - Audit logs lose their user reference
  - GDPR requires keeping certain records for compliance

Soft delete solution:
  - Set is_active = FALSE
  - All data preserved
  - User cannot log in
  - All relationships intact
  - Audit trail complete
```

### Indexes

```sql
CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_username ON users(username);
CREATE INDEX idx_users_is_active ON users(is_active);
```

| Index                 | Why                                             |
| --------------------- | ----------------------------------------------- |
| `idx_users_email`     | Login queries look up users by email constantly |
| `idx_users_username`  | Public feed queries look up users by username   |
| `idx_users_is_active` | Most queries filter for active users only       |

---

## V2 — diary_entries Table

**File:** `V2__create_diary_entries_table.sql`

### Columns

| Column       | Type         | Constraints                      | Explanation                                                     |
| ------------ | ------------ | -------------------------------- | --------------------------------------------------------------- |
| `id`         | UUID         | PRIMARY KEY                      | Standard.                                                       |
| `user_id`    | UUID         | NOT NULL, FK → users(id) CASCADE | Entry owner. CASCADE = entries deleted when user deleted.       |
| `title`      | VARCHAR(255) | NULLABLE                         | Optional. User may write without a title.                       |
| `body`       | TEXT         | NOT NULL                         | Unlimited length. VARCHAR has a cap. Diaries can be long.       |
| `entry_date` | DATE         | NOT NULL                         | Date the entry is ABOUT — not when it was created.              |
| `mood`       | VARCHAR(50)  | NULLABLE                         | Mood label e.g. 'Happy', 'Calm'.                                |
| `mood_emoji` | VARCHAR(10)  | NULLABLE                         | Stored separately for direct display without parsing.           |
| `is_public`  | BOOLEAN      | NOT NULL, DEFAULT FALSE          | Privacy first. Always private unless explicitly shared.         |
| `photo_url`  | VARCHAR(500) | NULLABLE                         | Cloud storage URL. NULL until Phase 2.                          |
| `word_count` | INTEGER      | NOT NULL, DEFAULT 0              | Pre-calculated on save. Never recounted on read.                |
| `ai_nudged`  | BOOLEAN      | NOT NULL, DEFAULT FALSE          | Tracks if AI already suggested sharing. Prevents repeat nudges. |
| `created_at` | TIMESTAMP    | NOT NULL, DEFAULT NOW()          | When record inserted.                                           |
| `updated_at` | TIMESTAMP    | NOT NULL, DEFAULT NOW()          | When record last changed.                                       |

### Critical Business Rule

```sql
CONSTRAINT unique_user_entry_date UNIQUE (user_id, entry_date)
```

One entry per user per date. Hard rule enforced at database level.
Application code checks this too but database is the last defence.

### entry_date vs created_at

```
entry_date = Feb 14th   ← the day the entry is ABOUT
created_at = Feb 16th   ← the day it was actually written

A user writes about Valentine's Day two days later.
entry_date and created_at are intentionally different.
Calendar view uses entry_date. Audit trail uses created_at.
```

### Indexes

| Index                    | Columns                  | Why                                               |
| ------------------------ | ------------------------ | ------------------------------------------------- |
| `idx_entries_user_id`    | user_id                  | Fetch all entries for a user                      |
| `idx_entries_entry_date` | entry_date               | Calendar view lookups                             |
| `idx_entries_is_public`  | is_public                | Filter public entries for feed                    |
| `idx_entries_user_date`  | user_id, entry_date DESC | Most common query — user's entries sorted by date |

The composite index `idx_entries_user_date` is especially important.
It handles both the WHERE clause (user_id) AND the ORDER BY (entry_date DESC)
with a single index lookup. More efficient than two separate indexes.

---

## V3 — reactions Table

**File:** `V3__create_reactions_table.sql`

### Columns

| Column       | Type        | Constraints                              | Explanation                                         |
| ------------ | ----------- | ---------------------------------------- | --------------------------------------------------- |
| `id`         | UUID        | PRIMARY KEY                              | Standard.                                           |
| `entry_id`   | UUID        | NOT NULL, FK → diary_entries(id) CASCADE | Which entry was reacted to.                         |
| `reactor_id` | UUID        | NOT NULL, FK → users(id) CASCADE         | Who reacted. NOT NULL prevents anonymous reactions. |
| `emoji`      | VARCHAR(10) | NOT NULL                                 | The reaction: '🤍' '🌸' '💭' '✨' '🥹' '🌿'         |
| `created_at` | TIMESTAMP   | NOT NULL, DEFAULT NOW()                  | No updated_at — reactions are never edited.         |

### The Critical Unique Constraint

```sql
CONSTRAINT unique_reaction UNIQUE (entry_id, reactor_id, emoji)
```

This single constraint enforces the core business rule:
one user can react with the same emoji only once per entry.

```
Allowed:
  user 5 reacts 🤍 to entry 1    ✅
  user 5 reacts 🌸 to entry 1    ✅  (different emoji)
  user 6 reacts 🤍 to entry 1    ✅  (different user)

Rejected:
  user 5 reacts 🤍 to entry 1    ❌  (duplicate — already exists)
```

Why enforce at database level AND application level?

```
Application code → first line of defence
                   catches most cases
                   gives friendly error messages

Database constraint → last line of defence
                      catches what application misses
                      cannot be bypassed by any code path
                      protects against direct database access
                      protects against future code bugs
```

---

## V4 — user_streaks Table

**File:** `V4__create_user_streaks_table.sql`

### Columns

| Column            | Type      | Constraints                              | Explanation                                           |
| ----------------- | --------- | ---------------------------------------- | ----------------------------------------------------- |
| `id`              | UUID      | PRIMARY KEY                              | Standard.                                             |
| `user_id`         | UUID      | NOT NULL, UNIQUE, FK → users(id) CASCADE | One streak record per user. UNIQUE enforces this.     |
| `current_streak`  | INTEGER   | NOT NULL, DEFAULT 0                      | Consecutive days written. Resets to 1 on missed day.  |
| `longest_streak`  | INTEGER   | NOT NULL, DEFAULT 0                      | Personal best. Never decreases.                       |
| `last_entry_date` | DATE      | NULLABLE                                 | NULL for new users. Key field for streak calculation. |
| `updated_at`      | TIMESTAMP | NOT NULL, DEFAULT NOW()                  | When streak was last recalculated.                    |

### Streak Calculation Logic

```
Every time a diary entry is saved → run this logic:

IF last_entry_date IS NULL
   → First entry ever
   → current_streak = 1

IF last_entry_date = TODAY
   → Already wrote today
   → Do nothing

IF last_entry_date = YESTERDAY
   → Consecutive day
   → current_streak = current_streak + 1

IF last_entry_date < YESTERDAY
   → Streak broken
   → current_streak = 1

ALWAYS AFTER ABOVE:
   IF current_streak > longest_streak
   → Update longest_streak to current_streak
```

### Why Resets to 1 Not 0

When a streak breaks and you write today — your new streak starts today.
Today counts as day 1 of the new streak. Not day 0.
Resetting to 0 would mean today's entry does not count which feels unfair.

---

## V5 — audit_logs Table

**File:** `V5__create_audit_logs_table.sql`

### Why Every System Needs Audit Logs

```
Security:   Track failed logins, suspicious activity, brute force attacks
GDPR:       Prove when and how user data was accessed or modified
Debugging:  Trace exactly what happened before a production error
Compliance: Many industries legally require audit trails
Trust:      Users can request a full log of all actions on their account
```

### Columns

| Column        | Type         | Constraints                       | Explanation                                                |
| ------------- | ------------ | --------------------------------- | ---------------------------------------------------------- |
| `id`          | UUID         | PRIMARY KEY                       | Standard.                                                  |
| `user_id`     | UUID         | NULLABLE, FK → users(id) SET NULL | Nullable for pre-auth events. SET NULL on user delete.     |
| `action`      | VARCHAR(100) | NOT NULL                          | SCREAMING_SNAKE_CASE event name.                           |
| `entity_type` | VARCHAR(50)  | NULLABLE                          | Type of affected record: 'user', 'diary_entry', 'reaction' |
| `entity_id`   | UUID         | NULLABLE                          | Which specific record was affected.                        |
| `ip_address`  | VARCHAR(45)  | NULLABLE                          | IPv4 or IPv6 address. 45 chars covers both.                |
| `metadata`    | JSONB        | NULLABLE                          | Flexible extra context. Different shape per event type.    |
| `created_at`  | TIMESTAMP    | NOT NULL, DEFAULT NOW()           | No updated_at — audit logs are never modified.             |

### ON DELETE SET NULL vs CASCADE

```
CASCADE  → delete the audit log when user is deleted
           Problem: lose the security history of a deleted account
           A deleted account could have had suspicious activity
           That history should not disappear with the account

SET NULL → keep the audit log, set user_id to NULL
           The event history is preserved
           We just no longer know which user caused it
           Acceptable trade off for compliance
```

### JSONB vs JSON in PostgreSQL

```
JSON  → stored as plain text
        validated on insert
        must parse entire value on every read
        cannot be indexed efficiently

JSONB → stored in compressed binary format
        validated on insert
        parsed once on insert, stored efficiently
        can be indexed and queried directly
        always prefer JSONB over JSON in PostgreSQL
```

### Audit Log Action Names (Standard Set)

| Action               | When Triggered            |
| -------------------- | ------------------------- |
| `USER_REGISTERED`    | New account created       |
| `USER_LOGIN_SUCCESS` | Successful login          |
| `USER_LOGIN_FAILED`  | Wrong password or email   |
| `USER_LOGOUT`        | User logged out           |
| `ENTRY_CREATED`      | New diary entry saved     |
| `ENTRY_UPDATED`      | Existing entry modified   |
| `ENTRY_DELETED`      | Entry deleted             |
| `ENTRY_MADE_PUBLIC`  | Entry sharing toggled on  |
| `ENTRY_MADE_PRIVATE` | Entry sharing toggled off |
| `REACTION_ADDED`     | Emoji reaction added      |
| `REACTION_REMOVED`   | Emoji reaction removed    |

### The Append Only Rule

```
Audit logs are INSERT ONLY.
Never UPDATE an audit log row.
Never DELETE an audit log row.

They are the permanent historical record of your system.
If someone could delete audit logs they could hide their tracks.
The value of audit logs comes entirely from their immutability.
```

---

## Tables Relationship Summary

```
users
 │
 ├── diary_entries  (user_id → users.id)
 │    │
 │    └── reactions  (entry_id → diary_entries.id)
 │                   (reactor_id → users.id)
 │
 ├── user_streaks  (user_id → users.id)
 │
 └── audit_logs  (user_id → users.id)
```

---

## Current Project Status

| Item                       | Status       |
| -------------------------- | ------------ |
| V1 users table             | ✅ Done      |
| V2 diary_entries table     | ✅ Done      |
| V3 reactions table         | ✅ Done      |
| V4 user_streaks table      | ✅ Done      |
| V5 audit_logs table        | ✅ Done      |
| application.yml configured | ✅ Done      |
| First application run      | ⏳ Next step |
| Tables visible in pgAdmin  | ⏳ Next step |

---

## What Comes Next

**Next Step: Run the Application**
Start the Spring Boot application for the first time.
Flyway will automatically execute all 5 migration files.
All tables will appear in pgAdmin in real time.
This is the first proof that the entire stack works end to end.
