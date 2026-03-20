# ADR-011: DTOs, AuthService & AuthController

### Interview-Ready Documentation

**Date:** 2026-03-06
**Status:** Accepted
**Files:** `dto/RegisterRequest.java`, `dto/LoginRequest.java`, `dto/AuthResponse.java`, `service/AuthService.java`, `controller/AuthController.java`

---

## The Architecture — Why These Three Layers Exist

Every HTTP request to our API flows through exactly three layers:

```
HTTP Request arrives
        ↓
┌─────────────────────────────────┐
│         CONTROLLER LAYER        │
│  AuthController                 │
│  Job: Handle HTTP               │
│  Knows about: status codes,     │
│  request/response bodies, URLs  │
│  Does NOT know: business rules  │
└──────────────┬──────────────────┘
               │ calls
┌──────────────▼──────────────────┐
│          SERVICE LAYER          │
│  AuthService                    │
│  Job: Business logic            │
│  Knows about: validation rules, │
│  password hashing, token gen    │
│  Does NOT know: HTTP            │
└──────────────┬──────────────────┘
               │ calls
┌──────────────▼──────────────────┐
│        REPOSITORY LAYER         │
│  UserRepository                 │
│  Job: Database operations       │
│  Knows about: SQL, JPA          │
│  Does NOT know: HTTP or rules   │
└─────────────────────────────────┘
```

**Interview question: Why separate these layers? Why not put everything in the controller?**

```
Single Responsibility Principle (S in SOLID):
  Each class has ONE reason to change.

  Controller changes when: HTTP protocol changes (new status codes,
                           new headers, new URL structure)
  Service changes when:    Business rules change (new validation,
                           new password policy, new token format)
  Repository changes when: Database changes (new query, new table)

  If all code is in one class:
    Changing business rules might break HTTP handling
    Changing the database might break business logic
    Testing is impossible without a running HTTP server
    AND a real database simultaneously

Testability:
  Service layer can be tested with mock repositories
  No HTTP server needed to test business logic
  No database needed to test HTTP handling

Real world impact:
  Teams can work on layers independently
  A frontend developer changes the API contract (controller)
  A backend developer changes business rules (service)
  A DBA changes the database (repository)
  Zero conflicts between these changes
```

---

## Part 1: DTOs — Interview Deep Dive

### Interview Question: What is a DTO and Why Not Return the Entity Directly?

```
DTO = Data Transfer Object
A simple class whose only job is carrying data between layers.
No business logic, no database annotations, just data.

Why not return User entity directly from the API:

Security problem:
  User entity contains passwordHash field
  Returning entity directly:
  {
    "id": "550e8400...",
    "email": "satyam@example.com",
    "passwordHash": "$2a$10$abc...",  ← EXPOSED TO INTERNET
    "username": "satyam_dev",
    "isActive": true,
    "createdAt": "2026-03-06T09:00:00"
  }

  Even though bcrypt hashes cannot be reversed easily,
  exposing them is unnecessary risk.
  Security principle: never expose more than needed.

Coupling problem:
  Entity structure is tied to database schema.
  If you add a database column (e.g. lastLoginIp),
  it immediately appears in your API response.
  API contract should be explicitly controlled.

Versioning problem:
  Database schema changes independently of API contract.
  With entities: every DB change affects the API.
  With DTOs: you explicitly control what the API exposes.

DTO solution:
  {
    "token": "eyJhbGc...",
    "userId": "550e8400...",
    "username": "satyam_dev",
    "avatarEmoji": "🌸"
  }
  Only what the client actually needs.
  Nothing more.
```

---

### RegisterRequest.java — Complete Explanation

```java
@Data
public class RegisterRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be valid")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Password must be at least 8 characters")
    private String password;

    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    private String username;

    private String avatarEmoji = "🌸";
}
```

**Interview question: What is Bean Validation and how does it work in Spring?**

```
Bean Validation (Jakarta Validation) is a Java standard
(JSR-380) for declaring validation constraints using annotations.

How it works:
  1. Client sends POST /api/v1/auth/register with JSON body
  2. Spring reads JSON and creates RegisterRequest object
  3. Controller has @Valid on the parameter
  4. Spring Boot triggers the Bean Validation framework
  5. Framework checks every annotated field
  6. Any violation → Spring returns 400 Bad Request automatically
     with details of which fields failed and why
  7. Controller method NEVER runs if validation fails

Validation annotations used:
  @NotBlank  → not null, not empty string "", not whitespace "   "
  @NotNull   → not null (but empty string is allowed)
  @NotEmpty  → not null, not empty (but whitespace is allowed)
  @Email     → must contain @ and valid domain format
  @Size      → string length constraints
  @Min/@Max  → numeric value constraints
  @Pattern   → regex pattern matching

Without Bean Validation (manual approach):
  if (request.getEmail() == null || request.getEmail().isBlank()) {
      return ResponseEntity.badRequest().body("Email required");
  }
  if (!request.getEmail().contains("@")) {
      return ResponseEntity.badRequest().body("Invalid email");
  }
  // 20 more lines of manual checks...

With Bean Validation:
  @NotBlank @Email private String email;
  // Done. Spring handles the rest.
```

**Interview question: What is the difference between @NotNull, @NotEmpty, and @NotBlank?**

```
@NotNull:
  Fails only if value is null
  Passes: "", "   ", "hello"
  Fails:  null

@NotEmpty:
  Fails if null OR empty string
  Passes: "   " (whitespace), "hello"
  Fails:  null, ""

@NotBlank:
  Fails if null OR empty OR only whitespace
  Passes: "hello", "  hello  "
  Fails:  null, "", "   "

For user input fields like email and username:
  @NotBlank is almost always the right choice
  Users cannot register with a blank username
  A username of "   " (spaces) should also be rejected
```

---

### AuthResponse.java — Complete Explanation

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
    private String token;
    private UUID userId;
    private String username;
    private String avatarEmoji;
}
```

**Interview question: Why does AuthResponse need all three Lombok annotations but RegisterRequest only needs @Data?**

```
AuthResponse:
  @Data              → getters so Jackson can serialise fields to JSON
  @AllArgsConstructor→ we create it manually in service:
                       new AuthResponse(token, id, username, emoji)
  @NoArgsConstructor → Jackson needs empty constructor for deserialisation
                       (if AuthResponse were ever received as input)

RegisterRequest:
  @Data only → getters for Jackson + setters for Jackson to populate fields
  @NoArgsConstructor not needed explicitly because:
    When @Data is present without @AllArgsConstructor,
    Lombok does not generate an all-args constructor
    Java automatically provides a no-args constructor
    Jackson uses it to create the object then calls setters

  If we added @AllArgsConstructor to RegisterRequest:
    Java no longer auto-provides no-args constructor
    We would also need @NoArgsConstructor explicitly

Lesson: @AllArgsConstructor removes Java's automatic no-args constructor.
        Always add @NoArgsConstructor alongside @AllArgsConstructor.
```

---

## Part 2: AuthService.java — Interview Deep Dive

### Interview Question: What is the @Service annotation doing beyond marking a bean?

```
@Service is a specialisation of @Component.
Functionally: registers the class as a Spring bean (same as @Component).
Semantically: communicates this class contains business logic.

Spring does not add special behaviour to @Service currently
(unlike @Repository which adds exception translation).

But using @Service:
  Makes code self-documenting — layer is clear
  Future Spring versions may add behaviour (like @Repository did)
  AOP (Aspect-Oriented Programming) can target @Service specifically
    Example: log all service method calls automatically
    Example: apply @Transactional to all service methods via AOP

If you forget @Service:
  Spring does not register the class as a bean
  Any class trying to inject it gets:
  "No qualifying bean of type 'AuthService' available"
  UnsatisfiedDependencyException at startup
```

### Register Method — Full Interview Explanation

```java
public AuthResponse register(RegisterRequest request) {

    if (userRepository.existsByEmail(request.getEmail())) {
        throw new RuntimeException("Email already registered");
    }

    if (userRepository.existsByUsername(request.getUsername())) {
        throw new RuntimeException("Username already taken");
    }

    User user = new User();
    user.setEmail(request.getEmail());
    user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
    user.setUsername(request.getUsername());
    user.setAvatarEmoji(request.getAvatarEmoji());
    user.setIsActive(true);

    User savedUser = userRepository.save(user);
    String token = jwtService.generateToken(savedUser.getEmail());

    return new AuthResponse(
            token,
            savedUser.getId(),
            savedUser.getUsername(),
            savedUser.getAvatarEmoji()
    );
}
```

**Interview question: Why check email AND username separately instead of in one query?**

```
We need specific error messages for each:
  "Email already registered" → user should try login or different email
  "Username already taken"   → user should try a different username

One combined query cannot give specific feedback:
  SELECT EXISTS(WHERE email=? OR username=?) → true
  But we do not know WHICH one caused the conflict

Two separate queries give actionable feedback:
  existsByEmail → true  → tell user specifically about the email
  existsByUsername → true → tell user specifically about the username

Performance consideration:
  Two queries instead of one seems less efficient
  But: most registrations succeed (both return false quickly)
  The existsBy queries are extremely fast (indexed columns)
  The cost is negligible
```

**Interview question: What would you use @Transactional for here?**

```
Current register() method has two operations:
  1. userRepository.save(user) → INSERT into database
  2. jwtService.generateToken() → generate JWT (no database)

If save() succeeds but generateToken() fails:
  User exists in database
  But client got an error
  User tries to register again → "Email already registered"
  User is stuck — cannot register, cannot login

With @Transactional:
  Both operations are wrapped in one database transaction
  If ANYTHING fails → entire transaction rolls back
  save() is rolled back → user does NOT exist in database
  User can try again

BUT: generateToken() does not touch the database
     @Transactional only rolls back database operations
     So in this specific case @Transactional does not help here

When @Transactional would definitely help:
  If register() also created a user_streaks record
  save(user) succeeds → save(streakRecord) fails
  Without @Transactional: user exists, streak does not
  With @Transactional: both rolled back, clean state

Future improvement:
  @Transactional on register() when we add streak creation
  Every multi-step database operation should be transactional
```

### Login Method — Security Analysis

```java
public AuthResponse login(LoginRequest request) {

    User user = userRepository.findByEmail(request.getEmail())
            .orElseThrow(() -> new RuntimeException("Invalid credentials"));

    if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
        throw new RuntimeException("Invalid credentials");
    }

    if (!user.getIsActive()) {
        throw new RuntimeException("Account is deactivated");
    }

    String token = jwtService.generateToken(user.getEmail());
    return new AuthResponse(token, user.getId(),
            user.getUsername(), user.getAvatarEmoji());
}
```

**Interview question: Why use the same error message "Invalid credentials" for both failures?**

```
This is called credential enumeration protection.

If we gave specific errors:
  "Email not found" → attacker knows this email is NOT registered
  "Wrong password"  → attacker knows this email IS registered
                       can now target this email specifically
                       can attempt brute force on the password
                       can use in spear phishing ("we know you have an account")

With "Invalid credentials" for both:
  Attacker sends 1000 emails trying to find registered users
  Every response is "Invalid credentials"
  Cannot distinguish found from not found
  Enumeration attack is useless

Real world:
  GitHub, Google, every major platform uses this pattern
  OWASP recommends this as a security best practice
  Some regulations (PCI-DSS) require it

The isActive check gives specific message:
  "Account is deactivated" is safe to be specific about
  Attacker already knows the email is registered (they got past step 1)
  Being specific here helps the legitimate user understand their situation
```

**Interview question: How does passwordEncoder.matches() work without knowing the original salt?**

```
BCrypt hash structure:
  $2a$10$N9qo8uLOickgx2ZMRZoMyeIjKim...
  │   │  │           │
  │   │  └── salt (22 chars, embedded IN the hash)
  │   └── cost factor
  └── BCrypt version

The salt is embedded inside the hash string itself.
No need to store it separately.

passwordEncoder.matches("MyPassword123!", "$2a$10$N9qo8uLOickgx2ZMRZoMye..."):
  1. Extract salt from hash string
  2. Apply BCrypt to "MyPassword123!" using that same salt
  3. Compare result to stored hash
  4. Match → return true, no match → return false

This is why BCrypt is so elegant:
  Store one string (the hash)
  That string contains everything needed for verification
  No separate salt column needed in the database
```

---

## Part 3: AuthController.java — Interview Deep Dive

### Interview Question: What is @RestController and how is it different from @Controller?

```
@Controller (traditional Spring MVC):
  Returns view names (templates like Thymeleaf, JSP)
  Used for server-side rendered web applications

  @Controller
  public String homepage() {
      return "index"; // looks for templates/index.html
  }

@ResponseBody (additional annotation):
  Tells Spring: write return value directly to HTTP response
  Do not look for a template — serialise to JSON

@RestController = @Controller + @ResponseBody:
  Every method automatically serialises return value to JSON
  Used for REST APIs

  @RestController
  public AuthResponse register() {
      return new AuthResponse(...); // serialised to JSON automatically
  }

When to use which:
  Building a REST API → @RestController
  Server-side rendering (Thymeleaf/JSP) → @Controller
  Mixed (some endpoints return views, some return JSON) →
    @Controller with @ResponseBody on specific methods
```

### Interview Question: What is ResponseEntity and when should you use it?

```
Without ResponseEntity:
  @PostMapping("/register")
  public AuthResponse register(...) {
      return authService.register(request);
  }

  Spring automatically returns: 200 OK
  You have no control over the status code

With ResponseEntity:
  @PostMapping("/register")
  public ResponseEntity<AuthResponse> register(...) {
      AuthResponse response = authService.register(request);
      return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  You control: status code, headers, body

HTTP status code semantics (why they matter):
  200 OK         → request succeeded, returning data
  201 Created    → request succeeded, NEW resource was created
  204 No Content → request succeeded, nothing to return
  400 Bad Request→ client sent invalid data
  401 Unauthorized → not authenticated
  403 Forbidden  → authenticated but not authorised
  404 Not Found  → resource does not exist
  409 Conflict   → resource already exists (duplicate)
  500 Server Error → something broke on our end

Using correct status codes:
  Clients (React, mobile apps) make decisions based on status codes
  201 → "show success message, user was created"
  409 → "show 'email already taken' error"
  401 → "redirect to login page"

  If everything returns 200, clients cannot handle errors correctly
```

### Interview Question: What is the @RequestMapping URL versioning strategy?

```java
@RequestMapping("/api/v1/auth")
```

```
Why /api/?
  Clearly identifies these as API endpoints
  Distinguishes from any static file serving
  Common convention across all companies

Why /v1/?
  API versioning — critical for production APIs

  Problem without versioning:
    Mobile app v1.0 uses: GET /api/entries
    You change the response format: entries → diaryEntries
    Mobile app v1.0 breaks for all existing users
    They must update immediately or the app stops working

  Solution with versioning:
    Mobile app v1.0 uses: GET /api/v1/entries
    New format: GET /api/v2/entries
    v1 continues working for existing users
    v2 available for new users and updated apps
    You control when to deprecate v1

  Versioning strategies:
    URL versioning:    /api/v1/entries  ← our choice, most common
    Header versioning: Accept: application/vnd.api+json;version=1
    Query param:       /api/entries?version=1

  URL versioning is most visible and easiest to test in Postman.
  Industry standard for public-facing REST APIs.
```

---

## Common Problems & Solutions

### Problem 1: Missing @Service Annotation

```
Error:
  UnsatisfiedDependencyException: No qualifying bean of type
  'com.mydiary.api.service.AuthService' available

Root cause:
  @Service annotation missing from AuthService class
  Spring scans for stereotype annotations at startup
  Without @Service → class not registered as a Spring bean
  AuthController asks Spring for AuthService → not found → crash

Fix:
  Add @Service above the AuthService class declaration
  Ensure import: import org.springframework.stereotype.Service;
  Rebuild and restart

Lesson learned from our project:
  This exact error occurred during development
  Quick to fix once you understand Spring's bean scanning
  Check stereotype annotations first when seeing this error
```

### Problem 2: Lombok Methods Not Found (Red Errors in IDE)

```
Error in IDE:
  Cannot resolve method 'getEmail()'
  Cannot resolve method 'setPasswordHash()'

Root cause:
  IntelliJ annotation processing not enabled
  Lombok uses annotation processing to generate code at compile time
  Without it enabled, IntelliJ does not see the generated methods

Fix:
  File → Settings → Build, Execution, Deployment
  → Compiler → Annotation Processors
  → Enable annotation processing ✅ (check the box)
  → Apply → OK
  → Build → Rebuild Project

Why this happens:
  Lombok generates methods during compilation
  Not during editing
  IntelliJ must be told to run annotation processors
  during the build phase to see Lombok-generated code

This is a one-time setup per IntelliJ installation.
Every new machine you work on needs this configured.
```

### Problem 3: 403 Forbidden Instead of 401 Unauthorized

```
Symptom:
  Making request without token → getting 403 instead of 401

Cause:
  403 Forbidden = authenticated but not authorised
  401 Unauthorized = not authenticated

  Spring Security sometimes returns 403 when CSRF is involved
  or when the endpoint exists but access is denied

Fix options:
  1. Ensure CSRF is disabled in SecurityConfig
  2. Add custom AuthenticationEntryPoint for cleaner 401 responses

  Future improvement:
  @Bean
  public AuthenticationEntryPoint authenticationEntryPoint() {
      return (request, response, ex) -> {
          response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
      };
  }
```

### Problem 4: 500 Instead of 409 For Duplicate Email

```
Current behaviour:
  Register with existing email → 500 Internal Server Error

Why this happens:
  AuthService throws RuntimeException
  Spring has no handler for RuntimeException → returns 500

Planned fix (future session):
  1. Create custom exception:
     public class EmailAlreadyExistsException extends RuntimeException {}

  2. Create global exception handler:
     @RestControllerAdvice
     public class GlobalExceptionHandler {
         @ExceptionHandler(EmailAlreadyExistsException.class)
         public ResponseEntity<ErrorResponse> handleEmailExists(...) {
             return ResponseEntity.status(409).body(new ErrorResponse("Email taken"));
         }
     }

  3. Throw custom exception in service:
     throw new EmailAlreadyExistsException("Email already registered");

  Result: 409 Conflict with proper error response
```

---

## Interview Questions Summary

**Q: Explain the full journey of a registration request**

```
1. Client sends POST /api/v1/auth/register with JSON body
2. JwtAuthFilter: no Authorization header → passes through
3. SecurityConfig: /api/v1/auth/** → permitAll() → allows
4. Spring reads JSON → creates RegisterRequest object
5. @Valid triggers Bean Validation on RegisterRequest
6. Validation passes → AuthController.register() called
7. AuthController delegates to AuthService.register()
8. AuthService: existsByEmail → false → continue
9. AuthService: existsByUsername → false → continue
10. AuthService: creates User, BCrypt hashes password
11. AuthService: userRepository.save(user) → INSERT
12. AuthService: generateToken(email) → JWT string
13. AuthService: returns AuthResponse DTO
14. AuthController: ResponseEntity 201 Created + body
15. Spring: serialises AuthResponse to JSON
16. Client receives: 201 + {token, userId, username, emoji}
```

**Q: What SOLID principles are used in this architecture?**

```
S - Single Responsibility:
    Controller handles HTTP, Service handles logic, Repository handles DB

O - Open/Closed:
    Add new endpoints without modifying existing ones
    Add new DTOs without changing entities

D - Dependency Inversion:
    Controller depends on AuthService interface, not concrete class
    Service depends on UserRepository interface
    Spring injects the implementations
```

**Q: How would you add email verification to registration?**

```
1. Add isEmailVerified boolean column to users table (new Flyway migration)
2. On register: set isEmailVerified = false
3. Generate verification token (UUID stored in new email_verifications table)
4. Send email with link: /api/v1/auth/verify?token=xxx
5. New endpoint: GET /api/v1/auth/verify
   Find token in DB → set user.isEmailVerified = true → delete token
6. On login: check isEmailVerified → throw "Please verify your email"

This is how every professional platform handles email verification.
The architecture supports this cleanly — add to service, add endpoint,
no changes to existing controller or security config needed.
```
