# ADR-002: Database Schema Design

**Date:** 2026-03-01
**Status:** Accepted
**Role:** Solution Architect + Database Designer
**Project Root:** D:\my-diary

---

## Why We Design the Database First

Changing a database schema after real data exists is one of the most
painful operations in software engineering. You need migration scripts,
risk data loss, and coordinate downtime. Getting it right on paper first
saves weeks of pain later. This document must be reviewed and agreed upon
**before any Java code is written**.

---

## Tables Overview

| Table           | Purpose                                      |
| --------------- | -------------------------------------------- |
| `users`         | Everyone who creates an account              |
| `diary_entries` | Every journal entry ever written             |
| `reactions`     | Emoji reactions on public entries            |
| `user_streaks`  | Tracks each user's writing streak            |
| `audit_logs`    | Records every important action in the system |

---

## Table 1: `users`

| Column          | Type         | Constraints      | Why                                                                                                              |
| --------------- | ------------ | ---------------- | ---------------------------------------------------------------------------------------------------------------- |
| `id`            | UUID         | PRIMARY KEY      | UUID not integer — integer IDs expose business data (ID=4 means 3 users exist before you). UUID reveals nothing. |
| `email`         | VARCHAR(255) | UNIQUE, NOT NULL | UNIQUE prevents two accounts sharing an email. NOT NULL makes it mandatory.                                      |
| `password_hash` | VARCHAR(255) | NOT NULL         | We NEVER store plain passwords. We store a bcrypt hash. Even if the database leaks, passwords are unreadable.    |
| `username`      | VARCHAR(50)  | UNIQUE, NOT NULL | Public display name shown on the Explore feed.                                                                   |
| `avatar_emoji`  | VARCHAR(10)  | DEFAULT '🌸'     | Simple emoji avatar. No image upload complexity in Phase 1.                                                      |
| `is_active`     | BOOLEAN      | DEFAULT true     | Soft deactivation. We never hard-delete users — deleted rows break foreign keys and lose audit history.          |
| `created_at`    | TIMESTAMP    | DEFAULT NOW()    | Every table gets this. Non-negotiable in enterprise systems.                                                     |
| `updated_at`    | TIMESTAMP    | DEFAULT NOW()    | Tells us when the record last changed. Critical for debugging.                                                   |

---

## Table 2: `diary_entries`

> The heart of the application. Every journal entry ever written lives here.

| Column       | Type         | Constraints                   | Why                                                                                                                                                            |
| ------------ | ------------ | ----------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `id`         | UUID         | PRIMARY KEY                   | Same UUID reasoning as users table.                                                                                                                            |
| `user_id`    | UUID         | FK → users.id, CASCADE DELETE | Links every entry to its owner. CASCADE DELETE means if user is deleted, their entries go too.                                                                 |
| `title`      | VARCHAR(255) | NULLABLE                      | Optional. User might write body text with no title.                                                                                                            |
| `body`       | TEXT         | NOT NULL                      | TEXT = unlimited length. VARCHAR has a cap. Diaries can be long.                                                                                               |
| `entry_date` | DATE         | NOT NULL                      | The date the entry is **about** — not when it was created. Someone can write about Feb 14th on Feb 16th. These are different columns for a reason.             |
| `mood`       | VARCHAR(50)  | NULLABLE                      | Mood label e.g. "Happy", "Calm".                                                                                                                               |
| `mood_emoji` | VARCHAR(10)  | NULLABLE                      | Stores "☀️" separately so frontend can display without parsing the label.                                                                                      |
| `is_public`  | BOOLEAN      | DEFAULT false                 | **Privacy first.** Everything is private unless the user explicitly shares. DEFAULT false is the safe default — never DEFAULT true for privacy-sensitive data. |
| `photo_url`  | VARCHAR(500) | NULLABLE                      | URL to uploaded photo in cloud storage. Null until Phase 2 (file uploads).                                                                                     |
| `word_count` | INTEGER      | DEFAULT 0                     | Calculated and stored on save. Useful for streak stats without recounting text every time.                                                                     |
| `ai_nudged`  | BOOLEAN      | DEFAULT false                 | Did the AI suggest sharing this entry? Tracked to avoid nudging the same entry twice.                                                                          |
| `created_at` | TIMESTAMP    | DEFAULT NOW()                 | When the record was inserted into the database.                                                                                                                |
| `updated_at` | TIMESTAMP    | DEFAULT NOW()                 | When the record was last modified.                                                                                                                             |

---

## Table 3: `reactions`

> Stores every emoji reaction on every public entry.

| Column       | Type        | Constraints                           | Why                                                                            |
| ------------ | ----------- | ------------------------------------- | ------------------------------------------------------------------------------ |
| `id`         | UUID        | PRIMARY KEY                           | Standard.                                                                      |
| `entry_id`   | UUID        | FK → diary_entries.id, CASCADE DELETE | Which entry was reacted to.                                                    |
| `reactor_id` | UUID        | FK → users.id                         | Who reacted. Anonymous reactions not allowed — prevents bots inflating counts. |
| `emoji`      | VARCHAR(10) | NOT NULL                              | The actual reaction emoji: "🤍" "🌸" "💭" etc.                                 |
| `created_at` | TIMESTAMP   | DEFAULT NOW()                         | When the reaction was added.                                                   |

### Critical Constraint on `reactions`

```sql
UNIQUE(entry_id, reactor_id, emoji)
```

> **Why this matters:** One person can only react with the same emoji once per entry.
> This constraint lives at the **database level**, not just in application code.
> Application code can have bugs. Database constraints are your last line of defence.
> Always enforce business rules at both levels.

---

## Table 4: `user_streaks`

> Tracks each user's daily writing streak.

| Column            | Type      | Constraints          | Why                                                                                             |
| ----------------- | --------- | -------------------- | ----------------------------------------------------------------------------------------------- |
| `id`              | UUID      | PRIMARY KEY          | Standard.                                                                                       |
| `user_id`         | UUID      | UNIQUE FK → users.id | One streak record per user. UNIQUE enforces this at DB level.                                   |
| `current_streak`  | INTEGER   | DEFAULT 0            | How many consecutive days they've written.                                                      |
| `longest_streak`  | INTEGER   | DEFAULT 0            | Their personal best — never decreases.                                                          |
| `last_entry_date` | DATE      | NULLABLE             | Checked every time a new entry is saved. If yesterday → increment. If 2+ days ago → reset to 1. |
| `updated_at`      | TIMESTAMP | DEFAULT NOW()        | When streak was last recalculated.                                                              |

### Streak Calculation Logic (Plain English)

```
When a new diary entry is saved:
  IF last_entry_date = today          → do nothing (already counted)
  IF last_entry_date = yesterday      → current_streak + 1
  IF last_entry_date = 2+ days ago    → reset current_streak to 1
  IF last_entry_date = null           → set current_streak to 1

  Always: IF current_streak > longest_streak → update longest_streak
```

---

## Table 5: `audit_logs`

> Every enterprise system needs a full audit trail.
> GDPR requires it. Security teams demand it. Debugging production issues depends on it.

| Column        | Type         | Constraints            | Why                                                                              |
| ------------- | ------------ | ---------------------- | -------------------------------------------------------------------------------- |
| `id`          | UUID         | PRIMARY KEY            | Standard.                                                                        |
| `user_id`     | UUID         | NULLABLE FK → users.id | Nullable because some events happen before login (e.g. failed login attempt).    |
| `action`      | VARCHAR(100) | NOT NULL               | e.g. `ENTRY_CREATED`, `ENTRY_MADE_PUBLIC`, `USER_LOGIN_FAILED`, `REACTION_ADDED` |
| `entity_type` | VARCHAR(50)  | NULLABLE               | e.g. `diary_entry`, `user`, `reaction`                                           |
| `entity_id`   | UUID         | NULLABLE               | Which specific record was affected.                                              |
| `ip_address`  | VARCHAR(45)  | NULLABLE               | IPv4 and IPv6 both fit in 45 characters.                                         |
| `created_at`  | TIMESTAMP    | DEFAULT NOW()          | Audit logs are INSERT ONLY. We never update or delete them.                      |

> **Rule:** Audit logs are **append-only**. No UPDATE. No DELETE. Ever.
> They are the permanent historical record of everything that happened in your system.

---

## Entity Relationship Diagram

```
users
 ├── diary_entries (one user → many entries)
 │    └── reactions (one entry → many reactions)
 ├── user_streaks (one user → one streak record)
 └── audit_logs (one user → many log entries)
```

---

## Key Design Principles Applied

| Principle                      | How It's Applied Here                                  |
| ------------------------------ | ------------------------------------------------------ |
| **Privacy by Default**         | `is_public` defaults to `false` on all entries         |
| **Never Delete Users**         | `is_active` flag instead of hard delete                |
| **UUID over Integer IDs**      | No business data leaked through predictable IDs        |
| **Database-level Constraints** | UNIQUE, NOT NULL, FK enforced at DB not just app layer |
| **Audit Everything**           | `audit_logs` table captures all meaningful actions     |
| **Timestamps Everywhere**      | `created_at` + `updated_at` on every table             |
| **Append-only Audit Logs**     | Historical record is never modified                    |

---

## What Comes Next

Once this schema is reviewed and approved, the next step is:

**ADR-003: API Contract Design**
Define every REST endpoint, request body, and response shape
before any Java class is created.
