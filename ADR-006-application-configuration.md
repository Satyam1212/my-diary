# ADR-006: Application Configuration (application.yml)

**Date:** 2026-03-01
**Status:** Accepted
**Role:** Backend Developer
**File Location:** `D:\my-diary\backend\api\src\main\resources\application.yml`

---

## What This Document Covers

A complete line by line explanation of every setting in `application.yml`.
This is the master configuration file for the Spring Boot backend.
Every developer must understand what each line does and why it exists.

---

## What is application.yml

`application.yml` is the central settings file for a Spring Boot application.
It controls how the application behaves — which port it runs on,
how it connects to the database, what gets printed to logs, and more.

Spring Boot reads this file automatically on every startup.
No code needed to load it — Spring Boot finds it by convention
because it is placed in `src/main/resources/`.

### Why YAML and not Properties

Spring Boot supports both formats. We chose YAML because:

| application.properties      | application.yml                       |
| --------------------------- | ------------------------------------- |
| Flat key=value pairs        | Hierarchical grouped structure        |
| Repetitive prefixes         | Clean indentation shows relationships |
| Hard to scan visually       | Easy to find sections at a glance     |
| `spring.datasource.url=...` | `spring:` → `datasource:` → `url:`    |

### YAML Golden Rule

YAML uses **indentation** to show relationships.
Every level deeper = 2 more spaces.
**Never use Tab key — always use Spacebar.**
One wrong space breaks the entire file.

```
top-level:          ← 0 spaces
  child:            ← 2 spaces
    grandchild:     ← 4 spaces
      great-grand:  ← 6 spaces
```

---

## Section 1: Server Configuration

```yaml
server:
  port: 8080
```

| Line         | Explanation                                         |
| ------------ | --------------------------------------------------- |
| `server:`    | Top level key. Groups all server settings.          |
| `port: 8080` | Spring Boot listens for HTTP requests on this port. |

### Why port 8080

Port 80 is the default HTTP port but Windows restricts it to Administrator processes only.
Port 8080 is the universally agreed development alternative.
Every Java developer worldwide uses 8080 locally.
Our React frontend will call `http://localhost:8080/api/...`

---

## Section 2: Application Identity

```yaml
spring:
  application:
    name: my-diary-api
```

| Line                 | Explanation                                                                |
| -------------------- | -------------------------------------------------------------------------- |
| `spring:`            | Top level key. Groups all Spring Framework settings.                       |
| `application:`       | Child of spring. Groups application identity settings.                     |
| `name: my-diary-api` | Names this application. Used in logs, monitoring tools, and health checks. |

### Why name matters

When you have multiple services running (backend, AI service, email service),
the name tells monitoring tools and log aggregators which service produced which output.
Even with one service, naming it clearly is a professional habit.

---

## Section 3: Database Connection (datasource)

```yaml
datasource:
  url: jdbc:postgresql://localhost:5432/mydiary
  username: mydiary_user
  password: mydiary_pass_2026
  driver-class-name: org.postgresql.Driver
```

### The datasource URL explained

```
jdbc:postgresql://localhost:5432/mydiary
│    │            │         │    │
│    │            │         │    └── Database name
│    │            │         │        Must match POSTGRES_DB in docker-compose.yml
│    │            │         │
│    │            │         └── Port 5432
│    │            │             Must match left side of "5432:5432" in Docker
│    │            │
│    │            └── localhost
│    │                Docker maps port 5432 to Windows localhost
│    │                Spring Boot reaches PostgreSQL through this tunnel
│    │
│    └── postgresql — which database type
│
└── jdbc — Java Database Connectivity standard interface
```

| Setting             | Value                                      | Must Match                                |
| ------------------- | ------------------------------------------ | ----------------------------------------- |
| `url`               | `jdbc:postgresql://localhost:5432/mydiary` | `POSTGRES_DB` in docker-compose.yml       |
| `username`          | `mydiary_user`                             | `POSTGRES_USER` in docker-compose.yml     |
| `password`          | `mydiary_pass_2026`                        | `POSTGRES_PASSWORD` in docker-compose.yml |
| `driver-class-name` | `org.postgresql.Driver`                    | PostgreSQL Driver dependency in pom.xml   |

### Security note on credentials

| Environment       | How credentials are stored                              |
| ----------------- | ------------------------------------------------------- |
| Development (now) | Hardcoded in application.yml — acceptable locally only  |
| Staging / Testing | Environment variables `${DB_USERNAME}` `${DB_PASSWORD}` |
| Production        | AWS Secrets Manager or similar — never in any file      |

---

## Section 4: Connection Pool (hikari)

```yaml
hikari:
  maximum-pool-size: 10
  minimum-idle: 2
  connection-timeout: 30000
  idle-timeout: 600000
  max-lifetime: 1800000
```

### What is a connection pool

Opening a database connection is expensive — like making a phone call.
A connection pool keeps connections permanently open and reuses them:

```
Without pool:
  Request → open connection (slow) → query → close connection
  Request → open connection (slow) → query → close connection

With pool:
  Startup → open 10 connections → keep ready
  Request → borrow connection (instant) → query → return it
  Request → borrow connection (instant) → query → return it
```

HikariCP is Spring Boot's default pool. Its name comes from
the Japanese word 光 (hikari) meaning light — as in lightning fast.

### Settings explained

| Setting              | Value              | Meaning                                                         |
| -------------------- | ------------------ | --------------------------------------------------------------- |
| `maximum-pool-size`  | 10                 | Maximum simultaneous database connections ever opened           |
| `minimum-idle`       | 2                  | Always keep at least 2 connections open and warm                |
| `connection-timeout` | 30000ms (30 sec)   | How long a request waits for a free connection before failing   |
| `idle-timeout`       | 600000ms (10 min)  | Close idle connections after this time (only above minimum)     |
| `max-lifetime`       | 1800000ms (30 min) | Maximum age of any connection — recycled regardless of activity |

### Why max-lifetime matters

```
Problem without max-lifetime:
  Firewalls silently drop long-lived connections
  App thinks connection is fine → database thinks it closed
  Next query fails with mysterious error

Solution with max-lifetime: 1800000
  Connections recycled every 30 minutes
  Fresh connections replace old ones proactively
  No mysterious stale connection errors
```

### How pool settings work together

```
App running quietly at night:
  minimum-idle: 2 → keeps 2 connections warm and ready
  idle-timeout → closes extras above 2 after 10 min idle

Traffic spike during the day:
  maximum-pool-size: 10 → opens up to 10 connections
  connection-timeout → requests wait max 30 sec for a free one

All connections healthy:
  max-lifetime → recycles each connection after 30 min
  Prevents stale connection problems proactively
```

---

## Section 5: JPA Configuration

```yaml
jpa:
  hibernate:
    ddl-auto: validate
  show-sql: true
  properties:
    hibernate:
      format_sql: true
      dialect: org.hibernate.dialect.PostgreSQLDialect
```

### JPA vs Hibernate vs Spring Data JPA

```
JPA (Java Persistence API)
└── A specification — defines the rules (the law)
    Says WHAT should happen, not HOW

Hibernate
└── The implementation — does the actual work (the police)
    Follows JPA rules and translates Java ↔ SQL

Spring Data JPA
└── Sits on top — makes everything easier (the lawyer)
    Generates repository methods automatically from method names
```

### ddl-auto — the most critical setting

Controls whether Hibernate can modify database structure automatically.

| Value         | What it does                                                       | Safe for production? |
| ------------- | ------------------------------------------------------------------ | -------------------- |
| `create`      | Drops and recreates all tables on every startup. ALL DATA DELETED. | ❌ Never             |
| `create-drop` | Creates on startup, drops on shutdown.                             | ❌ Never             |
| `update`      | Tries to alter tables to match Java classes. Silent failures.      | ❌ Never             |
| `validate`    | Only checks Java matches DB. Refuses to start if mismatch.         | ✅ Yes               |
| `none`        | Does nothing at all.                                               | ✅ Yes               |

We use `validate` because Flyway manages our schema.
Hibernate's only job is to check Java classes match what Flyway created.

```
App starts
    ↓
Flyway runs migrations → creates/updates tables
    ↓
Hibernate validates → checks Java classes match tables
    ↓
Match ✅ → app starts     No match ❌ → app refuses to start
                                        error tells you exactly what
                                        doesn't match — caught early
```

### show-sql and format_sql

```
show-sql: true + format_sql: true produces:

Hibernate:
    select
        de1_0.id,
        de1_0.title,
        de1_0.body
    from
        diary_entries de1_0
    where
        de1_0.user_id = ?

Without format_sql:
select de1_0.id,de1_0.title,de1_0.body from diary_entries de1_0 where de1_0.user_id=?
```

Set `show-sql: false` in production — logs fill up, sensitive data exposed, performance impact.

### Why format_sql uses underscore not hyphen

```
show-sql: true          ← Spring Boot shortcut — uses hyphen
format_sql: true        ← Direct Hibernate property — uses underscore
```

Spring Boot shortcuts use hyphens.
Native Hibernate properties use underscores.
Mixing them up causes settings to be silently ignored.

### dialect

```
org.hibernate.dialect.PostgreSQLDialect
```

Tells Hibernate which database it is talking to.
Different databases have different SQL syntax.
PostgreSQL uses `LIMIT`, Oracle uses `ROWNUM`, SQL Server uses `TOP`.
The dialect handles these differences automatically.

For tests we switch to:

```
org.hibernate.dialect.H2Dialect
```

H2 is an in-memory database — starts instantly, no Docker needed for unit tests.

---

## Section 6: Flyway Configuration

```yaml
flyway:
  enabled: true
  locations: classpath:db/migration
  baseline-on-migrate: true
  validate-on-migrate: true
```

### How Flyway works

```
src/main/resources/db/migration/
├── V1__create_users_table.sql        ← runs first
├── V2__create_diary_entries_table.sql ← runs second
├── V3__create_reactions_table.sql    ← runs third
├── V4__create_user_streaks_table.sql ← runs fourth
└── V5__create_audit_logs_table.sql   ← runs fifth

Flyway creates flyway_schema_history table to track progress:
┌─────────┬──────────────────────────┬─────────┬────────────┐
│ version │ description              │ success │ checksum   │
├─────────┼──────────────────────────┼─────────┼────────────┤
│ 1       │ create users table       │ true    │ 482910573  │
│ 2       │ create diary entries     │ true    │ 871234590  │
└─────────┴──────────────────────────┴─────────┴────────────┘

Next startup → skips V1 and V2 (already done) → runs V3, V4, V5
```

### Settings explained

| Setting               | Value                    | Why                                                                                      |
| --------------------- | ------------------------ | ---------------------------------------------------------------------------------------- |
| `enabled`             | true                     | Turns Flyway on. Explicit is better than relying on convention.                          |
| `locations`           | `classpath:db/migration` | Where to find migration SQL files. Maps to `src/main/resources/db/migration/`            |
| `baseline-on-migrate` | true                     | If DB has tables but no Flyway history — create baseline instead of failing. Safety net. |
| `validate-on-migrate` | true                     | Check previously run migrations haven't been edited. Protects migration integrity.       |

### The golden rule of Flyway

```
Migration files are like Git commits.
Once applied — never edit them.
Always move forward with new files.

❌ Wrong: Edit V1__create_users_table.sql to add a column
✅ Right: Create V6__add_column_to_users.sql
```

Flyway stores a checksum of every file it runs.
If you edit an applied migration file the checksum changes.
Next startup Flyway detects the mismatch and refuses to start.
Production goes down. Bad day for everyone.

---

## Section 7: Logging Configuration

```yaml
logging:
  level:
    root: INFO
    com.mydiary: DEBUG
    org.springframework.security: DEBUG
    org.flywaydb: DEBUG
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} - %msg%n"
```

### The four log levels

```
DEBUG  → Detailed internal information. Development only.
INFO   → General events. Application started, user logged in.
WARN   → Unexpected but not breaking. Connection pool 80% full.
ERROR  → Something broke. Database failed. NullPointerException.

Each level includes all levels above it:
  Set INFO  → see INFO + WARN + ERROR
  Set DEBUG → see DEBUG + INFO + WARN + ERROR
```

### Why different packages get different levels

| Package                        | Level | Reason                                                          |
| ------------------------------ | ----- | --------------------------------------------------------------- |
| `root`                         | INFO  | Default for everything — only important messages from libraries |
| `com.mydiary`                  | DEBUG | Our own code — we want full visibility during development       |
| `org.springframework.security` | DEBUG | See exactly why requests are allowed or blocked                 |
| `org.flywaydb`                 | DEBUG | See exactly which migrations run on each startup                |

### The log pattern explained

```
%d{yyyy-MM-dd HH:mm:ss}   → timestamp:  2026-03-01 10:30:45
[%thread]                  → thread:     [main] or [http-nio-8080-exec-1]
%-5level                   → log level:  INFO  WARN  ERROR (padded to 5 chars)
%logger{36}                → class name: com.mydiary.service.UserService
%msg                       → message:    User registered successfully
%n                         → new line
```

Example log line produced:

```
2026-03-01 10:30:45 [main] INFO  com.mydiary.api.ApiApplication - Started ApiApplication in 3.241 seconds
```

---

## Complete File Reference

```yaml
server:
  port: 8080

spring:
  application:
    name: my-diary-api

  datasource:
    url: jdbc:postgresql://localhost:5432/mydiary
    username: mydiary_user
    password: mydiary_pass_2026
    driver-class-name: org.postgresql.Driver
    hikari:
      maximum-pool-size: 10
      minimum-idle: 2
      connection-timeout: 30000
      idle-timeout: 600000
      max-lifetime: 1800000

  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: true
    properties:
      hibernate:
        format_sql: true
        dialect: org.hibernate.dialect.PostgreSQLDialect

  flyway:
    enabled: true
    locations: classpath:db/migration
    baseline-on-migrate: true
    validate-on-migrate: true

logging:
  level:
    root: INFO
    com.mydiary: DEBUG
    org.springframework.security: DEBUG
    org.flywaydb: DEBUG
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} - %msg%n"
```

---

## Current Project Status

| Item                            | Status         |
| ------------------------------- | -------------- |
| Spring Boot project created     | ✅ Done        |
| application.yml configured      | ✅ Done        |
| Database connection configured  | ✅ Done        |
| Connection pool configured      | ✅ Done        |
| JPA and Hibernate configured    | ✅ Done        |
| Flyway configured               | ✅ Done        |
| Logging configured              | ✅ Done        |
| Flyway migration files created  | ⏳ Next step   |
| Application starts successfully | ⏳ Coming soon |

---

## What Comes Next

**Next Step: Flyway Migration Files**
Write the 5 SQL migration files that create all database tables.
When the application starts for the first time Flyway will run
these files automatically and all 5 tables will appear in pgAdmin.
