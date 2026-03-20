# ADR-015: Streak Tracking

### Interview-Ready Documentation

**Date:** 2026-03-20
**Status:** Accepted
**Files Created:**

- `db/migration/V8__create_user_streaks_table.sql`
- `com.mydiary.api.entity.UserStreak.java`
- `com.mydiary.api.repository.UserStreakRepository.java`
- `com.mydiary.api.dto.StreakResponse.java`
- `com.mydiary.api.service.StreakService.java`
- `com.mydiary.api.controller.StreakController.java`
- `com.mydiary.api.service.DiaryEntryService.java` (updated)

---

## What We Built

Every time a user creates a diary entry, their writing
streak is automatically updated. One streak record per user
tracks their current streak, longest streak, and last entry date.

```
API Endpoint:
  GET /api/v1/streaks → get my current streak info

Automatic:
  POST /api/v1/entries → triggers streak update internally
```

---

## Part 1: Database Design

### V8 Migration

```sql
CREATE TABLE user_streaks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    current_streak INTEGER NOT NULL DEFAULT 0,
    longest_streak INTEGER NOT NULL DEFAULT 0,
    last_entry_date DATE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);
```

### Design Decision — One Row Per User

```
Option A — One row per user (our choice):
  user_id | current_streak | longest_streak | last_entry_date
  uuid-1  | 7              | 14             | 2026-03-20

  Simple. One UPDATE per entry creation.
  O(1) read — one row to fetch.

Option B — One row per streak event:
  user_id | date       | streak_count
  uuid-1  | 2026-03-20 | 7
  uuid-1  | 2026-03-19 | 6
  uuid-1  | 2026-03-18 | 5

  More historical data preserved.
  Complex queries to calculate current streak.
  Much larger table over time.

For our use case: Option A is correct.
We only need current and longest streak.
No need for full streak history.
Simpler is better.
```

### Bug We Encountered — UNION vs UNIQUE

```
Written in migration:
  user_id UUID NOT NULL UNION REFERENCES users(id)

Should be:
  user_id UUID NOT NULL UNIQUE REFERENCES users(id)

What happened:
  Flyway ran V8, SQL failed at UNION keyword
  PostgreSQL partially executed → created the table
  before hitting the error

  Flyway marked V8 as failed in flyway_schema_history
  Next restart: Flyway tried V8 again
  Table already existed → "relation already exists" error

How we fixed it:
  Manually dropped the partially created table
  Deleted the failed record from flyway_schema_history
  Fixed the typo in V8
  Restarted → Flyway ran V8 cleanly

Lesson:
  Always review migration SQL carefully before running.
  Typos in migrations cause cascading errors.
  Fix: drop partial table + clean flyway history + fix SQL.
```

---

## Part 2: UserStreak Entity

```java
@OneToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "user_id", nullable = false, unique = true)
private User user;
```

### @OneToOne vs @ManyToOne

```
@ManyToOne: many diary entries → one user
  Many entities relate to one parent
  diary_entries has user_id foreign key
  Multiple entries can have same user_id

@OneToOne: one streak record → one user
  Exactly one entity relates to one parent
  user_streaks has user_id foreign key
  UNIQUE constraint ensures only one streak per user
  Cannot have two streak records for same user

When to use @OneToOne:
  When a child entity has a strict 1:1 relationship
  with its parent.
  Examples:
    User ↔ UserProfile (one profile per user)
    User ↔ UserStreak (one streak record per user)
    Order ↔ Invoice (one invoice per order)
```

---

## Part 3: Streak Logic — Interview Deep Dive

```java
@Transactional
public void updateStreak(User user, LocalDate entryDate) {

    UserStreak streak = userStreakRepository
            .findByUser(user)
            .orElseGet(() -> createNewStreak(user));

    LocalDate lastDate = streak.getLastEntryDate();

    if (lastDate == null) {
        streak.setCurrentStreak(1);

    } else if (lastDate.equals(entryDate)) {
        return;

    } else if (lastDate.equals(entryDate.minusDays(1))) {
        streak.setCurrentStreak(streak.getCurrentStreak() + 1);

    } else {
        streak.setCurrentStreak(1);
    }

    if (streak.getCurrentStreak() > streak.getLongestStreak()) {
        streak.setLongestStreak(streak.getCurrentStreak());
    }

    streak.setLastEntryDate(entryDate);
    userStreakRepository.save(streak);
}
```

### Four Cases Explained

```
Case 1: lastDate == null
  User has never written before.
  This is their very first entry.
  Start streak at 1.

Case 2: lastDate == entryDate
  User already wrote an entry for this date.
  DiaryEntryService already blocks duplicate dates.
  But streak should not double-count.
  Return early — no streak update needed.

Case 3: lastDate == entryDate.minusDays(1)
  User wrote yesterday AND is writing today.
  Consecutive days → increment streak.
  entryDate.minusDays(1) = yesterday's date.
  If last entry was yesterday → streak continues.

Case 4: anything else
  Gap in writing.
  lastDate is more than 1 day before entryDate.
  Streak broken → reset to 1.
  New streak starts from this entry.
```

### Why Streaks Only Go Forward

```
Test we ran in Postman:
  Created March 20 entry first → streak = 1
  Created March 19 entry after → streak still 1

This is CORRECT behaviour, not a bug.

Explanation:
  After March 20 entry: lastEntryDate = March 20

  March 19 entry arrives:
    entryDate = March 19
    entryDate.minusDays(1) = March 18
    lastDate(March 20) == March 18? No
    → reset to 1

A streak represents consecutive daily writing
going FORWARD in time. You cannot retroactively
build a streak by writing about past dates.

Real world analogy:
  Running streak app: you ran today and yesterday.
  Streak = 2. You cannot run "for yesterday" today
  and claim a streak of 2 for yesterday.
  The streak is about the ACT of writing each day,
  not the date the entry is about.

Interview insight:
  This is an intentional design decision, not a bug.
  The business rule is: write every day to maintain streak.
  Past entries do not count toward streak continuity.
```

### orElseGet vs orElseThrow

```java
UserStreak streak = userStreakRepository
        .findByUser(user)
        .orElseGet(() -> createNewStreak(user));
```

```
orElseThrow():
  If Optional is empty → throw exception
  Used when absence is an error condition
  Example: findByEmail → user must exist

orElseGet(() -> createNewStreak(user)):
  If Optional is empty → call the supplier function
  Used when absence is a valid state to handle
  Example: no streak record → create one automatically

  orElseGet takes a Supplier (lazy evaluation):
  The createNewStreak() is only called if needed.

  orElse(createNewStreak(user)) would be WRONG:
  orElse evaluates eagerly → createNewStreak() called
  even if streak already exists → unnecessary database write.

  Always use orElseGet with method calls.
  Use orElse only with simple values like orElse(0).
```

---

## Part 4: Integration With DiaryEntryService

```java
// In createEntry():
DiaryEntry saved = diaryEntryRepository.save(entry);
streakService.updateStreak(user, request.getEntryDate());
return mapToResponse(saved);
```

### Why updateStreak Is Called After Save

```
Order matters:
  1. Save the diary entry → database INSERT
  2. Update the streak → database UPDATE

If streak update fails:
  Entry is already saved ✅
  Streak not updated ❌

  This is acceptable for our use case.
  Streak is a feature enhancement, not core data.
  A failed streak update should not roll back the entry.

If we wanted atomic behaviour (both succeed or both fail):
  Move both operations into one @Transactional method.
  Both wrapped in same transaction.
  One fails → both roll back.

  Our current approach:
  DiaryEntryService.createEntry() is not @Transactional.
  StreakService.updateStreak() is @Transactional.
  They run in separate transactions.

Future improvement:
  Make createEntry() @Transactional
  Both save and streak update in same transaction.
```

### Dependency Injection Chain

```
DiaryEntryController
  → DiaryEntryService (depends on StreakService)
    → StreakService (depends on UserStreakRepository)
      → UserStreakRepository

Spring creates beans in dependency order:
  UserStreakRepository (no dependencies)
  StreakService (needs UserStreakRepository)
  DiaryEntryService (needs StreakService + others)
  DiaryEntryController (needs DiaryEntryService)

Constructor injection used throughout:
  Dependencies declared as final fields
  Constructor accepts all dependencies
  Spring injects them at startup
  Immutable after construction
  Easier to test (can pass mock objects)
```

---

## Part 5: StreakResponse — streakActiveToday Field

```java
boolean activeToday = streak.getLastEntryDate() != null
        && streak.getLastEntryDate().equals(LocalDate.now());

return new StreakResponse(
        streak.getCurrentStreak(),
        streak.getLongestStreak(),
        streak.getLastEntryDate(),
        activeToday
);
```

```
streakActiveToday = true means:
  User has already written an entry today.
  Their streak is safe for today.

streakActiveToday = false means:
  User has not written today yet.
  If they do not write today, streak resets tomorrow.

Why expose this to the frontend?
  UI can show encouraging message:
  "✅ Streak active — you wrote today!"
  "⚠️ Write today to keep your 7-day streak!"

  Frontend does not need to calculate this.
  Backend provides it as computed field.
  Single source of truth.

LocalDate.now():
  Returns today's date in the server's timezone.
  For production: should use user's timezone.
  For our app: server timezone is acceptable.
```

---

## Complete Request Flow

### Entry Creation With Streak Update

```
POST /api/v1/entries
{ body, entryDate: "2026-03-20", ... }
        ↓
DiaryEntryService.createEntry(request, email)
  findByEmail → User
  existsByUserAndEntryDate → check no duplicate
  new DiaryEntry() → set all fields
  countWords(body) → wordCount
  diaryEntryRepository.save(entry) → INSERT
        ↓
streakService.updateStreak(user, 2026-03-20)
  findByUser → Optional<UserStreak>
    empty → createNewStreak(user) → INSERT
    present → use existing streak

  lastDate = null OR lastDate = 2026-03-19?
    → increment OR reset

  currentStreak > longestStreak?
    → update longestStreak

  setLastEntryDate(2026-03-20)
  userStreakRepository.save(streak) → UPDATE
        ↓
return mapToResponse(saved)
201 Created + EntryResponse
```

---

## Postman Test Results

```
GET /api/v1/streaks (no entries):
  currentStreak: 0, longestStreak: 0,
  lastEntryDate: null, streakActiveToday: false ✅

POST /api/v1/entries (March 19):
  Creates entry, streak updates to 1 ✅

POST /api/v1/entries (March 20):
  Consecutive day, streak updates to 2 ✅

GET /api/v1/streaks:
  currentStreak: 2, longestStreak: 2,
  lastEntryDate: "2026-03-20",
  streakActiveToday: true ✅
```

---

## Interview Questions Summary

**Q: How does your streak tracking work?**

```
One row per user in user_streaks table.
Every time a diary entry is created:
  Load or create streak record for the user.
  Compare lastEntryDate with new entryDate.
  Yesterday → increment streak.
  Same day → skip (no double counting).
  Any gap → reset to 1.
  Update longestStreak if current exceeds it.
  Save updated record.
```

**Q: Why don't past entries affect the streak?**

```
A streak represents consecutive daily writing behaviour.
The act of writing must happen on each calendar day.
Writing about a past date retroactively would allow
users to artificially inflate streaks.
Business rule: streaks track when you wrote, not
what date you wrote about.
```

**Q: What is the difference between orElse and orElseGet?**

```
orElse(value):
  Evaluates the value eagerly — always computed.
  Use for simple values: orElse(0), orElse("default").

orElseGet(() -> supplier):
  Evaluates lazily — only called if Optional is empty.
  Use for method calls: orElseGet(() -> createNewStreak(user)).

  Using orElse(createNewStreak(user)) would call
  createNewStreak() even when a streak already exists.
  Unnecessary database write every time.
  orElseGet prevents this.
```

**Q: How would you handle timezone issues with streaks?**

```
Current implementation uses LocalDate.now() on the server.
If server is in UTC and user is in UTC+5:30 (India):
  Server midnight = 5:30 AM for user.
  User writing at 1 AM India time = yesterday for server.
  Streak could break unfairly.

Production fix:
  Store user's timezone in the users table.
  Pass timezone to streak calculation.
  Use ZonedDateTime.now(userTimezone).toLocalDate()
  instead of LocalDate.now().

  For our app: acceptable for now.
  Document as known limitation.
  Fix before production launch.
```

---

## Current Project Status

| Item                                       | Status     |
| ------------------------------------------ | ---------- |
| Database + Flyway (V1-V8)                  | ✅ Done    |
| User entity + repository                   | ✅ Done    |
| JWT Security                               | ✅ Done    |
| Auth layer                                 | ✅ Done    |
| Custom Exceptions + GlobalExceptionHandler | ✅ Done    |
| DiaryEntry layer                           | ✅ Done    |
| Reactions layer                            | ✅ Done    |
| Streak Tracking                            | ✅ Done    |
| Unit Tests                                 | ⏳ Pending |
| Frontend React                             | 🚀 Next    |
