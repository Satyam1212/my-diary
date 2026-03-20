# ADR-013: Diary Entries Layer

### Interview-Ready Documentation

**Date:** 2026-03-08
**Status:** Accepted
**Files Created:**

- `com.mydiary.api.entity.DiaryEntry.java`
- `com.mydiary.api.repository.DiaryEntryRepository.java`
- `com.mydiary.api.dto.CreateEntryRequest.java`
- `com.mydiary.api.dto.UpdateEntryRequest.java`
- `com.mydiary.api.dto.EntryResponse.java`
- `com.mydiary.api.service.DiaryEntryService.java`
- `com.mydiary.api.controller.DiaryEntryController.java`
- `com.mydiary.api.exception.ResourceNotFoundException.java`

---

## What We Built — The Core Feature

The diary entries layer is the heart of the application.
Every other feature (reactions, streaks, public feed) builds on top of this.

```
API Endpoints Created:
  POST   /api/v1/entries          → create a new diary entry
  GET    /api/v1/entries          → get all my entries
  GET    /api/v1/entries/{id}     → get one specific entry
  PUT    /api/v1/entries/{id}     → update an entry
  DELETE /api/v1/entries/{id}     → delete an entry
  GET    /api/v1/entries/public   → explore feed (no auth needed)
```

---

## Part 1: DiaryEntry Entity

### Complete File

```java
@Entity
@Table(name = "diary_entries")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DiaryEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "title", length = 255)
    private String title;

    @Column(name = "body", nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(name = "mood", length = 50)
    private String mood;

    @Column(name = "mood_emoji", length = 10)
    private String moodEmoji;

    @Column(name = "is_public", nullable = false)
    private Boolean isPublic = false;

    @Column(name = "word_count")
    private Integer wordCount;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
```

---

### @ManyToOne — Interview Deep Dive

```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "user_id", nullable = false)
private User user;
```

**Interview question: What are the JPA relationship annotations and when do you use each?**

```
@OneToOne:
  One entity relates to exactly one other entity.
  Example: User ↔ UserProfile (one user, one profile)
  Foreign key on either side.

@OneToMany:
  One entity relates to many others.
  Example: User → List<DiaryEntry> (one user, many entries)
  Foreign key on the "many" side.
  Mapped with @OneToMany on User side.

@ManyToOne:
  Many entities relate to one other entity.
  Example: DiaryEntry → User (many entries, one user)
  Foreign key stored in diary_entries table (user_id column)
  This is our case ✅

@ManyToMany:
  Many entities relate to many others.
  Example: User ↔ Tag (user has many tags, tag has many users)
  Requires a join table in the database.
  Most complex relationship type.
```

**Interview question: What is FetchType.LAZY vs FetchType.EAGER? Which should you use?**

```
FetchType.EAGER:
  When you load a DiaryEntry, Hibernate IMMEDIATELY
  also loads the full User object.

  SQL generated:
    SELECT d.*, u.*
    FROM diary_entries d
    JOIN users u ON d.user_id = u.id
    WHERE d.id = ?

  Problem — The N+1 query problem:
    Load 100 diary entries for the explore feed.
    Each entry eagerly loads its User.
    Result: 1 query for entries + 100 queries for users = 101 queries.
    With 1000 entries: 1001 queries.
    Application becomes extremely slow.

FetchType.LAZY (our choice ✅):
  When you load a DiaryEntry, User is NOT loaded.
  A proxy object is created instead.
  User data only loaded when entry.getUser() is called.

  SQL generated:
    First: SELECT * FROM diary_entries WHERE id = ?
    Only if getUser() called:
           SELECT * FROM users WHERE id = ?

  Benefit:
    Load 100 entries for a list view → 1 query total.
    Only access user data when mapping to response.
    Efficient and predictable.

Default values:
  @ManyToOne  → EAGER by default (override to LAZY always)
  @OneToMany  → LAZY by default (keep as LAZY)
  @ManyToMany → LAZY by default (keep as LAZY)

Rule: Always use FetchType.LAZY for @ManyToOne.
Override to EAGER only when you always need the related entity.
```

**Interview question: What is the N+1 query problem?**

```
Scenario: fetch 100 diary entries to display on screen.

Without LAZY loading:
  Query 1: SELECT * FROM diary_entries LIMIT 100
  Query 2: SELECT * FROM users WHERE id = ? (for entry 1)
  Query 3: SELECT * FROM users WHERE id = ? (for entry 2)
  ...
  Query 101: SELECT * FROM users WHERE id = ? (for entry 100)
  Total: 101 queries = N+1 problem (N entries + 1 initial query)

With LAZY loading + JOIN FETCH:
  Query 1: SELECT d.*, u.*
           FROM diary_entries d
           JOIN users u ON d.user_id = u.id
           LIMIT 100
  Total: 1 query

N+1 is one of the most common performance problems in JPA applications.
Interviewers ask about this frequently.
Always mention LAZY loading and JOIN FETCH as solutions.
```

**`@JoinColumn(name = "user_id")`**

```
Tells JPA which column in diary_entries stores the foreign key.

Without @JoinColumn:
  JPA guesses: looks for "user_id" by convention
  Works if you follow naming conventions exactly

With @JoinColumn:
  Explicit and unambiguous
  JPA knows exactly which column

When you call: entry.setUser(user)
JPA stores: user.getId() → into user_id column
When you call: entry.getUser()
JPA loads: SELECT * FROM users WHERE id = user_id value
```

---

### columnDefinition = "TEXT" — Why

```java
@Column(name = "body", nullable = false, columnDefinition = "TEXT")
private String body;
```

```
@Column(length = 255) → VARCHAR(255) → max 255 characters
columnDefinition = "TEXT" → TEXT type → unlimited length

Diary entries can be thousands of words.
A single journal entry might be 5000+ characters.
VARCHAR(255) would truncate it at 255 characters.
TEXT type has no practical length limit in PostgreSQL.

Cannot combine: length = X with columnDefinition = "TEXT"
  If you write: @Column(columnDefinition = "TEXT", length = 5000)
  The length attribute is ignored when columnDefinition is set.
  columnDefinition overrides everything.
```

---

### LocalDate vs LocalDateTime — Interview Question

```java
@Column(name = "entry_date", nullable = false)
private LocalDate entryDate;
```

```
Interview question: Why LocalDate for entryDate but LocalDateTime for createdAt?

entryDate = the date the entry is ABOUT:
  User writes on March 10 about their experience on March 8.
  entryDate = 2026-03-08 (the meaningful date)
  No time component needed — just the day.
  LocalDate → maps to DATE in PostgreSQL.

createdAt = when the entry was ACTUALLY WRITTEN:
  The exact timestamp of record creation.
  createdAt = 2026-03-10T14:32:11
  Needs full date and time.
  LocalDateTime → maps to TIMESTAMP in PostgreSQL.

This distinction is intentional and important:
  The diary is organised by the date entries are ABOUT.
  Not by when they were written.
  User might write about yesterday at 2am.
  entryDate = yesterday, createdAt = 2am today.
```

---

## Part 2: DiaryEntryRepository — Interview Deep Dive

### Complete File

```java
@Repository
public interface DiaryEntryRepository extends JpaRepository<DiaryEntry, UUID> {

    List<DiaryEntry> findByUserOrderByEntryDateDesc(User user);
    Optional<DiaryEntry> findByIdAndUser(UUID id, User user);
    boolean existsByUserAndEntryDate(User user, LocalDate entryDate);
    List<DiaryEntry> findByIsPublicTrueOrderByEntryDateDesc();
}
```

### Security Pattern — findByIdAndUser

```java
Optional<DiaryEntry> findByIdAndUser(UUID id, User user);
```

```
Generated SQL:
  SELECT * FROM diary_entries
  WHERE id = ? AND user_id = ?

Why AND user is critical for security:

Without user check:
  findById(id) → returns entry regardless of owner

  Attack scenario:
    User A logs in → gets token
    User A knows User B's entry UUID (guessed or from public feed)
    GET /api/v1/entries/User-B-UUID
    Headers: Authorization: Bearer User-A-token

    JwtAuthFilter: valid token → User A authenticated ✅
    Service: findById(id) → finds User B's entry ✅
    Returns User B's private diary entry to User A ❌ SECURITY BREACH

With user check:
  findByIdAndUser(id, userA) → WHERE id = ? AND user_id = userA.id
  User B's entry has user_id = userB.id
  userA.id ≠ userB.id → no rows returned → Optional.empty()
  Service throws ResourceNotFoundException → 404
  User A cannot access User B's entries ✅

This pattern is called Ownership Validation.
Applied to every read, update, and delete operation.
One of the most important security patterns in REST APIs.
```

### findByIsPublicTrueOrderByEntryDateDesc

```java
List<DiaryEntry> findByIsPublicTrueOrderByEntryDateDesc();
```

```
Generated SQL:
  SELECT * FROM diary_entries
  WHERE is_public = true
  ORDER BY entry_date DESC

Method name breakdown:
  findBy          → SELECT
  IsPublic        → WHERE is_public = ?
  True            → = true (no parameter needed, hardcoded)
  OrderBy         → ORDER BY
  EntryDate       → entry_date column
  Desc            → DESC (newest first)

"True" in the method name is a special Spring Data keyword.
It sets the value to literal true without a method parameter.
Equivalent: findByIsPublic(boolean isPublic) with isPublic=true
But more readable and requires no parameter.
```

---

## Part 3: DTOs — Design Decisions

### Why Three Separate DTOs

```
CreateEntryRequest → what client sends to CREATE
  Has validation (@NotBlank, @NotNull)
  Has required fields (body, entryDate)
  Has optional fields (title, mood, moodEmoji, isPublic)

UpdateEntryRequest → what client sends to UPDATE
  No validation annotations
  All fields optional (null = do not change)
  This is the PATCH pattern

EntryResponse → what server sends BACK
  Has author info (username, avatarEmoji)
  Has computed fields (wordCount)
  Does NOT have user's sensitive data
  Same shape for both create and update responses
```

### Interview Question: What is the difference between PUT and PATCH?

```
PUT (full replacement):
  Client must send ALL fields.
  Missing fields are set to null/default.
  Replaces the entire resource.

  PUT /api/v1/entries/123
  { "body": "updated body" }
  → title becomes null (not sent)
  → mood becomes null (not sent)
  → Only body is preserved

PATCH (partial update):
  Client sends only fields they want to change.
  Missing fields are left unchanged.
  Updates only what was sent.

  PATCH /api/v1/entries/123
  { "body": "updated body" }
  → title unchanged ✅
  → mood unchanged ✅
  → Only body is updated

Our implementation uses PUT endpoint but PATCH behaviour:
  @PutMapping("/{id}") → endpoint says PUT
  null check pattern → behaviour is PATCH

  if (request.getBody() != null) entry.setBody(request.getBody());

  Future improvement: change to @PatchMapping for semantic correctness.
  Current approach works correctly for our use case.
```

---

## Part 4: DiaryEntryService — Interview Deep Dive

### mapToResponse() — Why This Pattern Exists

```java
private EntryResponse mapToResponse(DiaryEntry entry) {
    return new EntryResponse(
            entry.getId(),
            entry.getTitle(),
            entry.getBody(),
            entry.getEntryDate(),
            entry.getMood(),
            entry.getMoodEmoji(),
            entry.getIsPublic(),
            entry.getWordCount(),
            entry.getUser().getUsername(),
            entry.getUser().getAvatarEmoji(),
            entry.getCreatedAt(),
            entry.getUpdatedAt()
    );
}
```

**Interview question: What design principle does mapToResponse() follow?**

```
DRY — Don't Repeat Yourself.

Without mapToResponse():
  createEntry() → 12 lines of mapping code
  getMyEntries() → 12 lines of mapping code (inside stream)
  getEntryById() → 12 lines of mapping code
  updateEntry() → 12 lines of mapping code
  Total: 48 lines of identical mapping code

With mapToResponse():
  createEntry() → this::mapToResponse
  getMyEntries() → .map(this::mapToResponse)
  getEntryById() → mapToResponse(entry)
  updateEntry() → mapToResponse(updated)
  Mapping logic: 12 lines in ONE place

If EntryResponse adds a new field:
  Without mapToResponse: update mapping in 4 places
                          miss one → inconsistent responses
  With mapToResponse: update in 1 place → all methods updated

In large applications this pattern uses a dedicated
mapper library like MapStruct which generates
mapping code automatically from annotations.
For our scale, a private method is sufficient.
```

### Stream API Usage — Interview Deep Dive

```java
return diaryEntryRepository
        .findByUserOrderByEntryDateDesc(user)
        .stream()
        .map(this::mapToResponse)
        .collect(Collectors.toList());
```

**Interview question: Explain this stream pipeline.**

```
.stream()
  Converts the List<DiaryEntry> into a Stream<DiaryEntry>
  A stream is a sequence of elements supporting
  sequential and parallel aggregate operations

.map(this::mapToResponse)
  Transforms each DiaryEntry into an EntryResponse
  this::mapToResponse is a method reference
  Equivalent to: .map(entry -> this.mapToResponse(entry))
  Method references are more concise and readable

.collect(Collectors.toList())
  Collects the stream back into a List<EntryResponse>
  Terminal operation — triggers the stream processing

Why streams over traditional for loop:
  Traditional:
    List<EntryResponse> responses = new ArrayList<>();
    for (DiaryEntry entry : entries) {
        responses.add(mapToResponse(entry));
    }
    return responses;

  Stream:
    return entries.stream()
        .map(this::mapToResponse)
        .collect(Collectors.toList());

  Both produce identical results.
  Stream is more readable and expressive.
  Stream supports parallel processing easily:
    .parallelStream() → processes elements in parallel
    Useful for large datasets
```

### countWords() — Implementation Detail

```java
private int countWords(String text) {
    if (text == null || text.isBlank()) return 0;
    return text.trim().split("\\s+").length;
}
```

```
text.trim()
  Removes leading and trailing whitespace
  "  hello world  " → "hello world"

.split("\\s+")
  Splits on one or more whitespace characters
  \\s = any whitespace (space, tab, newline, carriage return)
  + = one or more occurrences
  "hello   world" → ["hello", "world"] (handles multiple spaces)
  Without +: "hello   world" → ["hello", "", "", "world"] (wrong count)

.length
  Count of resulting array = word count

Why store in database:
  Calculating word count on every read request wastes CPU.
  Pre-calculate once on write → read is instant.
  This is called write-time computation vs read-time computation.
  For frequently read data, compute on write.
```

### Partial Update Pattern

```java
if (request.getTitle() != null) entry.setTitle(request.getTitle());
if (request.getBody() != null) {
    entry.setBody(request.getBody());
    entry.setWordCount(countWords(request.getBody()));
}
if (request.getMood() != null) entry.setMood(request.getMood());
if (request.getMoodEmoji() != null) entry.setMoodEmoji(request.getMoodEmoji());
if (request.getIsPublic() != null) entry.setIsPublic(request.getIsPublic());
```

```
Why null check on every field:
  Client sends: { "mood": "sad", "moodEmoji": "😢" }
  Title is null in request → do not change existing title
  Body is null in request → do not change existing body
  Only mood and moodEmoji are updated

Without null checks:
  entry.setTitle(null) → title becomes null in database
  User's existing title is destroyed
  Unintended data loss

With null checks:
  Only fields explicitly sent are updated
  Everything else preserved exactly as it was
  Safe partial updates

wordCount updated only when body changes:
  If body is null → body not changed → word count not changed
  If body is not null → body changed → recalculate word count
  Always in sync with the actual body content
```

---

## Part 5: DiaryEntryController — Interview Deep Dive

### @AuthenticationPrincipal — How It Works

```java
@PostMapping
public ResponseEntity<EntryResponse> createEntry(
        @Valid @RequestBody CreateEntryRequest request,
        @AuthenticationPrincipal UserDetails userDetails) {

    EntryResponse response = diaryEntryService
            .createEntry(request, userDetails.getUsername());
}
```

**Interview question: How does @AuthenticationPrincipal get the current user?**

```
The full journey:

Step 1 (JwtAuthFilter):
  Request arrives with JWT token
  Filter extracts email from token
  Loads user from database
  Builds UserDetails object:
    UserDetails userDetails = User.builder()
        .username(appUser.getEmail()) ← email stored as username
        .password(appUser.getPasswordHash())
        .authorities(List.of())
        .build();
  Sets in SecurityContext:
    SecurityContextHolder.getContext().setAuthentication(authToken)

Step 2 (Controller):
  @AuthenticationPrincipal reads from SecurityContext
  Gets the UserDetails object stored in Step 1
  Injects it as a method parameter automatically

Step 3 (Service):
  userDetails.getUsername() returns the email
  (we stored email as the username field in JwtAuthFilter)
  Service uses email to load the full User from database

Without @AuthenticationPrincipal:
  Authentication auth = SecurityContextHolder
      .getContext().getAuthentication();
  UserDetails userDetails = (UserDetails) auth.getPrincipal();
  String email = userDetails.getUsername();

  Three lines in every controller method.
  @AuthenticationPrincipal replaces all three with one annotation.
```

### @PathVariable — Interview Deep Dive

```java
@GetMapping("/{id}")
public ResponseEntity<EntryResponse> getEntryById(
        @PathVariable UUID id,
        @AuthenticationPrincipal UserDetails userDetails) {
```

```
{id} in the URL pattern is a path variable template.

GET /api/v1/entries/550e8400-e29b-41d4-a716-446655440000
                   └────────────────────────────────────┘
                   This part maps to @PathVariable UUID id

Spring automatically:
  Extracts the string from the URL
  Converts it to UUID type
  Injects it as the id parameter

Type conversion failures:
  GET /api/v1/entries/not-a-uuid
  Spring cannot convert "not-a-uuid" to UUID
  Returns 400 Bad Request automatically
  Your method never runs

@PathVariable vs @RequestParam:
  @PathVariable → part of the URL path: /entries/{id}
  @RequestParam → query string: /entries?id=xxx

  Path variables: identify a specific resource
  Query params:   filter or sort a collection

  Best practice:
    /api/v1/entries/123        → @PathVariable (get specific entry)
    /api/v1/entries?mood=happy → @RequestParam (filter entries)
```

### HTTP Methods and Status Codes Used

```
POST   /api/v1/entries      → 201 Created
  Creating a new resource (new diary entry)
  Response includes the created resource

GET    /api/v1/entries      → 200 OK
  Retrieving a collection
  Response is array of entries

GET    /api/v1/entries/{id} → 200 OK
  Retrieving a single resource
  Response is one entry

PUT    /api/v1/entries/{id} → 200 OK
  Updating an existing resource
  Response includes the updated resource

DELETE /api/v1/entries/{id} → 204 No Content
  Deleting a resource
  No response body needed
  ResponseEntity.noContent().build()

GET    /api/v1/entries/public → 200 OK
  Public feed — no auth needed
  Added to permitAll() in SecurityConfig
```

---

## Part 6: ResourceNotFoundException — New Exception

```java
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
```

**Maps to: 404 Not Found**

Added to GlobalExceptionHandler:

```java
@ExceptionHandler(ResourceNotFoundException.class)
public ResponseEntity<Map<String, Object>> handleNotFound(
        ResourceNotFoundException ex) {
    return buildError(ex.getMessage(), 404, HttpStatus.NOT_FOUND);
}
```

**When thrown:**

```
Entry not found:
  findByIdAndUser(id, user) → Optional.empty()
  → throw new ResourceNotFoundException("Entry not found")
  → 404 Not Found

User not found:
  findByEmail(email) → Optional.empty()
  → throw new ResourceNotFoundException("User not found")
  → 404 Not Found (should never happen for authenticated users
    since JwtAuthFilter already verified the user exists,
    but defensive programming requires handling it)
```

---

## SecurityConfig Update — Public Entries Endpoint

```java
.authorizeHttpRequests(auth -> auth
    .requestMatchers("/api/v1/auth/**").permitAll()
    .requestMatchers("/api/v1/entries/public").permitAll()
    .anyRequest().authenticated()
)
```

```
/api/v1/entries/public added to permitAll()
  Anyone can browse public diary entries
  No login required for the explore feed
  Encourages discovery and new user signups

All other /api/v1/entries/** endpoints remain protected:
  Creating entries → must be logged in
  Reading own entries → must be logged in
  Updating entries → must be logged in + own the entry
  Deleting entries → must be logged in + own the entry
```

---

## Complete Request Flows

### Create Entry Flow

```
POST /api/v1/entries
Authorization: Bearer token
{ body, entryDate, title, mood, moodEmoji, isPublic }
        ↓
JwtAuthFilter: valid token → sets authentication
        ↓
SecurityConfig: anyRequest().authenticated() → passes
        ↓
@Valid validates CreateEntryRequest:
  body not blank ✅
  entryDate not null ✅
        ↓
DiaryEntryController.createEntry() called
  @AuthenticationPrincipal → gets email from SecurityContext
        ↓
DiaryEntryService.createEntry(request, email)
  findByEmail(email) → loads User from database
  existsByUserAndEntryDate(user, entryDate)
    → true: throw RuntimeException("Already have entry for this date")
    → false: continue
  new DiaryEntry() → set all fields
  countWords(body) → calculate and store word count
  diaryEntryRepository.save(entry) → INSERT
  mapToResponse(saved) → convert to EntryResponse
        ↓
ResponseEntity 201 Created + EntryResponse body
```

### Security Attack Prevention Flow

```
Attacker knows User B's entry UUID.
Attacker is authenticated as User A.

GET /api/v1/entries/User-B-entry-UUID
Authorization: Bearer User-A-token
        ↓
JwtAuthFilter: User A's token is valid → authenticated as User A
        ↓
DiaryEntryController.getEntryById(User-B-UUID, UserA-UserDetails)
        ↓
DiaryEntryService.getEntryById(User-B-UUID, UserA-email)
  findByEmail(UserA-email) → loads User A from database
  findByIdAndUser(User-B-UUID, UserA)
    SQL: WHERE id = User-B-UUID AND user_id = UserA.id
    User B's entry has user_id = UserB.id
    UserA.id ≠ UserB.id → no rows → Optional.empty()
  orElseThrow() → throws ResourceNotFoundException("Entry not found")
        ↓
GlobalExceptionHandler: 404 Not Found
  { "error": "Entry not found", "status": 404 }

Attacker learns: entry "not found" (not "access denied")
Does not reveal whether the entry exists at all.
This is called security through obscurity on resource existence.
```

---

## Interview Questions Summary

**Q: How do you prevent users from accessing each other's data?**

```
Ownership validation pattern:
  Every query includes both the resource ID AND the user.
  findByIdAndUser(id, user) → SQL WHERE id=? AND user_id=?
  If user does not own the resource → no rows → 404.
  Never return a 403 (access denied) — that reveals the resource exists.
  Return 404 instead — attacker learns nothing.
```

**Q: What is the N+1 query problem and how do you solve it?**

```
Loading N entities that each trigger 1 additional query = N+1 total.
Caused by EAGER loading or accessing lazy associations in a loop.

Solutions:
  1. FetchType.LAZY → load associations only when needed
  2. JOIN FETCH → load entity and association in one query
     @Query("SELECT e FROM DiaryEntry e JOIN FETCH e.user WHERE e.isPublic = true")
  3. @EntityGraph → declarative eager loading for specific queries
  4. Batch fetching → load associations in batches
```

**Q: Why use streams instead of for loops?**

```
Both produce the same result.
Streams are more:
  Readable — intent is clear (map, filter, collect)
  Composable — chain multiple operations
  Parallelizable — .parallelStream() for large datasets
  Functional — no mutable state, fewer bugs

For loops are fine for simple iterations.
Streams shine for transformation pipelines.
```

**Q: What is the difference between @RequestBody and @PathVariable?**

```
@RequestBody → reads HTTP request body (JSON)
  Used for POST and PUT requests
  Contains the data to create or update

@PathVariable → reads from URL path
  GET /api/v1/entries/{id} → id is the path variable
  Identifies which specific resource to operate on
```

---

## Current Project Status

| Item                                       | Status          |
| ------------------------------------------ | --------------- |
| Database + Flyway (6 migrations)           | ✅ Done         |
| User entity + repository                   | ✅ Done         |
| JWT Security                               | ✅ Done         |
| Auth DTOs + Service + Controller           | ✅ Done         |
| Custom Exceptions + GlobalExceptionHandler | ✅ Done         |
| DiaryEntry entity                          | ✅ Done         |
| DiaryEntryRepository                       | ✅ Done         |
| Diary DTOs                                 | ✅ Done         |
| DiaryEntryService                          | ✅ Done         |
| DiaryEntryController                       | ✅ Done         |
| Postman tested ✅                          | ✅ Done         |
| Unit Tests                                 | ⏳ Next Session |
| Reactions layer                            | ⏳ Planned      |
| Streak tracking                            | ⏳ Planned      |

---

## What Comes Next

**Unit Tests Session:**
Test every service method with mocked repositories.
Test every controller with MockMvc.
Test every repository query with an in-memory database.

**Reactions Layer:**
Users can react with emojis to public entries.
New entity, repository, service, controller.
Same layered pattern as diary entries.

**Streak Tracking:**
Track consecutive daily writing streaks.
Update streak on every entry creation.
Display longest streak and current streak.
