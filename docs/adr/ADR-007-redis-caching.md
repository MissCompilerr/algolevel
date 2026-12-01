# ADR-007: Redis for Caching and Rate-Limiting

## Status

Accepted

## Context

AlgoLevel serves read-heavy curriculum/problem metadata, tracks user execution rate limits before brokering calls to Piston, and requires fast session/token revocation checks and distributed throttling across API instances. Querying PostgreSQL on every rate-limit check or hot content read would add unnecessary database load and latency.

## Decision

We adopt **Redis (7-alpine)** as the in-memory caching and rate-limiting store in the backend stack:

- **Execution Rate-Limiting**: Per-user and per-IP sliding-window/token-bucket counters protect Piston from abuse before any sandbox container is invoked.
- **Application Caching**: Hot read-mostly entities (curriculum tracks, algorithm metadata, feature flags) are cached with bounded TTLs via `spring-boot-starter-data-redis`.
- **Local & CI Parity**: Redis 7 runs in `docker-compose.yml` with a `redis-cli ping` health check and in CI via Testcontainers.

## Consequences

- **Positive**: Sub-millisecond rate-limit enforcement, reduced PostgreSQL read pressure, and simple key expiration semantics.
- **Negative**: Requires an additional stateful service in local Docker Compose and staging/production environments, plus careful cache invalidation when curriculum content is updated.
