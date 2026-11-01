# AlgoLevel

[![CI](https://github.com/algolevel/algolevel/actions/workflows/ci-api.yml/badge.svg)](https://github.com/algolevel/algolevel/actions)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)

> Interactive, animated algorithm learning platform. Master Data Structures and Algorithms with step-by-step code visualization, guided drills, and safe code execution.

---

## 1. Architecture Overview

AlgoLevel is organized as a clean, production-grade monorepo:

- **`apps/web`**: Modern frontend built with Next.js 14 (App Router), TypeScript, Tailwind CSS, shadcn/ui, and Framer Motion.
- **`apps/api`**: Modular monolith backend built with Java 21, Spring Boot 3.3+, Spring Modulith, PostgreSQL, and Redis.
- **`packages/api-client`**: Generated, fully typed TypeScript SDK powered by OpenAPI 3.0 specification (`openapi-fetch`).
- **`packages/ui`**: Shared design tokens and primitive components.
- **`services/tracer`**: Deterministic Python execution tracer recording variable scopes, stdout, and call-stacks into Trace Schema v1.
- **`infra/`**: Dockerfiles, Docker Compose stacks, and self-hosted Piston execution runtime.

```
[Browser] ---> [Next.js (apps/web)]
                     |
                     v (OpenAPI Typed Client)
             [Spring Boot (apps/api)]
                |         |         |
                v         v         v
           [Postgres]  [Redis]  [Piston Sandbox (Internal Net)]
```

---

## 2. Prerequisites

Ensure you have the following installed locally:

- **Docker Desktop** (with WSL2 backend enabled on Windows)
- **Node.js**: `v20.x` or `v22.x` (see `.nvmrc`)
- **pnpm**: `v9.x`
- **Java JDK**: `21` or `25`
- **Python**: `3.10+` (for tracer development)

---

## 3. Quickstart

Get the complete stack running locally:

```bash
# 1. Setup environment configuration
cp .env.example .env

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

1. **Never expose Piston directly to the browser**: All client executions must be routed through the authenticated and rate-limited Spring Boot gateway.
2. **No business logic in controllers**: Keep API controllers thin; orchestrate domain logic in modular services.

