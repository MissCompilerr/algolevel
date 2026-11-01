# Local Development Guide

This guide explains how to set up, develop, and test AlgoLevel on your local machine.

---

## 1. Prerequisites

Ensure the following tools are installed:

- **Docker Desktop** (Engine 24+, Compose v2)
- **Node.js**: `v20.x` or `v22.x` (see `.nvmrc`)
- **pnpm**: `v9.x` (`npm install -g pnpm`)
- **Java JDK**: `21` (or `25` with release flag 21)
- **Apache Maven**: `3.9+`
- **Python**: `3.10+` (with `pytest` and `jsonschema` for tracer tests)

---

## 2. Environment Setup

Run the automated setup script to validate prerequisites and create `.env` files:

```bash
# macOS / Linux
./scripts/setup

# Windows (PowerShell)
.\scripts\setup.ps1
```

This creates:

- `.env` (monorepo root)
- `apps/api/.env`
- `apps/web/.env.local`

---

## 3. Running with Docker Compose (Recommended)

To start the full stack with hot-reloading and debug ports:

```bash
# Start all containers in the background
docker compose up -d

# Or via Makefile
make up
```

### Exposed Services & Ports

| Service            | Port   | Description                                |
| ------------------ | ------ | ------------------------------------------ |
| **Web Frontend**   | `3000` | Next.js 14 Web Application                 |
| **Backend API**    | `8080` | Spring Boot REST API                       |
| **API Debug Port** | `5005` | JVM JDWP remote debugging                  |
| **PostgreSQL**     | `5432` | Primary Database                           |
| **Redis**          | `6379` | Cache & Rate Limiting                      |
| **Mailpit UI**     | `8025` | Web inbox for transactional emails         |
| **Mailpit SMTP**   | `1025` | SMTP port                                  |
| **Piston Engine**  | `2000` | Sandboxed runner (_internal network only_) |

---

## 4. Running Natively (Without Containers)

If you prefer running components directly on your host machine:

### 1. Start Infrastructure Only

```bash
docker compose up -d postgres redis mailpit piston
```

### 2. Run Backend API

```bash
cd apps/api
mvn spring-boot:run
```

API runs on `http://localhost:8080`.

### 3. Run Next.js Frontend

```bash
cd apps/web
pnpm install
pnpm run dev
```

Web runs on `http://localhost:3000`.

### 4. Run Python Tracer Tests

```bash
pytest services/tracer/tests
```

---

## 5. API Client Code Generation

Whenever API endpoints change in `apps/api`:

1. Run `mvn test` in `apps/api` (the `OpenApiExportTest` will export the live spec to `packages/api-client/openapi.json`).
2. Run code generation:
   ```bash
   pnpm gen:api
   # Or via Makefile:
   make gen-api
   ```
3. Verify contract synchronization:
   ```bash
   pnpm run check:contract
   ```

---

## 6. Testing & Quality Checks

Run all verification suites across the monorepo:

```bash
# Run all tests
make test

# Run all linters and type checks
make lint

# Clean and re-run migrations
make reset-db
```
