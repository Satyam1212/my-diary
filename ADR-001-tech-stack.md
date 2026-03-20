# ADR(Architecture Decision Record)-001: Technology Stack Decision

**Date:** 2026-02-28  
**Status:** Accepted  
**Decided by:** Satyam Jadhav — Solution Architect

---

## Context

We are building My Diary — a private-first journaling app with a
social sharing layer. We need to choose a tech stack that is:

- Enterprise-grade and scalable
- Learnable for a developer coming from a Java/QA background
- Suitable for AI feature integration

## Decision

- **Backend:** Java 21 + Spring Boot 3
- **Frontend:** React 18 + TypeScript + Vite
- **Database:** PostgreSQL 16
- **ORM:** Spring Data JPA + Hibernate
- **Auth:** Spring Security + JWT
- **AI:** Anthropic Claude API
- **Testing:** JUnit 5 + Mockito + Testcontainers + Playwright
- **Build:** Maven
- **Containers:** Docker + Docker Compose
- **CI/CD:** GitHub Actions

## Reasons

- Java Spring Boot is the enterprise standard used by banks,
  fintechs, and large SaaS companies worldwide
- Candidate has existing Core Java knowledge — learning curve
  is framework only, not language
- Spring Boot's opinionated structure enforces clean architecture
- PostgreSQL is battle-tested, free, and works perfectly with JPA
- React + TypeScript gives type safety on the frontend

## Consequences

- Team must learn Spring Boot annotations and dependency injection
- Initial setup is more verbose than Node.js but pays off at scale
- Excellent long-term career value for Java developer path
