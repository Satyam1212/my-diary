# ADR-010: Spring Security & JWT Configuration

### Interview-Ready Documentation

**Date:** 2026-03-04
**Status:** Accepted
**Files:** `security/JwtService.java`, `security/JwtAuthFilter.java`, `security/SecurityConfig.java`

---

## The Core Concept — Why Authentication Exists

Every API endpoint that serves user data must answer one question
before doing anything else:

**"Who are you, and can I trust that claim?"**

Without authentication:

```
GET /api/v1/entries/user/123
→ Returns satyam's private diary entries to anyone who asks
→ No way to know if the requester is satyam or an attacker
→ Complete privacy violation
```

With JWT authentication:

```
GET /api/v1/entries/user/123
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
→ Server validates the token
→ Confirms the requester is satyam
→ Returns only satyam's entries
```

---

## Interview Question: Session-Based vs JWT Authentication — When To Use Each

```
Session-Based Authentication (traditional web apps):
  User logs in → server creates session in memory → sends cookie
  Every request: browser sends cookie automatically
  Server looks up session in memory on every request

  Pros:
    Simple to implement
    Easy to invalidate (delete session from memory)
    Works well for server-rendered web pages

  Cons:
    Server stores state (session data) → memory usage scales with users
    All servers must share session store (sticky sessions or Redis)
    Does not work well for mobile apps (cookies are browser-specific)
    Cannot scale horizontally without shared session store

JWT Authentication (REST APIs):
  User logs in → server generates signed token → sends to client
  Every request: client sends token in Authorization header
  Server validates token mathematically — no lookup needed

  Pros:
    Server is completely stateless — stores nothing
    Any server instance validates any token
    Horizontal scaling works perfectly
    Works for mobile, web, desktop — any HTTP client

  Cons:
    Cannot invalidate a token before expiry (logout is client-side)
    Token size is larger than a session cookie
    Secret key management is critical

When to use which:
  Traditional web app with server-side rendering → Sessions
  REST API for mobile/web clients → JWT
  Microservices → JWT (tokens cross service boundaries)
  My Diary (React frontend + REST API) → JWT ✅
```

---

## Interview Question: What Is A JWT Token — Explain Every Part

```
A JWT has three Base64-encoded parts separated by dots:

eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJzYXR5YW1AZXhhbXBsZS5jb20iLCJpYXQiOjE3MDk1NDE2MDAsImV4cCI6MTcwOTYyODAwMH0.abc123signature

Part 1 — Header (algorithm):
  Base64 decode → {"alg": "HS256"}
  HS256 = HMAC-SHA256 algorithm
  Tells the receiver how the signature was created

Part 2 — Payload (claims):
  Base64 decode → {
    "sub": "satyam@example.com",  ← subject (who this token is for)
    "iat": 1709541600,            ← issued at (Unix timestamp)
    "exp": 1709628000             ← expiration (Unix timestamp)
  }
  Anyone can decode this — it is not encrypted, just encoded
  Never put sensitive data in the payload

Part 3 — Signature:
  HMAC-SHA256(
    base64(header) + "." + base64(payload),
    secretKey
  )
  Only our server can create this — we hold the secret key
  Anyone can verify it — using our public key (in asymmetric JWT)
  Tamper with header or payload → signature becomes invalid

Key insight:
  JWT is NOT encrypted — payload is readable by anyone
  JWT IS signed — payload cannot be tampered with undetected
  Security comes from signature verification, not encryption
```

---

## JwtService.java — Interview Deep Dive

### Complete File

```java
@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private Long jwtExpiration;

    private SecretKey getSigningKey() {
        byte[] keyBytes = Base64.getDecoder().decode(jwtSecret);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(String email) {
        return Jwts.builder()
                .subject(email)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtExpiration))
                .signWith(getSigningKey())
                .compact();
    }

    public String extractEmail(String token) {
        return extractClaims(token).getSubject();
    }

    public boolean isTokenValid(String token) {
        try {
            extractClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private Claims extractClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
```

### @Value Annotation

```java
@Value("${jwt.secret}")
private String jwtSecret;
```

**Interview question: How does @Value work and what are the alternatives?**

```
@Value reads a value from application.yml (or .properties)
and injects it into the annotated field at startup.

${jwt.secret} → Spring reads the jwt.secret key from config files

Alternatives:
  @ConfigurationProperties → maps an entire group of properties
                              to a Java class (cleaner for many values)
  Environment bean         → programmatic access to properties
  @Value                   → simple single value injection ✅ our choice

When to use @ConfigurationProperties instead:
  When you have many related properties to inject
  When you want type-safe configuration with validation

Example of @ConfigurationProperties:
  @ConfigurationProperties(prefix = "jwt")
  public class JwtProperties {
      private String secret;
      private Long expiration;
      // getters and setters
  }
```

### generateToken() — User Flow

```
Login request arrives with valid credentials
        ↓
AuthService calls jwtService.generateToken(user.getEmail())
        ↓
generateToken builds the JWT:
  .subject(email)     → identifies who this token belongs to
  .issuedAt(now)      → timestamp: when was this token created
  .expiration(now+24h)→ timestamp: when does this token expire
  .signWith(key)      → signs using HMAC-SHA256 with our secret
  .compact()          → serialises to string: xxx.yyy.zzz
        ↓
Returns: "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJzYXR5YW0..."
        ↓
Token returned to client in AuthResponse
        ↓
Client stores token and sends it with every future request
```

### isTokenValid() — Why Try/Catch

```java
public boolean isTokenValid(String token) {
    try {
        extractClaims(token);
        return true;
    } catch (Exception e) {
        return false;
    }
}
```

**Interview question: Why use try/catch here instead of explicit checks?**

```
JJWT library throws exceptions for every failure case:
  ExpiredJwtException    → token past expiration date
  MalformedJwtException  → token is not valid JWT format
  SignatureException      → signature does not match our key
  UnsupportedJwtException→ JWT type we do not support

Each failure throws a different exception type.
Catching them all individually would be:
  try {
      extractClaims(token);
      return true;
  } catch (ExpiredJwtException e) {
      return false;
  } catch (MalformedJwtException e) {
      return false;
  } catch (SignatureException e) {
      return false;
  } // etc...

Using Exception catches all of them in one line.
In all cases the answer is the same: token is invalid.
The specific reason does not matter here.

Better practice for logging (future improvement):
  } catch (ExpiredJwtException e) {
      log.warn("Token expired for user");
      return false;
  } catch (SignatureException e) {
      log.error("Invalid token signature - possible attack");
      return false;
  }
```

---

## JwtAuthFilter.java — Interview Deep Dive

### Interview Question: What is a Filter in Spring and Why Use One For JWT?

```
A filter intercepts HTTP requests BEFORE they reach controllers.
Spring Security has a chain of filters — every request passes
through each filter in sequence.

Why a filter for JWT authentication:
  Authentication must happen BEFORE the controller runs.
  The controller should never run for unauthenticated requests.
  A filter is the earliest interception point in the request lifecycle.

Spring request lifecycle:
  HTTP Request
       ↓
  Filter Chain (our JwtAuthFilter is here)
       ↓
  DispatcherServlet
       ↓
  HandlerMapping (find the right controller)
       ↓
  Controller method
       ↓
  HTTP Response
```

### Why extends OncePerRequestFilter

```java
public class JwtAuthFilter extends OncePerRequestFilter
```

**Interview question: Why OncePerRequestFilter instead of implementing Filter directly?**

```
javax.servlet.Filter (plain interface):
  Might be called multiple times per request in some configurations
  Forward requests, include requests can trigger filters again
  Can lead to duplicate authentication checks

OncePerRequestFilter:
  Guarantees exactly ONE execution per HTTP request
  Handles the forwarding/including complexity internally
  Industry standard base class for custom Spring filters

Always use OncePerRequestFilter for security filters.
Duplicate authentication checks can cause subtle bugs.
```

### Complete Filter Logic With Explanation

```java
protected void doFilterInternal(...) {

    // Step 1: Read the Authorization header
    final String authHeader = request.getHeader("Authorization");

    // Step 2: No header or wrong format → skip JWT processing
    // filterChain.doFilter() passes the request to the NEXT filter
    // SecurityConfig will handle access control after this
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
        filterChain.doFilter(request, response);
        return;
    }

    // Step 3: Extract the token (remove "Bearer " prefix = 7 chars)
    final String token = authHeader.substring(7);

    // Step 4: Extract email from token payload
    final String email = jwtService.extractEmail(token);

    // Step 5: Only authenticate if:
    //   email was successfully extracted AND
    //   no authentication already set (prevent overwriting)
    if (email != null && SecurityContextHolder.getContext()
                                              .getAuthentication() == null) {

        // Step 6: Verify user still exists in database
        // Token could be valid but user might have been deactivated
        boolean userExists = userRepository.existsByEmail(email);

        if (userExists && jwtService.isTokenValid(token)) {

            // Step 7: Load full user from database
            com.mydiary.api.entity.User appUser = userRepository
                    .findByEmail(email).orElseThrow();

            // Step 8: Build Spring Security's UserDetails object
            UserDetails userDetails = User.builder()
                    .username(appUser.getEmail())
                    .password(appUser.getPasswordHash())
                    .authorities(List.of()) // no roles yet
                    .build();

            // Step 9: Create authentication token
            UsernamePasswordAuthenticationToken authToken =
                    new UsernamePasswordAuthenticationToken(
                            userDetails, null, userDetails.getAuthorities()
                    );

            // Step 10: Attach request details (IP address etc.)
            authToken.setDetails(
                    new WebAuthenticationDetailsSource().buildDetails(request)
            );

            // Step 11: Store in SecurityContext
            // This is what makes the request "authenticated"
            SecurityContextHolder.getContext().setAuthentication(authToken);
        }
    }

    // Step 12: Always pass to next filter regardless
    filterChain.doFilter(request, response);
}
```

### Interview Question: What is SecurityContextHolder?

```
SecurityContextHolder is Spring Security's thread-local storage
for the currently authenticated user.

Thread-local means:
  Each HTTP request runs in its own thread
  Each thread has its own SecurityContext
  Setting authentication in one thread does not affect others
  Completely thread-safe

Flow:
  JwtAuthFilter sets authentication → SecurityContextHolder
  Request continues to controller
  Controller can read authentication:
    Authentication auth = SecurityContextHolder
        .getContext().getAuthentication();
    String email = auth.getName(); // the authenticated user's email

After request completes:
  Spring Security clears the SecurityContext automatically
  Next request starts with empty context
  No authentication bleeds between requests
```

### Interview Question: Why Check Both userExists AND isTokenValid?

```
Scenario 1: Valid token, user deleted from database
  isTokenValid → true (token is cryptographically valid)
  userExists   → false (account deleted)
  Result: should NOT authenticate → both checks needed

Scenario 2: Expired token, user exists
  isTokenValid → false (token expired)
  userExists   → true (account active)
  Result: should NOT authenticate → both checks needed

Scenario 3: Valid token, user exists
  isTokenValid → true
  userExists   → true
  Result: authenticate ✅

Both conditions must be true for authentication to succeed.
Token validity alone is insufficient — the user must still exist.
```

---

## SecurityConfig.java — Interview Deep Dive

### Interview Question: What is CSRF and Why Disable It For REST APIs?

```
CSRF (Cross-Site Request Forgery) attack:
  1. User logs into bank.com (cookie set in browser)
  2. User visits malicious.com
  3. malicious.com has hidden form:
     <form action="bank.com/transfer" method="POST">
       <input name="amount" value="10000">
       <input name="to" value="attacker">
     </form>
  4. JavaScript auto-submits the form
  5. Browser automatically sends bank.com cookie with request
  6. Bank thinks: "this request has valid cookie → it's the user"
  7. Transfer happens without user's knowledge

CSRF requires:
  Browser automatically sending credentials (cookies)
  With cookies: CSRF protection needed ✅

JWT tokens:
  Stored in JavaScript memory or localStorage
  NOT automatically sent by browser
  Must be explicitly added to Authorization header in code
  malicious.com cannot access your localStorage (same-origin policy)
  malicious.com cannot add JWT to request header
  CSRF attack is impossible

Conclusion:
  REST API + JWT tokens → CSRF protection unnecessary
  Disabling CSRF for JWT REST APIs is correct and safe
  Keeping it enabled would break all API calls (extra token needed)
```

### Interview Question: What Does STATELESS Session Policy Mean?

```
SessionCreationPolicy.STATELESS tells Spring Security:
  Never create an HttpSession
  Never use an HttpSession to store SecurityContext
  Every request must be independently authenticated

Why this matters for scalability:

With sessions (STATEFUL):
  Request 1 → Server A → creates session → stores in Server A RAM
  Request 2 → Server B → no session → user appears logged out!

  Fix: Sticky sessions (always route user to same server)
  Problem: If Server A dies → all its sessions lost

  Or: Shared session store (Redis)
  Problem: Additional infrastructure, single point of failure

With JWT (STATELESS):
  Request 1 → Server A → validates JWT → processes request
  Request 2 → Server B → validates JWT → processes request
  Request 3 → Server C → validates JWT → processes request

  Any server handles any request.
  No shared state needed.
  Add 100 more servers → just works.
  This is horizontal scaling.

Interview tip: Be able to draw the difference between
stateful and stateless authentication architectures.
This comes up in system design interviews.
```

### Authorization Rules — Interview Deep Dive

```java
.authorizeHttpRequests(auth -> auth
    .requestMatchers("/api/v1/auth/**").permitAll()
    .anyRequest().authenticated()
)
```

**Interview question: How does Spring Security evaluate authorization rules?**

```
Rules are evaluated TOP TO BOTTOM.
First matching rule wins.
Order is critical.

Rule 1: /api/v1/auth/** → permitAll()
  ** is an Ant pattern wildcard meaning "any path"
  Matches: /api/v1/auth/register, /api/v1/auth/login,
           /api/v1/auth/anything
  Action: Allow without any authentication

Rule 2: anyRequest() → authenticated()
  Matches: everything not already matched above
  Action: Require valid authentication

What happens with a protected request without token:
  GET /api/v1/entries (no Authorization header)
  JwtAuthFilter: no token → does not set authentication
  SecurityConfig: anyRequest().authenticated() → no auth found
  Spring returns: 401 Unauthorized automatically
  Controller: never reached

What happens with a protected request WITH valid token:
  GET /api/v1/entries
  Authorization: Bearer validToken
  JwtAuthFilter: valid token → sets authentication in SecurityContext
  SecurityConfig: anyRequest().authenticated() → auth found ✅
  Controller: runs normally
```

### BCryptPasswordEncoder — Interview Deep Dive

```java
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}
```

**Interview question: How does BCrypt work and why is it the right choice?**

```
BCrypt algorithm:
  1. Generates a random 128-bit salt
  2. Combines salt with password
  3. Applies Blowfish cipher 2^cost times (default cost = 10)
  4. Returns: $2a$10$[salt][hash]
              │   │   │
              │   │   └── 53 chars of salt + hash combined
              │   └── cost factor (10 = 2^10 = 1024 iterations)
              └── BCrypt version

Why the cost factor matters:
  BCrypt is intentionally slow.
  At cost=10: takes ~100ms to hash one password.
  For users: 100ms is imperceptible — fine.
  For attackers: trying 1 billion passwords takes 100 million seconds.

  As hardware gets faster: increase cost factor.
  BCrypt designed to grow with hardware — adaptive.

Why salting prevents rainbow tables:
  Rainbow table = precomputed table of password→hash mappings
  Without salt: "password123" always hashes to same value
               Attacker precomputes all common passwords
               Database breach → instantly crack most passwords

  With BCrypt salt: "password123" + random salt = unique hash every time
               Even if two users have same password → different hashes
               Rainbow tables are useless

Alternatives comparison:
  MD5:    broken, never use for passwords
  SHA-256: fast (bad for passwords), no salt built in
  PBKDF2: good, but BCrypt more widely adopted
  Argon2: newer, memory-hard, increasingly preferred
  BCrypt: industry standard, time-proven, our choice ✅
```

**Interview question: How does @Bean work and what is the Spring IoC container?**

```
@Bean marks a method that produces a Spring-managed object.

Without @Bean:
  Every class that needs PasswordEncoder creates its own:
    new BCryptPasswordEncoder() in AuthService
    new BCryptPasswordEncoder() in SomeOtherService
    Two separate objects, wasted memory

With @Bean:
  Spring creates ONE BCryptPasswordEncoder at startup
  Stores it in the IoC container (the "Spring context")
  Any class that needs it gets the SAME instance injected

IoC = Inversion of Control:
  Traditional: class creates its own dependencies
    AuthService creates its own PasswordEncoder
  IoC: Spring creates and injects dependencies
    AuthService declares: "I need a PasswordEncoder"
    Spring finds the @Bean and injects it automatically

  Control of object creation is INVERTED —
  from the class itself to the framework.
  This is also called Dependency Injection (DI).
```

---

## How All Three Classes Work Together — Full Request Journey

### Unauthenticated Request (register/login)

```
POST /api/v1/auth/register
        ↓
JwtAuthFilter.doFilterInternal()
  authHeader = null (no Authorization header on registration)
  → authHeader is null → call filterChain.doFilter() → skip JWT logic
        ↓
SecurityConfig authorization rules:
  requestMatchers("/api/v1/auth/**").permitAll()
  → matches /api/v1/auth/register → ALLOW
        ↓
AuthController.register() runs
        ↓
AuthService.register() creates user, generates token
        ↓
JwtService.generateToken(email)
  Builds JWT with email as subject
  Signs with secret key
  Returns: "eyJhbGciOiJIUzI1NiJ9..."
        ↓
201 Created + AuthResponse(token, userId, username, avatarEmoji)
```

### Authenticated Request (protected endpoint)

```
GET /api/v1/entries
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
        ↓
JwtAuthFilter.doFilterInternal()
  authHeader = "Bearer eyJhbGciOiJIUzI1NiJ9..."
  → starts with "Bearer " → extract token
  token = "eyJhbGciOiJIUzI1NiJ9..."
  email = jwtService.extractEmail(token) = "satyam@example.com"
  SecurityContext has no auth yet
  userRepository.existsByEmail("satyam@example.com") → true
  jwtService.isTokenValid(token) → true
  Build UserDetails + UsernamePasswordAuthenticationToken
  SecurityContextHolder.setAuthentication(authToken)
        ↓
SecurityConfig authorization rules:
  anyRequest().authenticated()
  → SecurityContext has authentication ✅ → ALLOW
        ↓
Controller runs, can read authenticated user:
  SecurityContextHolder.getContext().getAuthentication().getName()
  → "satyam@example.com"
```

### Invalid Token Request

```
GET /api/v1/entries
Authorization: Bearer expiredOrTamperedToken
        ↓
JwtAuthFilter.doFilterInternal()
  token extracted
  email = jwtService.extractEmail(token)
    → extractClaims() throws ExpiredJwtException
    → email = null (exception caught in extractEmail)
  email is null → skip authentication block
  SecurityContext remains empty
        ↓
SecurityConfig:
  anyRequest().authenticated()
  → SecurityContext empty → no authentication → DENY
        ↓
Spring Security automatically returns:
  401 Unauthorized
  {"error": "Unauthorized"}
        ↓
Controller: never reached
```

---

## Common Problems & Solutions

### Problem: "Using generated security password" warning still showing

```
Cause:
  Spring Boot does not see our SecurityConfig as valid
  Falls back to generating default credentials

Fix:
  Ensure AuthenticationManager @Bean is defined in SecurityConfig
  Ensure @EnableWebSecurity is present
  Check no conflicting security configuration exists
```

### Problem: 401 on all requests including /auth endpoints

```
Cause:
  Authorization rules wrong order
  OR permitAll() not matching the URL

Fix:
  Verify requestMatchers("/api/v1/auth/**") comes BEFORE anyRequest()
  Check URL in Postman matches exactly what requestMatchers expects
  First rule must match public endpoints
```

### Problem: Token always invalid

```
Cause:
  jwt.secret in application.yml changed between runs
  OR secret not long enough (must be 256 bits minimum for HS256)

Fix:
  Use the same secret key consistently
  Ensure secret is at least 64 hex characters (256 bits)
  Restart application after changing secret
  Note: All existing tokens become invalid when secret changes
```

---

## Interview Questions Summary

**Q: What is the difference between authentication and authorisation?**

```
Authentication: WHO are you? (proving identity)
  → Verifying the JWT token belongs to a real user
  → "I am satyam@example.com"

Authorisation: WHAT can you do? (checking permissions)
  → Checking if authenticated user can access requested resource
  → "satyam can read his own entries but not other users' private entries"

Our current implementation handles authentication.
Authorisation (role-based access) is a planned future feature.
```

**Q: How would you implement JWT token refresh?**

```
Problem with our current implementation:
  Tokens expire after 24 hours
  User must log in again (bad UX)

Solution — refresh token pattern:
  Issue two tokens on login:
    access_token:  short-lived (15 minutes), used for API calls
    refresh_token: long-lived (7 days), used only to get new access token

  When access_token expires:
    Client sends refresh_token to POST /api/v1/auth/refresh
    Server validates refresh_token
    Issues new access_token (and optionally new refresh_token)
    Client continues without re-login

  Advantage: access_token exposure window is only 15 minutes
  If stolen, attacker has 15 min before it expires
  This is a planned future feature for My Diary.
```

**Q: How would you implement logout with JWT?**

```
Problem: JWT tokens are stateless — server cannot invalidate them
  User logs out → client deletes token
  But if attacker had copied the token → still valid until expiry

Solutions:
  1. Short expiry (15 min access tokens) → minimal exposure window

  2. Token blacklist:
     On logout: store token ID (jti claim) in Redis with TTL matching expiry
     On every request: check if token ID is in blacklist
     Downside: adds state back to authentication

  3. Refresh token rotation:
     Invalidate refresh token on logout
     Access token expires naturally (short-lived)

My Diary current approach:
  Client deletes token on logout
  Short token expiry (24 hours → reduce to 15 min in production)
  Acceptable security/simplicity tradeoff for initial version
```
