# ADR-003: API Contract Design

**Date:** 2026-03-01
**Status:** Accepted
**Role:** Solution Architect + API Designer
**Project Root:** D:\my-diary

---

## Core Principles

| Rule                             | Example                                                         |
| -------------------------------- | --------------------------------------------------------------- |
| Nouns in URLs, not verbs         | `/api/v1/entries` not `/api/v1/getEntries`                      |
| HTTP method expresses the action | GET=read, POST=create, PUT=replace, PATCH=update, DELETE=remove |
| API versioned from day one       | All URLs start with `/api/v1/`                                  |
| Consistent response wrapper      | Every response has `success`, `data`, `message`, `timestamp`    |
| Proper HTTP status codes         | 201 for created, 401 for unauthorized, 404 for not found        |

---

## Standard Response Wrapper

Every single API response — success or error — follows this shape.
Frontend developers always know what to expect.

### Success Response

```json
{
  "success": true,
  "data": {},
  "message": "Operation completed successfully",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

### Error Response

```json
{
  "success": false,
  "data": null,
  "message": "Entry not found",
  "errors": ["entry_id must be a valid UUID"],
  "timestamp": "2026-03-01T10:00:00Z"
}
```

---

## Authentication

> All endpoints marked 🔒 require a valid JWT token in the request header.
> The frontend sends it like this:
> `Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...`

---

## Module 1: Auth Endpoints

### POST /api/v1/auth/register

Creates a new user account.
**Auth required:** ❌ No

**Request Body:**

```json
{
  "email": "user@example.com",
  "password": "SecurePass123!",
  "username": "mira.writes"
}
```

**Validation Rules:**

- `email` — valid email format, max 255 chars, must be unique
- `password` — min 8 chars, must contain uppercase, lowercase, number
- `username` — 3-50 chars, alphanumeric and dots only, must be unique

**Success Response — 201 Created:**

```json
{
  "success": true,
  "data": {
    "user": {
      "id": "550e8400-e29b-41d4-a716-446655440000",
      "email": "user@example.com",
      "username": "mira.writes",
      "avatarEmoji": "🌸",
      "createdAt": "2026-03-01T10:00:00Z"
    },
    "token": "eyJhbGciOiJIUzI1NiJ9..."
  },
  "message": "Account created successfully",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

**Error Responses:**
| Status | When |
|---|---|
| 400 | Validation fails (weak password, invalid email) |
| 409 | Email or username already exists |

---

### POST /api/v1/auth/login

Logs in an existing user and returns a JWT token.
**Auth required:** ❌ No

**Request Body:**

```json
{
  "email": "user@example.com",
  "password": "SecurePass123!"
}
```

**Success Response — 200 OK:**

```json
{
  "success": true,
  "data": {
    "user": {
      "id": "550e8400-e29b-41d4-a716-446655440000",
      "email": "user@example.com",
      "username": "mira.writes",
      "avatarEmoji": "🌸"
    },
    "token": "eyJhbGciOiJIUzI1NiJ9...",
    "expiresIn": 86400
  },
  "message": "Login successful",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

**Error Responses:**
| Status | When |
|---|---|
| 400 | Missing email or password |
| 401 | Wrong email or password (we say "invalid credentials" — never say WHICH field is wrong, that's a security risk) |

---

### POST /api/v1/auth/logout

Invalidates the current session.
**Auth required:** 🔒 Yes

**Request Body:** None

**Success Response — 200 OK:**

```json
{
  "success": true,
  "data": null,
  "message": "Logged out successfully",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

---

### GET /api/v1/auth/me

Returns the currently logged-in user's profile.
**Auth required:** 🔒 Yes

**Success Response — 200 OK:**

```json
{
  "success": true,
  "data": {
    "id": "550e8400-e29b-41d4-a716-446655440000",
    "email": "user@example.com",
    "username": "mira.writes",
    "avatarEmoji": "🌸",
    "createdAt": "2026-03-01T10:00:00Z",
    "streak": {
      "currentStreak": 5,
      "longestStreak": 12,
      "lastEntryDate": "2026-03-01"
    }
  },
  "message": "Profile retrieved",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

---

## Module 2: Diary Entry Endpoints

### GET /api/v1/entries

Returns all diary entries for the logged-in user.
**Auth required:** 🔒 Yes

**Query Parameters (all optional):**
| Parameter | Type | Example | Purpose |
|---|---|---|---|
| `page` | integer | `?page=1` | Pagination — which page |
| `size` | integer | `?size=20` | How many per page (max 50) |
| `month` | string | `?month=2026-03` | Filter by month |
| `mood` | string | `?mood=Happy` | Filter by mood |
| `isPublic` | boolean | `?isPublic=true` | Filter public/private |

> **Why pagination?** If a user has 1000 entries and we return them all at once,
> the API response is huge, the frontend is slow, and the database is overloaded.
> Pagination returns 20 at a time. This is non-negotiable in enterprise apps.

**Success Response — 200 OK:**

```json
{
  "success": true,
  "data": {
    "entries": [
      {
        "id": "550e8400-e29b-41d4-a716-446655440000",
        "title": "A quiet Tuesday",
        "body": "Made my favourite chai...",
        "entryDate": "2026-02-25",
        "mood": "Calm",
        "moodEmoji": "🌿",
        "isPublic": true,
        "wordCount": 54,
        "photoUrl": null,
        "aiNudged": false,
        "createdAt": "2026-02-25T20:14:00Z",
        "updatedAt": "2026-02-25T20:14:00Z"
      }
    ],
    "pagination": {
      "currentPage": 1,
      "totalPages": 5,
      "totalEntries": 94,
      "pageSize": 20
    }
  },
  "message": "Entries retrieved successfully",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

---

### POST /api/v1/entries

Creates a new diary entry.
**Auth required:** 🔒 Yes

**Request Body:**

```json
{
  "title": "A quiet Tuesday",
  "body": "Made my favourite chai this morning...",
  "entryDate": "2026-02-25",
  "mood": "Calm",
  "moodEmoji": "🌿",
  "isPublic": false
}
```

**Validation Rules:**

- `body` — required, min 1 char, max 50,000 chars
- `entryDate` — required, valid date, cannot be in the future
- `title` — optional, max 255 chars
- `mood` — optional, must be one of the allowed mood values
- `isPublic` — optional, defaults to false

**Success Response — 201 Created:**

```json
{
  "success": true,
  "data": {
    "id": "550e8400-e29b-41d4-a716-446655440001",
    "title": "A quiet Tuesday",
    "body": "Made my favourite chai this morning...",
    "entryDate": "2026-02-25",
    "mood": "Calm",
    "moodEmoji": "🌿",
    "isPublic": false,
    "wordCount": 8,
    "photoUrl": null,
    "aiNudged": false,
    "createdAt": "2026-02-25T20:14:00Z",
    "updatedAt": "2026-02-25T20:14:00Z"
  },
  "message": "Entry created successfully",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

**Error Responses:**
| Status | When |
|---|---|
| 400 | Validation fails |
| 401 | Not logged in |
| 409 | Entry already exists for this date (one entry per day per user) |

---

### GET /api/v1/entries/{id}

Returns a single diary entry by its ID.
**Auth required:** 🔒 Yes

**Path Parameter:**

- `id` — UUID of the entry

**Success Response — 200 OK:**

```json
{
  "success": true,
  "data": {
    "id": "550e8400-e29b-41d4-a716-446655440001",
    "title": "A quiet Tuesday",
    "body": "Made my favourite chai this morning...",
    "entryDate": "2026-02-25",
    "mood": "Calm",
    "moodEmoji": "🌿",
    "isPublic": true,
    "wordCount": 54,
    "photoUrl": null,
    "aiNudged": false,
    "reactionCounts": {
      "🤍": 14,
      "🌸": 7,
      "💭": 5
    },
    "createdAt": "2026-02-25T20:14:00Z",
    "updatedAt": "2026-02-25T20:14:00Z"
  },
  "message": "Entry retrieved successfully",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

**Error Responses:**
| Status | When |
|---|---|
| 401 | Not logged in |
| 403 | Trying to read another user's private entry |
| 404 | Entry does not exist |

---

### PATCH /api/v1/entries/{id}

Updates part of an existing entry.
**Auth required:** 🔒 Yes

> **Why PATCH and not PUT?**
> PUT replaces the entire record — you must send every field.
> PATCH updates only the fields you send. Better for partial updates
> like toggling isPublic without resending the full entry body.

**Request Body (all fields optional — send only what changed):**

```json
{
  "title": "Updated title",
  "isPublic": true
}
```

**Success Response — 200 OK:**

```json
{
  "success": true,
  "data": {
    "id": "550e8400-e29b-41d4-a716-446655440001",
    "title": "Updated title",
    "isPublic": true,
    "updatedAt": "2026-03-01T11:00:00Z"
  },
  "message": "Entry updated successfully",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

**Error Responses:**
| Status | When |
|---|---|
| 400 | Validation fails |
| 403 | Trying to edit another user's entry |
| 404 | Entry does not exist |

---

### DELETE /api/v1/entries/{id}

Deletes a diary entry permanently.
**Auth required:** 🔒 Yes

**Success Response — 204 No Content:**

```
(empty body — 204 means success with nothing to return)
```

**Error Responses:**
| Status | When |
|---|---|
| 403 | Trying to delete another user's entry |
| 404 | Entry does not exist |

---

## Module 3: Explore Feed Endpoints

### GET /api/v1/feed

Returns public entries from all users for the Explore feed.
**Auth required:** 🔒 Yes

**Query Parameters:**
| Parameter | Type | Default | Purpose |
|---|---|---|---|
| `page` | integer | 1 | Pagination |
| `size` | integer | 20 | Items per page |
| `mood` | string | none | Filter by mood |

**Success Response — 200 OK:**

```json
{
  "success": true,
  "data": {
    "entries": [
      {
        "id": "550e8400-e29b-41d4-a716-446655440001",
        "title": "A quiet Tuesday",
        "bodyPreview": "Made my favourite chai this morning...",
        "entryDate": "2026-02-25",
        "mood": "Calm",
        "moodEmoji": "🌿",
        "author": {
          "username": "mira.writes",
          "avatarEmoji": "🌺"
        },
        "reactionCounts": {
          "🤍": 14,
          "🌸": 7
        },
        "myReactions": ["🤍"]
      }
    ],
    "pagination": {
      "currentPage": 1,
      "totalPages": 12,
      "totalEntries": 234,
      "pageSize": 20
    }
  },
  "message": "Feed retrieved successfully",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

> **Note:** `bodyPreview` is the first 200 characters of the body only.
> We never return the full body in a feed list — that's a performance decision.
> Full body is only returned when viewing a single entry.

---

## Module 4: Reactions Endpoints

### POST /api/v1/entries/{id}/reactions

Adds a reaction to a public entry.
**Auth required:** 🔒 Yes

**Request Body:**

```json
{
  "emoji": "🤍"
}
```

**Validation Rules:**

- `emoji` must be one of: 🤍 🌸 💭 ✨ 🥹 🌿
- User cannot react with the same emoji twice (enforced at DB level too)

**Success Response — 201 Created:**

```json
{
  "success": true,
  "data": {
    "entryId": "550e8400-e29b-41d4-a716-446655440001",
    "emoji": "🤍",
    "newCount": 15
  },
  "message": "Reaction added",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

**Error Responses:**
| Status | When |
|---|---|
| 400 | Invalid emoji |
| 403 | Entry is not public |
| 409 | Already reacted with this emoji |

---

### DELETE /api/v1/entries/{id}/reactions/{emoji}

Removes a reaction from an entry.
**Auth required:** 🔒 Yes

**Success Response — 204 No Content**

---

## Module 5: AI Endpoints

### POST /api/v1/ai/nudge

Asks the AI whether an entry is worth sharing publicly.
**Auth required:** 🔒 Yes

**Request Body:**

```json
{
  "entryId": "550e8400-e29b-41d4-a716-446655440001",
  "body": "The full entry text goes here..."
}
```

**Success Response — 200 OK:**

```json
{
  "success": true,
  "data": {
    "shouldShare": true,
    "confidence": 0.87,
    "reason": "This entry contains emotionally resonant writing with universal themes."
  },
  "message": "AI analysis complete",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

---

## Module 6: Stats Endpoints

### GET /api/v1/stats/me

Returns personal stats for the logged-in user.
**Auth required:** 🔒 Yes

**Success Response — 200 OK:**

```json
{
  "success": true,
  "data": {
    "totalEntries": 94,
    "currentStreak": 5,
    "longestStreak": 12,
    "totalWordsWritten": 24500,
    "publicEntries": 8,
    "totalReactionsReceived": 143,
    "mostUsedMood": "Calm",
    "entriesByMonth": {
      "2026-01": 12,
      "2026-02": 18,
      "2026-03": 3
    }
  },
  "message": "Stats retrieved successfully",
  "timestamp": "2026-03-01T10:00:00Z"
}
```

---

## Full Endpoint Summary

| Method | URL                                      | Auth | Purpose             |
| ------ | ---------------------------------------- | ---- | ------------------- |
| POST   | `/api/v1/auth/register`                  | ❌   | Create account      |
| POST   | `/api/v1/auth/login`                     | ❌   | Login               |
| POST   | `/api/v1/auth/logout`                    | 🔒   | Logout              |
| GET    | `/api/v1/auth/me`                        | 🔒   | Get my profile      |
| GET    | `/api/v1/entries`                        | 🔒   | List my entries     |
| POST   | `/api/v1/entries`                        | 🔒   | Create entry        |
| GET    | `/api/v1/entries/{id}`                   | 🔒   | Get one entry       |
| PATCH  | `/api/v1/entries/{id}`                   | 🔒   | Update entry        |
| DELETE | `/api/v1/entries/{id}`                   | 🔒   | Delete entry        |
| GET    | `/api/v1/feed`                           | 🔒   | Explore feed        |
| POST   | `/api/v1/entries/{id}/reactions`         | 🔒   | Add reaction        |
| DELETE | `/api/v1/entries/{id}/reactions/{emoji}` | 🔒   | Remove reaction     |
| POST   | `/api/v1/ai/nudge`                       | 🔒   | AI share suggestion |
| GET    | `/api/v1/stats/me`                       | 🔒   | My personal stats   |

---

## What Comes Next

**ADR-004: Project Scaffold**
Create the actual Spring Boot project structure,
folder layout, and Maven dependencies.
This is where we write the first line of code.
