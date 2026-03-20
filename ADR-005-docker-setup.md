# ADR-005: Docker Setup & Database Configuration

**Date:** 2026-03-01
**Status:** Accepted
**Role:** DevOps Engineer
**Project Root:** D:\my-diary

---

## What This Document Covers

How to set up and run the local development database using Docker.
Any developer joining this project should be able to follow this
document and have a fully running PostgreSQL database in under
10 minutes — without installing PostgreSQL directly on their machine.

---

## Why Docker Instead of Installing PostgreSQL Directly

| Without Docker                           | With Docker                                         |
| ---------------------------------------- | --------------------------------------------------- |
| Install PostgreSQL on your machine       | One command starts everything                       |
| Different versions on different machines | Every developer uses identical version              |
| Uninstalling leaves files everywhere     | Delete container = machine is completely clean      |
| New developer spends days on setup       | New developer up and running in 10 minutes          |
| Manual configuration every time          | Configuration lives in one file, version controlled |

> **Key insight:** Docker doesn't just run software — it packages software
> with its entire environment. The PostgreSQL container running on your
> Windows machine is byte-for-byte identical to the one that will run
> in production. This eliminates the "works on my machine" problem forever.

---

## Prerequisites

| Tool           | Version Used                | How to Verify              |
| -------------- | --------------------------- | -------------------------- |
| Docker Desktop | 29.2.1                      | `docker --version`         |
| Docker Compose | Bundled with Docker Desktop | `docker-compose --version` |

> **Important:** Docker Desktop must be **fully running** before any
> Docker commands work. Look for the whale icon 🐋 in the Windows
> system tray (bottom right). It must show "Engine running" status.
> If Docker Desktop is not open, all commands will fail with a
> "pipe not found" error.

---

## Folder Structure Created

```
D:\my-diary\
└── docker\
    └── docker-compose.yml    ← The only file needed to run the database
```

---

## The docker-compose.yml File Explained

**Full path:** `D:\my-diary\docker\docker-compose.yml`

This single file defines every service our application needs locally.
Docker reads it and creates exactly what is described.

### Key Commands

| Command                        | What It Does                                         |
| ------------------------------ | ---------------------------------------------------- |
| `docker-compose up -d`         | Creates and starts all services in the background    |
| `docker-compose down`          | Stops all services (data is preserved)               |
| `docker-compose down -v`       | Stops all services AND deletes all data (full reset) |
| `docker ps`                    | Lists all currently running containers               |
| `docker-compose logs postgres` | Shows PostgreSQL logs for debugging                  |

> **Always run these commands from `D:\my-diary\docker\` folder**
> because Docker Compose looks for `docker-compose.yml` in the
> current directory.

---

## Services Defined

### Service 1: PostgreSQL Database

| Setting        | Value                | Why                                                |
| -------------- | -------------------- | -------------------------------------------------- |
| Image          | `postgres:16-alpine` | PostgreSQL version 16, alpine = minimal size       |
| Container name | `mydiary-postgres`   | Human readable name for commands                   |
| Restart policy | `unless-stopped`     | Auto-restarts if PC reboots                        |
| Database name  | `mydiary`            | The database our app connects to                   |
| Username       | `mydiary_user`       | App login username                                 |
| Password       | `mydiary_pass_2026`  | App login password (dev only)                      |
| Port           | `5432:5432`          | HOST:CONTAINER — exposes DB to our Spring Boot app |
| Volume         | `postgres_data`      | Persists data between container restarts           |

#### What the Port Mapping Means

```
Your Windows Machine          Docker Container
      5432          ←→            5432
      (HOST)                   (CONTAINER)

Spring Boot app (on Windows) connects to localhost:5432
Docker forwards that to PostgreSQL inside the container
```

#### What the Healthcheck Does

```yaml
healthcheck:
  test: pg_isready -U mydiary_user -d mydiary
  interval: 10s
  timeout: 5s
  retries: 5
```

Docker runs `pg_isready` every 10 seconds. This command returns
success only when PostgreSQL is genuinely ready to accept connections —
not just started, but fully initialised. The container only shows
as **Healthy** when this passes. Spring Boot should only connect
after the container is Healthy.

---

### Service 2: pgAdmin (Visual Database Manager)

| Setting        | Value                   | Why                                     |
| -------------- | ----------------------- | --------------------------------------- |
| Image          | `dpage/pgadmin4:latest` | Official pgAdmin 4 image                |
| Container name | `mydiary-pgadmin`       | Human readable name                     |
| Login email    | `admin@mydiary.com`     | pgAdmin web UI login                    |
| Login password | `admin2026`             | pgAdmin web UI password                 |
| Port           | `5050:80`               | Access via http://localhost:5050        |
| depends_on     | `postgres: healthy`     | Only starts after PostgreSQL is healthy |

> **pgAdmin vs PostgreSQL credentials:**
> These are two separate sets of credentials.
> pgAdmin credentials = login to the web interface
> PostgreSQL credentials = login to the actual database
> They are completely independent.

---

## Step by Step Setup (Repeat From Scratch)

Follow these steps exactly if setting up on a new machine:

### Step 1 — Ensure Docker Desktop is Running

- Open Docker Desktop from Start menu
- Wait until bottom left shows **"Engine running"**
- Verify whale icon 🐋 appears in system tray

### Step 2 — Open PowerShell as Administrator

- Press Windows key
- Search PowerShell
- Right click → Run as Administrator

### Step 3 — Navigate to Docker Folder

```powershell
cd D:\my-diary\docker
```

### Step 4 — Start All Services

```powershell
docker-compose up -d
```

**Expected output:**

```
[+] Running 7/7
 ✔ Image postgres:16-alpine    Pulled
 ✔ Image dpage/pgadmin4:latest Pulled
 ✔ Network docker_default      Created
 ✔ Volume docker_postgres_data Created
 ✔ Volume docker_pgadmin_data  Created
 ✔ Container mydiary-postgres  Healthy
 ✔ Container mydiary-pgadmin   Started
```

> **Note:** Image pulling (downloading) only happens the first time.
> All subsequent runs skip this and start in seconds.

### Step 5 — Verify Containers Are Running

```powershell
docker ps
```

**Expected output — both containers must show:**

| Container        | Status       | Ports                  |
| ---------------- | ------------ | ---------------------- |
| mydiary-pgadmin  | Up           | 0.0.0.0:5050->80/tcp   |
| mydiary-postgres | Up (healthy) | 0.0.0.0:5432->5432/tcp |

> The word **(healthy)** next to mydiary-postgres is critical.
> It means PostgreSQL passed its healthcheck and is ready for connections.
> If it shows **(starting)** wait 30 more seconds and run `docker ps` again.

### Step 6 — Open pgAdmin in Browser

```
URL: http://localhost:5050
Email: admin@mydiary.com
Password: admin2026
```

### Step 7 — Connect pgAdmin to PostgreSQL

1. Right click **Servers** → **Register → Server**
2. **General tab** → Name: `My Diary Local`
3. **Connection tab** → fill in:

| Field                | Value               |
| -------------------- | ------------------- |
| Host                 | `postgres`          |
| Port                 | `5432`              |
| Maintenance database | `mydiary`           |
| Username             | `mydiary_user`      |
| Password             | `mydiary_pass_2026` |
| Save password        | ✅ Yes              |

4. Click **Save**

> **Why Host is `postgres` and not `localhost`:**
> Both pgAdmin and PostgreSQL run inside the same Docker network
> called `docker_default`. Inside Docker networks, containers find
> each other by their service name — which we named `postgres`
> in docker-compose.yml. If you typed `localhost`, pgAdmin would
> look for a database on its own container, not the PostgreSQL
> container. Service names are Docker's internal DNS system.

---

## Troubleshooting

### Error: "docker client must be run with elevated privileges"

**Cause:** Either Docker Desktop is not running, or PowerShell is not running as Administrator.
**Fix:** Start Docker Desktop and wait for "Engine running". Then open PowerShell as Administrator.

### Error: "version is obsolete" warning

**Cause:** The `version:` field in docker-compose.yml is no longer needed in Docker Compose V2.
**Fix:** Delete the `version: "3.8"` line from docker-compose.yml. This is a warning only, not an error.

### pgAdmin cannot connect to server

**Cause:** Either PostgreSQL container is not healthy, or wrong host entered.
**Fix:** Run `docker ps` and confirm mydiary-postgres shows **(healthy)**. Confirm Host field is `postgres` not `localhost`.

### Container shows "starting" not "healthy"

**Cause:** PostgreSQL is still initialising.
**Fix:** Wait 30 seconds and run `docker ps` again. It should become healthy within 60 seconds.

---

## Understanding Docker Networking

```
┌─────────────────────────────────────────┐
│          docker_default network          │
│                                         │
│  ┌─────────────────┐  ┌──────────────┐  │
│  │ mydiary-postgres│  │mydiary-pgadmin│ │
│  │   port: 5432    │  │   port: 80   │  │
│  └────────┬────────┘  └──────┬───────┘  │
│           │                  │          │
└───────────┼──────────────────┼──────────┘
            │                  │
     localhost:5432      localhost:5050
            │                  │
     Spring Boot App      Your Browser
     (connects to DB)    (pgAdmin UI)
```

Containers inside the same Docker network communicate using
service names. External access (your browser, Spring Boot app)
uses localhost with the mapped port.

---

## Security Note — Development vs Production

The credentials in this file are for **local development only**:

```
POSTGRES_PASSWORD: mydiary_pass_2026   ← weak, hardcoded, fine for dev
PGADMIN_DEFAULT_PASSWORD: admin2026    ← weak, hardcoded, fine for dev
```

In production these will be:

- Strong randomly generated passwords (32+ characters)
- Stored in a secrets manager (AWS Secrets Manager or similar)
- Never hardcoded in any file
- Never committed to Git
- Rotated regularly

---

## Current Project Status

| Item                              | Status         |
| --------------------------------- | -------------- |
| Docker Desktop installed          | ✅ Done        |
| docker-compose.yml created        | ✅ Done        |
| PostgreSQL container running      | ✅ Done        |
| pgAdmin container running         | ✅ Done        |
| pgAdmin connected to database     | ✅ Done        |
| Spring Boot connected to database | ⏳ Next step   |
| Flyway migrations created         | ⏳ Coming soon |
| First API endpoint working        | ⏳ Coming soon |

---

## What Comes Next

**Next Step: Connect Spring Boot to PostgreSQL**
We configure `application.yml` in our Spring Boot project
to connect to the running PostgreSQL container.
Then Flyway will automatically create all our database tables
on first startup using the migration scripts we write.
