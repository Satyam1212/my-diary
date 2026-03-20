# ADR-009: UserRepository Interface

### Interview-Ready Documentation

**Date:** 2026-03-03
**Status:** Accepted
**File:** `com.mydiary.api.repository.UserRepository.java`

---

## The Core Concept — What Problem Does A Repository Solve

Without a repository layer, database access code gets mixed into business logic:

```java
// Without repository pattern — everything mixed together:
public AuthResponse register(RegisterRequest request) {
    // Business logic mixed with raw SQL:
    Connection conn = dataSource.getConnection();
    PreparedStatement stmt = conn.prepareStatement(
        "SELECT COUNT(*) FROM users WHERE email = ?"
    );
    stmt.setString(1, request.getEmail());
    ResultSet rs = stmt.executeQuery();
    rs.next();
    if (rs.getInt(1) > 0) {
        throw new RuntimeException("Email taken");
    }
    // 50 more lines of SQL and JDBC code...
}
```

Problems with this approach:

- Business logic is buried in SQL boilerplate
- Cannot test business logic without a real database
- Changing the database requires rewriting business logic
- Every developer writes SQL differently — inconsistent codebase

The repository pattern solves this by creating a dedicated layer
whose only job is talking to the database:

```java
// With repository pattern — clean separation:
public AuthResponse register(RegisterRequest request) {
    if (userRepository.existsByEmail(request.getEmail())) {
        throw new RuntimeException("Email taken");
    }
    // Business logic is clear and readable
}
```

---

## Interview Question: What Design Patterns Are Used Here?

```
Repository Pattern:
  Abstracts the data access layer behind an interface
  Business logic talks to the interface, not the database directly
  Can swap PostgreSQL for MySQL without changing service code
  Named in "Patterns of Enterprise Application Architecture" by Martin Fowler

Dependency Injection Pattern:
  UserRepository is injected into AuthService
  AuthService does not create UserRepository itself
  Spring manages the lifecycle and injection
  Makes code testable — can inject a mock repository in tests

Interface Segregation Principle (SOLID):
  UserRepository defines only the methods needed for users
  Not one giant repository for everything
  Each entity gets its own focused repository
```

---

## Interview Question: What is Spring Data JPA And How Does It Work Internally?

```
What you write:
  public interface UserRepository extends JpaRepository<User, UUID> {
      Optional<User> findByEmail(String email);
  }

What Spring Data JPA does at startup:
  1. Scans all interfaces extending Repository, JpaRepository etc.
  2. For each interface, generates a proxy class at runtime
  3. The proxy implements every method:
     - Standard methods (save, findById...) → calls Hibernate
     - Custom methods (findByEmail) → parses method name → generates query
  4. Registers the proxy as a Spring bean

What you get:
  A fully functional repository with zero implementation code written

This is called Spring Data's Query Derivation mechanism.
Method names follow strict naming rules → queries derived automatically.
```

---

## Complete File

```java
package com.mydiary.api.repository;

import com.mydiary.api.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);
    Optional<User> findByUsername(String username);
    Boolean existsByEmail(String email);
    Boolean existsByUsername(String username);
}
```

---

## @Repository Annotation — Interview Deep Dive

```java
@Repository
```

**Three things this annotation does:**

**1. Component Registration:**

```
Spring scans for @Repository at startup.
Registers this interface as a Spring bean.
Any class can now inject it:

public class AuthService {
    private final UserRepository userRepository; // injected by Spring
}
```

**2. Exception Translation:**

```
Without @Repository:
  PostgreSQL throws: org.postgresql.util.PSQLException
  MySQL would throw: com.mysql.jdbc.exceptions.MySQLException
  Your service layer catches database-specific exceptions
  Changing database requires changing service code

With @Repository:
  Spring translates ALL database exceptions into
  Spring's DataAccessException hierarchy
  Service layer catches: DataAccessException (database-agnostic)
  Changing database requires ZERO changes to service code

This is the Open/Closed Principle:
  Open for extension (add new database support)
  Closed for modification (service layer unchanged)
```

**3. Intent Communication:**

```
Any developer reading this code immediately knows:
  "This class talks to the database"
No need to read the implementation.
Self-documenting code.
```

**Interview question: What is the difference between @Repository, @Service, @Controller, and @Component?**

```
All four are Spring stereotype annotations.
All four register the class as a Spring bean.
All four are technically interchangeable in terms of functionality.

The difference is semantic and practical:

@Component   → generic Spring bean, no specific role
@Repository  → data access layer, adds exception translation
@Service     → business logic layer, no extra behaviour
@Controller  → web layer, handles HTTP requests

Why use the right one?
  Code readability — intent is clear
  @Repository adds exception translation
  @Controller enables Spring MVC request mapping
  Future Spring versions may add more behaviour to each

Rule: Always use the most specific annotation for the layer.
```

---

## JpaRepository — Interview Deep Dive

```java
public interface UserRepository extends JpaRepository<User, UUID>
```

**Interview question: What methods does JpaRepository provide for free?**

```
From CrudRepository (base interface):
  save(S entity)              → INSERT or UPDATE
  saveAll(Iterable entities)  → batch INSERT or UPDATE
  findById(ID id)             → SELECT WHERE id = ?
  existsById(ID id)           → SELECT EXISTS WHERE id = ?
  findAll()                   → SELECT all rows
  findAllById(Iterable ids)   → SELECT WHERE id IN (...)
  count()                     → SELECT COUNT(*)
  deleteById(ID id)           → DELETE WHERE id = ?
  delete(S entity)            → DELETE WHERE id = entity.id
  deleteAll()                 → DELETE all rows

From JpaRepository (extends CrudRepository):
  findAll(Sort sort)          → SELECT all with ORDER BY
  findAll(Pageable pageable)  → paginated SELECT with LIMIT/OFFSET
  saveAndFlush(entity)        → save and immediately commit
  flush()                     → synchronise pending changes to DB
  getReferenceById(ID id)     → lazy reference without SELECT

All of these work without writing a single line of implementation.
```

**Interview question: What is the difference between save() for insert vs update?**

```
Spring Data JPA's save() method is smart:

If entity has no ID (id is null):
  → Hibernate performs INSERT
  → Database generates new ID
  → Returns entity with generated ID

If entity has an ID:
  → Hibernate checks if entity exists in database
  → Exists: performs UPDATE
  → Does not exist: performs INSERT

This is called an "upsert" pattern.
You never need separate insert() and update() methods.
One save() handles both cases.

Under the hood: Hibernate calls EntityManager.persist() for new
entities and EntityManager.merge() for existing ones.
```

---

## Custom Methods — Interview Deep Dive

### How Spring Data JPA Parses Method Names

```
findByEmail(String email)
│    │  │
│    │  └── Field name in User entity
│    │       Must match exactly — case sensitive
│    │       Hibernate maps it to column via @Column(name=...)
│    │
│    └── "By" keyword — signals start of WHERE clause
│
└── "find" keyword — signals SELECT operation

Generated SQL:
  SELECT u.id, u.email, u.password_hash, ...
  FROM users u
  WHERE u.email = ?
```

**Full keyword reference:**

```
find / read / get / query → SELECT
exists                    → SELECT EXISTS
count                     → SELECT COUNT
delete / remove           → DELETE

By                        → WHERE
And                       → AND
Or                        → OR
Between                   → BETWEEN ? AND ?
LessThan                  → < ?
GreaterThan               → > ?
Like                      → LIKE ?
OrderBy                   → ORDER BY
Desc / Asc                → DESC / ASC
```

---

### Optional\<User\> — Interview Deep Dive

```java
Optional<User> findByEmail(String email);
```

**Interview question: Why return Optional instead of User directly?**

```
Java before Optional (Java 7 and earlier):
  public User findByEmail(String email) {
      // if not found, what to return?
      return null; // only option
  }

  Calling code:
  User user = userRepository.findByEmail(email);
  user.getPasswordHash(); // NullPointerException if user is null!

  The problem: null is not self-documenting.
  Method signature says "returns User" — does not warn about null.
  Null pointer exceptions are the most common Java bug.

Java with Optional (Java 8+):
  public Optional<User> findByEmail(String email);

  The method signature now says:
  "This might return a User, or it might return nothing"
  The possibility of absence is explicit in the type.

  Calling code is FORCED to handle both cases:
  userRepository.findByEmail(email)
      .orElseThrow(() -> new RuntimeException("Not found"));
  // Cannot accidentally call methods on null
  // Compiler enforces handling of empty case
```

**Common Optional methods:**

```java
// If empty, throw exception:
User user = opt.orElseThrow(() -> new UserNotFoundException());

// If empty, return default:
User user = opt.orElse(defaultUser);

// If empty, call supplier for default:
User user = opt.orElseGet(() -> createDefaultUser());

// If present, do something:
opt.ifPresent(user -> sendWelcomeEmail(user));

// Transform if present:
String email = opt.map(User::getEmail).orElse("unknown");

// Check if present:
if (opt.isPresent()) { ... }
if (opt.isEmpty()) { ... }
```

**Interview question: What is the difference between orElse and orElseGet?**

```
orElse(defaultValue):
  The default value is ALWAYS evaluated, even if Optional has a value.
  Use for cheap defaults (literals, already-created objects).

orElseGet(() -> expensiveOperation()):
  The supplier is only called if Optional is empty.
  Use for expensive operations (database calls, object creation).

Example:
  opt.orElse(createExpensiveObject())    // createExpensiveObject() always runs
  opt.orElseGet(() -> createExpensiveObject()) // only runs if empty
```

---

### existsBy Methods — Interview Deep Dive

```java
Boolean existsByEmail(String email);
```

**Interview question: Why use existsByEmail instead of findByEmail for checking duplicates?**

```
findByEmail(email) generates:
  SELECT id, email, password_hash, username, avatar_emoji,
         is_active, created_at, updated_at
  FROM users WHERE email = ?

  Fetches ALL columns for the entire row
  Creates a full User Java object in memory
  Network: transfers 8 column values
  Memory: allocates User object with all fields

existsByEmail(email) generates:
  SELECT 1 FROM users WHERE email = ? LIMIT 1
  or
  SELECT EXISTS(SELECT 1 FROM users WHERE email = ?)

  Fetches nothing — just checks existence
  No Java object created
  Network: transfers a single boolean
  PostgreSQL stops at first match found

For registration duplicate checking:
  We only need to know: does this email exist? YES or NO
  We do not need the user's password hash, username, or any data
  existsByEmail is the correct tool — precise and efficient

Performance difference at scale:
  10 million users, checking email during registration
  findByEmail: reads entire row, transfers all data
  existsByEmail: stops at first match, transfers 1 bit
  At scale this difference matters significantly
```

---

## Registration & Login Flow Using All Methods

### Registration Flow

```
POST /api/v1/auth/register
{ email, password, username, avatarEmoji }
         │
         ▼
existsByEmail(email)
  → true:  throw "Email already registered" (409 Conflict eventually)
  → false: continue
         │
         ▼
existsByUsername(username)
  → true:  throw "Username already taken" (409 Conflict eventually)
  → false: continue
         │
         ▼
new User() → set all fields → passwordEncoder.encode(password)
         │
         ▼
save(user)
  → INSERT INTO users (...)
  → Returns user with generated UUID
         │
         ▼
generateToken(user.getEmail())
         │
         ▼
return AuthResponse(token, userId, username, avatarEmoji)
```

### Login Flow

```
POST /api/v1/auth/login
{ email, password }
         │
         ▼
findByEmail(email)
  → Optional.empty(): throw "Invalid credentials"
                      NEVER reveal "email not found"
  → Optional.of(user): continue
         │
         ▼
passwordEncoder.matches(plainPassword, storedHash)
  → false: throw "Invalid credentials"
           SAME message — reveals nothing
  → true:  continue
         │
         ▼
user.getIsActive()
  → false: throw "Account is deactivated"
  → true:  continue
         │
         ▼
generateToken(user.getEmail())
         │
         ▼
return AuthResponse(token, userId, username, avatarEmoji)
```

---

## Console Confirmation

```
Before UserRepository:
  Found 0 JPA repository interfaces.

After UserRepository:
  Found 1 JPA repository interfaces.

Spring Data JPA scanned the repository package,
found UserRepository, generated its implementation,
and registered it as a Spring bean.
```

---

## Interview Questions Summary

**Q: What is the Repository pattern and why use it?**

```
Repository pattern separates data access from business logic.
Benefits: testability, database independence, single responsibility.
Without it: SQL mixed into business logic, untestable, unmaintainable.
```

**Q: How does Spring Data JPA generate queries from method names?**

```
Spring Data JPA parses method names at startup.
Keywords (findBy, existsBy, And, Or, OrderBy) map to SQL clauses.
Generates a proxy class implementing the interface.
No SQL written by the developer for standard queries.
```

**Q: When would you use @Query instead of derived method names?**

```
@Query is used when:
  Method name would be too long and unreadable
  Query requires JOIN across multiple tables
  Query uses database-specific features
  Query requires aggregation (GROUP BY, HAVING)

Example:
  @Query("SELECT u FROM User u WHERE u.email = :email AND u.isActive = true")
  Optional<User> findActiveUserByEmail(@Param("email") String email);
```

**Q: What is the difference between findById and getReferenceById?**

```
findById(id):
  Immediately executes SELECT query
  Returns Optional<User> — null safe
  Use when you need the actual data

getReferenceById(id):
  Returns a proxy — no SELECT executed immediately
  SELECT only happens when you access a field
  Use for setting foreign key relationships without loading full entity
  Throws EntityNotFoundException when accessed if not found
```
