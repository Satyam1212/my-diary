# ADR-008: User Entity Class & JPA Mapping

### Interview-Ready Documentation

**Date:** 2026-03-03
**Status:** Accepted
**File:** `com.mydiary.api.entity.User.java`

---

## The Core Concept — What Is An Entity And Why Does It Exist

Before writing a single line of code, understand the problem entities solve.

Without JPA, connecting Java to a database looks like this:

```java
// Old school JDBC — what developers did before JPA:
Connection conn = DriverManager.getConnection(url, user, pass);
PreparedStatement stmt = conn.prepareStatement(
    "SELECT id, email, username FROM users WHERE id = ?"
);
stmt.setString(1, userId.toString());
ResultSet rs = stmt.executeQuery();
User user = new User();
user.setId(UUID.fromString(rs.getString("id")));
user.setEmail(rs.getString("email"));
user.setUsername(rs.getString("username"));
// ... 20 more lines for every field
```

With JPA:

```java
User user = userRepository.findById(userId).orElseThrow();
```

One line replaces 30. JPA handles the entire conversion between
database rows and Java objects — called Object Relational Mapping (ORM).
The entity class is what tells JPA how to do that mapping.

---

## Interview Question: What is the difference between JPA, Hibernate, and Spring Data JPA?

This question appears in almost every Java interview.

```
JPA (Jakarta Persistence API)
└── A specification — a set of rules and interfaces
    Defines WHAT an ORM must do
    Does not contain any implementation code
    Like a blueprint or a contract
    Package: jakarta.persistence

Hibernate
└── An implementation of JPA
    Follows all JPA rules
    Adds extra features beyond JPA
    Actually executes the SQL queries
    The most popular JPA implementation
    Package: org.hibernate

Spring Data JPA
└── A convenience layer on top of Hibernate
    Eliminates boilerplate repository code
    Generates queries from method names
    Makes JPA even easier to use
    Package: org.springframework.data.jpa

Analogy:
  JPA          = the law (defines the rules)
  Hibernate    = the police (enforces the rules)
  Spring Data  = the lawyer (makes working with the law easy)
```

---

## Complete File

```java
package com.mydiary.api.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id")
    private UUID id;

    @Column(name = "email", nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "username", nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "avatar_emoji", nullable = false, length = 10)
    private String avatarEmoji;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
```

---

## Class Level Annotations — Interview Deep Dive

### @Entity

```java
@Entity
```

**What it does:**
Marks this Java class as a JPA entity — meaning it maps to a database table.
Every instance of this class represents one row in the table.

**Why it is needed:**
JPA scans the classpath at startup looking for classes annotated with
`@Entity`. Without this annotation, JPA completely ignores the class.
No scanning, no mapping, no SQL generated for it.

**Interview question: What happens if you forget @Entity?**

```
Hibernate starts up and scans all classes.
User.java has no @Entity → Hibernate ignores it completely.
You try to call userRepository.save(user).
Spring throws: "Not a managed type: class com.mydiary.api.entity.User"
Application crashes at startup or at runtime.
Fix: Add @Entity.
```

---

### @Table

```java
@Table(name = "users")
```

**What it does:**
Explicitly tells Hibernate which database table this entity maps to.

**Why explicit naming matters:**

```
Without @Table:
  Hibernate guesses the table name from the class name.
  Default strategy: class name in lowercase.
  User.java → Hibernate looks for table "user"
  Our table is called "users" (plural)
  Result: Hibernate cannot find the table → crash

With @Table(name = "users"):
  Hibernate knows exactly which table.
  Zero guessing. Zero surprises.
```

**Interview question: What is the default table naming strategy in Hibernate?**

```
By default Hibernate uses the class name as the table name.
User → user
DiaryEntry → diaryentry (or diary_entry with some configurations)

You can configure a NamingStrategy to control this globally.
SpringPhysicalNamingStrategy converts camelCase to snake_case automatically.
But being explicit with @Table is always clearer and safer.
```

---

### Lombok Annotations

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
```

**What Lombok is:**
Lombok is a Java library that generates boilerplate code at compile time
using annotation processing. You write annotations, Lombok writes the code.

**What each annotation generates:**

`@Data` generates:

```java
// Getters for every field:
public UUID getId() { return id; }
public String getEmail() { return email; }
// ... one for every field

// Setters for every non-final field:
public void setId(UUID id) { this.id = id; }
public void setEmail(String email) { this.email = email; }
// ... one for every field

// equals() and hashCode() based on all fields
// toString() that prints all field values
```

`@NoArgsConstructor` generates:

```java
public User() {}
```

`@AllArgsConstructor` generates:

```java
public User(UUID id, String email, String passwordHash,
            String username, String avatarEmoji,
            Boolean isActive, LocalDateTime createdAt,
            LocalDateTime updatedAt) {
    this.id = id;
    this.email = email;
    // ... every field
}
```

**Interview question: Why does JPA require a no-args constructor?**

```
When Hibernate fetches a row from the database it needs to
create a Java object to put the data into.

Hibernate's process:
  Step 1: Call the no-args constructor → User user = new User()
          Creates an empty User object
  Step 2: Call each setter → user.setEmail("test@test.com")
          Fills in each field with database values
  Step 3: Return the fully populated User object

Without the no-args constructor:
  Hibernate cannot create the empty object in Step 1
  Throws: InstantiationException
  Application crashes

This is why @NoArgsConstructor is mandatory on every JPA entity.
```

**Interview question: Why use Lombok instead of writing getters manually?**

```
A typical entity with 8 fields needs:
  8 getters
  8 setters
  equals() method
  hashCode() method
  toString() method
  Two constructors
Total: ~80 lines of repetitive boilerplate

Problems with manual boilerplate:
  Forgetting to update equals() when adding a new field
  Forgetting to update toString()
  Copy-paste errors in getters
  80 lines that add no business value

Lombok solves all of this with 3 annotations.
Generated code is always correct — no human error.
When you add a new field, Lombok automatically includes
it in equals(), hashCode(), toString() and both constructors.
```

---

## Field Annotations — Interview Deep Dive

### Primary Key — id

```java
@Id
@GeneratedValue(strategy = GenerationType.AUTO)
@Column(name = "id")
private UUID id;
```

**@Id — Why needed:**
JPA needs to know which field is the primary key to generate:

```sql
SELECT * FROM users WHERE id = ?      -- findById
UPDATE users SET email = ? WHERE id = ? -- save (update)
DELETE FROM users WHERE id = ?          -- deleteById
```

Without @Id, JPA cannot build any WHERE clauses → every operation fails.

**@GeneratedValue — Why needed:**
Without this, you would have to set the ID manually before saving:

```java
user.setId(UUID.randomUUID()); // you manage this
userRepository.save(user);
```

With GenerationType.AUTO, JPA/database handles it:

```java
userRepository.save(user); // ID generated automatically
```

**Interview question: What are the four GenerationType strategies?**

```
IDENTITY → relies on database auto-increment column (1, 2, 3...)
           Works with INTEGER primary keys only
           Cannot use with UUID

SEQUENCE → uses a database sequence object
           Works with both INTEGER and UUID
           Requires a sequence to exist in the database

TABLE    → uses a special table to track next ID values
           Database-agnostic but slowest option
           Rarely used in modern applications

AUTO     → JPA decides the best strategy based on the database
           For PostgreSQL + UUID it correctly uses sequence
           Our choice — clean and portable
```

**Interview question: Why UUID over auto-increment integer IDs?**

```
Integer ID problems:
  User ID = 4 reveals you have fewer than 4 users (business data leak)
  Attacker can enumerate: try ID 1, 2, 3... to access other records
  Two databases cannot merge without ID conflicts

UUID advantages:
  550e8400-e29b-41d4-a716-446655440000
  Reveals nothing about your data
  128-bit — practically impossible to guess
  Generated independently on any machine
  Two databases can merge without conflicts
  Industry standard for distributed systems

Real world: Every major platform (Stripe, GitHub, AWS)
uses UUID or similar random identifiers for security.
```

---

### Email Field

```java
@Column(name = "email", nullable = false, unique = true, length = 255)
private String email;
```

**Interview question: Why define constraints in both @Column and the SQL migration?**

```
This is called defence in depth — protecting at multiple layers.

Layer 1 — SQL Migration (V1):
  email VARCHAR(255) NOT NULL UNIQUE
  Enforced by PostgreSQL at the database level
  Cannot be bypassed by any code path
  Even direct database access is protected
  Last line of defence

Layer 2 — JPA @Column:
  nullable = false, unique = true, length = 255
  Hibernate validates before sending SQL
  Catches issues early — before hitting the database
  Provides cleaner, more specific error messages

If Layer 2 is bypassed (bug in code):
  Layer 1 catches it anyway
  Data integrity preserved regardless

Lesson: Never rely on a single layer of validation.
Defence in depth is a fundamental security principle.
```

---

### Password Hash Field

```java
@Column(name = "password_hash", nullable = false, length = 255)
private String passwordHash;
```

**Interview question: Why store a hash instead of the password? What is bcrypt?**

```
Why never store plain passwords:
  Database breach happens (it always eventually does)
  Attacker gets: "MyPassword123!" for every user
  Every user's account on every other site is now compromised
  (People reuse passwords)
  Legal liability, GDPR fines, company reputation destroyed

Why bcrypt specifically:
  One-way: hash → plain text is mathematically impossible
  Salted: same password produces different hash every time
    "password123" → "$2a$10$abc..." (run 1)
    "password123" → "$2a$10$xyz..." (run 2)
    Different salts → different hashes
    Prevents rainbow table attacks
  Adaptive: work factor increases as hardware improves
    bcrypt from 1999 still secure today because
    you increase the cost factor as computers get faster

Database breach now:
  Attacker gets: "$2a$10$N9qo8uLOickgx2ZMRZoMye..."
  Cannot reverse it → your users are safe

Interview tip: Be able to explain the difference between
encryption (reversible) and hashing (irreversible).
bcrypt is hashing, not encryption.
```

**Java camelCase vs SQL snake_case:**

```
Java convention:  camelCase  → passwordHash
SQL convention:   snake_case → password_hash

@Column(name = "password_hash") is the bridge.
Without explicit name mapping, Hibernate would look
for a column called "passwordhash" (all lowercase)
which does not exist → validation error on startup.

Always be explicit with @Column(name=...) when Java
field name differs from database column name.
```

---

### Timestamps

```java
@CreationTimestamp
@Column(name = "created_at", nullable = false, updatable = false)
private LocalDateTime createdAt;

@UpdateTimestamp
@Column(name = "updated_at", nullable = false)
private LocalDateTime updatedAt;
```

**Interview question: What does updatable = false do and why use it?**

```
updatable = false tells Hibernate:
  "Never include this column in UPDATE statements"

Without it:
  UPDATE users SET email=?, password_hash=?, created_at=?, updated_at=?
  created_at gets overwritten on every save → wrong

With updatable = false:
  UPDATE users SET email=?, password_hash=?, updated_at=?
  created_at is excluded from UPDATE → preserved forever
  Only set once on INSERT, never touched again

This enforces the audit trail:
  created_at = immutable record of when account was created
  updated_at = always reflects the most recent change
```

**Interview question: What is the difference between LocalDateTime, ZonedDateTime, and Instant?**

```
LocalDateTime  → date + time, no timezone information
                 "2026-03-04 09:00:00"
                 Good for: single-timezone applications
                 Our choice ✅

ZonedDateTime  → date + time WITH timezone
                 "2026-03-04 09:00:00+05:30"
                 Good for: international applications
                 Users in different timezones

Instant        → machine timestamp (milliseconds since epoch)
                 1709541600000
                 Good for: precise audit logs, distributed systems
                 Not human-readable without conversion

For My Diary (single country app initially):
  LocalDateTime is sufficient.
  If expanding internationally → migrate to ZonedDateTime.
```

---

### is_active Field

```java
@Column(name = "is_active", nullable = false)
private Boolean isActive = true;
```

**Interview question: Why Boolean (capital B) instead of boolean (lowercase)?**

```
boolean (primitive):
  Can only be true or false
  Cannot be null
  Java primitive type

Boolean (wrapper class):
  Can be true, false, or null
  Database columns can be null
  JPA maps nullable database columns to wrapper types

Rule of thumb for JPA entities:
  Use wrapper types (Boolean, Integer, Long)
  for database-mapped fields — they can be null
  Use primitives (boolean, int, long)
  for non-database fields — cannot be null
```

**Interview question: What is a soft delete and why use it?**

```
Hard delete:
  DELETE FROM users WHERE id = ?
  Row is permanently removed from database

Problems with hard delete:
  Diary entries now have no owner (orphaned data)
  Foreign key constraints break
  Audit logs lose their user reference
  GDPR actually requires keeping certain records
  Cannot recover if deleted by mistake

Soft delete:
  UPDATE users SET is_active = false WHERE id = ?
  Row remains in database but flagged as inactive

Benefits:
  All relationships preserved
  Audit trail intact
  Recoverable if mistake made
  GDPR compliant
  User's data preserved for legal hold periods

Every major enterprise application uses soft delete.
You never hard delete user accounts.
```

---

## Real World Lesson — Hibernate Validation Catching A Bug

**What happened:**
User.java was written with a `passwordHash` field but the `users` table
in the database did not have a `password_hash` column.

**The error:**

```
SchemaManagementException: Schema validation: missing column [password_hash] in table [users]
```

**Why this is ddl-auto: validate working correctly:**

```
ddl-auto: validate = Hibernate's strict mode
On every startup it compares:
  What Java entity classes declare
  vs
  What actually exists in the database

Mismatch found → application refuses to start
This is the correct behaviour.

Why refuse to start rather than just warn?
  If the column does not exist, every INSERT would fail
  Every SELECT would return wrong data
  Better to fail loudly at startup than fail silently in production
  A production server serving wrong data is worse than one that is down
```

**The fix — Flyway golden rule applied:**

```
Wrong approach (what beginners do):
  Edit V1__create_users_table.sql to add the column

  Why this breaks everything:
  Flyway stores a checksum of every applied migration
  Edit the file → checksum changes
  Next startup: Flyway detects checksum mismatch
  Error: "Migration checksum mismatch for V1"
  Application permanently broken on every machine
  that already ran V1 — including production

Correct approach (what we did):
  Create V6__add_password_hash_to_users.sql
  ALTER TABLE users ADD COLUMN password_hash VARCHAR(255)...

  Why this works:
  V1 checksum unchanged → no Flyway error
  V6 is new → Flyway runs it cleanly
  All machines get the column added automatically
  Production is safe
```

**Interview question: Compare Flyway to Git — why is the analogy accurate?**

```
Git commits:
  Once pushed and others have pulled → never rebase/rewrite
  History is immutable
  Add new commits to fix mistakes

Flyway migrations:
  Once applied to any environment → never edit
  Migration history is immutable
  Add new migration files to fix mistakes

Both systems use checksums/hashes to detect tampering.
Both systems break catastrophically if you rewrite history.
Both systems are designed around the principle that
history is sacred and only moves forward.

This is why the golden rule exists:
"Migration files are like Git commits — never rewrite them"
```

---

## Interview Questions Summary For This Topic

**Q: What is the difference between @Entity and @Table?**

```
@Entity: tells JPA this class is managed by JPA (mandatory)
@Table:  specifies which table it maps to (optional but recommended)
Without @Entity: class is ignored completely
Without @Table:  Hibernate guesses table name from class name
```

**Q: What is lazy vs eager loading in JPA?**

```
Not covered yet in our implementation but you will be asked.
Eager loading: related entities loaded immediately with the parent
Lazy loading:  related entities loaded only when accessed
Default for @OneToMany: LAZY
Default for @ManyToOne: EAGER
Lazy is almost always preferred — avoids N+1 query problems
```

**Q: What is the N+1 query problem?**

```
Also not in our code yet but common interview question.
If you have 100 users each with diary entries:
  1 query to fetch all users (the 1)
  100 queries to fetch entries for each user (the N)
  = 101 total queries → N+1 problem

Solution: JOIN FETCH or @EntityGraph to load in one query
```

**Q: What does ddl-auto: validate do vs update?**

```
validate: checks Java entities match database schema
          refuses to start if mismatch found
          SAFE for production — never modifies database

update:   tries to auto-alter database to match entities
          can cause data loss (drops columns silently)
          DANGEROUS — never use in production

Rule: Flyway manages schema changes, Hibernate only validates.
```
