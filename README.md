# AlgoLevel

[![API CI](https://github.com/MissCompilerr/algolevel/actions/workflows/ci-api.yml/badge.svg)](https://github.com/MissCompilerr/algolevel/actions/workflows/ci-api.yml)
[![Web CI](https://github.com/MissCompilerr/algolevel/actions/workflows/ci-web.yml/badge.svg)](https://github.com/MissCompilerr/algolevel/actions/workflows/ci-web.yml)
[![Contract CI](https://github.com/MissCompilerr/algolevel/actions/workflows/ci-contract.yml/badge.svg)](https://github.com/MissCompilerr/algolevel/actions/workflows/ci-contract.yml)
[![Tracer CI](https://github.com/MissCompilerr/algolevel/actions/workflows/ci-tracer.yml/badge.svg)](https://github.com/MissCompilerr/algolevel/actions/workflows/ci-tracer.yml)
[![Docker Build](https://github.com/MissCompilerr/algolevel/actions/workflows/docker-build.yml/badge.svg)](https://github.com/MissCompilerr/algolevel/actions/workflows/docker-build.yml)
[![CodeQL](https://github.com/MissCompilerr/algolevel/actions/workflows/codeql.yml/badge.svg)](https://github.com/MissCompilerr/algolevel/actions/workflows/codeql.yml)
[![Gitleaks](https://github.com/MissCompilerr/algolevel/actions/workflows/gitleaks.yml/badge.svg)](https://github.com/MissCompilerr/algolevel/actions/workflows/gitleaks.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)

> Interactive, animated algorithm learning platform. Master Data Structures and Algorithms with step-by-step code visualization, guided drills, and safe code execution.

---

## 1. Architecture Overview

AlgoLevel is organized as a clean, production-grade monorepo:

- **`apps/web`**: Modern frontend built with Next.js 15 (App Router), TypeScript, Tailwind CSS, TanStack Query, and Framer Motion.
- **`apps/api`**: Modular monolith backend built with Java 21, Spring Boot 3.3+, PostgreSQL, and Redis.
- **`packages/api-client`**: Generated, fully typed TypeScript SDK powered by OpenAPI 3.0 specification (`openapi-typescript` + `openapi-fetch`).
- **`packages/ui`**: Shared design tokens and primitive components.
- **`services/tracer`**: Deterministic Python execution tracer recording variable scopes, stdout, and call-stacks into Trace Schema v1.
- **`infra/`**: Dockerfiles, Docker Compose stacks, and self-hosted Piston execution runtime.

```mermaid
flowchart TD
    subgraph Client ["Client Layer"]
        Web["Next.js 15 Web Frontend<br/>(apps/web :3000 + Pyodide Worker)"]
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

For in-depth architectural design decisions and package boundaries, see [docs/architecture.md](docs/architecture.md).

---

## 2. Ports & Exposed Services

| Service           | Port   | Description                   | Ingress / Visibility      |
| ----------------- | ------ | ----------------------------- | ------------------------- |
| **Web Frontend**  | `3000` | Next.js 15 Web Application    | Public / Browser          |
| **Backend API**   | `8080` | Spring Boot REST API          | Public / Browser          |
| **API Debug**     | `5005` | JVM JDWP Remote Debugger      | Developer Localhost       |
| **PostgreSQL**    | `5432` | Primary Database              | Monorepo / Internal       |
| **Redis**         | `6379` | Cache & Rate Limiting         | Monorepo / Internal       |
| **Mailpit UI**    | `8025` | Web Inbox for Notifications   | Public / Browser          |
| **Mailpit SMTP**  | `1025` | Transactional Email Ingestion | Monorepo / Internal       |
| **Piston Engine** | `2000` | Sandboxed Code Runner         | **Internal Network Only** |

---

## 3. Quickstart

Get the complete stack running in seconds:

```bash
# 1. Run automated prerequisite and environment setup
./scripts/setup        # On Linux / macOS
.\scripts\setup.ps1    # On Windows PowerShell

# 2. Start all services via Docker Compose
docker compose up -d

# Or using Makefile
make up
```

Once started:

- **Web Application**: [http://localhost:3000](http://localhost:3000)
- **Backend API**: [http://localhost:8080](http://localhost:8080)
- **API Status**: [http://localhost:3000/status](http://localhost:3000/status)
- **Swagger UI**: [http://localhost:8080/swagger-ui](http://localhost:8080/swagger-ui)
- **Actuator Health**: [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)
- **Mailpit Web UI**: [http://localhost:8025](http://localhost:8025)

For local development workflows and running without Docker, see [docs/local-development.md](docs/local-development.md).

---

## 4. Useful Commands

```bash
# Code generation
pnpm gen:api       # Regenerate TypeScript client from backend OpenAPI spec

# Testing
make test          # Run all test suites (backend, frontend, tracer)
make lint          # Run monorepo linters and typecheckers

# Teardown
make down          # Stop all containers
make reset-db      # Recreate database and rerun Flyway migrations
```

---

## 5. Security Cardinal Rules

1. **Never expose Piston directly to the browser**: All client executions must be routed through the authenticated and rate-limited Spring Boot gateway. The `piston-network` Docker network is marked `internal: true`.
2. **No business logic in controllers**: Keep API controllers thin; orchestrate domain logic in modular services. ArchUnit tests enforce this constraint.

---

## 6. Release & Phase Status

- **Live Web**: [https://algo-level.vercel.app](https://algo-level.vercel.app) (Vercel, same-origin `/api/*` proxy)
- **Live API**: [https://algolevel.onrender.com](https://algolevel.onrender.com) (Render Singapore + Neon PostgreSQL `ap-southeast-1` + Upstash Redis; uptime monitored via Better Stack since `2026-12-06`)

| Phase         | Scope                                                                                                                                  | Release Tag         | Status   |
| ------------- | -------------------------------------------------------------------------------------------------------------------------------------- | ------------------- | -------- |
| **Phase 0–1** | Technical Spikes, Monorepo Foundation, CI/CD, Uptime Monitor                                                                           | `v0.1.0-foundation` | Complete |
| **Phase 2**   | PostgreSQL Flyway `V2`–`V5`, JWT + Refresh Rotation, Google OAuth2, Guest Sessions                                                     | —                   | Complete |
| **Phase 3**   | Content Engine (`V6`–`V7`), `binary-search`, `bfs`, `merge-sort`, `ci-content.yml`                                                     | `v0.3.0-content`    | Complete |
| **Phase 4**   | D3.js Visualization Engine (`Array`, `Graph`, `RecursionTree`), Step Player, Complexity Chart                                          | `v0.4.0-viz`        | Complete |
| **Phase 5**   | Level Map (SVG Winding Road), Roadmap Stepper, Quizzes & Star Grading (`V8`)                                                           | `v0.5.0-learning`   | Complete |
| **Phase 6**   | Monaco Editor, Pyodide `v0.27.4` Debug Mode (`ADR-017`), Two-Stage Divergence Engine (`1.00`/`1.00` on own test corpus), Dry-Run Table | `v0.6.0-debug`      | Complete |
| **Phase 7**   | Practice Problems, `ExecutionPort` Judging, `judging.enabled` Flag & Self-Verification                                                 | `v0.7.0-practice`   | Complete |
| **Phase 8**   | Two-Level Caffeine L1 + Upstash Redis Caching, Versioned Keys, Fail-Open Circuit Breaker & Controlled `k6` Benchmarks                  | `v0.8.0-cache`      | Complete |
| **Phase 9**   | Hardened Learning Analytics (`V10`, `ADR-022`–`024`), Batched Queue + Consent Banner, Controlled `/study` Mode & `/admin/analytics`    | `v0.9.0-analytics`  | Complete |
| **Phase 10**  | Production Hardening (`ADR-025`), CSP/HSTS Headers, Encrypted Neon Backups, Post-Deploy Smoke Checks & `/privacy`/`/terms`/`/about`    | `v1.0.0-rc1`        | Complete |

### Phase 8 Cache Benchmark (`20` VUs, `60 s`, Render Singapore)

| Condition                      |                Median `p50` |                Median `p95` |                Throughput | Error Rate | Cache Hit Ratio |
| ------------------------------ | --------------------------: | --------------------------: | ------------------------: | ---------: | --------------: |
| **A: Cache Off** (Neon DB)     |                 `601.53 ms` |                    `1.11 s` |                 `26.32/s` |    `0.00%` |               — |
| **B: Redis-Only** (pre-L1)     |                    `1.21 s` |                    `2.15 s` |                 `14.04/s` |    `0.00%` |               — |
| **B': Caffeine L1 + Redis L2** | **`403.32 ms`** (`-32.95%`) | **`923.07 ms`** (`-16.84%`) | **`34.05/s`** (`+29.37%`) |    `0.00%` |    **`99.05%`** |

```mermaid
xychart-beta
    title "Phase 8 k6 Median Latency (ms, 20 VUs x 60s)"
    x-axis ["Cache Off (A)", "Redis-Only (B)", "L1 + Redis (B')"]
    y-axis "Median p50 (ms)" 0 --> 1300
    bar [601.53, 1210, 403.32]
```

For detailed per-phase engineering notes, see [docs/PROJECT_REVISION_README.md](docs/PROJECT_REVISION_README.md).

---

## 7. Pending Verification & Upcoming Phases

| Phase / Track                            | Remaining / Planned Scope                                                                                                                                                                                                                                                                                                                                                            | Target Tag     | Status              |
| ---------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | -------------- | ------------------- |
| **Phase 8 (Re-check)**                   | Run alternating `A, B', A, B', A, B'` `k6` benchmark on the same Render build (with warm-up per flag switch), check Upstash region & command count, and verify `p50` run-to-run overlap                                                                                                                                                                                              | `v0.8.0-cache` | Pending re-check    |
| **Phase 10 (Live Drills)**               | Run live `e2e/debug-mode.spec.ts` against production (CSP + Pyodide/Monaco check), practise one Render rollback (logged in `docs/incidents.md`), and export Better Stack uptime after 4+ weeks _(Sentry, Lighthouse, self-hosted Pyodide deferred post-Phase 11)_                                                                                                                    | `v1.0.0-rc1`   | Pending live drills |
| **Phase 11 (Pilot Study)**               | Recruit `n >= 10` per group via `/study` invite codes (quizzes frozen `2026-12-09`), run Mann-Whitney U + bootstrap CI analysis, and fill final resume metrics in `docs/results.md`                                                                                                                                                                                                  | —              | Planned             |
| **Phase 12 (Email & Verified Accounts)** | Build on a branch (test with Mailpit; merge after Phase 11 closes): `ADR-026` (`MailPort`), `V11__email.sql` (`email_outbox`, `email_preferences`, `email_suppressions`), daily send budget (`100/day`, `3,000/month`), verification/reset/opt-in reminders, one-click unsubscribe, bounce webhook, `/verify-email` & `/unsubscribe` UI, and Mailpit Testcontainers/Playwright tests | `v1.1.0-email` | Planned             |
