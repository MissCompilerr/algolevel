# ADR-005: Monorepo Architecture for AlgoLevel

## Status

Accepted

## Context

AlgoLevel consists of multiple cooperating pieces:

- Next.js web application (`apps/web`)
- Spring Boot backend API (`apps/api`)
- Python execution tracer (`services/tracer`)
- Shared TypeScript API client (`packages/api-client`)
- Shared UI primitives and design tokens (`packages/ui`)
- Infrastructure orchestration scripts (`infra/`)

We needed to choose between a multi-repo strategy or a single unified monorepo.

## Decision

We select a **Monorepo** managed with `pnpm` workspaces:

- All code resides in `algolevel/`.
- Frontend dependencies and packages link seamlessly using workspace protocols (`workspace:*`).
- Shared OpenAPI contracts (`openapi.json`) are exported from the backend directly into the workspace packages, guaranteeing synchronization.

## Consequences

- **Positive**: Single PR can span backend endpoints and generated frontend clients atomically, unified CI/CD, shared linting/formatting rules, and simple local developer onboarding (`docker compose up`).
- **Negative**: Monorepo tooling requires path filtering in GitHub Actions to only trigger workflows for modified subdirectories.
