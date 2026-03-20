# ADR-014: Reactions Layer

### Interview-Ready Documentation

**Date:** 2026-03-10
**Status:** Accepted
**Files Created:**

- `com.mydiary.api.entity.Reaction.java`
- `com.mydiary.api.repository.ReactionRepository.java`
- `com.mydiary.api.dto.ReactionRequest.java`
- `com.mydiary.api.dto.ReactionResponse.java`
- `com.mydiary.api.service.ReactionService.java`
- `com.mydiary.api.controller.ReactionController.java`
- `db/migration/V7__fix_reactions_constraint.sql`

---

## What We Built

Users can react to public diary entries with a single emoji.
One reaction per user per entry — reacting again updates the emoji.

```
API Endpoints:
  POST   /api/v1/entries/{entryId}/reactions  → add or update reaction
  DELETE /api/v1/entries/{entryId}/reactions  → remove reaction
  GET    /api/v1/entries/{entryId}/reactions  → get all reactions (public)
```

---

## Part 1: Database Design

### Migration History For Reactions

```
V3 (original):
  Created reactions table with UNIQUE(entry_id, reactor_id, emoji)
  Allowed multiple emoji reactions per user per entry
  Column named: reactor_id

V7 (fix):
  Dropped old constraint
  Added UNIQUE(entry_id, reactor_id) → one reaction per user per entry
  Renamed reactor_id → user_id (consistent with rest of codebase)
  Dropped old index, created new one
```

### Why We Never Edit Existing Migrations

```
Flyway tracks which migrations have run using a checksum.
If you edit a migration that already ran:
  Flyway detects the checksum mismatch
  Application refuses to start
  Error: "Migration checksum mismatch"

Golden rule: migrations are immutable once applied.
Fix mistakes by creating a new migration on top.
This gives you a complete audit trail of every
database change that ever happened, in order.

Interview question: "How do you fix a bad migration?"
Answer: Create a new migration that corrects it.
Never edit the original.
```

### UNIQUE Constraint — Database Level Enforcement

```sql
CONSTRAINT unique_user_entry_reaction UNIQUE (entry_id, reactor_id)
```

```
This enforces business rules at TWO levels:

Level 1 — Application code:
  reactionRepository.findByUserAndEntry(user, entry)
  If exists → update emoji
  If not exists → insert new row

Level 2 — Database constraint:
  Even if application code has a bug
  Even if two requests arrive simultaneously
  Database rejects the second INSERT
  Throws constraint violation exception

Why both levels?
  Application code: better user experience
    We can return a helpful error message
    We can handle the case gracefully

  Database constraint: last line of defence
    Cannot be bypassed by any code path
    Race conditions cannot create duplicates
    If application code is wrong, database catches it

This is called Defence in Depth.
Security and data integrity at multiple layers.
```

### ON DELETE CASCADE

```sql
user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE
entry_id UUID NOT NULL REFERENCES diary_entries(id) ON DELETE CASCADE
```

```
ON DELETE CASCADE means:
  Delete a user → all their reactions deleted automatically
  Delete an entry → all its reactions deleted automatically

Without CASCADE:
  Delete a user → foreign key violation
  Database refuses to delete user while reactions reference them
  You must manually delete reactions first, then delete user
  Easy to forget → orphaned data

With CASCADE:
  Database handles cleanup automatically
  No orphaned rows
  Simpler application code

When NOT to use CASCADE:
  When deletion should be blocked (e.g. delete order that has invoices)
  When you need to archive data before deletion
  When deletion should be explicit and deliberate

For reactions: cascade is correct.
Reactions have no independent value without their parent.
```

---

## Part 2: Reaction Entity

```java
@Entity
@Table(name = "reactions")
public class Reaction {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "entry_id", nullable = false)
    private DiaryEntry entry;

    @Column(name = "emoji", nullable = false, length = 10)
    private String emoji;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
```

### Two @ManyToOne Relationships

```
Reaction → User:
  Many reactions belong to one user.
  reaction.getUser() → loads the user who reacted.
  Stored as user_id foreign key in reactions table.

Reaction → DiaryEntry:
  Many reactions belong to one entry.
  reaction.getEntry() → loads the entry that was reacted to.
  Stored as entry_id foreign key in reactions table.

Both use FetchType.LAZY:
  Loading a reaction does not immediately load
  the full User or DiaryEntry objects.
  Only loaded when accessed.
  Prevents unnecessary database queries.
```

### No updatedAt Field

```
Unlike User and DiaryEntry, Reaction has no updatedAt.

Why?
  Reactions are never "updated" in the traditional sense.
  When a user changes their emoji:
    We UPDATE the emoji column and save.
    Hibernate's @UpdateTimestamp would track this.
    But we do not need to expose this to the client.

  The reaction either exists (with some emoji) or does not.
  The createdAt records when the user first reacted.
  The current emoji is always the latest state.

Simpler model → less data stored → cleaner API response.
```

---

## Part 3: ReactionRepository

```java
Optional<Reaction> findByUserAndEntry(User user, DiaryEntry entry);
List<Reaction> findByEntry(DiaryEntry entry);
boolean existsByUserAndEntry(User user, DiaryEntry entry);
void deleteByUserAndEntry(User user, DiaryEntry entry);
long countByEntry(DiaryEntry entry);
```

### deleteByUserAndEntry — Interview Deep Dive

```java
void deleteByUserAndEntry(User user, DiaryEntry entry);
```

```
Spring Data JPA generates:
  DELETE FROM reactions
  WHERE user_id = ? AND entry_id = ?

Return type is void — no data to return after deletion.

Alternative approach: find then delete
  Optional<Reaction> reaction = findByUserAndEntry(user, entry);
  reaction.ifPresent(r -> reactionRepository.delete(r));

  This requires TWO queries:
  1. SELECT to find the reaction
  2. DELETE to remove it

deleteByUserAndEntry uses ONE query:
  DELETE directly with WHERE clause
  More efficient — no SELECT needed

We use existsByUserAndEntry BEFORE deleteByUserAndEntry:
  First check it exists → throw 404 if not found
  Then delete

  Two queries total but:
  First query gives us the existence check for error handling
  Second query does the deletion
  This is the correct pattern for REST APIs
  (verify then act, give meaningful errors)
```

### countByEntry

```java
long countByEntry(DiaryEntry entry);
```

```
Generated SQL:
  SELECT COUNT(*) FROM reactions WHERE entry_id = ?

Returns long (not int) because:
  A popular public entry could theoretically have
  millions of reactions.
  int max value: 2,147,483,647 (2 billion)
  long max value: 9,223,372,036,854,775,807 (9 quintillion)

  For safety, always use long for counts.
  Practically for our app int would be fine,
  but long is the professional default.

Used to display reaction count on entry cards:
  "47 reactions" shown on the public feed.
```

---

## Part 4: ReactionService — Interview Deep Dive

### @Transactional — What It Does

```java
@Transactional
public ReactionResponse addOrUpdateReaction(...) {
```

```
@Transactional wraps the entire method in a database transaction.

Without @Transactional:
  findByUserAndEntry() → query 1
  reactionRepository.save() → query 2

  If the application crashes between query 1 and query 2:
  Inconsistent state possible.
  Two requests arriving simultaneously could both
  pass the findByUserAndEntry check and both insert.

With @Transactional:
  All database operations in the method run as ONE unit.
  Either ALL succeed → committed to database.
  Or ANY fail → ALL rolled back, database unchanged.

  The UNIQUE constraint still handles race conditions
  at the database level, but @Transactional ensures
  our read-then-write operations are atomic.

When to use @Transactional:
  Methods that perform multiple database operations
  that must all succeed or all fail together.
  Never on read-only methods (use @Transactional(readOnly=true)
  for performance if needed).
```

### Add Or Update Pattern

```java
Optional<Reaction> existing = reactionRepository
        .findByUserAndEntry(user, entry);

Reaction reaction;
if (existing.isPresent()) {
    reaction = existing.get();
    reaction.setEmoji(request.getEmoji());
} else {
    reaction = new Reaction();
    reaction.setUser(user);
    reaction.setEntry(entry);
    reaction.setEmoji(request.getEmoji());
}

Reaction saved = reactionRepository.save(reaction);
```

```
This is the UPSERT pattern (Update or Insert).

If reaction exists:
  Load existing reaction
  Update the emoji field
  save() → Hibernate detects existing ID → UPDATE

If reaction does not exist:
  Create new Reaction object
  save() → Hibernate detects no ID → INSERT

One endpoint handles both cases.
Client does not need to know if it is a create or update.
Just POST with the emoji → server handles the logic.

Why not use two separate endpoints?
  POST /reactions → create
  PUT /reactions  → update

  Client would need to track whether they have reacted.
  More complex frontend logic.
  More API calls to check first then act.

  Single POST endpoint is simpler for both sides.
  This pattern is called idempotent design:
  Calling the same endpoint multiple times with the
  same data produces the same result.
```

### Private Entry Protection

```java
if (!entry.getIsPublic()) {
    throw new RuntimeException("Cannot react to a private entry");
}
```

```
Users should only react to PUBLIC entries.
Private entries are not visible on the explore feed.
A user should never encounter a private entry to react to.

But we check anyway because:
  Direct API calls can bypass the UI.
  A user could POST to any entry UUID they know.
  Defence in depth — check at the service layer.

Future improvement:
  Create a specific exception class:
  EntryNotPublicException → 403 Forbidden
  Currently falls through to RuntimeException → 500
  Add to GlobalExceptionHandler when ready.
```

---

## Part 5: ReactionController

```java
@RestController
@RequestMapping("/api/v1/entries/{entryId}/reactions")
public class ReactionController {
```

### Nested Resource URL Design

```
/api/v1/entries/{entryId}/reactions

This is a nested resource URL.
Reactions belong to entries.
The URL expresses this parent-child relationship.

POST   /api/v1/entries/123/reactions   → react to entry 123
DELETE /api/v1/entries/123/reactions   → remove reaction from entry 123
GET    /api/v1/entries/123/reactions   → get all reactions on entry 123

Alternative flat URL:
  POST   /api/v1/reactions
  Body:  { entryId: 123, emoji: "🤍" }

Nested URL is preferred because:
  URL itself expresses the relationship
  More RESTful — resources are addressable by URL
  Easier to understand at a glance
  Standard pattern in REST API design

Interview question: "When do you use nested URLs?"
  When a resource only exists in the context of its parent.
  Reactions have no meaning without their entry.
  A reaction without an entry cannot exist.
  Therefore: nested URL is correct.
```

### GET Reactions Is Public

```java
// SecurityConfig:
.requestMatchers(HttpMethod.GET,
        "/api/v1/entries/*/reactions").permitAll()
```

```
Anyone can VIEW reactions on public entries.
No login required to see that an entry has 47 reactions.
This encourages engagement and discovery.

POST and DELETE still require authentication:
  Only logged in users can add or remove reactions.
  .anyRequest().authenticated() covers these.

HttpMethod.GET specificity:
  We only permit GET, not all methods.
  .requestMatchers("/api/v1/entries/*/reactions").permitAll()
  would permit ALL methods including POST and DELETE.

  Always specify the HTTP method when using permitAll()
  for security — least privilege principle.

Wildcard * in URL:
  /api/v1/entries/*/reactions
  * matches any single path segment (any UUID)
  Applies to reactions endpoint of ANY entry
```

---

## Complete Request Flows

### Add Reaction Flow

```
POST /api/v1/entries/123/reactions
Authorization: Bearer token
{ "emoji": "🤍" }
        ↓
JwtAuthFilter → valid token → authenticated
        ↓
ReactionController.addOrUpdateReaction(entryId=123, request, userDetails)
        ↓
ReactionService.addOrUpdateReaction(123, request, email)
  findByEmail(email) → loads User
  findById(123) → loads DiaryEntry
  entry.getIsPublic() → false? throw RuntimeException
  findByUserAndEntry(user, entry):
    → exists: update emoji, save → UPDATE SQL
    → not exists: new Reaction(), save → INSERT SQL
  mapToResponse(saved)
        ↓
200 OK:
{
  "id": "uuid",
  "emoji": "🤍",
  "username": "satyam_dev",
  "avatarEmoji": "🌸",
  "createdAt": "2026-03-10T11:30:57"
}
```

### Remove Reaction Flow

```
DELETE /api/v1/entries/123/reactions
Authorization: Bearer token
        ↓
ReactionService.removeReaction(123, email)
  findByEmail(email) → loads User
  findById(123) → loads DiaryEntry
  existsByUserAndEntry(user, entry):
    → false: throw ResourceNotFoundException("Reaction not found") → 404
    → true: continue
  deleteByUserAndEntry(user, entry) → DELETE SQL
        ↓
204 No Content
```

---

## HTTP Status Codes For Reactions

```
POST /reactions (new reaction)      → 200 OK + ReactionResponse
POST /reactions (update reaction)   → 200 OK + ReactionResponse
DELETE /reactions (exists)          → 204 No Content
DELETE /reactions (not found)       → 404 Not Found
GET /reactions                      → 200 OK + List<ReactionResponse>
POST to private entry               → 500 (needs custom exception → 403)
```

---

## Interview Questions Summary

**Q: What is @Transactional and when do you use it?**

```
Wraps a method in a database transaction.
All operations succeed together or all roll back.
Use when a method performs multiple database operations
that must be atomic (all or nothing).
Do not use on simple single-query read methods.
```

**Q: What is the UPSERT pattern?**

```
Update if exists, Insert if not.
Single operation handles both create and update cases.
Client sends the same request regardless of current state.
Server determines whether to INSERT or UPDATE.
Makes APIs simpler and more idempotent.
```

**Q: Why use nested resource URLs?**

```
Expresses parent-child relationships in the URL itself.
Resources that only exist in context of a parent
should be nested under that parent in the URL.
/entries/{id}/reactions is more RESTful than
/reactions?entryId={id}
```

**Q: What is Defence in Depth?**

```
Enforcing the same rule at multiple layers.
For reactions:
  Layer 1: Application checks with existsByUserAndEntry
  Layer 2: Database UNIQUE constraint rejects duplicates

If application code has a bug, database catches it.
Security and data integrity should never rely
on a single layer of protection.
```

**Q: When should DELETE return 404 vs succeed silently?**

```
Two valid approaches:

Strict (our approach):
  Delete non-existent resource → 404 Not Found
  Client knows exactly what happened
  Easier to debug

Idempotent approach:
  Delete non-existent resource → 204 No Content
  "The resource does not exist" = goal achieved
  DELETE is idempotent either way

For diary reactions: strict is better.
User explicitly chose to remove a reaction.
If it was not there, something unexpected happened.
404 tells them their assumption was wrong.
```

---

## Current Project Status

| Item                                       | Status                                 |
| ------------------------------------------ | -------------------------------------- |
| Database + Flyway (V1-V7)                  | ✅ Done                                |
| User entity + repository                   | ✅ Done                                |
| JWT Security                               | ✅ Done                                |
| Auth layer                                 | ✅ Done                                |
| Custom Exceptions + GlobalExceptionHandler | ✅ Done                                |
| DiaryEntry layer                           | ✅ Done                                |
| Reactions layer                            | ✅ Done                                |
| Unit Tests                                 | ⏳ Pending (Spring Boot version issue) |
| Streak Tracking                            | ⏳ Next                                |
| Frontend React                             | ⏳ Planned                             |
