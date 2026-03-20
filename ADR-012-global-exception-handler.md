# ADR-012: Global Exception Handling

### Interview-Ready Documentation

**Date:** 2026-03-06
**Status:** Accepted
**Files Created:**

- `com.mydiary.api.exception.GlobalExceptionHandler.java`
- `com.mydiary.api.exception.EmailAlreadyExistsException.java`
- `com.mydiary.api.exception.UsernameAlreadyExistsException.java`
- `com.mydiary.api.exception.InvalidCredentialsException.java`

---

## The Problem — Why We Needed This

Before `GlobalExceptionHandler` existed, this is what happened when
a duplicate registration was attempted:

```
POST /api/v1/auth/register (same email twice)
        ↓
AuthService:
  userRepository.existsByEmail(email) → true
  throw new RuntimeException("Email already registered")
        ↓
Spring Security has no handler for RuntimeException
        ↓
Spring internally forwards request to GET /error
(Spring's built-in error endpoint)
        ↓
GET /error hits the security filter chain again
        ↓
SecurityConfig: anyRequest().authenticated()
  GET /error is NOT in /api/v1/auth/**
  Requires authentication
  No token present
        ↓
403 Forbidden returned to client
        ↓
"Email already registered" message lost forever
Client has no idea what went wrong
```

This is a critical problem:

- The error message was thrown correctly in the service
- But Spring's internal redirect to `/error` swallowed it
- The client received a meaningless 403 with no explanation
- Debugging this without understanding Spring internals is very confusing

---

## The Solution — @RestControllerAdvice

`GlobalExceptionHandler` with `@RestControllerAdvice` intercepts
exceptions BEFORE Spring redirects to `/error`:

```
POST /api/v1/auth/register (same email twice)
        ↓
AuthService throws RuntimeException("Email already registered")
        ↓
@RestControllerAdvice intercepts IMMEDIATELY
Before Spring can redirect to /error
        ↓
GlobalExceptionHandler.handleEmailExists() runs
        ↓
Returns JSON directly to client:
{
    "timestamp": "2026-03-06T12:31:04",
    "error": "Email already registered",
    "status": 409
}
        ↓
Never reaches /error endpoint
Never hits security filter chain again
Client receives meaningful response ✅
```

**Key insight for interviews:**
`@RestControllerAdvice` is not just about pretty error messages.
Without it, Spring swallows your exceptions entirely and returns
a cryptic 403 or 500 that reveals nothing to the client.
Every production Spring application MUST have a global exception handler.

---

## Interview Question: What is @RestControllerAdvice and how does it work?

```
@RestControllerAdvice is a combination of:
  @ControllerAdvice  → applies to all controllers globally
  @ResponseBody      → return values serialised to JSON

Without @RestControllerAdvice:
  Each controller handles its own exceptions
  Leads to duplicated try/catch blocks everywhere
  Inconsistent error response formats
  Controllers become bloated with error handling code

With @RestControllerAdvice:
  One class handles ALL exceptions from ALL controllers
  Consistent error format across the entire API
  Controllers stay clean — only happy path code
  Single place to change error handling behaviour

How Spring finds it:
  @RestControllerAdvice is a @Component internally
  Spring scans and registers it as a bean at startup
  When any controller throws an exception:
    Spring checks: does @RestControllerAdvice handle this?
    Yes → run the handler, return its response
    No → fall through to Spring's default error handling (/error)
```

---

## Interview Question: What is the difference between @ControllerAdvice and @RestControllerAdvice?

```
@ControllerAdvice:
  Works with @Controller (server-side rendering)
  Returns view names or ResponseEntity
  Used when mixing MVC views and REST endpoints

@RestControllerAdvice:
  = @ControllerAdvice + @ResponseBody
  Return values automatically serialised to JSON
  Used for pure REST APIs ← our case

Rule: Building a REST API → always use @RestControllerAdvice
```

---

## Interview Question: What is @ExceptionHandler and how does Spring match exceptions?

```java
@ExceptionHandler(EmailAlreadyExistsException.class)
public ResponseEntity<Map<String, Object>> handleEmailExists(
        EmailAlreadyExistsException ex) {
    return buildError(ex.getMessage(), 409, HttpStatus.CONFLICT);
}
```

```
@ExceptionHandler(EmailAlreadyExistsException.class)
  Tells Spring: "When EmailAlreadyExistsException is thrown
                anywhere in any controller or service,
                call this method"

Spring's exception matching algorithm:
  Exception thrown: EmailAlreadyExistsException
  Spring checks all @ExceptionHandler annotations
  Looks for exact match first
  Then looks for parent class matches
  Most specific match wins

Example with class hierarchy:
  EmailAlreadyExistsException extends RuntimeException
  RuntimeException extends Exception

  @ExceptionHandler(EmailAlreadyExistsException.class) → most specific → wins
  @ExceptionHandler(RuntimeException.class) → less specific → fallback
  @ExceptionHandler(Exception.class) → least specific → last resort

This is why order of handlers does not matter —
Spring always picks the most specific matching handler.
```

---

## Why RuntimeException Handler Returns 500 (Not 409)

```java
// Last resort handler:
@ExceptionHandler(RuntimeException.class)
public ResponseEntity<Map<String, Object>> handleGenericException(
        RuntimeException ex) {
    return buildError("An unexpected error occurred", 500,
            HttpStatus.INTERNAL_SERVER_ERROR);
}
```

```
This handler catches any RuntimeException NOT caught by
a more specific handler above it.

If EmailAlreadyExistsException is thrown:
  @ExceptionHandler(EmailAlreadyExistsException.class) handles it → 409
  RuntimeException handler is NOT called

If a NullPointerException is thrown (unexpected bug):
  No specific handler exists for NullPointerException
  Spring falls back to RuntimeException handler → 500
  Message: "An unexpected error occurred" (not the raw exception message)

Why hide the raw exception message for 500s?
  Raw exceptions expose internal implementation details
  "NullPointerException at AuthService.java:47" tells
  attackers about your code structure
  "An unexpected error occurred" reveals nothing
  Log the full exception server-side for debugging
  Return sanitised message to client
```

---

## Custom Exception Classes — Why Each One Exists

### EmailAlreadyExistsException

```java
public class EmailAlreadyExistsException extends RuntimeException {
    public EmailAlreadyExistsException(String message) {
        super(message);
    }
}
```

**Maps to: 409 Conflict**

```
409 Conflict means:
  The request could not be completed because it
  conflicts with the current state of the resource.

  In this case: email already exists in database
  Client action: try a different email or login instead
```

**Why extends RuntimeException:**

```
Java exceptions are either:
  Checked exceptions:   must be declared in method signature
                        public void method() throws CheckedException
                        Callers must handle or re-declare

  Unchecked exceptions: extend RuntimeException
                        Do not need to be declared
                        Propagate up the call stack automatically

For application exceptions like "email already exists":
  Using checked exceptions forces every method in the
  call stack to declare "throws EmailAlreadyExistsException"
  This pollutes every method signature unnecessarily

  Using RuntimeException (unchecked):
  Propagates automatically up to GlobalExceptionHandler
  No method signature changes needed anywhere
  Modern Java and Spring best practice
```

### InvalidCredentialsException

```java
public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException(String message) {
        super(message);
    }
}
```

**Maps to: 401 Unauthorized**

```
401 Unauthorized means:
  The request requires user authentication.
  Credentials provided were invalid or missing.

  In this case: email not found OR password wrong
  Client action: check credentials and try again

Why same message for both login failure cases:
  "Invalid credentials" for both email-not-found AND wrong-password

  If specific:
    "Email not found"  → attacker knows email is not registered
    "Wrong password"   → attacker knows email IS registered
                         can target this email specifically

  If generic:
    "Invalid credentials" → reveals nothing
    Attacker cannot enumerate valid emails
    This is called credential enumeration protection
    OWASP security requirement for all login endpoints
```

---

## Complete Files

### GlobalExceptionHandler.java

```java
package com.mydiary.api.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<Map<String, Object>> handleEmailExists(
            EmailAlreadyExistsException ex) {
        return buildError(ex.getMessage(), 409, HttpStatus.CONFLICT);
    }

    @ExceptionHandler(UsernameAlreadyExistsException.class)
    public ResponseEntity<Map<String, Object>> handleUsernameExists(
            UsernameAlreadyExistsException ex) {
        return buildError(ex.getMessage(), 409, HttpStatus.CONFLICT);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidCredentials(
            InvalidCredentialsException ex) {
        return buildError(ex.getMessage(), 401, HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationException(
            MethodArgumentNotValidException ex) {

        Map<String, Object> error = new HashMap<>();
        error.put("timestamp", LocalDateTime.now().toString());
        error.put("status", 400);

        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(fieldError ->
            fieldErrors.put(fieldError.getField(), fieldError.getDefaultMessage())
        );
        error.put("errors", fieldErrors);

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, Object>> handleGenericException(
            RuntimeException ex) {
        return buildError("An unexpected error occurred", 500,
                HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private ResponseEntity<Map<String, Object>> buildError(
            String message, int status, HttpStatus httpStatus) {
        Map<String, Object> error = new HashMap<>();
        error.put("timestamp", LocalDateTime.now().toString());
        error.put("error", message);
        error.put("status", status);
        return ResponseEntity.status(httpStatus).body(error);
    }
}
```

---

## HTTP Status Code Reference — Interview Must Know

| Code | Name          | When to use                              |
| ---- | ------------- | ---------------------------------------- |
| 200  | OK            | Request succeeded, returning data        |
| 201  | Created       | New resource created successfully        |
| 204  | No Content    | Succeeded, nothing to return             |
| 400  | Bad Request   | Client sent invalid data                 |
| 401  | Unauthorized  | Not authenticated (no/invalid token)     |
| 403  | Forbidden     | Authenticated but not authorised         |
| 404  | Not Found     | Resource does not exist                  |
| 409  | Conflict      | Resource already exists / state conflict |
| 422  | Unprocessable | Validation failed (alternative to 400)   |
| 500  | Server Error  | Something broke on our end               |

**Interview question: What is the difference between 401 and 403?**

```
401 Unauthorized:
  "I don't know who you are"
  No credentials provided, or credentials are invalid
  Client should: log in and try again
  Our case: invalid email/password during login

403 Forbidden:
  "I know who you are, but you cannot do this"
  Authenticated but not authorised for this resource
  Client should: request access or give up
  Example: user trying to read another user's private diary

Common confusion:
  401 is badly named — it really means "unauthenticated"
  403 is "unauthorised" (despite 401 being called "unauthorized")
  Remember: 401 = who are you? 403 = you cannot do this
```

---

## Error Response Format — Consistent Across All Endpoints

Every error from our API returns this format:

```json
{
  "timestamp": "2026-03-06T12:31:04.391674700",
  "error": "Human readable message",
  "status": 409
}
```

For validation errors (400):

```json
{
  "timestamp": "2026-03-06T12:31:04.391674700",
  "status": 400,
  "errors": {
    "email": "Email must be valid",
    "password": "Password must be at least 8 characters"
  }
}
```

**Why consistent format matters:**

```
Frontend React app or mobile app receives errors.
If every endpoint returns errors differently:
  Login error:    { "message": "failed" }
  Register error: { "error": "taken", "code": 409 }
  Entry error:    "Something went wrong"

  Frontend must handle each case separately
  Every developer writes different error handling code
  Bugs everywhere

With consistent format:
  Frontend writes ONE error handler:
  if (response.status >= 400) {
      showError(response.body.error);
  }
  Works for every endpoint automatically
```

---

## Real World Problem We Experienced — 403 Instead of Error Message

**The exact scenario:**

```
First registration:  POST /api/v1/auth/register → 201 Created ✅
Login:               POST /api/v1/auth/login    → 200 OK ✅
Second registration: POST /api/v1/auth/register → 403 Forbidden ❌
```

**Why 403 appeared before GlobalExceptionHandler:**

```
Step 1: AuthService throws RuntimeException("Email already registered")

Step 2: Spring has no @ExceptionHandler for RuntimeException
        Spring's default behaviour kicks in:
        Internally forwards to GET /error
        (Spring's built-in error handling endpoint)

Step 3: GET /error enters the security filter chain

Step 4: SecurityConfig rules:
        requestMatchers("/api/v1/auth/**").permitAll()
        GET /error does NOT match /api/v1/auth/**
        Falls to: anyRequest().authenticated()

Step 5: No JWT token present
        Spring Security: access denied
        Returns 403 Forbidden

Step 6: "Email already registered" message is lost forever
        Client receives meaningless 403
        Developer is confused — why 403 for registration?
```

**Why GlobalExceptionHandler fixed it:**

```
Step 1: AuthService throws RuntimeException("Email already registered")

Step 2: @RestControllerAdvice intercepts IMMEDIATELY
        Before Spring even considers redirecting to /error
        This is the key — interception happens at the MVC layer
        Before reaching the security filter chain again

Step 3: handleEmailExists() or handleGenericException() runs
        Builds JSON error response

Step 4: ResponseEntity returned directly to client
        {
          "error": "Email already registered",
          "status": 409
        }

Step 5: /error endpoint never reached
        Security filter chain never re-entered
        Message preserved ✅
        Correct status code ✅
```

**Lesson: @RestControllerAdvice is not optional.**
Every Spring REST API must have one.
Without it, any unhandled exception causes a security
filter chain re-entry that returns 403 or 500
with no useful information for the client.

---

## Exception Hierarchy In Our Application

```
Throwable
└── Exception
    └── RuntimeException          ← caught by generic handler (500)
        ├── EmailAlreadyExistsException    ← 409 Conflict
        ├── UsernameAlreadyExistsException ← 409 Conflict
        └── InvalidCredentialsException    ← 401 Unauthorized

Special (not RuntimeException):
  MethodArgumentNotValidException ← 400 Bad Request
  (thrown by Spring's @Valid processing)
```

---

## Testing All Error Cases In Postman

### 409 — Duplicate Email

```
POST /api/v1/auth/register
{ "email": "existing@email.com", ... }

Response 409:
{
    "error": "Email already registered",
    "status": 409,
    "timestamp": "..."
}
```

### 401 — Wrong Password

```
POST /api/v1/auth/login
{ "email": "satyam@example.com", "password": "WrongPassword" }

Response 401:
{
    "error": "Invalid credentials",
    "status": 401,
    "timestamp": "..."
}
```

### 400 — Validation Failure

```
POST /api/v1/auth/register
{ "email": "notanemail", "password": "short", "username": "" }

Response 400:
{
    "status": 400,
    "timestamp": "...",
    "errors": {
        "email": "Email must be valid",
        "password": "Password must be at least 8 characters",
        "username": "Username is required"
    }
}
```

---

## Current Project Status

| Item                   | Status  |
| ---------------------- | ------- |
| Database + Flyway      | ✅ Done |
| User entity            | ✅ Done |
| UserRepository         | ✅ Done |
| JWT Security           | ✅ Done |
| DTOs                   | ✅ Done |
| AuthService            | ✅ Done |
| AuthController         | ✅ Done |
| Custom Exceptions      | ✅ Done |
| GlobalExceptionHandler | ✅ Done |
| Postman tested         | ✅ Done |
| DiaryEntry entity      | ⏳ Next |
| Diary endpoints        | ⏳ Next |

---

## Interview Questions Summary

**Q: Why not just use try/catch in every controller?**

```
Duplicated code — same error handling in every controller
Inconsistent — each developer writes different format
Breaks Single Responsibility — controller handles HTTP AND errors
Hard to maintain — changing error format means updating every controller

@RestControllerAdvice solves all of these.
One class, one responsibility, consistent format everywhere.
```

**Q: How would you add a new error type in future?**

```
1. Create new exception class extending RuntimeException
2. Add @ExceptionHandler method in GlobalExceptionHandler
3. Throw the new exception from service layer

Zero changes to existing handlers.
Zero changes to controllers.
Open/Closed Principle — open for extension, closed for modification.
```

**Q: What happens if GlobalExceptionHandler itself throws an exception?**

```
Spring falls back to its default error handling.
Returns to /error endpoint.
Returns a generic 500 with minimal information.

Best practice: keep GlobalExceptionHandler simple.
No complex logic, no external calls.
Just build the error response and return it.
If it throws, something is seriously wrong.
```
