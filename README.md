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

For in-depth architectural design decisions and package boundaries, see [docs/architecture.md](docs/architecture.md).

---

## 2. Ports & Exposed Services

| Service           | Port   | Description                   | Ingress / Visibility      |
| ----------------- | ------ | ----------------------------- | ------------------------- |
| **Web Frontend**  | `3000` | Next.js 14 Web Application    | Public / Browser          |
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
