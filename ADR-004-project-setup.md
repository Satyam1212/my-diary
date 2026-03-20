# ADR-004: Project Setup & Dependencies

**Date:** 2026-03-01
**Status:** Accepted
**Role:** Solution Architect + Backend Developer
**Project Root:** D:\my-diary

---

## What This Document Covers

This is the official Developer Onboarding Guide for My Diary backend.
Any developer joining this project should be able to follow this document
from top to bottom and have a fully working local environment — without
asking anyone for help. If they cannot, this document needs to be updated.

---

## Prerequisites — What You Need Before Starting

| Tool           | Version                  | Purpose                 | How to Verify      |
| -------------- | ------------------------ | ----------------------- | ------------------ |
| Java JDK       | 21 or higher             | Runs our Java code      | `java --version`   |
| IntelliJ IDEA  | Community Edition (free) | Our IDE                 | Open the app       |
| Git            | Any recent version       | Version control         | `git --version`    |
| Docker Desktop | Any recent version       | Runs PostgreSQL locally | `docker --version` |
| Maven          | Bundled with project     | Builds the project      | `mvnw --version`   |

> **Note on Maven:** We do not need Maven installed separately on the machine.
> Spring Boot projects include a Maven Wrapper (`mvnw.cmd` on Windows).
> This is a small script that downloads and uses the correct Maven version
> automatically. This guarantees every developer uses the exact same
> Maven version — no "works on my machine" problems.

---

## Step 1 — Generate the Project

We use the official Spring Initializr website to generate the project skeleton.
This is the industry standard approach used by developers worldwide.

**URL:** https://start.spring.io

### Form Configuration

| Field        | Value                 | Why                                                            |
| ------------ | --------------------- | -------------------------------------------------------------- |
| Project      | Maven                 | Our build tool — manages dependencies and builds the JAR file  |
| Language     | Java                  | Our chosen backend language                                    |
| Spring Boot  | 3.2.x (latest stable) | Always choose latest stable, never SNAPSHOT versions           |
| Group        | com.mydiary           | Reverse domain naming convention — identifies our organisation |
| Artifact     | api                   | The name of what this module produces                          |
| Name         | api                   | Display name of the project                                    |
| Description  | My Diary Backend API  | Human readable description                                     |
| Package name | com.mydiary.api       | The root Java package — auto-filled from Group + Artifact      |
| Packaging    | Jar                   | Packages the app into a single executable file                 |
| Java         | 21                    | Must match the JDK version installed on your machine           |

> **Why `com.mydiary` as Group?**
> Java package naming follows reverse domain convention.
> If our website were mydiary.com, the package would be com.mydiary.
> This guarantees package names are globally unique across all Java projects
> in the world. Even if another company has a class called `UserService`,
> ours is `com.mydiary.api.service.UserService` — completely different.

---

## Step 2 — Dependencies Added

On the Spring Initializr website we clicked **ADD DEPENDENCIES** and added
the following 8 dependencies. Each one is explained in full below.

---

### 1. Spring Web

**Category:** Web

**What it does:**
Enables our application to receive and respond to HTTP requests.
Without this, Spring Boot cannot create REST API endpoints.

**What it gives us:**

- `@RestController` — marks a class as an API controller
- `@GetMapping`, `@PostMapping`, `@PatchMapping`, `@DeleteMapping` — maps URLs to Java methods
- Embedded Tomcat server — we do not need to install a separate web server.
  Spring Boot starts one inside the application automatically on port 8080.

**Real world analogy:**
Think of this as the front door of our application.
Without it, no HTTP requests can get in.

---

### 2. Spring Data JPA

**Category:** SQL

**What it does:**
JPA stands for Java Persistence API. It is the standard way Java
applications talk to relational databases. Spring Data JPA sits on top
of JPA and makes it even easier — it can automatically generate
database queries from method names.

**What it gives us:**

- `@Entity` — marks a Java class as a database table
- `@Column`, `@Id`, `@GeneratedValue` — maps Java fields to database columns
- `JpaRepository` — interface we extend to get free CRUD operations:
  `save()`, `findById()`, `findAll()`, `delete()` — all without writing SQL

**Example of what Spring Data JPA does automatically:**

```java
// We write this interface:
public interface EntryRepository extends JpaRepository<DiaryEntry, UUID> {
    List<DiaryEntry> findByUserIdOrderByEntryDateDesc(UUID userId);
}

// Spring Data JPA reads the method name and generates this SQL automatically:
// SELECT * FROM diary_entries WHERE user_id = ? ORDER BY entry_date DESC
// We write zero SQL. The method name IS the query.
```

**Real world analogy:**
Instead of writing letters to the database yourself,
JPA is a translator that writes them for you.

---

### 3. Spring Security

**Category:** Security

**What it does:**
Handles all security concerns — authentication (who are you?) and
authorisation (what are you allowed to do?). By default, when you add
Spring Security, EVERY endpoint in your application is locked.
You then explicitly open the ones that should be public.

**What it gives us:**

- Endpoint protection — routes require a valid JWT token by default
- Password encoding — `BCryptPasswordEncoder` hashes passwords securely
- Security filter chain — every request passes through a security check
  before reaching your controller

**Why default-locked is the right approach:**
If we defaulted to everything open and forgot to lock a sensitive route,
user data would be exposed. By defaulting to locked, forgetting to open
a route just means the feature doesn't work — far safer than a data leak.

**Real world analogy:**
Spring Security is the security guard at the building entrance.
Everyone must show ID (JWT token) before entering.
Some rooms (login, register) are in the lobby — no ID needed.
All other rooms require ID.

---

### 4. PostgreSQL Driver

**Category:** SQL

**What it does:**
The actual connector between Java and PostgreSQL database.
Spring Data JPA knows how to speak "database language" generically.
The PostgreSQL Driver is the specific adapter for PostgreSQL.

**Important:**
You need BOTH Spring Data JPA AND the PostgreSQL Driver.
JPA is the framework. The driver is the specific database connector.
If you only had JPA without the driver, Java would not know how to
connect to PostgreSQL specifically.

**Real world analogy:**
JPA is a universal remote control.
The PostgreSQL Driver is the specific batteries that make it work
with your particular TV (PostgreSQL).

---

### 5. Lombok

**Category:** Developer Tools

**What it does:**
Eliminates boilerplate Java code using annotations.
In standard Java, every class needs getters, setters, constructors,
equals(), hashCode(), and toString() written manually.
Lombok generates all of this automatically at compile time.

**Without Lombok — 40+ lines for a simple class:**

```java
public class DiaryEntry {
    private UUID id;
    private String title;
    private String body;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    // constructor, equals(), hashCode(), toString()... 30 more lines
}
```

**With Lombok — 8 lines, same result:**

```java
@Data                  // generates getters, setters, equals, hashCode, toString
@NoArgsConstructor     // generates empty constructor
@AllArgsConstructor    // generates constructor with all fields
public class DiaryEntry {
    private UUID id;
    private String title;
    private String body;
}
```

**Real world analogy:**
Lombok is autocomplete on steroids.
It writes the boring repetitive parts so you focus on the important logic.

---

### 6. Validation

**Category:** I/O

**What it does:**
Provides annotations to validate incoming request data automatically.
Instead of writing manual if-statements to check every field,
you annotate the field and Spring validates it before your code even runs.

**What it gives us:**

```java
@NotBlank(message = "Body cannot be empty")
@Size(max = 50000, message = "Entry too long")
private String body;

@Email(message = "Invalid email format")
@NotNull
private String email;

@Size(min = 8, message = "Password must be at least 8 characters")
private String password;
```

**How it works:**
When a POST request arrives, Spring reads the annotations and validates
the data before calling your method. If validation fails, Spring
automatically returns a 400 Bad Request with the error messages.
Your business logic never even runs — it's protected.

**Real world analogy:**
Validation is the form checker at a government office.
Before your application reaches the officer (your code),
a clerk checks every field is filled in correctly.
Incomplete forms never reach the officer's desk.

---

### 7. Spring Boot DevTools

**Category:** Developer Tools

**What it does:**
Automatically restarts the Spring Boot application whenever you
save changes to a Java file. Without this, you would need to manually
stop the server and restart it every single time you change code.

**Additional features:**

- LiveReload — can automatically refresh the browser on changes
- Disabled caching during development so changes are always reflected
- Automatically disabled in production — it detects the environment

**Important:**
DevTools is a development-only tool. When you build the final JAR
for production, DevTools is automatically excluded from the build.
It never goes to production.

**Real world analogy:**
DevTools is like having someone restart your car engine for you
every time you make a change — you just save and it's ready.

---

### 8. Flyway Migration

**Category:** SQL

**What it does:**
Manages database schema changes in a safe, versioned, and repeatable way.
Instead of manually running SQL scripts or changing tables directly,
every database change is written as a numbered SQL file.
Flyway runs these files in order and tracks which ones have already run.

**How it works:**

```
src/main/resources/db/migration/
├── V1__create_users_table.sql
├── V2__create_diary_entries_table.sql
├── V3__create_reactions_table.sql
├── V4__add_word_count_to_entries.sql
```

When the application starts, Flyway checks which migration files
have already been applied and runs only the new ones.
This means:

- Every developer's local database is identical
- Production database changes are automated and safe
- You always know exactly what version the database schema is at
- Rolling back is possible by writing a new migration

**Without Flyway (the wrong way):**
Developer A changes a table directly on their machine.
Developer B's machine still has the old table structure.
Code works on A's machine, breaks on B's machine.
Production deployment requires someone to manually remember
to run SQL scripts. Someone forgets. Production breaks.

**With Flyway (the right way):**
Migration file is committed to Git.
Every developer's machine runs it automatically on next startup.
Production runs it automatically on next deployment.
Nobody forgets anything. Everything is versioned and tracked.

**Real world analogy:**
Flyway is like Git, but for your database structure.
Every change is recorded, versioned, and applied consistently everywhere.

---

## Step 3 — Download and Extract

1. Click **GENERATE** on start.spring.io
2. A file called `api.zip` downloads to your Downloads folder
3. Right click `api.zip` → **Extract All**
4. Extract to `D:\my-diary\backend\`

**Result:**

```
D:\my-diary\
├── backend\
│   └── api\
│       ├── src\
│       │   ├── main\
│       │   │   ├── java\com\mydiary\api\
│       │   │   │   └── ApiApplication.java
│       │   │   └── resources\
│       │   │       └── application.properties
│       │   └── test\
│       │       └── java\com\mydiary\api\
│       │           └── ApiApplicationTests.java
│       ├── mvnw
│       ├── mvnw.cmd
│       └── pom.xml
├── ADR-001-tech-stack.md
├── ADR-002-database-schema.md
├── ADR-003-api-contract.md
└── ADR-004-project-setup.md
```

---

## Step 4 — Open in IntelliJ IDEA

1. Open IntelliJ IDEA Community Edition
2. Click **Open** on the welcome screen
3. Navigate to `D:\my-diary\backend\api`
4. Select the `api` folder → click **OK**
5. Click **Trust Project** when prompted
6. Click **Load** when IntelliJ detects the Maven project
7. Wait 2-3 minutes for dependencies to download
8. Press `Ctrl + Alt + Shift + S` to open Project Structure
9. Confirm **Project SDK** shows **Java 21**

---

## Step 5 — Verify Setup Is Correct

Open `ApiApplication.java`. It should look exactly like this:

```java
package com.mydiary.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiApplication.class, args);
    }

}
```

**What each line means:**

| Line                                                | Meaning                                                                                                                                                                                      |
| --------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `package com.mydiary.api`                           | Declares which package this file belongs to. Every Java file starts with this.                                                                                                               |
| `@SpringBootApplication`                            | One annotation that does three things: enables component scanning (finds all your classes), enables auto-configuration (sets up Spring automatically), marks this as the configuration class |
| `public static void main(String[] args)`            | The entry point. When you run the application, Java starts here.                                                                                                                             |
| `SpringApplication.run(ApiApplication.class, args)` | Hands control to Spring Boot. Spring takes over, starts the embedded Tomcat server, scans all classes, wires everything together.                                                            |

---

## Step 6 — Verify No Errors

Check these three things in IntelliJ:

| Check                     | Where to Look                        | Expected Result           |
| ------------------------- | ------------------------------------ | ------------------------- |
| No red underlines         | In any Java file                     | No errors                 |
| Maven dependencies loaded | Right sidebar → Maven tab            | All 8 dependencies listed |
| Java version correct      | Project Structure (Ctrl+Alt+Shift+S) | Java 21                   |

---

## Current Project Status

| Item                         | Status         |
| ---------------------------- | -------------- |
| Spring Boot project created  | ✅ Done        |
| All 8 dependencies added     | ✅ Done        |
| Java 21 configured           | ✅ Done        |
| Project opens with no errors | ✅ Done        |
| Database connected           | ⏳ Next step   |
| First endpoint created       | ⏳ Coming soon |

---

## What Comes Next

**Next Step: Docker + PostgreSQL Setup**
We will use Docker to run a PostgreSQL database locally.
This means we do not install PostgreSQL directly on the machine —
it runs in an isolated container. Every developer gets an identical
database environment with one command.
