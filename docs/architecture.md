# AlgoLevel Architecture Guide

This document outlines the architectural principles, domain structure, cross-cutting concerns, and module boundaries governing the AlgoLevel platform.

---

## 1. High-Level Architecture

AlgoLevel is designed as a **Modular Monolith** backend paired with an **App Router Next.js Frontend**, unified in a single monorepo.

```mermaid
flowchart TD
    subgraph Client ["Client Layer"]
        Web["Next.js 14 Web Frontend<br/>(apps/web :3000)"]
    end

    subgraph Gateway ["Public Edge & Ingress"]
        API["Spring Boot 3 API Gateway & Monolith<br/>(apps/api :8080)"]
    end

    subgraph Data ["Data & State Tier"]
        PG[("PostgreSQL 16<br/>(:5432)")]
        Redis[("Redis Cache<br/>(:6379)")]
        Mail["Mailpit SMTP / UI<br/>(:1025 / :8025)"]
    end

    subgraph Sandbox ["Isolated Internal Network (piston-network)"]
        Piston["Piston Execution Engine<br/>(:2000, internal only)"]
    end

    Web -->|HTTP / JSON REST| API
    API -->|JPA / JDBC| PG
    API -->|Jedis / Lettuce| Redis
    API -->|SMTP| Mail
    API -->|REST / HTTP Client| Piston
```

---

## 2. Core Architectural Decisions

1. **ADR-001: Modular Monolith vs Microservices**
   - Implemented as a single deployable Spring Boot application with strictly partitioned domain packages (`auth`, `user`, `content`, `practice`, `progress`, `execution`, `quiz`, `engagement`, `notification`, `admin`, `common`).
   - Monitored and enforced by **ArchUnit** tests to prevent circular or unauthorized package couplings.
2. **ADR-002: Piston Isolation**
   - Piston runs on an isolated internal Docker network (`piston-network`, `internal: true`).
   - Browser clients have **no direct network access** to Piston. All code execution requests must be brokered, authenticated, and rate-limited through the Spring Boot API.
3. **ADR-003: JWT Authentication & Stateless Sessions**
   - Access tokens are short-lived JWTs; refresh tokens are stored and revocable via Redis.
4. **ADR-004: Trace Schema Ownership**
   - Python Tracer produces deterministic trace execution steps conforming to canonical schema `docs/schemas/trace.v1.json`.
5. **ADR-005: pnpm + Turborepo Monorepo**
   - Shared client types and SDKs in `packages/api-client` are generated directly from the live OpenAPI specification emitted by Spring Boot.

---

## 3. Backend Domain Boundaries

Under `com.algolevel`:

| Domain           | Package                      | Responsibility                                                  |
| ---------------- | ---------------------------- | --------------------------------------------------------------- |
| **Auth**         | `com.algolevel.auth`         | Authentication, token generation, password resets, RBAC.        |
| **User**         | `com.algolevel.user`         | User profiles, account settings, preferences.                   |
| **Content**      | `com.algolevel.content`      | Learning tracks, algorithms, theory markdown, drill blueprints. |
| **Progress**     | `com.algolevel.progress`     | User completion states, mastery levels, streaks.                |
| **Execution**    | `com.algolevel.execution`    | Orchestration bridge to Piston sandbox engine and tracer.       |
| **Practice**     | `com.algolevel.practice`     | Coding problems, test runner verification, user submissions.    |
| **Quiz**         | `com.algolevel.quiz`         | Comprehension questions, multiple-choice quizzes, scoring.      |
| **Engagement**   | `com.algolevel.engagement`   | Badges, achievements, XP calculation, leaderboards.             |
| **Notification** | `com.algolevel.notification` | Transactional emails (Mailpit / SMTP) and system alerts.        |
| **Admin**        | `com.algolevel.admin`        | Curriculum management and platform administration.              |
| **Common**       | `com.algolevel.common`       | Shared RFC 7807 problem details, filters, base responses.       |

### Architectural Rules

- **Controller Purity**: Controllers contain zero domain logic and must never directly access persistence repositories.
- **Package Isolation**: Modules interact via designated public services and interfaces; cross-module private accesses are flagged by ArchUnit.

---

## 4. Cross-Cutting API Conventions

- **API Versioning**: All business endpoints live under `/api/v1/*`.
- **Request ID Tracking**: The `RequestIdFilter` inspects `X-Request-Id` (or generates a UUID) and propagates it into:
  - Logback MDC context (`%X{requestId}`)
  - Outgoing HTTP response header `X-Request-Id`
- **Error Normalization (RFC 7807)**:
  - Errors are returned as RFC 7807 `ProblemDetail` structures with `title`, `status`, `detail`, `instance`, `errorCode`, and `timestamp`.
- **CORS**:
  - Whitelist driven by environment variable `CORS_ALLOWED_ORIGINS` (defaults to `http://localhost:3000`).
